package a2w.jdk.sql;

/** java.sql.SQLWarning: a database warning, chained to the warnings that followed it. */
public class SQLWarning extends SQLException {
  private static final long serialVersionUID = 3917336774604784856L;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SQLWarning(a2w.Hidden hidden) { super((a2w.Hidden) null); }
  public SQLWarning(String reason, String SQLState, int vendorCode) { super(reason, SQLState, vendorCode); }
  public SQLWarning(String reason, String SQLState) { super(reason, SQLState); }
  public SQLWarning(String reason) { super(reason); }
  public SQLWarning() { super(); }
  public SQLWarning(Throwable cause) { super(cause); }
  public SQLWarning(String reason, Throwable cause) { super(reason, cause); }
  public SQLWarning(String reason, String SQLState, Throwable cause) { super(reason, SQLState, cause); }
  public SQLWarning(String reason, String SQLState, int vendorCode, Throwable cause) { super(reason, SQLState, vendorCode, cause); }

  public SQLWarning getNextWarning() {
    SQLException next = getNextException();
    if (next == null) return null;
    if (next instanceof SQLWarning) return (SQLWarning) next;
    throw new Error("SQLWarning chain holds value that is not a SQLWarning");
  }

  public void setNextWarning(SQLWarning w) { setNextException(w); }
}
