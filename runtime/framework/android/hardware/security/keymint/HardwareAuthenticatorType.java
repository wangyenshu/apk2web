package android.hardware.security.keymint;

/** KeyMint's authenticator types (the AIDL constants of hardware/interfaces/security/keymint). @hide */
public final class HardwareAuthenticatorType {
  private HardwareAuthenticatorType() {}
  public static final int NONE = 0;
  public static final int PASSWORD = 1;
  public static final int FINGERPRINT = 2;
  public static final int ANY = -1;
}
