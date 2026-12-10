package android.hardware.security.keymint;

/** KeyMint's key formats (the AIDL constants of hardware/interfaces/security/keymint). @hide */
public final class KeyFormat {
  private KeyFormat() {}
  public static final int X509 = 0;
  public static final int PKCS8 = 1;
  public static final int RAW = 3;
}
