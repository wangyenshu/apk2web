package a2w.jdk.sec;

/** java.security.InvalidKeyException */
public class InvalidKeyException extends a2w.jdk.security.KeyException {
  private static final long serialVersionUID = 5698479920593359816L;
  public InvalidKeyException() {}
  public InvalidKeyException(String m) { super(m); }
  public InvalidKeyException(String message, Throwable cause) { super(message, cause); }
  public InvalidKeyException(Throwable cause) { super(cause); }
}
