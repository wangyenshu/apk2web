package com.a2w.jnitest;

import android.content.om.FabricatedOverlay;
import android.content.om.OverlayInfo;
import android.content.om.OverlayManager;
import android.content.om.OverlayManagerTransaction;
import android.content.res.AssetFileDescriptor;
import android.content.res.Resources;
import android.content.res.loader.AssetsProvider;
import android.content.res.loader.ResourcesLoader;
import android.content.res.loader.ResourcesProvider;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.ParcelFileDescriptor;
import android.util.Log;
import android.util.TypedValue;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.List;

/** Resource loaders (an APK, a table with an AssetsProvider) and the app's own fabricated overlays. */
final class ResLoaderChecks {
  static final String TITLE = "Resource loaders and self-targeting overlays: APKs, tables, assets providers, fabricated overlays";

  static File copyAsset(MainActivity t, String name) throws Exception {
    File f = new File(t.getCacheDir(), name);
    try (InputStream in = t.getAssets().open(name); FileOutputStream out = new FileOutputStream(f)) {
      byte[] buf = new byte[8192];
      for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
    }
    return f;
  }
  static String raw(Resources r) throws Exception {
    try (InputStream in = r.openRawResource(R.raw.loader_raw)) {
      java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
      byte[] buf = new byte[256];
      for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
      return new String(out.toByteArray(), "UTF-8");
    }
  }

  static void run(MainActivity t) {
    StringBuilder b = new StringBuilder();
    Resources r = t.getResources();
    try {
      String appString = r.getString(R.string.loader_probe);
      int appColor = r.getColor(R.color.loader_probe, null);
      String appRaw = raw(r);

      // an APK: its values and files over the app's
      ResourcesLoader apk = new ResourcesLoader();
      apk.addProvider(ResourcesProvider.loadFromApk(ParcelFileDescriptor.open(copyAsset(t, "loader.apk"), ParcelFileDescriptor.MODE_READ_ONLY)));
      r.addLoaders(apk);
      Drawable d = r.getDrawable(R.drawable.loader_image, null);
      TypedValue tv = new TypedValue();
      r.getValue(R.integer.loader_probe, tv, true);
      boolean fromApk = "From the loader".equals(r.getString(R.string.loader_probe)) && r.getColor(R.color.loader_probe, null) == 0xff336699
          && r.getDimension(R.dimen.loader_probe) == 7 * r.getDisplayMetrics().density && r.getInteger(R.integer.loader_probe) == 42
          && r.getBoolean(R.bool.loader_probe) && d instanceof ColorDrawable && ((ColorDrawable) d).getColor() == 0xff0000ff
          && tv.type == TypedValue.TYPE_INT_DEC && tv.data == 42 && "loader raw".equals(raw(r));
      b.append(fromApk ? " apk" : " apk?" + r.getString(R.string.loader_probe) + "|" + Integer.toHexString(r.getColor(R.color.loader_probe, null)) + "|" + raw(r));
      r.removeLoaders(apk);
      boolean removed = appString.equals(r.getString(R.string.loader_probe)) && r.getColor(R.color.loader_probe, null) == appColor
          && "From the app".equals(appString) && "app raw".equals(appRaw) && "app raw".equals(raw(r));
      b.append(removed ? " removed" : " removed?" + r.getString(R.string.loader_probe));

      // a table: its files come from the AssetsProvider
      File rawFile = new File(t.getCacheDir(), "provided.txt");
      try (FileOutputStream out = new FileOutputStream(rawFile)) { out.write("provided raw".getBytes("UTF-8")); }
      AssetsProvider assets = new AssetsProvider() {
        @Override public AssetFileDescriptor loadAssetFd(String path, int accessMode) {
          if (!path.equals("res/raw/loader_raw.txt")) return null;
          try {
            return new AssetFileDescriptor(ParcelFileDescriptor.open(rawFile, ParcelFileDescriptor.MODE_READ_ONLY), 0, AssetFileDescriptor.UNKNOWN_LENGTH);
          } catch (Exception e) { return null; }
        }
      };
      ResourcesLoader table = new ResourcesLoader();
      table.addProvider(ResourcesProvider.loadFromTable(ParcelFileDescriptor.open(copyAsset(t, "loader.arsc"), ParcelFileDescriptor.MODE_READ_ONLY), assets));
      r.addLoaders(table);
      boolean fromTable = "From the loader".equals(r.getString(R.string.loader_probe)) && "provided raw".equals(raw(r));
      r.removeLoaders(table);
      boolean noSplit = false;
      try { ResourcesProvider.loadFromSplit(t, "feature"); } catch (IllegalArgumentException e) { noSplit = true; }
      b.append(fromTable && noSplit ? " table" : " table?" + raw(r) + noSplit);

      // the app's own fabricated overlay, loaded by a loader
      OverlayManager om = t.getSystemService(OverlayManager.class);
      String pkg = t.getPackageName();
      FabricatedOverlay fo = new FabricatedOverlay("probe", pkg);
      fo.setTargetOverlayable("ProbeOverlayable");
      fo.setResourceValue(pkg + ":color/loader_probe", TypedValue.TYPE_INT_COLOR_ARGB8, 0xff445566, null);
      fo.setResourceValue(pkg + ":string/loader_probe", TypedValue.TYPE_STRING, "From the overlay", null);
      OverlayManagerTransaction tx = OverlayManagerTransaction.newInstance();
      tx.registerFabricatedOverlay(fo);
      om.commit(tx);
      List<OverlayInfo> infos = om.getOverlayInfosForTarget(pkg);
      ResourcesLoader ov = new ResourcesLoader();
      ov.addProvider(ResourcesProvider.loadOverlay(infos.get(0)));
      r.addLoaders(ov);
      boolean overlay = infos.size() == 1 && "probe".equals(infos.get(0).getOverlayName()) && pkg.equals(infos.get(0).getTargetPackageName())
          && "ProbeOverlayable".equals(infos.get(0).getTargetOverlayableName()) && infos.get(0).getOverlayIdentifier().equals(fo.getIdentifier())
          && r.getColor(R.color.loader_probe, null) == 0xff445566 && "From the overlay".equals(r.getString(R.string.loader_probe))
          && r.getInteger(R.integer.loader_probe) == 1;
      r.removeLoaders(ov);
      OverlayManagerTransaction un = OverlayManagerTransaction.newInstance();
      un.unregisterFabricatedOverlay(fo.getIdentifier());
      om.commit(un);
      boolean badName = false;
      try {
        FabricatedOverlay bad = new FabricatedOverlay("bad", pkg);
        bad.setTargetOverlayable("ProbeOverlayable");
        bad.setResourceValue(pkg + ":color/no_such_color", TypedValue.TYPE_INT_COLOR_ARGB8, 0, null);
        OverlayManagerTransaction tb = OverlayManagerTransaction.newInstance();
        tb.registerFabricatedOverlay(bad);
        om.commit(tb);
      } catch (RuntimeException e) { badName = true; }
      overlay &= om.getOverlayInfosForTarget(pkg).isEmpty() && badName;
      b.append(overlay ? " overlay" : " overlay?" + infos + "|" + badName);
      t.check(TITLE, fromApk && removed && fromTable && noSplit && overlay, b.toString());
    } catch (Throwable e) {
      Log.e("JNITEST", "resource loaders", e);
      t.check(TITLE, false, b + " " + e);
    }
  }
}
