package a2w.jdk.javax.sql;

/** javax.sql.ConnectionEvent: a pooled connection's close or error, for ConnectionEventListeners */
public class ConnectionEvent extends java.util.EventObject {
  private final a2w.jdk.sql.SQLException ex;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public ConnectionEvent(a2w.Hidden hidden) { super(new Object()); ex = null; }
  public ConnectionEvent(PooledConnection con) { this(con, null); }
  public ConnectionEvent(PooledConnection con, a2w.jdk.sql.SQLException ex) {
    super(con);
    this.ex = ex;
  }
  public a2w.jdk.sql.SQLException getSQLException() { return ex; }
}
