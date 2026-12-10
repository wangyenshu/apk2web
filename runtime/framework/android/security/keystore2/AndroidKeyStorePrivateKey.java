package android.security.keystore2;

import a2w.jdk.security.PrivateKey;

/** @hide */
public class AndroidKeyStorePrivateKey extends AndroidKeyStoreKey implements PrivateKey {
  private static final long serialVersionUID = 1L;
  public AndroidKeyStorePrivateKey(String alias, String algorithm) { super(alias, algorithm); }
}
