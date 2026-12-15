package android.media;

import android.os.Handler;
import android.os.Looper;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import org.teavm.jso.JSBody;
import org.teavm.jso.typedarrays.Int8Array;

/**
 * Recording to a file with the browser's MediaRecorder: the page's microphone (which asks the user first) and video
 * drawn into a canvas of the video size, from the camera (the legacy camera the app unlocked and gave to setCamera,
 * else the first camera, opened for the recording) or from the recorder's surface (getSurface, or a persistent input
 * surface), which camera2 sessions, MediaCodec-style producers and canvases draw into. The container and codecs are
 * the closest the browser records: MPEG-4 with H.264/AAC where it can, else WebM with VP8/Opus, or Ogg/Opus for audio
 * (AMR and 3GP are not recorded by browsers); MediaPlayer plays them back. stop() writes the file.
 */
public class MediaRecorder implements AudioRouting, AudioRecordingMonitor, MicrophoneDirection {
  public static final int MEDIA_ERROR_SERVER_DIED = 100;
  public static final int MEDIA_RECORDER_ERROR_UNKNOWN = 1;
  public static final int MEDIA_RECORDER_INFO_MAX_DURATION_REACHED = 800;
  public static final int MEDIA_RECORDER_INFO_MAX_FILESIZE_APPROACHING = 802;
  public static final int MEDIA_RECORDER_INFO_MAX_FILESIZE_REACHED = 801;
  public static final int MEDIA_RECORDER_INFO_NEXT_OUTPUT_FILE_STARTED = 803;
  public static final int MEDIA_RECORDER_INFO_UNKNOWN = 1;

  public final class AudioSource {
    private AudioSource() {}
    public static final int DEFAULT = 0, MIC = 1, VOICE_UPLINK = 2, VOICE_DOWNLINK = 3, VOICE_CALL = 4, CAMCORDER = 5, VOICE_RECOGNITION = 6,
        VOICE_COMMUNICATION = 7, REMOTE_SUBMIX = 8, UNPROCESSED = 9, VOICE_PERFORMANCE = 10;
  }
  public final class VideoSource {
    private VideoSource() {}
    public static final int DEFAULT = 0, CAMERA = 1, SURFACE = 2;
  }
  public final class OutputFormat {
    private OutputFormat() {}
    public static final int DEFAULT = 0, THREE_GPP = 1, MPEG_4 = 2, RAW_AMR = 3, AMR_NB = 3, AMR_WB = 4, AAC_ADTS = 6, MPEG_2_TS = 8, WEBM = 9, OGG = 11;
  }
  public final class AudioEncoder {
    private AudioEncoder() {}
    public static final int DEFAULT = 0, AMR_NB = 1, AMR_WB = 2, AAC = 3, HE_AAC = 4, AAC_ELD = 5, VORBIS = 6, OPUS = 7;
  }
  public final class VideoEncoder {
    private VideoEncoder() {}
    public static final int DEFAULT = 0, H263 = 1, H264 = 2, MPEG_4_SP = 3, VP8 = 4, HEVC = 5, VP9 = 6, DOLBY_VISION = 7, AV1 = 8;
  }
  public final class MetricsConstants {
    private MetricsConstants() {}
    public static final String AUDIO_BITRATE = "android.media.mediarecorder.audio-bitrate";
    public static final String AUDIO_CHANNELS = "android.media.mediarecorder.audio-channels";
    public static final String AUDIO_SAMPLERATE = "android.media.mediarecorder.audio-samplerate";
    public static final String AUDIO_TIMESCALE = "android.media.mediarecorder.audio-timescale";
    public static final String CAPTURE_FPS = "android.media.mediarecorder.capture-fps";
    public static final String CAPTURE_FPS_ENABLE = "android.media.mediarecorder.capture-fpsenable";
    public static final String FRAMERATE = "android.media.mediarecorder.frame-rate";
    public static final String HEIGHT = "android.media.mediarecorder.height";
    public static final String MOVIE_TIMESCALE = "android.media.mediarecorder.movie-timescale";
    public static final String ROTATION = "android.media.mediarecorder.rotation";
    public static final String VIDEO_BITRATE = "android.media.mediarecorder.video-bitrate";
    public static final String VIDEO_IFRAME_INTERVAL = "android.media.mediarecorder.video-iframe-interval";
    public static final String VIDEO_LEVEL = "android.media.mediarecorder.video-encoder-level";
    public static final String VIDEO_PROFILE = "android.media.mediarecorder.video-encoder-profile";
    public static final String VIDEO_TIMESCALE = "android.media.mediarecorder.video-timescale";
    public static final String WIDTH = "android.media.mediarecorder.width";
  }
  public interface OnErrorListener { void onError(MediaRecorder mr, int what, int extra); }
  public interface OnInfoListener { void onInfo(MediaRecorder mr, int what, int extra); }

