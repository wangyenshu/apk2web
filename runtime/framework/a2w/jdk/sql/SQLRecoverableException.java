package a2w.jdk.sql;

/** java.sql.SQLRecoverableException */
public class SQLRecoverableException extends a2w.jdk.sql.SQLException {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SQLRecoverableException(a2w.Hidden hidden) { super((a2w.Hidden) null); }
  public SQLRecoverableException() { super(); }
  public SQLRecoverableException(java.lang.String reason) { super(reason); }
  public SQLRecoverableException(java.lang.String reason, java.lang.String SQLState) { super(reason, SQLState); }
  public SQLRecoverableException(java.lang.String reason, java.lang.String SQLState, int vendorCode) { super(reason, SQLState, vendorCode); }
  public SQLRecoverableException(java.lang.String reason, java.lang.String SQLState, int vendorCode, java.lang.Throwable cause) { super(reason, SQLState, vendorCode, cause); }
  public SQLRecoverableException(java.lang.String reason, java.lang.String SQLState, java.lang.Throwable cause) { super(reason, SQLState, cause); }
  public SQLRecoverableException(java.lang.String reason, java.lang.Throwable cause) { super(reason, cause); }
  public SQLRecoverableException(java.lang.Throwable cause) { super(cause); }
}
