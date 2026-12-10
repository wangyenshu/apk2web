package android.graphics;

/**
 * A display list with the properties it is drawn with (position, transform, alpha, clip, effect). The recording is
 * drawn into a bitmap of the node's size; {@link Canvas#drawRenderNode} paints that bitmap at the node's position
 * through its matrix (rotations about X and Y as the nearest affine map, as View draws them). Elevation and shadow
 * colors are kept; shadows are not drawn.
 */
public final class RenderNode {
  private static long sNextId = 1;
  private final String mName;
  private final long mUniqueId = sNextId++;
  private int mLeft, mTop, mRight, mBottom;
  private float mAlpha = 1, mTranslationX, mTranslationY, mTranslationZ, mElevation, mRotationX, mRotationY, mRotation,
      mScaleX = 1, mScaleY = 1, mPivotX, mPivotY, mCameraDistance = 8;
  private boolean mPivotExplicit, mClipToBounds = true, mClipToOutline, mOverlapping = true, mForceDark = true, mProjectBackwards,
      mProjectionReceiver, mCompositingLayer;
  private int mAmbientShadowColor = 0xff000000, mSpotShadowColor = 0xff000000;
  private Rect mClipRect;
  private Outline mOutline;
  private RenderEffect mRenderEffect;
  private Paint mLayerPaint;
  private Bitmap mContent;
  private RecordingCanvas mRecording;
  private int mRecordW, mRecordH;

  public RenderNode(String name) { mName = name; }

  // ---------------------------------------------------------------- recording
  public RecordingCanvas beginRecording(int width, int height) {
    if (mRecording != null) throw new IllegalStateException("Recording currently in progress - missing #endRecording() call?");
    mRecordW = width; mRecordH = height;
    Bitmap b = Bitmap.createBitmap(Math.max(1, width), Math.max(1, height), Bitmap.Config.ARGB_8888);
    mRecording = new RecordingCanvas(this, b);
    return mRecording;
  }
  public RecordingCanvas beginRecording() { return beginRecording(mRight - mLeft, mBottom - mTop); }
  public void endRecording() {
    if (mRecording == null) throw new IllegalStateException("No recording in progress, forgot to call #beginRecording()?");
    RecordingCanvas c = mRecording;
    mRecording = null;
    mContent = c.recorded();
    c.finish();
  }
  public boolean hasDisplayList() { return mContent != null; }
  public void discardDisplayList() { mContent = null; }
  /** bytes of the recorded bitmap */
  public long computeApproximateMemoryUsage() { return mContent == null ? 0 : (long) mContent.getWidth() * mContent.getHeight() * 4; }
  public long getUniqueId() { return mUniqueId; }
  @Override public String toString() { return "RenderNode{" + mName + " " + mLeft + "," + mTop + "-" + mRight + "," + mBottom + "}"; }

  // ---------------------------------------------------------------- position
  public boolean setPosition(int left, int top, int right, int bottom) {
    if (left == mLeft && top == mTop && right == mRight && bottom == mBottom) return false;
    mLeft = left; mTop = top; mRight = right; mBottom = bottom;
    return true;
  }
  public boolean setPosition(Rect position) { return setPosition(position.left, position.top, position.right, position.bottom); }
  public boolean offsetLeftAndRight(int offset) {
    if (offset == 0) return false;
    mLeft += offset; mRight += offset;
    return true;
  }
  public boolean offsetTopAndBottom(int offset) {
    if (offset == 0) return false;
    mTop += offset; mBottom += offset;
    return true;
  }
  public int getLeft() { return mLeft; }
  public int getTop() { return mTop; }
  public int getRight() { return mRight; }
  public int getBottom() { return mBottom; }
  public int getWidth() { return mRight - mLeft; }
  public int getHeight() { return mBottom - mTop; }