  public static final int getAudioSourceMax() { return AudioSource.VOICE_PERFORMANCE; }

  // the recorder's states (as AOSP's MediaRecorder state diagram)
  private static final int INITIAL = 0, INITIALIZED = 1, CONFIGURED = 2, PREPARED = 3, RECORDING = 4, PAUSED = 5, RELEASED = 6;
  private int mState = INITIAL;
  private int mAudioSource = -1, mVideoSource = -1, mOutputFormat = -1, mAudioEncoder = -1, mVideoEncoder = -1;
  private int mSampleRate = 44100, mChannels = 1, mBitRate = 0, mMaxDurationMs, mVideoWidth = 176, mVideoHeight = 144, mVideoFrameRate = 30, mOrientation;
  private int mVideoBitRate = 192000;
  private android.hardware.Camera mCamera;
  private MediaCodec.PersistentSurface mInputSurface;
  /** the video's canvas (a page canvas the browser records), the surface feeding it, the camera opened for the recording */
  private org.teavm.jso.JSObject mCanvas;
  private android.view.Surface mSurface;
  private VideoConsumer mConsumer;
  private int mOwnHost;
  private String mOwnCameraId;
  private long mMaxFileSize;
  private String mPath;
  private a2w.jdk.FileDescriptor mFd;
  private File mNextFile;
  private int mId;
  private boolean mPrivacySensitive, mLimitReached;
  private OnErrorListener mOnError;
  private OnInfoListener mOnInfo;
  private final Handler mHandler;
  private AudioDeviceInfo mPreferredDevice;
  private android.media.metrics.LogSessionId mLogSessionId = android.media.metrics.LogSessionId.LOG_SESSION_ID_NONE;
  private final int mSessionId;
  private static int sNextSession = 3001;

  @Deprecated public MediaRecorder() { this(null); }
  public MediaRecorder(android.content.Context context) {
    Looper l = Looper.myLooper();
    mHandler = new Handler(l != null ? l : Looper.getMainLooper());
    synchronized (MediaRecorder.class) { mSessionId = sNextSession++; }
  }
  private void check(boolean ok, String what) { if (!ok) throw new IllegalStateException(what + " called in an invalid state: " + mState); }

