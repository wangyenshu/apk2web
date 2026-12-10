package android.util.jar;

import a2w.jdk.security.cert.Certificate;
import java.io.IOException;
import java.io.OutputStream;
import java.util.HashMap;

/**
 * (not API) The JAR signature verification JarFile and JarInputStream (a2w.jdk.util.jar) do: StrictJarVerifier over
 * the manifest and the META-INF signature files, reached from outside this package. Entries the manifest names are
 * digested as they are read; one whose digest does not match throws SecurityException at its end.
 */
public final class A2wJarVerifier {
  private final StrictJarVerifier verifier;
  private final boolean signed;

  /**
   * @param metaEntries the META-INF entries (MANIFEST.MF and the signature files and blocks) by upper-case name
   * @return null when the JAR has no manifest
   */
  public static A2wJarVerifier of(String jarName, byte[] manifest, HashMap<String, byte[]> metaEntries) throws IOException {
    if (manifest == null) return null;
    StrictJarManifest m = new StrictJarManifest(manifest, true);
    metaEntries.put("META-INF/MANIFEST.MF", manifest);
    StrictJarVerifier v = new StrictJarVerifier(jarName, m, metaEntries, false);
    return new A2wJarVerifier(v);
  }

  private A2wJarVerifier(StrictJarVerifier v) {
    verifier = v;
    v.readCertificates();
    signed = v.isSignedJar();
  }

  public boolean isSigned() { return signed; }

  /** a digest of the entry's data to check at its end (write the data, then call end), or null for an unsigned one */
  public Entry start(String name) {
    if (!signed) return null;
    StrictJarVerifier.VerifierEntry e = verifier.initEntry(name);
    return e == null ? null : new Entry(e);
  }

  /** the certificate chains of the entry's signers once its data has been read and verified, else null */
  public Certificate[][] chains(String name) { return verifier.getCertificateChains(name); }

  public static final class Entry extends OutputStream {
    private final StrictJarVerifier.VerifierEntry e;
    Entry(StrictJarVerifier.VerifierEntry e) { this.e = e; }
    @Override public void write(int b) { e.write(b); }
    @Override public void write(byte[] b, int off, int len) { e.write(b, off, len); }
    /** throws SecurityException when the data's digest is not the manifest's */
    public void end() { e.verify(); }
  }
}
