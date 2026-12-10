package android.hardware.security.keymint;

/** KeyMint's EC curves (the AIDL constants of hardware/interfaces/security/keymint). @hide */
public final class EcCurve {
  private EcCurve() {}
  public static final int P_224 = 0;
  public static final int P_256 = 1;
  public static final int P_384 = 2;
  public static final int P_521 = 3;
  public static final int CURVE_25519 = 4;
}
