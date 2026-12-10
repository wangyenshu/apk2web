package android.media;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import a2w.Audio;
import a2w.Host;
import java.util.ArrayList;

/**
 * SoundPool on WebAudio buffers: samples decoded by the page, streams played from them. As the platform's pool, it plays
 * at most maxStreams at once: a new stream takes the place of the lowest-priority one (the oldest of equals), or does not
 * play when every stream playing has a higher priority.
 */
public class SoundPool extends PlayerBase {
  public interface OnLoadCompleteListener { void onLoadComplete(SoundPool pool, int sampleId, int status); }
  private static int nextId = 1;
  private final int mMaxStreams;
  private final AudioAttributes mAttributes;
  private OnLoadCompleteListener mListener;
  private android.os.Handler mHandler;
  private boolean mReleased;
  /** the streams that play (or are paused), oldest first */
  private final ArrayList<Stream> mStreams = new ArrayList<>();
  private final java.util.HashSet<Integer> mSamples = new java.util.HashSet<>();

  private static final class Stream {
    final int id;
    int priority;
    boolean paused, autoPaused;
    Stream(int id, int priority) { this.id = id; this.priority = priority; }
  }

  /** @deprecated use {@link SoundPool.Builder} instead to create and configure a SoundPool instance */
  @Deprecated
  public SoundPool(int maxStreams, int streamType, int srcQuality) {
    this(null, maxStreams, new AudioAttributes.Builder().setInternalLegacyStreamType(streamType).build(), AudioManager.AUDIO_SESSION_ID_GENERATE);
    PlayerBase.deprecateStreamTypeForPlayback(streamType, "SoundPool", "SoundPool()");
  }
  private SoundPool(Context context, int maxStreams, AudioAttributes attributes, int sessionId) {
    mMaxStreams = maxStreams;
    mAttributes = attributes;
    baseRegisterPlayer(AudioPlaybackConfiguration.PLAYER_TYPE_JAM_SOUNDPOOL, attributes,
        sessionId == AudioManager.AUDIO_SESSION_ID_GENERATE ? AudioManager.newSessionId() : sessionId);
  }

  @Override void playerSetShaperVolume(float volume) { }

  public void setOnLoadCompleteListener(OnLoadCompleteListener l) {
    synchronized (this) {
      if (l != null) {
        android.os.Looper looper = android.os.Looper.myLooper() != null ? android.os.Looper.myLooper() : android.os.Looper.getMainLooper();
        mHandler = new android.os.Handler(looper);
      } else mHandler = null;
      mListener = l;
    }
  }
  private void loaded(int id, int status) {
    OnLoadCompleteListener l; android.os.Handler h;
    synchronized (this) { l = mListener; h = mHandler; }
    if (l != null && h != null) h.post(() -> { if (mListener != null) mListener.onLoadComplete(this, id, status); });
  }
  /** (runtime) a sample from the bytes of an audio file the page decodes */
  int load(byte[] d) {
    if (mReleased) return 0;
    final int id = nextId++;
    if (d == null) return 0;
    synchronized (this) { mSamples.add(id); }
    Audio.listen(id | 0x40000000, ev -> { Audio.listen(id | 0x40000000, null); loaded(id, ev == 0 ? 0 : 1); });
    Audio.spLoad(id, d);
    return id;
  }
  public int load(String path, int priority) {
    byte[] d = path.startsWith("/android_asset/") ? Host.apkRead("assets/" + path.substring(15)) : Host.fileExists(path) ? Host.fileRead(path) : null;
    if (d == null) android.util.Log.e("SoundPool", "error loading " + path);
    return load(d);
  }
  public int load(Context c, int resId, int priority) {
    try (AssetFileDescriptor afd = c.getResources().openRawResourceFd(resId)) {
      return afd == null ? 0 : load(afd, priority);
    } catch (Exception e) { return 0; }
  }
  public int load(AssetFileDescriptor afd, int priority) {
    if (afd == null) return 0;
    long len = afd.getLength();
    return load(afd.getFileDescriptor(), afd.getStartOffset(), len < 0 ? Long.MAX_VALUE : len, priority);
  }
  public int load(a2w.jdk.FileDescriptor fd, long offset, long length, int priority) {
    byte[] d = fd.data;
    if (d != null && (offset > 0 || length < d.length)) {
      int n = (int) Math.max(0, Math.min(length, d.length - offset));
      byte[] s = new byte[n];
      System.arraycopy(d, (int) offset, s, 0, n);
      d = s;
    }
    return load(d);
  }
  public final boolean unload(int soundId) {
    synchronized (this) { if (!mSamples.remove(soundId)) return false; }
    Audio.spUnload(soundId);
    return true;
  }

