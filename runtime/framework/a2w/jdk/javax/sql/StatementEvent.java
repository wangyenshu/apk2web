package a2w.jdk.javax.sql;

/** javax.sql.StatementEvent: a pooled connection's prepared statement closed or failed, for StatementEventListeners */
public class StatementEvent extends java.util.EventObject {
  private final a2w.jdk.sql.PreparedStatement statement;
  private final a2w.jdk.sql.SQLException exception;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public StatementEvent(a2w.Hidden hidden) { super(new Object()); statement = null; exception = null; }
  public StatementEvent(PooledConnection con, a2w.jdk.sql.PreparedStatement statement) { this(con, statement, null); }
  public StatementEvent(PooledConnection con, a2w.jdk.sql.PreparedStatement statement, a2w.jdk.sql.SQLException exception) {
    super(con);
    this.statement = statement;
    this.exception = exception;
  }
  public a2w.jdk.sql.PreparedStatement getStatement() { return statement; }
  public a2w.jdk.sql.SQLException getSQLException() { return exception; }
}
