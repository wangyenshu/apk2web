package android.media;

import android.os.Handler;
import android.os.Looper;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import org.teavm.jso.JSBody;
import org.teavm.jso.typedarrays.Int16Array;

/**
 * PCM capture from the page's microphone (getUserMedia, which asks the user first): samples arrive in a queue as the
 * browser records them, resampled to the requested rate; read() takes them, blocking until enough have come (or the
 * microphone was refused). Recording needs the app's RECORD_AUDIO permission, as on a device.
 */
public class AudioRecord implements AudioRouting, MicrophoneDirection, AudioRecordingMonitor {
  public static final int ERROR = -1, ERROR_BAD_VALUE = -2, ERROR_DEAD_OBJECT = -6, ERROR_INVALID_OPERATION = -3, SUCCESS = 0;
  public static final int READ_BLOCKING = 0, READ_NON_BLOCKING = 1;
  public static final int RECORDSTATE_RECORDING = 3, RECORDSTATE_STOPPED = 1;
  public static final int STATE_INITIALIZED = 1, STATE_UNINITIALIZED = 0;

  private final int mSource, mRate, mChannelMask, mChannels, mEncoding, mBufferBytes, mSessionId;
  private int mId, mState = STATE_UNINITIALIZED, mRecordingState = RECORDSTATE_STOPPED;
  private long mFramesRead;
  private int mMarker, mPeriod;
  private long mNextPeriod;
  private OnRecordPositionUpdateListener mPositionListener;
  private Handler mPositionHandler;
  private AudioDeviceInfo mPreferredDevice;
  private android.media.metrics.LogSessionId mLogSessionId = android.media.metrics.LogSessionId.LOG_SESSION_ID_NONE;
  private final boolean mPrivacySensitive;
  private final ArrayList<AudioRouting.OnRoutingChangedListener> mRoutingListeners = new ArrayList<>();
  /** a playback capture's configuration (the record source is the remote submix then), and its bus while recording */
  private AudioPlaybackCaptureConfiguration mCapture;
  private int mCaptureId;
  private static final ArrayList<AudioRecord> sCapturing = new ArrayList<>();
  /** (runtime) the projection stopped: its captures hear nothing more (their audio policy is gone) */
  public static void a2w$projectionStopped(android.media.projection.IMediaProjection projection) {
    ArrayList<AudioRecord> l;
    synchronized (sCapturing) { l = new ArrayList<>(sCapturing); }
    for (AudioRecord r : l) if (r.mCapture.getMediaProjection().getProjection() == projection) r.endCapture();
  }
  private void endCapture() {
    synchronized (sCapturing) { sCapturing.remove(this); }
    if (mCaptureId != 0) { a2w.Audio.captureStop(mCaptureId); mCaptureId = 0; }
  }

