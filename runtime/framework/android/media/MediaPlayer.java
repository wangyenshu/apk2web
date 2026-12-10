package android.media;

import a2w.Audio;
import a2w.Host;
import a2w.jdk.FileDescriptor;
import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * MediaPlayer on a page &lt;video&gt; element, which plays audio and video files and network streams (http, https).
 * Video frames are drawn into the display's surface (setDisplay / setSurface) each display frame. prepare() hands the
 * source to the browser and returns; prepareAsync() reports onPrepared when the browser has the media's metadata.
 */
public class MediaPlayer extends PlayerBase implements AudioRouting, VolumeAutomation {
  public static final int MEDIA_ERROR_IO = -1004;
  public static final int MEDIA_ERROR_MALFORMED = -1007;
  public static final int MEDIA_ERROR_NOT_VALID_FOR_PROGRESSIVE_PLAYBACK = 200;
  public static final int MEDIA_ERROR_SERVER_DIED = 100;
  public static final int MEDIA_ERROR_TIMED_OUT = -110;
  public static final int MEDIA_ERROR_UNKNOWN = 1;
  public static final int MEDIA_ERROR_UNSUPPORTED = -1010;
  public static final int MEDIA_INFO_AUDIO_NOT_PLAYING = 804;
  public static final int MEDIA_INFO_BAD_INTERLEAVING = 800;
  public static final int MEDIA_INFO_BUFFERING_END = 702;
  public static final int MEDIA_INFO_BUFFERING_START = 701;
  public static final int MEDIA_INFO_METADATA_UPDATE = 802;
  public static final int MEDIA_INFO_NOT_SEEKABLE = 801;
  public static final int MEDIA_INFO_STARTED_AS_NEXT = 2;
  public static final int MEDIA_INFO_SUBTITLE_TIMED_OUT = 902;
  public static final int MEDIA_INFO_UNKNOWN = 1;
  public static final int MEDIA_INFO_UNSUPPORTED_SUBTITLE = 901;
  public static final int MEDIA_INFO_VIDEO_NOT_PLAYING = 805;
  public static final int MEDIA_INFO_VIDEO_RENDERING_START = 3;
  public static final int MEDIA_INFO_VIDEO_TRACK_LAGGING = 700;
  public static final String MEDIA_MIMETYPE_TEXT_SUBRIP = "application/x-subrip";
  public static final int PREPARE_DRM_STATUS_PREPARATION_ERROR = 3;
  public static final int PREPARE_DRM_STATUS_PROVISIONING_NETWORK_ERROR = 1;
  public static final int PREPARE_DRM_STATUS_PROVISIONING_SERVER_ERROR = 2;
  public static final int PREPARE_DRM_STATUS_SUCCESS = 0;
  public static final int SEEK_CLOSEST = 3;
  public static final int SEEK_CLOSEST_SYNC = 2;
  public static final int SEEK_NEXT_SYNC = 1;
  public static final int SEEK_PREVIOUS_SYNC = 0;
  public static final int VIDEO_SCALING_MODE_SCALE_TO_FIT = 1;
  public static final int VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING = 2;
  static final int IDLE = 0, INITIALIZED = 1, PREPARING = 2, PREPARED = 3, STARTED = 4, PAUSED = 5, STOPPED = 6, COMPLETED = 7, ERROR = 8, END = 9;

  public interface OnPreparedListener { void onPrepared(MediaPlayer mp); }
  public interface OnCompletionListener { void onCompletion(MediaPlayer mp); }
  public interface OnErrorListener { boolean onError(MediaPlayer mp, int what, int extra); }
  public interface OnInfoListener { boolean onInfo(MediaPlayer mp, int what, int extra); }
  public interface OnSeekCompleteListener { void onSeekComplete(MediaPlayer mp); }
  public interface OnBufferingUpdateListener { void onBufferingUpdate(MediaPlayer mp, int percent); }
  public interface OnVideoSizeChangedListener { void onVideoSizeChanged(MediaPlayer mp, int width, int height); }
  public interface OnTimedTextListener { void onTimedText(MediaPlayer mp, TimedText text); }
  public interface OnSubtitleDataListener { void onSubtitleData(MediaPlayer mp, SubtitleData data); }
  public interface OnMediaTimeDiscontinuityListener { void onMediaTimeDiscontinuity(MediaPlayer mp, MediaTimestamp mts); }
  public interface OnTimedMetaDataAvailableListener { void onTimedMetaDataAvailable(MediaPlayer mp, TimedMetaData data); }
  public interface OnDrmConfigHelper { void onDrmConfig(MediaPlayer mp); }
  public interface OnDrmInfoListener { void onDrmInfo(MediaPlayer mp, DrmInfo drmInfo); }
  public interface OnDrmPreparedListener { void onDrmPrepared(MediaPlayer mp, int status); }

