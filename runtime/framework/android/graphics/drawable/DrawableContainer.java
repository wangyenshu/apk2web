package android.graphics.drawable;

import android.graphics.*;
import java.util.ArrayList;

public class DrawableContainer extends Drawable implements Drawable.Callback {
  ArrayList<Drawable> children = new ArrayList<>();
  private DrawableContainerState mState;
  Drawable current;
  int curIndex = -1;
  int alpha = 255;
  ColorFilter filter;
  boolean constantSize, variablePadding;
  private int enterFade, exitFade;
  private Drawable last;
  private long enterEnd, exitEnd;
  public void setEnterFadeDuration(int ms) { enterFade = ms; if (mState != null) mState.mEnterFadeDuration = ms; }
  public void setExitFadeDuration(int ms) { exitFade = ms; if (mState != null) mState.mExitFadeDuration = ms; }

  /** the children and their sizing, as AOSP's DrawableContainer keeps them (this container's list) */
  public abstract static class DrawableContainerState extends ConstantState {
    final DrawableContainer mOwner;
    ArrayList<Drawable> mDrawables;
    int mChangingConfigurations;
    boolean mVariablePadding, mConstantSize, mComputedConstantSize;
    Rect mConstantPadding;
    int mConstantWidth, mConstantHeight, mConstantMinimumWidth, mConstantMinimumHeight;
    int mEnterFadeDuration, mExitFadeDuration;

    DrawableContainerState(DrawableContainerState orig, DrawableContainer owner, android.content.res.Resources res) {
      mOwner = owner;
      mDrawables = owner != null ? owner.children : new ArrayList<>();
      if (orig != null) {
        mChangingConfigurations = orig.mChangingConfigurations;
        mVariablePadding = orig.mVariablePadding;
        mConstantSize = orig.mConstantSize;
        mEnterFadeDuration = orig.mEnterFadeDuration;
        mExitFadeDuration = orig.mExitFadeDuration;
        for (Drawable d : orig.mDrawables) {
          ConstantState cs = d.getConstantState();
          addChild(cs != null ? (res != null ? cs.newDrawable(res) : cs.newDrawable()) : d);
        }
      }
    }
    @Override public int getChangingConfigurations() { return mChangingConfigurations; }
    /** adds a child (hidden until selected, calling back to the owner) and gives its index */
    public final int addChild(Drawable dr) {
      dr.setVisible(false, true);
      if (mOwner != null) dr.setCallback(mOwner);
      mDrawables.add(dr);
      mChangingConfigurations |= dr.getChangingConfigurations();
      mComputedConstantSize = false;
      mConstantPadding = null;
      return mDrawables.size() - 1;
    }
    public final int getChildCount() { return mDrawables.size(); }
    /** the children (a copy: changing it does not change the container) */
    public final Drawable[] getChildren() { return mDrawables.toArray(new Drawable[0]); }
    public final Drawable getChild(int index) { return index >= 0 && index < mDrawables.size() ? mDrawables.get(index) : null; }
    public final void setVariablePadding(boolean variable) { mVariablePadding = variable; if (mOwner != null) mOwner.variablePadding = variable; }
    /** the largest padding of the children, or null with variable padding */
    public final Rect getConstantPadding() {
      if (mVariablePadding) return null;
      if (mConstantPadding != null) return mConstantPadding;
      Rect r = new Rect(), t = new Rect();
      boolean any = false;
      for (Drawable d : mDrawables) {
        if (d.getPadding(t)) {
          any = true;
          r.left = Math.max(r.left, t.left); r.top = Math.max(r.top, t.top);
          r.right = Math.max(r.right, t.right); r.bottom = Math.max(r.bottom, t.bottom);
        }
      }
      mConstantPadding = any ? r : null;
      return mConstantPadding;
    }
    public final void setConstantSize(boolean constant) { mConstantSize = constant; if (mOwner != null) mOwner.constantSize = constant; }
    public final boolean isConstantSize() { return mConstantSize; }
    public final int getConstantWidth() { if (!mComputedConstantSize) computeConstantSize(); return mConstantWidth; }
    public final int getConstantHeight() { if (!mComputedConstantSize) computeConstantSize(); return mConstantHeight; }
    public final int getConstantMinimumWidth() { if (!mComputedConstantSize) computeConstantSize(); return mConstantMinimumWidth; }
    public final int getConstantMinimumHeight() { if (!mComputedConstantSize) computeConstantSize(); return mConstantMinimumHeight; }
    /** the largest intrinsic and minimum sizes of the children */
    protected void computeConstantSize() {
      mComputedConstantSize = true;
      mConstantWidth = mConstantHeight = -1;
      mConstantMinimumWidth = mConstantMinimumHeight = 0;
      for (Drawable d : mDrawables) {
        mConstantWidth = Math.max(mConstantWidth, d.getIntrinsicWidth());
        mConstantHeight = Math.max(mConstantHeight, d.getIntrinsicHeight());
        mConstantMinimumWidth = Math.max(mConstantMinimumWidth, d.getMinimumWidth());
        mConstantMinimumHeight = Math.max(mConstantMinimumHeight, d.getMinimumHeight());
      }
    }
    public final void setEnterFadeDuration(int duration) { mEnterFadeDuration = duration; if (mOwner != null) mOwner.enterFade = duration; }
    public final int getEnterFadeDuration() { return mEnterFadeDuration; }
    public final void setExitFadeDuration(int duration) { mExitFadeDuration = duration; if (mOwner != null) mOwner.exitFade = duration; }
    public final int getExitFadeDuration() { return mExitFadeDuration; }
    /** the children's combined opacity */
    public final int getOpacity() {
      if (mDrawables.isEmpty()) return PixelFormat.TRANSPARENT;
      int op = mDrawables.get(0).getOpacity();
      for (int i = 1; i < mDrawables.size(); i++) op = Drawable.resolveOpacity(op, mDrawables.get(i).getOpacity());
      return op;
    }
    public final boolean isStateful() {
      for (Drawable d : mDrawables) if (d.isStateful()) return true;
      return false;
    }
    /** (a capacity for this many children: the list grows by itself) */
    public void growArray(int oldSize, int newSize) { mDrawables.ensureCapacity(newSize); }
    /** whether every child has a constant state */
    public synchronized boolean canConstantState() {
      for (Drawable d : mDrawables) if (d.getConstantState() == null) return false;
      return true;
    }
    @Override public boolean canApplyTheme() {
      for (Drawable d : mDrawables) if (d.canApplyTheme()) return true;
      return false;
    }
  }

