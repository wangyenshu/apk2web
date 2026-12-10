package a2w.jdk.sql;

import java.util.Iterator;
import java.util.NoSuchElementException;

/**
 * java.sql.SQLException: a database error with its SQLState, vendor code, and the chain of exceptions that followed it.
 */
public class SQLException extends Exception implements Iterable<Throwable> {
  private static final long serialVersionUID = 2135244094396331484L;
  private String SQLState;
  private int vendorCode;
  private volatile SQLException next;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SQLException(a2w.Hidden hidden) { super(); }
  public SQLException(String reason, String SQLState, int vendorCode) {
    super(reason);
    this.SQLState = SQLState;
    this.vendorCode = vendorCode;
  }
  public SQLException(String reason, String SQLState) { this(reason, SQLState, 0); }
  public SQLException(String reason) { this(reason, null, 0); }
  public SQLException() { super(); }
  public SQLException(Throwable cause) { super(cause); }
  public SQLException(String reason, Throwable cause) { super(reason, cause); }
  public SQLException(String reason, String sqlState, Throwable cause) { this(reason, sqlState, 0, cause); }
  public SQLException(String reason, String sqlState, int vendorCode, Throwable cause) {
    super(reason, cause);
    this.SQLState = sqlState;
    this.vendorCode = vendorCode;
  }

  public String getSQLState() { return SQLState; }
  public int getErrorCode() { return vendorCode; }
  public SQLException getNextException() { return next; }

  /** adds ex at the end of the chain */
  public void setNextException(SQLException ex) {
    synchronized (this) {
      SQLException current = this;
      while (current.next != null) current = current.next;
      current.next = ex;
    }
  }

  /** this exception, then its causes, then each next exception followed by its causes */
  public Iterator<Throwable> iterator() {
    return new Iterator<Throwable>() {
      private SQLException exception = SQLException.this;
      private Throwable pending = SQLException.this;

      public boolean hasNext() {
        if (pending != null) return true;
        return exception != null && exception.getNextException() != null;
      }

      public Throwable next() {
        if (pending == null) {
          if (exception == null || exception.getNextException() == null) throw new NoSuchElementException();
          exception = exception.getNextException();
          pending = exception;
        }
        Throwable t = pending;
        pending = t.getCause();
        return t;
      }
    };
  }
}
