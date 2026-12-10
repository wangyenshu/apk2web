package a2w.jdk.util.jar;

import a2w.jdk.lang.Runtime$Version;
import a2w.jdk.security.CodeSigner;
import a2w.jdk.security.cert.Certificate;
import a2w.jdk.util.zip.ZipFile;
import android.util.jar.A2wJarVerifier;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.Manifest;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;

/**
 * java.util.jar.JarFile over the runtime's ZipFile: the manifest, multi-release lookups (META-INF/versions/N/ up to
 * the version asked for, when the manifest says Multi-Release: true), and signature verification as Android's
 * StrictJarVerifier does it (android.util.jar.A2wJarVerifier): the signature blocks are checked against their .SF
 * files and those against the manifest when the first entry is read, and each signed entry's data against its digest
 * as it is read, its end throwing SecurityException when they differ. A verified entry's certificates and code
 * signers come from JarEntry.getCertificates and getCodeSigners (a2w.jdk.Compat), as the entry objects are TeaVM's
 * JarEntry. App code's JarFile is this class.
 */
public class JarFile extends ZipFile {
  public static final String MANIFEST_NAME = "META-INF/MANIFEST.MF";
  private static final String VERSIONS = "META-INF/versions/";
  private static final Runtime$Version BASE_VERSION = Runtime$Version.parse("8");
  private static final int BASE_FEATURE = 8;

  private final boolean verify;
  private final int versionFeature;
  private final Runtime$Version version;
  private Manifest manifest;
  private byte[] manifestBytes;
  private boolean manifestRead, verifierRead, multiRelease;
  private A2wJarVerifier verifier;

  public static Runtime$Version baseVersion() { return BASE_VERSION; }
  public static Runtime$Version runtimeVersion() { return Runtime$Version.RUNTIME; }

  public JarFile(String name) throws IOException { this(new File(name), true, ZipFile.OPEN_READ); }
  public JarFile(String name, boolean verify) throws IOException { this(new File(name), verify, ZipFile.OPEN_READ); }
  public JarFile(File file) throws IOException { this(file, true, ZipFile.OPEN_READ); }
  public JarFile(File file, boolean verify) throws IOException { this(file, verify, ZipFile.OPEN_READ); }
  public JarFile(File file, boolean verify, int mode) throws IOException { this(file, verify, mode, BASE_VERSION); }

  public JarFile(File file, boolean verify, int mode, Runtime$Version version) throws IOException {
    super(file, mode);
    if (version == null) throw new NullPointerException("version");
    this.verify = verify;
    int f = version.feature();
    if (version.equals(BASE_VERSION) || f <= BASE_FEATURE) {
      versionFeature = BASE_FEATURE;
      this.version = BASE_VERSION;
    } else if (f > Runtime$Version.RUNTIME.feature()) {
      versionFeature = Runtime$Version.RUNTIME.feature();
      this.version = Runtime$Version.parse(Integer.toString(versionFeature));
    } else {
      versionFeature = f;
      this.version = Runtime$Version.parse(Integer.toString(f));
    }
  }

  /** the entries JarFile hands out: TeaVM's JarEntry, with the name the data comes from and this file's signers */
  static final class Entry extends JarEntry {
    final JarFile jar;
    final String realName;
    Entry(JarFile jar, String name, String realName) {
      super(name);
      this.jar = jar;
      this.realName = realName;
    }
    /** a versioned entry: the base name, the versioned entry's data (TeaVM's copy constructor would copy its name) */
    Entry(JarFile jar, ZipEntry ze, String name, String realName) {
      super(name);
      this.jar = jar;
      this.realName = realName;
      if (ze.getMethod() != -1) setMethod(ze.getMethod());
      if (ze.getCrc() != -1) setCrc(ze.getCrc());
      if (ze.getSize() != -1) setSize(ze.getSize());
      if (ze.getCompressedSize() != -1) setCompressedSize(ze.getCompressedSize());
      if (ze.getTime() != -1) setTime(ze.getTime());
      if (ze.getExtra() != null) setExtra(ze.getExtra());
      if (ze.getComment() != null) setComment(ze.getComment());
    }
    @Override public Attributes getAttributes() throws IOException {
      Manifest m = jar.getManifest();
      return m == null ? null : m.getAttributes(getName());
    }
  }