  /** the state a plain container has: its children, its fades and sizing (newDrawable shares the children's states) */
  private static final class State extends DrawableContainerState {
    State(DrawableContainerState orig, DrawableContainer owner, android.content.res.Resources res) { super(orig, owner, res); }
    @Override public Drawable newDrawable() { return newDrawable(null); }
    @Override public Drawable newDrawable(android.content.res.Resources res) {
      DrawableContainer d = new DrawableContainer();
      d.setConstantState(new State(this, d, res));
      return d;
    }
  }
  DrawableContainerState a2w$state() {
    if (mState == null) {
      mState = new State(null, this, null);
      mState.mConstantSize = constantSize;
      mState.mVariablePadding = variablePadding;
      mState.mEnterFadeDuration = enterFade;
      mState.mExitFadeDuration = exitFade;
    }
    return mState;
  }
  /** a plain container's state (subclasses that keep their own kind of state answer for themselves) */
  @Override public ConstantState getConstantState() {
    if (mState != null && mState.mOwner == this && !(mState instanceof State)) return mState.canConstantState() ? mState : null;
    if (getClass() != DrawableContainer.class) return super.getConstantState();
    return a2w$state().canConstantState() ? a2w$state() : null;
  }
  /** takes the state's children, sizing and fades (the state's owner should be this container) */
  protected void setConstantState(DrawableContainerState state) {
    mState = state;
    if (state.mOwner == this) children = state.mDrawables;
    else {
      children = new ArrayList<>();
      for (Drawable d : state.mDrawables) { children.add(d); d.setCallback(this); }
    }
    constantSize = state.mConstantSize;
    variablePadding = state.mVariablePadding;
    enterFade = state.mEnterFadeDuration;
    exitFade = state.mExitFadeDuration;
    int index = curIndex;
    curIndex = -1;
    current = null;
    if (index >= 0) selectDrawable(index);
  }

