package android.util;

/**
 * android.util.CloseGuard: a resource remembers where it was opened, and warnIfOpen (from its finalizer) logs that
 * place if close() was never called, as Android's StrictMode reporter does.
 */
public final class CloseGuard {
  private Throwable site;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public CloseGuard(a2w.Hidden hidden) { }

  public CloseGuard() { }

  public void open(String closeMethodName) {
    if (closeMethodName == null) throw new NullPointerException("closer == null");
    site = new Throwable("Explicit termination method '" + closeMethodName + "' not called");
  }

  public void close() { site = null; }

  public void warnIfOpen() {
    Throwable s = site;
    if (s == null) return;
    Log.w("System", "A resource was acquired at attached stack trace but never released. See java.io.Closeable for information on "
        + "avoiding resource leaks.", s);
  }
}
