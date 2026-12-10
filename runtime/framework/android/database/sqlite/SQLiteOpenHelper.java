package android.database.sqlite;

import android.content.Context;
import android.database.DatabaseErrorHandler;
import java.io.File;

public abstract class SQLiteOpenHelper implements AutoCloseable {
  private static final String TAG = "SQLiteOpenHelper";
  private final Context mContext;
  private final String mName;
  private final int mNewVersion, mMinimumSupportedVersion;
  private final SQLiteDatabase.CursorFactory mFactory;
  private final DatabaseErrorHandler mErrorHandler;
  private SQLiteDatabase mDatabase;
  private boolean mIsInitializing;
  public SQLiteOpenHelper(Context context, String name, SQLiteDatabase.CursorFactory factory, int version) { this(context, name, factory, version, null); }
  public SQLiteOpenHelper(Context context, String name, SQLiteDatabase.CursorFactory factory, int version, DatabaseErrorHandler errorHandler) { this(context, name, factory, version, 0, errorHandler); }
  public SQLiteOpenHelper(Context context, String name, int version, SQLiteDatabase.OpenParams openParams) {
    this(context, name, openParams.getCursorFactory(), version, 0, openParams.getErrorHandler());
    mOpenParamsBuilder = openParams.toBuilder();
  }
  /** the parameters the next open uses (as AOSP's helper keeps them) */
  private SQLiteDatabase.OpenParams.Builder mOpenParamsBuilder = new SQLiteDatabase.OpenParams.Builder();
  public SQLiteOpenHelper(Context context, String name, SQLiteDatabase.CursorFactory factory, int version, int minimumSupportedVersion, DatabaseErrorHandler errorHandler) {
    if (version < 1) throw new IllegalArgumentException("Version must be >= 1, was " + version);
    mContext = context; mName = name; mFactory = factory; mNewVersion = version; mMinimumSupportedVersion = Math.max(0, minimumSupportedVersion); mErrorHandler = errorHandler;
  }
  public String getDatabaseName() { return mName; }
  /** write-ahead logging: the page's databases keep their journal in memory, so the flag is kept for the open only */
  public void setWriteAheadLoggingEnabled(boolean enabled) {
    synchronized (this) {
      if (enabled) mOpenParamsBuilder.addOpenFlags(SQLiteDatabase.ENABLE_WRITE_AHEAD_LOGGING);
      else mOpenParamsBuilder.removeOpenFlags(SQLiteDatabase.ENABLE_WRITE_AHEAD_LOGGING);
    }
  }
  public void setLookasideConfig(int slotSize, int slotCount) {
    synchronized (this) {
      if (mDatabase != null && mDatabase.isOpen()) throw new IllegalStateException("Lookaside memory config cannot be changed after opening the database");
      mOpenParamsBuilder.setLookasideConfig(slotSize, slotCount);
    }
  }
  public void setOpenParams(SQLiteDatabase.OpenParams openParams) {
    java.util.Objects.requireNonNull(openParams);
    synchronized (this) {
      if (mDatabase != null && mDatabase.isOpen()) throw new IllegalStateException("OpenParams cannot be set after opening the database");
      mOpenParamsBuilder = new SQLiteDatabase.OpenParams.Builder(openParams);
    }
  }
  public void setIdleConnectionTimeout(long idleConnectionTimeoutMs) {
    synchronized (this) {
      if (mDatabase != null && mDatabase.isOpen()) throw new IllegalStateException("Connection timeout setting cannot be changed after opening the database");
      mOpenParamsBuilder.setIdleConnectionTimeout(idleConnectionTimeoutMs);
    }
  }
  public SQLiteDatabase getWritableDatabase() { synchronized (this) { return getDatabaseLocked(true); } }
  public SQLiteDatabase getReadableDatabase() { synchronized (this) { return getDatabaseLocked(false); } }
  private SQLiteDatabase getDatabaseLocked(boolean writable) {
    if (mDatabase != null) {
      if (!mDatabase.isOpen()) mDatabase = null;
      else return mDatabase;
    }
    if (mIsInitializing) throw new IllegalStateException("getDatabase called recursively");
    SQLiteDatabase db = null;
    try {
      mIsInitializing = true;
      if (mName == null) db = SQLiteDatabase.create(mFactory);
      else {
        File path = mContext.getDatabasePath(mName);
        SQLiteDatabase.OpenParams params = mOpenParamsBuilder.build();
        if (params.getJournalMode() != null || params.getSynchronousMode() != null) {
          db = SQLiteDatabase.openDatabase(path, new SQLiteDatabase.OpenParams.Builder(params).setCursorFactory(mFactory)
              .setErrorHandler(mErrorHandler).addOpenFlags(SQLiteDatabase.CREATE_IF_NECESSARY).build());
        } else {
          db = SQLiteDatabase.openDatabase(path.getPath(), mFactory, SQLiteDatabase.CREATE_IF_NECESSARY, mErrorHandler);
        }
      }
      onConfigure(db);
      final int version = db.getVersion();
      if (version != mNewVersion) {
        if (db.isReadOnly()) throw new SQLiteException("Can't upgrade read-only database from version " + db.getVersion() + " to " + mNewVersion + ": " + mName);
        if (version > 0 && version < mMinimumSupportedVersion) {
          File databaseFile = new File(db.getPath());
          onBeforeDelete(db);
          db.close();
          if (SQLiteDatabase.deleteDatabase(databaseFile)) { mIsInitializing = false; return getDatabaseLocked(writable); }
          throw new IllegalStateException("Unable to delete obsolete database " + mName + " with version " + version);
        }
        db.beginTransaction();
        try {
          if (version == 0) onCreate(db);
          else if (version > mNewVersion) onDowngrade(db, version, mNewVersion);
          else onUpgrade(db, version, mNewVersion);
          db.setVersion(mNewVersion);
          db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
      }
      onOpen(db);
      mDatabase = db;
      return db;
    } finally {
      mIsInitializing = false;
      if (db != null && db != mDatabase) db.close();
    }
  }
  public synchronized void close() {
    if (mIsInitializing) throw new IllegalStateException("Closed during initialization");
    if (mDatabase != null && mDatabase.isOpen()) { mDatabase.close(); mDatabase = null; }
  }
  public void onConfigure(SQLiteDatabase db) {}
  public void onBeforeDelete(SQLiteDatabase db) {}
  public abstract void onCreate(SQLiteDatabase db);
  public abstract void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion);
  public void onDowngrade(SQLiteDatabase db, int oldVersion, int newVersion) {
    throw new SQLiteException("Can't downgrade database from version " + oldVersion + " to " + newVersion);
  }
  public void onOpen(SQLiteDatabase db) {}
}
