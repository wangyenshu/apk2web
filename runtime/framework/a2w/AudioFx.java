package a2w;

import org.teavm.jso.JSBody;
import org.teavm.jso.typedarrays.Float32Array;

/** The page's side of android.media.audiofx: effect node chains per audio session (see hw.js). */
public final class AudioFx {
  private AudioFx() {}

  @JSBody(params = {"kind", "sid", "aux"}, script = "return HW.audio.fxCreate(kind, sid, aux);")
  public static native int create(String kind, int session, boolean aux);

  @JSBody(params = {"id", "json"}, script = "HW.audio.fxSet(id, json);")
  public static native void set(int id, String json);

  @JSBody(params = {"id", "on"}, script = "HW.audio.fxEnable(id, on);")
  public static native void enable(int id, boolean on);

  @JSBody(params = {"id"}, script = "HW.audio.fxRelease(id);")
  public static native void release(int id);

  @JSBody(params = {"id", "n"}, script = "return HW.audio.fxWave(id, n);")
  private static native Float32Array waveJS(int id, int n);

  /** the last n samples the visualizer heard, mono, in [-1, 1] */
  public static float[] wave(int id, int n) {
    Float32Array a = waveJS(id, n);
    float[] out = new float[n];
    for (int i = 0; i < n && i < a.getLength(); i++) out[i] = a.get(i);
    return out;
  }

  @JSBody(script = "return HW.audio.fxSampleRate();")
  public static native double sampleRate();

  @JSBody(params = {"id", "sid"}, script = "HW.audio.trackSession(id, sid);")
  public static native void trackSession(int track, int session);

  @JSBody(params = {"id", "fx", "level"}, script = "HW.audio.trackAux(id, fx, level);")
  public static native void trackAux(int track, int fx, float level);

  @JSBody(params = {"id", "sid"}, script = "HW.audio.mpSession(id, sid);")
  public static native void playerSession(int player, int session);

  @JSBody(params = {"id", "fx", "level"}, script = "HW.audio.mpAux(id, fx, level);")
  public static native void playerAux(int player, int fx, float level);

  @JSBody(params = {"sid", "aec", "agc", "ns"}, script = "HW.audio.recPre(sid, aec, agc, ns);")
  public static native void recordingPreProcessing(int session, boolean aec, boolean agc, boolean ns);

  @JSBody(params = {"id", "sid"}, script = "HW.audio.recSession(id, sid);")
  public static native void recorderSession(int recorder, int session);

  /** whether the browser can apply the constraint (echoCancellation, autoGainControl, noiseSuppression) */
  @JSBody(params = {"kind"}, script = "return HW.audio.preSupported(kind);")
  public static native boolean preSupported(String kind);
}
