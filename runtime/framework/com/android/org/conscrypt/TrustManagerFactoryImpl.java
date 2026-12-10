package com.android.org.conscrypt;

import a2w.jdk.javax.net.ssl.ManagerFactoryParameters;
import a2w.jdk.javax.net.ssl.TrustManager;
import a2w.jdk.javax.net.ssl.TrustManagerFactorySpi;
import a2w.jdk.sec.InvalidAlgorithmParameterException;
import a2w.jdk.security.KeyStore;
import a2w.jdk.security.KeyStoreException;

/** Conscrypt's TrustManagerFactory PKIX: a TrustManagerImpl over the KeyStore given (null: the system's AndroidCAStore). */
public class TrustManagerFactoryImpl extends TrustManagerFactorySpi {
  private KeyStore keyStore;

  @Override protected void engineInit(KeyStore ks) throws KeyStoreException {
    keyStore = ks != null ? ks : TrustManagerImpl.systemStore();
  }

  @Override protected void engineInit(ManagerFactoryParameters spec) throws InvalidAlgorithmParameterException {
    throw new InvalidAlgorithmParameterException("ManagerFactoryParameters not supported");
  }

  /** (for the TLS parameters' fallback) */
  public static KeyStore systemStoreForDefault() { return TrustManagerImpl.systemStore(); }

  @Override protected TrustManager[] engineGetTrustManagers() {
    if (keyStore == null) throw new IllegalStateException("TrustManagerFactory is not initialized");
    return new TrustManager[] {new TrustManagerImpl(keyStore)};
  }
}
