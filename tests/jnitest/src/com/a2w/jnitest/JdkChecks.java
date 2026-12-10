package com.a2w.jnitest;

/** JDK classes TeaVM lacks (java.util.logging, java.util.random, java.text.BreakIterator, java.sql, java.beans, builders, zip) and StrictMode. */
final class JdkChecks {
  private JdkChecks() {}

  static void logging(MainActivity t) {
    try {
      StringBuilder b = new StringBuilder();
      java.util.logging.Logger thing = java.util.logging.Logger.getLogger("com.a2w.check.Thing");
      java.util.logging.Logger parent = java.util.logging.Logger.getLogger("com.a2w.check");
      boolean tree = thing.getParent() == parent && parent.getParent() == java.util.logging.Logger.getLogger("")
          && thing.isLoggable(java.util.logging.Level.INFO) && !thing.isLoggable(java.util.logging.Level.FINE)
          && !java.util.logging.Logger.getLogger("org.apache.http").isLoggable(java.util.logging.Level.INFO);
      parent.setLevel(java.util.logging.Level.FINE);
      tree &= thing.isLoggable(java.util.logging.Level.FINE);
      java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
      java.util.logging.StreamHandler h = new java.util.logging.StreamHandler(out, new java.util.logging.Formatter() {
        @Override public String format(java.util.logging.LogRecord r) { return r.getLevel() + ":" + formatMessage(r) + ";"; }
      });
      h.setLevel(java.util.logging.Level.ALL);
      thing.addHandler(h);
      thing.setUseParentHandlers(false);
      thing.log(java.util.logging.Level.WARNING, "{0} + {1}", new Object[] {"one", 2});
      thing.fine("fine");
      thing.finer("dropped");
      h.flush();
      java.io.ByteArrayOutputStream mem = new java.io.ByteArrayOutputStream();
      java.util.logging.StreamHandler target = new java.util.logging.StreamHandler(mem, new java.util.logging.SimpleFormatter());
      java.util.logging.MemoryHandler mh = new java.util.logging.MemoryHandler(target, 2, java.util.logging.Level.SEVERE);
      java.util.logging.Logger anon = java.util.logging.Logger.getAnonymousLogger();
      anon.setUseParentHandlers(false);
      anon.addHandler(mh);
      anon.info("a");
      anon.info("b");
      anon.info("c");
      anon.severe("d");
      target.flush();
      String simple = mem.toString();
      java.util.logging.LogRecord rec = new java.util.logging.LogRecord(java.util.logging.Level.INFO, "x<y");
      String xml = new java.util.logging.XMLFormatter().format(rec);
      boolean ok = tree && out.toString().equals("WARNING:one + 2;FINE:fine;") && !simple.contains("INFO: b")
          && simple.contains("INFO: c") && simple.contains("SEVERE: d") && xml.contains("<message>x&lt;y</message>")
          && java.util.logging.Level.parse("900") == java.util.logging.Level.WARNING;
      java.util.logging.Logger.getLogger("a2w.jnitest").info("java.util.logging reaches logcat");
      b.append(out).append(' ').append(simple.replace('\n', '|'));
      t.check("java.util.logging: logger tree, levels, handlers, formatters, MemoryHandler, logcat handler", ok, b.toString());
    } catch (Throwable e) { t.check("java.util.logging", false, String.valueOf(e)); android.util.Log.e("JNITEST", "logging", e); }
  }

