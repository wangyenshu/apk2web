package android.hardware.security.keymint;

/** KeyMint's security levels (the AIDL constants of hardware/interfaces/security/keymint). @hide */
public final class SecurityLevel {
  private SecurityLevel() {}
  public static final int SOFTWARE = 0;
  public static final int TRUSTED_ENVIRONMENT = 1;
  public static final int STRONGBOX = 2;
  public static final int KEYSTORE = 100;
}
