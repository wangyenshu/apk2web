package android.app;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.ParcelFileDescriptor;
import android.util.Log;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;

/**
 * The device's static wallpapers as WallpaperManagerService keeps them for the one user: the system and lock wallpapers
 * an app sets (bitmaps, resources, streams, with their crop), kept as PNG files beside the app's data, their ids, colors
 * (AOSP's WallpaperColors) and change listeners, and the built-in default (a plain dark image the size of the screen).
 * The live wallpaper is one of the app's wallpaper services, set from the live wallpaper preview (a2w.Wallpapers, which
 * shows the wallpaper behind windows that ask for it); setting an image for the system wallpaper replaces it. Offsets,
 * steps, commands and desired sizes go to the live wallpaper's engine.
 */
public class WallpaperManager {
  private static final String TAG = "WallpaperManager";
  public static final java.lang.String ACTION_CHANGE_LIVE_WALLPAPER = "android.service.wallpaper.CHANGE_LIVE_WALLPAPER";
  public static final java.lang.String ACTION_CROP_AND_SET_WALLPAPER = "android.service.wallpaper.CROP_AND_SET_WALLPAPER";
  public static final java.lang.String ACTION_LIVE_WALLPAPER_CHOOSER = "android.service.wallpaper.LIVE_WALLPAPER_CHOOSER";
  public static final java.lang.String COMMAND_DROP = "android.home.drop";
  public static final java.lang.String COMMAND_SECONDARY_TAP = "android.wallpaper.secondaryTap";
  public static final java.lang.String COMMAND_TAP = "android.wallpaper.tap";
  public static final java.lang.String EXTRA_LIVE_WALLPAPER_COMPONENT = "android.service.wallpaper.extra.LIVE_WALLPAPER_COMPONENT";
  public static final int FLAG_LOCK = 2;
  public static final int FLAG_SYSTEM = 1;
  public static final java.lang.String WALLPAPER_PREVIEW_META_DATA = "android.wallpaper.preview";

  private static final int DEFAULT_COLOR = 0xFF263238;
  private static final Object sLock = new Object();
  /** [FLAG_SYSTEM], [FLAG_LOCK]: the set bitmaps (null: none set; the lock screen then shows the system wallpaper) */
  private static final Bitmap[] sWallpapers = new Bitmap[3];
  private static final int[] sIds = new int[3];
  private static final int[] sResources = new int[3];
  private static boolean sLoaded;
  private static int sDesiredWidth, sDesiredHeight;
  private static final Rect sPadding = new Rect();
  private static final ArrayList<Object[]> sColorListeners = new ArrayList<>();
  private static Bitmap sBuiltIn;
  /** the live wallpaper (one of the app's wallpaper services), or null */
  private static ComponentName sLive;

  private final Context mContext;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public WallpaperManager(a2w.Hidden hidden) { mContext = null; }

  /** @hide the service object for a context */
  public WallpaperManager(Context context) { mContext = context; }

  public static WallpaperManager getInstance(Context context) {
    return (WallpaperManager) context.getSystemService(Context.WALLPAPER_SERVICE);
  }

  private Context context() {
    if (mContext != null) return mContext;
    Context c = a2w.ActivityThread.application();
    if (c == null) throw new IllegalStateException("no application");
    return c;
  }

  // ---------------------------------------------------------------- the store

  private File file(int which) {
    File dir = new File(context().getApplicationInfo().dataDir, ".a2w");
    return new File(dir, which == FLAG_LOCK ? "wallpaper_lock.png" : "wallpaper.png");
  }

