package a2w;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.WallpaperColors;
import android.app.WallpaperInfo;
import android.app.WallpaperManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Binder;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.service.wallpaper.WallpaperService;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import java.util.ArrayList;
import java.util.List;

/**
 * (not API) The wallpaper manager's windows (WallpaperManagerService and the window manager's WallpaperController for
 * the app): the wallpaper shows behind the app's windows when the topmost one that covers the screen asks for it
 * (FLAG_SHOW_WALLPAPER, a theme's windowShowWallpaper), or when no activity is left (the home screen). It is the live
 * wallpaper WallpaperManager keeps (one of the app's services that take {@link WallpaperService#SERVICE_INTERFACE} and
 * require BIND_WALLPAPER), bound and attached with a window token of its own, or else the static image, drawn as
 * ImageWallpaper does (filling the screen, panned by the offsets). The live wallpaper picker's screens are here too:
 * a preview (ACTION_CHANGE_LIVE_WALLPAPER, or the page's start when the app has no launcher activity) shows an engine
 * of its own over the app with "Set wallpaper" (and the wallpaper's settings), and the chooser
 * (ACTION_LIVE_WALLPAPER_CHOOSER) lists the app's wallpapers.
 */
public final class Wallpapers {
  private static final String TAG = "WallpaperManager";
  private Wallpapers() {}

  private static Context ctx() { return ActivityThread.baseContext(); }
  private static final Handler MAIN = new Handler(Looper.getMainLooper());

  // ---------------------------------------------------------------- the app's live wallpapers

  /** the app's live wallpapers (services taking the interface, guarded by BIND_WALLPAPER) */
  public static List<ComponentName> wallpapers() {
    ArrayList<ComponentName> out = new ArrayList<>();
    for (ResolveInfo ri : services()) out.add(new ComponentName(ri.serviceInfo.packageName, ri.serviceInfo.name));
    return out;
  }
  private static List<ResolveInfo> services() {
    ArrayList<ResolveInfo> out = new ArrayList<>();
    Context c = ctx();
    if (c == null) return out;
    for (ResolveInfo ri : c.getPackageManager().queryIntentServices(
        new Intent(WallpaperService.SERVICE_INTERFACE).setPackage(c.getPackageName()), PackageManager.GET_META_DATA)) {
      if (!android.Manifest.permission.BIND_WALLPAPER.equals(ri.serviceInfo.permission)) {
        Log.w(TAG, "Not using wallpaper " + ri.serviceInfo.name + ": it does not require the permission "
            + android.Manifest.permission.BIND_WALLPAPER);
        continue;
      }
      out.add(ri);
    }
    return out;
  }

  /** the wallpaper's info (its android.service.wallpaper metadata), or null when it has none */
  public static WallpaperInfo info(ComponentName c) {
    if (c == null) return null;
    for (ResolveInfo ri : services()) {
      if (!ri.serviceInfo.name.equals(c.getClassName())) continue;
      try {
        return new WallpaperInfo(ctx(), ri);
      } catch (Exception e) {
        Log.w(TAG, "Bad wallpaper " + c.flattenToShortString() + ": " + e.getMessage());
        return null;
      }
    }
    return null;
  }

  // ---------------------------------------------------------------- bound engines

  /** a wallpaper service bound for one engine (the system wallpaper's, or a preview's) */
  static final class Bound {
    final ComponentName component;
    final boolean preview;
    final IBinder token = new Binder();
    ServiceConnection conn;
    WallpaperService.Engine engine;
    View window;
    boolean gone;
    Bound(ComponentName c, boolean preview) { component = c; this.preview = preview; }
  }

  private static Bound sSystem, sPreview;
  /** the static wallpaper's window (no live wallpaper) */
  private static StaticWallpaper sStatic;
  private static final IBinder STATIC_TOKEN = new Binder();
  private static boolean sShown;
  // the offsets the app's windows set (WallpaperManager.setWallpaperOffsets): -1 until set
  private static float sX = -1, sY = -1, sXStep = -1, sYStep = -1;
  private static WallpaperColors sLiveColors;

