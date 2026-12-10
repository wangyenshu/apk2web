package a2w.jdk.ctor;

/**
 * java.lang.RuntimeException's protected constructor (message, cause, enableSuppression, writableStackTrace), which TeaVM's lacks: a
 * class calling it extends this one. Without a writable stack trace the exception has none and setStackTrace does
 * nothing; suppression stays enabled.
 */
public class RuntimeException extends java.lang.RuntimeException {
  private boolean stackless;
  public RuntimeException() { super(); }
  public RuntimeException(String message) { super(message); }
  public RuntimeException(String message, Throwable cause) { super(message, cause); }
  public RuntimeException(Throwable cause) { super(cause); }
  protected RuntimeException(String message, Throwable cause, boolean enableSuppression, boolean writableStackTrace) {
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
