package com.a2w.jnitest;

import android.drm.DrmErrorEvent;
import android.drm.DrmEvent;
import android.drm.DrmInfo;
import android.drm.DrmInfoRequest;
import android.drm.DrmManagerClient;
import android.drm.DrmStore;
import android.drm.DrmSupportInfo;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Gainmap;
import android.graphics.HardwareBufferRenderer;
import android.graphics.HardwareRenderer;
import android.graphics.PixelFormat;
import android.graphics.RecordingCanvas;
import android.graphics.RenderNode;
import android.hardware.HardwareBuffer;
import android.media.Image;
import android.media.ImageReader;
import android.media.metrics.LogSessionId;
import android.media.metrics.MediaMetricsManager;
import android.media.metrics.PlaybackMetrics;
import android.media.metrics.PlaybackSession;
import android.media.metrics.PlaybackStateEvent;
import android.media.metrics.TrackChangeEvent;
import android.os.Parcel;
import android.view.SurfaceControl;
import java.nio.ByteBuffer;
import java.util.Iterator;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** The legacy DRM framework (no plugins), gain maps, hardware renderers into surfaces and buffers, media metrics sessions. */
final class DrmGfxMetricsChecks {
  private DrmGfxMetricsChecks() {}

  static void run(MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean pass;
      try {
        pass = checks(t, b);
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "drm gfx metrics", e);
        b.append(' ').append(e);
        pass = false;
      }
      final boolean ok = pass;
      t.runOnUiThread(() -> t.check("DRM framework, gain maps, hardware renderers, media metrics", ok, b.toString()));
    }).start();
  }

  static RenderNode halves(int w, int h) {
    RenderNode n = new RenderNode("halves");
    n.setPosition(0, 0, w, h);
    RecordingCanvas c = n.beginRecording();
    android.graphics.Paint p = new android.graphics.Paint();
    p.setColor(Color.RED);
    c.drawRect(0, 0, w / 2f, h, p);
    p.setColor(Color.GREEN);
    c.drawRect(w / 2f, 0, w, h, p);
    n.endRecording();
    return n;
  }

  @SuppressWarnings("deprecation")
  static boolean checks(MainActivity t, StringBuilder b) throws Exception {
    // DRM: no plugins, so nothing is handled, and processing reports an error event
    DrmManagerClient drm = new DrmManagerClient(t);
    CountDownLatch errorHeard = new CountDownLatch(1);
    int[] errorType = {0};
    drm.setOnErrorListener((client, event) -> { errorType[0] = event.getType(); errorHeard.countDown(); });
    DrmInfo info = new DrmInfo(DrmInfoRequest.TYPE_REGISTRATION_INFO, new byte[] {1, 2, 3}, "application/vnd.test");
    info.put("k", "v");
    boolean drmOk = drm.getAvailableDrmEngines().length == 0 && drm.getAvailableDrmSupportInfo().isEmpty()
        && !drm.canHandle("/sdcard/a.dcf", "application/vnd.oma.drm.message") && drm.checkRightsStatus("/sdcard/a.dcf") == -1
        && drm.getDrmObjectType("/sdcard/a.dcf", null) == -1 && "".equals(drm.getOriginalMimeType("/sdcard/a.dcf"))
        && drm.getConstraints("/sdcard/a.dcf", DrmStore.Action.PLAY) == null && drm.getMetadata("/sdcard/a.dcf") == null
        && drm.removeRights("/sdcard/a.dcf") == Integer.MIN_VALUE && drm.openConvertSession("application/vnd.oma.drm.message") == -1
        && drm.acquireDrmInfo(new DrmInfoRequest(DrmInfoRequest.TYPE_REGISTRATION_INFO, "application/vnd.test")) == null
        && drm.processDrmInfo(info) == DrmManagerClient.ERROR_NONE && errorHeard.await(3, TimeUnit.SECONDS)
        && errorType[0] == DrmErrorEvent.TYPE_PROCESS_DRM_INFO_FAILED;
    DrmSupportInfo si = new DrmSupportInfo();
    si.addMimeType("video/x");
    si.addFileSuffix(".x");
    si.setDescription("engine");
    Iterator<String> mimes = si.getMimeTypeIterator();
    drmOk &= mimes.hasNext() && "video/x".equals(mimes.next()) && "engine".equals(si.getDescriprition()) && "v".equals(info.get("k"))
        && info.getInfoType() == DrmInfoRequest.TYPE_REGISTRATION_INFO && DrmEvent.TYPE_ALL_RIGHTS_REMOVED == 1001;
    drm.close();
    b.append("drm:").append(drmOk).append(errorType[0]);

    // gain maps: Skia's defaults, the setters' limits, copies and parcels
    Bitmap contents = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888);
    Gainmap g = new Gainmap(contents);
    boolean gainOk = java.util.Arrays.equals(g.getRatioMax(), new float[] {2, 2, 2}) && java.util.Arrays.equals(g.getGamma(), new float[] {1, 1, 1})
        && g.getDisplayRatioForFullHdr() == 2f && g.getMinDisplayRatioForHdrTransition() == 1f && g.getGainmapContents() == contents;
    g.setRatioMin(0.5f, 0.6f, 0.7f);
    g.setEpsilonHdr(0.01f, 0.02f, 0.03f);
    g.setDisplayRatioForFullHdr(3f);
    boolean refused = false;
    try { g.setMinDisplayRatioForHdrTransition(0.5f); } catch (IllegalArgumentException e) { refused = true; }
    Gainmap copy = new Gainmap(g, Bitmap.createBitmap(2, 2, Bitmap.Config.ALPHA_8));
    Parcel p = Parcel.obtain();
    g.writeToParcel(p, 0);
    p.setDataPosition(0);
    Gainmap back = Gainmap.CREATOR.createFromParcel(p);
    p.recycle();
    gainOk &= refused && java.util.Arrays.equals(copy.getRatioMin(), new float[] {0.5f, 0.6f, 0.7f}) && copy.getDisplayRatioForFullHdr() == 3f
        && java.util.Arrays.equals(back.getEpsilonHdr(), new float[] {0.01f, 0.02f, 0.03f}) && back.getGainmapContents().getWidth() == 4;
    contents.setGainmap(g);
    gainOk &= contents.hasGainmap();
    b.append(" gainmap:").append(gainOk);

    // a hardware renderer drawing a node into an image reader's surface
    ImageReader reader = ImageReader.newInstance(8, 8, PixelFormat.RGBA_8888, 2);
    HardwareRenderer renderer = new HardwareRenderer();
    renderer.setSurface(reader.getSurface());
    renderer.setContentRoot(halves(8, 8));
    renderer.setLightSourceGeometry(4, 0, 600, 20);
    renderer.setLightSourceAlpha(0.1f, 0.2f);
    CountDownLatch committed = new CountDownLatch(1);
    int sync = renderer.createRenderRequest().setVsyncTime(System.nanoTime()).setFrameCommitCallback(Runnable::run, committed::countDown).syncAndDraw();
    Image image = reader.acquireLatestImage();
    boolean surfaceOk = sync == HardwareRenderer.SYNC_OK && committed.await(1, TimeUnit.SECONDS) && image != null;
    if (image != null) {
      ByteBuffer buf = image.getPlanes()[0].getBuffer();
      int stride = image.getPlanes()[0].getRowStride();
      int left = buf.get(4 * stride + 4 * 1) & 0xff, right = buf.get(4 * stride + 4 * 6 + 1) & 0xff;   // red of (1,4), green of (6,4)
      surfaceOk &= left == 255 && right == 255;
      image.close();
    }
    renderer.stop();
    surfaceOk &= renderer.createRenderRequest().syncAndDraw() == HardwareRenderer.SYNC_CONTEXT_IS_STOPPED;
    renderer.destroy();
    reader.close();
    b.append(" renderer:").append(surfaceOk).append(sync);

    // a hardware buffer renderer, turned 180 degrees
    HardwareBuffer buffer = HardwareBuffer.create(8, 8, HardwareBuffer.RGBA_8888, 1,
        HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE | HardwareBuffer.USAGE_GPU_COLOR_OUTPUT);
    HardwareBufferRenderer hbr = new HardwareBufferRenderer(buffer);
    hbr.setContentRoot(halves(8, 8));
    CountDownLatch drawn = new CountDownLatch(1);
    int[] status = {-1};
    hbr.obtainRenderRequest().setBufferTransform(SurfaceControl.BUFFER_TRANSFORM_ROTATE_180)
        .draw(Runnable::run, r -> { status[0] = r.getStatus(); drawn.countDown(); });
    Bitmap out = Bitmap.wrapHardwareBuffer(buffer, null).copy(Bitmap.Config.ARGB_8888, false);
    boolean bufferOk = drawn.await(1, TimeUnit.SECONDS) && status[0] == HardwareBufferRenderer.RenderResult.SUCCESS
        && out.getPixel(1, 4) == Color.GREEN && out.getPixel(6, 4) == Color.RED;
    hbr.close();
    boolean closed = false;
    try { hbr.obtainRenderRequest().draw(Runnable::run, r -> { }); } catch (IllegalStateException e) { closed = true; }
    bufferOk &= hbr.isClosed() && closed;
    b.append(" buffer:").append(bufferOk).append(status[0]).append('/').append(Integer.toHexString(out.getPixel(1, 4)))
        .append('/').append(Integer.toHexString(out.getPixel(6, 4)));

    // media metrics: sessions with their ids, reports, builders and parcels
    MediaMetricsManager mm = t.getSystemService(MediaMetricsManager.class);
    PlaybackSession ps = mm.createPlaybackSession();
    LogSessionId id = ps.getSessionId();
    PlaybackMetrics metrics = new PlaybackMetrics.Builder().setMediaDurationMillis(1000).setStreamSource(PlaybackMetrics.STREAM_SOURCE_NETWORK)
        .setPlaybackType(PlaybackMetrics.PLAYBACK_TYPE_VOD).setVideoFramesDropped(3).addExperimentId(7).build();
    ps.reportPlaybackMetrics(metrics);
    ps.reportPlaybackStateEvent(new PlaybackStateEvent.Builder().setState(PlaybackStateEvent.STATE_PLAYING).setTimeSinceCreatedMillis(5).build());
    ps.reportTrackChangeEvent(new TrackChangeEvent.Builder(TrackChangeEvent.TRACK_TYPE_VIDEO).setTrackState(TrackChangeEvent.TRACK_STATE_ON)
        .setWidth(640).setHeight(360).setBitrate(1000).build());
    Parcel mp = Parcel.obtain();
    metrics.writeToParcel(mp, 0);
    mp.setDataPosition(0);
    PlaybackMetrics m2 = PlaybackMetrics.CREATOR.createFromParcel(mp);
    mp.recycle();
    boolean metricsOk = id.getStringId().length() == 16 && !id.equals(mm.createRecordingSession().getSessionId())
        && m2.equals(metrics) && m2.getVideoFramesDropped() == 3 && m2.getExperimentIds()[0] == 7
        && m2.getStreamSource() == PlaybackMetrics.STREAM_SOURCE_NETWORK && metrics.getMediaDurationMillis() == 1000;
    ps.close();
    android.media.metrics.EditingEndedEvent ee = new android.media.metrics.EditingEndedEvent.Builder(
        android.media.metrics.EditingEndedEvent.FINAL_STATE_SUCCEEDED).setFinalProgressPercent(100)
        .addInputMediaItemInfo(new android.media.metrics.MediaItemInfo.Builder().setDurationMillis(2000).setContainerMimeType("video/mp4").build())
        .build();
    metricsOk &= ee.getFinalState() == android.media.metrics.EditingEndedEvent.FINAL_STATE_SUCCEEDED && ee.getInputMediaItemInfos().size() == 1
        && ee.getInputMediaItemInfos().get(0).getDurationMillis() == 2000 && ee.getFinalProgressPercent() == 100;
    b.append(" metrics:").append(metricsOk);
    return drmOk && gainOk && surfaceOk && bufferOk && metricsOk;
  }
}
