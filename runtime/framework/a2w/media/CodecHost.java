package a2w.media;

import a2w.Host;
import org.teavm.interop.Async;
import org.teavm.interop.AsyncCallback;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;
import org.teavm.jso.typedarrays.Int8Array;

/** The page's WebCodecs wrappers (HW.codec): creating, feeding, waiting on and reading a browser codec. */
public final class CodecHost {
  private CodecHost() {}

  @JSBody(params = {"q", "cb"}, script = "HW.codec.probe(q).then(cb, function(e){ cb(''); });")
  static native void probeJS(String q, StrCb cb);
  @org.teavm.jso.JSFunctor public interface StrCb extends JSObject { void call(String s); }
  @Async static native String probeAsync(String q);
  static void probeAsync(String q, AsyncCallback<String> cb) { probeJS(q, s -> cb.complete(s)); }
  /** which of the "EV codec;" items the browser runs */
  static String probe(String q) {
    try { return probeAsync(q); } catch (RuntimeException e) { return ""; }
  }

  @JSBody(params = {"kind", "cfg", "desc"}, script = "return HW.codec.create(kind, cfg, desc);")
  static native int create(String kind, String cfg, Int8Array desc);
  @JSBody(params = {"id", "d", "ts", "key", "dur"}, script = "return HW.codec.decode(id, d, ts, key, dur);")
  static native boolean decode(int id, Int8Array d, double ts, boolean key, double dur);
  @JSBody(params = {"id", "d", "w", "h", "nv12", "ts", "dur", "key"}, script = "return HW.codec.encodeVideo(id, d, w, h, nv12, ts, dur, key);")
  static native boolean encodeVideo(int id, Int8Array d, int w, int h, boolean nv12, double ts, double dur, boolean key);
  @JSBody(params = {"id", "c", "ts", "key"}, script = "return HW.codec.encodeCanvas(id, c, ts, key);")
  static native boolean encodeCanvas(int id, JSObject canvas, double ts, boolean key);
  @JSBody(params = {"id", "d", "rate", "chs", "fl", "ts"}, script = "return HW.codec.encodeAudio(id, d, rate, chs, fl, ts);")
  static native boolean encodeAudio(int id, Int8Array d, int rate, int channels, boolean isFloat, double ts);
  @JSBody(params = {"id"}, script = "HW.codec.eos(id);")
  static native void eos(int id);
  @JSBody(params = {"id"}, script = "HW.codec.reset(id);")
  static native void reset(int id);
  @JSBody(params = {"id"}, script = "return HW.codec.queued(id);")
  static native int queued(int id);
  @JSBody(params = {"id"}, script = "return HW.codec.available(id);")
  static native int available(int id);
  @JSBody(params = {"id"}, script = "return HW.codec.take(id);")
  static native JSObject take(int id);
  @JSBody(params = {"id"}, script = "return HW.codec.peek(id);")
  static native JSObject peek(int id);
  @JSBody(params = {"id"}, script = "HW.codec.close(id);")
  static native void close(int id);
  @JSBody(params = {"o"}, script = "return HW.codec.frameCanvas(o);")
  static native JSObject frameCanvas(JSObject o);
  @JSBody(params = {"o"}, script = "HW.codec.dropFrame(o);")
  static native void dropFrame(JSObject o);

  @JSBody(params = {"id", "ms", "cb"}, script = "HW.codec.waitOutput(id, ms).then(cb, function(e){ cb(0); });")
  static native void waitOutputJS(int id, double ms, Host.IntCb cb);
  @Async static native Integer waitOutputAsync(int id, double ms);
  static void waitOutputAsync(int id, double ms, AsyncCallback<Integer> cb) { waitOutputJS(id, ms, v -> cb.complete(v)); }
  /** waits up to ms (forever when negative) for an output */
  static boolean waitOutput(int id, long ms) { return waitOutputAsync(id, ms) != 0; }

  @JSBody(params = {"id", "ms", "cb"}, script = "HW.codec.waitInput(id, ms).then(cb, function(e){ cb(0); });")
  static native void waitInputJS(int id, double ms, Host.IntCb cb);
  @Async static native Integer waitInputAsync(int id, double ms);
  static void waitInputAsync(int id, double ms, AsyncCallback<Integer> cb) { waitInputJS(id, ms, v -> cb.complete(v)); }
  /** waits up to ms (forever when negative) for room for input */
  static boolean waitInput(int id, long ms) { return waitInputAsync(id, ms) != 0; }

  // an output's fields
  @JSBody(params = {"o"}, script = "return o.t;")
  static native String type(JSObject o);
  @JSBody(params = {"o"}, script = "return o.ts || 0;")
  static native double ts(JSObject o);
  @JSBody(params = {"o"}, script = "return o.dur || 0;")
  static native double dur(JSObject o);
  @JSBody(params = {"o"}, script = "return o.key ? 1 : 0;")
  static native int key(JSObject o);
  @JSBody(params = {"o"}, script = "return o.w | 0;")
  static native int width(JSObject o);
  @JSBody(params = {"o"}, script = "return o.h | 0;")
  static native int height(JSObject o);
  @JSBody(params = {"o"}, script = "return o.rate | 0;")
  static native int rate(JSObject o);
  @JSBody(params = {"o"}, script = "return o.chs | 0;")
  static native int channels(JSObject o);
  @JSBody(params = {"o"}, script = "return o.msg || '';")
  static native String message(JSObject o);
  @JSBody(params = {"o"}, script = "return o.data || null;")
  static native Int8Array data(JSObject o);
  @JSBody(params = {"o"}, script = "return o.desc || null;")
  static native Int8Array desc(JSObject o);

  static byte[] bytes(Int8Array a) { return a == null ? null : Host.bytes(a); }
}