  // ---------------------------------------------------------------- properties (setters answer whether the value changed)
  public boolean setAlpha(float alpha) { if (mAlpha == alpha) return false; mAlpha = alpha; return true; }
  public float getAlpha() { return mAlpha; }
  public boolean setHasOverlappingRendering(boolean hasOverlappingRendering) {
    if (mOverlapping == hasOverlappingRendering) return false;
    mOverlapping = hasOverlappingRendering;
    return true;
  }
  public boolean hasOverlappingRendering() { return mOverlapping; }
  public boolean setElevation(float lift) { if (mElevation == lift) return false; mElevation = lift; return true; }
  public float getElevation() { return mElevation; }
  public boolean setTranslationX(float translationX) { if (mTranslationX == translationX) return false; mTranslationX = translationX; return true; }
  public float getTranslationX() { return mTranslationX; }
  public boolean setTranslationY(float translationY) { if (mTranslationY == translationY) return false; mTranslationY = translationY; return true; }
  public float getTranslationY() { return mTranslationY; }
  public boolean setTranslationZ(float translationZ) { if (mTranslationZ == translationZ) return false; mTranslationZ = translationZ; return true; }
  public float getTranslationZ() { return mTranslationZ; }
  public boolean setRotationZ(float rotation) { if (mRotation == rotation) return false; mRotation = rotation; return true; }
  public float getRotationZ() { return mRotation; }
  public boolean setRotationX(float rotationX) { if (mRotationX == rotationX) return false; mRotationX = rotationX; return true; }
  public float getRotationX() { return mRotationX; }
  public boolean setRotationY(float rotationY) { if (mRotationY == rotationY) return false; mRotationY = rotationY; return true; }
  public float getRotationY() { return mRotationY; }
  public boolean setScaleX(float scaleX) { if (mScaleX == scaleX) return false; mScaleX = scaleX; return true; }
  public float getScaleX() { return mScaleX; }
  public boolean setScaleY(float scaleY) { if (mScaleY == scaleY) return false; mScaleY = scaleY; return true; }
  public float getScaleY() { return mScaleY; }
  public boolean setPivotX(float pivotX) {
    boolean changed = !mPivotExplicit || mPivotX != pivotX;
    mPivotX = pivotX; mPivotExplicit = true;
    return changed;
  }
  public float getPivotX() { return mPivotExplicit ? mPivotX : getWidth() / 2f; }
  public boolean setPivotY(float pivotY) {
    boolean changed = !mPivotExplicit || mPivotY != pivotY;
    mPivotY = pivotY; mPivotExplicit = true;
    return changed;
  }
  public float getPivotY() { return mPivotExplicit ? mPivotY : getHeight() / 2f; }
  public boolean isPivotExplicitlySet() { return mPivotExplicit; }
  public boolean resetPivot() {
    if (!mPivotExplicit) return false;
    mPivotExplicit = false; mPivotX = mPivotY = 0;
    return true;
  }
  public boolean setCameraDistance(float distance) {
    if (!Float.isFinite(distance) || distance < 0.0f) throw new IllegalArgumentException("distance must be finite & positive, given=" + distance);
    if (mCameraDistance == distance) return false;
    mCameraDistance = distance;
    return true;
  }
  public float getCameraDistance() { return mCameraDistance; }
  public boolean setClipToBounds(boolean clipToBounds) { if (mClipToBounds == clipToBounds) return false; mClipToBounds = clipToBounds; return true; }
  public boolean getClipToBounds() { return mClipToBounds; }
  public boolean setClipRect(Rect rect) {
    if (rect == null ? mClipRect == null : rect.equals(mClipRect)) return false;
    mClipRect = rect == null ? null : new Rect(rect);
    return true;
  }
  public boolean setClipToOutline(boolean clipToOutline) { if (mClipToOutline == clipToOutline) return false; mClipToOutline = clipToOutline; return true; }
  public boolean getClipToOutline() { return mClipToOutline; }
  public boolean setOutline(Outline outline) {
    mOutline = outline == null ? null : new Outline(outline);
    return true;
  }
  /** a shadow is cast with elevation and a non-empty, opaque enough outline */
  public boolean hasShadow() { return mElevation + mTranslationZ > 0 && mOutline != null && !mOutline.isEmpty() && mOutline.getAlpha() > 0; }
  public boolean setSpotShadowColor(int color) { if (mSpotShadowColor == color) return false; mSpotShadowColor = color; return true; }
  public int getSpotShadowColor() { return mSpotShadowColor; }
  public boolean setAmbientShadowColor(int color) { if (mAmbientShadowColor == color) return false; mAmbientShadowColor = color; return true; }
  public int getAmbientShadowColor() { return mAmbientShadowColor; }
  public boolean setProjectBackwards(boolean shouldProject) { if (mProjectBackwards == shouldProject) return false; mProjectBackwards = shouldProject; return true; }
  public boolean setProjectionReceiver(boolean shouldReceive) { if (mProjectionReceiver == shouldReceive) return false; mProjectionReceiver = shouldReceive; return true; }
  public boolean setForceDarkAllowed(boolean allow) { if (mForceDark == allow) return false; mForceDark = allow; return true; }
  public boolean isForceDarkAllowed() { return mForceDark; }
  public boolean setUseCompositingLayer(boolean forceToLayer, Paint paint) {
    boolean changed = mCompositingLayer != forceToLayer || mLayerPaint != paint;
    mCompositingLayer = forceToLayer;
    mLayerPaint = paint;
    return changed;
  }
  public boolean getUseCompositingLayer() { return mCompositingLayer; }
  public boolean setRenderEffect(RenderEffect renderEffect) {
    if (mRenderEffect == renderEffect) return false;
    mRenderEffect = renderEffect;
    return true;
  }