  public AudioRecord(int audioSource, int sampleRateInHz, int channelConfig, int audioFormat, int bufferSizeInBytes) throws IllegalArgumentException {
    this(audioSource, sampleRateInHz, channelConfig, audioFormat, bufferSizeInBytes, false);
  }
  AudioRecord(int audioSource, int sampleRateInHz, int channelConfig, int audioFormat, int bufferSizeInBytes, boolean privacySensitive) {
    this(audioSource, sampleRateInHz, channelConfig, audioFormat, bufferSizeInBytes, privacySensitive, null);
  }
  AudioRecord(int audioSource, int sampleRateInHz, int channelConfig, int audioFormat, int bufferSizeInBytes, boolean privacySensitive,
      AudioPlaybackCaptureConfiguration capture) {
    mCapture = capture;
    if (audioSource < MediaRecorder.AudioSource.DEFAULT || audioSource > MediaRecorder.getAudioSourceMax() && audioSource != 1999 && audioSource != 1998) {
      throw new IllegalArgumentException("Invalid audio source " + audioSource);
    }
    if (sampleRateInHz < AudioFormat.SAMPLE_RATE_HZ_MIN || sampleRateInHz > AudioFormat.SAMPLE_RATE_HZ_MAX) {
      throw new IllegalArgumentException(sampleRateInHz + "Hz is not a supported sample rate.");
    }
    int channels;
    switch (channelConfig) {
      case AudioFormat.CHANNEL_IN_DEFAULT: case AudioFormat.CHANNEL_IN_MONO: case AudioFormat.CHANNEL_CONFIGURATION_MONO: channels = 1; break;
      case AudioFormat.CHANNEL_IN_STEREO: case AudioFormat.CHANNEL_CONFIGURATION_STEREO: channels = 2; break;
      default: throw new IllegalArgumentException("Unsupported channel configuration.");
    }
    int encoding = audioFormat == AudioFormat.ENCODING_DEFAULT ? AudioFormat.ENCODING_PCM_16BIT : audioFormat;
    if (encoding != AudioFormat.ENCODING_PCM_16BIT && encoding != AudioFormat.ENCODING_PCM_8BIT && encoding != AudioFormat.ENCODING_PCM_FLOAT) {
      throw new IllegalArgumentException("Unsupported sample encoding " + audioFormat + ". Should be ENCODING_PCM_8BIT, ENCODING_PCM_16BIT, or ENCODING_PCM_FLOAT.");
    }
    int frameBytes = channels * bytes(encoding);
    if (bufferSizeInBytes % frameBytes != 0 || bufferSizeInBytes < 1) throw new IllegalArgumentException("Invalid audio buffer size " + bufferSizeInBytes + " (frame size " + frameBytes + ")");
    mSource = audioSource;
    mRate = sampleRateInHz;
    mChannelMask = channels == 2 ? AudioFormat.CHANNEL_IN_STEREO : AudioFormat.CHANNEL_IN_MONO;
    mChannels = channels;
    mEncoding = encoding;
    mBufferBytes = bufferSizeInBytes;
    mPrivacySensitive = privacySensitive || audioSource == MediaRecorder.AudioSource.CAMCORDER || audioSource == MediaRecorder.AudioSource.VOICE_COMMUNICATION;
    mSessionId = AudioManager.newSessionId();
    android.app.Application app = a2w.ActivityThread.application();
    boolean permitted = app == null || app.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED;
    if (!permitted || (capture == null && !micAvailable())) {
      android.util.Log.e("AudioRecord", "Could not get audio input for session " + mSessionId + ", record source " + audioSource
          + (permitted ? ": no microphone" : ": RECORD_AUDIO not granted"));
      return;
    }
    // the queue holds a few buffers' worth: older samples are dropped (an overrun) when the app reads too slowly
    mId = recCreate(mRate, mChannels, Math.max(mBufferBytes / bytes(encoding) * 4, mRate * mChannels));
    a2w.AudioFx.recorderSession(mId, mSessionId);   // the session's AEC/AGC/NS effects constrain the microphone
    mState = STATE_INITIALIZED;
  }
  private static int bytes(int encoding) { return encoding == AudioFormat.ENCODING_PCM_8BIT ? 1 : encoding == AudioFormat.ENCODING_PCM_FLOAT ? 4 : 2; }

