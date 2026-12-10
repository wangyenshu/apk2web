package a2w.media;

import a2w.Host;
import org.teavm.interop.Async;
import org.teavm.interop.AsyncCallback;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;
import org.teavm.jso.typedarrays.Int8Array;

/**
 * Video frames for MediaMetadataRetriever: the browser's video element plays the source (HW.media), is seeked to
 * the frame's time and drawn into a canvas, which becomes the bitmap.
 */
public final class Frames {
  private Frames() {}

  @JSBody(params = {"d", "m", "cb"}, script = "HW.media.open(d, m).then(cb, function(e){ cb(0); });")
  static native void openJS(Int8Array d, String mime, Host.IntCb cb);
  @Async static native Integer openAsync(Int8Array d, String mime);
  static void openAsync(Int8Array d, String mime, AsyncCallback<Integer> cb) { openJS(d, mime, v -> cb.complete(v)); }
  /** a player for the source (0 when the browser cannot play it) */
  public static int open(byte[] d, String mime) { return openAsync(Host.js(d), mime); }

  @JSBody(params = {"id", "s", "w", "h", "cb"}, script = "HW.media.frame(id, s, w, h).then(cb, function(e){ cb(null); });")
  static native void frameJS(int id, double sec, int w, int h, Host.ObjCb cb);
  @Async static native JSObject frameAsync(int id, double sec, int w, int h);
  static void frameAsync(int id, double sec, int w, int h, AsyncCallback<JSObject> cb) { frameJS(id, sec, w, h, o -> cb.complete(o)); }
  /** the frame shown at timeUs, drawn at w x h (0: the video's size), or null */
  public static android.graphics.Bitmap frame(int id, long timeUs, int w, int h) {
    JSObject c = frameAsync(id, timeUs / 1e6, w, h);
    if (c == null) return null;
    return android.graphics.Bitmap.wrap(c, Host.width(c), Host.height(c));
  }

  @JSBody(params = {"id"}, script = "return HW.media.size(id)[0];")
  public static native int width(int id);
  @JSBody(params = {"id"}, script = "return HW.media.size(id)[1];")
  public static native int height(int id);
  @JSBody(params = {"id"}, script = "HW.media.close(id);")
  public static native void close(int id);
}
