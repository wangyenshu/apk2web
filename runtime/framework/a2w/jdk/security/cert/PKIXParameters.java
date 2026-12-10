package a2w.jdk.security.cert;

import a2w.jdk.sec.InvalidAlgorithmParameterException;
import a2w.jdk.security.KeyStore;
import a2w.jdk.security.KeyStoreException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** java.security.cert.PKIXParameters */
public class PKIXParameters implements CertPathParameters {
  private Set<TrustAnchor> unmodTrustAnchors;
  private Date date;
  private List<PKIXCertPathChecker> certPathCheckers;
  private String sigProvider;
  private boolean revocationEnabled = true;
  private Set<String> unmodInitialPolicies;
  private boolean explicitPolicyRequired, policyMappingInhibited, anyPolicyInhibited;
  private boolean policyQualifiersRejected = true;
  private List<CertStore> certStores;
  private CertSelector certSelector;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public PKIXParameters(a2w.Hidden hidden) { init(); }
  public PKIXParameters(Set<TrustAnchor> trustAnchors) throws InvalidAlgorithmParameterException {
    setTrustAnchors(trustAnchors);
    init();
  }
  public PKIXParameters(KeyStore keystore) throws KeyStoreException, InvalidAlgorithmParameterException {
    if (keystore == null) throw new NullPointerException("the keystore parameter must be non-null");
    Set<TrustAnchor> anchors = new HashSet<>();
    for (Enumeration<String> e = keystore.aliases(); e.hasMoreElements(); ) {
      String alias = e.nextElement();
      if (keystore.isCertificateEntry(alias)) {
        Certificate cert = keystore.getCertificate(alias);
        if (cert instanceof X509Certificate) anchors.add(new TrustAnchor((X509Certificate) cert, null));
      }
    }
    setTrustAnchors(anchors);
    init();
  }
  private void init() {
    unmodInitialPolicies = Collections.<String>emptySet();
    certPathCheckers = new ArrayList<>();
    certStores = new ArrayList<>();
  }

  public Set<TrustAnchor> getTrustAnchors() { return unmodTrustAnchors; }
  public void setTrustAnchors(Set<TrustAnchor> trustAnchors) throws InvalidAlgorithmParameterException {
    if (trustAnchors == null) throw new NullPointerException("the trustAnchors parameters must be non-null");
    if (trustAnchors.isEmpty()) throw new InvalidAlgorithmParameterException("the trustAnchors parameter must be non-empty");
    for (Object o : trustAnchors) {
      if (!(o instanceof TrustAnchor)) throw new ClassCastException("all elements of set must be of type java.security.cert.TrustAnchor");
    }
    unmodTrustAnchors = Collections.unmodifiableSet(new HashSet<>(trustAnchors));
  }
  public Set<String> getInitialPolicies() { return unmodInitialPolicies; }
  public void setInitialPolicies(Set<String> initialPolicies) {
    if (initialPolicies != null) {
      for (Object o : initialPolicies) if (!(o instanceof String)) throw new ClassCastException("all elements of set must be of type java.lang.String");
      unmodInitialPolicies = Collections.unmodifiableSet(new HashSet<>(initialPolicies));
    } else {
      unmodInitialPolicies = Collections.<String>emptySet();
    }
  }
  public void setCertStores(List<CertStore> stores) {
    if (stores == null) {
      certStores = new ArrayList<>();
    } else {
      for (Object o : stores) if (!(o instanceof CertStore)) throw new ClassCastException("all elements of list must be of type java.security.cert.CertStore");
      certStores = new ArrayList<>(stores);
    }
  }
  public void addCertStore(CertStore store) { if (store != null) certStores.add(store); }
  public List<CertStore> getCertStores() { return Collections.unmodifiableList(new ArrayList<>(certStores)); }
  public void setRevocationEnabled(boolean val) { revocationEnabled = val; }
  public boolean isRevocationEnabled() { return revocationEnabled; }
  public void setExplicitPolicyRequired(boolean val) { explicitPolicyRequired = val; }
  public boolean isExplicitPolicyRequired() { return explicitPolicyRequired; }
  public void setPolicyMappingInhibited(boolean val) { policyMappingInhibited = val; }
  public boolean isPolicyMappingInhibited() { return policyMappingInhibited; }
  public void setAnyPolicyInhibited(boolean val) { anyPolicyInhibited = val; }
  public boolean isAnyPolicyInhibited() { return anyPolicyInhibited; }
  public void setPolicyQualifiersRejected(boolean qualifiersRejected) { policyQualifiersRejected = qualifiersRejected; }
  public boolean getPolicyQualifiersRejected() { return policyQualifiersRejected; }
  public Date getDate() { return date == null ? null : (Date) date.clone(); }
  public void setDate(Date date) { this.date = date == null ? null : (Date) date.clone(); }
  public void setCertPathCheckers(List<PKIXCertPathChecker> checkers) {
    List<PKIXCertPathChecker> l = new ArrayList<>();
    if (checkers != null) for (PKIXCertPathChecker c : checkers) l.add((PKIXCertPathChecker) c.clone());
    certPathCheckers = l;
  }
  public List<PKIXCertPathChecker> getCertPathCheckers() {
    List<PKIXCertPathChecker> l = new ArrayList<>();
    for (PKIXCertPathChecker c : certPathCheckers) l.add((PKIXCertPathChecker) c.clone());
    return Collections.unmodifiableList(l);
  }
  public void addCertPathChecker(PKIXCertPathChecker checker) { if (checker != null) certPathCheckers.add((PKIXCertPathChecker) checker.clone()); }
  public String getSigProvider() { return sigProvider; }
  public void setSigProvider(String sigProvider) { this.sigProvider = sigProvider; }
  public CertSelector getTargetCertConstraints() { return certSelector == null ? null : (CertSelector) certSelector.clone(); }
  public void setTargetCertConstraints(CertSelector selector) { certSelector = selector == null ? null : (CertSelector) selector.clone(); }