  public static class Builder {
    private int mSource = MediaRecorder.AudioSource.DEFAULT;
    private AudioFormat mFormat;
    private int mBufferSize;
    private boolean mPrivacySensitive;
    public Builder() {}
    public Builder setAudioSource(int source) throws IllegalArgumentException {
      if (source < MediaRecorder.AudioSource.DEFAULT || source > MediaRecorder.getAudioSourceMax()) throw new IllegalArgumentException("Invalid audio source " + source);
      mSource = source;
      return this;
    }
    public Builder setContext(android.content.Context context) { if (context == null) throw new NullPointerException("Illegal null context"); return this; }
    public Builder setAudioFormat(AudioFormat format) throws IllegalArgumentException {
      if (format == null) throw new IllegalArgumentException("Illegal null AudioFormat argument");
      mFormat = format;
      return this;
    }
    public Builder setBufferSizeInBytes(int bufferSizeInBytes) throws IllegalArgumentException {
      if (bufferSizeInBytes <= 0) throw new IllegalArgumentException("Invalid buffer size " + bufferSizeInBytes);
      mBufferSize = bufferSizeInBytes;
      return this;
    }
    private AudioPlaybackCaptureConfiguration mCapture;
    /** records the app's playback the configuration admits (the projection must be current when built) */
    public Builder setAudioPlaybackCaptureConfig(AudioPlaybackCaptureConfiguration config) {
      if (config == null) throw new NullPointerException("Illegal null AudioPlaybackCaptureConfiguration argument");
      mCapture = config;
      return this;
    }
    public Builder setPrivacySensitive(boolean privacySensitive) { mPrivacySensitive = privacySensitive; return this; }
    public AudioRecord build() throws UnsupportedOperationException {
      int rate = mFormat != null && mFormat.getSampleRate() > 0 ? mFormat.getSampleRate() : 48000;
      int mask = mFormat != null && mFormat.getChannelMask() != 0 ? mFormat.getChannelMask() : AudioFormat.CHANNEL_IN_MONO;
      int encoding = mFormat != null && mFormat.getEncoding() != AudioFormat.ENCODING_INVALID ? mFormat.getEncoding() : AudioFormat.ENCODING_PCM_16BIT;
      int size = mBufferSize > 0 ? mBufferSize : getMinBufferSize(rate, mask, encoding);
      if (mCapture != null) {
        // (the audio policy the capture registers needs the projection: a stopped one is refused)
        if (!a2w.MediaProjectionService.isCurrentProjection(mCapture.getMediaProjection().getProjection())) {
          throw new UnsupportedOperationException("Error: could not register audio policy");
        }
        try {
          return new AudioRecord(MediaRecorder.AudioSource.REMOTE_SUBMIX, rate, mask, encoding, size, mPrivacySensitive, mCapture);
        } catch (IllegalArgumentException e) {
          throw new UnsupportedOperationException(e.getMessage());
        }
      }
      try {
        return new AudioRecord(mSource, rate, mask, encoding, size, mPrivacySensitive);
      } catch (IllegalArgumentException e) {
        throw new UnsupportedOperationException(e.getMessage());
      }
    }
  }
  public interface OnRecordPositionUpdateListener {
    void onMarkerReached(AudioRecord recorder);
    void onPeriodicNotification(AudioRecord recorder);
  }
  public interface OnRoutingChangedListener extends AudioRouting.OnRoutingChangedListener {
    void onRoutingChanged(AudioRecord audioRecord);
    @Override default void onRoutingChanged(AudioRouting router) { if (router instanceof AudioRecord) onRoutingChanged((AudioRecord) router); }
  }
  public static final class MetricsConstants {
    private MetricsConstants() {}
    public static final String ATTRIBUTES = "android.media.audiorecord.attributes";
    public static final String CHANNELS = "android.media.audiorecord.channels";
    public static final String ENCODING = "android.media.audiorecord.encoding";
    public static final String LATENCY = "android.media.audiorecord.latency";
    public static final String SAMPLERATE = "android.media.audiorecord.samplerate";
    public static final String SOURCE = "android.media.audiorecord.source";
  }