  @Override protected ZipEntry a2w$newEntry(String name) { return new Entry(this, name, name); }

  private synchronized void readManifest() throws IOException {
    if (manifestRead) return;
    manifestRead = true;
    ZipEntry me = super.getEntry(MANIFEST_NAME);
    if (me == null) {
      // (any case, as the JDK finds it)
      for (ZipEntry e : a2w$entryList()) {
        if (e.getName().equalsIgnoreCase(MANIFEST_NAME)) { me = e; break; }
      }
    }
    if (me == null) return;
    try (InputStream in = super.getInputStream(me)) {
      manifestBytes = readAll(in);
    }
    manifest = new Manifest(new ByteArrayInputStream(manifestBytes));
    String mr = manifest.getMainAttributes().getValue("Multi-Release");
    multiRelease = mr != null && mr.trim().equalsIgnoreCase("true");
  }

  static byte[] readAll(InputStream in) throws IOException {
    java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
    byte[] b = new byte[8192];
    for (int n; (n = in.read(b)) != -1; ) o.write(b, 0, n);
    return o.toByteArray();
  }

  public Manifest getManifest() throws IOException {
    readManifest();
    return manifest;
  }

  public final boolean isMultiRelease() {
    try {
      readManifest();
    } catch (IOException e) {
      return false;
    }
    return multiRelease;
  }

  public final Runtime$Version getVersion() { return isMultiRelease() ? version : BASE_VERSION; }

  /** the versioned entry for a name (META-INF/versions/N/name, N from this file's version down to 9), else the base */
  private ZipEntry versioned(String name) {
    if (versionFeature > BASE_FEATURE && !name.startsWith("META-INF/") && isMultiRelease()) {
      for (int v = versionFeature; v > BASE_FEATURE; v--) {
        String real = VERSIONS + v + "/" + name;
        if (a2w$has(real)) {
          ZipEntry ze = super.getEntry(real);
          return new Entry(this, ze, name, real);
        }
      }
    }
    return null;
  }

  @Override public ZipEntry getEntry(String name) {
    ZipEntry v = versioned(name);
    return v != null ? v : super.getEntry(name);
  }

  public JarEntry getJarEntry(String name) { return (JarEntry) getEntry(name); }

  @SuppressWarnings("unchecked")
  @Override public Enumeration<JarEntry> entries() { return (Enumeration<JarEntry>) (Enumeration<?>) super.entries(); }

  @SuppressWarnings("unchecked")
  @Override public Stream<JarEntry> stream() { return (Stream<JarEntry>) (Stream<?>) a2w$entryList().stream(); }

  /** the entries as this file's version sees them: each name once, from the highest version that has it (stream()
   *  when the file is not multi-release) */
  public Stream<JarEntry> versionedStream() {
    if (!isMultiRelease()) return stream();
    if (versionFeature == BASE_FEATURE) {
      List<JarEntry> l = new ArrayList<>();
      for (ZipEntry e : a2w$entryList()) if (!e.getName().startsWith(VERSIONS)) l.add((JarEntry) e);
      return l.stream();
    }
    Map<String, JarEntry> byName = new LinkedHashMap<>();
    for (ZipEntry e : a2w$entryList()) {
      String n = e.getName();
      if (n.startsWith(VERSIONS)) {
        int slash = n.indexOf('/', VERSIONS.length());
        if (slash < 0 || slash == n.length() - 1) continue;
        int v;
        try {
          v = Integer.parseInt(n.substring(VERSIONS.length(), slash));
        } catch (NumberFormatException x) {
          continue;
        }
        if (v <= BASE_FEATURE || v > versionFeature) continue;
        String base = n.substring(slash + 1);
        if (!byName.containsKey(base)) byName.put(base, (JarEntry) getEntry(base));
      } else if (!byName.containsKey(n)) {
        byName.put(n, (JarEntry) getEntry(n));
      }
    }
    return new ArrayList<>(byName.values()).stream();
  }