  // ---------------------------------------------------------------- configuration
  public void setAudioSource(int audioSource) throws IllegalStateException {
    check(mState == INITIAL || mState == INITIALIZED, "setAudioSource");
    if (audioSource < AudioSource.DEFAULT || audioSource > getAudioSourceMax()) throw new IllegalArgumentException("Invalid audio source " + audioSource);
    mAudioSource = audioSource;
    mState = INITIALIZED;
  }
  public void setVideoSource(int videoSource) throws IllegalStateException {
    check(mState == INITIAL || mState == INITIALIZED, "setVideoSource");
    if (videoSource < VideoSource.DEFAULT || videoSource > VideoSource.SURFACE) throw new IllegalArgumentException("Invalid video source");
    mVideoSource = videoSource;
    mState = INITIALIZED;
  }
  @Deprecated public void setCamera(android.hardware.Camera c) { mCamera = c; }
  public void setPrivacySensitive(boolean privacySensitive) { mPrivacySensitive = privacySensitive; }
  public boolean isPrivacySensitive() { return mPrivacySensitive || mAudioSource == AudioSource.CAMCORDER || mAudioSource == AudioSource.VOICE_COMMUNICATION; }
  public void setOutputFormat(int outputFormat) throws IllegalStateException {
    check(mState == INITIALIZED, "setOutputFormat");
    mOutputFormat = outputFormat;
    mState = CONFIGURED;
  }
  public void setAudioEncoder(int audioEncoder) throws IllegalStateException { check(mState == CONFIGURED, "setAudioEncoder"); mAudioEncoder = audioEncoder; }
  public void setVideoEncoder(int videoEncoder) throws IllegalStateException { check(mState == CONFIGURED, "setVideoEncoder"); mVideoEncoder = videoEncoder; }
  public void setVideoSize(int width, int height) throws IllegalStateException {
    check(mState == CONFIGURED, "setVideoSize");
    if (width <= 0 || height <= 0) throw new IllegalArgumentException("Video size is not positive");
    mVideoWidth = width; mVideoHeight = height;
  }
  public void setVideoFrameRate(int rate) throws IllegalStateException {
    check(mState == CONFIGURED, "setVideoFrameRate");
    if (rate <= 0) throw new IllegalArgumentException("Video frame rate is not positive");
    mVideoFrameRate = rate;
  }
  public void setVideoEncodingBitRate(int bitRate) {
    if (bitRate <= 0) throw new IllegalArgumentException("Video encoding bit rate is not positive");
    mVideoBitRate = bitRate;
  }
  public void setVideoEncodingProfileLevel(int profile, int level) {}
  public void setCaptureRate(double fps) {}
  public void setOrientationHint(int degrees) {
    if (degrees != 0 && degrees != 90 && degrees != 180 && degrees != 270) throw new IllegalArgumentException("Unsupported angle: " + degrees);
    mOrientation = degrees;
  }
  public void setLocation(float latitude, float longitude) {
    if (latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180) throw new IllegalArgumentException("Latitude or longitude out of range");
  }
  public void setMaxDuration(int maxDurationMs) throws IllegalArgumentException { mMaxDurationMs = Math.max(0, maxDurationMs); }
  public void setMaxFileSize(long maxFilesizeBytes) throws IllegalArgumentException { mMaxFileSize = Math.max(0, maxFilesizeBytes); }
  public void setAudioSamplingRate(int samplingRate) {
    if (samplingRate <= 0) throw new IllegalArgumentException("Audio sampling rate is not positive");
    mSampleRate = samplingRate;
  }
  public void setAudioChannels(int numChannels) {
    if (numChannels <= 0) throw new IllegalArgumentException("Number of channels is not positive");
    mChannels = numChannels;
  }
  public void setAudioEncodingBitRate(int bitRate) {
    if (bitRate <= 0) throw new IllegalArgumentException("Audio encoding bit rate is not positive");
    mBitRate = bitRate;
  }
  public void setProfile(CamcorderProfile profile) {
    setOutputFormat(profile.fileFormat);
    setVideoFrameRate(profile.videoFrameRate);
    setVideoSize(profile.videoFrameWidth, profile.videoFrameHeight);
    setVideoEncodingBitRate(profile.videoBitRate);
    setVideoEncoder(profile.videoCodec);
    if (profile.quality >= CamcorderProfile.QUALITY_TIME_LAPSE_LOW && profile.quality <= CamcorderProfile.QUALITY_TIME_LAPSE_QVGA) {
      // nothing more: setCaptureRate() makes it a time lapse
    } else {
      setAudioEncodingBitRate(profile.audioBitRate);
      setAudioChannels(profile.audioChannels);
      setAudioSamplingRate(profile.audioSampleRate);
      setAudioEncoder(profile.audioCodec);
    }
  }
  public void setAudioProfile(EncoderProfiles.AudioProfile profile) {
    setAudioEncodingBitRate(profile.getBitrate());
    setAudioChannels(profile.getChannels());
    setAudioSamplingRate(profile.getSampleRate());
    setAudioEncoder(profile.getCodec());
  }
  public void setVideoProfile(EncoderProfiles.VideoProfile profile) {
    setVideoFrameRate(profile.getFrameRate());
    setVideoSize(profile.getWidth(), profile.getHeight());
    setVideoEncodingBitRate(profile.getBitrate());
    setVideoEncoder(profile.getCodec());
  }
  public void setOutputFile(a2w.jdk.FileDescriptor fd) throws IllegalStateException { mFd = fd; mPath = null; }
  public void setOutputFile(File file) { mPath = file.getAbsolutePath(); mFd = null; }
  public void setOutputFile(String path) throws IllegalStateException { mPath = path; mFd = null; }
  /** (API 11-15) the time lapse auxiliary output, which AOSP's release of the call already ignored */
  @Deprecated public void setAuxiliaryOutputFile(a2w.jdk.FileDescriptor fd) { }
  @Deprecated public void setAuxiliaryOutputFile(String path) { }
  public void setNextOutputFile(a2w.jdk.FileDescriptor fd) throws IOException { throw new IOException("setNextOutputFile: not supported"); }
  public void setNextOutputFile(File file) throws IOException { mNextFile = file; }
  public void setPreviewDisplay(android.view.Surface sv) {}
  public void setInputSurface(android.view.Surface surface) {
    if (!(surface instanceof MediaCodec.PersistentSurface)) throw new IllegalArgumentException("not a PersistentSurface");
    mInputSurface = (MediaCodec.PersistentSurface) surface;
  }
  /** the surface the video is drawn into (a surface source, once prepared) */
  public android.view.Surface getSurface() {
    if (mVideoSource != VideoSource.SURFACE || (mState != PREPARED && mState != RECORDING && mState != PAUSED) || mSurface == null) {
      throw new IllegalStateException("failed to get surface");
    }
    return mSurface;
  }

