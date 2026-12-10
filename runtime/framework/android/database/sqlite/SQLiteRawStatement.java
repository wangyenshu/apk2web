package android.database.sqlite;

import java.io.Closeable;
import java.util.ArrayList;
import java.util.Objects;

/**
 * android.database.sqlite.SQLiteRawStatement (API 35): a statement the app binds, steps and reads column by column, as
 * AOSP's (made inside a transaction, used on its thread, closed when the transaction is marked successful or ends). The
 * statement is sql.js's: bindings are applied when it first steps after a reset, as sqlite3_bind_* would have left
 * them; the parameters (count, names, indexes) are read from the SQL as SQLite numbers them.
 */
public final class SQLiteRawStatement implements Closeable {
  public static final int SQLITE_DATA_TYPE_INTEGER = 1;
  public static final int SQLITE_DATA_TYPE_FLOAT = 2;
  public static final int SQLITE_DATA_TYPE_TEXT = 3;
  public static final int SQLITE_DATA_TYPE_BLOB = 4;
  public static final int SQLITE_DATA_TYPE_NULL = 5;
  private static final int SQLITE_BUSY = 5, SQLITE_LOCKED = 6, SQLITE_ROW = 100, SQLITE_DONE = 101;

  private final SQLiteDatabase mDatabase;
  private final String mSql;
  private Thread mThread;
  private final int mStatement;
  /** the parameters: name by index (index 1 at 0; null for an anonymous "?") */
  private final ArrayList<String> mParams = new ArrayList<>();
  private Object[] mBindings;
  /** stepped since the last reset (bindings then need a reset first, as sqlite3_bind_* says SQLITE_MISUSE) */
  private boolean mStarted;
  private Object[] mRow;

  SQLiteRawStatement(SQLiteDatabase db, String sql) {
    mThread = Thread.currentThread();
    mDatabase = db;
    db.throwIfNoTransaction();
    db.throwIfTransactionMarkedSuccessful();
    mSql = sql;
    mStatement = db.prepareRaw(sql, this);
    parseParameters(sql);
    mBindings = new Object[mParams.size()];
  }

  /** SQLite's parameter numbering: ?NNN takes that index, "?" the next, a :name, @name or $name its first index */
  private void parseParameters(String sql) {
    int n = sql.length(), i = 0;
    while (i < n) {
      char c = sql.charAt(i);
      if (c == '\'' || c == '"' || c == '`') {
        int j = i + 1;
        while (j < n) {
          if (sql.charAt(j) == c) {
            if (j + 1 < n && sql.charAt(j + 1) == c) { j += 2; continue; }
            break;
          }
          j++;
        }
        i = j + 1;
      } else if (c == '[') {
        int j = sql.indexOf(']', i + 1);
        i = j < 0 ? n : j + 1;
      } else if (c == '-' && i + 1 < n && sql.charAt(i + 1) == '-') {
        int j = sql.indexOf('\n', i);
        i = j < 0 ? n : j + 1;
      } else if (c == '/' && i + 1 < n && sql.charAt(i + 1) == '*') {
        int j = sql.indexOf("*/", i + 2);
        i = j < 0 ? n : j + 2;
      } else if (c == ';') {
        break;   // only the first statement is prepared
      } else if (c == '?') {
        int j = i + 1;
        while (j < n && Character.isDigit(sql.charAt(j))) j++;
        if (j > i + 1) {
          int index = Integer.parseInt(sql.substring(i + 1, j));
          while (mParams.size() < index) mParams.add(null);
          if (mParams.get(index - 1) == null) mParams.set(index - 1, sql.substring(i, j));
        } else {
          mParams.add(null);
        }
        i = j;
      } else if ((c == ':' || c == '@' || c == '$') && i + 1 < n && isNameChar(sql.charAt(i + 1))) {
        int j = i + 1;
        while (j < n && isNameChar(sql.charAt(j))) j++;
        String name = sql.substring(i, j);
        if (!mParams.contains(name)) mParams.add(name);
        i = j;
      } else {
        i++;
      }
    }
  }

  private static boolean isNameChar(char c) { return Character.isLetterOrDigit(c) || c == '_' || c > 0x7f; }

