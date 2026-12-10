package android.view;

import android.graphics.Insets;
import android.graphics.Rect;

/**
 * The insets of a window: the page has no system bars or display cutout over the content, so a window's insets are
 * zero unless an app replaces them, but for the app's own input method's window (ime()) while it is shown.
 */
public final class WindowInsets {
  public static final WindowInsets CONSUMED = new WindowInsets(Insets.NONE, Insets.NONE, true);
  private final Insets mSystem, mStable;
  private final boolean mConsumed;
  WindowInsets(Insets system, Insets stable, boolean consumed) { mSystem = system; mStable = stable; mConsumed = consumed; }
  public WindowInsets(WindowInsets src) { this(src.mSystem, src.mStable, src.mConsumed); copyExtras(src); }
  // what the builder can set besides insets: the frame, the display's shape and rounded corners, privacy indicators,
  // and bounding rectangles by inset type
  private android.util.Size mFrame;
  private DisplayShape mDisplayShape;
  private android.graphics.Rect mPrivacyIndicatorBounds;
  private RoundedCorner[] mRoundedCorners = new RoundedCorner[4];
  private final java.util.HashMap<Integer, java.util.List<android.graphics.Rect>> mBoundingRects = new java.util.HashMap<>(), mBoundingRectsHidden = new java.util.HashMap<>();
  // the input method's window over the bottom of this one
  private Insets mIme = Insets.NONE;
  private boolean mImeVisible;
  private WindowInsets with(Insets system, Insets stable, boolean consumed) { WindowInsets w = new WindowInsets(system, stable, consumed); w.copyExtras(this); return w; }
  private void copyExtras(WindowInsets o) {
    mIme = o.mIme; mImeVisible = o.mImeVisible;
    mFrame = o.mFrame; mDisplayShape = o.mDisplayShape; mPrivacyIndicatorBounds = o.mPrivacyIndicatorBounds; mRoundedCorners = o.mRoundedCorners.clone();
    mBoundingRects.putAll(o.mBoundingRects); mBoundingRectsHidden.putAll(o.mBoundingRectsHidden);
  }
  private static java.util.List<android.graphics.Rect> rects(java.util.HashMap<Integer, java.util.List<android.graphics.Rect>> m, int typeMask) {
    java.util.ArrayList<android.graphics.Rect> l = new java.util.ArrayList<>();
    for (java.util.Map.Entry<Integer, java.util.List<android.graphics.Rect>> e : m.entrySet()) if ((e.getKey() & typeMask) != 0) l.addAll(e.getValue());
    return l;
  }
  public java.util.List<android.graphics.Rect> getBoundingRects(int typeMask) { return rects(mBoundingRects, typeMask); }
  public java.util.List<android.graphics.Rect> getBoundingRectsIgnoringVisibility(int typeMask) {
    java.util.List<android.graphics.Rect> l = rects(mBoundingRectsHidden, typeMask);
    return l.isEmpty() ? getBoundingRects(typeMask) : l;
  }
  public android.util.Size getFrame() { return mFrame == null ? new android.util.Size(0, 0) : mFrame; }
  public DisplayShape getDisplayShape() { return mDisplayShape; }
  public android.graphics.Rect getPrivacyIndicatorBounds() { return mPrivacyIndicatorBounds; }
  public RoundedCorner getRoundedCorner(int position) { return position >= 0 && position < 4 ? mRoundedCorners[position] : null; }
  /** web: the insets windows get */
  public static WindowInsets zero() { return new WindowInsets(Insets.NONE, Insets.NONE, false); }

  public int getSystemWindowInsetLeft() { return mSystem.left; }
  public int getSystemWindowInsetTop() { return mSystem.top; }
  public int getSystemWindowInsetRight() { return mSystem.right; }
  public int getSystemWindowInsetBottom() { return mSystem.bottom; }
  public Insets getSystemWindowInsets() { return mSystem; }
  public int getStableInsetLeft() { return mStable.left; }
  public int getStableInsetTop() { return mStable.top; }
  public int getStableInsetRight() { return mStable.right; }
  public int getStableInsetBottom() { return mStable.bottom; }
  public Insets getStableInsets() { return mStable; }
  public Insets getSystemGestureInsets() { return Insets.NONE; }
  public Insets getMandatorySystemGestureInsets() { return Insets.NONE; }
  public Insets getTappableElementInsets() { return Insets.NONE; }
  public Insets getInsets(int typeMask) {
    Insets i = (typeMask & (Type.STATUS_BARS | Type.NAVIGATION_BARS | Type.CAPTION_BAR)) != 0 ? mSystem : Insets.NONE;
    if ((typeMask & Type.IME) != 0) i = Insets.max(i, mIme);
    return i;
  }
  public Insets getInsetsIgnoringVisibility(int typeMask) {
    if ((typeMask & Type.IME) != 0) throw new IllegalArgumentException("Unable to query the maximum insets for IME");
    return getInsets(typeMask);
  }
  public boolean isVisible(int typeMask) { return (typeMask & Type.IME) != 0 && mImeVisible; }
  public boolean hasSystemWindowInsets() { return !mSystem.equals(Insets.NONE); }
  public boolean hasStableInsets() { return !mStable.equals(Insets.NONE); }
  public boolean hasInsets() { return hasSystemWindowInsets(); }
  public boolean isConsumed() { return mConsumed; }
  public boolean isRound() { return false; }
  public DisplayCutout getDisplayCutout() { return null; }
  public WindowInsets consumeSystemWindowInsets() { return with(Insets.NONE, mStable, true); }
  public WindowInsets consumeStableInsets() { return with(mSystem, Insets.NONE, mConsumed); }
  public WindowInsets consumeDisplayCutout() { return this; }
  public WindowInsets replaceSystemWindowInsets(int l, int t, int r, int b) { return with(Insets.of(l, t, r, b), mStable, false); }
  public WindowInsets replaceSystemWindowInsets(Rect r) { return replaceSystemWindowInsets(r.left, r.top, r.right, r.bottom); }
  public WindowInsets inset(int l, int t, int r, int b) {
    WindowInsets w = with(Insets.of(Math.max(0, mSystem.left - l), Math.max(0, mSystem.top - t), Math.max(0, mSystem.right - r), Math.max(0, mSystem.bottom - b)), mStable, mConsumed);
    w.mIme = Insets.of(Math.max(0, mIme.left - l), Math.max(0, mIme.top - t), Math.max(0, mIme.right - r), Math.max(0, mIme.bottom - b));
    return w;
  }
  public WindowInsets inset(Insets i) { return inset(i.left, i.top, i.right, i.bottom); }
  @Override public boolean equals(Object o) {
    return o instanceof WindowInsets && ((WindowInsets) o).mSystem.equals(mSystem) && ((WindowInsets) o).mStable.equals(mStable) && ((WindowInsets) o).mConsumed == mConsumed
        && ((WindowInsets) o).mIme.equals(mIme) && ((WindowInsets) o).mImeVisible == mImeVisible;
  }
  @Override public int hashCode() { return (mSystem.hashCode() * 31 + mStable.hashCode()) * 31 + mIme.hashCode() + (mConsumed ? 1 : 0) + (mImeVisible ? 2 : 0); }
  @Override public String toString() {
    return "WindowInsets{systemWindowInsets=" + mSystem + " stable=" + mStable + (mImeVisible || !mIme.equals(Insets.NONE) ? " ime=" + mIme + (mImeVisible ? " visible" : "") : "")
        + (mConsumed ? " consumed" : "") + "}";
  }