  /** the streams that still play (the page drops the ones that ended) */
  private void prune() { mStreams.removeIf(s -> !Audio.spActive(s.id)); }
  private Stream stream(int id) {
    for (Stream s : mStreams) if (s.id == id) return s;
    return null;
  }
  private static float clampRate(float rate) { return Math.max(0.5f, Math.min(2.0f, rate)); }

  public final int play(int soundId, float leftVolume, float rightVolume, int priority, int loop, float rate) {
    synchronized (this) {
      if (mReleased || soundId <= 0 || !mSamples.contains(soundId)) return 0;
      prune();
      if (mStreams.size() >= mMaxStreams) {
        Stream lowest = null;
        for (Stream s : mStreams) if (lowest == null || s.priority < lowest.priority) lowest = s;
        if (lowest == null || priority < lowest.priority) return 0;
        Audio.spStop(lowest.id);
        mStreams.remove(lowest);
      }
      int id = Audio.spPlay(soundId, Math.max(0, leftVolume), Math.max(0, rightVolume), loop, clampRate(rate));
      if (id > 0) { mStreams.add(new Stream(id, priority)); Audio.tag("s", id, mAttributes); }
      return id;
    }
  }
  public final void pause(int streamId) {
    synchronized (this) { Stream s = stream(streamId); if (s == null) return; s.paused = true; s.autoPaused = false; }
    Audio.spPause(streamId);
  }
  public final void resume(int streamId) {
    synchronized (this) { Stream s = stream(streamId); if (s == null || !s.paused) return; s.paused = false; s.autoPaused = false; }
    Audio.spResume(streamId);
  }
  /** pauses every stream playing; autoResume resumes only those */
  public final void autoPause() {
    synchronized (this) {
      prune();
      for (Stream s : mStreams) if (!s.paused) { s.paused = s.autoPaused = true; Audio.spPause(s.id); }
    }
  }
  public final void autoResume() {
    synchronized (this) {
      for (Stream s : mStreams) if (s.autoPaused) { s.paused = s.autoPaused = false; Audio.spResume(s.id); }
    }
  }
  public final void stop(int streamId) {
    synchronized (this) { Stream s = stream(streamId); if (s != null) mStreams.remove(s); }
    Audio.spStop(streamId);
  }
  public final void setVolume(int streamId, float leftVolume, float rightVolume) { Audio.spVolume(streamId, Math.max(0, leftVolume), Math.max(0, rightVolume)); }
  void setVolume(int streamId, float volume) { setVolume(streamId, volume, volume); }
  public final void setPriority(int streamId, int priority) {
    synchronized (this) { Stream s = stream(streamId); if (s != null) s.priority = priority; }
  }
  public final void setLoop(int streamId, int loop) { Audio.spLoop(streamId, loop); }
  public final void setRate(int streamId, float rate) { Audio.spRate(streamId, clampRate(rate)); }
  public final void release() {
    synchronized (this) {
      if (mReleased) return;
      mReleased = true;
      for (Stream s : mStreams) Audio.spStop(s.id);
      mStreams.clear();
      for (int id : mSamples) Audio.spUnload(id);
      mSamples.clear();
      mListener = null;
    }
    baseRelease();
  }
  @Override protected void finalize() { release(); }

  /** Builder class for {@link SoundPool} objects. */
  public static class Builder {
    private int mMaxStreams = 1;
    private AudioAttributes mAudioAttributes;
    private Context mContext;
    private int mSessionId = AudioManager.AUDIO_SESSION_ID_GENERATE;

    public Builder() { }
    public Builder setMaxStreams(int maxStreams) throws IllegalArgumentException {
      if (maxStreams <= 0) throw new IllegalArgumentException("Strictly positive value required for the maximum number of streams");
      mMaxStreams = maxStreams;
      return this;
    }
    public Builder setAudioAttributes(AudioAttributes attributes) throws IllegalArgumentException {
      if (attributes == null) throw new IllegalArgumentException("Invalid null AudioAttributes");
      mAudioAttributes = attributes;
      return this;
    }
    public Builder setAudioSessionId(int sessionId) {
      if ((sessionId != AudioManager.AUDIO_SESSION_ID_GENERATE) && (sessionId < 1)) throw new IllegalArgumentException("Invalid audio session ID " + sessionId);
      mSessionId = sessionId;
      return this;
    }
    public Builder setContext(Context context) {
      mContext = java.util.Objects.requireNonNull(context);
      return this;
    }
    public SoundPool build() {
      if (mAudioAttributes == null) mAudioAttributes = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build();
      return new SoundPool(mContext, mMaxStreams, mAudioAttributes, mSessionId);
    }
  }
}