  /** the META-INF signature files read and checked, once, before the first entry is read */
  private synchronized A2wJarVerifier verifier() throws IOException {
    if (verifierRead) return verifier;
    verifierRead = true;
    if (!verify) return null;
    readManifest();
    if (manifestBytes == null) return null;
    HashMap<String, byte[]> meta = new HashMap<>();
    for (ZipEntry e : a2w$entryList()) {
      String n = e.getName().toUpperCase(Locale.US);
      if (!n.startsWith("META-INF/") || n.indexOf('/', 9) >= 0) continue;
      if (n.endsWith(".SF") || n.endsWith(".RSA") || n.endsWith(".DSA") || n.endsWith(".EC")) {
        try (InputStream in = super.getInputStream(e)) {
          meta.put(n, readAll(in));
        }
      }
    }
    if (meta.isEmpty()) return null;
    verifier = A2wJarVerifier.of(getName(), manifestBytes, meta);
    if (verifier != null && !verifier.isSigned()) verifier = null;
    return verifier;
  }

  @Override public synchronized InputStream getInputStream(ZipEntry ze) throws IOException {
    String real = ze instanceof Entry ? ((Entry) ze).realName : ze.getName();
    ZipEntry source = real.equals(ze.getName()) ? ze : super.getEntry(real);
    InputStream in = source == null ? null : super.getInputStream(source);
    if (in == null) return null;
    A2wJarVerifier v = verifier();
    if (v == null) return in;
    A2wJarVerifier.Entry digest = v.start(real);
    return digest == null ? in : new Verifying(in, digest);
  }

  /** an entry's data, digested as it is read and checked at its end */
  private static final class Verifying extends FilterInputStream {
    private final A2wJarVerifier.Entry digest;
    private boolean done;
    Verifying(InputStream in, A2wJarVerifier.Entry digest) {
      super(in);
      this.digest = digest;
    }
    @Override public int read() throws IOException {
      int b = in.read();
      if (b == -1) end();
      else digest.write(b);
      return b;
    }
    @Override public int read(byte[] b, int off, int len) throws IOException {
      int n = in.read(b, off, len);
      if (n == -1) end();
      else digest.write(b, off, n);
      return n;
    }
    @Override public long skip(long n) throws IOException {
      byte[] b = new byte[(int) Math.min(8192, Math.max(n, 1))];
      long total = 0;
      while (total < n) {
        int k = read(b, 0, (int) Math.min(b.length, n - total));
        if (k == -1) break;
        total += k;
      }
      return total;
    }
    @Override public boolean markSupported() { return false; }
    private void end() {
      if (done) return;
      done = true;
      digest.end();
    }
  }

  // ---- what a2w.jdk.Compat answers for JarEntry.getCertificates, getCodeSigners and getRealName

  /** (not API) the signer certificates of an entry this runtime made, once its data has been read and verified */
  public static Certificate[] a2w$certificates(JarEntry e) {
    Certificate[][] chains = chains(e);
    if (chains == null) return null;
    List<Certificate> all = new ArrayList<>();
    for (Certificate[] c : chains) Collections.addAll(all, c);
    return all.toArray(new Certificate[0]);
  }

  /** (not API) the code signers (one per signer, its certificate path) of such an entry */
  public static CodeSigner[] a2w$codeSigners(JarEntry e) {
    Certificate[][] chains = chains(e);
    if (chains == null) return null;
    CodeSigner[] r = new CodeSigner[chains.length];
    try {
      a2w.jdk.security.cert.CertificateFactory cf = a2w.jdk.security.cert.CertificateFactory.getInstance("X.509");
      for (int i = 0; i < chains.length; i++) r[i] = new CodeSigner(cf.generateCertPath(java.util.Arrays.asList(chains[i])), null);
    } catch (a2w.jdk.security.cert.CertificateException x) {
      return null;
    }
    return r;
  }

  /** (not API) the name of the archive entry an entry's data comes from */
  public static String a2w$realName(JarEntry e) {
    return e instanceof Entry ? ((Entry) e).realName : e.getName();
  }

  private static Certificate[][] chains(JarEntry e) {
    if (e instanceof Entry) {
      Entry x = (Entry) e;
      A2wJarVerifier v = x.jar.verifier;
      return v == null ? null : v.chains(x.realName);
    }
    if (e instanceof JarInputStream.Entry) return ((JarInputStream.Entry) e).chains();
    return null;
  }
}
