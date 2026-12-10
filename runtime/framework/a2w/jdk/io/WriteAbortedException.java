package a2w.jdk.io;

import java.io.ObjectStreamException;

/** java.io.WriteAbortedException: an exception thrown while the object was written, read back from the stream. */
public class WriteAbortedException extends ObjectStreamException {
  private static final long serialVersionUID = -3326426625597282442L;
  public Exception detail;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public WriteAbortedException(a2w.Hidden hidden) { super(); }
  public WriteAbortedException(String s, Exception ex) {
    super(s);
    initCause(null);   // the cause is the detail, not set here
    detail = ex;
  }

  @Override public String getMessage() {
    return detail == null ? super.getMessage() : super.getMessage() + "; " + detail.toString();
  }

  @Override public Throwable getCause() { return detail; }
}
