package android.security.keystore2;

import a2w.jdk.security.interfaces.RSAPublicKey;
import java.math.BigInteger;

/** @hide */
public class AndroidKeyStoreRSAPublicKey extends AndroidKeyStorePublicKey implements RSAPublicKey {
  private static final long serialVersionUID = 1L;
  private final BigInteger mModulus, mPublicExponent;
  public AndroidKeyStoreRSAPublicKey(String alias, byte[] x509, BigInteger modulus, BigInteger publicExponent) {
    super(alias, "RSA", x509);
    mModulus = modulus;
    mPublicExponent = publicExponent;
  }
  @Override public BigInteger getModulus() { return mModulus; }
  @Override public BigInteger getPublicExponent() { return mPublicExponent; }
}
