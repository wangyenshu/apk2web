package a2w.jdk.lang;

/** java.lang.ExceptionInInitializerError: a static initializer threw. */
public class ExceptionInInitializerError extends LinkageError {
  private static final long serialVersionUID = 1521711792217232256L;
  private Throwable exception;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public ExceptionInInitializerError(a2w.Hidden hidden) { super(); }
  public ExceptionInInitializerError() { initCause(null); }
  public ExceptionInInitializerError(Throwable thrown) {
    initCause(null);   // the cause is the exception
    this.exception = thrown;
  }
  public ExceptionInInitializerError(String s) {
    super(s);
    initCause(null);
  }

  public Throwable getException() { return exception; }
  @Override public Throwable getCause() { return exception; }
}