  private void throwIfInvalid() {
    if (mThread != Thread.currentThread()) {
      if (mThread == null) throw new IllegalStateException("method called on a closed statement");
      throw new IllegalStateException("method called on a foreign thread: " + mThread);
    }
  }

  private static void throwIfInvalidBounds(int arrayLength, int offset, int length) {
    if (arrayLength < 0) throw new IllegalArgumentException("invalid array length " + arrayLength);
    if (offset < 0 || offset >= arrayLength) throw new IllegalArgumentException("invalid offset " + offset + " for array length " + arrayLength);
    if (length <= 0 || ((arrayLength - offset) < length)) {
      throw new IllegalArgumentException("invalid offset " + offset + " and length " + length + " for array length " + arrayLength);
    }
  }

  @Override public void close() {
    if (mThread != null) {
      throwIfInvalid();
      mDatabase.releaseRaw(mStatement, this);
      mThread = null;
      mRow = null;
    }
  }

  /** the transaction closes it (setTransactionSuccessful or its end), whatever thread that is */
  void closeFromDatabase() {
    if (mThread == null) return;
    a2w.Sql.stmtFree(mStatement);
    mThread = null;
    mRow = null;
  }

  public boolean isOpen() { return mThread != null; }

  public boolean step() {
    throwIfInvalid();
    int err = a2w.Sql.step(mStatement, mStarted ? null : mBindings, true);
    mStarted = true;
    switch (err) {
      case SQLITE_ROW: mRow = a2w.Sql.row(mStatement); return true;
      case SQLITE_DONE: mRow = null; return false;
      case SQLITE_BUSY: throw new SQLiteDatabaseLockedException("database " + mDatabase + " busy");
      case SQLITE_LOCKED: throw new SQLiteDatabaseLockedException("database " + mDatabase + " locked");
    }
    throw new SQLiteException("unknown error " + err);
  }

  /** sqlite3_step's code: SQLITE_ROW (100), SQLITE_DONE (101) or an error code, without throwing */
  public int stepNoThrow() {
    throwIfInvalid();
    int err = a2w.Sql.step(mStatement, mStarted ? null : mBindings, false);
    mStarted = true;
    mRow = err == SQLITE_ROW ? a2w.Sql.row(mStatement) : null;
    return err;
  }

  public void reset() {
    throwIfInvalid();
    a2w.Sql.stmtReset(mStatement);
    mStarted = false;
    mRow = null;
  }

  public void clearBindings() {
    throwIfInvalid();
    java.util.Arrays.fill(mBindings, null);
  }

  public int getParameterCount() {
    throwIfInvalid();
    return mParams.size();
  }

  /** the index of the named parameter (with its prefix: ":name"), or 0 */
  public int getParameterIndex(String name) {
    Objects.requireNonNull(name);
    throwIfInvalid();
    int i = mParams.indexOf(name);
    return i < 0 ? 0 : i + 1;
  }

  /** the parameter's name with its prefix, or null for "?" (and an index out of range) */
  public String getParameterName(int parameterIndex) {
    throwIfInvalid();
    return parameterIndex < 1 || parameterIndex > mParams.size() ? null : mParams.get(parameterIndex - 1);
  }

  private void bind(int parameterIndex, Object value) {
    if (mStarted) throw new SQLiteMisuseException("bad parameter or other API misuse (code 21): the statement must be reset before binding");
    if (parameterIndex < 1 || parameterIndex > mBindings.length) {
      throw new SQLiteBindOrColumnIndexOutOfRangeException("column index out of range (code 25)");
    }
    mBindings[parameterIndex - 1] = value;
  }

  public void bindBlob(int parameterIndex, byte[] value) {
    Objects.requireNonNull(value);
    throwIfInvalid();
    bind(parameterIndex, value.clone());
  }

  public void bindBlob(int parameterIndex, byte[] value, int offset, int length) {
    Objects.requireNonNull(value);
    throwIfInvalid();
    throwIfInvalidBounds(value.length, offset, length);
    bind(parameterIndex, java.util.Arrays.copyOfRange(value, offset, offset + length));
  }

  public void bindDouble(int parameterIndex, double value) {
    throwIfInvalid();
    bind(parameterIndex, value);
  }

