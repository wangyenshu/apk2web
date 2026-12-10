package android.security.keystore2;

import a2w.jdk.security.interfaces.ECKey;
import a2w.jdk.security.spec.ECParameterSpec;

/** @hide */
public class AndroidKeyStoreECPrivateKey extends AndroidKeyStorePrivateKey implements ECKey {
  private static final long serialVersionUID = 1L;
  private final ECParameterSpec mParams;
  public AndroidKeyStoreECPrivateKey(String alias, ECParameterSpec params) {
    super(alias, "EC");
    mParams = params;
  }
  @Override public ECParameterSpec getParams() { return mParams; }
}
