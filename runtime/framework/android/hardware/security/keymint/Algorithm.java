package android.hardware.security.keymint;

/** KeyMint's algorithms (the AIDL constants of hardware/interfaces/security/keymint). @hide */
public final class Algorithm {
  private Algorithm() {}
  public static final int RSA = 1;
  public static final int EC = 3;
  public static final int AES = 32;
  public static final int TRIPLE_DES = 33;
  public static final int HMAC = 128;
}
