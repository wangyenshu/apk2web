package android.security.keystore2;

import a2w.jdk.security.interfaces.RSAKey;
import java.math.BigInteger;

/** @hide */
public class AndroidKeyStoreRSAPrivateKey extends AndroidKeyStorePrivateKey implements RSAKey {
  private static final long serialVersionUID = 1L;
  private final BigInteger mModulus;
  public AndroidKeyStoreRSAPrivateKey(String alias, BigInteger modulus) {
    super(alias, "RSA");
    mModulus = modulus;
  }
  @Override public BigInteger getModulus() { return mModulus; }
}
