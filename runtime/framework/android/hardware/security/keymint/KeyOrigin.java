package android.hardware.security.keymint;

/** KeyMint's key origins (the AIDL constants of hardware/interfaces/security/keymint). @hide */
public final class KeyOrigin {
  private KeyOrigin() {}
  public static final int GENERATED = 0;
  public static final int DERIVED = 1;
  public static final int IMPORTED = 2;
  public static final int RESERVED = 3;
  public static final int SECURELY_IMPORTED = 4;
}
