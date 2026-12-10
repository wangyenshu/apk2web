package a2w.jdk.ctor;

/**
 * java.lang.Exception's protected constructor (message, cause, enableSuppression, writableStackTrace), which TeaVM's lacks: a
 * class calling it extends this one. Without a writable stack trace the exception has none and setStackTrace does
 * nothing; suppression stays enabled.
 */
public class Exception extends java.lang.Exception {
  private boolean stackless;
  public Exception() { super(); }
  public Exception(String message) { super(message); }
  public Exception(String message, Throwable cause) { super(message, cause); }
  public Exception(Throwable cause) { super(cause); }
  protected Exception(String message, Throwable cause, boolean enableSuppression, boolean writableStackTrace) {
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
