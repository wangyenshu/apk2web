package a2w.jdk.sql;

/** java.sql.SQLTimeoutException */
public class SQLTimeoutException extends a2w.jdk.sql.SQLTransientException {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SQLTimeoutException(a2w.Hidden hidden) { super((a2w.Hidden) null); }
  public SQLTimeoutException() { super(); }
  public SQLTimeoutException(java.lang.String reason) { super(reason); }
  public SQLTimeoutException(java.lang.String reason, java.lang.String SQLState) { super(reason, SQLState); }
  public SQLTimeoutException(java.lang.String reason, java.lang.String SQLState, int vendorCode) { super(reason, SQLState, vendorCode); }
  public SQLTimeoutException(java.lang.String reason, java.lang.String SQLState, int vendorCode, java.lang.Throwable cause) { super(reason, SQLState, vendorCode, cause); }
  public SQLTimeoutException(java.lang.String reason, java.lang.String SQLState, java.lang.Throwable cause) { super(reason, SQLState, cause); }
  public SQLTimeoutException(java.lang.String reason, java.lang.Throwable cause) { super(reason, cause); }
  public SQLTimeoutException(java.lang.Throwable cause) { super(cause); }
}
