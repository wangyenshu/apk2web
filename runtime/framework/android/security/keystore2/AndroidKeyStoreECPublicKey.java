package android.security.keystore2;

import a2w.jdk.security.interfaces.ECPublicKey;
import a2w.jdk.security.spec.ECParameterSpec;
import a2w.jdk.security.spec.ECPoint;

/** @hide */
public class AndroidKeyStoreECPublicKey extends AndroidKeyStorePublicKey implements ECPublicKey {
  private static final long serialVersionUID = 1L;
  private final ECParameterSpec mParams;
  private final ECPoint mW;
  public AndroidKeyStoreECPublicKey(String alias, byte[] x509, ECParameterSpec params, ECPoint w) {
    super(alias, "EC", x509);
    mParams = params;
    mW = w;
  }
  @Override public ECParameterSpec getParams() { return mParams; }
  @Override public ECPoint getW() { return mW; }
}
