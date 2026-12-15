package android.media;

import android.content.Context;
import android.media.metrics.LogSessionId;
import android.os.Handler;
import android.os.Looper;
import android.os.PersistableBundle;
import android.os.SystemClock;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.concurrent.Executor;

/**
 * PCM playback on Web Audio (hw.js HW.audio.track*). A streaming track queues what is written; a blocking write
 * waits while more than the buffer size is queued (a Java thread sleeps; native code, writing through JNI, waits in
 * the emulator), and a track that is not playing takes only what fits. Playback starts once the start threshold is
 * queued. Speed is time-stretched here (a2w.TimeStretch); the playback rate and pitch resample on the page. A static
 * track plays its one buffer, looping on the page. Volume shapers and position notifications run on handlers.
 */
public class AudioTrack extends PlayerBase implements AudioRouting, VolumeAutomation {
  public static final int DUAL_MONO_MODE_LL = 2;
  public static final int DUAL_MONO_MODE_LR = 1;
  public static final int DUAL_MONO_MODE_OFF = 0;
  public static final int DUAL_MONO_MODE_RR = 3;
  public static final int ENCAPSULATION_METADATA_TYPE_DVB_AD_DESCRIPTOR = 2;
  public static final int ENCAPSULATION_METADATA_TYPE_FRAMEWORK_TUNER = 1;
  public static final int ENCAPSULATION_METADATA_TYPE_SUPPLEMENTARY_AUDIO_PLACEMENT = 3;
  public static final int ENCAPSULATION_MODE_ELEMENTARY_STREAM = 1;
  public static final int ENCAPSULATION_MODE_NONE = 0;
  private static final int ENCAPSULATION_MODE_HANDLE = 2;
  public static final int PERFORMANCE_MODE_LOW_LATENCY = 1;
  public static final int PERFORMANCE_MODE_NONE = 0;
  public static final int PERFORMANCE_MODE_POWER_SAVING = 2;
  public static final int SUPPLEMENTARY_AUDIO_PLACEMENT_LEFT = 1;
  public static final int SUPPLEMENTARY_AUDIO_PLACEMENT_NORMAL = 0;
  public static final int SUPPLEMENTARY_AUDIO_PLACEMENT_RIGHT = 2;
  public static final int STATE_UNINITIALIZED = 0, STATE_INITIALIZED = 1, STATE_NO_STATIC_DATA = 2;
  public static final int PLAYSTATE_STOPPED = 1, PLAYSTATE_PAUSED = 2, PLAYSTATE_PLAYING = 3;
  public static final int MODE_STATIC = 0, MODE_STREAM = 1;
  public static final int SUCCESS = 0, ERROR = -1, ERROR_BAD_VALUE = -2, ERROR_INVALID_OPERATION = -3, ERROR_DEAD_OBJECT = -6, ERROR_WOULD_BLOCK = -7;
  public static final int WRITE_BLOCKING = 0, WRITE_NON_BLOCKING = 1;
  private static final float GAIN_MIN = 0f, GAIN_MAX = 1f;
  /** the time stretcher's limits (AUDIO_TIMESTRETCH_*) and the resampler's (AUDIO_RESAMPLER_*_RATIO_MAX) */
  private static final float SPEED_MIN = 0.01f, SPEED_MAX = 20f, PITCH_MIN = 0.25f, PITCH_MAX = 4f;
  private static final int RESAMPLER_DOWN_RATIO_MAX = 256, RESAMPLER_UP_RATIO_MAX = 65536;

  public interface OnPlaybackPositionUpdateListener {
    void onMarkerReached(AudioTrack track);
    void onPeriodicNotification(AudioTrack track);
  }
  /** @deprecated use {@link AudioRouting.OnRoutingChangedListener} */
  @Deprecated
  public interface OnRoutingChangedListener extends AudioRouting.OnRoutingChangedListener {
    void onRoutingChanged(AudioTrack audioTrack);
    @Override default void onRoutingChanged(AudioRouting router) {
      if (router instanceof AudioTrack) onRoutingChanged((AudioTrack) router);
    }
  }
  public interface OnCodecFormatChangedListener {
    void onCodecFormatChanged(AudioTrack audioTrack, AudioMetadataReadMap info);
  }
  public abstract static class StreamEventCallback {
    public StreamEventCallback() {}
    public void onTearDown(AudioTrack track) {}
    public void onPresentationEnded(AudioTrack track) {}
    public void onDataRequest(AudioTrack track, int sizeInFrames) {}
  }

  private final Object mPlayStateLock = new Object();
  private int mState = STATE_UNINITIALIZED, mPlayState = PLAYSTATE_STOPPED;
  private int mSampleRate, mChannelCount, mChannelMask, mChannelIndexMask, mChannelConfiguration, mAudioFormat, mDataLoadMode;
  private int mStreamType = AudioManager.STREAM_MUSIC;
  private AudioAttributes mAttributes, mConfiguredAudioAttributes;
  private int mSessionId, mFrameSize, mNativeBufferSizeInBytes, mNativeBufferSizeInFrames;
  private int mCapacityFrames, mBufferFrames, mStartThreshold;
  private int mTrack;
  private boolean mOffloaded;
  private int mEncapsulationMode = ENCAPSULATION_MODE_NONE, mPerformanceMode = PERFORMANCE_MODE_NONE;
  private float mLeft = 1f, mRight = 1f, mShaperVolume = 1f, mAuxLevel;
  private int mPlaybackRate;
  private float mSpeed = 1f, mPitch = 1f;
  private int mFallbackMode = PlaybackParams.AUDIO_FALLBACK_MODE_DEFAULT, mStretchMode = PlaybackParams.AUDIO_STRETCH_MODE_DEFAULT;
  private a2w.TimeStretch mStretch;
  private int mDualMonoMode = DUAL_MONO_MODE_OFF;
  // static: the buffer, where play() starts in it, the loop (as set, and the loops left), the position played before
  private short[] mStatic;
  private int mStaticPos, mLoopStart, mLoopEnd, mLoopCount, mLoopsLeft, mStaticBase;
  // position notifications
  private OnPlaybackPositionUpdateListener mPositionListener;
  private Handler mPositionHandler;
  private int mMarkerPosition, mUpdatePeriod, mNewPosition;
  private boolean mMarkerReached;
  private final Looper mInitializationLooper;
  private final Runnable mPositionTick = this::checkPosition;
  private long mPausedNanos;
  private AudioDeviceInfo mPreferredDevice;
  private boolean mRouted;
  private final HashMap<AudioRouting.OnRoutingChangedListener, Handler> mRoutingListeners = new HashMap<>();
  private final HashMap<OnCodecFormatChangedListener, Executor> mCodecListeners = new HashMap<>();
  private LogSessionId mLogSessionId = LogSessionId.LOG_SESSION_ID_NONE;

