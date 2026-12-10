package a2w.jdk.ctor;

/**
 * java.lang.Error's protected constructor (message, cause, enableSuppression, writableStackTrace), which TeaVM's lacks: a
 * class calling it extends this one. Without a writable stack trace the exception has none and setStackTrace does
 * nothing; suppression stays enabled.
 */
public class Error extends java.lang.Error {
  private boolean stackless;
  public Error() { super(); }
  public Error(String message) { super(message); }
  public Error(String message, Throwable cause) { super(message, cause); }
  public Error(Throwable cause) { super(cause); }
  protected Error(String message, Throwable cause, boolean enableSuppression, boolean writableStackTrace) {
    super(message, cause);
    if (!writableStackTrace) {
      super.setStackTrace(new StackTraceElement[0]);
      stackless = true;
    }
  }
  @Override public synchronized Throwable fillInStackTrace() { return stackless ? this : super.fillInStackTrace(); }
  @Override public void setStackTrace(StackTraceElement[] stackTrace) {
    if (stackTrace == null) throw new NullPointerException();
    if (!stackless) super.setStackTrace(stackTrace);
  }
}
