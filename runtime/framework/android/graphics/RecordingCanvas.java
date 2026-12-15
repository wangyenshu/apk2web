package android.graphics;

/** The canvas a RenderNode records into (here: the node's bitmap). */
public final class RecordingCanvas extends Canvas {
  private final RenderNode mNode;
  private Bitmap mTarget;
  private boolean mConstructed;
  RecordingCanvas(RenderNode node, Bitmap target) {
    super(target);
    mNode = node;
    mTarget = target;
    mConstructed = true;
  }
  Bitmap recorded() { return mTarget; }
  void finish() { mTarget = null; }
  @Override public void setBitmap(Bitmap bitmap) {
    if (mConstructed) throw new UnsupportedOperationException();   // a display list has no bitmap to swap
    super.setBitmap(bitmap);
  }
  @Override public boolean isHardwareAccelerated() { return true; }
  @Override public boolean isOpaque() { return false; }
  @Override public void setDensity(int density) {}   // display lists draw at the canvas's density
  @Override public int getMaximumBitmapWidth() { return 16384; }
  @Override public int getMaximumBitmapHeight() { return 16384; }
  @Override public void drawMesh(Mesh mesh, BlendMode blendMode, Paint paint) { super.drawMesh(mesh, blendMode, paint); }
  /** (hidden API) a region's area */
  public void drawRegion(Region region, Paint paint) { if (region != null && !region.isEmpty()) drawPath(region.getBoundaryPath(), paint); }
}
