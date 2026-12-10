package android.security.keystore2;

import a2w.jdk.sec.Key;

/**
 * A key in the Android Keystore, named by its alias: the key material stays in the keystore (a2w.crypto.jca.AndroidKeyStore),
 * so it has no encoding. The class names are Android's, which apps (and the providers' SupportedKeyClasses) see.
 *
 * @hide
 */
public class AndroidKeyStoreKey implements Key {
  private static final long serialVersionUID = 1L;
  private final String mAlias;
  private final String mAlgorithm;

  public AndroidKeyStoreKey(String alias, String algorithm) {
    mAlias = alias;
    mAlgorithm = algorithm;
  }

  /** the alias of the keystore entry */
  public String getAlias() { return mAlias; }

  @Override public String getAlgorithm() { return mAlgorithm; }
  @Override public String getFormat() { return null; }
  @Override public byte[] getEncoded() { return null; }

  @Override public int hashCode() { return 31 * mAlias.hashCode() + mAlgorithm.hashCode(); }
  @Override public boolean equals(Object o) {
    if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;
    AndroidKeyStoreKey k = (AndroidKeyStoreKey) o;
    return mAlias.equals(k.mAlias) && mAlgorithm.equals(k.mAlgorithm);
  }
}
