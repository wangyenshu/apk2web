package a2w;

import org.teavm.interop.Async;
import org.teavm.interop.AsyncCallback;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;

/**
 * The page's cameras (HW.camera): the devices the browser lists, a camera opened at a size (a video stream), its frames
 * as they come, the latest one drawn into a canvas. Opening and waiting for frames suspend the calling thread only.
 */
public final class CameraHost {
  private CameraHost() {}

  @JSFunctor interface StrCb extends JSObject { void call(String s); }

  /** the cameras as JSON: [{id, label, facing, w, h, torch, zoom}] */
  @JSBody(script = "return HW.camera.list();")
  public static native String list();
  @JSBody(script = "return HW.camera.enumerated;")
  public static native boolean enumerated();
  @JSBody(script = "return !!(navigator.mediaDevices && navigator.mediaDevices.getUserMedia);")
  public static native boolean available();

  @JSBody(params = {"i", "w", "h", "fps", "cb"}, script = "HW.camera.start(i, w, h, fps).then(cb, function(e){ cb(''); });")
  static native void startJS(int index, int w, int h, int fps, StrCb cb);
  @Async static native String startAsync(int index, int w, int h, int fps);
  static void startAsync(int index, int w, int h, int fps, AsyncCallback<String> cb) { startJS(index, w, h, fps, s -> cb.complete(s)); }
  /** opens the camera: JSON {id, width, height, fps, facing, torch, zoom, label}, or "" when it cannot be opened */
  public static String start(int index, int w, int h, int fps) { return startAsync(index, w, h, fps); }

  @JSBody(params = {"id", "cb"}, script = "HW.camera.frame(id, cb);")
  static native void frameJS(int id, Host.IntCb cb);
  @Async static native Integer frameAsync(int id);
  static void frameAsync(int id, AsyncCallback<Integer> cb) { frameJS(id, v -> cb.complete(v)); }
  /** waits for the camera's next frame (or a short timeout); false once the camera is closed */
  public static boolean waitFrame(int id) { return frameAsync(id) != 0; }

  /** the latest frame in a canvas, or null */
  @JSBody(params = {"id"}, script = "return HW.camera.grab(id);")
  public static native JSObject grab(int id);
  @JSBody(params = {"id"}, script = "return HW.camera.size(id)[0];")
  public static native int width(int id);
  @JSBody(params = {"id"}, script = "return HW.camera.size(id)[1];")
  public static native int height(int id);
  @JSBody(params = {"id", "on"}, script = "HW.camera.torch(id, on);")
  public static native void torch(int id, boolean on);
  @JSBody(params = {"id", "z"}, script = "HW.camera.zoom(id, z);")
  public static native void zoom(int id, double zoom);
  @JSBody(params = {"id"}, script = "HW.camera.stop(id);")
  public static native void stop(int id);
}