  /** the recorder's surface's consumer: each frame drawn into the video's canvas */
  final class VideoConsumer implements android.view.Surface.A2wConsumer {
    private android.graphics.Bitmap mFrame;
    boolean active = true;
    @Override public android.graphics.Canvas lock(int width, int height) {
      if (mFrame == null) mFrame = android.graphics.Bitmap.createBitmap(mVideoWidth, mVideoHeight, android.graphics.Bitmap.Config.ARGB_8888);
      return new android.graphics.Canvas(mFrame);
    }
    @Override public void post(android.graphics.Canvas c, long timestampNs) {
      if (active && mFrame != null && mCanvas != null) mrDraw(mCanvas, mFrame.a2wImage());
    }
    @Override public boolean valid() { return active; }
    @Override public int[] info() { return new int[] {mVideoWidth, mVideoHeight, 0x22, 2}; }
  }
  public void setOnErrorListener(OnErrorListener l) { mOnError = l; }
  public void setOnInfoListener(OnInfoListener l) { mOnInfo = l; }

  // ---------------------------------------------------------------- recording
  /** the browser format nearest the requested container and codec */
  private String videoMime() {
    boolean audio = mAudioSource >= 0;
    boolean webm = mOutputFormat == OutputFormat.WEBM || mVideoEncoder == VideoEncoder.VP8 || mVideoEncoder == 7;
    String[] mp4 = audio ? new String[] {"video/mp4;codecs=avc1.42E01E,mp4a.40.2", "video/mp4;codecs=avc1,mp4a.40.2", "video/mp4"}
        : new String[] {"video/mp4;codecs=avc1.42E01E", "video/mp4;codecs=avc1", "video/mp4"};
    String[] wm = audio ? new String[] {"video/webm;codecs=vp8,opus", "video/webm;codecs=vp9,opus", "video/webm"}
        : new String[] {"video/webm;codecs=vp8", "video/webm;codecs=vp9", "video/webm"};
    String[][] order = webm ? new String[][] {wm, mp4} : new String[][] {mp4, wm};
    for (String[] l : order) for (String m : l) if (mimeSupported(m)) return m;
    return "";
  }
  private String mime() {
    boolean aac = mOutputFormat == OutputFormat.MPEG_4 || mOutputFormat == OutputFormat.AAC_ADTS || mAudioEncoder == AudioEncoder.AAC
        || mAudioEncoder == AudioEncoder.HE_AAC || mAudioEncoder == AudioEncoder.AAC_ELD;
    String[] wanted = mOutputFormat == OutputFormat.OGG ? new String[] {"audio/ogg;codecs=opus", "audio/webm;codecs=opus"}
        : mOutputFormat == OutputFormat.WEBM ? new String[] {"audio/webm;codecs=opus", "audio/ogg;codecs=opus"}
        : aac ? new String[] {"audio/mp4;codecs=mp4a.40.2", "audio/mp4", "audio/webm;codecs=opus", "audio/ogg;codecs=opus"}
        : new String[] {"audio/webm;codecs=opus", "audio/ogg;codecs=opus", "audio/mp4"};
    for (String m : wanted) if (mimeSupported(m)) return m;
    return "";
  }
  public void prepare() throws IOException, IllegalStateException {
    check(mState == CONFIGURED, "prepare");
    if (mPath == null && mFd == null) throw new IOException("No valid output file");
    if (mAudioSource < 0 && mVideoSource < 0) throw new IOException("prepare failed: no audio or video source");
    android.app.Application app = a2w.ActivityThread.application();
    if (mAudioSource >= 0) {
      if (app != null && app.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
        throw new IOException("prepare failed: RECORD_AUDIO not granted");
      }
      if (!AudioRecord.micAvailable()) throw new IOException("prepare failed: no microphone");
    }
    if (!recorderAvailable()) throw new IOException("prepare failed.");
    if (mVideoSource >= 0) {
      if (mVideoSource != VideoSource.SURFACE) {
        // the camera: the app's (unlocked) legacy camera, else the first camera, opened at start
        if (mCamera != null) {
          if (mCamera.a2w$recordingHost() <= 0) throw new IOException("prepare failed: the camera is not unlocked");
        } else {
          if (app != null && app.checkSelfPermission(android.Manifest.permission.CAMERA) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            throw new IOException("prepare failed: CAMERA not granted");
          }
          if (android.hardware.camera2.impl.A2wCameras.cameras().isEmpty()) throw new IOException("prepare failed: no camera");
        }
      }
      if (videoMime().isEmpty()) throw new IOException("prepare failed: the browser records no video");
      mCanvas = mrCanvas(mVideoWidth, mVideoHeight);
      if (mVideoSource == VideoSource.SURFACE) {
        mConsumer = new VideoConsumer();
        if (mInputSurface != null) {
          mInputSurface.a2w$recorder = mConsumer;
          mSurface = mInputSurface;
        } else {
          mSurface = android.view.Surface.a2w$forConsumer(mConsumer, "MediaRecorder");
        }
      }
    }
    if (mPath != null) {
      File f = new File(mPath);
      if (f.getParentFile() != null && !f.getParentFile().isDirectory()) throw new IOException(mPath + ": open failed: ENOENT (No such file or directory)");
    }
    mState = PREPARED;
  }
  public void start() throws IllegalStateException {
    check(mState == PREPARED, "start");
    mLimitReached = false;
    if (mVideoSource < 0) {
      mId = mrStart(mime(), mBitRate, mChannels, mSampleRate);
    } else {
      if (mVideoSource != VideoSource.SURFACE) {
        int host;
        if (mCamera != null) {
          host = mCamera.a2w$recordingHost();
          if (host <= 0) throw new RuntimeException("start failed.");
        } else {
          host = openCamera();
          if (host <= 0) throw new RuntimeException("start failed.");
        }
        mrFeed(mCanvas, host);
      }
      mId = mrStartAV(videoMime(), mBitRate, mVideoBitRate, mChannels, mSampleRate, mAudioSource >= 0, mCanvas, mVideoFrameRate);
    }
    mState = RECORDING;
    notifyRecordingCallbacks();
    if (mMaxDurationMs > 0) mHandler.postDelayed(mDurationLimit, mMaxDurationMs);
    if (mMaxFileSize > 0) mHandler.postDelayed(mSizeLimit, 250);
  }
  /** the first camera, for the recording (a camera client of its own: it fails while the camera is in use) */
  private int openCamera() {
    java.util.List<android.hardware.camera2.impl.A2wCameras.Info> cams = android.hardware.camera2.impl.A2wCameras.cameras();
    if (cams.isEmpty()) return 0;
    android.hardware.camera2.impl.A2wCameras.Info c = cams.get(0);
    if (!android.hardware.camera2.CameraManager.a2w$claim(c.id, this, () -> {
      // another client took the camera: the recording has no video from now on
      int h = mOwnHost; mOwnHost = 0; mOwnCameraId = null;
      if (h > 0) a2w.CameraHost.stop(h);
      if (mOnError != null) mHandler.post(() -> { if (mOnError != null) mOnError.onError(this, MEDIA_ERROR_SERVER_DIED, 0); });
    }, false)) return 0;
    String r = a2w.CameraHost.start(c.index, Math.max(mVideoWidth, 320), Math.max(mVideoHeight, 240), Math.max(mVideoFrameRate, 15));
    int id = 0;
    try { if (r != null && !r.isEmpty()) id = new org.json.JSONObject(r).getInt("id"); } catch (org.json.JSONException e) { }
    if (id <= 0) { android.hardware.camera2.CameraManager.a2w$release(c.id, this); return 0; }
    mOwnHost = id;
    mOwnCameraId = c.id;
    return id;
  }
  /** the video's end: the feed stops, the camera opened for it closes, the surface takes no more frames */
  private void endVideo() {
    if (mCanvas != null) mrUnfeed(mCanvas);
    if (mOwnHost > 0) {
      a2w.CameraHost.stop(mOwnHost);
      android.hardware.camera2.CameraManager.a2w$release(mOwnCameraId, this);
      mOwnHost = 0;
      mOwnCameraId = null;
    }
    if (mConsumer != null) mConsumer.active = false;
    if (mInputSurface != null && mInputSurface.a2w$recorder == mConsumer) mInputSurface.a2w$recorder = null;
    mConsumer = null;
    if (mSurface != null && mSurface != mInputSurface) mSurface.release();
    mSurface = null;
    mCanvas = null;
  }
  private final Runnable mDurationLimit = () -> {
    if (mState != RECORDING && mState != PAUSED) return;
    limit(MEDIA_RECORDER_INFO_MAX_DURATION_REACHED);
  };
  private final Runnable mSizeLimit = new Runnable() {
    @Override public void run() {
      if (mState != RECORDING && mState != PAUSED || mLimitReached) return;
      double size = mrSize(mId);
      if (size >= mMaxFileSize) { limit(MEDIA_RECORDER_INFO_MAX_FILESIZE_REACHED); return; }
      mHandler.postDelayed(this, 250);
    }
  };
  /** a limit was reached: the recording stops (the file is written by stop()) and the info listener hears it */
  private void limit(int what) {
    if (mLimitReached) return;
    mLimitReached = true;
    mrFinish(mId);
    if (mCanvas != null) mrUnfeed(mCanvas);
    if (mOnInfo != null) mOnInfo.onInfo(this, what, 0);
  }
  public void pause() throws IllegalStateException {
    check(mState == RECORDING || mState == PAUSED, "pause");
    if (mState == RECORDING) { mrPause(mId, true); mState = PAUSED; }
  }
  public void resume() throws IllegalStateException {
    check(mState == RECORDING || mState == PAUSED, "resume");
    if (mState == PAUSED) { mrPause(mId, false); mState = RECORDING; }
  }
  /** ends the recording and writes the file (a RuntimeException when nothing was recorded, as on a device) */
  public void stop() throws IllegalStateException {
    check(mState == RECORDING || mState == PAUSED, "stop");
    mHandler.removeCallbacks(mDurationLimit);
    mHandler.removeCallbacks(mSizeLimit);
    mrFinish(mId);
    endVideo();
    for (int waited = 0; !mrDone(mId) && waited < 10000; waited += 10) {
      try { Thread.sleep(10); } catch (InterruptedException e) { Thread.currentThread().interrupt(); break; }
    }
    Int8Array data = mrDone(mId) ? mrBytes(mId) : null;
    int id = mId;
    mId = 0;
    mState = INITIAL;
    mAudioSource = mVideoSource = mOutputFormat = mAudioEncoder = mVideoEncoder = -1;
    notifyRecordingCallbacks();
    if (data == null || data.getLength() == 0) {
      mrRelease(id);
      throw new RuntimeException("stop failed.");
    }
    byte[] bytes = new byte[data.getLength()];
    for (int i = 0; i < bytes.length; i++) bytes[i] = data.get(i);
    mrRelease(id);
    String path = mPath != null ? mPath : mFd != null ? mFd.path : null;
    if (path == null) throw new RuntimeException("stop failed: the output descriptor is not a file");
    try (java.io.FileOutputStream out = new java.io.FileOutputStream(path)) {
      out.write(bytes);
    } catch (IOException e) {
      throw new RuntimeException("stop failed: " + e.getMessage());
    }
  }
  public void reset() {
    if (mId != 0) { mrFinish(mId); mrRelease(mId); mId = 0; }
    endVideo();
    mCamera = null;
    mInputSurface = null;
    mVideoWidth = 176; mVideoHeight = 144; mVideoFrameRate = 30; mVideoBitRate = 192000;
    mHandler.removeCallbacks(mDurationLimit);
    mHandler.removeCallbacks(mSizeLimit);
    mState = INITIAL;
    mAudioSource = mVideoSource = mOutputFormat = mAudioEncoder = mVideoEncoder = -1;
    mPath = null;
    mFd = null;
  }
  public void release() {
    reset();
    mState = RELEASED;
  }
  @Override protected void finalize() { release(); }
  /** the peak sample level (0..32767) of the input lately */
  public int getMaxAmplitude() throws IllegalStateException {
    check(mState == RECORDING || mState == PAUSED || mState == PREPARED, "getMaxAmplitude");
    return mId == 0 ? 0 : mrAmplitude(mId);
  }
  public android.os.PersistableBundle getMetrics() {
    android.os.PersistableBundle b = new android.os.PersistableBundle();
    b.putInt(MetricsConstants.AUDIO_SAMPLERATE, mSampleRate);
    b.putInt(MetricsConstants.AUDIO_CHANNELS, mChannels);
    b.putInt(MetricsConstants.AUDIO_BITRATE, mBitRate);
    b.putInt(MetricsConstants.ROTATION, mOrientation);
    if (mVideoSource >= 0) {
      b.putInt(MetricsConstants.WIDTH, mVideoWidth);
      b.putInt(MetricsConstants.HEIGHT, mVideoHeight);
      b.putInt(MetricsConstants.FRAMERATE, mVideoFrameRate);
      b.putInt(MetricsConstants.VIDEO_BITRATE, mVideoBitRate);
    }
    return b;
  }

