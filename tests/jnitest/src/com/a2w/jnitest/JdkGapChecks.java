package com.a2w.jnitest;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

/**
 * JDK classes TeaVM lacks or has in part: java.sql's exceptions and DriverManager, javax.xml.datatype, Base64's MIME
 * codec, resource bundles (classes and APK properties), RFC 4647 locale matching, ProcessBuilder, thread groups and
 * states, class loaders' packages, enclosing methods, phantom references.
 */
final class JdkGapChecks {
  private JdkGapChecks() {}

  static void run(final MainActivity t) {
    StringBuilder b = new StringBuilder();
    boolean ok;
    try {
      // java.sql
      java.sql.SQLException e1 = new java.sql.SQLException("one", "42000", 7, new IOException("io"));
      e1.setNextException(new java.sql.SQLException("two"));
      int n = 0;
      for (Throwable x : e1) n++;
      java.sql.BatchUpdateException bu = new java.sql.BatchUpdateException(new int[] {1, 2});
      bu.getUpdateCounts()[0] = 9;
      String noDriver;
      try {
        java.sql.DriverManager.getConnection("jdbc:nothing:x");
        noDriver = "connected";
      } catch (java.sql.SQLException e) {
        noDriver = e.getMessage() + "/" + e.getSQLState();
      }
      boolean sql = n == 3 && e1.getErrorCode() == 7 && "42000".equals(e1.getSQLState()) && bu.getUpdateCounts()[0] == 1
          && "22001".equals(new java.sql.DataTruncation(1, true, false, 5, 3).getSQLState())
          && "No suitable driver found for jdbc:nothing:x/08001".equals(noDriver);
      b.append(" sql=").append(sql).append(sql ? "" : "(" + n + "," + noDriver + ")");

      // javax.xml.datatype: no factory on the platform, as on Android
      String dtf;
      try {
        javax.xml.datatype.DatatypeFactory.newInstance();
        dtf = "made";
      } catch (javax.xml.datatype.DatatypeConfigurationException e) {
        dtf = e.getMessage();
      }
      boolean datatype = dtf != null && dtf.contains("org.apache.xerces.jaxp.datatype.DatatypeFactoryImpl")
          && "{urn:x}local".equals(new javax.xml.namespace.QName("urn:x", "local", "p").toString())
          && "dateTime".equals(javax.xml.datatype.DatatypeConstants.DATETIME.getLocalPart());
      b.append(" datatype=").append(datatype).append(datatype ? "" : "(" + dtf + ")");

      // java.util
      byte[] data = new byte[100];
      for (int i = 0; i < data.length; i++) data[i] = (byte) (i * 7);
      String mime = java.util.Base64.getMimeEncoder().encodeToString(data);
      boolean base64 = mime.length() == 138 && mime.charAt(76) == '\r' && mime.charAt(77) == '\n'
          && Arrays.equals(data, java.util.Base64.getMimeDecoder().decode(mime))
          && "AAcO\nFRw".equals(java.util.Base64.getMimeEncoder(5, new byte[] {'\n'}).withoutPadding().encodeToString(new byte[] {0, 7, 14, 21, 28}));
      b.append(" base64=").append(base64);

      Object fmt = new java.util.IllegalFormatWidthException(4);
      boolean formatExc = fmt instanceof java.util.IllegalFormatException && "4".equals(((Exception) fmt).getMessage())
          && "Format specifier '%q'".equals(new java.util.MissingFormatArgumentException("%q").getMessage());
      File out = new File(t.getFilesDir(), "fmt.txt");
      java.util.Formatter f = new java.util.Formatter(out, "UTF-8");
      f.format("%d-%s", 5, "x");
      f.close();
      String written = new String(readAll(out), "UTF-8");
      boolean formatter = formatExc && "5-x".equals(written);
      b.append(" formatter=").append(formatter).append(formatter ? "" : "(" + formatExc + "," + written + ")");

      ResourceBundle de = ResourceBundle.getBundle("com.a2w.jnitest.Msgs", Locale.GERMAN);
      ResourceBundle props = ResourceBundle.getBundle("com.a2w.jnitest.Props", Locale.GERMAN);
      String missing;
      try {
        ResourceBundle.getBundle("com.a2w.jnitest.NoSuch");
        missing = "found";
      } catch (java.util.MissingResourceException e) {
        missing = e.getMessage();
      }
      boolean bundles = "Hallo".equals(de.getString("hello")) && "base".equals(de.getString("only")) && de.getLocale().equals(Locale.GERMAN)
          && de.keySet().size() == 2 && de.containsKey("only")
          && "Hallo aus einer Properties-Datei".equals(props.getString("greeting")) && "props".equals(props.getString("shared"))
          && "x_en_US".equals(ResourceBundle.Control.getControl(ResourceBundle.Control.FORMAT_PROPERTIES).toBundleName("x", Locale.US))
          && missing.startsWith("Can't find bundle for base name com.a2w.jnitest.NoSuch");
      b.append(" bundles=").append(bundles).append(bundles ? "" : "(" + de.getLocale() + "," + de.keySet() + "," + missing + ")");

      List<Locale.LanguageRange> ranges = Locale.LanguageRange.parse("de-CH, en;q=0.5, *;q=0.1");
      List<String> tags = Arrays.asList("fr-FR", "en-GB", "de-CH-1996", "de");
      boolean matching = "[de-CH-1996, en-GB, fr-FR, de]".equals(Locale.filterTags(ranges, tags).toString())
          && "de".equals(Locale.lookupTag(Locale.LanguageRange.parse("de-AT, fr"), tags))
          && "[iw, he]".equals(rangeNames(Locale.LanguageRange.parse("iw")));
      b.append(" matching=").append(matching);

      List<Integer> nums = new ArrayList<>(Arrays.asList(1, 2, 3, 4, 5, 6, 7, 8));
      long evens = nums.parallelStream().filter(x -> x % 2 == 0).count();
      java.util.Spliterator.OfInt si = java.util.stream.IntStream.range(0, 100).spliterator();
      java.util.Spliterator.OfInt half = si.trySplit();
      boolean streams = evens == 4 && (half == null || half.estimateSize() + si.estimateSize() == 100);
      b.append(" streams=").append(streams);

      // java.lang
      String noRun;
      try {
        new ProcessBuilder("ls", "-l").directory(new File("/sdcard")).start();
        noRun = "ran";
      } catch (IOException e) {
        noRun = e.getMessage();
      }
      ProcessBuilder pb = new ProcessBuilder(Collections.singletonList("sh")).redirectOutput(new File("/tmp/o"));
      boolean process = "Cannot run program \"ls\" (in directory \"/sdcard\"): error=13, Permission denied".equals(noRun)
          && pb.redirectOutput().type() == ProcessBuilder.Redirect.Type.WRITE && pb.redirectInput() == ProcessBuilder.Redirect.PIPE
          && pb.environment() != null && "redirect to write to file \"/tmp/o\"".equals(pb.redirectOutput().toString());
      b.append(" process=").append(process).append(process ? "" : "(" + noRun + ")");

      ThreadGroup group = new ThreadGroup("workers");
      final Object lock = new Object();
      final boolean[] release = {false};
      Thread worker = new Thread(group, new Runnable() {
        public void run() {
          synchronized (lock) {
            while (!release[0]) {
              try { lock.wait(); } catch (InterruptedException e) { return; }
            }
          }
        }
      }, "worker-1");
      Thread.State before = worker.getState();
      worker.start();
      Thread[] listed = new Thread[4];
      int active = group.activeCount(), enumerated = group.enumerate(listed);
      ThreadGroup ofWorker = worker.getThreadGroup();
      synchronized (lock) { release[0] = true; lock.notifyAll(); }
      worker.join(2000);
      Thread.State after = worker.getState();
      boolean threads = before == Thread.State.NEW && after == Thread.State.TERMINATED && ofWorker == group && active == 1
          && enumerated == 1 && listed[0] == worker && group.getParent() != null && "worker-1".equals(worker.getName())
          && group.parentOf(group) && Thread.currentThread().getThreadGroup().parentOf(group);
      b.append(" threads=").append(threads).append(threads ? "" : "(" + before + "," + after + "," + (ofWorker == group) + "," + active + "," + enumerated + ")");

      TestLoader loader = new TestLoader();
      Package p = loader.define("com.a2w.defined", "2.1.0");
      boolean loaders = loader.loaded(MainActivity.class.getName()) == MainActivity.class && loader.loaded("com.a2w.NoSuch") == null
          && p != null && "2.1.0".equals(p.getSpecificationVersion()) && p.isCompatibleWith("2.0") && !p.isCompatibleWith("2.2")
          && loader.pkg("com.a2w.defined") == p && loader.definedTwice("com.a2w.defined");
      b.append(" loaders=").append(loaders);

      class Local {}
      java.lang.reflect.Method enclosing = Local.class.getEnclosingMethod();
      Object ref = new Object();
      java.lang.ref.PhantomReference<Object> phantom = new java.lang.ref.PhantomReference<>(ref, new java.lang.ref.ReferenceQueue<Object>());
      boolean classes = enclosing != null && "run".equals(enclosing.getName()) && Local.class.getEnclosingConstructor() == null
          && phantom.get() == null && !Compiler.compileClass(JdkGapChecks.class)
          && new TestSecurity().depth() == -1
          && "java.lang.annotation.Retention missing element value".equals(new java.lang.annotation.IncompleteAnnotationException(java.lang.annotation.Retention.class, "value").getMessage());
      b.append(" classes=").append(classes).append(classes ? "" : "(" + enclosing + "," + Local.class.getEnclosingConstructor() + "," + phantom.get() + ","
          + new TestSecurity().depth() + "," + new java.lang.annotation.IncompleteAnnotationException(java.lang.annotation.Retention.class, "value").getMessage() + ")");

      final int[] frames = {-1};
      StackWalker.getInstance().forEach(fr -> frames[0]++);
      boolean walker = frames[0] >= -1 && StackWalker.getInstance().walk(s -> s.count()) >= 0;
      b.append(" walker=").append(walker);
      ok = sql && datatype && base64 && formatter && bundles && matching && streams && process && threads && loaders && classes && walker;
    } catch (Throwable e) {
      android.util.Log.e("JNITEST", "jdk", e);
      b.append(" ").append(e);
      ok = false;
    }
    t.check("JDK library gaps: java.sql, datatype, Base64 MIME, bundles, locale matching, processes, thread groups, class loaders", ok, b.toString());
  }

  private static String rangeNames(List<Locale.LanguageRange> l) {
    List<String> out = new ArrayList<>();
    for (Locale.LanguageRange r : l) out.add(r.getRange());
    return out.toString();
  }

  private static byte[] readAll(File f) throws IOException {
    java.io.FileInputStream in = new java.io.FileInputStream(f);
    java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
    byte[] buf = new byte[256];
    for (int k; (k = in.read(buf)) > 0; ) bo.write(buf, 0, k);
    in.close();
    return bo.toByteArray();
  }

  /** a class loader using ClassLoader's protected members */
  static final class TestLoader extends ClassLoader {
    Class<?> loaded(String name) { return findLoadedClass(name); }
    Package define(String name, String version) { return definePackage(name, "Spec", version, "a2w", null, null, null, null); }
    Package pkg(String name) { return getPackage(name); }
    boolean definedTwice(String name) {
      try {
        definePackage(name, null, null, null, null, null, null, null);
        return false;
      } catch (IllegalArgumentException e) {
        return ("Package " + name + " already defined").equals(e.getMessage());
      }
    }
  }

  @SuppressWarnings("deprecation")
  static final class TestSecurity extends SecurityManager {
    int depth() { return classDepth("x") + classLoaderDepth() + 1; }
  }
}
