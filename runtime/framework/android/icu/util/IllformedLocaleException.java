package android.icu.util;

/** A locale's part, or a language tag, is ill-formed (BCP 47); the error index is where, if known. */
public class IllformedLocaleException extends RuntimeException {
  private static final long serialVersionUID = 1L;
  private int errorIndex = -1;
  public IllformedLocaleException() { super(); }
  public IllformedLocaleException(String message) { this(message, -1); }
  public IllformedLocaleException(String message, int errorIndex) {
    super(message + (errorIndex < 0 ? "" : " [at index " + errorIndex + "]"));
    this.errorIndex = errorIndex;
  }
  public int getErrorIndex() { return errorIndex; }
}