  private void load() {
    synchronized (sLock) {
      if (sLoaded) return;
      sLoaded = true;
      for (int which : new int[] {FLAG_SYSTEM, FLAG_LOCK}) {
        File f = file(which);
        if (f.exists()) {
          sWallpapers[which] = BitmapFactory.decodeFile(f.getPath());
          if (sWallpapers[which] != null) sIds[which] = (int) (f.lastModified() & 0x3fffffff) | 1;
        }
      }
      String res = a2w.Host.prefsLoad("a2w.wallpaper");
      if (res != null && !res.isEmpty()) {
        try {
          org.json.JSONObject o = new org.json.JSONObject(res);
          sResources[FLAG_SYSTEM] = o.optInt("systemResource", 0);
          sResources[FLAG_LOCK] = o.optInt("lockResource", 0);
          sDesiredWidth = o.optInt("desiredWidth", 0);
          sDesiredHeight = o.optInt("desiredHeight", 0);
          String live = o.optString("live", "");
          sLive = live.isEmpty() ? null : ComponentName.unflattenFromString(live);
        } catch (Exception e) { /* defaults */ }
      }
    }
  }

  private void saveState() {
    try {
      a2w.Host.prefsSave("a2w.wallpaper", new org.json.JSONObject().put("systemResource", sResources[FLAG_SYSTEM])
          .put("lockResource", sResources[FLAG_LOCK]).put("desiredWidth", sDesiredWidth).put("desiredHeight", sDesiredHeight)
          .put("live", sLive == null ? "" : sLive.flattenToString()).toString());
    } catch (Exception e) { /* not kept */ }
  }

  private static int nextId(int old) { return (old + 1) & 0x3fffffff; }

  private Bitmap builtIn() {
    synchronized (sLock) {
      if (sBuiltIn == null) {
        android.util.DisplayMetrics dm = context().getResources().getDisplayMetrics();
        sBuiltIn = Bitmap.createBitmap(Math.max(1, dm.widthPixels), Math.max(1, dm.heightPixels), Bitmap.Config.ARGB_8888);
        sBuiltIn.eraseColor(DEFAULT_COLOR);
      }
      return sBuiltIn;
    }
  }

  /** the bitmap shown for a kind: the lock screen shows the system wallpaper unless it has its own */
  private Bitmap current(int which) {
    load();
    synchronized (sLock) {
      if (which == FLAG_LOCK && sWallpapers[FLAG_LOCK] != null) return sWallpapers[FLAG_LOCK];
      return sWallpapers[FLAG_SYSTEM];
    }
  }

  private static void checkWhich(int which) {
    if (which != FLAG_SYSTEM && which != FLAG_LOCK) throw new IllegalArgumentException("Must request exactly one kind of wallpaper");
  }

