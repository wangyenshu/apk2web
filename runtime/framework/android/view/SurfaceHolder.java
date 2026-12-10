package android.view;

import android.graphics.Canvas;
import android.graphics.Rect;

public interface SurfaceHolder {
  int SURFACE_TYPE_NORMAL = 0, SURFACE_TYPE_HARDWARE = 1, SURFACE_TYPE_GPU = 2, SURFACE_TYPE_PUSH_BUFFERS = 3;
  interface Callback {
    void surfaceCreated(SurfaceHolder holder);
    void surfaceChanged(SurfaceHolder holder, int format, int width, int height);
    void surfaceDestroyed(SurfaceHolder holder);
  }
  interface Callback2 extends Callback {
    void surfaceRedrawNeeded(SurfaceHolder holder);
    /** the redraw is done synchronously: drawingFinished runs once it is */
    default void surfaceRedrawNeededAsync(SurfaceHolder holder, Runnable drawingFinished) { surfaceRedrawNeeded(holder); drawingFinished.run(); }
  }

  void addCallback(Callback c);
  void removeCallback(Callback c);
  boolean isCreating();
  void setType(int t);
  void setFixedSize(int w, int h);
  void setSizeFromLayout();
  void setFormat(int f);
  void setKeepScreenOn(boolean k);
  Canvas lockCanvas();
  /** (the page's canvas is the same either way) */
  default Canvas lockHardwareCanvas() { return lockCanvas(); }
  Canvas lockCanvas(Rect dirty);
  void unlockCanvasAndPost(Canvas c);
  Rect getSurfaceFrame();
  Surface getSurface();
}
