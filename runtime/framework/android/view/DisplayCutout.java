package android.view;

import android.graphics.Insets;
import android.graphics.Path;
import android.graphics.Rect;
import java.util.ArrayList;
import java.util.List;

/** A display cutout: safe insets, the cutouts' bounding rectangles by side, and waterfall insets (the page has none). */
public final class DisplayCutout {
  private final Rect mSafe;
  private final Rect[] mBounds = {new Rect(), new Rect(), new Rect(), new Rect()};   // left, top, right, bottom
  private final Insets mWaterfall;
  private Path mPath;

  public DisplayCutout(Rect safeInsets, List<Rect> boundingRects) {
    mSafe = safeInsets == null ? new Rect() : new Rect(safeInsets);
    mWaterfall = Insets.NONE;
    if (boundingRects != null) for (Rect r : boundingRects) if (r != null && !r.isEmpty()) side(r);
  }

  public DisplayCutout(Insets safeInsets, Rect boundLeft, Rect boundTop, Rect boundRight, Rect boundBottom) {
    this(safeInsets, boundLeft, boundTop, boundRight, boundBottom, Insets.NONE);
  }

  public DisplayCutout(Insets safeInsets, Rect boundLeft, Rect boundTop, Rect boundRight, Rect boundBottom, Insets waterfallInsets) {
    mSafe = safeInsets == null ? new Rect() : new Rect(safeInsets.left, safeInsets.top, safeInsets.right, safeInsets.bottom);
    Rect[] given = {boundLeft, boundTop, boundRight, boundBottom};
    for (int i = 0; i < 4; i++) if (given[i] != null) mBounds[i].set(given[i]);
    mWaterfall = waterfallInsets == null ? Insets.NONE : waterfallInsets;
  }

  /** a rectangle in the list form goes on the side whose safe inset it lies against */
  private void side(Rect r) {
    if (r.left == 0 && mSafe.left > 0) mBounds[0].set(r);
    else if (r.top == 0 && mSafe.top > 0) mBounds[1].set(r);
    else if (mSafe.right > 0 && r.right >= r.left && mSafe.right >= r.width()) mBounds[2].set(r);
    else mBounds[3].set(r);
  }

  public int getSafeInsetLeft() { return mSafe.left; }
  public int getSafeInsetTop() { return mSafe.top; }
  public int getSafeInsetRight() { return mSafe.right; }
  public int getSafeInsetBottom() { return mSafe.bottom; }

  public List<Rect> getBoundingRects() {
    ArrayList<Rect> l = new ArrayList<>();
    for (Rect r : mBounds) if (!r.isEmpty()) l.add(new Rect(r));
    return l;
  }

  public Rect getBoundingRectLeft() { return new Rect(mBounds[0]); }
  public Rect getBoundingRectTop() { return new Rect(mBounds[1]); }
  public Rect getBoundingRectRight() { return new Rect(mBounds[2]); }
  public Rect getBoundingRectBottom() { return new Rect(mBounds[3]); }

  public Insets getWaterfallInsets() { return mWaterfall; }

  /** the cutouts' outline when one was given (the builder's), else none */
  public Path getCutoutPath() { return mPath == null ? null : new Path(mPath); }

  public static final class Builder {
    private Insets mSafe = Insets.NONE, mWaterfall = Insets.NONE;
    private final Rect[] mBounds = {new Rect(), new Rect(), new Rect(), new Rect()};
    private Path mPath;
    public Builder() {}
    public Builder setSafeInsets(Insets safeInsets) { mSafe = safeInsets; return this; }
    public Builder setWaterfallInsets(Insets waterfallInsets) { mWaterfall = waterfallInsets; return this; }
    public Builder setBoundingRectLeft(Rect r) { mBounds[0].set(r); return this; }
    public Builder setBoundingRectTop(Rect r) { mBounds[1].set(r); return this; }
    public Builder setBoundingRectRight(Rect r) { mBounds[2].set(r); return this; }
    public Builder setBoundingRectBottom(Rect r) { mBounds[3].set(r); return this; }
    public Builder setCutoutPath(Path cutoutPath) { mPath = cutoutPath; return this; }
    public DisplayCutout build() {
      DisplayCutout c = new DisplayCutout(mSafe, mBounds[0], mBounds[1], mBounds[2], mBounds[3], mWaterfall);
      c.mPath = mPath == null ? null : new Path(mPath);
      return c;
    }
  }

  @Override public boolean equals(Object o) {
    if (!(o instanceof DisplayCutout)) return false;
    DisplayCutout c = (DisplayCutout) o;
    return mSafe.equals(c.mSafe) && java.util.Arrays.equals(mBounds, c.mBounds) && mWaterfall.equals(c.mWaterfall);
  }

  @Override public int hashCode() { return mSafe.hashCode() * 31 + java.util.Arrays.hashCode(mBounds) * 17 + mWaterfall.hashCode(); }

  @Override public String toString() { return "DisplayCutout{insets=" + mSafe + " waterfall=" + mWaterfall + " boundingRect=" + getBoundingRects() + "}"; }
}
