package a2w.jdk.security;

/** java.security.PrivilegedActionException: the checked exception a privileged action threw. */
public class PrivilegedActionException extends Exception {
  private static final long serialVersionUID = 4724086851538908602L;
  public PrivilegedActionException(Exception exception) { super(null, exception); }
  public Exception getException() { return (Exception) super.getCause(); }
  public Throwable getCause() { return super.getCause(); }
  public String toString() {
    String s = getClass().getName();
    Throwable cause = super.getCause();
    return cause != null ? s + ": " + cause.toString() : s;
  }
}