  // ---------------------------------------------------------------- devices and monitoring
  @Override public boolean setPreferredDevice(AudioDeviceInfo deviceInfo) {
    if (deviceInfo != null && !deviceInfo.isSource()) return false;
    mPreferredDevice = deviceInfo;
    return true;
  }
  @Override public AudioDeviceInfo getPreferredDevice() { return mPreferredDevice; }
  @Override public AudioDeviceInfo getRoutedDevice() { return mState == RECORDING || mState == PAUSED ? AudioDeviceInfo.microphone() : null; }
  private final ArrayList<AudioRouting.OnRoutingChangedListener> mRoutingListeners = new ArrayList<>();
  @Override public void addOnRoutingChangedListener(AudioRouting.OnRoutingChangedListener listener, Handler handler) {
    if (listener != null && !mRoutingListeners.contains(listener)) mRoutingListeners.add(listener);
  }
  @Override public void removeOnRoutingChangedListener(AudioRouting.OnRoutingChangedListener listener) { mRoutingListeners.remove(listener); }
  public List<MicrophoneInfo> getActiveMicrophones() throws IOException {
    List<MicrophoneInfo> l = new ArrayList<>();
    if (mState == RECORDING || mState == PAUSED) l.add(MicrophoneInfo.builtIn());
    return l;
  }
  @Override public boolean setPreferredMicrophoneDirection(int direction) { return mState != RELEASED; }
  @Override public boolean setPreferredMicrophoneFieldDimension(float zoom) {
    if (zoom < -1 || zoom > 1) throw new IllegalArgumentException("Argument must fall between -1 & 1 (inclusive)");
    return mState != RELEASED;
  }
  private final ArrayList<Object[]> mRecordingCallbacks = new ArrayList<>();
  @Override public void registerAudioRecordingCallback(Executor executor, AudioManager.AudioRecordingCallback cb) {
    if (executor == null) throw new IllegalArgumentException("Illegal null Executor");
    if (cb == null) throw new IllegalArgumentException("Illegal null AudioRecordingCallback");
    mRecordingCallbacks.add(new Object[] {executor, cb});
  }
  @Override public void unregisterAudioRecordingCallback(AudioManager.AudioRecordingCallback cb) {
    if (cb == null) throw new IllegalArgumentException("Illegal null AudioRecordingCallback argument");
    mRecordingCallbacks.removeIf(e -> e[1] == cb);
  }
  private void notifyRecordingCallbacks() {
    final List<AudioRecordingConfiguration> configs = new ArrayList<>();
    AudioRecordingConfiguration c = getActiveRecordingConfiguration();
    if (c != null) configs.add(c);
    for (Object[] e : new ArrayList<>(mRecordingCallbacks)) ((Executor) e[0]).execute(() -> ((AudioManager.AudioRecordingCallback) e[1]).onRecordingConfigChanged(configs));
  }
  @Override public AudioRecordingConfiguration getActiveRecordingConfiguration() {
    if (mState != RECORDING && mState != PAUSED) return null;
    AudioFormat f = new AudioFormat.Builder().setSampleRate(mSampleRate).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
        .setChannelMask(mChannels == 2 ? AudioFormat.CHANNEL_IN_STEREO : AudioFormat.CHANNEL_IN_MONO).build();
    return AudioRecordingConfiguration.of(mSessionId, mAudioSource < 0 ? AudioSource.MIC : mAudioSource, f);
  }
  public void setLogSessionId(android.media.metrics.LogSessionId id) { if (id == null) throw new NullPointerException(); mLogSessionId = id; }
  public android.media.metrics.LogSessionId getLogSessionId() { return mLogSessionId; }