  final int id = Audio.mpCreate();
  private int mState = IDLE;
  private byte[] mData;
  private String mUrl;
  private boolean mLooping, mBuffering, mRenderedFirstFrame, mScreenOn;
  private float mVolume = 1, mSpeed = 1, mPitch = 1, mAuxLevel;
  private int mAuxEffect, mSessionId = generateSessionId(), mVideoW, mVideoH, mScalingMode = VIDEO_SCALING_MODE_SCALE_TO_FIT, mErrors, mLastError;
  { a2w.AudioFx.playerSession(id, mSessionId); a2w.Audio.tag("p", id, null); }
  private long mPlayingSince, mPlayedMs;
  private AudioAttributes mAttributes;
  private SyncParams mSyncParams;
  private MediaPlayer mNext;
  private android.view.Surface mSurface;
  private AudioDeviceInfo mPreferredDevice;
  private final ArrayList<TrackInfo> mTimedText = new ArrayList<>();
  private int mSelectedText = -1;
  private OnPreparedListener mOnPrepared;
  private OnCompletionListener mOnCompletion;
  private OnErrorListener mOnError;
  private OnInfoListener mOnInfo;
  private OnSeekCompleteListener mOnSeek;
  private OnBufferingUpdateListener mOnBuffering;
  private OnVideoSizeChangedListener mOnVideoSize;
  private Object mOnTimedText, mOnSubtitle, mOnDiscontinuity, mOnTimedMeta, mOnDrmConfig, mOnDrmInfo, mOnDrmPrepared;
  private final ArrayList<AudioRouting.OnRoutingChangedListener> mRoutingListeners = new ArrayList<>();
  private final Handler mHandler = new Handler(Looper.getMainLooper());
  private static int generateSessionId() { return AudioManager.newSessionId(); }

  public MediaPlayer() { Audio.listen(id, this::onEvent); baseRegisterPlayer(AudioPlaybackConfiguration.PLAYER_TYPE_JAM_MEDIAPLAYER, mAttributes, mSessionId); }
  public MediaPlayer(Context context) { this(); }

  // ---------------------------------------------------------------- page events
  private void onEvent(int ev) {
    if (mState == END) return;
    if (ev >= 0x100) { if (mOnBuffering != null) mOnBuffering.onBufferingUpdate(this, ev - 0x100); return; }
    switch (ev & 0xff) {
      case 1: {   // ended
        stopClock();
        shapersPlaying(false);
        mState = COMPLETED;
        baseStop();
        MediaPlayer next = mNext;
        if (next != null && (next.mState == PREPARED || next.mState == PAUSED || next.mState == COMPLETED)) {
          next.start();
          if (mOnInfo != null) mOnInfo.onInfo(this, MEDIA_INFO_STARTED_AS_NEXT, 0);
        }
        if (mOnCompletion != null) mOnCompletion.onCompletion(this);
        break;
      }
      case 2: {   // error: the media element's code
        stopClock();
        int code = ev >> 8;
        int extra = code == 2 ? MEDIA_ERROR_IO : code == 3 ? MEDIA_ERROR_MALFORMED : code == 4 ? MEDIA_ERROR_UNSUPPORTED : 0;
        mState = ERROR;
        mErrors++;
        mLastError = extra;
        boolean handled = mOnError != null && mOnError.onError(this, MEDIA_ERROR_UNKNOWN, extra);
        if (!handled && mOnCompletion != null) mOnCompletion.onCompletion(this);
        break;
      }
      case 3: {   // metadata: the media is prepared, its video size known
        mVideoW = Audio.mpVideoWidth(id);
        mVideoH = Audio.mpVideoHeight(id);
        if (mState == PREPARING) {
          mState = PREPARED;
          if (mOnPrepared != null) mOnPrepared.onPrepared(this);
        }
        if (mOnVideoSize != null) mOnVideoSize.onVideoSizeChanged(this, mVideoW, mVideoH);
        break;
      }
      case 4:
        if (!mBuffering) { mBuffering = true; if (mOnInfo != null) mOnInfo.onInfo(this, MEDIA_INFO_BUFFERING_START, 0); }
        break;
      case 5:
        if (mBuffering) { mBuffering = false; if (mOnInfo != null) mOnInfo.onInfo(this, MEDIA_INFO_BUFFERING_END, 0); }
        break;
      case 6:
        if (mOnSeek != null) mOnSeek.onSeekComplete(this);
        break;
      default: break;
    }
  }

