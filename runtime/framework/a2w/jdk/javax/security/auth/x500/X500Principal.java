package a2w.jdk.javax.security.auth.x500;

import a2w.crypto.X500Name;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;

/** javax.security.auth.x500.X500Principal: an X.500 name, parsed from RFC 1779/2253 strings or DER (a2w.crypto.X500Name). */
public final class X500Principal implements a2w.jdk.security.Principal, java.io.Serializable {
  private static final long serialVersionUID = -500463348111345721L;
  public static final String RFC1779 = "RFC1779";
  public static final String RFC2253 = "RFC2253";
  public static final String CANONICAL = "CANONICAL";

  private final transient X500Name name;
  private transient String canonical;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public X500Principal(a2w.Hidden hidden) { name = new X500Name(new java.util.ArrayList<>()); }
  public X500Principal(String name) { this(name, (Map<String, String>) null); }
  public X500Principal(String name, Map<String, String> keywordMap) {
    if (name == null) throw new NullPointerException("provided null name");
    try {
      this.name = X500Name.parse(name, keywordMap);
    } catch (IOException e) {
      throw new IllegalArgumentException("improperly specified input name: " + name, e);
    }
  }
  public X500Principal(byte[] name) {
    try {
      this.name = X500Name.decode(name);
    } catch (IOException | RuntimeException e) {
      throw new IllegalArgumentException("improperly specified input name", e);
    }
  }
  public X500Principal(InputStream is) {
    try {
      this.name = X500Name.decode(a2w.crypto.jca.X509.readDer(is));
    } catch (IOException | RuntimeException e) {
      throw new IllegalArgumentException("improperly specified input stream", e);
    }
  }
  /** from a name already decoded (runtime use) */
  public X500Principal(X500Name name) { this.name = name; }
  /** the decoded name (runtime use) */
  public X500Name x500Name() { return name; }

  public String getName() { return getName(RFC2253); }
  public String getName(String format) {
    if (format != null) {
      if (format.equalsIgnoreCase(RFC1779)) return name.rfc1779(null);
      if (format.equalsIgnoreCase(RFC2253)) return name.rfc2253(null);
      if (format.equalsIgnoreCase(CANONICAL)) return canonical();
    }
    throw new IllegalArgumentException("invalid format specified");
  }
  public String getName(String format, Map<String, String> oidMap) {
    if (oidMap == null) throw new NullPointerException("oidMap == null");
    if (format != null) {
      if (format.equalsIgnoreCase(RFC1779)) return name.rfc1779(oidMap);
      if (format.equalsIgnoreCase(RFC2253)) return name.rfc2253(oidMap);
    }
    throw new IllegalArgumentException("invalid format specified");
  }
  public byte[] getEncoded() { return name.encode(); }
  private String canonical() {
    if (canonical == null) canonical = name.canonical();
    return canonical;
  }
  public String toString() { return name.toString(); }
  public boolean equals(Object o) {
    if (this == o) return true;
    if (!(o instanceof X500Principal)) return false;
    return canonical().equals(((X500Principal) o).canonical());
  }
  public int hashCode() { return canonical().hashCode(); }
}
