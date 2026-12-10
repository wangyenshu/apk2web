package android.security.keystore2;

import a2w.jdk.security.PublicKey;
import java.util.Arrays;

/** a keystore entry's public key, which leaves the keystore: it has its X.509 encoding. @hide */
public abstract class AndroidKeyStorePublicKey extends AndroidKeyStoreKey implements PublicKey {
  private static final long serialVersionUID = 1L;
  private final byte[] mEncoded;
  public AndroidKeyStorePublicKey(String alias, String algorithm, byte[] x509) {
    super(alias, algorithm);
    mEncoded = x509;
  }
  @Override public String getFormat() { return "X.509"; }
  @Override public byte[] getEncoded() { return mEncoded.clone(); }
  @Override public int hashCode() { return 31 * super.hashCode() + Arrays.hashCode(mEncoded); }
  @Override public boolean equals(Object o) {
    return super.equals(o) && Arrays.equals(mEncoded, ((AndroidKeyStorePublicKey) o).mEncoded);
  }
}