  /** windows of the wallpaper manager's tokens */
  public static boolean isWindowToken(IBinder token) {
    if (token == null) return false;
    if (token == STATIC_TOKEN) return true;
    Bound s = sSystem, p = sPreview;
    return s != null && token == s.token || p != null && token == p.token;
  }
  /** a preview's window goes over the app; the wallpaper's goes under every window */
  static boolean isPreviewToken(IBinder token) {
    Bound p = sPreview;
    return p != null && token != null && token == p.token;
  }

  private static void bind(final Bound b, final Runnable attached) {
    b.conn = new ServiceConnection() {
      @Override public void onServiceConnected(ComponentName name, IBinder service) {
        if (b.gone) return;
        if (!(service instanceof WallpaperService.Connection)) {
          Log.w(TAG, "Wallpaper " + name.flattenToShortString() + " gave no wallpaper connection");
          return;
        }
        try {
          int[] size = desiredSize();
          int which = b.preview ? WallpaperManager.FLAG_SYSTEM : systemFlags();
          b.engine = ((WallpaperService.Connection) service).attach(b.preview, which, size[0], size[1]);
          attached.run();
        } catch (RuntimeException e) {
          Log.e(TAG, "Wallpaper " + name.flattenToShortString() + " failed to attach", e);
        }
      }
      @Override public void onServiceDisconnected(ComponentName name) { }
      @Override public void onNullBinding(ComponentName name) {
        Log.w(TAG, "Wallpaper " + name.flattenToShortString() + " returned no binder");
      }
    };
    Intent intent = new Intent(WallpaperService.SERVICE_INTERFACE).setComponent(b.component);
    Binder.a2w$asSystem(() -> ActivityThread.bindService(ctx(), intent, b.conn));
  }

  private static void unbind(Bound b) {
    if (b == null || b.gone) return;
    b.gone = true;
    if (b.engine != null) {
      try { b.engine.a2w$detach(); } catch (RuntimeException e) { Log.w(TAG, "detach", e); }
    }
    if (b.window != null && b.window.isAttachedToWindow()) {
      try { Windows.manager().removeView(b.window); } catch (RuntimeException e) { /* gone */ }
    }
    if (b.conn != null) {
      final ServiceConnection c = b.conn;
      MAIN.post(() -> ActivityThread.unbindService(c));
    }
  }

  private static int[] desiredSize() {
    int w = 0, h = 0;
    try {
      WallpaperManager wm = WallpaperManager.getInstance(ctx());
      w = wm.getDesiredMinimumWidth();
      h = wm.getDesiredMinimumHeight();
    } catch (RuntimeException e) { /* the display's */ }
    return new int[] {w > 0 ? w : Windows.W, h > 0 ? h : Windows.H};
  }
  /** the system wallpaper is the lock screen's too, unless that has an image of its own */
  private static int systemFlags() {
    try {
      if (WallpaperManager.getInstance(ctx()).getWallpaperId(WallpaperManager.FLAG_LOCK) > 0) return WallpaperManager.FLAG_SYSTEM;
    } catch (RuntimeException e) { /* both */ }
    return WallpaperManager.FLAG_SYSTEM | WallpaperManager.FLAG_LOCK;
  }

  private static WindowManager.LayoutParams params(IBinder token, boolean preview) {
    WindowManager.LayoutParams lp = new WindowManager.LayoutParams(WindowManager.LayoutParams.TYPE_WALLPAPER);
    lp.width = ViewGroup.LayoutParams.MATCH_PARENT;
    lp.height = ViewGroup.LayoutParams.MATCH_PARENT;
    lp.format = PixelFormat.OPAQUE;
    lp.token = token;
    lp.flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
    if (!preview) lp.flags |= WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
    lp.setTitle(preview ? "WallpaperPreview" : "Wallpaper");
    return lp;
  }

  // ---------------------------------------------------------------- the wallpaper behind the app's windows

  private static boolean sCheckPosted;

  /** the windows changed (Windows): whether the wallpaper shows is decided once they have settled */
  static void windowsChanged() {
    if (sCheckPosted) return;
    sCheckPosted = true;
    MAIN.post(() -> {
      sCheckPosted = false;
      try { update(); } catch (RuntimeException e) { Log.w(TAG, "update", e); }
    });
  }