  // ---------------------------------------------------------------- the page
  @JSBody(script = "return typeof MediaRecorder !== 'undefined';") static native boolean recorderAvailable();
  @JSBody(params = "m", script = "return typeof MediaRecorder !== 'undefined' && MediaRecorder.isTypeSupported(m);") static native boolean mimeSupported(String m);
  @JSBody(params = {"mime", "bitrate", "ch", "rate"}, script = "return HW.audio.mrStart(mime, bitrate, ch, rate);") static native int mrStart(String mime, int bitrate, int channels, int rate);
  @JSBody(params = {"mime", "abps", "vbps", "ch", "rate", "audio", "canvas", "fps"},
      script = "return HW.audio.mrStartAV(mime, abps, vbps, ch, rate, audio, canvas, fps);")
  static native int mrStartAV(String mime, int audioBitrate, int videoBitrate, int channels, int rate, boolean audio, org.teavm.jso.JSObject canvas, int fps);
  @JSBody(params = {"w", "h"}, script = "return HW.audio.mrCanvas(w, h);") static native org.teavm.jso.JSObject mrCanvas(int w, int h);
  @JSBody(params = {"c", "img"}, script = "HW.audio.mrDraw(c, img);") static native void mrDraw(org.teavm.jso.JSObject canvas, org.teavm.jso.JSObject img);
  @JSBody(params = {"c", "host"}, script = "HW.audio.mrFeed(c, host);") static native void mrFeed(org.teavm.jso.JSObject canvas, int host);
  @JSBody(params = {"c"}, script = "HW.audio.mrUnfeed(c);") static native void mrUnfeed(org.teavm.jso.JSObject canvas);
  @JSBody(params = {"id", "p"}, script = "HW.audio.mrPause(id, p);") static native void mrPause(int id, boolean pause);
  @JSBody(params = "id", script = "HW.audio.mrFinish(id);") static native void mrFinish(int id);
  @JSBody(params = "id", script = "return HW.audio.mrDone(id);") static native boolean mrDone(int id);
  @JSBody(params = "id", script = "return HW.audio.mrBytes(id);") static native Int8Array mrBytes(int id);
  @JSBody(params = "id", script = "return HW.audio.mrSize(id);") static native double mrSize(int id);
  @JSBody(params = "id", script = "return HW.audio.mrAmplitude(id);") static native int mrAmplitude(int id);
  @JSBody(params = "id", script = "HW.audio.mrRelease(id);") static native void mrRelease(int id);
}
