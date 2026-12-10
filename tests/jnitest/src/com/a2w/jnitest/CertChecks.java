package com.a2w.jnitest;

import java.io.InputStream;
import java.security.cert.CRLReason;
import java.security.cert.CertPath;
import java.security.cert.CertPathBuilder;
import java.security.cert.CertPathValidator;
import java.security.cert.CertPathValidatorException;
import java.security.cert.CertStore;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.security.cert.CertificateRevokedException;
import java.security.cert.CollectionCertStoreParameters;
import java.security.cert.PKIXBuilderParameters;
import java.security.cert.PKIXCertPathBuilderResult;
import java.security.cert.PKIXParameters;
import java.security.cert.TrustAnchor;
import java.security.cert.X509CRL;
import java.security.cert.X509CertSelector;
import java.security.cert.X509Certificate;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import javax.security.auth.x500.X500Principal;

/**
 * X.509: certificates (PEM, a PKCS#7 bundle), their names, extensions and signatures, a CRL, certificate paths in both
 * encodings, PKIX validation (revocation from a Collection CertStore) and path building, X500Principal's forms.
 */
final class CertChecks {
  private CertChecks() {}

  static void run(final MainActivity t) {
    StringBuilder b = new StringBuilder();
    boolean ok;
    try {
      CertificateFactory f = CertificateFactory.getInstance("X.509");
      X509Certificate ca, leaf;
      try (InputStream in = t.getAssets().open("certs/ca.pem")) { ca = (X509Certificate) f.generateCertificate(in); }
      try (InputStream in = t.getAssets().open("certs/leaf.pem")) { leaf = (X509Certificate) f.generateCertificate(in); }
      Collection<? extends Certificate> bundle;
      try (InputStream in = t.getAssets().open("certs/bundle.p7b")) { bundle = f.generateCertificates(in); }
      X509CRL crl;
      try (InputStream in = t.getAssets().open("certs/ca.crl")) { crl = (X509CRL) f.generateCRL(in); }
      boolean parse = f.getProvider().getName().equals("AndroidOpenSSL") && bundle.size() == 2 && bundle.contains(leaf) && bundle.contains(ca);
      b.append("parse=").append(parse);

      boolean names = ca.getSubjectX500Principal().getName().equals("1.2.840.113549.1.9.1=#160e6361406578616d706c652e636f6d,CN=Test Root CA,OU=Unit+OU=Second,O=Test CA\\, Inc.,ST=California,C=US")
          && leaf.getSubjectX500Principal().getName("CANONICAL").equals("c=br,l=sa\u0303o paulo,o=u\u0308ni\u0308co\u0308de\u0301 org,cn=leaf.example.com")
          && leaf.getIssuerX500Principal().equals(ca.getSubjectX500Principal())
          && new X500Principal("CN=Duke, OU=JavaSoft, O=Sun Microsystems, C=US").getName("RFC1779").equals("CN=Duke, OU=JavaSoft, O=Sun Microsystems, C=US")
          && new X500Principal("cn=duke,o=SUN").equals(new X500Principal("CN=Duke, O=Sun"));
      b.append(" names=").append(names);

      List<String> eku = leaf.getExtendedKeyUsage();
      boolean ext = leaf.getVersion() == 3 && leaf.getBasicConstraints() == -1 && ca.getBasicConstraints() == 1
          && leaf.getKeyUsage()[0] && leaf.getKeyUsage()[2] && !leaf.getKeyUsage()[5] && ca.getKeyUsage()[5]
          && eku.equals(Arrays.asList("1.3.6.1.5.5.7.3.1", "1.3.6.1.5.5.7.3.2"))
          && leaf.getSubjectAlternativeNames().toString().startsWith("[[2, example.com], [2, *.example.com], [7, 192.168.1.1], [7, 0:0:0:0:0:0:0:1], [1, a@example.com]")
          && leaf.getSigAlgName().equals("SHA384withRSA") && leaf.getPublicKey().getAlgorithm().equals("EC")
          && leaf.getCriticalExtensionOIDs().contains("2.5.29.15") && !leaf.hasUnsupportedCriticalExtension();
      b.append(" extensions=").append(ext);

      leaf.verify(ca.getPublicKey());
      ca.verify(ca.getPublicKey());
      boolean forged = false;
      try { leaf.verify(leaf.getPublicKey()); } catch (Exception e) { forged = true; }
      crl.verify(ca.getPublicKey());
      boolean crlOk = forged && crl.isRevoked(leaf) && !crl.isRevoked(ca) && crl.getRevokedCertificate(leaf).getRevocationReason() == CRLReason.KEY_COMPROMISE;
      b.append(" signatures+crl=").append(crlOk);

      CertPath path = f.generateCertPath(Arrays.asList(leaf));
      boolean paths = f.generateCertPath(new java.io.ByteArrayInputStream(path.getEncoded("PKCS7")), "PKCS7").equals(path)
          && f.generateCertPath(new java.io.ByteArrayInputStream(path.getEncoded())).equals(path);
      b.append(" paths=").append(paths);

      // PKIX, on a day the test certificates are valid
      Date during = new Date(leaf.getNotBefore().getTime() + 86400000L);
      PKIXParameters p = new PKIXParameters(Collections.singleton(new TrustAnchor(ca, null)));
      p.setDate(during);
      p.setRevocationEnabled(false);
      CertPathValidator v = CertPathValidator.getInstance("PKIX");
      boolean valid = v.validate(path, p) != null;
      p.setRevocationEnabled(true);
      p.addCertStore(CertStore.getInstance("Collection", new CollectionCertStoreParameters(Arrays.asList(crl))));
      boolean revoked = false;
      try {
        v.validate(path, p);
      } catch (CertPathValidatorException e) {
        revoked = e.getReason() == CertPathValidatorException.BasicReason.REVOKED && e.getCause() instanceof CertificateRevokedException;
      }
      X509CertSelector sel = new X509CertSelector();
      sel.setSubject(leaf.getSubjectX500Principal());
      PKIXBuilderParameters bp = new PKIXBuilderParameters(Collections.singleton(new TrustAnchor(ca, null)), sel);
      bp.setDate(during);
      bp.setRevocationEnabled(false);
      bp.addCertStore(CertStore.getInstance("Collection", new CollectionCertStoreParameters(Arrays.asList(leaf, ca))));
      PKIXCertPathBuilderResult built = (PKIXCertPathBuilderResult) CertPathBuilder.getInstance("PKIX").build(bp);
      boolean pkix = valid && revoked && built.getCertPath().getCertificates().get(0).equals(leaf) && built.getTrustAnchor().getTrustedCert().equals(ca);
      b.append(" pkix=").append(pkix);
      ok = parse && names && ext && crlOk && paths && pkix;
    } catch (Throwable e) {
      android.util.Log.e("JNITEST", "certs", e);
      b.append(" ").append(e);
      ok = false;
    }
    t.check("X.509: certificates (PEM, PKCS#7), names, extensions, signatures, a CRL, cert paths, PKIX validation and building",
        ok, b.toString());
  }
}