  /** the topmost window that covers the screen shows the wallpaper; with no activity left, the home screen does */
  static boolean wanted() {
    if (sPreview != null) return false;   // (the preview's opaque window is over everything)
    for (int i = Windows.roots.size() - 1; i >= 0; i--) {
      ViewRoot r = Windows.roots.get(i);
      if (r.displayId != android.view.Display.DEFAULT_DISPLAY || !r.visible || r.embedded) continue;
      if (r.lp.type == WindowManager.LayoutParams.TYPE_WALLPAPER || Windows.systemLayer(r.lp.type)) continue;
      if ((r.lp.flags & WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER) != 0) return true;
      if (r.isFullscreenOpaque()) return false;
    }
    return sStarted && ActivityThread.stackSize() == 0;
  }

  /** the page's launch is done: from now on no activity left means the home screen */
  static boolean sStarted;
  static void started() { sStarted = true; windowsChanged(); }

  private static void update() {
    boolean want = wanted();
    ComponentName live = WallpaperManager.a2w$live();
    // the live wallpaper changed: the old engine goes
    if (sSystem != null && (live == null || !live.equals(sSystem.component))) {
      unbind(sSystem);
      sSystem = null;
      sLiveColors = null;
    }
    if (live != null && sStatic != null) {
      removeStatic();
    }
    if (!want) {
      setShown(false);
      return;
    }
    if (live != null) {
      if (sSystem == null) {
        final Bound b = sSystem = new Bound(live, false);
        bind(b, () -> {
          b.window = b.engine.a2w$view();
          b.window.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
          Windows.manager().addView(b.window, params(b.token, false));
          applyOffsets(b.engine);
          sShown = false;
          setShown(wanted());
        });
        return;
      }
    } else if (sStatic == null) {
      sStatic = new StaticWallpaper(ctx());
      Windows.manager().addView(sStatic, params(STATIC_TOKEN, false));
    }
    setShown(true);
  }

  private static void setShown(boolean shown) {
    sShown = shown;
    Bound s = sSystem;
    if (s != null && s.engine != null) {
      if (s.window != null) Windows.setVisible(s.window, shown);
      s.engine.a2w$setVisible(shown);
    }
    if (sStatic != null) Windows.setVisible(sStatic, shown);
  }

  private static void removeStatic() {
    if (sStatic == null) return;
    try { Windows.manager().removeView(sStatic); } catch (RuntimeException e) { /* gone */ }
    sStatic = null;
  }

  /** WallpaperManager set or cleared the live wallpaper, or its image changed */
  public static void wallpaperChanged() {
    MAIN.post(() -> {
      if (sStatic != null) sStatic.reload();
      windowsChanged();
    });
  }

  // ---------------------------------------------------------------- the app's calls (WallpaperManager)

  private static void applyOffsets(WallpaperService.Engine e) {
    if (e == null) return;
    e.a2w$offsets(sX >= 0 ? sX : 0.5f, sY >= 0 ? sY : 0.5f, sXStep >= 0 ? sXStep : -1f, sYStep >= 0 ? sYStep : -1f);
  }
  /** setWallpaperOffsets (-1: cleared) */
  public static void offsets(float x, float y) {
    MAIN.post(() -> {
      sX = x;
      sY = y;
      Bound s = sSystem;
      if (s != null) applyOffsets(s.engine);
      if (sStatic != null) sStatic.invalidate();
    });
  }
  /** setWallpaperOffsetSteps */
  public static void offsetSteps(float xStep, float yStep) {
    MAIN.post(() -> {
      sXStep = xStep;
      sYStep = yStep;
      Bound s = sSystem;
      if (s != null) applyOffsets(s.engine);
    });
  }
  /** sendWallpaperCommand: to the live wallpaper's engine */
  public static void command(String action, int x, int y, int z, Bundle extras) {
    MAIN.post(() -> {
      Bound s = sSystem;
      if (s != null && s.engine != null) {
        try { s.engine.a2w$command(action, x, y, z, extras, false); } catch (RuntimeException e) { Log.w(TAG, "onCommand", e); }
      }
    });
  }
  /** suggestDesiredDimensions */
  public static void desiredSizeChanged() {
    MAIN.post(() -> {
      int[] size = desiredSize();
      for (Bound b : new Bound[] {sSystem, sPreview}) if (b != null && b.engine != null) b.engine.a2w$desiredSize(size[0], size[1]);
    });
  }
  /** a touch on a window that shows the wallpaper (window coordinates, at the window's position) */
  static void touch(MotionEvent e, float wx, float wy) {
    Bound s = sSystem;
    if (s == null || s.engine == null || !sShown) return;
    MotionEvent m = MotionEvent.obtain(e);
    m.offsetLocation(wx, wy);
    try { s.engine.a2w$touch(m); } catch (RuntimeException ex) { Log.w(TAG, "onTouchEvent", ex); } finally { m.recycle(); }
  }

