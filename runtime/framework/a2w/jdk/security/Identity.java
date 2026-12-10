package a2w.jdk.security;

import java.util.ArrayList;
import java.util.Arrays;

/** java.security.Identity (deprecated since Java 1.2): a name, a public key, certificates and a scope. */
@Deprecated
public abstract class Identity implements Principal, java.io.Serializable {
  private static final long serialVersionUID = 3609922007826600659L;
  private String name;
  private PublicKey publicKey;
  String info = "No further information available.";
  IdentityScope scope;
  ArrayList<Certificate> certificates;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public Identity(a2w.Hidden hidden) { this("restoring..."); }
  protected Identity() { this("restoring..."); }
  public Identity(String name, IdentityScope scope) throws KeyManagementException {
    this(name);
    if (scope != null) scope.addIdentity(this);
    this.scope = scope;
  }
  public Identity(String name) { this.name = name; }

  public final String getName() { return name; }
  public final IdentityScope getScope() { return scope; }
  public PublicKey getPublicKey() { return publicKey; }

  public void setPublicKey(PublicKey key) throws KeyManagementException {
    if (scope != null && key != null) {
      Identity id = scope.getIdentity(key);
      if (id != null && id != this) throw new KeyManagementException("key already used in scope");
    }
    publicKey = key;
    certificates = new ArrayList<>();
  }

  public void setInfo(String info) { this.info = info; }
  public String getInfo() { return info; }

  public void addCertificate(Certificate certificate) throws KeyManagementException {
    if (certificates == null) certificates = new ArrayList<>();
    if (publicKey != null) {
      if (!keyEquals(publicKey, certificate.getPublicKey())) throw new KeyManagementException("public key different from cert public key");
    } else {
      publicKey = certificate.getPublicKey();
    }
    certificates.add(certificate);
  }

  private static boolean keyEquals(PublicKey a, PublicKey b) {
    String fa = a.getFormat(), fb = b.getFormat();
    if (fa == null ^ fb == null) return false;
    if (fa != null && !fa.equalsIgnoreCase(fb)) return false;
    return Arrays.equals(a.getEncoded(), b.getEncoded());
  }

  public void removeCertificate(Certificate certificate) throws KeyManagementException {
    if (certificates != null) certificates.remove(certificate);
  }

  public Certificate[] certificates() {
    if (certificates == null) return new Certificate[0];
    return certificates.toArray(new Certificate[0]);
  }

  public final boolean equals(Object identity) {
    if (identity == this) return true;
    if (!(identity instanceof Identity)) return false;
    Identity i = (Identity) identity;
    return fullName().equals(i.fullName()) || identityEquals(i);
  }

  protected boolean identityEquals(Identity identity) {
    if (!name.equalsIgnoreCase(identity.name)) return false;
    if (publicKey == null ^ identity.publicKey == null) return false;
    return publicKey == null || identity.publicKey == null || publicKey.equals(identity.publicKey);
  }

  String fullName() {
    String n = name;
    if (scope != null) n += "." + scope.getName();
    return n;
  }

  public String toString() {
    String s = name;
    if (scope != null) s += "[" + scope.getName() + "]";
    return s;
  }

  public String toString(boolean detailed) {
    String out = toString();
    if (!detailed) return out;
    out += "\n" + (publicKey != null ? "\tpublic key initialized" : "\tno public key");
    out += "\n" + printCertificates();
    out += info != null ? "\n\t" + info : "\n\tno additional information available.";
    return out;
  }

  private String printCertificates() {
    if (certificates == null) return "\tno certificates";
    StringBuilder out = new StringBuilder("\tcertificates: \n");
    int i = 1;
    for (Certificate c : certificates) {
      out.append("\tcertificate ").append(i++).append("\tfor  : ").append(c.getPrincipal()).append("\n");
      out.append("\t\t\tfrom : ").append(c.getGuarantor()).append("\n");
    }
    return out.toString();
  }

  public int hashCode() { return name.hashCode(); }
}
