package a2w.jdk.security.cert;

import a2w.crypto.Der;
import a2w.jdk.javax.security.auth.x500.X500Principal;
import java.io.IOException;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** java.security.cert.X509CRLSelector: issuers, CRL numbers, a date, and the certificate being checked. */
public class X509CRLSelector implements CRLSelector {
  private Set<Object> issuerNames;
  private Set<X500Principal> issuerX500Principals;
  private BigInteger minCRL, maxCRL;
  private Date dateAndTime;
  private X509Certificate certChecking;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public X509CRLSelector(a2w.Hidden hidden) { }
  public X509CRLSelector() { }

  public void setIssuers(Collection<X500Principal> issuers) {
    if (issuers == null || issuers.isEmpty()) {
      issuerNames = null;
      issuerX500Principals = null;
    } else {
      issuerX500Principals = new HashSet<>(issuers);
      issuerNames = new HashSet<>();
      for (X500Principal p : issuerX500Principals) issuerNames.add(p.getEncoded());
    }
  }
  public void setIssuerNames(Collection<?> names) throws IOException {
    if (names == null || names.isEmpty()) {
      issuerNames = null;
      issuerX500Principals = null;
      return;
    }
    Set<Object> n = new HashSet<>();
    Set<X500Principal> p = new HashSet<>();
    for (Object o : names) {
      if (o instanceof String) {
        n.add(o);
        p.add(principal((String) o));
      } else if (o instanceof byte[]) {
        n.add(((byte[]) o).clone());
        p.add(principal((byte[]) o));
      } else {
        throw new IOException("name not byte array or String");
      }
    }
    issuerNames = n;
    issuerX500Principals = p;
  }
  public void addIssuer(X500Principal issuer) { addIssuerNameInternal(issuer.getEncoded(), issuer); }
  public void addIssuerName(String name) throws IOException { addIssuerNameInternal(name, principal(name)); }
  public void addIssuerName(byte[] name) throws IOException { addIssuerNameInternal(name.clone(), principal(name)); }
  private void addIssuerNameInternal(Object name, X500Principal p) {
    if (issuerNames == null) issuerNames = new HashSet<>();
    if (issuerX500Principals == null) issuerX500Principals = new HashSet<>();
    issuerNames.add(name);
    issuerX500Principals.add(p);
  }
  private static X500Principal principal(String name) throws IOException {
    try {
      return new X500Principal(name);
    } catch (IllegalArgumentException e) {
      throw new IOException("Invalid name: " + name, e);
    }
  }
  private static X500Principal principal(byte[] name) throws IOException {
    try {
      return new X500Principal(name);
    } catch (IllegalArgumentException e) {
      throw new IOException("Invalid name", e);
    }
  }
  public void setMinCRLNumber(BigInteger minCRL) { this.minCRL = minCRL; }
  public void setMaxCRLNumber(BigInteger maxCRL) { this.maxCRL = maxCRL; }
  public void setDateAndTime(Date dateAndTime) { this.dateAndTime = dateAndTime == null ? null : new Date(dateAndTime.getTime()); }
  public void setCertificateChecking(X509Certificate cert) { certChecking = cert; }

  public Collection<X500Principal> getIssuers() {
    return issuerX500Principals == null ? null : Collections.unmodifiableCollection(issuerX500Principals);
  }
  public Collection<Object> getIssuerNames() {
    if (issuerNames == null) return null;
    List<Object> r = new ArrayList<>();
    for (Object o : issuerNames) r.add(o instanceof byte[] ? ((byte[]) o).clone() : o);
    return r;
  }
  public BigInteger getMinCRL() { return minCRL; }
  public BigInteger getMaxCRL() { return maxCRL; }
  public Date getDateAndTime() { return dateAndTime == null ? null : (Date) dateAndTime.clone(); }
  public X509Certificate getCertificateChecking() { return certChecking; }

  public String toString() {
    StringBuilder sb = new StringBuilder("X509CRLSelector: [\n");
    if (issuerNames != null) {
      sb.append("  IssuerNames:\n");
      for (Object o : issuerNames) sb.append("    ").append(o instanceof byte[] ? a2w.crypto.jca.X509.hexOf((byte[]) o) : o).append('\n');
    }
    if (minCRL != null) sb.append("  minCRLNumber: ").append(minCRL).append('\n');
    if (maxCRL != null) sb.append("  maxCRLNumber: ").append(maxCRL).append('\n');
    if (dateAndTime != null) sb.append("  dateAndTime: ").append(dateAndTime).append('\n');
    if (certChecking != null) sb.append("  Certificate being checked: ").append(certChecking).append('\n');
    sb.append("]");
    return sb.toString();
  }

  public boolean match(CRL crl) {
    if (!(crl instanceof X509CRL)) return false;
    X509CRL x = (X509CRL) crl;
    if (issuerX500Principals != null && !issuerX500Principals.contains(x.getIssuerX500Principal())) return false;
    if (minCRL != null || maxCRL != null) {
      byte[] ext = x.getExtensionValue("2.5.29.20");
      if (ext == null) return false;
      BigInteger number;
      try {
        number = Der.read(Der.read(ext).octets()).integer();
      } catch (IOException e) {
        return false;
      }
      if (minCRL != null && number.compareTo(minCRL) < 0) return false;
      if (maxCRL != null && number.compareTo(maxCRL) > 0) return false;
    }
    if (dateAndTime != null) {
      Date next = x.getNextUpdate();
      if (next == null) return false;
      if (x.getThisUpdate().after(dateAndTime) || next.before(dateAndTime)) return false;
    }
    return true;
  }

  public Object clone() {
    try {
      X509CRLSelector copy = (X509CRLSelector) super.clone();
      if (issuerNames != null) {
        copy.issuerNames = new HashSet<>(issuerNames);
        copy.issuerX500Principals = new HashSet<>(issuerX500Principals);
      }
      return copy;
    } catch (CloneNotSupportedException e) {
      throw new InternalError(e.toString(), e);
    }
  }
}