  // ---------------------------------------------------------------- creation and sources
  public static MediaPlayer create(Context context, int resid) { return create(context, resid, null, AudioManager.AUDIO_SESSION_ID_GENERATE); }
  public static MediaPlayer create(Context context, int resid, AudioAttributes audioAttributes, int audioSessionId) {
    try {
      AssetFileDescriptor afd = context.getResources().openRawResourceFd(resid);
      if (afd == null) return null;
      MediaPlayer mp = new MediaPlayer();
      if (audioAttributes != null) mp.setAudioAttributes(audioAttributes);
      if (audioSessionId != AudioManager.AUDIO_SESSION_ID_GENERATE) mp.setAudioSessionId(audioSessionId);
      mp.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
      afd.close();
      mp.prepare();
      return mp;
    } catch (Exception e) {
      android.util.Log.d("MediaPlayer", "create failed:", e);
      return null;
    }
  }
  public static MediaPlayer create(Context context, Uri uri) { return create(context, uri, null); }
  public static MediaPlayer create(Context context, Uri uri, android.view.SurfaceHolder holder) {
    return create(context, uri, holder, null, AudioManager.AUDIO_SESSION_ID_GENERATE);
  }
  public static MediaPlayer create(Context context, Uri uri, android.view.SurfaceHolder holder, AudioAttributes audioAttributes, int audioSessionId) {
    try {
      MediaPlayer mp = new MediaPlayer();
      if (audioAttributes != null) mp.setAudioAttributes(audioAttributes);
      if (audioSessionId != AudioManager.AUDIO_SESSION_ID_GENERATE) mp.setAudioSessionId(audioSessionId);
      mp.setDataSource(context, uri);
      if (holder != null) mp.setDisplay(holder);
      mp.prepare();
      return mp;
    } catch (Exception e) {
      android.util.Log.d("MediaPlayer", "create failed:", e);
      return null;
    }
  }
  private void setSource(byte[] data, String url) {
    if (mState != IDLE) throw new IllegalStateException("setDataSource called in state " + mState);
    mData = data;
    mUrl = url;
    mState = INITIALIZED;
  }
  private static boolean isUrl(String path) {
    String p = path.toLowerCase(java.util.Locale.ROOT);
    return p.startsWith("http://") || p.startsWith("https://") || p.startsWith("data:") || p.startsWith("blob:");
  }
  public void setDataSource(String path) throws java.io.IOException {
    if (path == null) throw new IllegalArgumentException("path is null");
    if (isUrl(path)) { setSource(null, path); return; }
    byte[] d;
    if (path.startsWith("/android_asset/")) d = Host.apkRead("assets/" + path.substring(15));
    else if (path.startsWith("file://")) d = Host.fileExists(path.substring(7)) ? Host.fileRead(path.substring(7)) : null;
    else if (path.startsWith("/")) d = Host.fileExists(path) ? Host.fileRead(path) : null;
    else d = Host.apkRead("assets/" + path);
    if (d == null) throw new java.io.IOException("setDataSource failed.: status=0x80000000");
    setSource(d, null);
  }
  public void setDataSource(Context context, Uri uri) throws java.io.IOException { setDataSource(context, uri, null, null); }
  public void setDataSource(Context context, Uri uri, Map<String, String> headers) throws java.io.IOException { setDataSource(context, uri, headers, null); }
  /** (headers and cookies cannot be added to the browser's media requests) */
  public void setDataSource(Context context, Uri uri, Map<String, String> headers, List<a2w.jdk.net.HttpCookie> cookies) throws java.io.IOException {
    if (uri == null) throw new IllegalArgumentException("uri is null");
    String scheme = uri.getScheme();
    if ("content".equals(scheme) || "android.resource".equals(scheme)) {
      java.io.InputStream in = context.getContentResolver().openInputStream(uri);
      if (in == null) throw new java.io.IOException("setDataSource failed: cannot open " + uri);
      java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
      byte[] buf = new byte[65536];
      for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
      in.close();
      setSource(out.toByteArray(), null);
      return;
    }
    setDataSource(scheme == null || "file".equals(scheme) ? uri.getPath() : uri.toString());
  }
  public void setDataSource(AssetFileDescriptor afd) throws java.io.IOException {
    if (afd.getDeclaredLength() < 0) setDataSource(afd.getFileDescriptor());
    else setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getDeclaredLength());
  }
  public void setDataSource(FileDescriptor fd) throws java.io.IOException { setDataSource(fd, 0, Long.MAX_VALUE); }
  public void setDataSource(FileDescriptor fd, long offset, long length) throws java.io.IOException {
    byte[] d = fd.data != null ? fd.data : fd.path != null ? Host.fileRead(fd.path) : null;
    if (d == null) throw new java.io.IOException("setDataSource failed");
    if (offset > 0 || length < d.length) {
      int len = (int) Math.min(length, d.length - offset);
      byte[] s = new byte[len];
      System.arraycopy(d, (int) offset, s, 0, len);
      d = s;
    }
    setSource(d, null);
  }
  /** the whole of the source, read at once */
  public void setDataSource(MediaDataSource dataSource) throws IllegalArgumentException, IllegalStateException {
    if (dataSource == null) throw new IllegalArgumentException("dataSource is null");
    try {
      long size = dataSource.getSize();
      java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
      byte[] buf = new byte[65536];
      long pos = 0;
      while (size < 0 || pos < size) {
        int n = dataSource.readAt(pos, buf, 0, size < 0 ? buf.length : (int) Math.min(buf.length, size - pos));
        if (n <= 0) break;
        out.write(buf, 0, n);
        pos += n;
      }
      setSource(out.toByteArray(), null);
    } catch (java.io.IOException e) {
      throw new IllegalArgumentException("cannot read the data source", e);
    }
  }
  private void load() {
    if (mUrl != null) Audio.mpUrl(id, mUrl, mLooping); else Audio.mpSource(id, mData, mLooping);
    Audio.mpVolume(id, mVolume * mShaperVolume);
    if (mSpeed != 1) Audio.mpRate(id, mSpeed, mPitch == 1);
  }
  public void prepare() throws java.io.IOException {
    if (mState != INITIALIZED && mState != STOPPED) throw new IllegalStateException("prepare called in state " + mState);
    load();
    mState = PREPARED;
  }
  public void prepareAsync() {
    if (mState != INITIALIZED && mState != STOPPED) throw new IllegalStateException("prepareAsync called in state " + mState);
    mState = PREPARING;
    load();
  }

  // ---------------------------------------------------------------- playback
  private void startClock() { if (mPlayingSince == 0) mPlayingSince = android.os.SystemClock.uptimeMillis(); }
  private void stopClock() {
    if (mPlayingSince != 0) mPlayedMs += android.os.SystemClock.uptimeMillis() - mPlayingSince;
    mPlayingSince = 0;
  }
  public void start() {
    if (mState == PREPARED || mState == STARTED || mState == PAUSED || mState == COMPLETED) {
      Audio.mpPlay(id);
      mState = STARTED;
      startClock();
      shapersPlaying(true);
      baseStart();
      if (mSelectedTextTrack >= 0) mHandler.post(mTextTick);
      startVideo();
    }
  }
  public void pause() {
    if (mState == STARTED || mState == PAUSED || mState == COMPLETED) { Audio.mpPause(id); mState = PAUSED; stopClock(); shapersPlaying(false); basePause(); }
  }
  public void stop() {
    if (mState == PREPARED || mState == STARTED || mState == PAUSED || mState == COMPLETED || mState == STOPPED) {
      Audio.mpStop(id);
      mState = STOPPED;
      stopClock();
      shapersPlaying(false);
      baseStop();
    }
  }
  public void reset() {
    if (mState == END) return;
    Audio.mpStop(id);
    stopClock();
    if (mState == STARTED || mState == PAUSED) baseStop();
    mState = IDLE;
    mData = null; mUrl = null; mLooping = false; mVideoW = mVideoH = 0; mRenderedFirstFrame = false; mTimedText.clear(); mTextCues.clear(); mSelectedText = -1; mSelectedTextTrack = -1; mShownCue = null;
  }
  public void release() {
    if (mState == END) return;
    Audio.mpRelease(id);
    Audio.listen(id, null);
    stopClock();
    mState = END;
    baseRelease();
    mSurface = null;
  }
  @Override protected void finalize() throws Throwable { super.finalize(); }
  public boolean isPlaying() { return mState == STARTED && Audio.mpPlaying(id); }
  public void seekTo(int msec) { seekTo((long) msec, SEEK_PREVIOUS_SYNC); }
  /** the browser seeks to the exact time whatever the mode */
  public void seekTo(long msec, int mode) {
    if (mode < SEEK_PREVIOUS_SYNC || mode > SEEK_CLOSEST) throw new IllegalArgumentException("Illegal seek mode: " + mode);
    if (mState == PREPARED || mState == STARTED || mState == PAUSED || mState == COMPLETED) Audio.mpSeek(id, (int) Math.max(0, msec));
    if (mSelectedTextTrack >= 0) mHandler.postDelayed(mTextTick, 20);
  }
  public int getCurrentPosition() { return mState == IDLE || mState == END ? 0 : Audio.mpPosition(id); }
  public int getDuration() { return mState == IDLE || mState == INITIALIZED || mState == END ? -1 : Audio.mpDuration(id); }
  public void setLooping(boolean looping) { mLooping = looping; Audio.mpLoop(id, looping); }
  public boolean isLooping() { return mLooping; }
  /** @hide */
  public void setVolume(float volume) { setVolume(volume, volume); }
  public void setVolume(float leftVolume, float rightVolume) { mVolume = Math.max(leftVolume, rightVolume); Audio.mpVolume(id, mVolume * mShaperVolume); }
  private float mShaperVolume = 1f;
  @Override void playerSetShaperVolume(float volume) {
    mShaperVolume = volume;
    if (mState != END) Audio.mpVolume(id, mVolume * mShaperVolume);
  }
  @Override public VolumeShaper createVolumeShaper(VolumeShaper.Configuration configuration) { return new VolumeShaper(configuration, this); }
  // the session's insert effects process the player (same-origin and blob media); an auxiliary effect gets a send
  public void setAuxEffectSendLevel(float level) {
    mAuxLevel = level;
    if (mState != END) applyAux();
  }
  public void attachAuxEffect(int effectId) {
    if (mState == IDLE || mState == ERROR || mState == END) {
      notifyError(-38 /* INVALID_OPERATION */);
      return;
    }
    mAuxEffect = effectId;
    applyAux();
  }
  private void applyAux() {
    int fx = mAuxEffect == 0 ? 0 : android.media.audiofx.AudioEffect.auxEffectFx(mAuxEffect);
    a2w.AudioFx.playerAux(id, Math.max(0, fx), mAuxLevel);
  }
  /** an error the native player reports as an event (MediaPlayer's process_media_player_call without an exception) */
  private void notifyError(int status) {
    android.os.Handler h = new android.os.Handler(android.os.Looper.myLooper() != null ? android.os.Looper.myLooper() : android.os.Looper.getMainLooper());
    h.post(() -> { if (mOnError != null) mOnError.onError(this, status, 0); });
  }
  public MediaTimestamp getTimestamp() {
    if (mState != STARTED && mState != PAUSED && mState != PREPARED && mState != COMPLETED) return null;
    return new MediaTimestamp(getCurrentPosition() * 1000L, System.nanoTime(), isPlaying() ? mSpeed : 0f);
  }
  public void setNextMediaPlayer(MediaPlayer next) {
    if (next == this) throw new IllegalArgumentException("cannot set next player to itself");
    mNext = next;
  }
  public void setPlaybackParams(PlaybackParams params) {
    if (params == null) throw new IllegalArgumentException("params is null");
    float speed = params.getSpeed(), pitch = params.getPitch();
    if (speed < 0) throw new IllegalArgumentException("speed cannot be negative");
    mPitch = pitch == 0 ? 1 : pitch;
    if (speed == 0) { if (mState == STARTED) pause(); return; }
    mSpeed = speed;
    Audio.mpRate(id, speed, mPitch == 1);
    if (mState == PREPARED || mState == PAUSED || mState == COMPLETED) start();
  }
  public PlaybackParams getPlaybackParams() { return new PlaybackParams().setSpeed(mSpeed).setPitch(mPitch); }
  /** sync settings are kept (the page's media element keeps its own clock); unset ones keep their values */
  public void setSyncParams(SyncParams params) {
    if (params == null) throw new IllegalArgumentException("params cannot be null");
    SyncParams cur = getSyncParams();
    SyncParams next = new SyncParams();
    next.setSyncSource(params.a2w$has(SyncParams.a2w$SOURCE) ? params.getSyncSource() : cur.getSyncSource());
    next.setAudioAdjustMode(params.a2w$has(SyncParams.a2w$ADJUST) ? params.getAudioAdjustMode() : cur.getAudioAdjustMode());
    next.setTolerance(params.a2w$has(SyncParams.a2w$TOLERANCE) ? params.getTolerance() : cur.getTolerance());
    if (params.a2w$has(SyncParams.a2w$FRAME_RATE)) next.setFrameRate(params.getFrameRate());
    else if (cur.a2w$has(SyncParams.a2w$FRAME_RATE)) next.setFrameRate(cur.getFrameRate());
    mSyncParams = next;
  }
  /** the sync settings (AVSyncSettings' defaults, the frame rate once known) */
  public SyncParams getSyncParams() {
    if (mSyncParams != null) return mSyncParams;
    SyncParams p = new SyncParams().setSyncSource(SyncParams.SYNC_SOURCE_DEFAULT).setAudioAdjustMode(SyncParams.AUDIO_ADJUST_MODE_DEFAULT).setTolerance(0.044f);
    return p;
  }
  @Deprecated public void setAudioStreamType(int streamtype) {
    mAttributes = new AudioAttributes.Builder().setLegacyStreamType(streamtype).build();
    a2w.Audio.tag("p", id, mAttributes);
    baseUpdateAudioAttributes(mAttributes);
  }
  public void setAudioAttributes(AudioAttributes attributes) throws IllegalArgumentException {
    if (attributes == null) throw new IllegalArgumentException("Cannot set AudioAttributes to null");
    mAttributes = attributes;
    a2w.Audio.tag("p", id, attributes);
    baseUpdateAudioAttributes(attributes);
  }
  public void setAudioSessionId(int sessionId) throws IllegalArgumentException, IllegalStateException {
    if (mState != IDLE) throw new IllegalStateException("setAudioSessionId called in state " + mState);
    mSessionId = sessionId;
    a2w.AudioFx.playerSession(id, mSessionId);
    baseUpdateSessionId(sessionId);
  }
  public int getAudioSessionId() { return mSessionId; }
  public void setWakeMode(Context context, int mode) {}
  public void setScreenOnWhilePlaying(boolean screenOn) { mScreenOn = screenOn; }

  // ---------------------------------------------------------------- video: frames into the display's surface
  public void setDisplay(android.view.SurfaceHolder sh) { setSurface(sh == null ? null : sh.getSurface()); }
  public void setSurface(android.view.Surface surface) {
    mSurface = surface;
    mRenderedFirstFrame = false;
    startVideo();
  }
  public void setVideoScalingMode(int mode) {
    if (mode != VIDEO_SCALING_MODE_SCALE_TO_FIT && mode != VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING) {
      throw new IllegalArgumentException("Scaling mode " + mode + " is not supported");
    }
    mScalingMode = mode;
  }
  public int getVideoWidth() { return mVideoW; }
  public int getVideoHeight() { return mVideoH; }
  private boolean mVideoLoop;
  private final android.view.Choreographer.FrameCallback mFrame = new android.view.Choreographer.FrameCallback() {
    @Override public void doFrame(long frameTimeNanos) {
      if (mState == END || mSurface == null) { mVideoLoop = false; return; }
      drawFrame();
      if (mState == STARTED || !mRenderedFirstFrame) android.view.Choreographer.getInstance().postFrameCallback(this);
      else mVideoLoop = false;
    }
  };
  private void startVideo() {
    if (mSurface == null || mVideoLoop || Looper.myLooper() != Looper.getMainLooper()) return;
    mVideoLoop = true;
    android.view.Choreographer.getInstance().postFrameCallback(mFrame);
  }
  private void drawFrame() {
    if (mVideoW <= 0 || mVideoH <= 0 || !mSurface.isValid()) return;
    // a SurfaceTexture's buffers are the video's size, as a decoder's are; a view's are the view's
    android.graphics.Canvas c = mSurface.a2w$texture() != null ? mSurface.a2w$lockCanvas(mVideoW, mVideoH) : mSurface.lockCanvas(null);
    if (c == null) return;
    float w = c.getWidth(), h = c.getHeight(), x = 0, y = 0;
    if (mScalingMode == VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING) {
      float s = Math.max(w / mVideoW, h / mVideoH);
      x = (w - mVideoW * s) / 2; y = (h - mVideoH * s) / 2; w = mVideoW * s; h = mVideoH * s;
    }
    boolean drawn = Audio.mpDraw(id, c.ctx(), x, y, w, h);
    mSurface.unlockCanvasAndPost(c);
    if (drawn && !mRenderedFirstFrame) {
      mRenderedFirstFrame = true;
      if (mOnInfo != null) mOnInfo.onInfo(this, MEDIA_INFO_VIDEO_RENDERING_START, 0);
    }
  }

  // ---------------------------------------------------------------- tracks
  /** a track of the media: its type and format */
  public static class TrackInfo implements android.os.Parcelable {
    public static final int MEDIA_TRACK_TYPE_UNKNOWN = 0, MEDIA_TRACK_TYPE_VIDEO = 1, MEDIA_TRACK_TYPE_AUDIO = 2, MEDIA_TRACK_TYPE_TIMEDTEXT = 3,
        MEDIA_TRACK_TYPE_SUBTITLE = 4, MEDIA_TRACK_TYPE_METADATA = 5;
    final int mTrackType;
    final MediaFormat mFormat;
    TrackInfo(int type, MediaFormat format) { mTrackType = type; mFormat = format; }
    /** @hide whether the audio track carries haptic channels: the browser decodes none */
    public boolean hasHapticChannels() { return mFormat != null && mFormat.containsKey(MediaFormat.KEY_HAPTIC_CHANNEL_COUNT) && mFormat.getInteger(MediaFormat.KEY_HAPTIC_CHANNEL_COUNT) > 0; }
    public int getTrackType() { return mTrackType; }
    public String getLanguage() {
      String language = mFormat.getString(MediaFormat.KEY_LANGUAGE);
      return language == null ? "und" : language;
    }
    public MediaFormat getFormat() {
      return mTrackType == MEDIA_TRACK_TYPE_TIMEDTEXT || mTrackType == MEDIA_TRACK_TYPE_SUBTITLE ? mFormat : null;
    }
    @Override public int describeContents() { return 0; }
    @Override public void writeToParcel(android.os.Parcel dest, int flags) {
      dest.writeInt(mTrackType);
      dest.writeString(mFormat.getString(MediaFormat.KEY_MIME));
      dest.writeString(getLanguage());
    }
    @Override public String toString() {
      String type = mTrackType == MEDIA_TRACK_TYPE_VIDEO ? "VIDEO" : mTrackType == MEDIA_TRACK_TYPE_AUDIO ? "AUDIO"
          : mTrackType == MEDIA_TRACK_TYPE_TIMEDTEXT ? "TIMEDTEXT" : mTrackType == MEDIA_TRACK_TYPE_SUBTITLE ? "SUBTITLE" : "UNKNOWN";
      return getClass().getName() + "{" + type + ", " + mFormat + "}";
    }
  }
  public TrackInfo[] getTrackInfo() throws IllegalStateException {
    if (mState != PREPARED && mState != STARTED && mState != PAUSED && mState != COMPLETED && mState != STOPPED) {
      throw new IllegalStateException("getTrackInfo called in state " + mState);
    }
    ArrayList<TrackInfo> l = new ArrayList<>();
    if (mVideoW > 0) {
      MediaFormat f = MediaFormat.createVideoFormat("video/unknown", mVideoW, mVideoH);
      l.add(new TrackInfo(TrackInfo.MEDIA_TRACK_TYPE_VIDEO, f));
    }
    MediaFormat a = new MediaFormat();
    a.setString(MediaFormat.KEY_MIME, "audio/unknown");
    l.add(new TrackInfo(TrackInfo.MEDIA_TRACK_TYPE_AUDIO, a));
    l.addAll(mTimedText);
    return l.toArray(new TrackInfo[0]);
  }
  // ---------------------------------------------------------------- timed text: SubRip sources as tracks; the selected
  // one's cues go to the OnTimedTextListener as playback reaches them (and null as each ends), as TimedTextDriver sends them
  private final ArrayList<List<Object[]>> mTextCues = new ArrayList<>();
  private Object[] mShownCue;
  /** the selected text track among the text tracks (its index in the track list moves once the video's size is known) */
  private int mSelectedTextTrack = -1;
  private final Runnable mTextTick = this::textTick;
  public void addTimedTextSource(String path, String mimeType) throws java.io.IOException, IllegalArgumentException, IllegalStateException {
    if (!MEDIA_MIMETYPE_TEXT_SUBRIP.equals(mimeType)) throw new IllegalArgumentException("Illegal mimeType for timed text source: " + mimeType);
    java.io.File f = new java.io.File(path);
    if (!f.exists()) throw new java.io.IOException("Cannot open " + path);
    try (java.io.InputStream in = new java.io.FileInputStream(f)) { addTextTrack(readAll(in), mimeType); }
  }
  public void addTimedTextSource(Context context, Uri uri, String mimeType) throws java.io.IOException, IllegalArgumentException, IllegalStateException {
    if (!MEDIA_MIMETYPE_TEXT_SUBRIP.equals(mimeType)) throw new IllegalArgumentException("Illegal mimeType for timed text source: " + mimeType);
    String scheme = uri.getScheme();
    if (scheme == null || "file".equals(scheme)) { addTimedTextSource(uri.getPath(), mimeType); return; }
    try (java.io.InputStream in = context.getContentResolver().openInputStream(uri)) {
      if (in == null) throw new java.io.IOException("Cannot open " + uri);
      addTextTrack(readAll(in), mimeType);
    }
  }
  public void addTimedTextSource(FileDescriptor fd, String mimeType) throws IllegalArgumentException, IllegalStateException {
    addTimedTextSource(fd, 0, Long.MAX_VALUE, mimeType);
  }
  public void addTimedTextSource(FileDescriptor fd, long offset, long length, String mime) throws IllegalArgumentException, IllegalStateException {
    if (!MEDIA_MIMETYPE_TEXT_SUBRIP.equals(mime)) throw new IllegalArgumentException("Illegal mimeType for timed text source: " + mime);
    byte[] d = fd == null ? null : fd.data;
    if (d == null) throw new IllegalArgumentException("The file descriptor is not valid");
    int off = (int) Math.min(d.length, Math.max(0, offset)), n = (int) Math.min(d.length - off, Math.max(0, length));
    addTextTrack(java.util.Arrays.copyOfRange(d, off, off + n), mime);
  }
  private static byte[] readAll(java.io.InputStream in) throws java.io.IOException {
    java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
    byte[] b = new byte[8192];
    for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
    return o.toByteArray();
  }
  private void addTextTrack(byte[] data, String mime) {
    MediaFormat f = new MediaFormat();
    f.setString(MediaFormat.KEY_MIME, mime);
    f.setString(MediaFormat.KEY_LANGUAGE, "und");
    mTimedText.add(new TrackInfo(TrackInfo.MEDIA_TRACK_TYPE_TIMEDTEXT, f));
    mTextCues.add(parseSrt(new String(data, java.nio.charset.StandardCharsets.UTF_8)));
  }
  /** SubRip's cues: start and end (ms) and the text, its lines joined with newlines */
  static List<Object[]> parseSrt(String text) {
    List<Object[]> cues = new ArrayList<>();
    if (text.startsWith("\uFEFF")) text = text.substring(1);
    String[] lines = text.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1);
    java.util.regex.Pattern time = java.util.regex.Pattern.compile("\\s*(\\d+):(\\d+):(\\d+)[,.](\\d+)\\s*-->\\s*(\\d+):(\\d+):(\\d+)[,.](\\d+).*");
    for (int i = 0; i < lines.length; i++) {
      java.util.regex.Matcher m = time.matcher(lines[i]);
      if (!m.matches()) continue;
      long start = ms(m, 1), end = ms(m, 5);
      StringBuilder b = new StringBuilder();
      while (i + 1 < lines.length && !lines[i + 1].trim().isEmpty()) {
        if (b.length() > 0) b.append('\n');
        b.append(lines[++i]);
      }
      cues.add(new Object[] {start, end, b.toString()});
    }
    return cues;
  }
  private static long ms(java.util.regex.Matcher m, int g) {
    String frac = (m.group(g + 3) + "00").substring(0, 3);
    return ((Long.parseLong(m.group(g)) * 60 + Long.parseLong(m.group(g + 1))) * 60 + Long.parseLong(m.group(g + 2))) * 1000 + Long.parseLong(frac);
  }
  /** the selected track's cue at the position, as playback moves (every 50 ms while it plays) */
  private void textTick() {
    mHandler.removeCallbacks(mTextTick);
    int track = mSelectedTextTrack;
    if (mState == END || mState == IDLE || track < 0 || track >= mTextCues.size()) { mShownCue = null; return; }
    long pos = getCurrentPosition();
    Object[] cue = null;
    for (Object[] c : mTextCues.get(track)) if ((Long) c[0] <= pos && pos < (Long) c[1]) { cue = c; break; }
    if (cue != mShownCue) {
      OnTimedTextListener l = (OnTimedTextListener) mOnTimedText;
      if (mShownCue != null && l != null) l.onTimedText(this, null);
      mShownCue = cue;
      if (cue != null && l != null) l.onTimedText(this, new TimedText((String) cue[2], null));
    }
    if (mState == STARTED) mHandler.postDelayed(mTextTick, 50);
  }
  private int trackType(int index) {
    TrackInfo[] t = getTrackInfo();
    if (index < 0 || index >= t.length) throw new IllegalArgumentException("Invalid track index " + index);
    return t[index].getTrackType();
  }
  public int getSelectedTrack(int trackType) throws IllegalStateException {
    TrackInfo[] t = getTrackInfo();
    if (trackType == TrackInfo.MEDIA_TRACK_TYPE_TIMEDTEXT) return mSelectedTextTrack < 0 ? -1 : t.length - mTimedText.size() + mSelectedTextTrack;
    for (int i = 0; i < t.length; i++) if (t[i].getTrackType() == trackType) return i;
    return -1;
  }
  public void selectTrack(int index) throws IllegalStateException {
    if (trackType(index) != TrackInfo.MEDIA_TRACK_TYPE_TIMEDTEXT) return;
    int text = index - (getTrackInfo().length - mTimedText.size());
    if (text == mSelectedTextTrack) return;
    mSelectedText = index;
    mSelectedTextTrack = text;
    mShownCue = null;
    mHandler.post(mTextTick);
  }
  public void deselectTrack(int index) throws IllegalStateException {
    if (trackType(index) != TrackInfo.MEDIA_TRACK_TYPE_TIMEDTEXT) throw new IllegalArgumentException("only timed text tracks can be deselected");
    if (index - (getTrackInfo().length - mTimedText.size()) == mSelectedTextTrack) { mSelectedText = -1; mSelectedTextTrack = -1; mHandler.post(mTextTick); }
  }

  // ---------------------------------------------------------------- listeners
  public void setOnPreparedListener(OnPreparedListener listener) { mOnPrepared = listener; }
  public void setOnCompletionListener(OnCompletionListener listener) { mOnCompletion = listener; }
  public void setOnErrorListener(OnErrorListener listener) { mOnError = listener; }
  public void setOnInfoListener(OnInfoListener listener) { mOnInfo = listener; }
  public void setOnSeekCompleteListener(OnSeekCompleteListener listener) { mOnSeek = listener; }
  public void setOnBufferingUpdateListener(OnBufferingUpdateListener listener) { mOnBuffering = listener; }
  public void setOnVideoSizeChangedListener(OnVideoSizeChangedListener listener) { mOnVideoSize = listener; }
  public void setOnTimedTextListener(OnTimedTextListener listener) { mOnTimedText = listener; }
  public void setOnSubtitleDataListener(OnSubtitleDataListener listener, Handler handler) { mOnSubtitle = listener; }
  public void setOnSubtitleDataListener(OnSubtitleDataListener listener) { mOnSubtitle = listener; }
  public void clearOnSubtitleDataListener() { mOnSubtitle = null; }
  public void setOnMediaTimeDiscontinuityListener(OnMediaTimeDiscontinuityListener listener, Handler handler) { mOnDiscontinuity = listener; }
  public void setOnMediaTimeDiscontinuityListener(OnMediaTimeDiscontinuityListener listener) { mOnDiscontinuity = listener; }
  public void clearOnMediaTimeDiscontinuityListener() { mOnDiscontinuity = null; }
  public void setOnTimedMetaDataAvailableListener(OnTimedMetaDataAvailableListener listener) { mOnTimedMeta = listener; }

  // ---------------------------------------------------------------- DRM: the page plays clear media only
  public static final class DrmInfo {
    private final java.util.Map<a2w.jdk.util.UUID, byte[]> mPssh;
    private final a2w.jdk.util.UUID[] mSchemes;
    DrmInfo(java.util.Map<a2w.jdk.util.UUID, byte[]> pssh, a2w.jdk.util.UUID[] schemes) { mPssh = pssh; mSchemes = schemes; }
    public java.util.Map<a2w.jdk.util.UUID, byte[]> getPssh() { return mPssh; }
    public a2w.jdk.util.UUID[] getSupportedSchemes() { return mSchemes; }
  }
  public static final class NoDrmSchemeException extends MediaDrmException {
    public NoDrmSchemeException(String detailMessage) { super(detailMessage); }
  }
  public static final class ProvisioningNetworkErrorException extends MediaDrmException {
    public ProvisioningNetworkErrorException(String detailMessage) { super(detailMessage); }
  }
  public static final class ProvisioningServerErrorException extends MediaDrmException {
    public ProvisioningServerErrorException(String detailMessage) { super(detailMessage); }
  }
  public static final class MetricsConstants {
    private MetricsConstants() {}
    public static final String MIME_TYPE_VIDEO = "android.media.mediaplayer.video.mime", CODEC_VIDEO = "android.media.mediaplayer.video.codec",
        WIDTH = "android.media.mediaplayer.width", HEIGHT = "android.media.mediaplayer.height", FRAMES = "android.media.mediaplayer.frames",
        FRAMES_DROPPED = "android.media.mediaplayer.dropped", MIME_TYPE_AUDIO = "android.media.mediaplayer.audio.mime",
        CODEC_AUDIO = "android.media.mediaplayer.audio.codec", DURATION = "android.media.mediaplayer.durationMs",
        PLAYING = "android.media.mediaplayer.playingMs", ERRORS = "android.media.mediaplayer.err", ERROR_CODE = "android.media.mediaplayer.errcode";
  }
  public void setOnDrmConfigHelper(OnDrmConfigHelper listener) { mOnDrmConfig = listener; }
  public void setOnDrmInfoListener(OnDrmInfoListener listener) { mOnDrmInfo = listener; }
  public void setOnDrmInfoListener(OnDrmInfoListener listener, Handler handler) { mOnDrmInfo = listener; }
  public void setOnDrmPreparedListener(OnDrmPreparedListener listener) { mOnDrmPrepared = listener; }
  public void setOnDrmPreparedListener(OnDrmPreparedListener listener, Handler handler) { mOnDrmPrepared = listener; }
  public DrmInfo getDrmInfo() { return null; }
  public void prepareDrm(a2w.jdk.util.UUID uuid) throws ProvisioningNetworkErrorException, ProvisioningServerErrorException, ResourceBusyException,
      UnsupportedSchemeException {
    throw new IllegalStateException("prepareDrm(): Wrong usage: The player must be prepared and DRM info be retrieved before this call.");
  }
  public void releaseDrm() throws NoDrmSchemeException { throw new NoDrmSchemeException("releaseDrm: No active DRM scheme to release."); }
  public MediaDrm.KeyRequest getKeyRequest(byte[] keySetId, byte[] initData, String mimeType, int keyType, Map<String, String> optionalParameters)
      throws NoDrmSchemeException {
    throw new NoDrmSchemeException("getKeyRequest: Has to set a DRM scheme first.");
  }
  public byte[] provideKeyResponse(byte[] keySetId, byte[] response) throws DeniedByServerException, NoDrmSchemeException {
    throw new NoDrmSchemeException("provideKeyResponse: Has to set a DRM scheme first.");
  }
  public void restoreKeys(byte[] keySetId) throws NoDrmSchemeException { throw new NoDrmSchemeException("restoreKeys: Has to set a DRM scheme first."); }
  public String getDrmPropertyString(String propertyName) throws NoDrmSchemeException {
    throw new NoDrmSchemeException("getDrmPropertyString: Has to prepareDrm() first.");
  }
  public void setDrmPropertyString(String propertyName, String value) throws NoDrmSchemeException {
    throw new NoDrmSchemeException("setDrmPropertyString: Has to prepareDrm() first.");
  }

  // ---------------------------------------------------------------- routing: the page's speaker
  @Override public boolean setPreferredDevice(AudioDeviceInfo deviceInfo) {
    if (deviceInfo != null && !deviceInfo.isSink()) return false;
    mPreferredDevice = deviceInfo;
    return true;
  }
  @Override public AudioDeviceInfo getPreferredDevice() { return mPreferredDevice; }
  @Override public AudioDeviceInfo getRoutedDevice() { return AudioDeviceInfo.speaker(); }
  @Override public void addOnRoutingChangedListener(AudioRouting.OnRoutingChangedListener listener, Handler handler) {
    if (listener != null && !mRoutingListeners.contains(listener)) mRoutingListeners.add(listener);
  }
  @Override public void removeOnRoutingChangedListener(AudioRouting.OnRoutingChangedListener listener) { mRoutingListeners.remove(listener); }

  public android.os.PersistableBundle getMetrics() {
    android.os.PersistableBundle b = new android.os.PersistableBundle();
    int d = getDuration();
    if (d >= 0) b.putLong(MetricsConstants.DURATION, d);
    long played = mPlayedMs + (mPlayingSince != 0 ? android.os.SystemClock.uptimeMillis() - mPlayingSince : 0);
    b.putLong(MetricsConstants.PLAYING, played);
    if (mVideoW > 0) { b.putInt(MetricsConstants.WIDTH, mVideoW); b.putInt(MetricsConstants.HEIGHT, mVideoH); }
    b.putInt(MetricsConstants.ERRORS, mErrors);
    if (mErrors > 0) b.putInt(MetricsConstants.ERROR_CODE, mLastError);
    return b;
  }
}