  // ---------------------------------------------------------------- state
  public static int getMinBufferSize(int sampleRateInHz, int channelConfig, int audioFormat) {
    int channels;
    switch (channelConfig) {
      case AudioFormat.CHANNEL_IN_DEFAULT: case AudioFormat.CHANNEL_IN_MONO: case AudioFormat.CHANNEL_CONFIGURATION_MONO: channels = 1; break;
      case AudioFormat.CHANNEL_IN_STEREO: case AudioFormat.CHANNEL_CONFIGURATION_STEREO: channels = 2; break;
      default: return ERROR_BAD_VALUE;
    }
    if (sampleRateInHz < AudioFormat.SAMPLE_RATE_HZ_MIN || sampleRateInHz > AudioFormat.SAMPLE_RATE_HZ_MAX) return ERROR_BAD_VALUE;
    int enc = audioFormat == AudioFormat.ENCODING_DEFAULT ? AudioFormat.ENCODING_PCM_16BIT : audioFormat;
    if (enc != AudioFormat.ENCODING_PCM_16BIT && enc != AudioFormat.ENCODING_PCM_8BIT && enc != AudioFormat.ENCODING_PCM_FLOAT) return ERROR_BAD_VALUE;
    if (!micAvailable()) return ERROR;
    int frames = Math.max(1024, sampleRateInHz / 25);   // 40 ms, at least the browser's processing block
    return frames * channels * bytes(enc);
  }
  public void release() {
    endCapture();
    if (mId != 0) { recRelease(mId); mId = 0; }
    mRecordingState = RECORDSTATE_STOPPED;
    mState = STATE_UNINITIALIZED;
  }
  @Override protected void finalize() { release(); }
  public int getSampleRate() { return mRate; }
  public int getAudioSource() { return mSource; }
  public int getAudioFormat() { return mEncoding; }
  public int getChannelConfiguration() { return mChannelMask; }
  public AudioFormat getFormat() {
    return new AudioFormat.Builder().setSampleRate(mRate).setEncoding(mEncoding).setChannelMask(mChannelMask).build();
  }
  public int getChannelCount() { return mChannels; }
  public int getState() { return mState; }
  public int getRecordingState() { return mRecordingState; }
  public int getBufferSizeInFrames() { return mBufferBytes / (mChannels * bytes(mEncoding)); }
  public int getNotificationMarkerPosition() { return mMarker; }
  public int getPositionNotificationPeriod() { return mPeriod; }
  /** frames captured so far, and now */
  public int getTimestamp(AudioTimestamp outTimestamp, int timebase) {
    if (outTimestamp == null || timebase != AudioTimestamp.TIMEBASE_MONOTONIC && timebase != AudioTimestamp.TIMEBASE_BOOTTIME) throw new IllegalArgumentException();
    if (mId == 0 || mRecordingState != RECORDSTATE_RECORDING) return ERROR_INVALID_OPERATION;
    outTimestamp.framePosition = recCaptured(mId) / mChannels;
    outTimestamp.nanoTime = timebase == AudioTimestamp.TIMEBASE_BOOTTIME ? android.os.SystemClock.elapsedRealtimeNanos() : System.nanoTime();
    return SUCCESS;
  }
  public int getAudioSessionId() { return mSessionId; }
  public boolean isPrivacySensitive() { return mPrivacySensitive; }

