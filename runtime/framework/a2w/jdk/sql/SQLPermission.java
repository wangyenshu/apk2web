package a2w.jdk.sql;

/** java.sql.SQLPermission: Android's legacy security model, where permission objects grant everything. */
public final class SQLPermission extends a2w.jdk.security.BasicPermission {
  public SQLPermission(java.lang.String name) { super(""); }
  public SQLPermission(java.lang.String name, java.lang.String actions) { super("", ""); }
}