  private int store(Bitmap bitmap, Rect crop, int which, int resource) throws IOException {
    if (which == 0) which = FLAG_SYSTEM | FLAG_LOCK;
    if ((which & ~(FLAG_SYSTEM | FLAG_LOCK)) != 0) throw new IllegalArgumentException("Invalid wallpaper type: " + which);
    if (crop != null && !crop.isEmpty()) {
      if (crop.left < 0 || crop.top < 0 || crop.right > bitmap.getWidth() || crop.bottom > bitmap.getHeight()) {
        throw new IllegalArgumentException("visibleCropHint must be within the bitmap");
      }
      bitmap = Bitmap.createBitmap(bitmap, crop.left, crop.top, crop.width(), crop.height());
    } else if (crop != null) {
      throw new IllegalArgumentException("visibleCropHint must be non-empty");
    }
    Bitmap copy = bitmap.copy(Bitmap.Config.ARGB_8888, false);
    load();
    int id = 0;
    synchronized (sLock) {
      for (int w : new int[] {FLAG_SYSTEM, FLAG_LOCK}) {
        if ((which & w) == 0) continue;
        sWallpapers[w] = copy;
        sResources[w] = resource;
        if (w == FLAG_SYSTEM) sLive = null;
        sIds[w] = id = nextId(Math.max(sIds[FLAG_SYSTEM], sIds[FLAG_LOCK]));
        File f = file(w);
        f.getParentFile().mkdirs();
        try (FileOutputStream out = new FileOutputStream(f)) {
          copy.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
      }
      saveState();
    }
    changed(which);
    return id;
  }

  private void changed(int which) {
    a2w.Wallpapers.wallpaperChanged();
    // the platform's broadcast, and the colors' listeners
    try { context().sendBroadcast(new Intent(Intent.ACTION_WALLPAPER_CHANGED)); } catch (RuntimeException e) { /* no receivers */ }
    ArrayList<Object[]> l;
    synchronized (sColorListeners) { l = new ArrayList<>(sColorListeners); }
    if (l.isEmpty()) return;
    for (int w : new int[] {FLAG_SYSTEM, FLAG_LOCK}) {
      if ((which & w) == 0) continue;
      final WallpaperColors colors = getWallpaperColors(w);
      final int kind = w;
      for (Object[] o : l) {
        OnColorsChangedListener listener = (OnColorsChangedListener) o[0];
        Handler h = (Handler) o[1];
        h.post(() -> listener.onColorsChanged(colors, kind));
      }
    }
  }

  // ---------------------------------------------------------------- reading

  public boolean isWallpaperSupported() { return true; }

  public boolean isSetWallpaperAllowed() { return true; }

  public Drawable getDrawable() { return getDrawable(FLAG_SYSTEM); }

  public Drawable getDrawable(int which) {
    checkWhich(which);
    Bitmap b = current(which);
    return new BitmapDrawable(context().getResources(), b != null ? b : builtIn());
  }

  public Drawable peekDrawable() { return peekDrawable(FLAG_SYSTEM); }

  public Drawable peekDrawable(int which) {
    checkWhich(which);
    Bitmap b = current(which);
    return b == null ? null : new BitmapDrawable(context().getResources(), b);
  }

  public Drawable getFastDrawable() { return getDrawable(); }
  public Drawable getFastDrawable(int which) { return getDrawable(which); }
  public Drawable peekFastDrawable() { return peekDrawable(); }
  public Drawable peekFastDrawable(int which) { return peekDrawable(which); }

  public Drawable getBuiltInDrawable() { return getBuiltInDrawable(FLAG_SYSTEM); }

  public Drawable getBuiltInDrawable(int which) {
    checkWhich(which);
    return new BitmapDrawable(context().getResources(), builtIn());
  }

  public Drawable getBuiltInDrawable(int outWidth, int outHeight, boolean scaleToFit, float horizontalAlignment, float verticalAlignment) {
    return getBuiltInDrawable(outWidth, outHeight, scaleToFit, horizontalAlignment, verticalAlignment, FLAG_SYSTEM);
  }

  public Drawable getBuiltInDrawable(int outWidth, int outHeight, boolean scaleToFit, float horizontalAlignment, float verticalAlignment,
      int which) {
    checkWhich(which);
    if (outWidth <= 0 || outHeight <= 0) return getBuiltInDrawable(which);
    Bitmap src = builtIn();
    Bitmap out = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(out);
    float scale = scaleToFit ? Math.max(outWidth / (float) src.getWidth(), outHeight / (float) src.getHeight()) : 1f;
    float w = src.getWidth() * scale, h = src.getHeight() * scale;
    float left = (outWidth - w) * Math.max(0f, Math.min(1f, horizontalAlignment));
    float top = (outHeight - h) * Math.max(0f, Math.min(1f, verticalAlignment));
    c.drawBitmap(src, null, new android.graphics.RectF(left, top, left + w, top + h), new Paint(Paint.FILTER_BITMAP_FLAG));
    return new BitmapDrawable(context().getResources(), out);
  }

  public int getWallpaperId(int which) {
    checkWhich(which);
    load();
    synchronized (sLock) {
      if (which == FLAG_LOCK && sWallpapers[FLAG_LOCK] == null) return -1;   // the lock screen shows the system wallpaper
      if (which == FLAG_SYSTEM && sLive != null) return sIds[FLAG_SYSTEM];   // the live wallpaper's
      return sWallpapers[which] == null ? 0 : sIds[which];
    }
  }

  /** the live wallpaper's info (null for an image) */
  public WallpaperInfo getWallpaperInfo() { return getWallpaperInfo(FLAG_SYSTEM); }
  public WallpaperInfo getWallpaperInfo(int which) {
    checkWhich(which);
    load();
    ComponentName live;
    synchronized (sLock) {
      if (which == FLAG_LOCK && sWallpapers[FLAG_LOCK] != null) return null;   // (the lock screen's own image)
      live = sLive;
    }
    return a2w.Wallpapers.info(live);
  }

  /** @hide the live wallpaper's component, or null */
  public static ComponentName a2w$live() {
    WallpaperManager wm = a2w.ActivityThread.application() != null ? new WallpaperManager(a2w.ActivityThread.application()) : null;
    if (wm != null) wm.load();
    synchronized (sLock) { return sLive; }
  }

  /** @hide the live wallpaper preview's "Set wallpaper" (WallpaperManagerService.setWallpaperComponent) */
  public static void a2w$setLive(ComponentName c) {
    WallpaperManager wm = new WallpaperManager(a2w.ActivityThread.application());
    wm.load();
    synchronized (sLock) {
      sLive = c;
      sIds[FLAG_SYSTEM] = nextId(Math.max(sIds[FLAG_SYSTEM], sIds[FLAG_LOCK]));
      wm.saveState();
    }
    wm.changed(FLAG_SYSTEM | (sWallpapers[FLAG_LOCK] == null ? FLAG_LOCK : 0));
  }

  /** @hide the live wallpaper's engine computed new colors */
  public static void a2w$colorsChanged(WallpaperColors colors, int which) {
    ArrayList<Object[]> l;
    synchronized (sColorListeners) { l = new ArrayList<>(sColorListeners); }
    for (int w : new int[] {FLAG_SYSTEM, FLAG_LOCK}) {
      if ((which & w) == 0) continue;
      final int kind = w;
      for (Object[] o : l) {
        OnColorsChangedListener listener = (OnColorsChangedListener) o[0];
        ((Handler) o[1]).post(() -> listener.onColorsChanged(colors, kind));
      }
    }
  }

  public ParcelFileDescriptor getWallpaperFile(int which) {
    checkWhich(which);
    load();
    File f = file(which);
    synchronized (sLock) {
      if (sWallpapers[which] == null || !f.exists()) return null;
    }
    try {
      return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    } catch (IOException e) {
      return null;
    }
  }

  public boolean hasResourceWallpaper(int resid) {
    load();
    synchronized (sLock) { return sWallpapers[FLAG_SYSTEM] != null && sResources[FLAG_SYSTEM] == resid; }
  }

  public WallpaperColors getWallpaperColors(int which) {
    checkWhich(which);
    if (getWallpaperInfo(which) != null) return a2w.Wallpapers.liveColors();   // (the engine's, once it computed them)
    Bitmap b = current(which);
    return WallpaperColors.fromBitmap(b != null ? b : builtIn());
  }

  public void addOnColorsChangedListener(OnColorsChangedListener listener, Handler handler) {
    synchronized (sColorListeners) {
      sColorListeners.add(new Object[] {listener, handler != null ? handler : new Handler(context().getMainLooper())});
    }
  }

  public void removeOnColorsChangedListener(OnColorsChangedListener callback) {
    synchronized (sColorListeners) { sColorListeners.removeIf(o -> o[0] == callback); }
  }

  public void forgetLoadedWallpaper() { }

  // ---------------------------------------------------------------- setting

  public void setBitmap(Bitmap bitmap) throws IOException { setBitmap(bitmap, null, true); }

  public int setBitmap(Bitmap fullImage, Rect visibleCropHint, boolean allowBackup) throws IOException {
    return setBitmap(fullImage, visibleCropHint, allowBackup, FLAG_SYSTEM | FLAG_LOCK);
  }

  public int setBitmap(Bitmap fullImage, Rect visibleCropHint, boolean allowBackup, int which) throws IOException {
    if (fullImage == null) {
      clear(which);
      return 0;
    }
    return store(fullImage, visibleCropHint, which, 0);
  }

  public void setResource(int resid) throws IOException { setResource(resid, FLAG_SYSTEM | FLAG_LOCK); }

  public int setResource(int resid, int which) throws IOException {
    Bitmap b = BitmapFactory.decodeResource(context().getResources(), resid);
    if (b == null) throw new IOException("Unable to decode the resource " + resid);
    return store(b, null, which, resid);
  }

  public void setStream(InputStream bitmapData) throws IOException { setStream(bitmapData, null, true); }

  public int setStream(InputStream bitmapData, Rect visibleCropHint, boolean allowBackup) throws IOException {
    return setStream(bitmapData, visibleCropHint, allowBackup, FLAG_SYSTEM | FLAG_LOCK);
  }

  public int setStream(InputStream bitmapData, Rect visibleCropHint, boolean allowBackup, int which) throws IOException {
    Bitmap b = BitmapFactory.decodeStream(bitmapData);
    if (b == null) throw new IOException("Unable to decode the stream");
    return store(b, visibleCropHint, which, 0);
  }

  public void clear() throws IOException { clear(FLAG_SYSTEM | FLAG_LOCK); }

  public void clear(int which) throws IOException {
    load();
    synchronized (sLock) {
      for (int w : new int[] {FLAG_SYSTEM, FLAG_LOCK}) {
        if ((which & w) == 0) continue;
        sWallpapers[w] = null;
        sResources[w] = 0;
        if (w == FLAG_SYSTEM) sLive = null;
        sIds[w] = nextId(Math.max(sIds[FLAG_SYSTEM], sIds[FLAG_LOCK]));
        file(w).delete();
      }
      saveState();
    }
    changed(which);
  }

  @Deprecated
  public void clearWallpaper() {
    try { clear(FLAG_SYSTEM | FLAG_LOCK); } catch (IOException e) { Log.w(TAG, "clear", e); }
  }

  // ---------------------------------------------------------------- hints and the live wallpaper's calls

  /** the size the wallpaper should have (0: none suggested, the display's then) */
  public int getDesiredMinimumWidth() { load(); return sDesiredWidth; }

  public int getDesiredMinimumHeight() { load(); return sDesiredHeight; }

  public void suggestDesiredDimensions(int minimumWidth, int minimumHeight) {
    load();
    synchronized (sLock) {
      sDesiredWidth = minimumWidth;
      sDesiredHeight = minimumHeight;
      saveState();
    }
    a2w.Wallpapers.desiredSizeChanged();
  }

  public void setDisplayPadding(Rect padding) {
    if (padding.left < 0 || padding.top < 0 || padding.right < 0 || padding.bottom < 0) {
      throw new IllegalArgumentException("padding must be positive: " + padding);
    }
    synchronized (sLock) { sPadding.set(padding); }
  }

  /** where the wallpaper is scrolled to (0 to 1 each way), for the live wallpaper's engine and the image's panning */
  public void setWallpaperOffsets(IBinder windowToken, float xOffset, float yOffset) { a2w.Wallpapers.offsets(xOffset, yOffset); }

  public void setWallpaperOffsetSteps(float xStep, float yStep) { a2w.Wallpapers.offsetSteps(xStep, yStep); }

  /** the window's offsets go: the wallpaper is centered again */
  public void clearWallpaperOffsets(IBinder windowToken) { a2w.Wallpapers.offsets(-1, -1); }

  public void sendWallpaperCommand(IBinder windowToken, String action, int x, int y, int z, Bundle extras) {
    a2w.Wallpapers.command(action, x, y, z, extras);
  }

  public Intent getCropAndSetWallpaperIntent(Uri imageUri) {
    if (imageUri == null) throw new IllegalArgumentException("Image URI must not be null");
    if (!android.content.ContentResolver.SCHEME_CONTENT.equals(imageUri.getScheme())) {
      throw new IllegalArgumentException("Image URI must be of the " + android.content.ContentResolver.SCHEME_CONTENT + " scheme type");
    }
    Intent cropAndSet = new Intent(ACTION_CROP_AND_SET_WALLPAPER, imageUri);
    cropAndSet.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
    cropAndSet.setComponent(new ComponentName("com.android.wallpapercropper", "com.android.wallpapercropper.WallpaperCropActivity"));
    return cropAndSet;
  }

  public interface OnColorsChangedListener {
    void onColorsChanged(android.app.WallpaperColors colors, int which);
  }
}
