package android.security.keystore;

// The exceptions Keystore operations throw (a2w.crypto.jca.AndroidKeyStore).

public class KeyNotYetValidException extends a2w.jdk.sec.InvalidKeyException {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public KeyNotYetValidException(a2w.Hidden hidden) { super(); }
  public KeyNotYetValidException() { super(); }
  public KeyNotYetValidException(java.lang.String message) { super(message); }
  public KeyNotYetValidException(java.lang.String message, java.lang.Throwable cause) { super(message, cause); }
}
