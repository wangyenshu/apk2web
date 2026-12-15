package a2w;

import android.content.Context;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

/**
 * A native activity's window surface (Window.takeSurface): a SurfaceView filling the decor, under the content, whose
 * holder's callbacks are the taker's. Native code draws it with GL (the page's GL canvas is placed over it, its buffers
 * the size ANativeWindow_setBuffersGeometry gave them) or through ANativeWindow_lock (the view's software buffer, after
 * which the GL canvas is not shown over it).
 */
public final class NativeSurfaceView extends SurfaceView {
  final PhoneWindow window;
  final SurfaceHolder.Callback2 taker;
  /** the buffers' size native code set (0: the view's) */
  int bufW, bufH;
  /** native code posted a software buffer */
  boolean software;
  private final int[] loc = new int[2];
  private int placedX = Integer.MIN_VALUE, placedY, placedW, placedH, placedBW, placedBH;
  final Windows.FrameClient gl = new Windows.FrameClient() {
    public boolean isShown() { return NativeSurfaceView.this.isShown() && a2w$surfaceExists() && !software; }
    public boolean onFrame(long now) { place(); return false; }
  };

  NativeSurfaceView(Context c, PhoneWindow w, SurfaceHolder.Callback2 taker) {
    super(c);
    window = w;
    this.taker = taker;
    getHolder().addCallback(taker);
  }
  void place() {
    getLocationOnScreen(loc);
    int w = getWidth(), h = getHeight(), bw = bufW > 0 ? bufW : w, bh = bufH > 0 ? bufH : h;
    if (loc[0] == placedX && loc[1] == placedY && w == placedW && h == placedH && bw == placedBW && bh == placedBH) return;
    placedX = loc[0]; placedY = loc[1]; placedW = w; placedH = h; placedBW = bw; placedBH = bh;
    Host.glPlace(loc[0], loc[1], w, h, bw, bh);
  }
  /** ANativeWindow_setBuffersGeometry: the GL canvas's buffers take that size (0: the view's) */
  public void setBuffers(int w, int h) {
    bufW = Math.max(0, w);
    bufH = Math.max(0, h);
    placedX = Integer.MIN_VALUE;
    Windows.scheduleFrame(false);
  }
  /** native code drew through ANativeWindow_lock: the view shows its software buffer */
  public void softwarePosted() { software = true; }
  /** the window's format as a native window's: WINDOW_FORMAT_RGBA_8888 (1), RGBX_8888 (2) or RGB_565 (4) */
  public int nativeFormat() { return NativeBridge.nativeFormat(window.getAttributes().format); }
  @Override protected void onAttachedToWindow() {
    super.onAttachedToWindow();
    Windows.addFrameClient(gl);
  }
  @Override protected void onDetachedFromWindow() {
    Windows.removeFrameClient(gl);
    placedX = Integer.MIN_VALUE;
    super.onDetachedFromWindow();
  }
  /** a new or resized surface is drawn again (the taker's surfaceRedrawNeeded, as the view root asks for it) */
  @Override protected void a2w$surfaceChanged() { taker.surfaceRedrawNeeded(getHolder()); }
}
