package a2w;

import android.content.ContentProvider;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.pm.ProviderInfo;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.provider.Settings;
import java.io.FileNotFoundException;
import java.util.List;
import java.util.Map;

/**
 * SettingsProvider in the app's process (content://settings): the system, secure and global tables as rows of name and
 * value, inserts writing a setting as Settings.System.putString does (with its permission checks), the GET_ and PUT_
 * calls, and the default sounds' files: content://settings/system/ringtone (and notification_sound, alarm_alert and
 * their _cache forms) open the sound the setting names.
 */
public final class SettingsProvider extends ContentProvider {
  private static final String[] COLUMNS = {Settings.NameValueTable._ID, Settings.NameValueTable.NAME, Settings.NameValueTable.VALUE};

  public static void install(Context app) {
    SettingsProvider p = new SettingsProvider();
    ContentResolver.installProvider(p);
    ProviderInfo info = new ProviderInfo();
    info.authority = Settings.AUTHORITY;
    info.name = SettingsProvider.class.getName();
    info.packageName = "com.android.providers.settings";
    info.exported = true;
    p.attachInfo(app, info);
  }

  @Override public boolean onCreate() { return true; }

  private static String table(Uri uri) {
    List<String> s = uri.getPathSegments();
    if (s.isEmpty() || Settings.tableSnapshot(s.get(0)) == null) throw new IllegalArgumentException("Invalid URI: " + uri);
    return s.get(0);
  }

  @Override
  public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
    String table = table(uri);
    List<String> segments = uri.getPathSegments();
    String only = segments.size() > 1 ? segments.get(1) : null;
    if (only == null && selection != null && selectionArgs != null && selectionArgs.length == 1
        && selection.replace(" ", "").equalsIgnoreCase("name=?")) {
      only = selectionArgs[0];
    }
    String[] columns = projection == null ? COLUMNS : projection;
    MatrixCursor c = new MatrixCursor(columns);
    long id = 0;
    for (Map.Entry<String, String> e : Settings.tableSnapshot(table).entrySet()) {
      id++;
      if (only != null && !only.equals(e.getKey())) continue;
      Object[] row = new Object[columns.length];
      for (int i = 0; i < columns.length; i++) {
        switch (columns[i]) {
          case Settings.NameValueTable._ID: row[i] = id; break;
          case Settings.NameValueTable.NAME: row[i] = e.getKey(); break;
          case Settings.NameValueTable.VALUE: row[i] = read(table, e.getKey()); break;
          default: throw new IllegalArgumentException("Invalid column: " + columns[i]);
        }
      }
      c.addRow(row);
    }
    c.setNotificationUri(getContext().getContentResolver(), uri);
    return c;
  }

  private String read(String table, String name) {
    ContentResolver cr = getContext().getContentResolver();
    switch (table) {
      case "system": return Settings.System.getString(cr, name);
      case "secure": return Settings.Secure.getString(cr, name);
      default: return Settings.Global.getString(cr, name);
    }
  }

  private void write(String table, String name, String value) {
    ContentResolver cr = getContext().getContentResolver();
    switch (table) {
      case "system": Settings.System.putString(cr, name, value); break;
      case "secure": Settings.Secure.putString(cr, name, value); break;
      default: Settings.Global.putString(cr, name, value); break;
    }
  }

  @Override
  public String getType(Uri uri) {
    String table = table(uri);
    return (uri.getPathSegments().size() > 1 ? "vnd.android.cursor.item/" : "vnd.android.cursor.dir/") + table;
  }

  @Override
  public Uri insert(Uri uri, ContentValues values) {
    String table = table(uri);
    String name = values == null ? null : values.getAsString(Settings.NameValueTable.NAME);
    if (name == null) throw new IllegalArgumentException("Invalid name: null");
    write(table, name, values.getAsString(Settings.NameValueTable.VALUE));
    return Uri.withAppendedPath(Uri.parse("content://settings/" + table), name);
  }

  @Override
  public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
    throw new UnsupportedOperationException("Update not supported: use insert");
  }

  @Override
  public int delete(Uri uri, String selection, String[] selectionArgs) {
    throw new UnsupportedOperationException("Delete not supported");
  }

  @Override
  public Bundle call(String method, String arg, Bundle extras) {
    int us = method.indexOf('_');
    if (us < 0) return null;
    String op = method.substring(0, us), table = method.substring(us + 1);
    if (Settings.tableSnapshot(table) == null) return null;
    Bundle out = new Bundle();
    if (op.equals("GET")) {
      out.putString(Settings.NameValueTable.VALUE, read(table, arg));
      return out;
    }
    if (op.equals("PUT")) {
      write(table, arg, extras == null ? null : extras.getString(Settings.NameValueTable.VALUE));
      return out;
    }
    return null;
  }

  /** the default sounds: the file of the sound the setting names */
  @Override
  public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
    int type = RingtoneManager.getDefaultType(soundUri(uri));
    if (type == -1) throw new FileNotFoundException("Direct file access no longer supported; ringtone playback is available through android.media.Ringtone");
    Uri actual = RingtoneManager.getActualDefaultRingtoneUri(getContext(), type);
    if (actual == null) throw new FileNotFoundException("No default sound is set for " + uri);
    return getContext().getContentResolver().openFileDescriptor(actual, "r");
  }

  /** the setting's uri, for a cache uri (ringtone_cache and the like) too */
  private static Uri soundUri(Uri uri) {
    String last = uri.getLastPathSegment();
    if (last != null && last.endsWith("_cache")) {
      return Uri.withAppendedPath(Settings.System.CONTENT_URI, last.substring(0, last.length() - "_cache".length()));
    }
    return ContentProvider.getUriWithoutUserId(uri);
  }
}
