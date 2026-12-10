package com.a2w.jnitest;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.attribute.FileTime;
import java.security.CodeSigner;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Random;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarInputStream;
import java.util.jar.Manifest;
import java.util.stream.Collectors;
import java.util.zip.Adler32;
import java.util.zip.CRC32;
import java.util.zip.Checksum;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import java.util.zip.Inflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/** java.util.zip and java.util.jar: ZipFile, ZipInputStream, signed and multi-release JarFile and JarInputStream, flushing deflaters. */
final class ZipChecks {
  private ZipChecks() {}

  static final String TITLE = "zip and jar: ZipFile and ZipInputStream (many deflated entries, charsets, duplicates, path validation), signed multi-release JarFile and JarInputStream, file: and jar: URLs, URLClassLoader, sync flush, ZipEntry times, Runtime.Version";

  static void run(final MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean ok = true;
      try { ok &= zipFile(t, b); } catch (Throwable e) { android.util.Log.e("JNITEST", "zip", e); b.append(" zipFile=").append(e); ok = false; }
      try { ok &= crafted(t, b); } catch (Throwable e) { android.util.Log.e("JNITEST", "zip", e); b.append(" crafted=").append(e); ok = false; }
      try { ok &= jars(t, b); } catch (Throwable e) { android.util.Log.e("JNITEST", "zip", e); b.append(" jars=").append(e); ok = false; }
      try { ok &= urls(t, b); } catch (Throwable e) { android.util.Log.e("JNITEST", "zip", e); b.append(" urls=").append(e); ok = false; }
      try { ok &= flushing(b); } catch (Throwable e) { android.util.Log.e("JNITEST", "zip", e); b.append(" flushing=").append(e); ok = false; }
      try { ok &= odds(b); } catch (Throwable e) { android.util.Log.e("JNITEST", "zip", e); b.append(" odds=").append(e); ok = false; }
      final boolean pass = ok;
      new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> t.check(TITLE, pass, b.toString()));
    }).start();
  }

  static byte[] readAll(InputStream in) throws IOException {
    ByteArrayOutputStream o = new ByteArrayOutputStream();
    byte[] buf = new byte[1000];
    for (int n; (n = in.read(buf)) != -1; ) o.write(buf, 0, n);
    in.close();
    return o.toByteArray();
  }

  /** text-like content of varying length: some deflate streams of these need the inflater's extra byte at their end */
  static byte[] content(int i) {
    Random r = new Random(i * 7919L);
    StringBuilder s = new StringBuilder();
    int words = 20 + r.nextInt(400);
    for (int w = 0; w < words; w++) s.append(Integer.toString(r.nextInt(1 << (4 + r.nextInt(20))), 36)).append(r.nextInt(9) == 0 ? '\n' : ' ');
    return s.toString().getBytes(StandardCharsets.UTF_8);
  }

  /** a zip of 120 deflated entries, a stored one, a directory and comments, read back through ZipFile and ZipInputStream */
  static boolean zipFile(MainActivity t, StringBuilder b) throws Exception {
    File f = new File(t.getCacheDir(), "many.zip");
    try (ZipOutputStream z = new ZipOutputStream(new FileOutputStream(f))) {
      z.setComment("archive comment");
      for (int i = 0; i < 120; i++) {
        ZipEntry e = new ZipEntry("text/" + i + ".txt");
        if (i == 3) e.setComment("third");
        z.putNextEntry(e);
        z.write(content(i));
        z.closeEntry();
      }
      byte[] raw = "stored bytes".getBytes(StandardCharsets.UTF_8);
      ZipEntry s = new ZipEntry("stored.bin");
      s.setMethod(ZipEntry.STORED);
      s.setSize(raw.length);
      s.setCompressedSize(raw.length);
      CRC32 crc = new CRC32();
      crc.update(raw);
      s.setCrc(crc.getValue());
      z.putNextEntry(s);
      z.write(raw);
      z.closeEntry();
      z.putNextEntry(new ZipEntry("dir/"));
      z.closeEntry();
    }
    int bad = 0;
    String firstBad = null;
    boolean meta;
    try (ZipFile zf = new ZipFile(f)) {
      for (int i = 0; i < 120; i++) {
        ZipEntry e = zf.getEntry("text/" + i + ".txt");
        byte[] got = readAll(zf.getInputStream(e));
        if (!java.util.Arrays.equals(got, content(i))) {
          bad++;
          if (firstBad == null) firstBad = i + ":" + got.length + "/" + content(i).length;
        }
      }
      ZipEntry s = zf.getEntry("stored.bin");
      ZipEntry d = zf.getEntry("dir");
      List<String> names = new ArrayList<>();
      for (Enumeration<? extends ZipEntry> en = zf.entries(); en.hasMoreElements(); ) names.add(en.nextElement().getName());
      InputStream in = zf.getInputStream(zf.getEntry("text/0.txt"));
      boolean avail = in.available() == content(0).length;
      in.close();
      meta = "archive comment".equals(zf.getComment()) && zf.size() == 122 && zf.stream().count() == 122
          && "third".equals(zf.getEntry("text/3.txt").getComment())
          && s.getMethod() == ZipEntry.STORED && "stored bytes".equals(new String(readAll(zf.getInputStream(s)), StandardCharsets.UTF_8))
          && d != null && "dir/".equals(d.getName()) && d.isDirectory() && names.get(0).equals("text/0.txt") && names.get(121).equals("dir/")
          && zf.getEntry("missing") == null && avail && f.getPath().equals(zf.getName());
    }
    // closed: its methods refuse
    ZipFile closed = new ZipFile(f);
    closed.close();
    boolean refused = false;
    try {
      closed.entries();
    } catch (IllegalStateException e) {
      refused = "zip file closed".equals(e.getMessage());
    }

    // the same bytes as a stream
    int streamed = 0, streamBad = 0;
    try (ZipInputStream zin = new ZipInputStream(new java.io.FileInputStream(f))) {
      for (ZipEntry e; (e = zin.getNextEntry()) != null; ) {
        if (e.getName().startsWith("text/")) {
          int i = Integer.parseInt(e.getName().substring(5, e.getName().indexOf('.')));
          if (!java.util.Arrays.equals(readStream(zin), content(i))) streamBad++;
          if (zin.available() != 0) streamBad++;
        }
        streamed++;
      }
    }
    b.append(" zipFile{bad=").append(bad).append(firstBad == null ? "" : "(" + firstBad + ")").append(" meta=").append(meta)
        .append(" closed=").append(refused).append(" streamed=").append(streamed).append('/').append(streamBad).append('}');
    return bad == 0 && meta && refused && streamed == 122 && streamBad == 0;
  }

  static byte[] readStream(InputStream in) throws IOException {
    ByteArrayOutputStream o = new ByteArrayOutputStream();
    byte[] buf = new byte[777];
    for (int n; (n = in.read(buf)) != -1; ) o.write(buf, 0, n);
    return o.toByteArray();
  }

  // ---- hand-made archives: one stored entry per name, the name's bytes as given

  static void le16(ByteArrayOutputStream o, int v) { o.write(v); o.write(v >> 8); }
  static void le32(ByteArrayOutputStream o, long v) { le16(o, (int) v); le16(o, (int) (v >> 16)); }

  static byte[] storedZip(byte[][] names, byte[] data, int flag) {
    CRC32 crc = new CRC32();
    crc.update(data);
    ByteArrayOutputStream o = new ByteArrayOutputStream();
    int[] offsets = new int[names.length];
    for (int i = 0; i < names.length; i++) {
      offsets[i] = o.size();
      le32(o, 0x04034b50L); le16(o, 10); le16(o, flag); le16(o, 0); le16(o, 0); le16(o, 0x21);
      le32(o, crc.getValue()); le32(o, data.length); le32(o, data.length); le16(o, names[i].length); le16(o, 0);
      o.write(names[i], 0, names[i].length);
      o.write(data, 0, data.length);
    }
    int cen = o.size();
    for (int i = 0; i < names.length; i++) {
      le32(o, 0x02014b50L); le16(o, 20); le16(o, 10); le16(o, flag); le16(o, 0); le16(o, 0); le16(o, 0x21);
      le32(o, crc.getValue()); le32(o, data.length); le32(o, data.length); le16(o, names[i].length); le16(o, 0); le16(o, 0);
      le16(o, 0); le16(o, 0); le32(o, 0); le32(o, offsets[i]);
      o.write(names[i], 0, names[i].length);
    }
    int cenSize = o.size() - cen;
    le32(o, 0x06054b50L); le16(o, 0); le16(o, 0); le16(o, names.length); le16(o, names.length); le32(o, cenSize); le32(o, cen); le16(o, 0);
    return o.toByteArray();
  }

  static File write(MainActivity t, String name, byte[] bytes) throws IOException {
    File f = new File(t.getCacheDir(), name);
    try (OutputStream o = new FileOutputStream(f)) {
      o.write(bytes);
    }
    return f;
  }

  /** charsets, duplicate names, the path validator */
  static boolean crafted(MainActivity t, StringBuilder b) throws Exception {
    byte[] data = "x".getBytes(StandardCharsets.UTF_8);
    byte[] latin = {(byte) 0xe9, '.', 't', 'x', 't'};   // "é.txt" in ISO-8859-1, not UTF-8
    File l1 = write(t, "latin1.zip", storedZip(new byte[][] {latin}, data, 0));
    String zfName, zisName;
    try (ZipFile zf = new ZipFile(l1, StandardCharsets.ISO_8859_1)) {
      zfName = zf.entries().nextElement().getName();
    }
    try (ZipInputStream zin = new ZipInputStream(new ByteArrayInputStream(storedZip(new byte[][] {latin}, data, 0)), StandardCharsets.ISO_8859_1)) {
      zisName = zin.getNextEntry().getName();
    }
    String badName = null;
    try (ZipFile zf = new ZipFile(l1)) {
      badName = "opened";
    } catch (ZipException e) {
      badName = e.getMessage();
    }
    // the UTF-8 flag wins over the charset
    byte[] utf = "é.txt".getBytes(StandardCharsets.UTF_8);
    String flagged;
    try (ZipFile zf = new ZipFile(write(t, "utf8.zip", storedZip(new byte[][] {utf}, data, 0x800)), StandardCharsets.ISO_8859_1)) {
      flagged = zf.entries().nextElement().getName();
    }
    boolean charsets = "é.txt".equals(zfName) && "é.txt".equals(zisName) && "é.txt".equals(flagged)
        && "invalid CEN header (bad entry name)".equals(badName);

    String dup = null;
    try (ZipFile zf = new ZipFile(write(t, "dup.zip", storedZip(new byte[][] {"a".getBytes(), "a".getBytes()}, data, 0)))) {
      dup = "opened";
    } catch (ZipException e) {
      dup = e.getMessage();
    }

    // a validator that refuses "..": both readers ask it about each name
    final List<String> asked = new ArrayList<>();
    dalvik.system.ZipPathValidator.setCallback(new dalvik.system.ZipPathValidator.Callback() {
      @Override public void onZipEntryAccess(String path) throws ZipException {
        asked.add(path);
        if (path.contains("..")) throw new ZipException("Invalid zip entry path: " + path);
      }
    });
    String fileRefused = null, streamRefused = null;
    byte[] evil = storedZip(new byte[][] {"ok.txt".getBytes(), "../evil.txt".getBytes()}, data, 0);
    try {
      try (ZipFile zf = new ZipFile(write(t, "evil.zip", evil))) {
        fileRefused = "opened";
      } catch (ZipException e) {
        fileRefused = e.getMessage();
      }
      try (ZipInputStream zin = new ZipInputStream(new ByteArrayInputStream(evil))) {
        zin.getNextEntry();
        zin.getNextEntry();
        streamRefused = "read";
      } catch (ZipException e) {
        streamRefused = e.getMessage();
      }
    } finally {
      dalvik.system.ZipPathValidator.clearCallback();
    }
    boolean validated = "Invalid zip entry path: ../evil.txt".equals(fileRefused) && "Invalid zip entry path: ../evil.txt".equals(streamRefused)
        && asked.contains("ok.txt");
    b.append(" crafted{charsets=").append(zfName).append('/').append(zisName).append('/').append(flagged).append('/').append(badName)
        .append(" dup=").append(dup).append(" validator=").append(fileRefused).append('/').append(streamRefused).append('}');
    return charsets && "Duplicate entry name: a".equals(dup) && validated;
  }

  static File asset(MainActivity t, String name) throws IOException {
    File f = new File(t.getCacheDir(), name);
    try (InputStream in = t.getAssets().open(name); OutputStream out = new FileOutputStream(f)) {
      byte[] buf = new byte[8192];
      for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
    }
    return f;
  }

  static String cn(Certificate c) {
    return ((X509Certificate) c).getSubjectX500Principal().getName();
  }

  /** a signed multi-release JAR (jarsigner, an EC key) through JarFile and JarInputStream, and a tampered copy */
  static boolean jars(MainActivity t, StringBuilder b) throws Exception {
    File signed = asset(t, "signed.jar"), tampered = asset(t, "tampered.jar");
    boolean signedOk, multi;
    String certs = null;
    try (JarFile jf = new JarFile(signed)) {
      Manifest m = jf.getManifest();
      JarEntry e = jf.getJarEntry("hello.txt");
      boolean before = e.getCertificates() == null;
      String text = new String(readAll(jf.getInputStream(e)), StandardCharsets.UTF_8);
      Certificate[] cs = e.getCertificates();
      CodeSigner[] signers = e.getCodeSigners();
      certs = cs == null ? "null" : cs.length + ":" + cn(cs[0]);
      signedOk = m != null && "true".equals(m.getMainAttributes().getValue("Multi-Release")) && before
          && "hello from the jar\n".equals(text) && cs != null && cs.length == 1 && "CN=a2w other".equals(cn(cs[0]))
          && signers != null && signers.length == 1 && signers[0].getSignerCertPath().getCertificates().size() == 1
          && jf.isMultiRelease() && jf.getVersion().equals(JarFile.baseVersion())
          && "base\n".equals(new String(readAll(jf.getInputStream(jf.getEntry("v.txt"))), StandardCharsets.UTF_8));
    }
    try (JarFile jf = new JarFile(signed, true, ZipFile.OPEN_READ, Runtime.Version.parse("11"))) {
      JarEntry v = jf.getJarEntry("v.txt");
      String text = new String(readAll(jf.getInputStream(v)), StandardCharsets.UTF_8);
      List<String> names = jf.versionedStream().map(ZipEntry::getName).collect(Collectors.toList());
      multi = "v11\n".equals(text) && "v.txt".equals(v.getName()) && "META-INF/versions/11/v.txt".equals(v.getRealName())
          && jf.getVersion().feature() == 11 && names.contains("v.txt") && names.indexOf("v.txt") == names.lastIndexOf("v.txt")
          && !names.contains("META-INF/versions/11/v.txt") && v.getCertificates() != null;
    }
    // changed after signing: its end throws
    String tamper = null;
    try (JarFile jf = new JarFile(tampered)) {
      readAll(jf.getInputStream(jf.getEntry("hello.txt")));
      tamper = "read";
    } catch (SecurityException e) {
      tamper = e.getMessage();
    }
    String unverified;
    try (JarFile jf = new JarFile(tampered, false)) {
      unverified = new String(readAll(jf.getInputStream(jf.getEntry("hello.txt"))), StandardCharsets.UTF_8);
    }
    // the stream: the manifest taken, signature files still returned, entries verified as read
    String streamCerts = null;
    List<String> seen = new ArrayList<>();
    Manifest sm;
    try (JarInputStream jin = new JarInputStream(new java.io.FileInputStream(signed))) {
      sm = jin.getManifest();
      for (JarEntry e; (e = jin.getNextJarEntry()) != null; ) {
        seen.add(e.getName());
        byte[] d = readStream(jin);
        if (e.getName().equals("hello.txt")) {
          Certificate[] cs = e.getCertificates();
          streamCerts = (cs == null ? "null" : cn(cs[0])) + ":" + new String(d, StandardCharsets.UTF_8).trim();
        }
      }
    }
    String streamTamper = null;
    try (JarInputStream jin = new JarInputStream(new java.io.FileInputStream(tampered))) {
      for (JarEntry e; (e = jin.getNextJarEntry()) != null; ) readStream(jin);
      streamTamper = "read";
    } catch (SecurityException e) {
      streamTamper = e.getMessage();
    }
    boolean stream = sm != null && !seen.contains("META-INF/MANIFEST.MF") && seen.contains("META-INF/OTHER.SF") && seen.contains("hello.txt")
        && "CN=a2w other:hello from the jar".equals(streamCerts) && streamTamper != null && streamTamper.contains("has invalid digest for hello.txt");
    b.append(" jars{signed=").append(signedOk).append('/').append(certs).append(" multi=").append(multi).append(" tamper=").append(tamper)
        .append(" unverified=").append(unverified.trim()).append(" stream=").append(stream).append('/').append(streamCerts).append('/').append(streamTamper)
        .append('}');
    return signedOk && multi && tamper != null && tamper.contains("has invalid digest for hello.txt")
        && "changed after signing\n".equals(unverified) && stream;
  }

  /** file: and jar: URLs, and a URLClassLoader over a JAR and a directory */
  static boolean urls(MainActivity t, StringBuilder b) throws Exception {
    File dir = new File(t.getCacheDir(), "urls");
    dir.mkdirs();
    File f = new File(dir, "u.txt");
    try (OutputStream o = new FileOutputStream(f)) {
      o.write("abc".getBytes(StandardCharsets.UTF_8));
    }
    java.net.URL fu = f.toURI().toURL();
    java.net.URLConnection fc = fu.openConnection();
    String text = new String(readAll(fc.getInputStream()), StandardCharsets.UTF_8);
    String listing = new String(readAll(dir.toURI().toURL().openStream()), StandardCharsets.UTF_8);
    boolean files = "abc".equals(text) && fc.getContentLength() == 3 && "text/plain".equals(fc.getContentType()) && listing.contains("u.txt\n")
        && fc.getLastModified() / 1000 == f.lastModified() / 1000;

    File signed = new File(t.getCacheDir(), "signed.jar");
    java.net.URL ju = new java.net.URL("jar:" + signed.toURI().toURL() + "!/hello.txt");
    java.net.JarURLConnection jc = (java.net.JarURLConnection) ju.openConnection();
    String entry = new String(readAll(jc.getInputStream()), StandardCharsets.UTF_8);
    Certificate[] cs = jc.getCertificates();
    boolean jar = "hello from the jar\n".equals(entry) && "hello.txt".equals(jc.getEntryName()) && jc.getJarFileURL().getProtocol().equals("file")
        && "true".equals(jc.getMainAttributes().getValue("Multi-Release")) && jc.getJarEntry().getName().equals("hello.txt")
        && cs != null && cs.length == 1 && jc.getContentLength() == entry.length();
    String missing = null;
    try {
      new java.net.URL("jar:" + signed.toURI().toURL() + "!/nope.txt").openStream();
    } catch (java.io.FileNotFoundException e) {
      missing = e.getMessage();
    }

    java.net.URLClassLoader loader = new java.net.URLClassLoader(new java.net.URL[] {signed.toURI().toURL(), dir.toURI().toURL()}, null);
    java.net.URL hello = loader.getResource("hello.txt");
    java.net.URL u = loader.findResource("u.txt");
    String viaLoader = new String(readAll(loader.getResourceAsStream("hello.txt")), StandardCharsets.UTF_8);
    int found = java.util.Collections.list(loader.findResources("u.txt")).size();
    boolean classes = false;
    try {
      Class.forName("com.example.Nope", false, loader);
    } catch (ClassNotFoundException e) {
      classes = true;
    }
    loader.close();
    boolean loaderOk = hello != null && "jar".equals(hello.getProtocol()) && hello.toString().endsWith("!/hello.txt") && u != null
        && "file".equals(u.getProtocol()) && "hello from the jar\n".equals(viaLoader) && found == 1 && loader.getURLs().length == 2
        && loader.findResource("hello.txt") == null && classes;
    b.append(" urls{files=").append(files).append(" jar=").append(jar).append(" missing=").append(missing).append(" loader=").append(loaderOk)
        .append('/').append(hello).append('}');
    return files && jar && missing != null && missing.startsWith("JAR entry nope.txt not found in ") && loaderOk;
  }

  /** sync flushes: the data so far inflates from what has been written; a plain GZIP stream flushes twice */
  static boolean flushing(StringBuilder b) throws Exception {
    byte[] text = content(5);
    // Deflater with SYNC_FLUSH: everything given comes out, then nothing more
    Deflater d = new Deflater(Deflater.DEFAULT_COMPRESSION, true);
    d.setInput(text);
    byte[] out = new byte[text.length * 2 + 64];
    int n = d.deflate(out, 0, out.length, Deflater.SYNC_FLUSH);
    int again = d.deflate(out, n, out.length - n, Deflater.SYNC_FLUSH);
    Inflater inf = new Inflater(true);
    inf.setInput(out, 0, n);
    byte[] back = new byte[text.length];
    int got = inf.inflate(back);
    boolean deflater = n > 0 && again == 0 && got == text.length && java.util.Arrays.equals(back, text) && !inf.finished();

    ByteArrayOutputStream sink = new ByteArrayOutputStream();
    DeflaterOutputStream dos = new DeflaterOutputStream(sink, true);
    dos.write(text);
    dos.flush();
    Inflater inf2 = new Inflater();
    inf2.setInput(sink.toByteArray());
    byte[] back2 = new byte[text.length];
    int got2 = inf2.inflate(back2);
    boolean syncStream = got2 == text.length && java.util.Arrays.equals(back2, text);

    ByteArrayOutputStream gz = new ByteArrayOutputStream();
    GZIPOutputStream g = new GZIPOutputStream(gz);
    g.write(text);
    g.flush();
    g.flush();
    int afterPlainFlush = gz.size();
    g.close();
    byte[] unzipped = readAll(new GZIPInputStream(new ByteArrayInputStream(gz.toByteArray())));
    ByteArrayOutputStream gz2 = new ByteArrayOutputStream();
    GZIPOutputStream g2 = new GZIPOutputStream(gz2, true);
    g2.write(text);
    g2.flush();
    int afterSyncFlush = gz2.size();
    g2.close();
    boolean gzip = java.util.Arrays.equals(unzipped, text) && afterPlainFlush == 10 && afterSyncFlush > 10
        && java.util.Arrays.equals(readAll(new GZIPInputStream(new ByteArrayInputStream(gz2.toByteArray()))), text);
    b.append(" flushing{deflater=").append(n).append('/').append(again).append('/').append(got).append(" stream=").append(syncStream)
        .append(" gzip=").append(gzip).append('/').append(afterPlainFlush).append('/').append(afterSyncFlush).append('}');
    return deflater && syncStream && gzip;
  }

  /** ZipEntry times, checksums and (in)flaters over ByteBuffers, Runtime.Version */
  static boolean odds(StringBuilder b) throws Exception {
    ZipEntry e = new ZipEntry("t");
    long ms = 1_700_000_000_000L;
    e.setLastModifiedTime(FileTime.fromMillis(ms));
    e.setCreationTime(FileTime.fromMillis(ms - 86_400_000L));
    e.setLastAccessTime(FileTime.fromMillis(ms + 2000));
    byte[] x = e.getExtra();
    boolean times = e.getLastModifiedTime().toMillis() == ms && e.getCreationTime().toMillis() == ms - 86_400_000L
        && e.getLastAccessTime().toMillis() == ms + 2000 && x != null && (x[0] & 0xff) == 0x55 && (x[1] & 0xff) == 0x54
        && new ZipEntry("u").getCreationTime() == null;

    byte[] data = content(9);
    CRC32 c1 = new CRC32();
    c1.update(data);
    CRC32 c2 = new CRC32();
    ByteBuffer direct = ByteBuffer.allocateDirect(data.length);
    direct.put(data).flip();
    c2.update(direct);
    Checksum c3 = new Adler32();
    c3.update(data);
    Adler32 c4 = new Adler32();
    c4.update(ByteBuffer.wrap(data));
    boolean sums = c1.getValue() == c2.getValue() && !direct.hasRemaining() && c3.getValue() == c4.getValue();

    Deflater d = new Deflater();
    d.setInput(ByteBuffer.wrap(data));
    d.finish();
    ByteBuffer comp = ByteBuffer.allocate(data.length + 64);
    while (!d.finished()) d.deflate(comp);
    comp.flip();
    Inflater inf = new Inflater();
    inf.setInput(comp);
    ByteBuffer plain = ByteBuffer.allocate(data.length);
    while (!inf.finished() && plain.hasRemaining()) inf.inflate(plain);
    boolean buffers = plain.position() == data.length && java.util.Arrays.equals(plain.array(), data) && !comp.hasRemaining();

    Runtime.Version v = Runtime.Version.parse("11.0.2-ea+7-opt");
    boolean versions = v.feature() == 11 && v.interim() == 0 && v.update() == 2 && "ea".equals(v.pre().get()) && v.build().get() == 7
        && "opt".equals(v.optional().get()) && "11.0.2-ea+7-opt".equals(v.toString())
        && Runtime.Version.parse("11").compareTo(Runtime.Version.parse("11-ea")) > 0
        && Runtime.Version.parse("9.1").compareTo(Runtime.Version.parse("9.0.5")) > 0 && Runtime.version().feature() >= 8;
    boolean refused = false;
    try {
      Runtime.Version.parse("1.2+");
    } catch (IllegalArgumentException ex) {
      refused = true;
    }
    b.append(" odds{times=").append(times).append(" sums=").append(sums).append(" buffers=").append(buffers).append(" versions=")
        .append(versions).append('/').append(refused).append('}');
    return times && sums && buffers && versions && refused;
  }
}
