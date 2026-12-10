package com.android.org.conscrypt;

import a2w.jdk.NoSuchAlgorithmException;
import a2w.jdk.javax.net.ssl.KeyManager;
import a2w.jdk.javax.net.ssl.KeyManagerFactorySpi;
import a2w.jdk.javax.net.ssl.ManagerFactoryParameters;
import a2w.jdk.sec.InvalidAlgorithmParameterException;
import a2w.jdk.security.KeyStore;
import a2w.jdk.security.KeyStoreException;
import a2w.jdk.security.UnrecoverableKeyException;

/** Conscrypt's KeyManagerFactory PKIX: a KeyManagerImpl over a KeyStore's private key entries. */
public class KeyManagerFactoryImpl extends KeyManagerFactorySpi {
  private KeyManagerImpl km;

  @Override protected void engineInit(KeyStore ks, char[] password) throws KeyStoreException, NoSuchAlgorithmException, UnrecoverableKeyException {
    km = new KeyManagerImpl(ks, password);
  }

  @Override protected void engineInit(ManagerFactoryParameters spec) throws InvalidAlgorithmParameterException {
    throw new InvalidAlgorithmParameterException("ManagerFactoryParameters not supported");
  }

  @Override protected KeyManager[] engineGetKeyManagers() {
    if (km == null) throw new IllegalStateException("KeyManagerFactory is not initialized");
    return new KeyManager[] {km};
  }
}
