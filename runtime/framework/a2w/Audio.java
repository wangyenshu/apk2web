package a2w;

import java.util.HashMap;
import org.teavm.jso.JSBody;
import org.teavm.jso.typedarrays.Int8Array;

/** Bridge to the page's audio (HTMLAudioElement for MediaPlayer, WebAudio for SoundPool). */
public final class Audio {
  private Audio() {}
  public interface Listener { void onAudioEvent(int event); }
  static final HashMap<Integer, Listener> listeners = new HashMap<>();
  public static void listen(int id, Listener l) { if (l == null) listeners.remove(id); else listeners.put(id, l); }
  static void event(int id, int ev) { Listener l = listeners.get(id); if (l != null) l.onAudioEvent(ev); }
  static void pageHidden(boolean h) { pageHiddenJS(h); }

  // ---- AudioTrack: PCM, as 16-bit samples, queued on Web Audio. trackWrite returns how many ms the writer should wait
  // (the queue is longer than the track's buffer); a native writer waits in the emulator instead and gets 0
  /** whether the page can open a microphone (getUserMedia) */
  @JSBody(script = "return !!(navigator.mediaDevices && navigator.mediaDevices.getUserMedia);")
  public static native boolean micAvailable();
  @JSBody(params = {"rate", "ch", "cap"}, script = "return HW.audio.trackCreate(rate, ch, cap);")
  public static native int trackCreate(int rate, int channels, int capacityFrames);
  /** the buffer size (frames a writer may queue) and the frames queued before playback starts */
  @JSBody(params = {"id", "cap", "thresh"}, script = "HW.audio.trackConfig(id, cap, thresh);")
  public static native void trackConfig(int id, int capacityFrames, int startThresholdFrames);
  @JSBody(params = {"id", "pcm", "src", "pr"}, script = "return HW.audio.trackWrite(id, pcm, src, pr);")
  static native double trackWriteJS(int id, org.teavm.jso.typedarrays.Int16Array pcm, double src, double pr);
  /**
   * queues interleaved frames standing for src of the track's frames (time-stretched audio), played at rate pr;
   * returns how long a blocking writer waits
   */
  public static double trackWrite(int id, short[] pcm, int off, int n, double src, double pr) {
    return trackWriteJS(id, int16(pcm, off, n), src, pr);
  }
  static org.teavm.jso.typedarrays.Int16Array int16(short[] pcm, int off, int n) {
    org.teavm.jso.typedarrays.Int16Array a = org.teavm.jso.typedarrays.Int16Array.create(n);
    for (int i = 0; i < n; i++) a.set(i, pcm[off + i]);
    return a;
  }
  @JSBody(params = {"id"}, script = "return HW.audio.trackWait(id);")
  public static native double trackWait(int id);
  @JSBody(params = {"id"}, script = "return HW.audio.trackSpace(id);")
  public static native int trackSpace(int id);
  @JSBody(params = {"id", "op"}, script = "HW.audio.trackControl(id, op);")
  public static native void trackControl(int id, int op);   // 1 play 2 pause 3 stop 4 flush 5 release
  @JSBody(params = {"id", "l", "r"}, script = "HW.audio.trackVolume(id, l, r);")
  public static native void trackVolume(int id, float left, float right);
  @JSBody(params = {"id"}, script = "return HW.audio.trackPosition(id);")
  public static native int trackPosition(int id);
  @JSBody(params = {"id"}, script = "return HW.audio.trackUnderruns(id);")
  public static native int trackUnderruns(int id);
  @JSBody(params = {"id", "pcm"}, script = "HW.audio.trackStatic(id, pcm);")
  static native void trackStaticJS(int id, org.teavm.jso.typedarrays.Int16Array pcm);
  /** a static track's buffer */
  public static void trackStatic(int id, short[] pcm, int n) { trackStaticJS(id, int16(pcm, 0, n)); }
  @JSBody(params = {"id", "from", "ls", "le", "count", "pr"}, script = "HW.audio.trackStaticPlay(id, from, ls, le, count, pr);")
  public static native void trackStaticPlay(int id, int from, int loopStart, int loopEnd, int loopCount, double pr);

