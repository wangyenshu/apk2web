package a2w.jdk.security;

/** java.security.CodeSource: as on Android (no SecurityManager), it records nothing and implies every code source. */
public class CodeSource implements java.io.Serializable {
  private static final long serialVersionUID = 4977541819976013951L;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public CodeSource(a2w.Hidden hidden) { }
  public CodeSource(java.net.URL url, a2w.jdk.security.cert.Certificate[] certs) { }
  public CodeSource(java.net.URL url, CodeSigner[] signers) { }
  public final java.net.URL getLocation() { return null; }
  public final a2w.jdk.security.cert.Certificate[] getCertificates() { return null; }
  public final CodeSigner[] getCodeSigners() { return null; }
  public boolean implies(CodeSource codesource) { return true; }
}