  // ---------------------------------------------------------------- matrix
  public boolean hasIdentityMatrix() {
    return mTranslationX == 0 && mTranslationY == 0 && mRotation == 0 && mRotationX == 0 && mRotationY == 0 && mScaleX == 1 && mScaleY == 1;
  }
  /** the transform from the node's coordinates to its parent's, without the position (as RenderProperties builds it) */
  public void getMatrix(Matrix outMatrix) {
    float px = getPivotX(), py = getPivotY();
    if (mRotationX == 0 && mRotationY == 0) {
      outMatrix.setTranslate(mTranslationX, mTranslationY);
      outMatrix.preRotate(mRotation, px, py);
      outMatrix.preScale(mScaleX, mScaleY, px, py);
    } else {
      Camera camera = new Camera();
      camera.setLocation(0, 0, -mCameraDistance);
      camera.rotateX(mRotationX);
      camera.rotateY(mRotationY);
      camera.rotateZ(-mRotation);
      Matrix t3d = new Matrix();
      camera.getMatrix(t3d);
      t3d.preTranslate(-px, -py);
      t3d.postTranslate(px + mTranslationX, py + mTranslationY);
      outMatrix.setScale(mScaleX, mScaleY, px, py);
      outMatrix.postConcat(t3d);
    }
  }
  public void getInverseMatrix(Matrix outMatrix) {
    Matrix m = new Matrix();
    getMatrix(m);
    if (!m.invert(outMatrix)) outMatrix.reset();
  }

  /** (not part of the API) draws the node into a canvas: at its position, through its matrix, alpha, clips and effect */
  void drawInto(Canvas canvas) {
    if (mContent == null) return;
    Bitmap content = mRenderEffect == null ? mContent : mRenderEffect.apply(mContent);
    int count = canvas.save();
    canvas.translate(mLeft, mTop);
    if (!hasIdentityMatrix()) {
      Matrix m = new Matrix();
      getMatrix(m);
      canvas.concat(m);
    }
    if (mClipToBounds) canvas.clipRect(0, 0, getWidth(), getHeight());
    if (mClipRect != null) canvas.clipRect(mClipRect);
    if (mClipToOutline) {
      Path p = a2w.Outlines.path(mOutline);
      if (p != null) canvas.clipPath(p);
    }
    if (mAlpha < 1) canvas.multiplyAlpha(Math.max(0, mAlpha));
    canvas.drawBitmap(content, 0, 0, mCompositingLayer ? mLayerPaint : null);
    canvas.restoreToCount(count);
  }
}