  @JSBody(params = {"v"}, script = "HW.audio.setMaster(v);")
  public static native void setMaster(float v);
  @JSBody(script = "return HW.audio.active();")
  public static native boolean active();
  @JSBody(script = "return HW.audio.sampleRate();")
  public static native int sampleRate();
  @JSBody(script = "return HW.audio.framesPerBuffer();")
  public static native int framesPerBuffer();
  @JSBody(params = {"type", "volume"}, script = "HW.audio.effect(type, volume);")
  public static native void effect(int type, float volume);
  @JSBody(params = {"h"}, script = "HW.audio.pageHidden(h);")
  static native void pageHiddenJS(boolean h);
  @JSBody(script = "return HW.audio.mpCreate();")
  public static native int mpCreate();
  @JSBody(params = {"id", "d", "loop"}, script = "HW.audio.mpSource(id, d, loop);")
  static native void mpSourceJS(int id, Int8Array d, boolean loop);
  public static void mpSource(int id, byte[] d, boolean loop) { mpSourceJS(id, Host.js(d), loop); }
  @JSBody(params = {"id"}, script = "HW.audio.mpPlay(id);")
  public static native void mpPlay(int id);
  @JSBody(params = {"id"}, script = "HW.audio.mpPause(id);")
  public static native void mpPause(int id);
  @JSBody(params = {"id"}, script = "HW.audio.mpStop(id);")
  public static native void mpStop(int id);
  @JSBody(params = {"id", "ms"}, script = "HW.audio.mpSeek(id, ms);")
  public static native void mpSeek(int id, int ms);
  @JSBody(params = {"id", "l"}, script = "HW.audio.mpLoop(id, l);")
  public static native void mpLoop(int id, boolean loop);
  @JSBody(params = {"id", "v"}, script = "HW.audio.mpVolume(id, v);")
  public static native void mpVolume(int id, float v);
  @JSBody(params = {"id"}, script = "return HW.audio.mpPosition(id);")
  public static native int mpPosition(int id);
  @JSBody(params = {"id"}, script = "return HW.audio.mpDuration(id);")
  public static native int mpDuration(int id);
  @JSBody(params = {"id"}, script = "return HW.audio.mpPlaying(id);")
  public static native boolean mpPlaying(int id);
  @JSBody(params = {"id", "url", "loop"}, script = "HW.audio.mpUrl(id, url, loop);")
  public static native void mpUrl(int id, String url, boolean loop);
  @JSBody(params = {"id"}, script = "return HW.audio.mpVideoWidth(id);")
  public static native int mpVideoWidth(int id);
  @JSBody(params = {"id"}, script = "return HW.audio.mpVideoHeight(id);")
  public static native int mpVideoHeight(int id);
  @JSBody(params = {"id", "ctx", "x", "y", "w", "h"}, script = "return HW.audio.mpDraw(id, ctx, x, y, w, h);")
  public static native boolean mpDraw(int id, org.teavm.jso.JSObject ctx, float x, float y, float w, float h);
  @JSBody(params = {"id", "rate", "keepPitch"}, script = "HW.audio.mpRate(id, rate, keepPitch);")
  public static native void mpRate(int id, float rate, boolean keepPitch);
  @JSBody(params = {"id"}, script = "HW.audio.mpRelease(id);")
  public static native void mpRelease(int id);

  // ---- playback capture
  @JSBody(params = {"k", "id", "u", "p"}, script = "HW.audio.tag(k, id, u, p);")
  static native void tagJS(String kind, int id, int usage, int policy);
  /** a source's usage and capture policy (its attributes' and the app's, the stricter), for playback captures */
  public static void tag(String kind, int id, android.media.AudioAttributes a) {
    int usage = a == null ? android.media.AudioAttributes.USAGE_UNKNOWN : a.getUsage();
    int policy = a == null ? android.media.AudioAttributes.ALLOW_CAPTURE_BY_ALL : a.getAllowedCapturePolicy();
    tagJS(kind, id, usage, Math.max(policy, android.media.AudioManager.a2w$capturePolicy()));
  }
  @JSBody(params = {"m", "x", "none"}, script = "return HW.audio.captureStart(m, x, none);")
  public static native int captureStart(String matchUsages, String excludeUsages, boolean none);
  @JSBody(params = {"id"}, script = "HW.audio.captureStop(id);")
  public static native void captureStop(int id);
  @JSBody(params = {"id", "cap"}, script = "HW.audio.recCapture(id, cap);")
  public static native void recCapture(int id, int capture);

  @JSBody(params = {"id", "d"}, script = "HW.audio.spLoad(id, d);")
  static native void spLoadJS(int id, Int8Array d);
  public static void spLoad(int id, byte[] d) { spLoadJS(id, Host.js(d)); }
  @JSBody(params = {"id", "l", "r", "loop", "rate"}, script = "return HW.audio.spPlay(id, l, r, loop, rate);")
  public static native int spPlay(int id, float l, float r, int loop, float rate);
  @JSBody(params = {"s"}, script = "HW.audio.spStop(s);")
  public static native void spStop(int stream);
  @JSBody(params = {"s"}, script = "HW.audio.spPause(s);")
  public static native void spPause(int stream);
  @JSBody(params = {"s"}, script = "HW.audio.spResume(s);")
  public static native void spResume(int stream);
  @JSBody(params = {"s", "l", "r"}, script = "HW.audio.spVolume(s, l, r);")
  public static native void spVolume(int stream, float l, float r);
  @JSBody(params = {"id"}, script = "HW.audio.spUnload(id);")
  public static native void spUnload(int id);
  @JSBody(params = {"s", "rate"}, script = "HW.audio.spRate(s, rate);")
  public static native void spRate(int stream, float rate);
  @JSBody(params = {"s", "loop"}, script = "HW.audio.spLoop(s, loop);")
  public static native void spLoop(int stream, int loop);
  @JSBody(params = {"s"}, script = "return HW.audio.spActive(s);")
  public static native boolean spActive(int stream);
}
