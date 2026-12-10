package com.android.org.conscrypt;

import a2w.jdk.security.cert.Certificate;
import a2w.jdk.security.cert.X509Certificate;
import java.io.File;
import java.util.Collections;
import java.util.Date;
import java.util.Set;

/**
 * Conscrypt's TrustedCertificateStore: the system's and the user's CA certificates. A page has neither (no
 * /system/etc/security/cacerts, no user-installed CAs), so this store is empty; the network security config's
 * adapter overrides it.
 */
public class TrustedCertificateStore implements ConscryptCertStore {
  public TrustedCertificateStore() {}

  public static final boolean isSystem(String alias) { return alias.startsWith("system:"); }
  public static final boolean isUser(String alias) { return alias.startsWith("user:"); }

  public Certificate getCertificate(String alias) { return null; }
  public Certificate getCertificate(String alias, boolean includeDeletedSystem) { return null; }
  public Date getCreationDate(String alias) { return null; }
  public Set<String> aliases() { return Collections.emptySet(); }
  public Set<String> userAliases() { return Collections.emptySet(); }
  public Set<String> allSystemAliases() { return Collections.emptySet(); }
  public boolean containsAlias(String alias) { return false; }
  public String getCertificateAlias(Certificate c) { return null; }
  public String getCertificateAlias(Certificate c, boolean includeDeletedSystem) { return null; }
  public boolean isUserAddedCertificate(X509Certificate cert) { return false; }
  public File getCertificateFile(File dir, X509Certificate x) { return null; }
  @Override public X509Certificate getTrustAnchor(X509Certificate c) { return null; }
  public X509Certificate findIssuer(X509Certificate c) { return null; }
  @Override public Set<X509Certificate> findAllIssuers(X509Certificate c) { return Collections.emptySet(); }
}