  public static final class Builder {
    private Insets mSystem = Insets.NONE, mStable = Insets.NONE;
    public Builder() {}
    public Builder(WindowInsets i) { mSystem = i.mSystem; mStable = i.mStable; extras.copyExtras(i); }
    private final WindowInsets extras = new WindowInsets(Insets.NONE, Insets.NONE, false);
    public Builder setFrame(int width, int height) { extras.mFrame = new android.util.Size(width, height); return this; }
    public Builder setDisplayShape(DisplayShape displayShape) { extras.mDisplayShape = displayShape; return this; }
    public Builder setPrivacyIndicatorBounds(android.graphics.Rect bounds) { extras.mPrivacyIndicatorBounds = bounds; return this; }
    public Builder setRoundedCorner(int position, RoundedCorner roundedCorner) { if (position >= 0 && position < 4) extras.mRoundedCorners[position] = roundedCorner; return this; }
    public Builder setBoundingRects(int typeMask, java.util.List<android.graphics.Rect> rects) { extras.mBoundingRects.put(typeMask, new java.util.ArrayList<>(rects)); return this; }
    public Builder setBoundingRectsIgnoringVisibility(int typeMask, java.util.List<android.graphics.Rect> rects) {
      extras.mBoundingRectsHidden.put(typeMask, new java.util.ArrayList<>(rects));
      return this;
    }
    public Builder setSystemWindowInsets(Insets i) { mSystem = i; return this; }
    public Builder setStableInsets(Insets i) { mStable = i; return this; }
    public Builder setSystemGestureInsets(Insets i) { return this; }
    public Builder setMandatorySystemGestureInsets(Insets i) { return this; }
    public Builder setTappableElementInsets(Insets i) { return this; }
    public Builder setInsets(int typeMask, Insets i) {
      if ((typeMask & (Type.STATUS_BARS | Type.NAVIGATION_BARS)) != 0) mSystem = i;
      if ((typeMask & Type.IME) != 0) extras.mIme = i;
      return this;
    }
    public Builder setInsetsIgnoringVisibility(int typeMask, Insets i) {
      if ((typeMask & Type.IME) != 0) throw new IllegalArgumentException("Maximum inset not available for IME");
      return setInsets(typeMask, i);
    }
    public Builder setVisible(int typeMask, boolean visible) { if ((typeMask & Type.IME) != 0) extras.mImeVisible = visible; return this; }
    public Builder setDisplayCutout(DisplayCutout c) { return this; }
    public WindowInsets build() { WindowInsets w = new WindowInsets(mSystem, mStable, false); w.copyExtras(extras); return w; }
  }
  public static final class Type {
    static final int STATUS_BARS = 1, NAVIGATION_BARS = 2, CAPTION_BAR = 4, IME = 8, SYSTEM_GESTURES = 16, MANDATORY_SYSTEM_GESTURES = 32,
        TAPPABLE_ELEMENT = 64, DISPLAY_CUTOUT = 128;
    private Type() {}
    public static int statusBars() { return STATUS_BARS; }
    public static int navigationBars() { return NAVIGATION_BARS; }
    public static int captionBar() { return CAPTION_BAR; }
    public static int ime() { return IME; }
    public static int systemGestures() { return SYSTEM_GESTURES; }
    public static int mandatorySystemGestures() { return MANDATORY_SYSTEM_GESTURES; }
    public static int tappableElement() { return TAPPABLE_ELEMENT; }
    public static int displayCutout() { return DISPLAY_CUTOUT; }
    public static int systemBars() { return STATUS_BARS | NAVIGATION_BARS | CAPTION_BAR; }
    public static int systemOverlays() { return 0; }
  }
  public static final class Side {
    public static final int LEFT = 1, TOP = 2, RIGHT = 4, BOTTOM = 8;
    private Side() {}
    public static int all() { return LEFT | TOP | RIGHT | BOTTOM; }
  }
}
