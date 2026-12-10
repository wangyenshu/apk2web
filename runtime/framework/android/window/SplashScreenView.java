package android.window;

import android.content.Context;
import android.graphics.drawable.Animatable;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.ImageView;
import java.time.Duration;
import java.time.Instant;

/**
 * The view which allows an activity to customize its splash screen exit animation (after AOSP's SplashScreenView,
 * frameworks/base core/java/android/window/SplashScreenView.java): the starting window's background, its icon (animated
 * when the icon is an {@link Animatable}) on its icon background, and its branding image at the bottom. The runtime
 * builds one for the starting window and a copy, with the icon animation's start and duration, for the activity's
 * {@link SplashScreen.OnExitAnimationListener}, attached to the activity's decor view until {@link #remove()}.
 */
public final class SplashScreenView extends FrameLayout {
  private int mInitBackgroundColor;
  private View mIconView;
  private View mBrandingImageView;
  private Duration mIconAnimationDuration;
  private Instant mIconAnimationStart;
  private Window mWindow;
  private boolean mHasRemoved;

  /**
   * Builds the splash screen view (the runtime's starting window and its handed-over copy).
   * @hide
   */
  public static class Builder {
    private final Context mContext;
    private int mIconSize;
    private int mBackgroundColor;
    private Drawable mIconDrawable;
    private Drawable mIconBackground;
    private Drawable mBrandingDrawable;
    private int mBrandingImageWidth, mBrandingImageHeight;
    private Duration mIconAnimationDuration;
    private Instant mIconAnimationStart;

    public Builder(Context context) {
      mContext = context;
    }
    public Builder setIconSize(int iconSize) { mIconSize = iconSize; return this; }
    public Builder setBackgroundColor(int backgroundColor) { mBackgroundColor = backgroundColor; return this; }
    public Builder setCenterViewDrawable(Drawable drawable) { mIconDrawable = drawable; return this; }
    public Builder setIconBackground(Drawable iconBackground) { mIconBackground = iconBackground; return this; }
    public Builder setBrandingDrawable(Drawable branding, int width, int height) {
      mBrandingDrawable = branding;
      mBrandingImageWidth = width;
      mBrandingImageHeight = height;
      return this;
    }
    /** the icon animation's duration (the theme's windowSplashScreenAnimationDuration) */
    public Builder setAnimationDuration(Duration duration) { mIconAnimationDuration = duration; return this; }
    /** (a copy) when the icon's animation started, in the starting window */
    public Builder setAnimationStart(Instant start) { mIconAnimationStart = start; return this; }

    public SplashScreenView build() {
      SplashScreenView view = new SplashScreenView(mContext);
      view.mInitBackgroundColor = mBackgroundColor;
      view.setBackgroundColor(mBackgroundColor);
      view.setClipChildren(false);
      if (mIconDrawable != null) {
        ImageView icon = new ImageView(mContext);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setImageDrawable(mIconDrawable);
        if (mIconBackground != null) icon.setBackground(mIconBackground);
        int size = mIconSize > 0 ? mIconSize : LayoutParams.WRAP_CONTENT;
        view.addView(icon, new LayoutParams(size, size, Gravity.CENTER));
        view.mIconView = icon;
        if (mIconDrawable instanceof Animatable) {
          view.mIconAnimationDuration = mIconAnimationDuration != null ? mIconAnimationDuration : Duration.ZERO;
          view.mIconAnimationStart = mIconAnimationStart != null ? mIconAnimationStart : Instant.now();
          ((Animatable) mIconDrawable).start();
        }
      }
      if (mBrandingDrawable != null) {
        ImageView branding = new ImageView(mContext);
        branding.setScaleType(ImageView.ScaleType.FIT_CENTER);
        branding.setImageDrawable(mBrandingDrawable);
        LayoutParams lp = new LayoutParams(mBrandingImageWidth, mBrandingImageHeight, Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM);
        lp.bottomMargin = Math.round(60 * mContext.getResources().getDisplayMetrics().density);
        view.addView(branding, lp);
        view.mBrandingImageView = branding;
      }
      return view;
    }
  }

  /** @hide */
  public SplashScreenView(Context context) {
    super(context);
  }

  /** @hide */
  public SplashScreenView(Context context, AttributeSet attributeSet) {
    super(context, attributeSet);
  }

  @Override
  public void setAlpha(float alpha) {
    super.setAlpha(alpha);
  }

  /** The duration of the icon animation if icon is animatable, else null (or zero). */
  public Duration getIconAnimationDuration() {
    return mIconAnimationDuration;
  }

  /** If the replaced icon is animatable, return the animation start time based on system clock. */
  public Instant getIconAnimationStart() {
    return mIconAnimationStart;
  }

  /** Remove this view and release its resource; this view won't be drawn again. */
  public void remove() {
    if (mHasRemoved) return;
    setVisibility(GONE);
    if (getParent() instanceof ViewGroup) ((ViewGroup) getParent()).removeView(this);
    mWindow = null;
    mHasRemoved = true;
  }

  @Override
  protected void onDetachedFromWindow() {
    super.onDetachedFromWindow();
    if (mIconView instanceof ImageView && ((ImageView) mIconView).getDrawable() instanceof Animatable) {
      ((Animatable) ((ImageView) mIconView).getDrawable()).stop();
    }
  }

  @Override
  protected void onLayout(boolean changed, int l, int t, int r, int b) {
    super.onLayout(changed, l, t, r, b);
  }

  /** @hide the window this view was attached to (the activity's, for its exit animation) */
  public void attachHostWindow(Window window) {
    mWindow = window;
  }

  /** Get the view containing the Splash Screen icon and its background, or null when it has none. */
  public View getIconView() {
    return mIconView;
  }

  /** @hide the branding image's view, or null */
  public View getBrandingView() {
    return mBrandingImageView;
  }

  /** @hide the background color of the splash screen when it was created */
  public int getInitBackgroundColor() {
    return mInitBackgroundColor;
  }
}
