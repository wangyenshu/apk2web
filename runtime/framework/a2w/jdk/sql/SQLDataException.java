package a2w.jdk.sql;

/** java.sql.SQLDataException */
public class SQLDataException extends a2w.jdk.sql.SQLNonTransientException {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SQLDataException(a2w.Hidden hidden) { super((a2w.Hidden) null); }
  public SQLDataException() { super(); }
  public SQLDataException(java.lang.String reason) { super(reason); }
  public SQLDataException(java.lang.String reason, java.lang.String SQLState) { super(reason, SQLState); }
  public SQLDataException(java.lang.String reason, java.lang.String SQLState, int vendorCode) { super(reason, SQLState, vendorCode); }
  public SQLDataException(java.lang.String reason, java.lang.String SQLState, int vendorCode, java.lang.Throwable cause) { super(reason, SQLState, vendorCode, cause); }
  public SQLDataException(java.lang.String reason, java.lang.String SQLState, java.lang.Throwable cause) { super(reason, SQLState, cause); }
  public SQLDataException(java.lang.String reason, java.lang.Throwable cause) { super(reason, cause); }
  public SQLDataException(java.lang.Throwable cause) { super(cause); }
}