  public Object clone() {
    try {
      PKIXParameters copy = (PKIXParameters) super.clone();
      if (certStores != null) copy.certStores = new ArrayList<>(certStores);
      if (certPathCheckers != null) {
        copy.certPathCheckers = new ArrayList<>(certPathCheckers.size());
        for (PKIXCertPathChecker c : certPathCheckers) copy.certPathCheckers.add((PKIXCertPathChecker) c.clone());
      }
      return copy;
    } catch (CloneNotSupportedException e) {
      throw new InternalError(e.toString(), e);
    }
  }

  public String toString() {
    StringBuilder sb = new StringBuilder("[\n");
    if (unmodTrustAnchors != null) sb.append("  Trust Anchors: ").append(unmodTrustAnchors).append('\n');
    if (unmodInitialPolicies != null) {
      if (unmodInitialPolicies.isEmpty()) sb.append("  Initial Policy OIDs: any\n");
      else sb.append("  Initial Policy OIDs: [").append(unmodInitialPolicies).append("]\n");
    }
    sb.append("  Validity Date: ").append(date).append('\n');
    sb.append("  Signature Provider: ").append(sigProvider).append('\n');
    sb.append("  Default Revocation Enabled: ").append(revocationEnabled).append('\n');
    sb.append("  Explicit Policy Required: ").append(explicitPolicyRequired).append('\n');
    sb.append("  Policy Mapping Inhibited: ").append(policyMappingInhibited).append('\n');
    sb.append("  Any Policy Inhibited: ").append(anyPolicyInhibited).append('\n');
    sb.append("  Policy Qualifiers Rejected: ").append(policyQualifiersRejected).append('\n');
    sb.append("  Target Cert Constraints: ").append(certSelector).append('\n');
    if (certPathCheckers != null) sb.append("  Certification Path Checkers: [").append(certPathCheckers).append("]\n");
    if (certStores != null) sb.append("  CertStores: [").append(certStores).append("]\n");
    sb.append("]");
    return sb.toString();
  }
}
