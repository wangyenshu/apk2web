package a2w.jdk.sql;

/** java.sql.BatchUpdateException: a batch that failed, with the update counts of its commands that ran. */
public class BatchUpdateException extends SQLException {
  private static final long serialVersionUID = 5977529877145521757L;
  private final int[] updateCounts;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public BatchUpdateException(a2w.Hidden hidden) { super((a2w.Hidden) null); updateCounts = null; }
  public BatchUpdateException(String reason, String SQLState, int vendorCode, int[] updateCounts) {
    super(reason, SQLState, vendorCode);
    this.updateCounts = updateCounts == null ? null : updateCounts.clone();
  }
  public BatchUpdateException(String reason, String SQLState, int[] updateCounts) { this(reason, SQLState, 0, updateCounts); }
  public BatchUpdateException(String reason, int[] updateCounts) { this(reason, null, 0, updateCounts); }
  public BatchUpdateException(int[] updateCounts) { this(null, null, 0, updateCounts); }
  public BatchUpdateException() { this(null, null, 0, null); }
  public BatchUpdateException(Throwable cause) { this(cause == null ? null : cause.toString(), null, 0, null, cause); }
  public BatchUpdateException(int[] updateCounts, Throwable cause) { this(cause == null ? null : cause.toString(), null, 0, updateCounts, cause); }
  public BatchUpdateException(String reason, int[] updateCounts, Throwable cause) { this(reason, null, 0, updateCounts, cause); }
  public BatchUpdateException(String reason, String SQLState, int[] updateCounts, Throwable cause) { this(reason, SQLState, 0, updateCounts, cause); }
  public BatchUpdateException(String reason, String SQLState, int vendorCode, int[] updateCounts, Throwable cause) {
    super(reason, SQLState, vendorCode, cause);
    this.updateCounts = updateCounts == null ? null : updateCounts.clone();
  }

  public int[] getUpdateCounts() { return updateCounts == null ? null : updateCounts.clone(); }
}