  static void random(MainActivity t) {
    try {
      java.util.random.RandomGenerator g = java.util.random.RandomGeneratorFactory.of("L64X128MixRandom").create(42);
      String l64 = Long.toHexString(g.nextLong()) + " " + Long.toHexString(g.nextLong());
      java.util.random.RandomGenerator d = java.util.random.RandomGeneratorFactory.of("L32X64MixRandom").create(7);
      String l32 = d.nextInt() + " " + d.nextInt();
      java.util.random.RandomGenerator.LeapableGenerator x = (java.util.random.RandomGenerator.LeapableGenerator)
          java.util.random.RandomGeneratorFactory.of("Xoshiro256PlusPlus").create(1);
      x.jump();
      String jumped = Long.toHexString(x.nextLong());
      String l128 = Long.toHexString(java.util.random.RandomGeneratorFactory.of("L128X256MixRandom").create(new byte[] {1, 2, 3}).nextLong());
      java.util.random.RandomGeneratorFactory<java.util.random.RandomGenerator> f = java.util.random.RandomGeneratorFactory.getDefault();
      java.util.random.RandomGenerator.SplittableGenerator s = java.util.random.RandomGenerator.SplittableGenerator.of("L64X256MixRandom");
      long splits = s.splits(5).count();
      double e = java.util.random.RandomGenerator.getDefault().nextExponential();
      boolean ok = l64.equals("b2482ded0ba7ac12 abc6a30a803e9910") && l32.equals("1884260020 -1022124337")
          && jumped.equals("c8eda07c5ac57690") && l128.equals("7f346f81182040a6") && f.name().equals("L32X64MixRandom")
          && f.stateBits() == 96 && f.isSplittable() && !f.isJumpable() && splits == 5 && e >= 0
          && java.util.random.RandomGeneratorFactory.all().count() == 13;
      t.check("java.util.random: LXM, xoroshiro and xoshiro generators (the JDK's sequences), jumps, splits, factories",
          ok, l64 + " " + l32 + " " + jumped + " " + l128 + " " + f.name());
    } catch (Throwable e) { t.check("java.util.random", false, String.valueOf(e)); android.util.Log.e("JNITEST", "random", e); }
  }

  static void classes(MainActivity t) {
    try {
      StringBuilder b = new StringBuilder();
      java.text.BreakIterator wi = java.text.BreakIterator.getWordInstance(java.util.Locale.US);
      wi.setText("Hello, world! How are you?");
      for (int p = wi.first(); p != java.text.BreakIterator.DONE; p = wi.next()) b.append(p).append(',');
      String words = b.toString();
      b.setLength(0);
      java.text.BreakIterator si = java.text.BreakIterator.getSentenceInstance(java.util.Locale.US);
      si.setText("Hello, world! How are you? Fine.");
      for (int p = si.first(); p != java.text.BreakIterator.DONE; p = si.next()) b.append(p).append(',');
      String sentences = b.toString();
      java.sql.Timestamp ts = java.sql.Timestamp.valueOf("2024-02-09 13:05:09.12");
      boolean sql = java.sql.Date.valueOf("2024-02-09").toString().equals("2024-02-09") && java.sql.Time.valueOf("13:05:09").toString().equals("13:05:09")
          && ts.toString().equals("2024-02-09 13:05:09.12") && ts.getNanos() == 120000000;
      StringBuilder events = new StringBuilder();
      java.beans.PropertyChangeSupport pcs = new java.beans.PropertyChangeSupport(t);
      pcs.addPropertyChangeListener(ev -> events.append(ev.getPropertyName()).append('=').append(ev.getNewValue()).append(';'));
      pcs.addPropertyChangeListener("size", ev -> events.append("size!;"));
      pcs.firePropertyChange("size", 1, 2);
      pcs.firePropertyChange("name", "a", "a");
      pcs.fireIndexedPropertyChange("items", 3, "x", "y");
      java.util.Calendar cal = new java.util.Calendar.Builder().setTimeZone(java.util.TimeZone.getTimeZone("UTC"))
          .setCalendarType("iso8601").setWeekDate(2025, 1, 1).build();
      java.util.Locale loc = new java.util.Locale.Builder().setLanguage("SR").setRegion("rs").build();
      boolean ill = false;
      try { new java.util.Locale.Builder().setLanguage("e1"); } catch (java.util.IllformedLocaleException e) { ill = true; }
      byte[] data = "deflate me, deflate me, deflate me again and again".getBytes("UTF-8");
      byte[] packed = readAll(new java.util.zip.DeflaterInputStream(new java.io.ByteArrayInputStream(data)));
      java.io.ByteArrayOutputStream unpacked = new java.io.ByteArrayOutputStream();
      java.util.zip.InflaterOutputStream ios = new java.util.zip.InflaterOutputStream(unpacked);
      ios.write(packed);
      ios.close();
      java.util.zip.CRC32C crc = new java.util.zip.CRC32C();
      crc.update("hello world".getBytes("UTF-8"), 0, 11);
      boolean ok = words.equals("0,5,6,7,12,13,14,17,18,21,22,25,26,") && sentences.equals("0,14,27,32,") && sql
          && events.toString().equals("size=2;size!;items=y;") && cal.getTimeInMillis() == 1736035200000L
          && loc.toString().equals("sr_RS") && ill && java.util.Arrays.equals(unpacked.toByteArray(), data) && packed.length < data.length
          && Long.toHexString(crc.getValue()).equals("c99465aa");
      t.check("JDK: java.text.BreakIterator, java.sql dates, java.beans events, Calendar and Locale builders, zip streams, CRC32C",
          ok, words + " " + sentences + " " + events + " " + cal.getTimeInMillis() + " " + loc + " " + packed.length + " " + Long.toHexString(crc.getValue()));
    } catch (Throwable e) { t.check("JDK classes", false, String.valueOf(e)); android.util.Log.e("JNITEST", "jdk", e); }
  }