  public AudioTrack(int streamType, int sampleRateInHz, int channelConfig, int audioFormat, int bufferSizeInBytes, int mode) {
    this(streamType, sampleRateInHz, channelConfig, audioFormat, bufferSizeInBytes, mode, AudioManager.AUDIO_SESSION_ID_GENERATE);
  }
  public AudioTrack(int streamType, int sampleRateInHz, int channelConfig, int audioFormat, int bufferSizeInBytes, int mode, int sessionId) {
    this(new AudioAttributes.Builder().setLegacyStreamType(streamType).build(),
        new AudioFormat.Builder().setChannelMask(channelConfig).setEncoding(audioFormat).setSampleRate(sampleRateInHz).build(),
        bufferSizeInBytes, mode, sessionId);
  }
  public AudioTrack(AudioAttributes attributes, AudioFormat format, int bufferSizeInBytes, int mode, int sessionId) {
    this(attributes, format, bufferSizeInBytes, mode, sessionId, false, ENCAPSULATION_MODE_NONE);
  }
  private AudioTrack(AudioAttributes attributes, AudioFormat format, int bufferSizeInBytes, int mode, int sessionId,
      boolean offload, int encapsulationMode) {
    if (attributes == null) throw new IllegalArgumentException("Illegal null AudioAttributes");
    if (format == null) throw new IllegalArgumentException("Illegal null AudioFormat");
    Looper looper = Looper.myLooper();
    mInitializationLooper = looper != null ? looper : Looper.getMainLooper();
    int rate = format.getSampleRate();
    if (rate == AudioFormat.SAMPLE_RATE_UNSPECIFIED) rate = 0;
    int channelIndexMask = (format.getPropertySetMask() & AudioFormat.AUDIO_FORMAT_HAS_PROPERTY_CHANNEL_INDEX_MASK) != 0 ? format.getChannelIndexMask() : 0;
    int channelMask = 0;
    if ((format.getPropertySetMask() & AudioFormat.AUDIO_FORMAT_HAS_PROPERTY_CHANNEL_MASK) != 0) channelMask = format.getChannelMask();
    else if (channelIndexMask == 0) channelMask = AudioFormat.CHANNEL_OUT_FRONT_LEFT | AudioFormat.CHANNEL_OUT_FRONT_RIGHT;
    int encoding = (format.getPropertySetMask() & AudioFormat.AUDIO_FORMAT_HAS_PROPERTY_ENCODING) != 0 ? format.getEncoding() : AudioFormat.ENCODING_DEFAULT;
    audioParamCheck(rate, channelMask, channelIndexMask, encoding, mode);
    mOffloaded = offload;
    mEncapsulationMode = encapsulationMode;
    mStreamType = attributes.getVolumeControlStream();
    audioBuffSizeCheck(bufferSizeInBytes);
    if (sessionId < 0) throw new IllegalArgumentException("Invalid audio session ID: " + sessionId);
    mConfiguredAudioAttributes = attributes;
    mAttributes = new AudioAttributes.Builder(attributes).build();
    if (encapsulationMode != ENCAPSULATION_MODE_NONE || offload) return;   // no such output here: uninitialized
    if (mSampleRate == 0) mSampleRate = a2w.Audio.sampleRate();
    mPlaybackRate = mSampleRate;
    mSessionId = sessionId == AudioManager.AUDIO_SESSION_ID_GENERATE ? AudioManager.newSessionId() : sessionId;
    // a stream's buffer holds at least the minimum (as the output's buffers need); a static one is the data's size
    int min = minFrames(mSampleRate);
    mCapacityFrames = mDataLoadMode == MODE_STREAM ? Math.max(mNativeBufferSizeInFrames, min) : mNativeBufferSizeInFrames;
    mBufferFrames = mCapacityFrames;
    mStartThreshold = mCapacityFrames;
    mTrack = a2w.Audio.trackCreate(mSampleRate, mChannelCount, mCapacityFrames);
    a2w.Audio.tag("t", mTrack, mAttributes);
    baseRegisterPlayer(AudioPlaybackConfiguration.PLAYER_TYPE_JAM_AUDIOTRACK, mAttributes, mSessionId);
    a2w.AudioFx.trackSession(mTrack, mSessionId);
    if (mDataLoadMode == MODE_STATIC) mState = STATE_NO_STATIC_DATA;
    else mState = STATE_INITIALIZED;
  }
  /** what the output's buffers need: about 40 ms */
  private static int minFrames(int sampleRate) { return Math.max(256, sampleRate / 25); }

  private void audioParamCheck(int sampleRateInHz, int channelConfig, int channelIndexMask, int audioFormat, int mode) {
    if ((sampleRateInHz < AudioFormat.SAMPLE_RATE_HZ_MIN || sampleRateInHz > AudioFormat.SAMPLE_RATE_HZ_MAX) && sampleRateInHz != 0) {
      throw new IllegalArgumentException(sampleRateInHz + "Hz is not a supported sample rate.");
    }
    mSampleRate = sampleRateInHz;
    mChannelConfiguration = channelConfig;
    switch (channelConfig) {
      case AudioFormat.CHANNEL_OUT_DEFAULT:
      case AudioFormat.CHANNEL_OUT_MONO:
      case AudioFormat.CHANNEL_CONFIGURATION_MONO:
        mChannelCount = 1;
        mChannelMask = AudioFormat.CHANNEL_OUT_MONO;
        break;
      case AudioFormat.CHANNEL_OUT_STEREO:
      case AudioFormat.CHANNEL_CONFIGURATION_STEREO:
        mChannelCount = 2;
        mChannelMask = AudioFormat.CHANNEL_OUT_STEREO;
        break;
      default:
        if (channelConfig == AudioFormat.CHANNEL_INVALID && channelIndexMask != 0) {
          mChannelCount = 0;
          break;
        }
        int count = AudioFormat.channelCountFromOutChannelMask(channelConfig);
        // a pair's both sides are needed (as the mixer takes them), and at most 24 channels
        boolean paired = (channelConfig & (AudioFormat.CHANNEL_OUT_FRONT_LEFT | AudioFormat.CHANNEL_OUT_FRONT_RIGHT)) != AudioFormat.CHANNEL_OUT_FRONT_LEFT
            && (channelConfig & (AudioFormat.CHANNEL_OUT_FRONT_LEFT | AudioFormat.CHANNEL_OUT_FRONT_RIGHT)) != AudioFormat.CHANNEL_OUT_FRONT_RIGHT;
        if (count == 0 || count > 24 || !paired) {
          throw new IllegalArgumentException("Unsupported channel mask configuration " + channelConfig + " for encoding " + audioFormat);
        }
        mChannelMask = channelConfig;
        mChannelCount = count;
    }
    mChannelIndexMask = channelIndexMask;
    if (channelIndexMask != 0) {
      int fullIndexMask = (1 << 24) - 1, n = Integer.bitCount(channelIndexMask);
      boolean accepted = (channelIndexMask & ~fullIndexMask) == 0 && (!AudioFormat.isEncodingLinearFrames(audioFormat) || n <= 24);
      if (!accepted) {
        throw new IllegalArgumentException("Unsupported channel index mask configuration " + channelIndexMask + " for encoding " + audioFormat);
      }
      if (mChannelCount == 0) mChannelCount = n;
      else if (mChannelCount != n) throw new IllegalArgumentException("Channel count must match");
    }
    if (audioFormat == AudioFormat.ENCODING_DEFAULT) audioFormat = AudioFormat.ENCODING_PCM_16BIT;
    if (!AudioFormat.isPublicEncoding(audioFormat)) throw new IllegalArgumentException("Unsupported audio encoding.");
    mAudioFormat = audioFormat;
    if ((mode != MODE_STREAM && mode != MODE_STATIC) || (mode != MODE_STREAM && !AudioFormat.isEncodingLinearPcm(mAudioFormat))) {
      throw new IllegalArgumentException("Invalid mode.");
    }
    mDataLoadMode = mode;
  }
  private void audioBuffSizeCheck(int audioBufferSize) {
    mFrameSize = AudioFormat.isEncodingLinearFrames(mAudioFormat) ? mChannelCount * AudioFormat.getBytesPerSample(mAudioFormat) : 1;
    if (audioBufferSize % mFrameSize != 0 || audioBufferSize < 1) throw new IllegalArgumentException("Invalid audio buffer size.");
    mNativeBufferSizeInBytes = audioBufferSize;
    mNativeBufferSizeInFrames = audioBufferSize / mFrameSize;
  }