  // ---------------------------------------------------------------- recording
  public void startRecording() throws IllegalStateException {
    if (mState != STATE_INITIALIZED) throw new IllegalStateException("startRecording() called on an uninitialized AudioRecord.");
    if (mRecordingState == RECORDSTATE_RECORDING) return;
    mFramesRead = 0;
    mNextPeriod = mPeriod;
    if (mCapture != null) {
      // the app's playback the configuration admits (its usage rules; its uid rules admit the app or nothing)
      mCaptureId = a2w.Audio.captureStart(AudioPlaybackCaptureConfiguration.a2w$list(mCapture.getMatchingUsages()),
          AudioPlaybackCaptureConfiguration.a2w$list(mCapture.getExcludeUsages()), !mCapture.a2w$admitsUid(android.os.Process.myUid()));
      a2w.Audio.recCapture(mId, mCaptureId);
      synchronized (sCapturing) { sCapturing.add(this); }
    }
    recStart(mId);
    mRecordingState = RECORDSTATE_RECORDING;
    notifyRecordingCallbacks();
  }
  public void startRecording(MediaSyncEvent syncEvent) throws IllegalStateException {
    if (mState != STATE_INITIALIZED) throw new IllegalStateException("startRecording() called on an uninitialized AudioRecord.");
    startRecording();
  }
  public void stop() throws IllegalStateException {
    if (mState != STATE_INITIALIZED) throw new IllegalStateException("stop() called on an uninitialized AudioRecord.");
    if (mRecordingState != RECORDSTATE_RECORDING) return;
    recStop(mId);
    endCapture();
    mRecordingState = RECORDSTATE_STOPPED;
    notifyRecordingCallbacks();
  }
  /** samples (16-bit, interleaved) as they come: all of n when blocking, else what has come */
  private int readSamples(short[] out, int off, int n, boolean blocking) {
    if (mState != STATE_INITIALIZED || mRecordingState != RECORDSTATE_RECORDING) return ERROR_INVALID_OPERATION;
    int got = 0;
    while (got < n) {
      Int16Array chunk = recRead(mId, n - got);
      int len = chunk.getLength();
      for (int i = 0; i < len; i++) out[off + got + i] = chunk.get(i);
      got += len;
      if (got >= n || !blocking) break;
      if (recState(mId) < 0) break;
      if (mRecordingState != RECORDSTATE_RECORDING) break;
      try { Thread.sleep(10); } catch (InterruptedException e) { Thread.currentThread().interrupt(); break; }
    }
    if (got == 0 && recState(mId) < 0) return ERROR_DEAD_OBJECT;
    advance(got / mChannels);
    return got;
  }
  private void advance(int frames) {
    long before = mFramesRead;
    mFramesRead += frames;
    final OnRecordPositionUpdateListener l = mPositionListener;
    if (l == null) return;
    Handler h = mPositionHandler != null ? mPositionHandler : new Handler(Looper.getMainLooper());
    if (mMarker > 0 && before < mMarker && mFramesRead >= mMarker) h.post(() -> l.onMarkerReached(this));
    if (mPeriod > 0) {
      while (mFramesRead >= mNextPeriod) { mNextPeriod += mPeriod; h.post(() -> l.onPeriodicNotification(this)); }
    }
  }
  public int read(byte[] audioData, int offsetInBytes, int sizeInBytes) { return read(audioData, offsetInBytes, sizeInBytes, READ_BLOCKING); }
  public int read(byte[] audioData, int offsetInBytes, int sizeInBytes, int readMode) {
    if (mState != STATE_INITIALIZED || mEncoding == AudioFormat.ENCODING_PCM_FLOAT) return ERROR_INVALID_OPERATION;
    if (readMode != READ_BLOCKING && readMode != READ_NON_BLOCKING) return ERROR_BAD_VALUE;
    if (audioData == null || offsetInBytes < 0 || sizeInBytes < 0 || offsetInBytes + sizeInBytes > audioData.length) return ERROR_BAD_VALUE;
    if (mEncoding == AudioFormat.ENCODING_PCM_8BIT) {
      short[] s = new short[sizeInBytes];
      int n = readSamples(s, 0, s.length, readMode == READ_BLOCKING);
      for (int i = 0; i < n; i++) audioData[offsetInBytes + i] = (byte) ((s[i] >> 8) + 128);
      return n;
    }
    short[] s = new short[sizeInBytes / 2];
    int n = readSamples(s, 0, s.length, readMode == READ_BLOCKING);
    for (int i = 0; i < n; i++) { audioData[offsetInBytes + 2 * i] = (byte) s[i]; audioData[offsetInBytes + 2 * i + 1] = (byte) (s[i] >> 8); }
    return n < 0 ? n : n * 2;
  }
  public int read(short[] audioData, int offsetInShorts, int sizeInShorts) { return read(audioData, offsetInShorts, sizeInShorts, READ_BLOCKING); }
  public int read(short[] audioData, int offsetInShorts, int sizeInShorts, int readMode) {
    if (mState != STATE_INITIALIZED || mEncoding == AudioFormat.ENCODING_PCM_FLOAT) return ERROR_INVALID_OPERATION;
    if (readMode != READ_BLOCKING && readMode != READ_NON_BLOCKING) return ERROR_BAD_VALUE;
    if (audioData == null || offsetInShorts < 0 || sizeInShorts < 0 || offsetInShorts + sizeInShorts > audioData.length) return ERROR_BAD_VALUE;
    return readSamples(audioData, offsetInShorts, sizeInShorts, readMode == READ_BLOCKING);
  }
  public int read(float[] audioData, int offsetInFloats, int sizeInFloats, int readMode) {
    if (mState == STATE_UNINITIALIZED) return ERROR_INVALID_OPERATION;
    if (mEncoding != AudioFormat.ENCODING_PCM_FLOAT) return ERROR_INVALID_OPERATION;
    if (readMode != READ_BLOCKING && readMode != READ_NON_BLOCKING) return ERROR_BAD_VALUE;
    if (audioData == null || offsetInFloats < 0 || sizeInFloats < 0 || offsetInFloats + sizeInFloats > audioData.length) return ERROR_BAD_VALUE;
    short[] s = new short[sizeInFloats];
    int n = readSamples(s, 0, s.length, readMode == READ_BLOCKING);
    for (int i = 0; i < n; i++) audioData[offsetInFloats + i] = s[i] / 32768f;
    return n;
  }
  public int read(ByteBuffer audioBuffer, int sizeInBytes) { return read(audioBuffer, sizeInBytes, READ_BLOCKING); }
  public int read(ByteBuffer audioBuffer, int sizeInBytes, int readMode) {
    if (mState != STATE_INITIALIZED) return ERROR_INVALID_OPERATION;
    if (readMode != READ_BLOCKING && readMode != READ_NON_BLOCKING) return ERROR_BAD_VALUE;
    if (audioBuffer == null || sizeInBytes < 0) return ERROR_BAD_VALUE;
    sizeInBytes = Math.min(sizeInBytes, audioBuffer.capacity());
    if (mEncoding == AudioFormat.ENCODING_PCM_FLOAT) {
      float[] f = new float[sizeInBytes / 4];
      int n = read(f, 0, f.length, readMode);
      if (n <= 0) return n;
      ByteBuffer b = audioBuffer.duplicate().order(ByteOrder.nativeOrder());
      b.position(0);
      for (int i = 0; i < n; i++) b.putFloat(f[i]);
      return n * 4;
    }
    byte[] d = new byte[sizeInBytes];
    int n = read(d, 0, d.length, readMode);
    if (n <= 0) return n;
    ByteBuffer b = audioBuffer.duplicate();
    b.position(0);
    b.put(d, 0, n);
    return n;
  }
  public android.os.PersistableBundle getMetrics() {
    android.os.PersistableBundle b = new android.os.PersistableBundle();
    b.putInt(MetricsConstants.SAMPLERATE, mRate);
    b.putInt(MetricsConstants.CHANNELS, mChannels);
    b.putString(MetricsConstants.ENCODING, mEncoding == AudioFormat.ENCODING_PCM_FLOAT ? "AUDIO_FORMAT_PCM_FLOAT" : mEncoding == AudioFormat.ENCODING_PCM_8BIT
        ? "AUDIO_FORMAT_PCM_8_BIT" : "AUDIO_FORMAT_PCM_16_BIT");
    b.putString(MetricsConstants.SOURCE, String.valueOf(mSource));
    b.putInt(MetricsConstants.LATENCY, 1000 * getBufferSizeInFrames() / mRate);
    return b;
  }