  private static byte[] readAll(java.io.InputStream in) throws java.io.IOException {
    java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
    byte[] buf = new byte[64];
    for (int n; (n = in.read(buf)) > 0; ) o.write(buf, 0, n);
    return o.toByteArray();
  }

  static void strictMode(final MainActivity t) {
    try {
      final java.util.List<String> seen = new java.util.ArrayList<>();
      android.os.StrictMode.ThreadPolicy policy = new android.os.StrictMode.ThreadPolicy.Builder()
          .detectCustomSlowCalls().detectDiskWrites().penaltyListener(Runnable::run, v -> seen.add(v.getClass().getSimpleName())).build();
      String mask = policy.toString();
      android.os.StrictMode.setThreadPolicy(policy);
      android.os.StrictMode.noteSlowCall("slow thing");
      java.io.FileOutputStream fo = new java.io.FileOutputStream(new java.io.File(t.getFilesDir(), "strict.txt"));
      fo.write(1);
      fo.close();
      android.os.StrictMode.ThreadPolicy old = android.os.StrictMode.allowThreadDiskWrites();
      final boolean allowed = old.toString().equals(mask) && !android.os.StrictMode.getThreadPolicy().toString().equals(mask);
      android.os.StrictMode.setThreadPolicy(old);
      final android.os.StrictMode.VmPolicy vm = new android.os.StrictMode.VmPolicy.Builder().detectLeakedClosableObjects().penaltyLog().build();
      new android.os.Handler().postDelayed(() -> {
        android.os.StrictMode.setThreadPolicy(android.os.StrictMode.ThreadPolicy.LAX);
        boolean ok = seen.contains("CustomViolation") && seen.contains("DiskWriteViolation") && allowed
            && mask.equals("[StrictMode.ThreadPolicy; mask=9]") && vm.toString().equals("[StrictMode.VmPolicy; mask=" + ((1 << 1) | (1 << 30)) + "]");
        t.check("StrictMode: thread and VM policies, custom slow calls and disk writes reported to the listener after the message",
            ok, mask + " " + seen + " " + vm);
      }, 200);
    } catch (Throwable e) {
      android.os.StrictMode.setThreadPolicy(android.os.StrictMode.ThreadPolicy.LAX);
      t.check("StrictMode", false, String.valueOf(e));
      android.util.Log.e("JNITEST", "strictmode", e);
    }
  }
}
