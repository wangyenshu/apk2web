package android.security.keystore2;

import a2w.jdk.crypto.SecretKey;

/** @hide */
public class AndroidKeyStoreSecretKey extends AndroidKeyStoreKey implements SecretKey {
  private static final long serialVersionUID = 1L;
  public AndroidKeyStoreSecretKey(String alias, String algorithm) { super(alias, algorithm); }
}
