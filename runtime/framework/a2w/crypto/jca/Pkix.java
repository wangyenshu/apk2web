package a2w.crypto.jca;

import a2w.jdk.javax.security.auth.x500.X500Principal;
import a2w.jdk.sec.InvalidAlgorithmParameterException;
import a2w.jdk.security.PublicKey;
import a2w.jdk.security.cert.CRL;
import a2w.jdk.security.cert.CRLSelector;
import a2w.jdk.security.cert.CertPath;
import a2w.jdk.security.cert.CertPathBuilderException;
import a2w.jdk.security.cert.CertPathBuilderResult;
import a2w.jdk.security.cert.CertPathBuilderSpi;
import a2w.jdk.security.cert.CertPathParameters;
import a2w.jdk.security.cert.CertPathValidatorException;
import a2w.jdk.security.cert.CertPathValidatorException.BasicReason;
import a2w.jdk.security.cert.CertPathValidatorResult;
import a2w.jdk.security.cert.CertPathValidatorSpi;
import a2w.jdk.security.cert.CertSelector;
import a2w.jdk.security.cert.CertStore;
import a2w.jdk.security.cert.CertStoreException;
import a2w.jdk.security.cert.CertStoreParameters;
import a2w.jdk.security.cert.CertStoreSpi;
import a2w.jdk.security.cert.Certificate;
import a2w.jdk.security.cert.CertificateExpiredException;
import a2w.jdk.security.cert.CertificateNotYetValidException;
import a2w.jdk.security.cert.CertificateRevokedException;
import a2w.jdk.security.cert.CollectionCertStoreParameters;
import a2w.jdk.security.cert.PKIXBuilderParameters;
import a2w.jdk.security.cert.PKIXCertPathBuilderResult;
import a2w.jdk.security.cert.PKIXCertPathChecker;
import a2w.jdk.security.cert.PKIXCertPathValidatorResult;
import a2w.jdk.security.cert.PKIXParameters;
import a2w.jdk.security.cert.PKIXReason;
import a2w.jdk.security.cert.TrustAnchor;
import a2w.jdk.security.cert.X509CRL;
import a2w.jdk.security.cert.X509CRLEntry;
import a2w.jdk.security.cert.X509CRLSelector;
import a2w.jdk.security.cert.X509CertSelector;
import a2w.jdk.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * PKIX: path validation as RFC 5280 6.1 lays it out for what the platform checks (signatures, validity, name chaining,
 * CA basic constraints and path lengths, key usage, critical extensions, CRLs from the parameters' CertStores),
 * path building over the CertStores and trust anchors, and the Collection CertStore.
 */
public final class Pkix {
  private Pkix() {}

  /** the extensions the validator processes (others that are critical must be handled by a PKIXCertPathChecker) */
  static final Set<String> PROCESSED = new HashSet<>(java.util.Arrays.asList("2.5.29.15", "2.5.29.19", "2.5.29.17", "2.5.29.37", "2.5.29.32",
      "2.5.29.30", "2.5.29.33", "2.5.29.36", "2.5.29.54", "2.5.29.14", "2.5.29.35"));

  // ------------------------------------------------------------------ validation

  public static final class Validator extends CertPathValidatorSpi {
    public CertPathValidatorResult engineValidate(CertPath path, CertPathParameters params) throws CertPathValidatorException, InvalidAlgorithmParameterException {
      if (!(params instanceof PKIXParameters)) throw new InvalidAlgorithmParameterException("inappropriate params, must be an instance of PKIXParameters");
      if (!"X.509".equals(path.getType()) && !"X509".equals(path.getType())) {
        throw new InvalidAlgorithmParameterException("inappropriate certification path type specified, must be X.509 or X509");
      }
      return validate(path, (PKIXParameters) params);
    }
  }

  static PKIXCertPathValidatorResult validate(CertPath path, PKIXParameters p) throws CertPathValidatorException {
    List<X509Certificate> certs = new ArrayList<>();
    for (Certificate c : path.getCertificates()) certs.add((X509Certificate) c);
    Date date = p.getDate() != null ? p.getDate() : new Date();
    if (certs.isEmpty()) {
      throw new CertPathValidatorException("Certification path is empty", null, path, -1, BasicReason.UNSPECIFIED);
    }
    int n = certs.size();
    X509Certificate first = certs.get(n - 1);
    // a trust anchor that issued the top certificate (or is it)
    TrustAnchor anchor = null;
    CertPathValidatorException lastFailure = null;
    for (TrustAnchor a : p.getTrustAnchors()) {
      X500Principal caName = a.getTrustedCert() != null ? a.getTrustedCert().getSubjectX500Principal() : a.getCA();
      PublicKey caKey = a.getTrustedCert() != null ? a.getTrustedCert().getPublicKey() : a.getCAPublicKey();
      if (!first.getIssuerX500Principal().equals(caName)) continue;
      try {
        verify(first, caKey, p.getSigProvider());
        anchor = a;
        break;
      } catch (Exception e) {
        lastFailure = new CertPathValidatorException("Signature check failed", e, path, n - 1, BasicReason.INVALID_SIGNATURE);
      }
    }
    if (anchor == null) {
      if (lastFailure != null) throw lastFailure;
      throw new CertPathValidatorException("Trust anchor for certification path not found.", null, path, -1, PKIXReason.NO_TRUST_ANCHOR);
    }
    List<PKIXCertPathChecker> checkers = p.getCertPathCheckers();
    for (PKIXCertPathChecker c : checkers) c.init(false);
    PublicKey workingKey = anchor.getTrustedCert() != null ? anchor.getTrustedCert().getPublicKey() : anchor.getCAPublicKey();
    X500Principal workingIssuer = anchor.getTrustedCert() != null ? anchor.getTrustedCert().getSubjectX500Principal() : anchor.getCA();
    int maxPathLength = n;
    for (int i = n - 1; i >= 0; i--) {
      X509Certificate cert = certs.get(i);
      try {
        verify(cert, workingKey, p.getSigProvider());
      } catch (Exception e) {
        throw new CertPathValidatorException("Signature check failed", e, path, i, BasicReason.INVALID_SIGNATURE);
      }
      try {
        cert.checkValidity(date);
      } catch (CertificateExpiredException e) {
        throw new CertPathValidatorException("validity check failed", e, path, i, BasicReason.EXPIRED);
      } catch (CertificateNotYetValidException e) {
        throw new CertPathValidatorException("validity check failed", e, path, i, BasicReason.NOT_YET_VALID);
      }
      if (!cert.getIssuerX500Principal().equals(workingIssuer)) {
        throw new CertPathValidatorException("subject/issuer name chaining check failed", null, path, i, PKIXReason.NAME_CHAINING);
      }
      if (p.isRevocationEnabled()) checkRevocation(cert, workingKey, p, path, i, date);
      Set<String> unresolved = new HashSet<>();
      Set<String> critical = cert.getCriticalExtensionOIDs();
      if (critical != null) for (String o : critical) if (!PROCESSED.contains(o)) unresolved.add(o);
      for (PKIXCertPathChecker c : checkers) c.check(cert, unresolved);
      if (!unresolved.isEmpty()) {
        throw new CertPathValidatorException("Unrecognized critical extension(s)", null, path, i, PKIXReason.UNRECOGNIZED_CRIT_EXT);
      }
      if (i > 0) {
        // an intermediate CA
        if (cert.getVersion() >= 3) {
          int bc = cert.getBasicConstraints();
          if (bc < 0) throw new CertPathValidatorException("basic constraints check failed: this is not a CA certificate", null, path, i, PKIXReason.NOT_CA_CERT);
          if (bc != Integer.MAX_VALUE && i - 1 > bc) {
            throw new CertPathValidatorException("basic constraints check failed: pathLenConstraint violated - this cert must be the last cert in the certification path",
                null, path, i, PKIXReason.PATH_TOO_LONG);
          }
        }
        if (maxPathLength <= 0) throw new CertPathValidatorException("check failed: pathLenConstraint violated", null, path, i, PKIXReason.PATH_TOO_LONG);
        maxPathLength--;
        boolean[] ku = cert.getKeyUsage();
        if (ku != null && (ku.length <= 5 || !ku[5])) {
          throw new CertPathValidatorException("CA key usage check failed: keyCertSign bit is not set", null, path, i, PKIXReason.INVALID_KEY_USAGE);
        }
      }
      workingKey = cert.getPublicKey();
      workingIssuer = cert.getSubjectX500Principal();
    }
    CertSelector target = p.getTargetCertConstraints();
    if (target != null && !target.match(certs.get(0))) {
      throw new CertPathValidatorException("target certificate constraints check failed", null, path, 0, BasicReason.UNSPECIFIED);
    }
    return new PKIXCertPathValidatorResult(anchor, null, certs.get(0).getPublicKey());
  }

  static void verify(X509Certificate cert, PublicKey key, String sigProvider) throws Exception {
    if (sigProvider != null) cert.verify(key, sigProvider);
    else cert.verify(key);
  }

  /** the CRLs in the parameters' CertStores from this certificate's issuer, checked as RFC 5280 6.3 asks of complete CRLs */
  static void checkRevocation(X509Certificate cert, PublicKey issuerKey, PKIXParameters p, CertPath path, int index, Date date)
      throws CertPathValidatorException {
    X509CRLSelector sel = new X509CRLSelector();
    sel.addIssuer(cert.getIssuerX500Principal());
    boolean found = false;
    for (CertStore store : p.getCertStores()) {
      Collection<? extends CRL> crls;
      try {
        crls = store.getCRLs(sel);
      } catch (CertStoreException e) {
        continue;
      }
      for (CRL c : crls) {
        X509CRL crl = (X509CRL) c;
        try {
          crl.verify(issuerKey);
        } catch (Exception e) {
          continue;
        }
        found = true;
        X509CRLEntry entry = crl.getRevokedCertificate(cert);
        if (entry != null && !entry.getRevocationDate().after(date)) {
          a2w.jdk.security.cert.CRLReason reason = entry.getRevocationReason();
          if (reason == a2w.jdk.security.cert.CRLReason.REMOVE_FROM_CRL) continue;
          CertificateRevokedException cause = new CertificateRevokedException(entry.getRevocationDate(),
              reason == null ? a2w.jdk.security.cert.CRLReason.UNSPECIFIED : reason, crl.getIssuerX500Principal(),
              Collections.<String, a2w.jdk.security.cert.Extension>emptyMap());
          throw new CertPathValidatorException(cause.getMessage(), cause, path, index, BasicReason.REVOKED);
        }
      }
    }
    if (!found) throw new CertPathValidatorException("Could not determine revocation status", null, path, index, BasicReason.UNDETERMINED_REVOCATION_STATUS);
  }

  // ------------------------------------------------------------------ building

  public static final class Builder extends CertPathBuilderSpi {
    public CertPathBuilderResult engineBuild(CertPathParameters params) throws CertPathBuilderException, InvalidAlgorithmParameterException {
      if (!(params instanceof PKIXParameters)) throw new InvalidAlgorithmParameterException("inappropriate params, must be an instance of PKIXParameters");
      PKIXParameters p = (PKIXParameters) params;
      int maxPathLength = p instanceof PKIXBuilderParameters ? ((PKIXBuilderParameters) p).getMaxPathLength() : 5;
      CertSelector target = p.getTargetCertConstraints();
      if (target == null) throw new InvalidAlgorithmParameterException("targetCertConstraints must be set");
      List<X509Certificate> targets = new ArrayList<>();
      if (target instanceof X509CertSelector && ((X509CertSelector) target).getCertificate() != null) targets.add(((X509CertSelector) target).getCertificate());
      for (CertStore s : p.getCertStores()) {
        try {
          for (Certificate c : s.getCertificates(target)) if (c instanceof X509Certificate && !targets.contains(c)) targets.add((X509Certificate) c);
        } catch (CertStoreException e) {
          // the next store
        }
      }
      if (targets.isEmpty()) throw new CertPathBuilderException("No certificate found matching targetCertConstraints");
      CertPathValidatorException last = null;
      for (X509Certificate t : targets) {
        List<X509Certificate> chain = new ArrayList<>();
        chain.add(t);
        List<List<X509Certificate>> candidates = new ArrayList<>();
        extend(chain, p, maxPathLength, candidates);
        for (List<X509Certificate> c : candidates) {
          try {
            CertPath path = new X509.Path(c);
            PKIXCertPathValidatorResult r = validate(path, p);
            return new PKIXCertPathBuilderResult(path, r.getTrustAnchor(), r.getPolicyTree(), r.getPublicKey());
          } catch (CertPathValidatorException e) {
            last = e;
          } catch (a2w.jdk.security.cert.CertificateException e) {
            // not a path
          }
        }
      }
      throw new CertPathBuilderException("unable to find valid certification path to requested target", last);
    }
  }

  /** every chain from the last certificate up to a trust anchor, depth-first (the shortest first) */
  static void extend(List<X509Certificate> chain, PKIXParameters p, int maxPathLength, List<List<X509Certificate>> out) {
    X509Certificate top = chain.get(chain.size() - 1);
    for (TrustAnchor a : p.getTrustAnchors()) {
      X500Principal name = a.getTrustedCert() != null ? a.getTrustedCert().getSubjectX500Principal() : a.getCA();
      if (top.getIssuerX500Principal().equals(name)) {
        List<X509Certificate> c = new ArrayList<>(chain);
        // a self-signed anchor in the chain itself is left out of the path
        if (c.size() > 1 && a.getTrustedCert() != null && a.getTrustedCert().equals(top)) c.remove(c.size() - 1);
        out.add(c);
      }
    }
    if (maxPathLength != -1 && chain.size() > maxPathLength) return;
    if (top.getIssuerX500Principal().equals(top.getSubjectX500Principal())) return;
    X509CertSelector sel = new X509CertSelector();
    sel.setSubject(top.getIssuerX500Principal());
    for (CertStore s : p.getCertStores()) {
      try {
        for (Certificate c : s.getCertificates(sel)) {
          if (!(c instanceof X509Certificate) || chain.contains(c)) continue;
          X509Certificate issuer = (X509Certificate) c;
          try {
            top.verify(issuer.getPublicKey());
          } catch (Exception e) {
            continue;
          }
          chain.add(issuer);
          extend(chain, p, maxPathLength, out);
          chain.remove(chain.size() - 1);
        }
      } catch (CertStoreException e) {
        // the next store
      }
    }
  }

  // ------------------------------------------------------------------ the Collection CertStore

  public static final class CollectionStore extends CertStoreSpi {
    private final Collection<?> coll;
    public CollectionStore(CertStoreParameters params) throws InvalidAlgorithmParameterException {
      super(params);
      if (!(params instanceof CollectionCertStoreParameters)) {
        throw new InvalidAlgorithmParameterException("parameters must be CollectionCertStoreParameters");
      }
      coll = ((CollectionCertStoreParameters) params).getCollection();
    }
    public Collection<? extends Certificate> engineGetCertificates(CertSelector selector) throws CertStoreException {
      if (coll == null) throw new CertStoreException("Collection is null");
      List<Certificate> r = new ArrayList<>();
      try {
        for (Object o : coll) if (o instanceof Certificate && (selector == null || selector.match((Certificate) o))) r.add((Certificate) o);
      } catch (java.util.ConcurrentModificationException e) {
        throw new CertStoreException("ConcurrentModificationException");
      }
      return r;
    }
    public Collection<? extends CRL> engineGetCRLs(CRLSelector selector) throws CertStoreException {
      if (coll == null) throw new CertStoreException("Collection is null");
      List<CRL> r = new ArrayList<>();
      try {
        for (Object o : coll) if (o instanceof CRL && (selector == null || selector.match((CRL) o))) r.add((CRL) o);
      } catch (java.util.ConcurrentModificationException e) {
        throw new CertStoreException("ConcurrentModificationException");
      }
      return r;
    }
  }
}
