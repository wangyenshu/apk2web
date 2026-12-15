package com.a2w.jnitest;

import android.graphics.ImageFormat;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CameraMetadata;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.CaptureResult;
import android.hardware.camera2.TotalCaptureResult;
import android.hardware.camera2.params.OutputConfiguration;
import android.hardware.camera2.params.SessionConfiguration;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.Image;
import android.media.ImageReader;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.util.Size;
import android.view.Surface;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** camera2 on the page's (fake) camera: ids and characteristics, opening it, a preview into a YUV reader, a JPEG still. */
final class CameraChecks {
  private CameraChecks() {}

  static final String TITLE = "camera2: cameras and characteristics, open, repeating preview into a YUV ImageReader, JPEG capture";

  static final String LEGACY = "legacy camera: Camera.open, parameters, preview into a SurfaceTexture, preview callbacks, autofocus, takePicture";

  /** the camera checks are done with the cameras (the native camera check waits for it) */
  static final java.util.concurrent.CountDownLatch DONE = new java.util.concurrent.CountDownLatch(1);

  static void run(MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean ok;
      try { ok = camera(t, b); } catch (Throwable e) { android.util.Log.e("JNITEST", "camera", e); b.append(" camera=").append(e); ok = false; }
      final boolean pass = ok;
      new Handler(Looper.getMainLooper()).post(() -> t.check(TITLE, pass, b.toString()));
      // the legacy API, once camera2 is done with the camera
      StringBuilder lb = new StringBuilder();
      boolean lok;
      try { lok = legacy(t, lb); } catch (Throwable e) { android.util.Log.e("JNITEST", "legacy camera", e); lb.append(" legacy=").append(e); lok = false; }
      final boolean lpass = lok;
      new Handler(Looper.getMainLooper()).post(() -> t.check(LEGACY, lpass, lb.toString()));
      StringBuilder rb = new StringBuilder();
      boolean rok;
      try { rok = recording(t, rb); } catch (Throwable e) { android.util.Log.e("JNITEST", "camera recording", e); rb.append(" recording=").append(e); rok = false; }
      final boolean rpass = rok;
      new Handler(Looper.getMainLooper()).post(() -> t.check(RECORDING, rpass, rb.toString()));
      DONE.countDown();
    }, "camera-checks").start();
  }

  static final String RECORDING = "camera recording: camcorder profiles, MediaRecorder video from its surface, a camera2 session and a legacy camera";

  /** the file's tracks' mime types and the video's size */
  static String tracks(java.io.File f) throws java.io.IOException {
    android.media.MediaExtractor ex = new android.media.MediaExtractor();
    ex.setDataSource(f.getAbsolutePath());
    StringBuilder b = new StringBuilder();
    for (int i = 0; i < ex.getTrackCount(); i++) {
      android.media.MediaFormat fmt = ex.getTrackFormat(i);
      String mime = fmt.getString(android.media.MediaFormat.KEY_MIME);
      b.append(mime.substring(0, mime.indexOf('/')));
      if (mime.startsWith("video/") && fmt.containsKey(android.media.MediaFormat.KEY_WIDTH)) {
        b.append(fmt.getInteger(android.media.MediaFormat.KEY_WIDTH)).append('x').append(fmt.getInteger(android.media.MediaFormat.KEY_HEIGHT));
      }
      b.append(' ');
    }
    ex.release();
    return b.toString().trim();
  }

  @SuppressWarnings("deprecation")
  static boolean recording(MainActivity t, StringBuilder b) throws Exception {
    boolean ok = true;
    // the profiles
    android.media.CamcorderProfile high = android.media.CamcorderProfile.get(0, android.media.CamcorderProfile.QUALITY_HIGH);
    android.media.CamcorderProfile low = android.media.CamcorderProfile.get(0, android.media.CamcorderProfile.QUALITY_LOW);
    android.media.EncoderProfiles all = android.media.CamcorderProfile.getAll("0", android.media.CamcorderProfile.QUALITY_LOW);
    boolean profiles = android.media.CamcorderProfile.hasProfile(0, android.media.CamcorderProfile.QUALITY_LOW)
        && !android.media.CamcorderProfile.hasProfile(0, android.media.CamcorderProfile.QUALITY_HIGH_SPEED_LOW)
        && high != null && low != null && high.fileFormat == android.media.MediaRecorder.OutputFormat.MPEG_4
        && high.videoCodec == android.media.MediaRecorder.VideoEncoder.H264 && high.audioCodec == android.media.MediaRecorder.AudioEncoder.AAC
        && high.videoFrameWidth * high.videoFrameHeight >= low.videoFrameWidth * low.videoFrameHeight
        && all != null && all.getVideoProfiles().size() == 1 && all.getVideoProfiles().get(0).getWidth() == low.videoFrameWidth
        && all.getAudioProfiles().get(0).getSampleRate() == low.audioSampleRate
        && android.media.CameraProfile.getJpegEncodingQualityParameter(0, android.media.CameraProfile.QUALITY_HIGH) == 90
        && android.media.CameraProfile.getJpegEncodingQualityParameter(android.media.CameraProfile.QUALITY_LOW) == 70;
    boolean badQuality = false;
    try { android.media.CamcorderProfile.get(0, 77); } catch (IllegalArgumentException e) { badQuality = true; }
    b.append(profiles && badQuality ? " profiles" : " profiles?" + profiles + badQuality + (high == null ? "" : "," + high.videoFrameWidth + "x" + high.videoFrameHeight));
    ok &= profiles && badQuality;

    // the recorder's surface, drawn into by the app
    java.io.File f1 = new java.io.File(t.getCacheDir(), "surface.mp4");
    android.media.MediaRecorder r = new android.media.MediaRecorder(t);
    r.setVideoSource(android.media.MediaRecorder.VideoSource.SURFACE);
    r.setOutputFormat(android.media.MediaRecorder.OutputFormat.MPEG_4);
    r.setVideoEncoder(android.media.MediaRecorder.VideoEncoder.H264);
    r.setVideoSize(320, 240);
    r.setVideoFrameRate(30);
    r.setVideoEncodingBitRate(1_000_000);
    r.setOutputFile(f1.getAbsolutePath());
    boolean early = false;
    try { r.getSurface(); } catch (IllegalStateException e) { early = true; }
    r.prepare();
    Surface rs = r.getSurface();
    r.start();
    android.graphics.Paint paint = new android.graphics.Paint();
    for (int i = 0; i < 45; i++) {
      android.graphics.Canvas c = rs.lockCanvas(null);
      c.drawColor(0xff000000 | (i * 5 << 16) | 0x2040);
      paint.setColor(0xffffffff);
      c.drawRect(i * 6, 60, i * 6 + 40, 120, paint);
      rs.unlockCanvasAndPost(c);
      Thread.sleep(33);
    }
    r.stop();
    r.release();
    String t1 = f1.exists() ? tracks(f1) : "none";
    boolean surface = early && f1.length() > 1000 && t1.startsWith("video320x240");
    b.append(surface ? " surface" : " surface?" + early + "," + f1.length() + "," + t1);
    ok &= surface;

    // a camera2 session recording into the recorder's surface
    CameraManager cm = t.getSystemService(CameraManager.class);
    HandlerThread ht = new HandlerThread("recording");
    ht.start();
    Handler h = new Handler(ht.getLooper());
    java.io.File f2 = new java.io.File(t.getCacheDir(), "camera2.mp4");
    android.media.MediaRecorder r2 = new android.media.MediaRecorder(t);
    r2.setVideoSource(android.media.MediaRecorder.VideoSource.SURFACE);
    r2.setOutputFormat(android.media.MediaRecorder.OutputFormat.MPEG_4);
    r2.setVideoEncoder(android.media.MediaRecorder.VideoEncoder.H264);
    r2.setVideoSize(320, 240);
    r2.setOutputFile(f2.getAbsolutePath());
    r2.prepare();
    final CameraDevice[] dev = new CameraDevice[1];
    cm.openCamera(cm.getCameraIdList()[0], new CameraDevice.StateCallback() {
      @Override public void onOpened(CameraDevice d) { dev[0] = d; }
      @Override public void onDisconnected(CameraDevice d) { }
      @Override public void onError(CameraDevice d, int error) { }
    }, h);
    RoutingChecks.waitFor(() -> dev[0] != null, 10000);
    final CameraCaptureSession[] ses = new CameraCaptureSession[1];
    dev[0].createCaptureSession(Collections.singletonList(r2.getSurface()), new CameraCaptureSession.StateCallback() {
      @Override public void onConfigured(CameraCaptureSession s) { ses[0] = s; }
      @Override public void onConfigureFailed(CameraCaptureSession s) { }
    }, h);
    RoutingChecks.waitFor(() -> ses[0] != null, 5000);
    String t2 = "none";
    if (ses[0] != null) {
      CaptureRequest.Builder rb = dev[0].createCaptureRequest(CameraDevice.TEMPLATE_RECORD);
      rb.addTarget(r2.getSurface());
      r2.start();
      ses[0].setRepeatingRequest(rb.build(), null, h);
      Thread.sleep(1500);
      ses[0].stopRepeating();
      r2.stop();
      ses[0].close();
      t2 = f2.exists() ? tracks(f2) : "none";
    }
    if (dev[0] != null) dev[0].close();
    r2.release();
    boolean camera2 = ses[0] != null && f2.length() > 1000 && t2.startsWith("video320x240");
    b.append(camera2 ? " camera2" : " camera2?" + (ses[0] != null) + "," + f2.length() + "," + t2);
    ok &= camera2;
    Thread.sleep(200);

    // a legacy camera, unlocked for the recorder, with the microphone
    final android.hardware.Camera[] cam = new android.hardware.Camera[1];
    h.post(() -> cam[0] = android.hardware.Camera.open(0));
    RoutingChecks.waitFor(() -> cam[0] != null, 10000);
    android.hardware.Camera c = cam[0];
    java.io.File f3 = new java.io.File(t.getCacheDir(), "legacy.mp4");
    android.media.MediaRecorder r3 = new android.media.MediaRecorder(t);
    boolean locked = false;
    r3.setCamera(c);
    r3.setVideoSource(android.media.MediaRecorder.VideoSource.CAMERA);
    r3.setOutputFormat(android.media.MediaRecorder.OutputFormat.MPEG_4);
    r3.setVideoEncoder(android.media.MediaRecorder.VideoEncoder.H264);
    r3.setOutputFile(f3.getAbsolutePath());
    try { r3.prepare(); } catch (java.io.IOException e) { locked = true; }
    r3.reset();
    c.unlock();
    r3.setCamera(c);
    r3.setAudioSource(android.media.MediaRecorder.AudioSource.CAMCORDER);
    r3.setVideoSource(android.media.MediaRecorder.VideoSource.CAMERA);
    r3.setProfile(android.media.CamcorderProfile.get(0, android.media.CamcorderProfile.QUALITY_QVGA));
    r3.setOutputFile(f3.getAbsolutePath());
    r3.prepare();
    r3.start();
    Thread.sleep(1500);
    r3.stop();
    r3.release();
    c.reconnect();
    c.release();
    String t3 = f3.exists() ? tracks(f3) : "none";
    boolean legacyRec = locked && f3.length() > 1000 && t3.contains("video320x240") && t3.contains("audio");
    b.append(legacyRec ? " legacy" : " legacy?" + locked + "," + f3.length() + "," + t3);
    ok &= legacyRec;
    ht.quitSafely();
    return ok;
  }

  @SuppressWarnings("deprecation")
  static boolean legacy(MainActivity t, StringBuilder b) throws Exception {
    boolean ok = true;
    int n = android.hardware.Camera.getNumberOfCameras();
    android.hardware.Camera.CameraInfo info = new android.hardware.Camera.CameraInfo();
    android.hardware.Camera.getCameraInfo(0, info);
    boolean badInfo = false;
    try { android.hardware.Camera.getCameraInfo(99, new android.hardware.Camera.CameraInfo()); } catch (RuntimeException e) { badInfo = true; }
    boolean infos = n >= 1 && (info.facing == 0 || info.facing == 1) && info.orientation % 90 == 0 && badInfo;
    b.append(infos ? " info" : " info?" + n + "," + info.facing + "," + info.orientation + "," + badInfo);
    ok &= infos;

    HandlerThread ht = new HandlerThread("legacy-camera");
    ht.start();
    Handler h = new Handler(ht.getLooper());
    // opened on the looper thread: its callbacks come there
    final android.hardware.Camera[] cam = new android.hardware.Camera[1];
    final Throwable[] openError = new Throwable[1];
    h.post(() -> { try { cam[0] = android.hardware.Camera.open(0); } catch (Throwable e) { openError[0] = e; } });
    RoutingChecks.waitFor(() -> cam[0] != null || openError[0] != null, 10000);
    if (cam[0] == null) { b.append(" open?").append(openError[0]); ht.quitSafely(); return false; }
    android.hardware.Camera c = cam[0];
    boolean twice = false;
    try { android.hardware.Camera.open(0).release(); } catch (RuntimeException e) { twice = true; }
    boolean active = t.getSystemService(android.app.AppOpsManager.class).isOpActive(android.app.AppOpsManager.OPSTR_CAMERA, android.os.Process.myUid(), t.getPackageName());

    // the parameters, as the camera service derives them
    android.hardware.Camera.Parameters p = c.getParameters();
    List<android.hardware.Camera.Size> previews = p.getSupportedPreviewSizes();
    List<android.hardware.Camera.Size> pictures = p.getSupportedPictureSizes();
    boolean params = previews != null && previews.contains(p.getPreviewSize()) && pictures != null && pictures.contains(p.getPictureSize())
        && p.getSupportedPreviewFormats().contains(ImageFormat.NV21) && p.getSupportedPreviewFormats().contains(ImageFormat.YV12)
        && p.getPreviewFormat() == ImageFormat.NV21 && p.getPictureFormat() == ImageFormat.JPEG
        && "fixed".equals(p.getFocusMode()) && p.getMaxNumDetectedFaces() == 0 && p.getMaxNumFocusAreas() == 0
        && p.getSupportedPreviewFpsRange() != null && !p.getSupportedPreviewFpsRange().isEmpty() && p.getJpegQuality() == 90
        && p.getHorizontalViewAngle() > 0 && p.isAutoExposureLockSupported();
    android.hardware.Camera.Size small = null;
    for (android.hardware.Camera.Size s : previews) if (s.width == 320 && s.height == 240) small = s;
    if (small == null) small = previews.get(previews.size() - 1);
    android.hardware.Camera.Size pic = null;
    for (android.hardware.Camera.Size s : pictures) if (s.width == 640 && s.height == 480) pic = s;
    if (pic == null) pic = pictures.get(pictures.size() - 1);
    p.setPreviewSize(small.width, small.height);
    p.setPictureSize(pic.width, pic.height);
    p.setJpegQuality(80);
    c.setParameters(p);
    android.hardware.Camera.Parameters p2 = c.getParameters();
    boolean applied = p2.getPreviewSize().equals(small) && p2.getPictureSize().equals(pic) && p2.getJpegQuality() == 80;
    boolean refused = false;
    android.hardware.Camera.Parameters bad = c.getParameters();
    bad.setPreviewSize(123, 45);
    try { c.setParameters(bad); } catch (RuntimeException e) { refused = true; }
    b.append(params && applied && refused ? " params" : " params?" + params + applied + refused + "," + p.flatten().length());
    ok &= params && applied && refused;

    // the preview into a SurfaceTexture; preview frames into the app's buffers
    SurfaceTexture st = new SurfaceTexture(false);
    final int[] textureFrames = new int[1];
    st.setOnFrameAvailableListener(x -> textureFrames[0]++, h);
    c.setPreviewTexture(st);
    final int frameBytes = small.width * small.height * 3 / 2;
    final List<byte[]> previewFrames = Collections.synchronizedList(new ArrayList<>());
    final int[] nonBlack = new int[1];
    c.addCallbackBuffer(new byte[frameBytes]);
    c.addCallbackBuffer(new byte[frameBytes]);
    c.setPreviewCallbackWithBuffer((data, camera) -> {
      int sum = 0;
      for (int i = 0; i < frameBytes * 2 / 3; i += 53) sum |= data[i] & 0xff;
      if (sum > 16) nonBlack[0]++;
      previewFrames.add(data);
      camera.addCallbackBuffer(data);
    });
    c.startPreview();
    boolean frames = RoutingChecks.waitFor(() -> previewFrames.size() >= 4 && textureFrames[0] >= 2, 10000);
    boolean enabled = true;
    boolean sizes = !previewFrames.isEmpty() && previewFrames.get(0).length == frameBytes && nonBlack[0] > 0;
    // a one-shot callback: one frame only
    final int[] oneShot = new int[1];
    c.setOneShotPreviewCallback((data, camera) -> { if (data.length == frameBytes) oneShot[0]++; });
    RoutingChecks.waitFor(() -> oneShot[0] > 0, 3000);
    Thread.sleep(300);
    c.setPreviewCallback(null);
    b.append(frames && enabled && sizes && oneShot[0] == 1 ? " preview" : " preview?" + frames + enabled + sizes + "," + previewFrames.size() + "," + textureFrames[0] + "," + oneShot[0]);
    ok &= frames && enabled && sizes && oneShot[0] == 1;

    // autofocus (fixed focus: at once), no face detection, then a picture
    final Boolean[] focused = new Boolean[1];
    c.autoFocus((success, camera) -> focused[0] = success);
    boolean focus = RoutingChecks.waitFor(() -> focused[0] != null, 3000) && focused[0];
    boolean faces = false;
    try { c.startFaceDetection(); } catch (IllegalArgumentException e) { faces = true; }
    final StringBuilder order = new StringBuilder();
    final byte[][] jpeg = new byte[1][];
    c.takePicture(() -> order.append("shutter "),
        (data, camera) -> order.append(data == null ? "raw-null " : "raw "),
        (data, camera) -> { order.append("jpeg "); jpeg[0] = data; });
    boolean taken = RoutingChecks.waitFor(() -> jpeg[0] != null, 10000);
    android.graphics.Bitmap decoded = jpeg[0] == null ? null : android.graphics.BitmapFactory.decodeByteArray(jpeg[0], 0, jpeg[0].length);
    boolean picture = taken && "shutter raw-null jpeg ".equals(order.toString()) && (jpeg[0][0] & 0xff) == 0xFF && (jpeg[0][1] & 0xff) == 0xD8
        && decoded != null && decoded.getWidth() == pic.width && decoded.getHeight() == pic.height;
    boolean busy = false;
    try { c.takePicture(null, null, null); } catch (RuntimeException e) { busy = true; }
    b.append(focus && faces && picture && busy ? " picture" : " picture?" + focus + faces + taken + busy + "[" + order + "]" + (decoded == null ? "" : decoded.getWidth() + "x" + decoded.getHeight()));
    ok &= focus && faces && picture && busy;

    // the preview again (a picture needs it), the release; the camera is free for camera2 after it
    c.startPreview();
    final byte[][] jpeg2 = new byte[1][];
    c.takePicture(null, null, (data, camera) -> jpeg2[0] = data);
    boolean again = RoutingChecks.waitFor(() -> jpeg2[0] != null, 10000);
    c.startPreview();
    c.stopPreview();
    boolean stopped = false;
    try { c.takePicture(null, null, null); } catch (RuntimeException e) { stopped = true; }
    c.release();
    boolean released = false;
    try { c.getParameters(); } catch (RuntimeException e) { released = true; }
    boolean inactive = !t.getSystemService(android.app.AppOpsManager.class).isOpActive(android.app.AppOpsManager.OPSTR_CAMERA, android.os.Process.myUid(), t.getPackageName());
    android.hardware.Camera again2 = android.hardware.Camera.open(0);
    again2.release();
    boolean end = twice && active && again && stopped && released && inactive;
    b.append(end ? " release" : " release?" + twice + active + again + stopped + released + inactive);
    ok &= end;
    st.release();
    ht.quitSafely();
    return ok;
  }

  static boolean camera(MainActivity t, StringBuilder b) throws Exception {
    boolean ok = true;
    CameraManager cm = t.getSystemService(CameraManager.class);
    // the cameras: the browser lists them once it has enumerated its devices
    RoutingChecks.waitFor(() -> { try { return cm.getCameraIdList().length > 0; } catch (CameraAccessException e) { return false; } }, 5000);
    String[] ids = cm.getCameraIdList();
    b.append(" ids=").append(Arrays.toString(ids));
    if (ids.length == 0) return false;
    String id = ids[0];
    CameraCharacteristics cc = cm.getCameraCharacteristics(id);
    Integer facing = cc.get(CameraCharacteristics.LENS_FACING);
    Integer level = cc.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL);
    int[] caps = cc.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES);
    StreamConfigurationMap map = cc.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
    Size[] yuv = map.getOutputSizes(ImageFormat.YUV_420_888);
    Size[] jpeg = map.getOutputSizes(ImageFormat.JPEG);
    Size[] preview = map.getOutputSizes(SurfaceTexture.class);
    Integer orientation = cc.get(CameraCharacteristics.SENSOR_ORIENTATION);
    boolean chars = facing != null && level != null && level == CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED
        && caps != null && contains(caps, CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_BACKWARD_COMPATIBLE)
        && yuv != null && yuv.length > 0 && jpeg != null && jpeg.length > 0 && preview != null && preview.length > 0
        && map.isOutputSupportedFor(ImageFormat.YUV_420_888) && !map.isOutputSupportedFor(ImageFormat.RAW_SENSOR)
        && map.getOutputMinFrameDuration(ImageFormat.YUV_420_888, yuv[0]) > 0
        && orientation != null && orientation % 90 == 0
        && cc.getKeys().contains(CameraCharacteristics.LENS_FACING) && cc.getKeys().contains(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        && cc.getAvailableCaptureRequestKeys().contains(CaptureRequest.CONTROL_MODE)
        && cc.getAvailableCaptureResultKeys().contains(CaptureResult.SENSOR_TIMESTAMP)
        && cc.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES) != null
        && cm.getCameraExtensionCharacteristics(id).getSupportedExtensions().isEmpty()
        && cm.getConcurrentCameraIds().isEmpty();
    b.append(chars ? " chars" : " chars?" + facing + "," + level + "," + Arrays.toString(caps) + "," + Arrays.toString(yuv) + "," + orientation);
    ok &= chars;
    boolean badId = false, torch = false;
    try { cm.getCameraCharacteristics("no-such-camera"); } catch (IllegalArgumentException e) { badId = true; }
    Boolean flash = cc.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
    if (flash != null && !flash) { try { cm.setTorchMode(id, true); } catch (IllegalArgumentException e) { torch = true; } } else torch = true;
    b.append(badId && torch ? " errors" : " errors?" + badId + torch);
    ok &= badId && torch;

    HandlerThread ht = new HandlerThread("camera-cb");
    ht.start();
    Handler h = new Handler(ht.getLooper());
    // availability: available now, unavailable while open, available again after the close
    final StringBuilder avail = new StringBuilder();
    CameraManager.AvailabilityCallback ac = new CameraManager.AvailabilityCallback() {
      @Override public void onCameraAvailable(String c) { if (c.equals(id)) synchronized (avail) { avail.append('A'); } }
      @Override public void onCameraUnavailable(String c) { if (c.equals(id)) synchronized (avail) { avail.append('U'); } }
    };
    cm.registerAvailabilityCallback(ac, h);

    final CameraDevice[] dev = new CameraDevice[1];
    final StringBuilder state = new StringBuilder();
    cm.openCamera(id, new CameraDevice.StateCallback() {
      @Override public void onOpened(CameraDevice d) { dev[0] = d; synchronized (state) { state.append("opened "); } }
      @Override public void onDisconnected(CameraDevice d) { synchronized (state) { state.append("disconnected "); } }
      @Override public void onError(CameraDevice d, int error) { synchronized (state) { state.append("error").append(error).append(' '); } }
      @Override public void onClosed(CameraDevice d) { synchronized (state) { state.append("closed "); } }
    }, h);
    boolean opened = RoutingChecks.waitFor(() -> dev[0] != null || state.indexOf("error") >= 0, 10000) && dev[0] != null;
    b.append(opened ? " opened" : " opened?" + state);
    if (!opened) { ht.quitSafely(); return false; }
    CameraDevice d = dev[0];
    boolean active = t.getSystemService(android.app.AppOpsManager.class).isOpActive(android.app.AppOpsManager.OPSTR_CAMERA, android.os.Process.myUid(), t.getPackageName());

    // a session with a YUV reader (preview) and a JPEG reader (stills)
    Size small = smallest(yuv, 320 * 240);
    Size still = smallest(jpeg, 640 * 480);
    ImageReader previewReader = ImageReader.newInstance(small.getWidth(), small.getHeight(), ImageFormat.YUV_420_888, 4);
    ImageReader stillReader = ImageReader.newInstance(still.getWidth(), still.getHeight(), ImageFormat.JPEG, 2);
    final List<long[]> frames = Collections.synchronizedList(new ArrayList<>());
    final int[] nonBlack = new int[1];
    previewReader.setOnImageAvailableListener(r -> {
      Image im = r.acquireLatestImage();
      if (im == null) return;
      ByteBuffer y = im.getPlanes()[0].getBuffer();
      int sum = 0;
      for (int i = 0; i < y.remaining(); i += 97) sum |= y.get(i) & 0xff;
      if (sum > 16) nonBlack[0]++;
      frames.add(new long[] {im.getTimestamp(), im.getWidth(), im.getHeight(), im.getFormat(), im.getPlanes().length});
      im.close();
    }, h);
    final byte[][] jpegBytes = new byte[1][];
    final long[] stillTs = new long[1];
    stillReader.setOnImageAvailableListener(r -> {
      Image im = r.acquireNextImage();
      if (im == null) return;
      ByteBuffer buf = im.getPlanes()[0].getBuffer();
      byte[] a = new byte[buf.remaining()];
      buf.get(a);
      stillTs[0] = im.getTimestamp();
      jpegBytes[0] = a;
      im.close();
    }, h);

    final CameraCaptureSession[] ses = new CameraCaptureSession[1];
    final StringBuilder sstate = new StringBuilder();
    List<OutputConfiguration> outs = Arrays.asList(new OutputConfiguration(previewReader.getSurface()), new OutputConfiguration(stillReader.getSurface()));
    d.createCaptureSession(new SessionConfiguration(SessionConfiguration.SESSION_REGULAR, outs, h::post, new CameraCaptureSession.StateCallback() {
      @Override public void onConfigured(CameraCaptureSession s) { ses[0] = s; synchronized (sstate) { sstate.append("configured "); } }
      @Override public void onConfigureFailed(CameraCaptureSession s) { synchronized (sstate) { sstate.append("failed "); } }
      @Override public void onReady(CameraCaptureSession s) { synchronized (sstate) { sstate.append("ready "); } }
      @Override public void onActive(CameraCaptureSession s) { synchronized (sstate) { sstate.append("active "); } }
      @Override public void onClosed(CameraCaptureSession s) { synchronized (sstate) { sstate.append("closed "); } }
    }));
    boolean configured = RoutingChecks.waitFor(() -> ses[0] != null || sstate.indexOf("failed") >= 0, 5000) && ses[0] != null;
    b.append(configured ? " configured" : " configured?" + sstate);
    if (!configured) { d.close(); ht.quitSafely(); return false; }
    CameraCaptureSession s = ses[0];

    // the preview: a repeating request, its results with the frames' timestamps
    CaptureRequest.Builder pb = d.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
    pb.addTarget(previewReader.getSurface());
    boolean template = pb.get(CaptureRequest.CONTROL_MODE) == CameraMetadata.CONTROL_MODE_AUTO
        && pb.get(CaptureRequest.CONTROL_AE_MODE) == CameraMetadata.CONTROL_AE_MODE_ON
        && pb.get(CaptureRequest.CONTROL_CAPTURE_INTENT) == CameraMetadata.CONTROL_CAPTURE_INTENT_PREVIEW;
    pb.setTag("preview");
    CaptureRequest pr = pb.build();
    final List<TotalCaptureResult> results = Collections.synchronizedList(new ArrayList<>());
    final long[] started = new long[1];
    final StringBuilder seqs = new StringBuilder();
    CameraCaptureSession.CaptureCallback cb = new CameraCaptureSession.CaptureCallback() {
      @Override public void onCaptureStarted(CameraCaptureSession cs, CaptureRequest r, long ts, long frame) { started[0]++; }
      @Override public void onCaptureCompleted(CameraCaptureSession cs, CaptureRequest r, TotalCaptureResult res) { results.add(res); }
      @Override public void onCaptureSequenceCompleted(CameraCaptureSession cs, int seq, long frame) { synchronized (seqs) { seqs.append("done").append(seq).append(' '); } }
      @Override public void onCaptureSequenceAborted(CameraCaptureSession cs, int seq) { synchronized (seqs) { seqs.append("aborted").append(seq).append(' '); } }
    };
    int repeatSeq = s.setRepeatingRequest(pr, cb, h);
    boolean got = RoutingChecks.waitFor(() -> frames.size() >= 5 && results.size() >= 5, 10000);
    boolean matched = false;
    synchronized (frames) {
      for (long[] f : frames) for (TotalCaptureResult r : new ArrayList<>(results)) if (r.get(CaptureResult.SENSOR_TIMESTAMP) == f[0]) matched = true;
    }
    TotalCaptureResult r0 = results.isEmpty() ? null : results.get(0);
    TotalCaptureResult r1 = results.size() < 2 ? null : results.get(1);
    long[] f0 = frames.isEmpty() ? null : frames.get(0);
    boolean preview_ = got && template && matched && f0 != null && f0[1] == small.getWidth() && f0[2] == small.getHeight()
        && f0[3] == ImageFormat.YUV_420_888 && f0[4] == 3 && nonBlack[0] > 0
        && r0 != null && r1 != null && r0.getRequest() == pr && "preview".equals(r0.getRequest().getTag()) && r0.getSequenceId() == repeatSeq
        && r1.getFrameNumber() > r0.getFrameNumber() && r1.get(CaptureResult.SENSOR_TIMESTAMP) > r0.get(CaptureResult.SENSOR_TIMESTAMP)
        && r0.get(CaptureResult.CONTROL_MODE) == CameraMetadata.CONTROL_MODE_AUTO && r0.get(CaptureResult.CONTROL_AE_STATE) != null
        && started[0] >= results.size();
    b.append(preview_ ? " preview" : " preview?" + got + template + matched + "," + frames.size() + "," + results.size() + "," + nonBlack[0]
        + (f0 == null ? "" : "," + f0[1] + "x" + f0[2] + "/" + f0[3] + "/" + f0[4]) + "," + (r0 == null ? "" : r0.getSequenceId() + "/" + repeatSeq));
    ok &= preview_;

    // a JPEG still between the preview's frames
    CaptureRequest.Builder sb = d.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE);
    sb.addTarget(stillReader.getSurface());
    sb.set(CaptureRequest.JPEG_QUALITY, (byte) 90);
    int stillSeq = s.capture(sb.build(), cb, h);
    boolean shot = RoutingChecks.waitFor(() -> jpegBytes[0] != null && seqs.indexOf("done" + stillSeq) >= 0, 10000);
    byte[] jb = jpegBytes[0];
    boolean jpegOk = shot && jb != null && jb.length > 100 && (jb[0] & 0xff) == 0xFF && (jb[1] & 0xff) == 0xD8 && stillTs[0] > 0
        && sb.get(CaptureRequest.CONTROL_CAPTURE_INTENT) == CameraMetadata.CONTROL_CAPTURE_INTENT_STILL_CAPTURE;
    android.graphics.Bitmap decoded = jb == null ? null : android.graphics.BitmapFactory.decodeByteArray(jb, 0, jb.length);
    jpegOk &= decoded != null && decoded.getWidth() == still.getWidth() && decoded.getHeight() == still.getHeight();
    b.append(jpegOk ? " jpeg" : " jpeg?" + shot + "," + (jb == null ? -1 : jb.length) + "," + seqs + "," + (decoded == null ? "" : decoded.getWidth() + "x" + decoded.getHeight()));
    ok &= jpegOk;

    // a request for a surface outside the session; the repeating request's end; the session's and the device's close
    boolean foreign = false;
    ImageReader other = ImageReader.newInstance(176, 144, ImageFormat.YUV_420_888, 1);
    try {
      CaptureRequest.Builder ob = d.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
      ob.addTarget(other.getSurface());
      s.capture(ob.build(), null, h);
    } catch (IllegalArgumentException e) { foreign = true; }
    boolean badTemplate = false;
    try { d.createCaptureRequest(CameraDevice.TEMPLATE_MANUAL); } catch (IllegalArgumentException e) { badTemplate = true; }
    s.stopRepeating();
    boolean stopped = RoutingChecks.waitFor(() -> seqs.indexOf("done" + repeatSeq) >= 0, 3000);
    boolean ready = RoutingChecks.waitFor(() -> sstate.toString().endsWith("ready "), 3000);
    s.close();
    boolean sclosed = RoutingChecks.waitFor(() -> sstate.indexOf("closed") >= 0, 3000);
    boolean afterClose = false;
    try { s.capture(pr, null, h); } catch (IllegalStateException e) { afterClose = true; }
    d.close();
    boolean dclosed = RoutingChecks.waitFor(() -> state.indexOf("closed") >= 0, 3000);
    boolean avails = RoutingChecks.waitFor(() -> avail.toString().equals("AUA"), 3000);
    boolean inactive = !t.getSystemService(android.app.AppOpsManager.class).isOpActive(android.app.AppOpsManager.OPSTR_CAMERA, android.os.Process.myUid(), t.getPackageName());
    cm.unregisterAvailabilityCallback(ac);
    boolean end = foreign && badTemplate && stopped && ready && sclosed && afterClose && dclosed && avails && active && inactive
        && sstate.toString().startsWith("configured ready active");
    b.append(end ? " lifecycle" : " lifecycle?" + foreign + badTemplate + stopped + ready + sclosed + afterClose + dclosed + avails + active + inactive
        + " [" + sstate + "] [" + state + "] [" + avail + "] [" + seqs + "]");
    ok &= end;
    previewReader.close();
    stillReader.close();
    other.close();
    ht.quitSafely();
    return ok;
  }

  static boolean contains(int[] a, int v) { for (int x : a) if (x == v) return true; return false; }
  /** the smallest size of at least the area (else the largest) */
  static Size smallest(Size[] sizes, int area) {
    Size best = null;
    for (Size s : sizes) {
      if (s.getWidth() * s.getHeight() < area) continue;
      if (best == null || s.getWidth() * s.getHeight() < best.getWidth() * best.getHeight()) best = s;
    }
    if (best != null) return best;
    for (Size s : sizes) if (best == null || s.getWidth() * s.getHeight() > best.getWidth() * best.getHeight()) best = s;
    return best;
  }
}
