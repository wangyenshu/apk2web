package a2w.jdk.sql;

/** java.sql.SQLTransactionRollbackException */
public class SQLTransactionRollbackException extends a2w.jdk.sql.SQLTransientException {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SQLTransactionRollbackException(a2w.Hidden hidden) { super((a2w.Hidden) null); }
  public SQLTransactionRollbackException() { super(); }
  public SQLTransactionRollbackException(java.lang.String reason) { super(reason); }
  public SQLTransactionRollbackException(java.lang.String reason, java.lang.String SQLState) { super(reason, SQLState); }
  public SQLTransactionRollbackException(java.lang.String reason, java.lang.String SQLState, int vendorCode) { super(reason, SQLState, vendorCode); }
  public SQLTransactionRollbackException(java.lang.String reason, java.lang.String SQLState, int vendorCode, java.lang.Throwable cause) { super(reason, SQLState, vendorCode, cause); }
  public SQLTransactionRollbackException(java.lang.String reason, java.lang.String SQLState, java.lang.Throwable cause) { super(reason, SQLState, cause); }
  public SQLTransactionRollbackException(java.lang.String reason, java.lang.Throwable cause) { super(reason, cause); }
  public SQLTransactionRollbackException(java.lang.Throwable cause) { super(cause); }
}
