package android.hardware.security.keymint;

/** KeyMint's block modes (the AIDL constants of hardware/interfaces/security/keymint). @hide */
public final class BlockMode {
  private BlockMode() {}
  public static final int ECB = 1;
  public static final int CBC = 2;
  public static final int CTR = 3;
  public static final int GCM = 32;
}