  /** an engine's notifyColorsChanged: the live wallpaper's colors go to WallpaperManager's listeners */
  public static void colorsChanged(WallpaperService.Engine engine, WallpaperColors colors) {
    Bound s = sSystem;
    if (s == null || s.engine != engine) return;
    sLiveColors = colors;
    WallpaperManager.a2w$colorsChanged(colors, engine.getWallpaperFlags());
  }
  /** the live wallpaper's colors (null until its engine computed some) */
  public static WallpaperColors liveColors() { return sLiveColors; }

  // ---------------------------------------------------------------- the live wallpaper picker

  public static boolean isRequest(Intent intent) {
    String a = intent.getAction();
    return (WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER.equals(a) || WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER.equals(a))
        && Intents.resolveOne(Intents.ACTIVITIES, intent) == null;
  }

  public static void request(Activity from, Intent intent, int requestCode) {
    ComponentName c = null;
    if (WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER.equals(intent.getAction())) {
      try { c = intent.getParcelableExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT); } catch (RuntimeException e) { c = null; }
    }
    if (c != null && wallpapers().contains(c)) preview(c, from, requestCode);
    else chooser(from, requestCode);
  }

  /** "Live wallpapers": the app's, to preview one */
  static void chooser(final Activity from, final int requestCode) {
    final Context c = new android.view.ContextThemeWrapper(ctx(), Values.frameworkId("style/Theme.Material.Light.Dialog.Alert"));
    final List<ComponentName> list = wallpapers();
    PackageManager pm = c.getPackageManager();
    CharSequence[] labels = new CharSequence[list.size()];
    for (int i = 0; i < labels.length; i++) {
      try {
        labels[i] = pm.getServiceInfo(list.get(i), 0).loadLabel(pm);
      } catch (PackageManager.NameNotFoundException e) {
        labels[i] = list.get(i).getShortClassName();
      }
    }
    AlertDialog.Builder b = new AlertDialog.Builder(c).setTitle("Live wallpapers");
    if (labels.length == 0) {
      b.setMessage("No live wallpapers").setPositiveButton(android.R.string.ok, null)
          .setOnDismissListener(d -> result(from, requestCode, Activity.RESULT_CANCELED)).show();
      return;
    }
    final boolean[] picked = {false};
    b.setItems(labels, (d, which) -> { picked[0] = true; preview(list.get(which), from, requestCode); })
        .setOnDismissListener(d -> { if (!picked[0]) result(from, requestCode, Activity.RESULT_CANCELED); })
        .show();
  }

  private static void result(Activity from, int requestCode, int code) {
    if (from == null || requestCode < 0) return;
    MAIN.post(() -> android.app.ActivityHooks.result(from, requestCode, code, null));
  }

  /** whether a preview is showing */
  public static boolean previewing() { return sPreview != null; }

  /** the wallpaper's preview over the app: its own engine (isPreview), "Set wallpaper", and its settings */
  public static void preview(final ComponentName c, final Activity from, final int requestCode) {
    MAIN.post(() -> {
      closePreviewNow();
      final Bound b = sPreview = new Bound(c, true);
      windowsChanged();   // (the wallpaper behind the app hides under the preview)
      final WallpaperInfo info = info(c);
      bind(b, () -> {
        Context themed = new android.view.ContextThemeWrapper(ctx(), Values.frameworkId("style/Theme.Material"));
        PreviewFrame frame = new PreviewFrame(themed, b, from, requestCode);
        View surface = b.engine.a2w$view();
        frame.addView(surface, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout bar = new LinearLayout(themed);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER);
        bar.setBackgroundColor(0x99000000);
        int pad = (int) (12 * themed.getResources().getDisplayMetrics().density);
        bar.setPadding(pad, pad, pad, pad);
        final ComponentName settings = settingsActivity(info);
        if (settings != null) {
          Button s = new Button(themed);
          s.setText("Settings");
          s.setOnClickListener(v -> {
            try {
              ctx().startActivity(new Intent().setComponent(settings).putExtra(WallpaperService.SERVICE_META_DATA + ".preview", true)
                  .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (RuntimeException e) {
              Log.w(TAG, "Unable to start the wallpaper's settings " + settings.flattenToShortString(), e);
            }
          });
          bar.addView(s);
        }
        Button set = new Button(themed);
        set.setText("Set wallpaper");
        set.setOnClickListener(v -> {
          WallpaperManager.a2w$setLive(c);
          closePreview(b, Activity.RESULT_OK);
        });
        bar.addView(set);
        frame.addView(bar, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));
        b.window = frame;
        Windows.manager().addView(frame, params(b.token, true));
        frame.requestFocus();
        b.engine.a2w$setVisible(true);
      });
    });
  }

  /** the wallpaper's settings activity (its metadata's settingsActivity), or null */
  static ComponentName settingsActivity(WallpaperInfo info) {
    if (info == null || info.getSettingsActivity() == null) return null;
    String name = info.getSettingsActivity();
    return name.indexOf('/') < 0 ? new ComponentName(info.getPackageName(), name) : ComponentName.unflattenFromString(name);
  }

  static void closePreview(Bound b, int code) {
    MAIN.post(() -> {
      if (sPreview != b) return;
      PreviewFrame f = b.window instanceof PreviewFrame ? (PreviewFrame) b.window : null;
      closePreviewNow();
      if (f != null) result(f.from, f.requestCode, code);
    });
  }
  private static void closePreviewNow() {
    Bound p = sPreview;
    if (p == null) return;
    sPreview = null;
    unbind(p);
    windowsChanged();
  }

  /** the preview's window: back cancels it */
  static final class PreviewFrame extends FrameLayout {
    final Bound bound;
    final Activity from;
    final int requestCode;
    PreviewFrame(Context c, Bound b, Activity from, int requestCode) {
      super(c);
      bound = b;
      this.from = from;
      this.requestCode = requestCode;
      setFocusable(true);
      setFocusableInTouchMode(true);
    }
    @Override public boolean dispatchKeyEvent(KeyEvent event) {
      if (event.getKeyCode() == KeyEvent.KEYCODE_BACK) {
        if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) closePreview(bound, Activity.RESULT_CANCELED);
        return true;
      }
      return super.dispatchKeyEvent(event);
    }
  }

  /** the page's start with no launcher activity: the first wallpaper's preview, as the picker would show it */
  public static boolean startWithoutLauncher() {
    List<ComponentName> l = wallpapers();
    if (l.isEmpty()) return false;
    preview(l.get(0), null, -1);
    return true;
  }

  // ---------------------------------------------------------------- the static wallpaper (ImageWallpaper)

  /** the image wallpaper: scaled to fill the screen, the part shown following the offsets */
  static final class StaticWallpaper extends View {
    private Bitmap mBitmap;
    private final Paint mPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    StaticWallpaper(Context c) { super(c); reload(); }
    void reload() {
      Bitmap b = null;
      try {
        Drawable d = WallpaperManager.getInstance(ctx()).getDrawable();
        if (d instanceof BitmapDrawable) b = ((BitmapDrawable) d).getBitmap();
      } catch (RuntimeException e) { /* none */ }
      mBitmap = b;
      invalidate();
    }
    @Override protected void onDraw(Canvas c) {
      Bitmap b = mBitmap;
      int w = getWidth(), h = getHeight();
      if (b == null || b.getWidth() <= 0 || b.getHeight() <= 0) {
        c.drawColor(Color.BLACK);
        return;
      }
      float scale = Math.max((float) w / b.getWidth(), (float) h / b.getHeight());
      float bw = b.getWidth() * scale, bh = b.getHeight() * scale;
      float x = sX >= 0 ? sX : 0.5f, y = sY >= 0 ? sY : 0.5f;
      c.save();
      c.translate((w - bw) * x, (h - bh) * y);
      c.scale(scale, scale);
      c.drawBitmap(b, 0, 0, mPaint);
      c.restore();
    }
  }
}
