package com.a2w.jnitest;

import android.app.WallpaperColors;
import android.app.WallpaperManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

/** WallpaperManager: setting, reading, ids, crops, files, colors and their listeners. */
final class WallpaperChecks {
  private WallpaperChecks() {}

  private static Bitmap solid(int w, int h, int color) {
    Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
    b.eraseColor(color);
    return b;
  }

  static void run(final MainActivity t) {
    try {
      final WallpaperManager wm = WallpaperManager.getInstance(t);
      final StringBuilder b = new StringBuilder();
      wm.clear();
      boolean fresh = wm.getWallpaperId(WallpaperManager.FLAG_SYSTEM) == 0 && wm.peekDrawable() == null && wm.getDrawable() != null
          && wm.isWallpaperSupported() && wm.isSetWallpaperAllowed() && wm.getWallpaperInfo() == null;
      final int[] colorEvents = {0};
      final WallpaperManager.OnColorsChangedListener l = (colors, which) -> { if (colors != null) colorEvents[0]++; };
      wm.addOnColorsChangedListener(l, new android.os.Handler());
      int sys = wm.setBitmap(solid(40, 20, Color.RED), null, true, WallpaperManager.FLAG_SYSTEM);
      Drawable d = wm.peekDrawable();
      Bitmap shown = d instanceof BitmapDrawable ? ((BitmapDrawable) d).getBitmap() : null;
      Drawable lockShown = wm.peekDrawable(WallpaperManager.FLAG_LOCK);
      boolean set = sys > 0 && wm.getWallpaperId(WallpaperManager.FLAG_SYSTEM) == sys && wm.getWallpaperId(WallpaperManager.FLAG_LOCK) == -1
          && shown != null && shown.getWidth() == 40 && shown.getPixel(5, 5) == Color.RED && lockShown != null;
      int lock = wm.setBitmap(solid(30, 30, Color.BLUE), new Rect(0, 0, 10, 10), true, WallpaperManager.FLAG_LOCK);
      Bitmap lockBitmap = ((BitmapDrawable) wm.peekDrawable(WallpaperManager.FLAG_LOCK)).getBitmap();
      boolean badCrop = false;
      try { wm.setBitmap(solid(5, 5, Color.GREEN), new Rect(0, 0, 50, 50), true, WallpaperManager.FLAG_SYSTEM); } catch (IllegalArgumentException e) { badCrop = true; }
      android.os.ParcelFileDescriptor pfd = wm.getWallpaperFile(WallpaperManager.FLAG_SYSTEM);
      Bitmap fromFile = pfd == null ? null : BitmapFactory.decodeStream(new android.os.ParcelFileDescriptor.AutoCloseInputStream(pfd));
      set &= lock > sys && lockBitmap.getWidth() == 10 && lockBitmap.getPixel(1, 1) == Color.BLUE && badCrop && fromFile != null
          && fromFile.getWidth() == 40;
      b.append(fresh && set ? "set " : "set? " + fresh + ' ' + sys + ' ' + lock + ' ' + badCrop + ' ' + (fromFile == null) + ' ');
      // colors (AOSP's quantizer and scoring)
      WallpaperColors colors = wm.getWallpaperColors(WallpaperManager.FLAG_SYSTEM);
      Color primary = colors == null ? null : colors.getPrimaryColor();
      WallpaperColors green = WallpaperColors.fromBitmap(solid(64, 64, Color.GREEN));
      boolean col = primary != null && primary.toArgb() == Color.RED && green.getPrimaryColor().toArgb() == Color.GREEN
          && (green.getColorHints() & WallpaperColors.HINT_SUPPORTS_DARK_TEXT) != 0;
      b.append(col ? "colors " : "colors? " + (primary == null ? "null" : Integer.toHexString(primary.toArgb())) + ' '
          + Integer.toHexString(green.getPrimaryColor().toArgb()) + ' ' + green.getColorHints() + ' ');
      wm.suggestDesiredDimensions(100, 200);
      boolean hints = wm.getDesiredMinimumWidth() == 100 && wm.getDesiredMinimumHeight() == 200;
      wm.clear();
      boolean cleared = wm.peekDrawable() == null && wm.getWallpaperId(WallpaperManager.FLAG_SYSTEM) == 0;
      b.append(hints && cleared ? "clear" : "clear? " + hints + cleared);
      final boolean ok = fresh && set && col && hints && cleared;
      new android.os.Handler().postDelayed(() -> {
        wm.removeOnColorsChangedListener(l);
        t.check("WallpaperManager: system and lock wallpapers, ids, crops, files, colors (AOSP's WallpaperColors), listeners, hints, clear",
            ok && colorEvents[0] > 0, b + " events " + colorEvents[0]);
      }, 400);
    } catch (Throwable e) { t.check("WallpaperManager", false, String.valueOf(e)); android.util.Log.e("JNITEST", "wallpaper", e); }
  }
}
