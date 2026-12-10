package a2w.jdk.util.logging;

/** java.util.logging.LoggingPermission: Android's legacy security model, where permission objects grant everything. */
public final class LoggingPermission extends a2w.jdk.security.BasicPermission {
  public LoggingPermission(java.lang.String name, java.lang.String actions) throws java.lang.IllegalArgumentException { super("", ""); }
}
