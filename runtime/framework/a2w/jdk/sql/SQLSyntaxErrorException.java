package a2w.jdk.sql;

/** java.sql.SQLSyntaxErrorException */
public class SQLSyntaxErrorException extends a2w.jdk.sql.SQLNonTransientException {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SQLSyntaxErrorException(a2w.Hidden hidden) { super((a2w.Hidden) null); }
  public SQLSyntaxErrorException() { super(); }
  public SQLSyntaxErrorException(java.lang.String reason) { super(reason); }
  public SQLSyntaxErrorException(java.lang.String reason, java.lang.String SQLState) { super(reason, SQLState); }
  public SQLSyntaxErrorException(java.lang.String reason, java.lang.String SQLState, int vendorCode) { super(reason, SQLState, vendorCode); }
  public SQLSyntaxErrorException(java.lang.String reason, java.lang.String SQLState, int vendorCode, java.lang.Throwable cause) { super(reason, SQLState, vendorCode, cause); }
  public SQLSyntaxErrorException(java.lang.String reason, java.lang.String SQLState, java.lang.Throwable cause) { super(reason, SQLState, cause); }
  public SQLSyntaxErrorException(java.lang.String reason, java.lang.Throwable cause) { super(reason, cause); }
  public SQLSyntaxErrorException(java.lang.Throwable cause) { super(cause); }
}