  public static class Builder {
    private Context mContext;
    private AudioAttributes mAttributes;
    private AudioFormat mFormat;
    private int mBufferSizeInBytes, mEncapsulationMode = ENCAPSULATION_MODE_NONE;
    private int mSessionId = AudioManager.AUDIO_SESSION_ID_GENERATE, mMode = MODE_STREAM, mPerformanceMode = PERFORMANCE_MODE_NONE;
    private boolean mOffload;

    public Builder() {}
    public Builder setContext(Context context) { mContext = java.util.Objects.requireNonNull(context); return this; }
    public Builder setAudioAttributes(AudioAttributes attributes) throws IllegalArgumentException {
      if (attributes == null) throw new IllegalArgumentException("Illegal null AudioAttributes argument");
      mAttributes = attributes;
      return this;
    }
    public Builder setAudioFormat(AudioFormat format) throws IllegalArgumentException {
      if (format == null) throw new IllegalArgumentException("Illegal null AudioFormat argument");
      mFormat = format;
      return this;
    }
    public Builder setBufferSizeInBytes(int bufferSizeInBytes) throws IllegalArgumentException {
      if (bufferSizeInBytes <= 0) throw new IllegalArgumentException("Invalid buffer size " + bufferSizeInBytes);
      mBufferSizeInBytes = bufferSizeInBytes;
      return this;
    }
    public Builder setEncapsulationMode(int encapsulationMode) {
      switch (encapsulationMode) {
        case ENCAPSULATION_MODE_NONE:
        case ENCAPSULATION_MODE_ELEMENTARY_STREAM:
        case ENCAPSULATION_MODE_HANDLE:
          mEncapsulationMode = encapsulationMode;
          return this;
        default:
          throw new IllegalArgumentException("Invalid encapsulation mode " + encapsulationMode);
      }
    }
    public Builder setTransferMode(int mode) throws IllegalArgumentException {
      if (mode != MODE_STREAM && mode != MODE_STATIC) throw new IllegalArgumentException("Invalid transfer mode " + mode);
      mMode = mode;
      return this;
    }
    public Builder setSessionId(int sessionId) throws IllegalArgumentException {
      if (sessionId != AudioManager.AUDIO_SESSION_ID_GENERATE && sessionId < 1) throw new IllegalArgumentException("Invalid audio session ID " + sessionId);
      mSessionId = sessionId;
      return this;
    }
    public Builder setPerformanceMode(int performanceMode) {
      switch (performanceMode) {
        case PERFORMANCE_MODE_NONE:
        case PERFORMANCE_MODE_LOW_LATENCY:
        case PERFORMANCE_MODE_POWER_SAVING:
          mPerformanceMode = performanceMode;
          return this;
        default:
          throw new IllegalArgumentException("Invalid performance mode " + performanceMode);
      }
    }
    public Builder setOffloadedPlayback(boolean offload) { mOffload = offload; return this; }
    public AudioTrack build() throws UnsupportedOperationException {
      if (mAttributes == null) mAttributes = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build();
      if (mPerformanceMode == PERFORMANCE_MODE_LOW_LATENCY) {
        mAttributes = new AudioAttributes.Builder(mAttributes).setFlags(AudioAttributes.FLAG_LOW_LATENCY).build();
      }
      if (mFormat == null) {
        mFormat = new AudioFormat.Builder().setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).setEncoding(AudioFormat.ENCODING_DEFAULT).build();
      }
      if (mOffload) {
        if (mPerformanceMode == PERFORMANCE_MODE_LOW_LATENCY) throw new UnsupportedOperationException("Offload and low latency modes are incompatible");
        if (!isDirectPlaybackSupported(mFormat, mAttributes)) {
          throw new UnsupportedOperationException("Cannot create AudioTrack, offload format / attributes not supported");
        }
      }
      // no buffer size given for a stream: one frame, and the minimum is used
      if (mMode == MODE_STREAM && mBufferSizeInBytes == 0) {
        int bytesPerSample = 1;
        if (AudioFormat.isEncodingLinearFrames(mFormat.getEncoding())) {
          try { bytesPerSample = AudioFormat.getBytesPerSample(mFormat.getEncoding()); } catch (IllegalArgumentException e) { }
        }
        mBufferSizeInBytes = mFormat.getChannelCount() * bytesPerSample;
      }
      try {
        AudioTrack track = new AudioTrack(mAttributes, mFormat, mBufferSizeInBytes, mMode, mSessionId, mOffload, mEncapsulationMode);
        if (track.getState() == STATE_UNINITIALIZED) throw new UnsupportedOperationException("Cannot create AudioTrack");
        track.mPerformanceMode = mPerformanceMode;
        return track;
      } catch (IllegalArgumentException e) {
        throw new UnsupportedOperationException(e.getMessage());
      }
    }
  }

  public static final class MetricsConstants {
    private MetricsConstants() {}
    private static final String MM_PREFIX = "android.media.audiotrack.";
    public static final String STREAMTYPE = MM_PREFIX + "streamtype";
    public static final String CONTENTTYPE = MM_PREFIX + "type";
    public static final String USAGE = MM_PREFIX + "usage";
    @Deprecated public static final String SAMPLERATE = "android.media.audiorecord.samplerate";
    @Deprecated public static final String CHANNELMASK = "android.media.audiorecord.channelmask";
    static final String SAMPLE_RATE = MM_PREFIX + "sampleRate";
    static final String CHANNEL_MASK = MM_PREFIX + "channelMask";
    static final String ENCODING = MM_PREFIX + "encoding";
    static final String PORT_ID = MM_PREFIX + "portId";
    static final String FRAME_COUNT = MM_PREFIX + "frameCount";
    static final String ATTRIBUTES = MM_PREFIX + "attributes";
  }

  // ---- offload and direct playback: the page's output takes PCM only, mixed
  public static boolean isDirectPlaybackSupported(AudioFormat format, AudioAttributes attributes) {
    if (format == null) throw new IllegalArgumentException("Illegal null AudioFormat argument");
    if (attributes == null) throw new IllegalArgumentException("Illegal null AudioAttributes argument");
    return false;
  }
  public boolean isOffloadedPlayback() { return mOffloaded; }
  public void setOffloadDelayPadding(int delayInFrames, int paddingInFrames) {
    if (paddingInFrames < 0) throw new IllegalArgumentException("Illegal negative padding");
    if (delayInFrames < 0) throw new IllegalArgumentException("Illegal negative delay");
    if (!mOffloaded) throw new IllegalStateException("Illegal use of delay/padding on non-offloaded track");
    if (mState == STATE_UNINITIALIZED) throw new IllegalStateException("Uninitialized track");
  }
  public int getOffloadDelay() {
    if (!mOffloaded) throw new IllegalStateException("Illegal query of delay on non-offloaded track");
    if (mState == STATE_UNINITIALIZED) throw new IllegalStateException("Illegal query of delay on uninitialized track");
    return 0;
  }
  public int getOffloadPadding() {
    if (!mOffloaded) throw new IllegalStateException("Illegal query of padding on non-offloaded track");
    if (mState == STATE_UNINITIALIZED) throw new IllegalStateException("Illegal query of padding on uninitialized track");
    return 0;
  }
  public void setOffloadEndOfStream() {
    if (!mOffloaded) throw new IllegalStateException("EOS not supported on non-offloaded track");
    if (mState == STATE_UNINITIALIZED) throw new IllegalStateException("Uninitialized track");
    if (mPlayState != PLAYSTATE_PLAYING) throw new IllegalStateException("EOS not supported if not playing");
    throw new IllegalStateException("EOS not supported without StreamEventCallback");
  }
  public void registerStreamEventCallback(Executor executor, StreamEventCallback eventCallback) {
    if (eventCallback == null) throw new IllegalArgumentException("Illegal null StreamEventCallback");
    if (!mOffloaded) throw new IllegalStateException("Cannot register StreamEventCallback on non-offloaded AudioTrack");
    if (executor == null) throw new IllegalArgumentException("Illegal null Executor for the StreamEventCallback");
  }
  public void unregisterStreamEventCallback(StreamEventCallback eventCallback) {
    if (eventCallback == null) throw new IllegalArgumentException("Illegal null StreamEventCallback");
    if (!mOffloaded) throw new IllegalStateException("No StreamEventCallback on non-offloaded AudioTrack");
    throw new IllegalArgumentException("StreamEventCallback was not registered");
  }
  /** an encoded stream's presentation: the page's output plays no encoded streams */
  public int setPresentation(AudioPresentation presentation) {
    if (presentation == null) throw new IllegalArgumentException("audio presentation is null");
    if (presentation.getPresentationId() < 0 || presentation.getProgramId() < 0) {
      throw new IllegalArgumentException("presentation id or program id are negative");
    }
    return ERROR_INVALID_OPERATION;
  }
  public void addOnCodecFormatChangedListener(Executor executor, OnCodecFormatChangedListener listener) {
    java.util.Objects.requireNonNull(executor);
    java.util.Objects.requireNonNull(listener);
    synchronized (mCodecListeners) {
      if (mCodecListeners.containsKey(listener)) throw new IllegalArgumentException("listener already added: " + listener);
      mCodecListeners.put(listener, executor);
    }
  }
  public void removeOnCodecFormatChangedListener(OnCodecFormatChangedListener listener) {
    java.util.Objects.requireNonNull(listener);
    synchronized (mCodecListeners) {
      if (mCodecListeners.remove(listener) == null) throw new IllegalArgumentException("listener not found: " + listener);
    }
  }
  /** mixing an audio description into an encoded stream: none here */
  public boolean setAudioDescriptionMixLeveldB(float level) {
    if (!(level <= 48.f)) throw new IllegalArgumentException("level is out of range" + level);
    return false;
  }
  public float getAudioDescriptionMixLeveldB() { return Float.NEGATIVE_INFINITY; }
  /** dual mono: what a stereo track's two channels play (done on the samples written) */
  public boolean setDualMonoMode(int dualMonoMode) {
    switch (dualMonoMode) {
      case DUAL_MONO_MODE_OFF: case DUAL_MONO_MODE_LR: case DUAL_MONO_MODE_LL: case DUAL_MONO_MODE_RR: break;
      default: throw new IllegalArgumentException("Invalid Dual Mono mode " + dualMonoMode);
    }
    if (mState == STATE_UNINITIALIZED || mChannelCount != 2) return false;
    mDualMonoMode = dualMonoMode;
    return true;
  }
  public int getDualMonoMode() { return mDualMonoMode; }

  public void release() {
    synchronized (mPlayStateLock) {
      if (mState != STATE_UNINITIALIZED) {
        a2w.Audio.trackControl(mTrack, 5);
        stopPositionChecks();
        shapersPlaying(false);
      }
      mState = STATE_UNINITIALIZED;
      mPlayState = PLAYSTATE_STOPPED;
      mPlayStateLock.notifyAll();
    }
    baseRelease();
  }
  @Override protected void finalize() throws Throwable {
    try { if (mState != STATE_UNINITIALIZED) a2w.Audio.trackControl(mTrack, 5); } finally { super.finalize(); }
  }

  public static int getMinBufferSize(int sampleRateInHz, int channelConfig, int audioFormat) {
    int channelCount;
    switch (channelConfig) {
      case AudioFormat.CHANNEL_OUT_MONO:
      case AudioFormat.CHANNEL_CONFIGURATION_MONO:
        channelCount = 1;
        break;
      case AudioFormat.CHANNEL_OUT_STEREO:
      case AudioFormat.CHANNEL_CONFIGURATION_STEREO:
        channelCount = 2;
        break;
      default:
        channelCount = AudioFormat.channelCountFromOutChannelMask(channelConfig);
        if (channelCount == 0) return ERROR_BAD_VALUE;
    }
    if (!AudioFormat.isPublicEncoding(audioFormat)) return ERROR_BAD_VALUE;
    if (sampleRateInHz < AudioFormat.SAMPLE_RATE_HZ_MIN || sampleRateInHz > AudioFormat.SAMPLE_RATE_HZ_MAX) return ERROR_BAD_VALUE;
    int bytes = AudioFormat.isEncodingLinearFrames(audioFormat) ? AudioFormat.getBytesPerSample(audioFormat) * channelCount : 1;
    return minFrames(sampleRateInHz) * bytes;
  }
  public static int getNativeOutputSampleRate(int streamType) { return a2w.Audio.sampleRate(); }
  public static float getMinVolume() { return GAIN_MIN; }
  public static float getMaxVolume() { return GAIN_MAX; }

  public int getState() { return mState; }
  public int getPlayState() { synchronized (mPlayStateLock) { return mPlayState; } }
  public int getSampleRate() { return mSampleRate; }
  public int getPlaybackRate() { return mPlaybackRate; }
  public int getChannelCount() { return mChannelCount; }
  public int getAudioFormat() { return mAudioFormat; }
  public int getStreamType() { return mStreamType; }
  public int getChannelConfiguration() { return mChannelConfiguration; }
  public int getAudioSessionId() { return mSessionId; }
  public int getPerformanceMode() { return mPerformanceMode; }
  public AudioAttributes getAudioAttributes() {
    if (mState == STATE_UNINITIALIZED || mConfiguredAudioAttributes == null) throw new IllegalStateException("track not initialized");
    return mConfiguredAudioAttributes;
  }
  public AudioFormat getFormat() {
    AudioFormat.Builder builder = new AudioFormat.Builder().setSampleRate(mSampleRate).setEncoding(mAudioFormat);
    if (mChannelConfiguration != AudioFormat.CHANNEL_INVALID) builder.setChannelMask(mChannelConfiguration);
    if (mChannelIndexMask != AudioFormat.CHANNEL_INVALID) builder.setChannelIndexMask(mChannelIndexMask);
    return builder.build();
  }
  public int getBufferSizeInFrames() { return mBufferFrames; }
  public int getBufferCapacityInFrames() { return mCapacityFrames; }
  @Deprecated protected int getNativeFrameCount() { return mCapacityFrames; }
  public int setBufferSizeInFrames(int bufferSizeInFrames) {
    if (mDataLoadMode == MODE_STATIC || mState == STATE_UNINITIALIZED) return ERROR_INVALID_OPERATION;
    if (bufferSizeInFrames < 0) return ERROR_BAD_VALUE;
    mBufferFrames = Math.max(Math.min(bufferSizeInFrames, mCapacityFrames), Math.min(minFrames(mSampleRate) / 4, mCapacityFrames));
    a2w.Audio.trackConfig(mTrack, mBufferFrames, mStartThreshold);
    return mBufferFrames;
  }
  public int setStartThresholdInFrames(int startThresholdInFrames) {
    if (mState != STATE_INITIALIZED) throw new IllegalStateException("AudioTrack is not initialized");
    if (mDataLoadMode != MODE_STREAM) throw new IllegalStateException("AudioTrack must be a streaming track");
    if (startThresholdInFrames < 1) throw new IllegalArgumentException("startThresholdInFrames " + startThresholdInFrames + " must be positive");
    mStartThreshold = Math.min(startThresholdInFrames, mCapacityFrames);
    a2w.Audio.trackConfig(mTrack, mBufferFrames, mStartThreshold);
    return mStartThreshold;
  }
  public int getStartThresholdInFrames() {
    if (mState != STATE_INITIALIZED) throw new IllegalStateException("AudioTrack is not initialized");
    if (mDataLoadMode != MODE_STREAM) throw new IllegalStateException("AudioTrack must be a streaming track");
    return mStartThreshold;
  }
  public int getUnderrunCount() { return mState == STATE_UNINITIALIZED ? 0 : a2w.Audio.trackUnderruns(mTrack); }
  public int getPlaybackHeadPosition() {
    if (mState == STATE_UNINITIALIZED) return 0;
    return a2w.Audio.trackPosition(mTrack);
  }
  public boolean getTimestamp(AudioTimestamp timestamp) {
    if (timestamp == null) throw new IllegalArgumentException();
    int playState = getPlayState();
    if (mState == STATE_UNINITIALIZED || playState == PLAYSTATE_STOPPED) return false;
    int pos = getPlaybackHeadPosition();
    if (pos <= 0) return false;
    timestamp.framePosition = pos & 0xFFFFFFFFL;
    timestamp.nanoTime = playState == PLAYSTATE_PAUSED ? mPausedNanos : System.nanoTime();
    return true;
  }
  public PersistableBundle getMetrics() {
    PersistableBundle b = new PersistableBundle();
    b.putString(MetricsConstants.STREAMTYPE, "AUDIO_STREAM_" + streamName(mStreamType));
    b.putString(MetricsConstants.CONTENTTYPE, "AUDIO_CONTENT_TYPE_" + contentName(mAttributes != null ? mAttributes.getContentType() : 0));
    b.putString(MetricsConstants.USAGE, "AUDIO_USAGE_" + usageName(mAttributes != null ? mAttributes.getUsage() : 0));
    b.putInt(MetricsConstants.SAMPLE_RATE, mSampleRate);
    b.putLong(MetricsConstants.CHANNEL_MASK, mChannelMask);
    b.putString(MetricsConstants.ENCODING, encodingName(mAudioFormat));
    b.putInt(MetricsConstants.PORT_ID, mTrack);
    b.putInt(MetricsConstants.FRAME_COUNT, mCapacityFrames);
    b.putString(MetricsConstants.ATTRIBUTES, String.valueOf(mAttributes));
    return b;
  }
  private static String streamName(int s) {
    String[] n = {"VOICE_CALL", "SYSTEM", "RING", "MUSIC", "ALARM", "NOTIFICATION", "BLUETOOTH_SCO", "ENFORCED_AUDIBLE", "DTMF", "TTS", "ACCESSIBILITY", "ASSISTANT"};
    return s >= 0 && s < n.length ? n[s] : "DEFAULT";
  }
  private static String contentName(int c) {
    String[] n = {"UNKNOWN", "SPEECH", "MUSIC", "MOVIE", "SONIFICATION"};
    return c >= 0 && c < n.length ? n[c] : "UNKNOWN";
  }
  private static String usageName(int u) {
    String[] n = {"UNKNOWN", "MEDIA", "VOICE_COMMUNICATION", "VOICE_COMMUNICATION_SIGNALLING", "ALARM", "NOTIFICATION",
        "NOTIFICATION_TELEPHONY_RINGTONE", "NOTIFICATION_COMMUNICATION_REQUEST", "NOTIFICATION_COMMUNICATION_INSTANT",
        "NOTIFICATION_COMMUNICATION_DELAYED", "NOTIFICATION_EVENT", "ASSISTANCE_ACCESSIBILITY", "ASSISTANCE_NAVIGATION_GUIDANCE",
        "ASSISTANCE_SONIFICATION", "GAME", "VIRTUAL_SOURCE", "ASSISTANT"};
    return u >= 0 && u < n.length ? n[u] : "UNKNOWN";
  }
  private static String encodingName(int e) {
    switch (e) {
      case AudioFormat.ENCODING_PCM_8BIT: return "AUDIO_FORMAT_PCM_8_BIT";
      case AudioFormat.ENCODING_PCM_FLOAT: return "AUDIO_FORMAT_PCM_FLOAT";
      case AudioFormat.ENCODING_PCM_24BIT_PACKED: return "AUDIO_FORMAT_PCM_24_BIT_PACKED";
      case AudioFormat.ENCODING_PCM_32BIT: return "AUDIO_FORMAT_PCM_32_BIT";
      default: return "AUDIO_FORMAT_PCM_16_BIT";
    }
  }
  public void setLogSessionId(LogSessionId logSessionId) {
    java.util.Objects.requireNonNull(logSessionId);
    if (mState == STATE_UNINITIALIZED) throw new IllegalStateException("track not initialized");
    mLogSessionId = logSessionId;
  }
  public LogSessionId getLogSessionId() { return mLogSessionId; }
  /** (hidden, deprecated) */
  @Deprecated protected void setState(int state) { mState = state; }

  // ---- volume, rate, speed and pitch
  @Deprecated
  public int setStereoVolume(float leftGain, float rightGain) {
    if (mState == STATE_UNINITIALIZED) return ERROR_INVALID_OPERATION;
    mLeft = clamp(leftGain);
    mRight = clamp(rightGain);
    applyVolume();
    return SUCCESS;
  }
  public int setVolume(float gain) { return setStereoVolume(gain, gain); }
  private static float clamp(float v) { return v < GAIN_MIN ? GAIN_MIN : v > GAIN_MAX ? GAIN_MAX : v; }
  private void applyVolume() {
    if (mState != STATE_UNINITIALIZED) a2w.Audio.trackVolume(mTrack, mLeft * mShaperVolume, mRight * mShaperVolume);
  }
  @Override void playerSetShaperVolume(float volume) { mShaperVolume = volume; applyVolume(); }
  @Override public VolumeShaper createVolumeShaper(VolumeShaper.Configuration configuration) {
    return new VolumeShaper(configuration, this);
  }
  public int setPlaybackRate(int sampleRateInHz) {
    if (mState != STATE_INITIALIZED) return ERROR_INVALID_OPERATION;
    if (sampleRateInHz <= 0) return ERROR_BAD_VALUE;
    if (sampleRateInHz == mPlaybackRate) return SUCCESS;
    if (mPerformanceMode == PERFORMANCE_MODE_LOW_LATENCY) return ERROR_INVALID_OPERATION;
    if ((long) sampleRateInHz * mPitch > (long) a2w.Audio.sampleRate() * RESAMPLER_DOWN_RATIO_MAX) return ERROR_BAD_VALUE;
    mPlaybackRate = sampleRateInHz;
    rateChanged();
    return SUCCESS;
  }
  public PlaybackParams getPlaybackParams() {
    return new PlaybackParams().setSpeed(mSpeed).setPitch(mPitch).setAudioFallbackMode(mFallbackMode).setAudioStretchMode(mStretchMode);
  }
  public void setPlaybackParams(PlaybackParams params) {
    if (params == null) throw new IllegalArgumentException("params is null");
    float speed = mSpeed, pitch = mPitch;
    int fallback = mFallbackMode, stretch = mStretchMode;
    try { speed = params.getSpeed(); } catch (IllegalStateException e) { }
    try { pitch = params.getPitch(); } catch (IllegalStateException e) { }
    try { fallback = params.getAudioFallbackMode(); } catch (IllegalStateException e) { }
    try { stretch = params.getAudioStretchMode(); } catch (IllegalStateException e) { }
    long effectiveRate = Math.round(mPlaybackRate * (double) pitch);
    boolean valid = mState != STATE_UNINITIALIZED && mPerformanceMode != PERFORMANCE_MODE_LOW_LATENCY
        && speed / pitch >= SPEED_MIN && speed / pitch <= SPEED_MAX && pitch >= PITCH_MIN && pitch <= PITCH_MAX
        && fallback >= 0 && fallback <= 2 && stretch >= 0 && stretch <= 1
        && effectiveRate <= (long) mSampleRate * RESAMPLER_DOWN_RATIO_MAX && effectiveRate * RESAMPLER_UP_RATIO_MAX >= mSampleRate;
    if (!valid) throw new IllegalArgumentException("arguments out of range");
    mSpeed = speed;
    mPitch = pitch;
    mFallbackMode = fallback;
    mStretchMode = stretch;
    rateChanged();
  }
  /** the stretcher follows speed over pitch; a static track playing restarts where it is at the new rate */
  private void rateChanged() {
    float tempo = mSpeed / mPitch;
    if (Math.abs(tempo - 1f) > 1e-4f && mDataLoadMode == MODE_STREAM) {
      if (mStretch == null) mStretch = new a2w.TimeStretch(mSampleRate, mChannelCount);
      mStretch.setTempo(tempo);
    } else if (mStretch != null) {
      mStretch.setTempo(1f);
    }
    if (mDataLoadMode == MODE_STATIC && getPlayState() == PLAYSTATE_PLAYING) {
      staticPause();
      staticPlay();
    }
  }
  /** the page's resampling: the playback rate and (for a static track, which is not stretched) the speed */
  private double pageRate() {
    double r = (double) mPlaybackRate / mSampleRate * mPitch;
    return mDataLoadMode == MODE_STATIC ? r * (mSpeed / mPitch) : r;
  }

  // ---- position notifications, polled while playing
  public void setPlaybackPositionUpdateListener(OnPlaybackPositionUpdateListener listener) {
    setPlaybackPositionUpdateListener(listener, null);
  }
  public void setPlaybackPositionUpdateListener(OnPlaybackPositionUpdateListener listener, Handler handler) {
    stopPositionChecks();
    mPositionListener = listener;
    mPositionHandler = listener == null ? null : new Handler(handler != null ? handler.getLooper() : mInitializationLooper);
    startPositionChecks();
  }
  public int getNotificationMarkerPosition() { return mState == STATE_UNINITIALIZED ? 0 : mMarkerPosition; }
  public int getPositionNotificationPeriod() { return mState == STATE_UNINITIALIZED ? 0 : mUpdatePeriod; }
  public int setNotificationMarkerPosition(int markerInFrames) {
    if (mState == STATE_UNINITIALIZED) return ERROR_INVALID_OPERATION;
    mMarkerPosition = markerInFrames;
    mMarkerReached = false;
    startPositionChecks();
    return SUCCESS;
  }
  public int setPositionNotificationPeriod(int periodInFrames) {
    if (mState == STATE_UNINITIALIZED) return ERROR_INVALID_OPERATION;
    mNewPosition = getPlaybackHeadPosition() + periodInFrames;
    mUpdatePeriod = periodInFrames;
    startPositionChecks();
    return SUCCESS;
  }
  private void startPositionChecks() {
    if (mPositionHandler == null || getPlayState() != PLAYSTATE_PLAYING) return;
    if (mMarkerPosition <= 0 && mUpdatePeriod <= 0) return;
    mPositionHandler.removeCallbacks(mPositionTick);
    mPositionHandler.post(mPositionTick);
  }
  private void stopPositionChecks() { if (mPositionHandler != null) mPositionHandler.removeCallbacks(mPositionTick); }
  private void checkPosition() {
    OnPlaybackPositionUpdateListener l = mPositionListener;
    if (l == null || mState == STATE_UNINITIALIZED) return;
    int pos = getPlaybackHeadPosition();
    if (!mMarkerReached && mMarkerPosition > 0 && pos >= mMarkerPosition) {
      mMarkerReached = true;
      l.onMarkerReached(this);
    }
    if (mUpdatePeriod > 0) {
      while (mNewPosition <= pos && mUpdatePeriod > 0) {
        mNewPosition += mUpdatePeriod;
        l.onPeriodicNotification(this);
      }
    }
    if (getPlayState() == PLAYSTATE_PLAYING && mPositionHandler != null && ((!mMarkerReached && mMarkerPosition > 0) || mUpdatePeriod > 0)) {
      mPositionHandler.postDelayed(mPositionTick, 10);
    }
  }

  // ---- static tracks: the buffer, the head and the loop
  public int setPlaybackHeadPosition(int positionInFrames) {
    if (mDataLoadMode == MODE_STREAM || mState == STATE_UNINITIALIZED || getPlayState() == PLAYSTATE_PLAYING) return ERROR_INVALID_OPERATION;
    if (!(0 <= positionInFrames && positionInFrames <= mNativeBufferSizeInFrames)) return ERROR_BAD_VALUE;
    mStaticPos = positionInFrames;
    return SUCCESS;
  }
  public int setLoopPoints(int startInFrames, int endInFrames, int loopCount) {
    if (mDataLoadMode == MODE_STREAM || mState == STATE_UNINITIALIZED || getPlayState() == PLAYSTATE_PLAYING) return ERROR_INVALID_OPERATION;
    if (loopCount != 0 && !(0 <= startInFrames && startInFrames < mNativeBufferSizeInFrames && startInFrames < endInFrames
        && endInFrames <= mNativeBufferSizeInFrames)) {
      return ERROR_BAD_VALUE;
    }
    mLoopStart = startInFrames;
    mLoopEnd = endInFrames;
    mLoopCount = mLoopsLeft = loopCount;
    // a loop that starts past the head moves the head there (as the static proxy does)
    if (loopCount != 0 && mStaticPos > endInFrames) mStaticPos = startInFrames;
    return SUCCESS;
  }
  public int reloadStaticData() {
    if (mDataLoadMode == MODE_STREAM || mState != STATE_INITIALIZED) return ERROR_INVALID_OPERATION;
    if (getPlayState() == PLAYSTATE_PLAYING) return ERROR_INVALID_OPERATION;
    mStaticPos = 0;
    mLoopsLeft = mLoopCount;
    a2w.Audio.trackControl(mTrack, 4);   // the position starts at 0 again
    return SUCCESS;
  }
  private void staticPlay() {
    mStaticBase = a2w.Audio.trackPosition(mTrack);
    a2w.Audio.trackStaticPlay(mTrack, mStaticPos, mLoopStart, mLoopEnd, mLoopsLeft, pageRate());
  }
  /** where a static track stopped: the head moves on by what played, through the loops */
  private void staticPause() {
    a2w.Audio.trackControl(mTrack, 2);
    int played = a2w.Audio.trackPosition(mTrack) - mStaticBase, frames = mStatic == null ? 0 : mStatic.length / mChannelCount;
    int pos = mStaticPos;
    boolean loop = mLoopsLeft != 0 && pos < mLoopEnd && mLoopStart < mLoopEnd;
    int first = mLoopEnd - pos;
    if (!loop || played < first) {
      pos += played;
    } else {   // the loop's end was reached: each pass through the loop after it takes one of the loops left
      int rest = played - first, len = mLoopEnd - mLoopStart, full = rest / len;
      if (mLoopsLeft > 0 && full >= mLoopsLeft) {
        pos = mLoopEnd + rest - mLoopsLeft * len;
        mLoopsLeft = 0;
      } else {
        if (mLoopsLeft > 0) mLoopsLeft -= full + 1;
        pos = mLoopStart + rest % len;
      }
    }
    mStaticPos = Math.min(pos, frames);
  }

  // ---- play, pause, stop, flush
  public void play() throws IllegalStateException {
    if (mState != STATE_INITIALIZED) throw new IllegalStateException("play() called on uninitialized AudioTrack.");
    synchronized (mPlayStateLock) {
      if (mPlayState == PLAYSTATE_PLAYING) return;
      if (mDataLoadMode == MODE_STATIC) staticPlay();
      else a2w.Audio.trackControl(mTrack, 1);
      mPlayState = PLAYSTATE_PLAYING;
      mPlayStateLock.notifyAll();
    }
    shapersPlaying(true);
    baseStart();
    startPositionChecks();
    if (!mRouted) {
      mRouted = true;
      routingChanged();
    }
  }
  public void pause() throws IllegalStateException {
    if (mState != STATE_INITIALIZED) throw new IllegalStateException("pause() called on uninitialized AudioTrack.");
    synchronized (mPlayStateLock) {
      if (mPlayState == PLAYSTATE_PLAYING) {
        if (mDataLoadMode == MODE_STATIC) staticPause();
        else a2w.Audio.trackControl(mTrack, 2);
        mPausedNanos = System.nanoTime();
      }
      mPlayState = PLAYSTATE_PAUSED;
      mPlayStateLock.notifyAll();
    }
    shapersPlaying(false);
    basePause();
    stopPositionChecks();
  }
  public void stop() throws IllegalStateException {
    if (mState != STATE_INITIALIZED) throw new IllegalStateException("stop() called on uninitialized AudioTrack.");
    synchronized (mPlayStateLock) {
      if (mStretch != null && mPlayState == PLAYSTATE_PLAYING) {   // what the stretcher holds plays out too
        short[] rest = mStretch.drain();
        if (rest.length > 0) a2w.Audio.trackWrite(mTrack, rest, 0, rest.length, rest.length / mChannelCount * mStretch.tempo(), pageRate());
      } else if (mStretch != null) {
        mStretch.clear();
      }
      a2w.Audio.trackControl(mTrack, 3);
      if (mDataLoadMode == MODE_STATIC) {   // the head and the loop are cleared
        mStaticPos = 0;
        mLoopStart = mLoopEnd = mLoopCount = mLoopsLeft = 0;
      }
      mPlayState = PLAYSTATE_STOPPED;
      mPlayStateLock.notifyAll();
    }
    shapersPlaying(false);
    baseStop();
    stopPositionChecks();
    mNewPosition = mUpdatePeriod;
  }
  public void flush() {
    if (mState != STATE_INITIALIZED || mDataLoadMode == MODE_STATIC) return;
    synchronized (mPlayStateLock) {
      if (mPlayState == PLAYSTATE_PLAYING) return;
      a2w.Audio.trackControl(mTrack, 4);
      if (mStretch != null) mStretch.clear();
      mMarkerPosition = 0;
      mMarkerReached = false;
      mUpdatePeriod = 0;
    }
  }

  // ---- writing
  public int write(byte[] audioData, int offsetInBytes, int sizeInBytes) { return write(audioData, offsetInBytes, sizeInBytes, WRITE_BLOCKING); }
  public int write(byte[] audioData, int offsetInBytes, int sizeInBytes, int writeMode) {
    if (mState == STATE_UNINITIALIZED || mAudioFormat == AudioFormat.ENCODING_PCM_FLOAT) return ERROR_INVALID_OPERATION;
    if (writeMode != WRITE_BLOCKING && writeMode != WRITE_NON_BLOCKING) return ERROR_BAD_VALUE;
    if (audioData == null || offsetInBytes < 0 || sizeInBytes < 0 || offsetInBytes + sizeInBytes < 0 || offsetInBytes + sizeInBytes > audioData.length) {
      return ERROR_BAD_VALUE;
    }
    int frames = sizeInBytes / mFrameSize;
    short[] s = toShorts(audioData, offsetInBytes, frames * mChannelCount);
    int r = writeSamples(s, frames, writeMode == WRITE_BLOCKING);
    return r < 0 ? r : r * mFrameSize;
  }
  public int write(short[] audioData, int offsetInShorts, int sizeInShorts) { return write(audioData, offsetInShorts, sizeInShorts, WRITE_BLOCKING); }
  public int write(short[] audioData, int offsetInShorts, int sizeInShorts, int writeMode) {
    if (mState == STATE_UNINITIALIZED || mAudioFormat == AudioFormat.ENCODING_PCM_FLOAT
        || mAudioFormat > AudioFormat.ENCODING_LEGACY_SHORT_ARRAY_THRESHOLD) {
      return ERROR_INVALID_OPERATION;
    }
    if (writeMode != WRITE_BLOCKING && writeMode != WRITE_NON_BLOCKING) return ERROR_BAD_VALUE;
    if (audioData == null || offsetInShorts < 0 || sizeInShorts < 0 || offsetInShorts + sizeInShorts < 0 || offsetInShorts + sizeInShorts > audioData.length) {
      return ERROR_BAD_VALUE;
    }
    int frames = sizeInShorts / mChannelCount;
    short[] s;
    if (mAudioFormat == AudioFormat.ENCODING_PCM_8BIT) {   // the shorts carry 8-bit samples, two to a short
      byte[] b = new byte[sizeInShorts * 2];
      for (int i = 0; i < sizeInShorts; i++) { b[2 * i] = (byte) audioData[offsetInShorts + i]; b[2 * i + 1] = (byte) (audioData[offsetInShorts + i] >> 8); }
      frames = sizeInShorts * 2 / mChannelCount;
      s = toShorts(b, 0, frames * mChannelCount);
      int r = writeSamples(s, frames, writeMode == WRITE_BLOCKING);
      return r < 0 ? r : r * mChannelCount / 2;
    }
    s = java.util.Arrays.copyOfRange(audioData, offsetInShorts, offsetInShorts + frames * mChannelCount);
    int r = writeSamples(s, frames, writeMode == WRITE_BLOCKING);
    return r < 0 ? r : r * mChannelCount;
  }
  public int write(float[] audioData, int offsetInFloats, int sizeInFloats, int writeMode) {
    if (mState == STATE_UNINITIALIZED) return ERROR_INVALID_OPERATION;
    if (mAudioFormat != AudioFormat.ENCODING_PCM_FLOAT) return ERROR_INVALID_OPERATION;
    if (writeMode != WRITE_BLOCKING && writeMode != WRITE_NON_BLOCKING) return ERROR_BAD_VALUE;
    if (audioData == null || offsetInFloats < 0 || sizeInFloats < 0 || offsetInFloats + sizeInFloats < 0 || offsetInFloats + sizeInFloats > audioData.length) {
      return ERROR_BAD_VALUE;
    }
    int frames = sizeInFloats / mChannelCount;
    short[] s = new short[frames * mChannelCount];
    for (int i = 0; i < s.length; i++) s[i] = floatToShort(audioData[offsetInFloats + i]);
    int r = writeSamples(s, frames, writeMode == WRITE_BLOCKING);
    return r < 0 ? r : r * mChannelCount;
  }
  public int write(ByteBuffer audioData, int sizeInBytes, int writeMode) {
    if (mState == STATE_UNINITIALIZED) return ERROR_INVALID_OPERATION;
    if (writeMode != WRITE_BLOCKING && writeMode != WRITE_NON_BLOCKING) return ERROR_BAD_VALUE;
    if (audioData == null || sizeInBytes < 0 || sizeInBytes > audioData.remaining()) return ERROR_BAD_VALUE;
    int frames = sizeInBytes / mFrameSize;
    byte[] d = new byte[frames * mFrameSize];
    audioData.duplicate().get(d);
    short[] s;
    if (mAudioFormat == AudioFormat.ENCODING_PCM_FLOAT) {
      ByteBuffer b = ByteBuffer.wrap(d).order(ByteOrder.LITTLE_ENDIAN);
      s = new short[frames * mChannelCount];
      for (int i = 0; i < s.length; i++) s[i] = floatToShort(b.getFloat(4 * i));
    } else {
      s = toShorts(d, 0, frames * mChannelCount);
    }
    int r = writeSamples(s, frames, writeMode == WRITE_BLOCKING);
    if (r <= 0) return r;
    audioData.position(audioData.position() + r * mFrameSize);
    return r * mFrameSize;
  }
  public int write(ByteBuffer audioData, int sizeInBytes, int writeMode, long timestamp) {
    if (mState == STATE_UNINITIALIZED) return ERROR_INVALID_OPERATION;
    if (writeMode != WRITE_BLOCKING && writeMode != WRITE_NON_BLOCKING) return ERROR_BAD_VALUE;
    if (mDataLoadMode != MODE_STREAM) return ERROR_INVALID_OPERATION;
    // the page has no hardware A/V sync: the presentation time is not used
    return write(audioData, sizeInBytes, writeMode);
  }
  private static short floatToShort(float f) {
    float v = f * 32768f;
    return (short) (v >= 32767f ? 32767 : v <= -32768f ? -32768 : Math.round(v));
  }
  /** samples of the track's encoding (little endian) as 16-bit ones */
  private short[] toShorts(byte[] b, int off, int samples) {
    short[] s = new short[samples];
    switch (mAudioFormat) {
      case AudioFormat.ENCODING_PCM_8BIT:
        for (int i = 0; i < samples; i++) s[i] = (short) (((b[off + i] & 0xFF) - 128) << 8);
        break;
      case AudioFormat.ENCODING_PCM_24BIT_PACKED:
        for (int i = 0; i < samples; i++) s[i] = (short) ((b[off + 3 * i + 1] & 0xFF) | (b[off + 3 * i + 2] << 8));
        break;
      case AudioFormat.ENCODING_PCM_32BIT:
        for (int i = 0; i < samples; i++) s[i] = (short) ((b[off + 4 * i + 2] & 0xFF) | (b[off + 4 * i + 3] << 8));
        break;
      case AudioFormat.ENCODING_PCM_FLOAT: {
        ByteBuffer bb = ByteBuffer.wrap(b, off, samples * 4).order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < samples; i++) s[i] = floatToShort(bb.getFloat(off + 4 * i));
        break;
      }
      default:
        for (int i = 0; i < samples; i++) s[i] = (short) ((b[off + 2 * i] & 0xFF) | (b[off + 2 * i + 1] << 8));
    }
    return s;
  }
  /** frames written: a static track's buffer, or the stream's queue; returns the frames taken */
  private int writeSamples(short[] s, int frames, boolean blocking) {
    if (frames <= 0) return 0;
    if (mDataLoadMode == MODE_STATIC) {
      int n = Math.min(frames, mNativeBufferSizeInFrames);
      if (mStatic == null) mStatic = new short[0];
      if (mStatic.length < n * mChannelCount) mStatic = java.util.Arrays.copyOf(mStatic, n * mChannelCount);
      System.arraycopy(s, 0, mStatic, 0, n * mChannelCount);
      a2w.Audio.trackStatic(mTrack, mStatic, mStatic.length);
      if (mState == STATE_NO_STATIC_DATA) mState = STATE_INITIALIZED;
      return n;
    }
    dualMono(s, frames);
    boolean playing = getPlayState() == PLAYSTATE_PLAYING;
    int n = frames;
    if (!playing || !blocking) n = Math.min(frames, a2w.Audio.trackSpace(mTrack));   // only what fits
    if (n <= 0) return 0;
    short[] out = s;
    double src = n;
    if (mStretch != null && Math.abs(mStretch.tempo() - 1f) > 1e-4f) {
      out = mStretch.process(s, 0, n);
      src = out.length / (double) mChannelCount * mStretch.tempo();
    } else if (n < frames) {
      out = java.util.Arrays.copyOf(s, n * mChannelCount);
    }
    if (out.length == 0) return n;
    double wait = a2w.Audio.trackWrite(mTrack, out, 0, out.length, src, pageRate());
    if (blocking && playing) {   // wait while the queue is longer than the buffer
      while (wait > 0 && getPlayState() == PLAYSTATE_PLAYING && mState == STATE_INITIALIZED) {
        try { Thread.sleep(Math.max(1, Math.min(50, (long) Math.ceil(wait)))); } catch (InterruptedException e) { Thread.currentThread().interrupt(); break; }
        wait = a2w.Audio.trackWait(mTrack);
      }
    }
    return n;
  }
  private void dualMono(short[] s, int frames) {
    if (mDualMonoMode == DUAL_MONO_MODE_OFF || mChannelCount != 2) return;
    for (int i = 0; i < frames; i++) {
      int l = s[2 * i], r = s[2 * i + 1];
      switch (mDualMonoMode) {
        case DUAL_MONO_MODE_LL: s[2 * i + 1] = (short) l; break;
        case DUAL_MONO_MODE_RR: s[2 * i] = (short) r; break;
        default: s[2 * i] = s[2 * i + 1] = (short) ((l + r) / 2);
      }
    }
  }

  // ---- effects: the session's insert effects process the track; an auxiliary effect gets a send
  private int mAuxFx;
  public int attachAuxEffect(int effectId) {
    if (mState == STATE_UNINITIALIZED) return ERROR_INVALID_OPERATION;
    int fx = 0;
    if (effectId != 0) {
      fx = android.media.audiofx.AudioEffect.auxEffectFx(effectId);
      if (fx == -1) return ERROR_BAD_VALUE;           // no effect with that id on the output mix
      if (fx == -2) return ERROR_INVALID_OPERATION;   // not an auxiliary effect
    }
    mAuxFx = fx;
    a2w.AudioFx.trackAux(mTrack, mAuxFx, mAuxLevel);
    return SUCCESS;
  }
  public int setAuxEffectSendLevel(float level) {
    if (mState == STATE_UNINITIALIZED) return ERROR_INVALID_OPERATION;
    mAuxLevel = clamp(level);
    a2w.AudioFx.trackAux(mTrack, mAuxFx, mAuxLevel);
    return SUCCESS;
  }

  // ---- routing: the page's one output
  @Override public boolean setPreferredDevice(AudioDeviceInfo deviceInfo) {
    if (deviceInfo != null && !deviceInfo.isSink()) return false;
    mPreferredDevice = deviceInfo;
    return true;
  }
  @Override public AudioDeviceInfo getPreferredDevice() { return mPreferredDevice; }
  @Override public AudioDeviceInfo getRoutedDevice() {
    return mRouted && mState != STATE_UNINITIALIZED ? AudioDeviceInfo.speaker() : null;
  }
  @Override public void addOnRoutingChangedListener(AudioRouting.OnRoutingChangedListener listener, Handler handler) {
    if (listener == null) return;
    synchronized (mRoutingListeners) {
      if (mRoutingListeners.containsKey(listener)) return;
      Looper looper = handler != null ? handler.getLooper() : Looper.myLooper() != null ? Looper.myLooper() : Looper.getMainLooper();
      mRoutingListeners.put(listener, new Handler(looper));
    }
  }
  @Override public void removeOnRoutingChangedListener(AudioRouting.OnRoutingChangedListener listener) {
    synchronized (mRoutingListeners) { mRoutingListeners.remove(listener); }
  }
  @Deprecated public void addOnRoutingChangedListener(OnRoutingChangedListener listener, Handler handler) {
    addOnRoutingChangedListener((AudioRouting.OnRoutingChangedListener) listener, handler);
  }
  @Deprecated public void removeOnRoutingChangedListener(OnRoutingChangedListener listener) {
    removeOnRoutingChangedListener((AudioRouting.OnRoutingChangedListener) listener);
  }
  private void routingChanged() {
    ArrayList<java.util.Map.Entry<AudioRouting.OnRoutingChangedListener, Handler>> l;
    synchronized (mRoutingListeners) { l = new ArrayList<>(mRoutingListeners.entrySet()); }
    for (java.util.Map.Entry<AudioRouting.OnRoutingChangedListener, Handler> e : l) {
      e.getValue().post(() -> e.getKey().onRoutingChanged(this));
    }
  }
}
