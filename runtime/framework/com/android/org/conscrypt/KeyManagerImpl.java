package com.android.org.conscrypt;

import a2w.jdk.NoSuchAlgorithmException;
import a2w.jdk.javax.net.ssl.KeyManager;
import a2w.jdk.javax.net.ssl.KeyManagerFactorySpi;
import a2w.jdk.javax.net.ssl.ManagerFactoryParameters;
import a2w.jdk.javax.net.ssl.SSLEngine;
import a2w.jdk.javax.net.ssl.X509ExtendedKeyManager;
import a2w.jdk.net.Socket;
import a2w.jdk.sec.InvalidAlgorithmParameterException;
import a2w.jdk.security.KeyStore;
import a2w.jdk.security.KeyStoreException;
import a2w.jdk.security.Principal;
import a2w.jdk.security.PrivateKey;
import a2w.jdk.security.UnrecoverableKeyException;
import a2w.jdk.security.cert.Certificate;
import a2w.jdk.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Conscrypt's KeyManagerImpl: the private key entries of a KeyStore, by alias; an alias is chosen for a key type
 * ("RSA", "EC", or "EC_RSA": an EC key in a certificate signed with RSA) and, when issuers are named, a chain one of
 * them issued.
 */
public final class KeyManagerImpl extends X509ExtendedKeyManager {
  private final Map<String, KeyStore.PrivateKeyEntry> entries = new LinkedHashMap<>();

  public KeyManagerImpl(KeyStore ks, char[] password) throws KeyStoreException, NoSuchAlgorithmException, UnrecoverableKeyException {
    if (ks == null) return;
    for (Enumeration<String> e = ks.aliases(); e.hasMoreElements(); ) {
      String alias = e.nextElement();
      if (!ks.isKeyEntry(alias)) continue;
      try {
        KeyStore.Entry entry = ks.getEntry(alias, new KeyStore.PasswordProtection(password));
        if (entry instanceof KeyStore.PrivateKeyEntry) entries.put(alias, (KeyStore.PrivateKeyEntry) entry);
      } catch (a2w.jdk.security.UnrecoverableEntryException x) {
        UnrecoverableKeyException u = new UnrecoverableKeyException(x.getMessage());
        u.initCause(x);
        throw u;
      }
    }
  }

  private String[] aliases(String keyType, Principal[] issuers) {
    if (keyType == null) return null;
    List<String> found = new ArrayList<>();
    for (Map.Entry<String, KeyStore.PrivateKeyEntry> e : entries.entrySet()) {
      Certificate[] chain = e.getValue().getCertificateChain();
      Certificate cert = chain[0];
      String keyAlg = cert.getPublicKey().getAlgorithm();
      String sigAlg = cert instanceof X509Certificate ? ((X509Certificate) cert).getSigAlgName().toUpperCase(Locale.US) : null;
      String wantedKey = keyType, wantedSig = null;
      int u = keyType.indexOf('_');
      if (u > 0) {
        wantedKey = keyType.substring(0, u);
        wantedSig = keyType.substring(u + 1);
      }
      if (!keyAlg.equals(wantedKey)) continue;
      if (wantedSig != null && (sigAlg == null || !sigAlg.contains("WITH" + wantedSig))) continue;
      if (issuers == null || issuers.length == 0) {
        found.add(e.getKey());
        continue;
      }
      List<Principal> wanted = Arrays.asList(issuers);
      for (Certificate c : chain) {
        if (c instanceof X509Certificate && wanted.contains(((X509Certificate) c).getIssuerX500Principal())) {
          found.add(e.getKey());
          break;
        }
      }
    }
    return found.isEmpty() ? null : found.toArray(new String[0]);
  }

  @Override public String[] getClientAliases(String keyType, Principal[] issuers) { return aliases(keyType, issuers); }
  @Override public String[] getServerAliases(String keyType, Principal[] issuers) { return aliases(keyType, issuers); }

  @Override public String chooseClientAlias(String[] keyTypes, Principal[] issuers, Socket socket) {
    if (keyTypes == null) return null;
    for (String t : keyTypes) {
      String[] a = aliases(t, issuers);
      if (a != null) return a[0];
    }
    return null;
  }
  @Override public String chooseServerAlias(String keyType, Principal[] issuers, Socket socket) {
    String[] a = aliases(keyType, issuers);
    return a == null ? null : a[0];
  }
  @Override public String chooseEngineClientAlias(String[] keyTypes, Principal[] issuers, SSLEngine engine) { return chooseClientAlias(keyTypes, issuers, null); }
  @Override public String chooseEngineServerAlias(String keyType, Principal[] issuers, SSLEngine engine) { return chooseServerAlias(keyType, issuers, null); }

  @Override public X509Certificate[] getCertificateChain(String alias) {
    KeyStore.PrivateKeyEntry e = alias == null ? null : entries.get(alias);
    if (e == null) return null;
    Certificate[] chain = e.getCertificateChain();
    X509Certificate[] r = new X509Certificate[chain.length];
    for (int i = 0; i < chain.length; i++) r[i] = (X509Certificate) chain[i];
    return r;
  }

  @Override public PrivateKey getPrivateKey(String alias) {
    KeyStore.PrivateKeyEntry e = alias == null ? null : entries.get(alias);
    return e == null ? null : e.getPrivateKey();
  }
}