  public void bindInt(int parameterIndex, int value) {
    throwIfInvalid();
    bind(parameterIndex, (long) value);
  }

  public void bindLong(int parameterIndex, long value) {
    throwIfInvalid();
    bind(parameterIndex, value);
  }

  public void bindNull(int parameterIndex) {
    throwIfInvalid();
    bind(parameterIndex, null);
  }

  public void bindText(int parameterIndex, String value) {
    Objects.requireNonNull(value);
    throwIfInvalid();
    bind(parameterIndex, value);
  }

  public int getResultColumnCount() {
    throwIfInvalid();
    return a2w.Sql.stmtColumnCount(mStatement);
  }

  /** a column of the current row (sqlite3_data_count: none without a row) */
  private Object column(int columnIndex) {
    if (mRow == null || columnIndex < 0 || columnIndex >= mRow.length) {
      throw new SQLiteBindOrColumnIndexOutOfRangeException("column index out of range (code 25)");
    }
    return mRow[columnIndex];
  }

  public int getColumnType(int columnIndex) {
    throwIfInvalid();
    Object v = column(columnIndex);
    if (v == null) return SQLITE_DATA_TYPE_NULL;
    if (v instanceof Long) return SQLITE_DATA_TYPE_INTEGER;
    if (v instanceof Double) return SQLITE_DATA_TYPE_FLOAT;
    if (v instanceof String) return SQLITE_DATA_TYPE_TEXT;
    return SQLITE_DATA_TYPE_BLOB;
  }

  public String getColumnName(int columnIndex) {
    throwIfInvalid();
    if (columnIndex < 0 || columnIndex >= a2w.Sql.stmtColumnCount(mStatement)) {
      throw new SQLiteBindOrColumnIndexOutOfRangeException("column index out of range (code 25)");
    }
    return a2w.Sql.stmtColumnName(mStatement, columnIndex);
  }

  /** sqlite3_column_bytes: a blob's or text's bytes (UTF-8), a number's as text */
  public int getColumnLength(int columnIndex) {
    throwIfInvalid();
    Object v = column(columnIndex);
    if (v == null) return 0;
    if (v instanceof byte[]) return ((byte[]) v).length;
    return text(v).getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
  }

  /** the value as bytes (text as UTF-8, a number as its text), or null for NULL */
  public byte[] getColumnBlob(int columnIndex) {
    throwIfInvalid();
    Object v = column(columnIndex);
    if (v == null) return null;
    if (v instanceof byte[]) return ((byte[]) v).clone();
    return text(v).getBytes(java.nio.charset.StandardCharsets.UTF_8);
  }

  /** copies the value's bytes from srcOffset into the buffer; the count copied */
  public int readColumnBlob(int columnIndex, byte[] buffer, int offset, int length, int srcOffset) {
    Objects.requireNonNull(buffer);
    throwIfInvalid();
    throwIfInvalidBounds(buffer.length, offset, length);
    Object v = column(columnIndex);
    byte[] b = v == null ? new byte[0] : v instanceof byte[] ? (byte[]) v : text(v).getBytes(java.nio.charset.StandardCharsets.UTF_8);
    if (srcOffset < 0 || srcOffset > b.length) throw new IllegalArgumentException("invalid source offset " + srcOffset);
    int n = Math.min(length, b.length - srcOffset);
    System.arraycopy(b, srcOffset, buffer, offset, n);
    return n;
  }

  public double getColumnDouble(int columnIndex) {
    throwIfInvalid();
    return a2w.SqlValues.asDouble(column(columnIndex));
  }

  public int getColumnInt(int columnIndex) {
    throwIfInvalid();
    return (int) a2w.SqlValues.asLong(column(columnIndex));
  }

  public long getColumnLong(int columnIndex) {
    throwIfInvalid();
    return a2w.SqlValues.asLong(column(columnIndex));
  }

  public String getColumnText(int columnIndex) {
    throwIfInvalid();
    Object v = column(columnIndex);
    return v == null ? null : text(v);
  }

  private static String text(Object v) { return a2w.SqlValues.text(v); }

  @Override public String toString() {
    return isOpen() ? "SQLiteRawStatement: " + mSql : "SQLiteRawStatement: (closed) " + mSql;
  }
}
