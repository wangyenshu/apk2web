package android.security.keystore;

// The exceptions Keystore operations throw (a2w.crypto.jca.AndroidKeyStore).

public class KeyPermanentlyInvalidatedException extends a2w.jdk.sec.InvalidKeyException {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public KeyPermanentlyInvalidatedException(a2w.Hidden hidden) { super(); }
  public KeyPermanentlyInvalidatedException() { super(); }
  public KeyPermanentlyInvalidatedException(java.lang.String message) { super(message); }
  public KeyPermanentlyInvalidatedException(java.lang.String message, java.lang.Throwable cause) { super(message, cause); }
}
