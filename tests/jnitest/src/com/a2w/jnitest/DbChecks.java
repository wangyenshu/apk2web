package com.a2w.jnitest;

import android.database.ContentObserver;
import android.database.Cursor;
import android.database.CursorWindow;
import android.database.sqlite.SQLiteBindOrColumnIndexOutOfRangeException;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteMisuseException;
import android.database.sqlite.SQLiteRawStatement;
import android.net.Uri;
import java.util.Arrays;

/** SQLiteRawStatement (binding, stepping, reading columns), the connection's counters, custom functions, open params. */
final class DbChecks {
  private DbChecks() {}

  static void run(MainActivity t) {
    StringBuilder b = new StringBuilder();
    try {
      SQLiteDatabase db = SQLiteDatabase.create(null);
      db.execSQL("CREATE TABLE t (id INTEGER PRIMARY KEY, name TEXT, score REAL, data BLOB)");
      boolean outside = false;
      try { db.createRawStatement("SELECT 1"); } catch (IllegalStateException e) { outside = true; }
      try { db.getLastInsertRowId(); outside = false; } catch (IllegalStateException e) { /* expected */ }
      db.beginTransaction();
      boolean params, inserted, misuse = false;
      SQLiteRawStatement ins = db.createRawStatement("INSERT INTO t (name, score, data) VALUES (?1, :score, ?) -- a ? in a comment");
      params = ins.getParameterCount() == 3 && "?1".equals(ins.getParameterName(1)) && ins.getParameterIndex(":score") == 2
          && ins.getParameterName(3) == null && ins.getParameterIndex(":none") == 0;
      ins.bindText(1, "ann");
      ins.bindDouble(2, 1.5);
      ins.bindBlob(3, new byte[] {9, 1, 2, 3, 9}, 1, 3);
      boolean done = !ins.step();
      inserted = done && db.getLastInsertRowId() == 1 && db.getLastChangedRowCount() == 1;
      try { ins.bindText(1, "x"); } catch (SQLiteMisuseException e) { misuse = true; }
      ins.reset();
      ins.clearBindings();
      ins.bindText(1, "bob");
      ins.bindLong(2, 7);
      ins.step();
      inserted &= db.getLastInsertRowId() == 2 && db.getTotalChangedRowCount() >= 2;
      ins.close();
      SQLiteRawStatement q = db.createRawStatement("SELECT name, score, data, length(name) FROM t ORDER BY id");
      boolean columns = q.getResultColumnCount() == 4 && "name".equals(q.getColumnName(0)) && q.step();
      byte[] buf = new byte[4];
      columns &= "ann".equals(q.getColumnText(0)) && q.getColumnType(1) == SQLiteRawStatement.SQLITE_DATA_TYPE_FLOAT
          && q.getColumnDouble(1) == 1.5 && Arrays.equals(q.getColumnBlob(2), new byte[] {1, 2, 3}) && q.getColumnLength(2) == 3
          && q.readColumnBlob(2, buf, 0, 2, 1) == 2 && buf[0] == 2 && buf[1] == 3 && q.getColumnInt(3) == 3
          && q.getColumnType(2) == SQLiteRawStatement.SQLITE_DATA_TYPE_BLOB && q.getColumnType(3) == SQLiteRawStatement.SQLITE_DATA_TYPE_INTEGER;
      columns &= q.step() && "bob".equals(q.getColumnText(0)) && q.getColumnLong(1) == 7 && q.getColumnType(2) == SQLiteRawStatement.SQLITE_DATA_TYPE_NULL
          && q.getColumnBlob(2) == null && !q.step();
      boolean noRow = false;
      try { q.getColumnText(0); } catch (SQLiteBindOrColumnIndexOutOfRangeException e) { noRow = true; }
      SQLiteRawStatement left = db.createRawStatement("SELECT count(*) FROM t");
      db.setTransactionSuccessful();
      boolean closedBySuccess = !q.isOpen() && !left.isOpen();
      db.endTransaction();
      b.append(outside).append(' ').append(params).append(' ').append(inserted).append(' ').append(misuse).append(' ').append(columns)
          .append(' ').append(noRow).append(' ').append(closedBySuccess);
      // functions SQL can call
      db.setCustomScalarFunction("SHOUT", s -> s == null ? null : s.toUpperCase());
      db.setCustomAggregateFunction("LONGEST", (x, y) -> x.length() >= y.length() ? x : y);
      db.execSQL("INSERT INTO t (name) VALUES ('carol')");
      String shout = null, longest = null;
      try (Cursor c = db.rawQuery("SELECT SHOUT(name) FROM t ORDER BY id", null)) { if (c.moveToFirst()) shout = c.getString(0); }
      try (Cursor c = db.rawQuery("SELECT LONGEST(name) FROM t", null)) { if (c.moveToFirst()) longest = c.getString(0); }
      boolean functions = "ANN".equals(shout) && "carol".equals(longest);
      b.append(" fn=").append(shout).append('/').append(longest);
      db.close();
      // open params
      SQLiteDatabase.OpenParams p = new SQLiteDatabase.OpenParams.Builder().setJournalMode("MEMORY").setSynchronousMode("OFF")
          .setLookasideConfig(0, 0).setIdleConnectionTimeout(1000).build();
      boolean openParams = "MEMORY".equals(p.getJournalMode()) && "OFF".equals(p.getSynchronousMode()) && p.getLookasideSlotCount() == 0
          && p.getIdleConnectionTimeout() == 1000 && new SQLiteDatabase.OpenParams.Builder().build().getJournalMode() == null;
      boolean badLookaside = false;
      try { new SQLiteDatabase.OpenParams.Builder().setLookasideConfig(0, 5); } catch (IllegalArgumentException e) { badLookaside = true; }
      openParams &= badLookaside;
      // a cursor window's cells, and its parcel
      CursorWindow w = new CursorWindow("w");
      w.setNumColumns(2);
      w.allocRow();
      w.putLong(5, 0, 0);
      w.putNull(0, 1);
      android.os.Parcel parcel = android.os.Parcel.obtain();
      w.writeToParcel(parcel, 0);
      parcel.setDataPosition(0);
      CursorWindow back = CursorWindow.CREATOR.createFromParcel(parcel);
      parcel.recycle();
      @SuppressWarnings("deprecation")
      boolean window = w.isLong(0, 0) && w.isNull(0, 1) && w.isBlob(0, 1) && w.isString(0, 1) && !w.isFloat(0, 0) && back.getLong(0, 0) == 5;
      // a content observer hears a collection of uris one by one
      final StringBuilder heard = new StringBuilder();
      ContentObserver o = new ContentObserver(null) {
        @Override public void onChange(boolean selfChange, Uri uri, int flags) { heard.append(uri.getLastPathSegment()).append(flags); }
      };
      o.dispatchChange(false, Arrays.asList(Uri.parse("content://x/a"), Uri.parse("content://x/b")), 4);
      boolean observer = "a4b4".equals(heard.toString());
      b.append(" params=").append(openParams).append(" window=").append(window).append(" observer=").append(heard);
      t.check("SQLiteRawStatement: binding, stepping, columns, misuse, transaction rules; row counters; custom scalar and aggregate "
          + "functions; OpenParams; CursorWindow; ContentObserver collections", outside && params && inserted && misuse && columns && noRow
          && closedBySuccess && functions && openParams && window && observer, b.toString());
    } catch (Throwable e) { t.check("SQLiteRawStatement", false, b + " " + e); android.util.Log.e("JNITEST", "db", e); }
  }
}
