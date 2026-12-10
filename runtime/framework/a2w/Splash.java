package a2w;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.window.SplashScreen;
import android.window.SplashScreenView;
import java.time.Duration;

/**
 * The app's starting window (Android 12's splash screen, as WM Shell's StartingSurfaceDrawer draws it): when the page
 * starts the app, its first activity gets a window over it with the theme's windowSplashScreenBackground (else its
 * window background's color), its windowSplashScreenAnimatedIcon (else the activity's icon) on its icon background,
 * and its branding image, from the activity's theme or the theme the app persisted with
 * {@link SplashScreen#setSplashScreenTheme}. The window goes when the activity draws its first frame (not before: an
 * activity that holds its drawing back, as androidx's setKeepOnScreenCondition does, keeps it); an activity with an
 * exit animation listener then gets a copy of it on its decor view, with the icon animation's start, to animate and
 * remove. An activity that finishes before drawing, having started another one, hands the window to that one.
 */
public final class Splash {
  private Splash() {}
  private static final String TAG = "SplashScreen";
  private static boolean sStarted;
  private static SplashScreenView sStarting;
  private static Activity sFor;
  private static Context sThemed;

  /** ActivityThread.launch, before the activity's onCreate */
  public static void launching(Activity a, int themeId) {
    if (sStarting != null && (sFor == null || sFor.isFinishing())) {
      sFor = a;   // a trampoline's successor takes the starting window
      return;
    }
    if (sStarted) return;
    sStarted = true;
    try {
      Context app = android.app.ActivityThread.currentApplication();
      int theme = themeId;
      String persisted = AppSettings.splashTheme();
      if (!persisted.isEmpty()) {
        int id = app.getResources().getIdentifier(persisted, null, null);
        if (id != 0) theme = id;
      }
      sThemed = new android.view.ContextThemeWrapper(app, theme);
      SplashScreenView v = builder(sThemed, a).build();
      WindowManager.LayoutParams lp = new WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT,
          WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.TYPE_APPLICATION_STARTING,
          WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
              | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.OPAQUE);
      lp.setTitle("Splash Screen " + app.getPackageName());
      Windows.add(v, lp, null);
      sStarting = v;
      sFor = a;
    } catch (Throwable t) {
      Host.log(5, "W/" + TAG + ": starting window: " + t);
    }
  }

  /** ActivityThread: the activity resumed; its first frame removes the starting window */
  public static void resumed(final Activity a) {
    if (sStarting == null || sFor != a) return;
    final View decor = a.getWindow() == null ? null : a.getWindow().peekDecorView();
    if (decor == null) {
      Windows.afterNextFrame(() -> finish(a));
      return;
    }
    final ViewTreeObserver.OnDrawListener[] l = new ViewTreeObserver.OnDrawListener[1];
    l[0] = () -> decor.post(() -> {
      if (decor.getViewTreeObserver().isAlive()) decor.getViewTreeObserver().removeOnDrawListener(l[0]);
      finish(a);
    });
    decor.getViewTreeObserver().addOnDrawListener(l[0]);
  }

  /** ActivityThread: the activity is gone; with no other starting, so is its starting window */
  public static void destroyed(Activity a, boolean launchPending) {
    SplashScreen.SplashScreenManagerGlobal.getInstance().tokenDestroyed(a);
    if (sStarting == null || sFor != a) return;
    if (launchPending) { sFor = null; return; }
    remove();
  }

  private static void remove() {
    SplashScreenView v = sStarting;
    sStarting = null;
    sFor = null;
    if (v != null) {
      try { Windows.remove(v); } catch (Throwable t) { }
    }
  }

  private static void finish(Activity a) {
    if (sStarting == null || sFor != a) return;
    SplashScreenView starting = sStarting;
    remove();
    SplashScreen.SplashScreenManagerGlobal global = SplashScreen.SplashScreenManagerGlobal.getInstance();
    if (a.isFinishing() || !global.containsExitListener(a)) return;
    try {
      // the activity's copy, on its decor view, continuing the icon's animation
      SplashScreenView copy = builder(sThemed, a).setAnimationStart(starting.getIconAnimationStart()).build();
      ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
      decor.addView(copy, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
      copy.attachHostWindow(a.getWindow());
      global.handOverSplashScreenView(a, copy);
    } catch (Throwable t) {
      Host.uncaught(t);
    }
  }

  /** the splash screen of the theme for the activity */
  static SplashScreenView.Builder builder(Context c, Activity a) {
    Resources r = c.getResources();
    float dp = r.getDisplayMetrics().density;
    TypedArray t = c.obtainStyledAttributes(new int[] {android.R.attr.windowSplashScreenBackground, android.R.attr.windowSplashScreenAnimatedIcon,
        android.R.attr.windowSplashScreenAnimationDuration, android.R.attr.windowSplashScreenBrandingImage,
        android.R.attr.windowSplashScreenIconBackgroundColor, android.R.attr.windowBackground});
    int background = t.getColor(0, Color.TRANSPARENT);
    if (Color.alpha(background) == 0) {
      Drawable wb = t.getDrawable(5);
      if (wb instanceof ColorDrawable && Color.alpha(((ColorDrawable) wb).getColor()) != 0) background = ((ColorDrawable) wb).getColor();
      else background = (r.getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES ? Color.BLACK : Color.WHITE;
    }
    Drawable icon = t.getDrawable(1);
    int duration = t.getInt(2, 0);
    Drawable branding = t.getDrawable(3);
    int iconBackground = t.getColor(4, Color.TRANSPARENT);
    t.recycle();
    if (icon == null) {
      try { icon = c.getPackageManager().getActivityIcon(a.getComponentName()); } catch (Exception e) { icon = c.getPackageManager().getDefaultActivityIcon(); }
    }
    SplashScreenView.Builder b = new SplashScreenView.Builder(c).setBackgroundColor(background)
        .setCenterViewDrawable(icon).setIconSize(Math.round((icon instanceof AdaptiveIconDrawable ? 192 : 160) * dp))
        .setAnimationDuration(Duration.ofMillis(duration));
    if (Color.alpha(iconBackground) != 0) {
      GradientDrawable circle = new GradientDrawable();
      circle.setShape(GradientDrawable.OVAL);
      circle.setColor(iconBackground);
      b.setIconBackground(circle);
    }
    if (branding != null) b.setBrandingDrawable(branding, Math.round(200 * dp), Math.round(80 * dp));
    return b;
  }
}
