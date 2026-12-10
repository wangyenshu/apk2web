package com.android.org.conscrypt;

import a2w.jdk.security.cert.X509Certificate;
import java.util.List;

/** Conscrypt's certificate pinning: whether a host's trusted chain passes its pins. */
public interface CertPinManager {
  void checkChainPinning(String hostname, List<X509Certificate> chain) throws a2w.jdk.security.cert.CertificateException;
}