  int addChild(Drawable d) {
    children.add(d);
    d.setVisible(false, true);
    d.setCallback(this);
    if (mState != null) { mState.mComputedConstantSize = false; mState.mConstantPadding = null; }
    return children.size() - 1;
  }
  public boolean selectDrawable(int idx) {
    if (idx == curIndex) return false;
    long now = android.os.SystemClock.uptimeMillis();
    if (last != null) { last.setVisible(false, false); last = null; }
    if (exitFade > 0 && current != null) { last = current; exitEnd = now + exitFade; }
    else if (current != null) current.setVisible(false, false);
    enterEnd = enterFade > 0 && current != null ? now + enterFade : 0;
    if (idx >= 0 && idx < children.size()) {
      Drawable d = children.get(idx);
      current = d; curIndex = idx;
      d.setVisible(isVisible(), true);
      d.setAlpha(alpha);
      d.setColorFilter(filter);
      d.setState(getState());
      d.setLevel(getLevel());
      d.setBounds(getBounds());
    } else { current = null; curIndex = -1; }
    invalidateSelf();
    return true;
  }
  @Override public void draw(Canvas c) {
    long now = android.os.SystemClock.uptimeMillis();
    boolean animating = false;
    if (current != null) {
      if (enterEnd > now) { current.setAlpha(alpha * (int) (255 - 255 * (enterEnd - now) / enterFade) / 255); animating = true; }
      else if (enterEnd != 0) { current.setAlpha(alpha); enterEnd = 0; }
      current.draw(c);
    }
    if (last != null) {
      if (exitEnd > now) { last.setAlpha(alpha * (int) (255 * (exitEnd - now) / exitFade) / 255); last.draw(c); animating = true; }
      else { last.setVisible(false, false); last.setAlpha(alpha); last = null; }
    }
    if (animating) invalidateSelf();
  }
  @Override public void setAlpha(int a) { if (alpha != a) { alpha = a; if (current != null) current.setAlpha(a); } }
  @Override public int getAlpha() { return alpha; }
  @Override public void setColorFilter(ColorFilter cf) { filter = cf; if (current != null) current.setColorFilter(cf); }
  @Override protected void onBoundsChange(Rect b) { if (current != null) current.setBounds(b); }
  @Override public boolean isStateful() { return true; }
  @Override protected boolean onStateChange(int[] s) { return current != null && current.setState(s); }
  @Override protected boolean onLevelChange(int l) { return current != null && current.setLevel(l); }
  @Override public int getIntrinsicWidth() {
    if (constantSize) { int m = -1; for (Drawable d : children) m = Math.max(m, d.getIntrinsicWidth()); return m; }
    return current != null ? current.getIntrinsicWidth() : -1;
  }
  @Override public int getIntrinsicHeight() {
    if (constantSize) { int m = -1; for (Drawable d : children) m = Math.max(m, d.getIntrinsicHeight()); return m; }
    return current != null ? current.getIntrinsicHeight() : -1;
  }
  @Override public int getMinimumWidth() { return current != null ? current.getMinimumWidth() : 0; }
  @Override public int getMinimumHeight() { return current != null ? current.getMinimumHeight() : 0; }
  @Override public boolean getPadding(Rect p) { if (current != null) return current.getPadding(p); return super.getPadding(p); }
  @Override public boolean setVisible(boolean v, boolean restart) { boolean c = super.setVisible(v, restart); if (current != null) current.setVisible(v, restart); return c; }
  @Override public Drawable getCurrent() { return current; }
  @Override public int getOpacity() { return current == null ? PixelFormat.TRANSPARENT : current.getOpacity(); }
  public void invalidateDrawable(Drawable who) { if (who == current || who == last) invalidateSelf(); }
  @Override public void jumpToCurrentState() {
    if (last != null) { last.setVisible(false, false); last.setAlpha(alpha); last = null; }
    if (current != null) { current.jumpToCurrentState(); current.setAlpha(alpha); }
    enterEnd = 0;
  }
  public void scheduleDrawable(Drawable who, Runnable what, long when) { if (who == current && callback != null) callback.scheduleDrawable(this, what, when); }
  public void unscheduleDrawable(Drawable who, Runnable what) { if (who == current && callback != null) callback.unscheduleDrawable(this, what); }
  @Override public Drawable mutate() { return this; }
}
