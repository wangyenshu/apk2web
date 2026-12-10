package com.a2w.jnitest;

import dalvik.system.ApplicationRuntime;
import dalvik.system.DelegateLastClassLoader;
import dalvik.system.DexFile;
import dalvik.system.InMemoryDexClassLoader;
import dalvik.system.PathClassLoader;
import java.awt.font.NumericShaper;
import java.io.InputStream;
import java.net.URL;
import java.nio.ByteBuffer;
import java.util.EnumSet;

/** java.awt.font.NumericShaper (single and contextual shaping), dex class loaders and the APK's Java resources as URLs. */
final class LoaderShaperChecks {
  private LoaderShaperChecks() {}

  static String shape(NumericShaper s, String text) {
    char[] c = text.toCharArray();
    s.shape(c, 0, c.length);
    return new String(c);
  }
  static String read(URL u) throws Exception {
    try (InputStream in = u.openStream()) {
      java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
      byte[] buf = new byte[256];
      for (int n; (n = in.read(buf)) > 0; ) o.write(buf, 0, n);
      return o.toString("UTF-8");
    }
  }

  static void run(MainActivity t) {
    StringBuilder b = new StringBuilder();
    boolean ok;
    try {
      // ---- NumericShaper
      NumericShaper ar = NumericShaper.getShaper(NumericShaper.ARABIC);
      NumericShaper ctx = NumericShaper.getContextualShaper(NumericShaper.ARABIC | NumericShaper.THAI);
      String single = shape(ar, "abc 123");
      String contextual = shape(ctx, "1 ا 2 ก 3 a 4");
      String dflt = shape(NumericShaper.getContextualShaper(NumericShaper.ARABIC, NumericShaper.ARABIC), "7");
      String ethiopic = shape(NumericShaper.getShaper(NumericShaper.Range.ETHIOPIC), "0129");
      String eastern = shape(NumericShaper.getContextualShaper(EnumSet.of(NumericShaper.Range.ARABIC, NumericShaper.Range.EASTERN_ARABIC)), "ب 5");
      char[] ctxArg = "9".toCharArray();
      ctx.shape(ctxArg, 0, 1, NumericShaper.THAI);
      boolean bad = false;
      try { NumericShaper.getShaper(NumericShaper.ARABIC | NumericShaper.THAI); } catch (IllegalArgumentException e) { bad = true; }
      boolean shaper = "abc ١٢٣".equals(single) && "1 ا ٢ ก ๓ a 4".equals(contextual)
          && "٧".equals(dflt) && "0፩፪፱".equals(ethiopic) && "ب ۵".equals(eastern) && "๙".equals(new String(ctxArg))
          && bad && ctx.isContextual() && !ar.isContextual() && ctx.getRanges() == (NumericShaper.ARABIC | NumericShaper.THAI)
          && ctx.getRangeSet().contains(NumericShaper.Range.THAI) && ctx.equals(NumericShaper.getContextualShaper(NumericShaper.ARABIC | NumericShaper.THAI))
          && ctx.hashCode() == NumericShaper.getContextualShaper(NumericShaper.ARABIC | NumericShaper.THAI).hashCode() && !ctx.equals(ar);
      b.append(shaper ? " shaper" : " shaper?" + single + "|" + contextual + "|" + dflt + "|" + ethiopic + "|" + eastern + "|" + new String(ctxArg) + bad);

      // ---- class loaders: the app's classes, delegate-last, in memory
      String res = "com/a2w/jnitest/Props.properties";
      DelegateLastClassLoader dl = new DelegateLastClassLoader(t.getPackageCodePath(), t.getClassLoader());
      PathClassLoader pl = new PathClassLoader(t.getPackageCodePath(), t.getClassLoader());
      InMemoryDexClassLoader mem = new InMemoryDexClassLoader(new ByteBuffer[] {ByteBuffer.allocate(4)}, null, t.getClassLoader());
      boolean loaders = dl.loadClass(MainActivity.class.getName()) == MainActivity.class && pl.loadClass(MainActivity.class.getName()) == MainActivity.class
          && mem.loadClass(MainActivity.class.getName()) == MainActivity.class;
      b.append(loaders ? " loaders" : " loaders?");

      // ---- the APK's Java resources as URLs
      URL viaApp = t.getClassLoader().getResource(res), viaDl = dl.getResource(res), viaClass = MainActivity.class.getResource("Props.properties");
      boolean urls = viaApp != null && viaDl != null && viaClass != null && read(viaApp).contains("greeting") && read(viaDl).equals(read(viaApp))
          && read(viaClass).equals(read(viaApp)) && dl.getResource("no/such.txt") == null && java.util.Collections.list(pl.getResources(res)).size() >= 1;
      b.append(urls ? " urls" : " urls?" + viaApp + " " + viaDl + " " + viaClass);

      // ---- the base APK's code: translated ahead of time
      DexFile.OptimizationInfo oi = ApplicationRuntime.getBaseApkOptimizationInfo();
      boolean opt = oi != null && oi.isVerified() && oi.isOptimized() && oi.isFullyCompiled();
      b.append(opt ? " optimization" : " optimization?");
      ok = shaper && loaders && urls && opt;
    } catch (Throwable e) {
      android.util.Log.e("JNITEST", "loaders", e);
      b.append(' ').append(e);
      ok = false;
    }
    t.check("NumericShaper, dex class loaders, the APK's Java resources as URLs, optimization info", ok, b.toString());
  }
}
