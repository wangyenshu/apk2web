package a2w.jdk.util.jar;

import a2w.jdk.security.cert.Certificate;
import a2w.jdk.util.zip.ZipInputStream;
import android.util.jar.A2wJarVerifier;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Locale;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.Manifest;
import java.util.zip.ZipEntry;

/**
 * java.util.jar.JarInputStream over the runtime's ZipInputStream: the manifest (and a META-INF/ directory entry
 * before it) is read in the constructor and not returned as an entry; with verification, the signature files that
 * follow it are kept as they go by (and still returned, their data read from memory), checked against the manifest
 * when the first other entry comes (android.util.jar.A2wJarVerifier), and each signed entry's data is digested as it
 * is read, its end throwing SecurityException on a mismatch. App code's JarInputStream is this class.
 */
public class JarInputStream extends ZipInputStream {
  private final boolean verify;
  private Manifest man;
  private byte[] manBytes;
  private ZipEntry first;
  private boolean firstPending;
  private final HashMap<String, byte[]> meta = new HashMap<>();
  private A2wJarVerifier verifier;
  private boolean verifierReady;
  private A2wJarVerifier.Entry digest;
  private byte[] replay;
  private int replayPos;

  public JarInputStream(InputStream in) throws IOException { this(in, true); }

  public JarInputStream(InputStream in, boolean verify) throws IOException {
    super(in);
    this.verify = verify;
    ZipEntry e = super.getNextEntry();
    if (e != null && e.getName().equalsIgnoreCase("META-INF/")) e = super.getNextEntry();
    if (e != null && e.getName().equalsIgnoreCase(JarFile.MANIFEST_NAME)) {
      manBytes = readRaw();
      man = new Manifest(new ByteArrayInputStream(manBytes));
      e = super.getNextEntry();
    }
    first = e;
    firstPending = true;
  }

  /** the rest of the current entry's data, read past this class's digesting */
  private byte[] readRaw() throws IOException {
    java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
    byte[] b = new byte[8192];
    for (int n; (n = super.read(b, 0, b.length)) != -1; ) o.write(b, 0, n);
    return o.toByteArray();
  }

  public Manifest getManifest() { return man; }

  private static boolean signatureFile(String name) {
    String n = name.toUpperCase(Locale.US);
    return n.startsWith("META-INF/") && n.indexOf('/', 9) < 0
        && (n.endsWith(".SF") || n.endsWith(".RSA") || n.endsWith(".DSA") || n.endsWith(".EC"));
  }

  @Override public ZipEntry getNextEntry() throws IOException {
    ZipEntry e;
    if (firstPending) {
      firstPending = false;
      e = first;
      first = null;
    } else {
      replay = null;
      if (digest != null) closeEntry();
      e = super.getNextEntry();
    }
    replay = null;
    digest = null;
    if (e == null) return null;
    if (verify && man != null && !verifierReady) {
      if (signatureFile(e.getName())) {
        // kept for the verifier; the app reads it from memory
        replay = readRaw();
        replayPos = 0;
        meta.put(e.getName().toUpperCase(Locale.US), replay);
        return e;
      }
      verifierReady = true;
      if (!meta.isEmpty()) {
        verifier = A2wJarVerifier.of("JarInputStream", manBytes, new HashMap<>(meta));
        if (!verifier.isSigned()) verifier = null;
      }
    }
    if (verifier != null) {
      if (e instanceof Entry) ((Entry) e).verifier = verifier;
      digest = verifier.start(e.getName());
    }
    return e;
  }

  public JarEntry getNextJarEntry() throws IOException { return (JarEntry) getNextEntry(); }

  @Override public int read(byte[] b, int off, int len) throws IOException {
    if (replay != null) {
      java.util.Objects.checkFromIndexSize(off, len, b.length);
      if (replayPos >= replay.length) return -1;
      int n = Math.min(len, replay.length - replayPos);
      System.arraycopy(replay, replayPos, b, off, n);
      replayPos += n;
      return n;
    }
    if (firstPending) return -1;
    int n = super.read(b, off, len);
    if (digest != null) {
      if (n == -1) {
        A2wJarVerifier.Entry d = digest;
        digest = null;
        d.end();
      } else {
        digest.write(b, off, n);
      }
    }
    return n;
  }

  @Override public int available() throws IOException {
    if (replay != null) return replayPos < replay.length ? 1 : 0;
    return firstPending ? 0 : super.available();
  }

  @Override protected ZipEntry createZipEntry(String name) {
    Entry e = new Entry(name);
    if (man != null) e.attributes = man.getAttributes(name);
    return e;
  }

  /** the entries this stream makes: their manifest attributes, and their signers once their data is verified */
  static final class Entry extends JarEntry {
    Attributes attributes;
    A2wJarVerifier verifier;
    Entry(String name) { super(name); }
    @Override public Attributes getAttributes() { return attributes; }
    Certificate[][] chains() { return verifier == null ? null : verifier.chains(getName()); }
  }
}
