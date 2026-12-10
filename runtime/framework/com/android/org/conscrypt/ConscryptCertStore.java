package com.android.org.conscrypt;

import a2w.jdk.security.cert.X509Certificate;
import java.util.Set;

/** Conscrypt's certificate store: trust anchors and issuers beyond a TrustManagerImpl's KeyStore. */
public interface ConscryptCertStore {
  /** the trusted certificate with the subject and public key of c, or null */
  X509Certificate getTrustAnchor(X509Certificate c);
  /** the trusted certificates that issued c */
  Set<X509Certificate> findAllIssuers(X509Certificate c);
}