  // ---------------------------------------------------------------- notifications
  public void setRecordPositionUpdateListener(OnRecordPositionUpdateListener listener) { setRecordPositionUpdateListener(listener, null); }
  public void setRecordPositionUpdateListener(OnRecordPositionUpdateListener listener, Handler handler) {
    mPositionListener = listener;
    mPositionHandler = handler;
  }
  public int setNotificationMarkerPosition(int markerInFrames) {
    if (mState == STATE_UNINITIALIZED) return ERROR_INVALID_OPERATION;
    mMarker = markerInFrames;
    return SUCCESS;
  }
  public int setPositionNotificationPeriod(int periodInFrames) {
    if (mState == STATE_UNINITIALIZED) return ERROR_INVALID_OPERATION;
    mPeriod = periodInFrames;
    mNextPeriod = mFramesRead + periodInFrames;
    return SUCCESS;
  }

  // ---------------------------------------------------------------- devices and monitoring
  @Override public AudioDeviceInfo getRoutedDevice() { return mRecordingState == RECORDSTATE_RECORDING ? AudioDeviceInfo.microphone() : null; }
  @Override public void addOnRoutingChangedListener(AudioRouting.OnRoutingChangedListener listener, Handler handler) {
    synchronized (mRoutingListeners) { if (listener != null && !mRoutingListeners.contains(listener)) mRoutingListeners.add(listener); }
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
  @Override public boolean setPreferredDevice(AudioDeviceInfo deviceInfo) {
    if (deviceInfo != null && !deviceInfo.isSource()) return false;
    mPreferredDevice = deviceInfo;
    return true;
  }
  @Override public AudioDeviceInfo getPreferredDevice() { return mPreferredDevice; }
  /** the page's microphone, as one omnidirectional built-in microphone */
  public List<MicrophoneInfo> getActiveMicrophones() throws java.io.IOException {
    List<MicrophoneInfo> l = new ArrayList<>();
    if (mRecordingState == RECORDSTATE_RECORDING) l.add(MicrophoneInfo.builtIn());
    return l;
  }
  private final ArrayList<Object[]> mRecordingCallbacks = new ArrayList<>();
  @Override public void registerAudioRecordingCallback(Executor executor, AudioManager.AudioRecordingCallback cb) {
    if (executor == null) throw new IllegalArgumentException("Illegal null Executor");
    if (cb == null) throw new IllegalArgumentException("Illegal null AudioRecordingCallback");
    synchronized (mRecordingCallbacks) { mRecordingCallbacks.add(new Object[] {executor, cb}); }
  }
  @Override public void unregisterAudioRecordingCallback(AudioManager.AudioRecordingCallback cb) {
    if (cb == null) throw new IllegalArgumentException("Illegal null AudioRecordingCallback argument");
    synchronized (mRecordingCallbacks) { mRecordingCallbacks.removeIf(e -> e[1] == cb); }
  }
  private void notifyRecordingCallbacks() {
    final List<AudioRecordingConfiguration> configs = new ArrayList<>();
    AudioRecordingConfiguration c = getActiveRecordingConfiguration();
    if (c != null) configs.add(c);
    synchronized (mRecordingCallbacks) {
      for (Object[] e : mRecordingCallbacks) ((Executor) e[0]).execute(() -> ((AudioManager.AudioRecordingCallback) e[1]).onRecordingConfigChanged(configs));
    }
  }
  @Override public AudioRecordingConfiguration getActiveRecordingConfiguration() {
    if (mRecordingState != RECORDSTATE_RECORDING) return null;
    return AudioRecordingConfiguration.of(mSessionId, mSource, getFormat());
  }
  @Override public boolean setPreferredMicrophoneDirection(int direction) { return mState == STATE_INITIALIZED; }
  @Override public boolean setPreferredMicrophoneFieldDimension(float zoom) {
    if (zoom < -1 || zoom > 1) throw new IllegalArgumentException("Argument must fall between -1 & 1 (inclusive)");
    return mState == STATE_INITIALIZED;
  }
  public void setLogSessionId(android.media.metrics.LogSessionId logSessionId) {
    if (logSessionId == null) throw new NullPointerException();
    if (mState == STATE_UNINITIALIZED) throw new IllegalStateException("AudioRecord not initialized");
    mLogSessionId = logSessionId;
  }
  public android.media.metrics.LogSessionId getLogSessionId() { return mLogSessionId; }

  // ---------------------------------------------------------------- the page
  static boolean micAvailable() { return a2w.Audio.micAvailable(); }
  @JSBody(params = {"rate", "ch", "max"}, script = "return HW.audio.recCreate(rate, ch, max);") static native int recCreate(int rate, int ch, int maxSamples);
  @JSBody(params = "id", script = "HW.audio.recStart(id);") static native void recStart(int id);
  @JSBody(params = "id", script = "HW.audio.recStop(id);") static native void recStop(int id);
  @JSBody(params = "id", script = "HW.audio.recRelease(id);") static native void recRelease(int id);
  @JSBody(params = {"id", "max"}, script = "return HW.audio.recRead(id, max);") static native Int16Array recRead(int id, int max);
  @JSBody(params = "id", script = "return HW.audio.recState(id);") static native int recState(int id);
  @JSBody(params = "id", script = "return HW.audio.recCaptured(id);") static native double recCapturedJS(int id);
  static long recCaptured(int id) { return (long) recCapturedJS(id); }
}
