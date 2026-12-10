package a2w.jdk.security.cert;

import a2w.crypto.Der;
import a2w.jdk.javax.security.auth.x500.X500Principal;
import a2w.jdk.security.PublicKey;
import java.io.IOException;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** java.security.cert.X509CertSelector: matches X.509 certificates against the criteria set (the JDK's). */
public class X509CertSelector implements CertSelector {
  private static final String ANY_EXTENDED_KEY_USAGE = "2.5.29.37.0";
  private static final int NAME_ANY = 0, NAME_IP = 7;

  private BigInteger serialNumber;
  private X500Principal issuer, subject;
  private byte[] subjectKeyID, authorityKeyID;
  private Date certificateValid, privateKeyValid;
  private String subjectPublicKeyAlgID;
  private PublicKey subjectPublicKey;
  private byte[] subjectPublicKeyBytes;
  private boolean[] keyUsage;
  private Set<String> keyPurposeSet;
  private boolean matchAllSubjectAltNames = true;
  private Set<List<?>> subjectAlternativeNames;
  private byte[] ncBytes;
  private int basicConstraints = -1;
  private X509Certificate x509Cert;
  private Set<String> policySet;
  private Set<List<?>> pathToNames;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public X509CertSelector(a2w.Hidden hidden) { }
  public X509CertSelector() { }

  public void setCertificate(X509Certificate cert) { x509Cert = cert; }
  public void setSerialNumber(BigInteger serial) { serialNumber = serial; }
  public void setIssuer(X500Principal issuer) { this.issuer = issuer; }
  public void setIssuer(String issuerDN) throws IOException { issuer = issuerDN == null ? null : parse(issuerDN); }
  public void setIssuer(byte[] issuerDN) throws IOException { issuer = issuerDN == null ? null : decode(issuerDN); }
  public void setSubject(X500Principal subject) { this.subject = subject; }
  public void setSubject(String subjectDN) throws IOException { subject = subjectDN == null ? null : parse(subjectDN); }
  public void setSubject(byte[] subjectDN) throws IOException { subject = subjectDN == null ? null : decode(subjectDN); }
  private static X500Principal parse(String dn) throws IOException {
    try {
      return new X500Principal(dn);
    } catch (IllegalArgumentException e) {
      throw new IOException("Invalid name: " + dn, e);
    }
  }
  private static X500Principal decode(byte[] der) throws IOException {
    try {
      return new X500Principal(der);
    } catch (IllegalArgumentException e) {
      throw new IOException("Invalid name", e);
    }
  }
  public void setSubjectKeyIdentifier(byte[] subjectKeyID) { this.subjectKeyID = subjectKeyID == null ? null : subjectKeyID.clone(); }
  public void setAuthorityKeyIdentifier(byte[] authorityKeyID) { this.authorityKeyID = authorityKeyID == null ? null : authorityKeyID.clone(); }
  public void setCertificateValid(Date certValid) { certificateValid = certValid == null ? null : (Date) certValid.clone(); }
  public void setPrivateKeyValid(Date privateKeyValid) { this.privateKeyValid = privateKeyValid == null ? null : (Date) privateKeyValid.clone(); }
  public void setSubjectPublicKeyAlgID(String oid) throws IOException {
    if (oid != null) checkOid(oid);
    subjectPublicKeyAlgID = oid;
  }
  private static void checkOid(String oid) throws IOException {
    String[] parts = oid.split("\\.", -1);
    if (parts.length < 2) throw new IOException("Invalid OID: " + oid);
    for (String p : parts) {
      if (p.isEmpty()) throw new IOException("Invalid OID: " + oid);
      for (int i = 0; i < p.length(); i++) if (!Character.isDigit(p.charAt(i))) throw new IOException("Invalid OID: " + oid);
    }
  }
  public void setSubjectPublicKey(PublicKey key) {
    subjectPublicKey = key;
    subjectPublicKeyBytes = key == null ? null : key.getEncoded();
  }
  public void setSubjectPublicKey(byte[] key) throws IOException {
    if (key == null) {
      subjectPublicKey = null;
      subjectPublicKeyBytes = null;
      return;
    }
    subjectPublicKeyBytes = key.clone();
    subjectPublicKey = a2w.crypto.jca.X509.publicKeyOf(subjectPublicKeyBytes);
  }
  public void setKeyUsage(boolean[] keyUsage) { this.keyUsage = keyUsage == null ? null : keyUsage.clone(); }
  public void setExtendedKeyUsage(Set<String> keyPurposeSet) throws IOException {
    if (keyPurposeSet == null || keyPurposeSet.isEmpty()) {
      this.keyPurposeSet = null;
      return;
    }
    for (String s : keyPurposeSet) checkOid(s);
    this.keyPurposeSet = Collections.unmodifiableSet(new HashSet<>(keyPurposeSet));
  }
  public void setMatchAllSubjectAltNames(boolean matchAllNames) { matchAllSubjectAltNames = matchAllNames; }
  public void setSubjectAlternativeNames(Collection<List<?>> names) throws IOException { subjectAlternativeNames = names == null ? null : names(names); }
  public void addSubjectAlternativeName(int type, String name) throws IOException { subjectAlternativeNames = add(subjectAlternativeNames, type, name); }
  public void addSubjectAlternativeName(int type, byte[] name) throws IOException { subjectAlternativeNames = add(subjectAlternativeNames, type, name.clone()); }
  public void setPathToNames(Collection<List<?>> names) throws IOException { pathToNames = names == null || names.isEmpty() ? null : names(names); }
  public void addPathToName(int type, String name) throws IOException { pathToNames = add(pathToNames, type, name); }
  public void addPathToName(int type, byte[] name) throws IOException { pathToNames = add(pathToNames, type, name.clone()); }

  private static Set<List<?>> names(Collection<List<?>> names) throws IOException {
    Set<List<?>> r = new HashSet<>();
    for (List<?> l : names) {
      if (l.size() != 2) throw new IOException("name list size not 2");
      Object t = l.get(0);
      if (!(t instanceof Integer)) throw new IOException("expected an Integer");
      Object n = l.get(1);
      r = add(r, (Integer) t, n instanceof byte[] ? ((byte[]) n).clone() : n);
    }
    return r;
  }
  private static Set<List<?>> add(Set<List<?>> set, int type, Object name) throws IOException {
    if (type < 0 || type > 8) throw new IOException("unknown name type " + type);
    if (!(name instanceof String) && !(name instanceof byte[])) throw new IOException("name not String or byte array");
    if (set == null) set = new HashSet<>();
    set.add(Collections.unmodifiableList(Arrays.asList(type, name)));
    return set;
  }
  private static Collection<List<?>> copy(Set<List<?>> names) {
    if (names == null) return null;
    List<List<?>> r = new ArrayList<>();
    for (List<?> l : names) {
      Object n = l.get(1);
      r.add(Arrays.asList(l.get(0), n instanceof byte[] ? ((byte[]) n).clone() : n));
    }
    return r;
  }
  public void setNameConstraints(byte[] bytes) throws IOException {
    if (bytes == null) {
      ncBytes = null;
      return;
    }
    Der.read(bytes).expect(Der.SEQUENCE);
    ncBytes = bytes.clone();
  }
  public void setBasicConstraints(int minMaxPathLen) {
    if (minMaxPathLen < -2) throw new IllegalArgumentException("basic constraints less than -2");
    basicConstraints = minMaxPathLen;
  }
  public void setPolicy(Set<String> certPolicySet) throws IOException {
    if (certPolicySet == null) {
      policySet = null;
      return;
    }
    for (String s : certPolicySet) checkOid(s);
    policySet = Collections.unmodifiableSet(new HashSet<>(certPolicySet));
  }

  public X509Certificate getCertificate() { return x509Cert; }
  public BigInteger getSerialNumber() { return serialNumber; }
  public X500Principal getIssuer() { return issuer; }
  public String getIssuerAsString() { return issuer == null ? null : issuer.getName(); }
  public byte[] getIssuerAsBytes() throws IOException { return issuer == null ? null : issuer.getEncoded(); }
  public X500Principal getSubject() { return subject; }
  public String getSubjectAsString() { return subject == null ? null : subject.getName(); }
  public byte[] getSubjectAsBytes() throws IOException { return subject == null ? null : subject.getEncoded(); }
  public byte[] getSubjectKeyIdentifier() { return subjectKeyID == null ? null : subjectKeyID.clone(); }
  public byte[] getAuthorityKeyIdentifier() { return authorityKeyID == null ? null : authorityKeyID.clone(); }
  public Date getCertificateValid() { return certificateValid == null ? null : (Date) certificateValid.clone(); }
  public Date getPrivateKeyValid() { return privateKeyValid == null ? null : (Date) privateKeyValid.clone(); }
  public String getSubjectPublicKeyAlgID() { return subjectPublicKeyAlgID; }
  public PublicKey getSubjectPublicKey() { return subjectPublicKey; }
  public boolean[] getKeyUsage() { return keyUsage == null ? null : keyUsage.clone(); }
  public Set<String> getExtendedKeyUsage() { return keyPurposeSet; }
  public boolean getMatchAllSubjectAltNames() { return matchAllSubjectAltNames; }
  public Collection<List<?>> getSubjectAlternativeNames() { return copy(subjectAlternativeNames); }
  public byte[] getNameConstraints() { return ncBytes == null ? null : ncBytes.clone(); }
  public int getBasicConstraints() { return basicConstraints; }
  public Set<String> getPolicy() { return policySet; }
  public Collection<List<?>> getPathToNames() { return copy(pathToNames); }

  public String toString() {
    StringBuilder sb = new StringBuilder("X509CertSelector: [\n");
    if (x509Cert != null) sb.append("  Certificate: ").append(x509Cert).append('\n');
    if (serialNumber != null) sb.append("  Serial Number: ").append(serialNumber).append('\n');
    if (issuer != null) sb.append("  Issuer: ").append(getIssuerAsString()).append('\n');
    if (subject != null) sb.append("  Subject: ").append(getSubjectAsString()).append('\n');
    sb.append("  matchAllSubjectAltNames flag: ").append(matchAllSubjectAltNames).append('\n');
    if (subjectAlternativeNames != null) sb.append("  SubjectAlternativeNames:\n").append(subjectAlternativeNames).append('\n');
    if (subjectKeyID != null) sb.append("  Subject Key Identifier: ").append(a2w.crypto.jca.X509.hexOf(subjectKeyID)).append('\n');
    if (authorityKeyID != null) sb.append("  Authority Key Identifier: ").append(a2w.crypto.jca.X509.hexOf(authorityKeyID)).append('\n');
    if (certificateValid != null) sb.append("  Certificate Valid: ").append(certificateValid).append('\n');
    if (privateKeyValid != null) sb.append("  Private Key Valid: ").append(privateKeyValid).append('\n');
    if (subjectPublicKeyAlgID != null) sb.append("  Subject Public Key AlgID: ").append(subjectPublicKeyAlgID).append('\n');
    if (subjectPublicKey != null) sb.append("  Subject Public Key: ").append(subjectPublicKey).append('\n');
    if (keyUsage != null) sb.append("  Key Usage: ").append(Arrays.toString(keyUsage)).append('\n');
    if (keyPurposeSet != null) sb.append("  Extended Key Usage: ").append(keyPurposeSet).append('\n');
    if (policySet != null) sb.append("  Policy: ").append(policySet).append('\n');
    if (pathToNames != null) sb.append("  Path to names:\n").append(pathToNames).append('\n');
    sb.append("]");
    return sb.toString();
  }

  public boolean match(Certificate cert) {
    if (!(cert instanceof X509Certificate)) return false;
    X509Certificate x = (X509Certificate) cert;
    if (x509Cert != null && !x509Cert.equals(x)) return false;
    if (serialNumber != null && !serialNumber.equals(x.getSerialNumber())) return false;
    if (issuer != null && !issuer.equals(x.getIssuerX500Principal())) return false;
    if (subject != null && !subject.equals(x.getSubjectX500Principal())) return false;
    if (certificateValid != null) {
      try {
        x.checkValidity(certificateValid);
      } catch (CertificateException e) {
        return false;
      }
    }
    if (subjectPublicKeyBytes != null && !Arrays.equals(subjectPublicKeyBytes, x.getPublicKey().getEncoded())) return false;
    if (!matchBasicConstraints(x)) return false;
    if (keyUsage != null) {
      boolean[] k = x.getKeyUsage();
      if (k != null) {
        for (int i = 0; i < keyUsage.length; i++) if (keyUsage[i] && (i >= k.length || !k[i])) return false;
      }
    }
    if (keyPurposeSet != null) {
      try {
        List<String> eku = x.getExtendedKeyUsage();
        if (eku != null && !eku.contains(ANY_EXTENDED_KEY_USAGE) && !eku.containsAll(keyPurposeSet)) return false;
      } catch (CertificateParsingException e) {
        return false;
      }
    }
    if (subjectKeyID != null && !Arrays.equals(subjectKeyID, inner(x.getExtensionValue("2.5.29.14")))) return false;
    if (authorityKeyID != null && !Arrays.equals(authorityKeyID, inner(x.getExtensionValue("2.5.29.35")))) return false;
    if (privateKeyValid != null && !matchPrivateKeyValid(x)) return false;
    if (subjectPublicKeyAlgID != null) {
      try {
        if (!subjectPublicKeyAlgID.equals(Der.read(x.getPublicKey().getEncoded()).child(0).child(0).oid())) return false;
      } catch (IOException e) {
        return false;
      }
    }
    if (subjectAlternativeNames != null && !matchSubjectAlternativeNames(x)) return false;
    if (ncBytes != null && !Arrays.equals(ncBytes, inner(x.getExtensionValue("2.5.29.30")))) return false;
    if (policySet != null && !matchPolicy(x)) return false;
    return true;
  }

  /** an extension value's extnValue contents (or null) */
  private static byte[] inner(byte[] extensionValue) {
    if (extensionValue == null) return null;
    try {
      return Der.read(extensionValue).octets();
    } catch (IOException e) {
      return null;
    }
  }

  private boolean matchBasicConstraints(X509Certificate x) {
    if (basicConstraints == -1) return true;
    int maxPathLen = x.getBasicConstraints();
    if (basicConstraints == -2) return maxPathLen == -1;
    return maxPathLen >= basicConstraints;
  }

  private boolean matchPrivateKeyValid(X509Certificate x) {
    byte[] v = inner(x.getExtensionValue("2.5.29.16"));
    if (v == null) return true;
    try {
      for (Der.Value d : Der.read(v).children()) {
        Date t = a2w.crypto.jca.X509.timeOf(Der.tlv(Der.GENERALIZED_TIME, d.content()));
        if (d.isContext(0) && privateKeyValid.before(t)) return false;
        if (d.isContext(1) && privateKeyValid.after(t)) return false;
      }
      return true;
    } catch (IOException e) {
      return false;
    }
  }

  private boolean matchSubjectAlternativeNames(X509Certificate x) {
    Collection<List<?>> have;
    try {
      have = x.getSubjectAlternativeNames();
    } catch (CertificateParsingException e) {
      return false;
    }
    if (have == null) return false;
    for (List<?> want : subjectAlternativeNames) {
      boolean found = false;
      for (List<?> h : have) {
        if (!h.get(0).equals(want.get(0))) continue;
        Object a = h.get(1), b = want.get(1);
        if (a instanceof String && b instanceof String) found = ((String) a).equalsIgnoreCase((String) b) || sameName((Integer) h.get(0), (String) a, (String) b);
        else if (a instanceof byte[] && b instanceof byte[]) found = Arrays.equals((byte[]) a, (byte[]) b);
        if (found) break;
      }
      if (matchAllSubjectAltNames && !found) return false;
      if (!matchAllSubjectAltNames && found) return true;
    }
    return matchAllSubjectAltNames;
  }

  private static boolean sameName(int type, String a, String b) {
    if (type == 4) {
      try {
        return new X500Principal(a).equals(new X500Principal(b));
      } catch (IllegalArgumentException e) {
        return false;
      }
    }
    return false;
  }

  private boolean matchPolicy(X509Certificate x) {
    byte[] v = inner(x.getExtensionValue("2.5.29.32"));
    if (v == null) return false;
    if (policySet.isEmpty()) return true;
    try {
      for (Der.Value p : Der.read(v).children()) if (policySet.contains(p.child(0).oid())) return true;
    } catch (IOException e) {
      return false;
    }
    return false;
  }

  public Object clone() {
    try {
      X509CertSelector copy = (X509CertSelector) super.clone();
      if (subjectAlternativeNames != null) copy.subjectAlternativeNames = new HashSet<>(subjectAlternativeNames);
      if (pathToNames != null) copy.pathToNames = new HashSet<>(pathToNames);
      return copy;
    } catch (CloneNotSupportedException e) {
      throw new InternalError(e.toString(), e);
    }
  }
}
