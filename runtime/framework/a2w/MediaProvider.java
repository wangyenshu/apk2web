package a2w;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.ClipData;
import android.content.ContentProvider;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ProviderInfo;
import android.content.res.AssetFileDescriptor;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.database.sqlite.SQLiteQueryBuilder;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Point;
import android.net.Uri;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.provider.MediaStore;
import android.text.TextUtils;
import android.util.Log;
import android.webkit.MimeTypeMap;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * MediaProvider in the app's process: the shared storage's media (content://media/...) as one files table in SQLite,
 * the files themselves under the external storage directory. Inserting creates the file in the item's collection
 * directory (Pictures/, Movies/, Music/, Download/... or the RELATIVE_PATH given, checked as MediaProvider checks it)
 * with a unique name; pending items stay out of queries unless asked for; finishing a pending item or closing a file
 * written through openFile scans it (size, and an image's size); renames move the file. Generations and versions
 * answer as MediaStore asks; the write, trash, favorite and delete requests ask the user in a dialog.
 */
public final class MediaProvider extends ContentProvider {
  private static final String TAG = "MediaProvider";
  static final int TYPE_NONE = 0, TYPE_IMAGE = 1, TYPE_AUDIO = 2, TYPE_VIDEO = 3, TYPE_PLAYLIST = 4, TYPE_SUBTITLE = 5, TYPE_DOCUMENT = 6;
  private static final String[] COLUMNS = {
      "_data TEXT", "_size INTEGER", "_display_name TEXT", "mime_type TEXT", "title TEXT", "date_added INTEGER", "date_modified INTEGER",
      "datetaken INTEGER", "date_expires INTEGER", "duration INTEGER", "orientation INTEGER", "width INTEGER", "height INTEGER",
      "resolution TEXT", "relative_path TEXT", "volume_name TEXT", "is_pending INTEGER DEFAULT 0", "is_trashed INTEGER DEFAULT 0",
      "is_favorite INTEGER DEFAULT 0", "is_download INTEGER DEFAULT 0", "is_drm INTEGER DEFAULT 0", "owner_package_name TEXT",
      "bucket_id INTEGER", "bucket_display_name TEXT", "document_id TEXT", "instance_id TEXT", "original_document_id TEXT",
      "media_type INTEGER DEFAULT 0", "parent INTEGER", "format INTEGER", "generation_added INTEGER", "generation_modified INTEGER",
      "artist TEXT", "album TEXT", "album_artist TEXT", "composer TEXT", "genre TEXT", "year INTEGER", "track INTEGER",
      "cd_track_number TEXT", "disc_number TEXT", "author TEXT", "writer TEXT", "compilation TEXT", "num_tracks INTEGER",
      "bitrate INTEGER", "capture_framerate REAL", "description TEXT", "picasa_id TEXT", "isprivate INTEGER", "latitude REAL",
      "longitude REAL", "mini_thumb_magic INTEGER", "language TEXT", "category TEXT", "tags TEXT", "bookmark INTEGER",
      "artist_id INTEGER", "album_id INTEGER", "genre_id INTEGER", "title_key TEXT", "artist_key TEXT", "album_key TEXT",
      "is_music INTEGER DEFAULT 0", "is_podcast INTEGER DEFAULT 0", "is_ringtone INTEGER DEFAULT 0", "is_alarm INTEGER DEFAULT 0",
      "is_notification INTEGER DEFAULT 0", "is_audiobook INTEGER DEFAULT 0", "is_recording INTEGER DEFAULT 0",
      "download_uri TEXT", "referer_uri TEXT", "xmp BLOB", "color_standard INTEGER", "color_transfer INTEGER",
      "color_range INTEGER", "special_format INTEGER", "_hash BLOB", "is_drm_protected INTEGER"};

  private SQLiteOpenHelper mHelper;
  private long mGeneration;

  private static MediaProvider sInstance;
  private static boolean sEnsuring;

  /** the default sounds' settings, set as at a device's first boot (when the page has SQLite for the media store) */
  public static void ensureDefaults() {
    if (sInstance == null || sEnsuring || !Sql.available()) return;
    sEnsuring = true;
    try {
      sInstance.db();
    } catch (RuntimeException e) {
      Log.w(TAG, "No media store for the default sounds", e);
    } finally {
      sEnsuring = false;
    }
  }

  /** the provider on the page: installed before the app's own */
  public static void install(Context app) {
    MediaProvider p = new MediaProvider();
    sInstance = p;
    ContentResolver.installProvider(p);
    ProviderInfo info = new ProviderInfo();
    info.authority = MediaStore.AUTHORITY;
    info.name = MediaProvider.class.getName();
    info.packageName = "com.android.providers.media";
    info.exported = true;
    p.attachInfo(app, info);
  }

  @Override public boolean onCreate() {
    final Context c = getContext();
    File dir = new File(c.getApplicationInfo().dataDir, ".a2w");
    dir.mkdirs();
    mSounds = new File(dir, "media/audio");
    mHelper = new SQLiteOpenHelper(c, new File(dir, "external.db").getPath(), null, 1) {
      @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE files (_id INTEGER PRIMARY KEY AUTOINCREMENT, " + TextUtils.join(", ", COLUMNS) + ")");
        db.execSQL("CREATE TABLE generation (value INTEGER)");
        db.execSQL("INSERT INTO generation VALUES (0)");
      }
      @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) { }
    };
    return true;
  }

  private File mSounds;
  private boolean mInternalReady;

  private SQLiteDatabase db() {
    SQLiteDatabase db = mHelper.getWritableDatabase();
    if (!mInternalReady) {
      mInternalReady = true;
      internalVolume(db);
    }
    return db;
  }

  // ---------------------------------------------------------------- the internal volume: the device's own sounds

  /** display name, directory, AudioColumns flag: generated tones in place of the system image's sounds */
  private static final String[][] SOUNDS = {
      {"Bell.wav", "ringtones", "is_ringtone"}, {"Chord.wav", "ringtones", "is_ringtone"},
      {"Ping.wav", "notifications", "is_notification"}, {"Pop.wav", "notifications", "is_notification"},
      {"Morning.wav", "alarms", "is_alarm"}, {"Beacon.wav", "alarms", "is_alarm"}};
  /** the defaults the system image names (ro.config.ringtone, ro.config.notification_sound, ro.config.alarm_alert) */
  public static final String DEFAULT_RINGTONE = "Bell.wav", DEFAULT_NOTIFICATION = "Ping.wav", DEFAULT_ALARM = "Morning.wav";
  private static final int RATE = 16000;

  /** the sounds' files (made again when missing) and rows; then the default sounds are set once, as at a device's first boot */
  private void internalVolume(SQLiteDatabase db) {
    for (String[] sound : SOUNDS) {
      File f = new File(new File(mSounds, sound[1]), sound[0]);
      if (!f.exists()) {
        f.getParentFile().mkdirs();
        try (FileOutputStream out = new FileOutputStream(f)) {
          out.write(wav(tone(sound[0])));
        } catch (IOException e) {
          Log.w(TAG, "Failed to write " + f, e);
          continue;
        }
      }
      try (Cursor c = db.rawQuery("SELECT _id FROM files WHERE _data=?", new String[] {f.getPath()})) {
        if (c.moveToFirst()) continue;
      }
      String title = sound[0].substring(0, sound[0].lastIndexOf('.'));
      ContentValues v = new ContentValues();
      v.put("_data", f.getPath());
      v.put("_display_name", sound[0]);
      v.put("title", title);
      v.put("title_key", title.toLowerCase(Locale.ROOT));
      v.put("mime_type", "audio/x-wav");
      v.put("_size", f.length());
      v.put("duration", (f.length() - 44) * 1000 / (RATE * 2));
      v.put("media_type", TYPE_AUDIO);
      v.put("volume_name", MediaStore.VOLUME_INTERNAL);
      v.put("relative_path", "media/audio/" + sound[1] + "/");
      v.put("bucket_id", f.getParent().toLowerCase(Locale.ROOT).hashCode());
      v.put("bucket_display_name", sound[1]);
      v.put("date_added", f.lastModified() / 1000);
      v.put("date_modified", f.lastModified() / 1000);
      v.put("artist", "<unknown>");
      v.put("album", sound[1]);
      v.put(sound[2], 1);
      v.put("owner_package_name", "com.android.providers.media");
      db.insert("files", null, v);
    }
    final Context c = getContext();
    android.os.SystemProperties.set("ro.config.ringtone", DEFAULT_RINGTONE);
    android.os.SystemProperties.set("ro.config.notification_sound", DEFAULT_NOTIFICATION);
    android.os.SystemProperties.set("ro.config.alarm_alert", DEFAULT_ALARM);
    sEnsuring = true;
    try {
      android.provider.Settings.runAsSystem(() -> android.media.RingtoneManager.ensureDefaultRingtones(c));
    } finally {
      sEnsuring = false;
    }
  }

  /** the tone a built-in sound is: 16 kHz mono 16-bit samples */
  private static short[] tone(String name) {
    float[] x;
    switch (name) {
      case "Chord.wav": {   // an arpeggio, then the chord
        x = new float[RATE * 3 / 2];
        float[] f = {523.25f, 659.25f, 783.99f};
        for (int n = 0; n < 3; n++) partial(x, n * RATE / 4, RATE / 4, f[n], 0.35f, 6f);
        for (float h : f) partial(x, RATE * 3 / 4, RATE * 3 / 4, h, 0.22f, 3f);
        break;
      }
      case "Ping.wav":
        x = new float[RATE * 2 / 5];
        partial(x, 0, x.length, 1567.98f, 0.5f, 12f);
        partial(x, 0, x.length, 3135.96f, 0.15f, 20f);
        break;
      case "Pop.wav": {     // a falling blip
        x = new float[RATE / 6];
        double ph = 0;
        for (int i = 0; i < x.length; i++) {
          double t = i / (double) x.length;
          ph += 2 * Math.PI * (700 - 500 * t) / RATE;
          x[i] = (float) (0.5 * Math.sin(ph) * (1 - t));
        }
        break;
      }
      case "Morning.wav":   // beeps, twice three
        x = new float[RATE * 3 / 2];
        for (int g = 0; g < 2; g++) for (int b = 0; b < 3; b++) partial(x, g * RATE * 3 / 4 + b * RATE / 5, RATE / 8, 880f, 0.45f, 0f);
        break;
      case "Beacon.wav":    // two tones taking turns
        x = new float[RATE * 3 / 2];
        for (int k = 0; k < 6; k++) partial(x, k * RATE / 4, RATE / 4 - RATE / 50, k % 2 == 0 ? 987.77f : 739.99f, 0.4f, 0f);
        break;
      default:              // Bell: struck twice, its partials dying away
        x = new float[RATE * 2];
        for (int k = 0; k < 2; k++) {
          partial(x, k * RATE, RATE, 659.25f, 0.4f, 3f);
          partial(x, k * RATE, RATE, 1318.5f, 0.18f, 5f);
          partial(x, k * RATE, RATE, 1977.75f, 0.08f, 8f);
        }
        break;
    }
    short[] out = new short[x.length];
    for (int i = 0; i < x.length; i++) out[i] = (short) Math.round(Math.max(-1f, Math.min(1f, x[i])) * 32767 * 0.9f);
    return out;
  }

  /** adds a sine from start for length samples, its amplitude decaying at the rate (per second), with 5 ms edges */
  private static void partial(float[] x, int start, int length, float hz, float amp, float decay) {
    int edge = RATE / 200;
    for (int i = 0; i < length && start + i < x.length; i++) {
      double t = i / (double) RATE;
      double env = amp * Math.exp(-decay * t) * Math.min(1, Math.min(i / (double) edge, (length - i) / (double) edge));
      x[start + i] += (float) (env * Math.sin(2 * Math.PI * hz * t));
    }
  }

  /** a RIFF WAVE file of the samples */
  private static byte[] wav(short[] samples) {
    int data = samples.length * 2;
    java.nio.ByteBuffer b = java.nio.ByteBuffer.allocate(44 + data).order(java.nio.ByteOrder.LITTLE_ENDIAN);
    b.put(new byte[] {'R', 'I', 'F', 'F'}).putInt(36 + data).put(new byte[] {'W', 'A', 'V', 'E', 'f', 'm', 't', ' '})
        .putInt(16).putShort((short) 1).putShort((short) 1).putInt(RATE).putInt(RATE * 2).putShort((short) 2).putShort((short) 16)
        .put(new byte[] {'d', 'a', 't', 'a'}).putInt(data);
    for (short v : samples) b.putShort(v);
    return b.array();
  }

  /** the camera's interface sounds (MediaActionSound's files in the system's media/audio/ui), as WAVE files */
  public static byte[] uiSound(String file) {
    float[] x;
    switch (file) {
      case "camera_click.ogg": {    // the shutter: two clicks, each a burst of noise ringing down
        x = new float[RATE / 4];
        long seed = 0x2545F491L;
        for (int k = 0; k < 2; k++) {
          int start = k * RATE * 7 / 100, len = RATE / 25;
          double lp = 0;
          for (int i = 0; i < len && start + i < x.length; i++) {
            seed = seed * 6364136223846793005L + 1442695040888963407L;
            double noise = ((seed >>> 33) / (double) (1L << 31)) - 1;
            lp += 0.35 * (noise - lp);
            double env = Math.exp(-i / (RATE * 0.006)) * (k == 0 ? 0.9 : 0.6);
            x[start + i] += (float) (lp * env);
          }
          partial(x, start, RATE / 30, 180f, k == 0 ? 0.5f : 0.35f, 60f);
        }
        break;
      }
      case "camera_focus.ogg":      // two quick high beeps
        x = new float[RATE / 5];
        for (int k = 0; k < 2; k++) partial(x, k * RATE * 6 / 100, RATE * 4 / 100, 2093f, 0.35f, 10f);
        break;
      case "VideoRecord.ogg":       // a rising pair
        x = new float[RATE * 2 / 5];
        partial(x, 0, RATE * 3 / 20, 659.25f, 0.4f, 4f);
        partial(x, RATE * 3 / 20, RATE / 4, 987.77f, 0.4f, 6f);
        break;
      default:                      // VideoStop: a falling pair
        x = new float[RATE * 2 / 5];
        partial(x, 0, RATE * 3 / 20, 987.77f, 0.4f, 4f);
        partial(x, RATE * 3 / 20, RATE / 4, 659.25f, 0.4f, 6f);
        break;
    }
    short[] out = new short[x.length];
    for (int i = 0; i < x.length; i++) out[i] = (short) Math.round(Math.max(-1f, Math.min(1f, x[i])) * 32767 * 0.9f);
    return wav(out);
  }

  /** Ringtone's fallback ring (R.raw.fallbackring): the bell */
  public static AssetFileDescriptor fallbackRing(Context context) {
    return new AssetFileDescriptor(ParcelFileDescriptor.fromData(wav(tone("Bell.wav")), "fallbackring.wav"), 0, AssetFileDescriptor.UNKNOWN_LENGTH);
  }

  private long nextGeneration() {
    SQLiteDatabase db = db();
    db.execSQL("UPDATE generation SET value = value + 1");
    try (Cursor c = db.rawQuery("SELECT value FROM generation", null)) {
      return mGeneration = c.moveToFirst() ? c.getLong(0) : 0;
    }
  }

  private long generation() {
    try (Cursor c = db().rawQuery("SELECT value FROM generation", null)) {
      return c.moveToFirst() ? c.getLong(0) : 0;
    }
  }

  // ---------------------------------------------------------------- uris

  /** a parsed media uri: volume, collection (images, video, audio, downloads, file), item id (-1: the collection) */
  private static final class Target {
    String volume, collection;
    long id = -1;
  }

  private static Target parse(Uri uri) {
    List<String> s = uri.getPathSegments();
    if (s.size() < 2) return null;
    Target t = new Target();
    t.volume = s.get(0);
    String a = s.get(1);
    int idAt;
    if (a.equals("images") || a.equals("video") || a.equals("audio")) {
      if (s.size() < 3 || !s.get(2).equals("media")) return null;
      t.collection = a;
      idAt = 3;
    } else if (a.equals("file") || a.equals("downloads") || a.equals("object")) {
      t.collection = a.equals("object") ? "file" : a;
      idAt = 2;
    } else {
      return null;
    }
    if (s.size() > idAt) {
      try { t.id = Long.parseLong(s.get(idAt)); } catch (NumberFormatException e) { return null; }
      if (s.size() > idAt + 1) return null;
    }
    return t;
  }

  private static int typeOf(String collection) {
    switch (collection) {
      case "images": return TYPE_IMAGE;
      case "video": return TYPE_VIDEO;
      case "audio": return TYPE_AUDIO;
      default: return -1;
    }
  }

  private static String collectionOf(int mediaType, boolean download) {
    switch (mediaType) {
      case TYPE_IMAGE: return "images";
      case TYPE_VIDEO: return "video";
      case TYPE_AUDIO: return "audio";
      default: return download ? "downloads" : "file";
    }
  }

  private static Uri itemUri(String volume, String collection, long id) {
    Uri.Builder b = new Uri.Builder().scheme(ContentResolver.SCHEME_CONTENT).authority(MediaStore.AUTHORITY).appendPath(volume)
        .appendPath(collection);
    if (collection.equals("images") || collection.equals("video") || collection.equals("audio")) b.appendPath("media");
    return ContentUris.withAppendedId(b.build(), id);
  }

  private static String volumeOf(String requested) {
    return MediaStore.VOLUME_EXTERNAL.equals(requested) ? MediaStore.VOLUME_EXTERNAL_PRIMARY : requested;
  }

  private static void checkVolume(String volume) {
    if (!MediaStore.VOLUME_EXTERNAL.equals(volume) && !MediaStore.VOLUME_EXTERNAL_PRIMARY.equals(volume)
        && !MediaStore.VOLUME_INTERNAL.equals(volume)) {
      throw new IllegalArgumentException("Volume " + volume + " not found");
    }
  }

  // ---------------------------------------------------------------- queries

  private void collectionWhere(SQLiteQueryBuilder qb, Target t, Bundle queryArgs, Uri uri) {
    int type = typeOf(t.collection);
    StringBuilder w = new StringBuilder("1");
    if (type >= 0) w.append(" AND media_type=").append(type);
    if (t.collection.equals("downloads")) w.append(" AND is_download=1");
    if (MediaStore.VOLUME_INTERNAL.equals(t.volume)) w.append(" AND volume_name='internal'");
    else w.append(" AND volume_name<>'internal'");
    if (t.id >= 0) w.append(" AND _id=").append(t.id);
    // as MediaProvider (off its FUSE thread): pending and trashed items are left out unless asked for; an item named by id is found
    int matchPending = queryArgs == null ? 0 : queryArgs.getInt(MediaStore.QUERY_ARG_MATCH_PENDING, 0);
    if (MediaStore.getIncludePending(uri)) matchPending = MediaStore.MATCH_INCLUDE;
    int matchTrashed = queryArgs == null ? 0 : queryArgs.getInt(MediaStore.QUERY_ARG_MATCH_TRASHED, 0);
    int matchFavorite = queryArgs == null ? 0 : queryArgs.getInt(MediaStore.QUERY_ARG_MATCH_FAVORITE, 0);
    if (t.id >= 0) matchPending = matchTrashed = MediaStore.MATCH_INCLUDE;
    w.append(match("is_pending", matchPending, MediaStore.MATCH_EXCLUDE));
    w.append(match("is_trashed", matchTrashed, MediaStore.MATCH_EXCLUDE));
    w.append(match("is_favorite", matchFavorite, MediaStore.MATCH_INCLUDE));
    qb.setTables("files");
    qb.appendWhere(w);
  }

  /** MATCH_DEFAULT (0) takes the default; MATCH_INCLUDE, MATCH_EXCLUDE, MATCH_ONLY */
  private static String match(String column, int match, int byDefault) {
    if (match == MediaStore.MATCH_DEFAULT) match = byDefault;
    switch (match) {
      case MediaStore.MATCH_EXCLUDE: return " AND " + column + "=0";
      case MediaStore.MATCH_ONLY: return " AND " + column + "=1";
      default: return "";
    }
  }

  @Override
  public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
    return query(uri, projection, ContentResolver.createSqlQueryBundle(selection, selectionArgs, sortOrder), null);
  }

  @Override
  public Cursor query(Uri uri, String[] projection, Bundle queryArgs, CancellationSignal signal) {
    Target t = parse(uri);
    if (t == null) throw new UnsupportedOperationException("Unknown or unsupported URL: " + uri);
    checkVolume(t.volume);
    if (queryArgs == null) queryArgs = Bundle.EMPTY;
    SQLiteQueryBuilder qb = new SQLiteQueryBuilder();
    collectionWhere(qb, t, queryArgs, uri);
    String sort = queryArgs.getString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER);
    if (sort == null && queryArgs.containsKey(ContentResolver.QUERY_ARG_SORT_COLUMNS)) sort = ContentResolver.createSqlSortClause(queryArgs);
    String limit = queryArgs.getString(ContentResolver.QUERY_ARG_SQL_LIMIT);
    if (limit == null && queryArgs.containsKey(ContentResolver.QUERY_ARG_LIMIT)) {
      limit = String.valueOf(queryArgs.getInt(ContentResolver.QUERY_ARG_LIMIT));
      if (queryArgs.containsKey(ContentResolver.QUERY_ARG_OFFSET)) limit += " OFFSET " + queryArgs.getInt(ContentResolver.QUERY_ARG_OFFSET);
    }
    Cursor c = qb.query(db(), projection, queryArgs.getString(ContentResolver.QUERY_ARG_SQL_SELECTION),
        queryArgs.getStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS), queryArgs.getString(ContentResolver.QUERY_ARG_SQL_GROUP_BY),
        queryArgs.getString(ContentResolver.QUERY_ARG_SQL_HAVING), sort, limit);
    c.setNotificationUri(getContext().getContentResolver(), uri);
    return c;
  }

  @Override
  public String getType(Uri uri) {
    Target t = parse(uri);
    if (t == null) return null;
    if (t.id >= 0) {
      try (Cursor c = db().rawQuery("SELECT mime_type FROM files WHERE _id=?", new String[] {String.valueOf(t.id)})) {
        return c.moveToFirst() ? c.getString(0) : null;
      }
    }
    switch (t.collection) {
      case "images": return "vnd.android.cursor.dir/image";
      case "video": return "vnd.android.cursor.dir/video";
      case "audio": return "vnd.android.cursor.dir/audio";
      default: return null;
    }
  }

  // ---------------------------------------------------------------- inserts

  private static final String[] IMAGE_DIRS = {"DCIM", "Pictures"};
  private static final String[] VIDEO_DIRS = {"DCIM", "Movies", "Pictures"};
  private static final String[] AUDIO_DIRS = {"Alarms", "Audiobooks", "Music", "Notifications", "Podcasts", "Recordings", "Ringtones"};
  private static final String[] DOWNLOAD_DIRS = {"Download"};
  private static final String[] FILE_DIRS = {"Download", "Documents", "DCIM", "Pictures", "Movies", "Music", "Alarms", "Audiobooks",
      "Notifications", "Podcasts", "Recordings", "Ringtones"};

  private static String[] allowed(String collection, int mediaType) {
    switch (collection) {
      case "images": return IMAGE_DIRS;
      case "video": return VIDEO_DIRS;
      case "audio": return AUDIO_DIRS;
      case "downloads": return DOWNLOAD_DIRS;
      default:
        return mediaType == TYPE_IMAGE ? IMAGE_DIRS : mediaType == TYPE_VIDEO ? VIDEO_DIRS : mediaType == TYPE_AUDIO ? AUDIO_DIRS : FILE_DIRS;
    }
  }

  private static String defaultDir(String collection, int mediaType) {
    switch (collection) {
      case "images": return "Pictures/";
      case "video": return "Movies/";
      case "audio": return "Music/";
      case "downloads": return "Download/";
      default:
        return mediaType == TYPE_IMAGE ? "Pictures/" : mediaType == TYPE_VIDEO ? "Movies/" : mediaType == TYPE_AUDIO ? "Music/" : "Download/";
    }
  }

  private static int mediaTypeOfMime(String mime) {
    if (mime == null) return TYPE_NONE;
    if (mime.startsWith("image/")) return TYPE_IMAGE;
    if (mime.startsWith("video/")) return TYPE_VIDEO;
    if (mime.startsWith("audio/")) return TYPE_AUDIO;
    if (mime.equals("application/vnd.android.subrip") || mime.startsWith("text/vtt")) return TYPE_SUBTITLE;
    if (mime.startsWith("text/") || mime.equals("application/pdf") || mime.startsWith("application/msword")
        || mime.startsWith("application/vnd.openxmlformats") || mime.startsWith("application/vnd.oasis")) return TYPE_DOCUMENT;
    return TYPE_NONE;
  }

  private static String extension(String name) {
    int dot = name.lastIndexOf('.');
    return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
  }

  private static File root() { return Environment.getExternalStorageDirectory(); }

  @Override
  public Uri insert(Uri uri, ContentValues initial) {
    Target t = parse(uri);
    if (t == null || t.id >= 0) throw new UnsupportedOperationException("Invalid URI " + uri);
    checkVolume(t.volume);
    readOnlyInternal(t);
    ContentValues v = initial == null ? new ContentValues() : new ContentValues(initial);
    String volume = volumeOf(t.volume);
    String mime = v.getAsString(MediaStore.MediaColumns.MIME_TYPE);
    String name = v.getAsString(MediaStore.MediaColumns.DISPLAY_NAME);
    String data = v.getAsString(MediaStore.MediaColumns.DATA);
    if (name == null && data != null) name = new File(data).getName();
    if (name == null) name = v.getAsString(MediaStore.MediaColumns.TITLE);
    if (name == null) name = String.valueOf(System.currentTimeMillis());
    if (mime == null) mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension(name));
    if (mime == null) mime = "application/octet-stream";
    // a name without the type's extension gets one
    String wantExt = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime);
    if (wantExt != null && !wantExt.equals(extension(name)) && MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension(name)) == null) {
      name = name + "." + wantExt;
    }
    int mediaType = typeOf(t.collection);
    if (mediaType < 0) mediaType = mediaTypeOfMime(mime);
    if (typeOf(t.collection) >= 0 && mediaTypeOfMime(mime) != mediaType) {
      throw new IllegalArgumentException("MIME type " + mime + " cannot be inserted into " + uri + "; expected MIME type under "
          + (mediaType == TYPE_IMAGE ? "image/*" : mediaType == TYPE_VIDEO ? "video/*" : "audio/*"));
    }
    File file;
    String relative;
    if (data != null) {
      file = new File(data);
      String r = root().getPath() + "/";
      relative = file.getParent() != null && (file.getParent() + "/").startsWith(r) ? (file.getParent() + "/").substring(r.length()) : null;
    } else {
      relative = v.getAsString(MediaStore.MediaColumns.RELATIVE_PATH);
      if (relative == null || relative.isEmpty()) relative = defaultDir(t.collection, mediaType);
      if (!relative.endsWith("/")) relative += "/";
      String top = relative.split("/")[0];
      if (!Arrays.asList(allowed(t.collection, mediaType)).contains(top)) {
        throw new IllegalArgumentException("Primary directory " + top + " not allowed for " + uri + "; allowed directories are "
            + Arrays.toString(allowed(t.collection, mediaType)));
      }
      file = unique(new File(root(), relative), name);
    }
    name = file.getName();
    file.getParentFile().mkdirs();
    try {
      if (!file.exists()) new FileOutputStream(file).close();
    } catch (IOException e) {
      throw new IllegalStateException("Failed to create " + file, e);
    }
    long now = System.currentTimeMillis() / 1000;
    long gen = nextGeneration();
    v.remove(MediaStore.MediaColumns.DATA);
    v.put(MediaStore.MediaColumns.DATA, file.getPath());
    v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
    v.put(MediaStore.MediaColumns.MIME_TYPE, mime);
    if (!v.containsKey(MediaStore.MediaColumns.TITLE)) v.put(MediaStore.MediaColumns.TITLE, name.contains(".") ? name.substring(0, name.lastIndexOf('.')) : name);
    if (relative != null) v.put(MediaStore.MediaColumns.RELATIVE_PATH, relative);
    v.put(MediaStore.MediaColumns.VOLUME_NAME, volume);
    v.put("media_type", mediaType);
    v.put(MediaStore.MediaColumns.DATE_ADDED, now);
    v.put(MediaStore.MediaColumns.DATE_MODIFIED, now);
    v.put(MediaStore.MediaColumns.OWNER_PACKAGE_NAME, getCallingPackage());
    v.put(MediaStore.MediaColumns.BUCKET_ID, file.getParent().toLowerCase(Locale.ROOT).hashCode());
    v.put(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME, file.getParentFile().getName());
    v.put(MediaStore.MediaColumns.GENERATION_ADDED, gen);
    v.put(MediaStore.MediaColumns.GENERATION_MODIFIED, gen);
    if (t.collection.equals("downloads")) v.put("is_download", 1);
    if (!v.containsKey(MediaStore.MediaColumns.IS_PENDING)) v.put(MediaStore.MediaColumns.IS_PENDING, 0);
    long id = db().insertOrThrow("files", null, v);
    if (!Integer.valueOf(1).equals(v.getAsInteger(MediaStore.MediaColumns.IS_PENDING))) scan(id);
    String collection = typeOf(t.collection) >= 0 || t.collection.equals("downloads") ? t.collection : t.collection;
    Uri item = itemUri(volume, collection, id);
    notifyChange(item);
    return item;
  }

  /** the name, or "name (1).ext", "name (2).ext"... where the directory already has it */
  private static File unique(File dir, String name) {
    File f = new File(dir, name);
    if (!f.exists()) return f;
    String base = name, ext = "";
    int dot = name.lastIndexOf('.');
    if (dot > 0) { base = name.substring(0, dot); ext = name.substring(dot); }
    for (int i = 1; ; i++) {
      f = new File(dir, base + " (" + i + ")" + ext);
      if (!f.exists()) return f;
    }
  }

  /** what the scanner learns of a file: its size, an image's dimensions */
  private void scan(long id) {
    try (Cursor c = db().rawQuery("SELECT _data, media_type FROM files WHERE _id=?", new String[] {String.valueOf(id)})) {
      if (!c.moveToFirst()) return;
      File f = new File(c.getString(0));
      ContentValues v = new ContentValues();
      v.put(MediaStore.MediaColumns.SIZE, f.length());
      v.put(MediaStore.MediaColumns.DATE_MODIFIED, f.lastModified() / 1000);
      if (c.getInt(1) == TYPE_IMAGE && f.length() > 0) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getPath(), o);
        if (o.outWidth > 0) {
          v.put(MediaStore.MediaColumns.WIDTH, o.outWidth);
          v.put(MediaStore.MediaColumns.HEIGHT, o.outHeight);
          v.put(MediaStore.MediaColumns.RESOLUTION, o.outWidth + "×" + o.outHeight);
        }
      }
      db().update("files", v, "_id=?", new String[] {String.valueOf(id)});
    }
  }

  /** observers of the uri hear, those of its "external" form too (as MediaProvider notifies both volume names) */
  private void notifyChange(Uri uri) {
    Context c = getContext();
    if (c == null) return;
    ContentResolver cr = c.getContentResolver();
    cr.notifyChange(uri, null, false);
    List<String> s = uri.getPathSegments();
    if (!s.isEmpty() && MediaStore.VOLUME_EXTERNAL_PRIMARY.equals(s.get(0))) {
      Uri.Builder b = uri.buildUpon().path(null).appendPath(MediaStore.VOLUME_EXTERNAL);
      for (int i = 1; i < s.size(); i++) b.appendPath(s.get(i));
      cr.notifyChange(b.build(), null, false);
    }
  }

  // ---------------------------------------------------------------- updates and deletes

  /** the device's own sounds are the system image's: apps cannot change them */
  private static void readOnlyInternal(Target t) {
    if (MediaStore.VOLUME_INTERNAL.equals(t.volume)) throw new UnsupportedOperationException("Writing to internal storage is not supported.");
  }

  private long[] ids(Uri uri, Bundle args) {
    Target t = parse(uri);
    if (t == null) throw new UnsupportedOperationException("Unknown or unsupported URL: " + uri);
    checkVolume(t.volume);
    readOnlyInternal(t);
    if (args == null) args = Bundle.EMPTY;
    SQLiteQueryBuilder qb = new SQLiteQueryBuilder();
    collectionWhere(qb, t, args, uri);
    ArrayList<Long> out = new ArrayList<>();
    try (Cursor c = qb.query(db(), new String[] {"_id"}, args.getString(ContentResolver.QUERY_ARG_SQL_SELECTION),
        args.getStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS), null, null, null)) {
      while (c.moveToNext()) out.add(c.getLong(0));
    }
    long[] a = new long[out.size()];
    for (int i = 0; i < a.length; i++) a[i] = out.get(i);
    return a;
  }

  @Override
  public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
    return update(uri, values, ContentResolver.createSqlQueryBundle(selection, selectionArgs, null));
  }

  @Override
  public int update(Uri uri, ContentValues values, Bundle extras) {
    int count = 0;
    for (long id : ids(uri, extras)) {
      ContentValues v = new ContentValues(values);
      v.remove(MediaStore.MediaColumns.DATA);
      v.remove("_id");
      boolean finish = Integer.valueOf(0).equals(v.getAsInteger(MediaStore.MediaColumns.IS_PENDING));
      if (v.containsKey(MediaStore.MediaColumns.DISPLAY_NAME) || v.containsKey(MediaStore.MediaColumns.RELATIVE_PATH)) move(id, v);
      v.put(MediaStore.MediaColumns.GENERATION_MODIFIED, nextGeneration());
      v.put(MediaStore.MediaColumns.DATE_MODIFIED, System.currentTimeMillis() / 1000);
      count += db().update("files", v, "_id=?", new String[] {String.valueOf(id)});
      if (finish) scan(id);
    }
    if (count > 0) notifyChange(uri);
    return count;
  }

  /** a new display name or relative path moves the file */
  private void move(long id, ContentValues v) {
    try (Cursor c = db().rawQuery("SELECT _data, relative_path, _display_name, media_type FROM files WHERE _id=?",
        new String[] {String.valueOf(id)})) {
      if (!c.moveToFirst()) return;
      File from = new File(c.getString(0));
      String relative = v.containsKey(MediaStore.MediaColumns.RELATIVE_PATH) ? v.getAsString(MediaStore.MediaColumns.RELATIVE_PATH) : c.getString(1);
      if (relative == null) relative = "";
      if (!relative.isEmpty() && !relative.endsWith("/")) relative += "/";
      String name = v.containsKey(MediaStore.MediaColumns.DISPLAY_NAME) ? v.getAsString(MediaStore.MediaColumns.DISPLAY_NAME) : c.getString(2);
      File to = new File(new File(root(), relative), name);
      if (to.equals(from)) return;
      to.getParentFile().mkdirs();
      if (to.exists()) throw new IllegalStateException("Failed to rename " + from + " to " + to + ": it exists");
      if (!from.renameTo(to)) throw new IllegalStateException("Failed to rename " + from + " to " + to);
      v.put(MediaStore.MediaColumns.DATA, to.getPath());
      v.put(MediaStore.MediaColumns.RELATIVE_PATH, relative);
      v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
      v.put(MediaStore.MediaColumns.BUCKET_ID, to.getParent().toLowerCase(Locale.ROOT).hashCode());
      v.put(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME, to.getParentFile().getName());
    }
  }

  @Override
  public int delete(Uri uri, String selection, String[] selectionArgs) {
    return delete(uri, ContentResolver.createSqlQueryBundle(selection, selectionArgs, null));
  }

  @Override
  public int delete(Uri uri, Bundle extras) {
    int count = 0;
    for (long id : ids(uri, extras)) {
      try (Cursor c = db().rawQuery("SELECT _data FROM files WHERE _id=?", new String[] {String.valueOf(id)})) {
        if (c.moveToFirst() && c.getString(0) != null) new File(c.getString(0)).delete();
      }
      count += db().delete("files", "_id=?", new String[] {String.valueOf(id)});
    }
    if (count > 0) notifyChange(uri);
    return count;
  }

  // ---------------------------------------------------------------- files

  private File fileOf(Uri uri) throws FileNotFoundException {
    Target t = parse(uri);
    if (t == null || t.id < 0) throw new FileNotFoundException("Not a media item: " + uri);
    try (Cursor c = db().rawQuery("SELECT _data FROM files WHERE _id=?", new String[] {String.valueOf(t.id)})) {
      if (!c.moveToFirst()) throw new FileNotFoundException("No item at " + uri);
      return new File(c.getString(0));
    }
  }

  @Override
  public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
    final File f = fileOf(uri);
    final long id = parse(uri).id;
    int m = ParcelFileDescriptor.parseMode(mode);
    if ((m & ParcelFileDescriptor.MODE_WRITE_ONLY) == 0 && (m & ParcelFileDescriptor.MODE_READ_WRITE) != ParcelFileDescriptor.MODE_READ_WRITE) {
      return ParcelFileDescriptor.open(f, m);
    }
    try {
      // what was written is scanned when the descriptor closes
      return ParcelFileDescriptor.open(f, m, new Handler(Looper.getMainLooper()), e -> {
        scan(id);
        notifyChange(uri);
      });
    } catch (IOException e) {
      throw new FileNotFoundException(e.getMessage());
    }
  }

  @Override
  public AssetFileDescriptor openTypedAssetFile(Uri uri, String mimeTypeFilter, Bundle opts, CancellationSignal signal)
      throws FileNotFoundException {
    if (opts != null && opts.containsKey(ContentResolver.EXTRA_SIZE) && mimeTypeFilter.startsWith("image/")) {
      // a thumbnail: the image (or nothing for other media) scaled to about the size
      File f = fileOf(uri);
      Point size = opts.getParcelable(ContentResolver.EXTRA_SIZE);
      Bitmap b = BitmapFactory.decodeFile(f.getPath());
      if (b == null) throw new FileNotFoundException("No thumbnail for " + uri);
      float scale = Math.min(1f, Math.min(size.x / (float) b.getWidth(), size.y / (float) b.getHeight()));
      if (scale < 1f) b = Bitmap.createScaledBitmap(b, Math.max(1, Math.round(b.getWidth() * scale)), Math.max(1, Math.round(b.getHeight() * scale)), true);
      File thumb = new File(getContext().getCacheDir(), ".thumb_" + parse(uri).id + ".png");
      try (FileOutputStream out = new FileOutputStream(thumb)) {
        b.compress(Bitmap.CompressFormat.PNG, 100, out);
      } catch (IOException e) {
        throw new FileNotFoundException(e.getMessage());
      }
      return new AssetFileDescriptor(ParcelFileDescriptor.open(thumb, ParcelFileDescriptor.MODE_READ_ONLY), 0, AssetFileDescriptor.UNKNOWN_LENGTH);
    }
    return super.openTypedAssetFile(uri, mimeTypeFilter, opts, signal);
  }

  // ---------------------------------------------------------------- calls

  @Override
  public Bundle call(String method, String arg, Bundle extras) {
    Bundle out = new Bundle();
    switch (method) {
      case MediaStore.GET_VERSION_CALL:
        out.putString(Intent.EXTRA_TEXT, "a2w:1");
        return out;
      case MediaStore.GET_GENERATION_CALL:
        out.putLong(Intent.EXTRA_INDEX, generation());
        return out;
      case MediaStore.SCAN_FILE_CALL: {
        File f = new File(arg);
        out.putParcelable(Intent.EXTRA_STREAM, scanFile(f));
        return out;
      }
      case MediaStore.SCAN_VOLUME_CALL:
      case MediaStore.WAIT_FOR_IDLE_CALL:
      case MediaStore.RUN_IDLE_MAINTENANCE_CALL:
        return out;
      case MediaStore.IS_SYSTEM_GALLERY_CALL:
        out.putBoolean(MediaStore.EXTRA_IS_SYSTEM_GALLERY_RESPONSE, false);
        return out;
      case MediaStore.GET_MEDIA_URI_CALL:
      case MediaStore.GET_DOCUMENT_URI_CALL:
        throw new UnsupportedOperationException("No documents provider for media here");
      case MediaStore.GET_REDACTED_MEDIA_URI_CALL:
        throw new UnsupportedOperationException("Redacted media is not supported here");
      case MediaStore.CREATE_WRITE_REQUEST_CALL:
      case MediaStore.CREATE_TRASH_REQUEST_CALL:
      case MediaStore.CREATE_FAVORITE_REQUEST_CALL:
      case MediaStore.CREATE_DELETE_REQUEST_CALL: {
        Intent i = new Intent(method).setComponent(new android.content.ComponentName("com.android.providers.media",
            "com.android.providers.media.PermissionActivity"));
        i.putExtras(extras);
        out.putParcelable(MediaStore.EXTRA_RESULT, PendingIntent.getActivity(getContext(), sNextRequest++, i,
            PendingIntent.FLAG_ONE_SHOT | PendingIntent.FLAG_IMMUTABLE));
        return out;
      }
      default:
        throw new UnsupportedOperationException("Unsupported call: " + method);
    }
  }

  private static int sNextRequest = 1;

  /** MediaScanner.scanFile: the file's row, made or refreshed (null when there is no such file) */
  private Uri scanFile(File f) {
    if (!f.exists()) return null;
    try (Cursor c = db().rawQuery("SELECT _id, media_type, is_download FROM files WHERE _data=?", new String[] {f.getPath()})) {
      if (c.moveToFirst()) {
        long id = c.getLong(0);
        scan(id);
        return itemUri(MediaStore.VOLUME_EXTERNAL_PRIMARY, collectionOf(c.getInt(1), c.getInt(2) == 1), id);
      }
    }
    ContentValues v = new ContentValues();
    v.put(MediaStore.MediaColumns.DATA, f.getPath());
    String mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension(f.getName()));
    if (mime != null) v.put(MediaStore.MediaColumns.MIME_TYPE, mime);
    return insert(MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL), v);
  }

  // ---------------------------------------------------------------- the user's consent (PermissionActivity)

  public static boolean isRequest(Intent intent) {
    android.content.ComponentName c = intent.getComponent();
    return c != null && "com.android.providers.media".equals(c.getPackageName());
  }

  /** a write, trash, favorite or delete request: the user allows it in a dialog; the provider does what it asks */
  public static void request(final Activity from, final Intent intent, final int requestCode) {
    final ClipData clip = intent.getParcelableExtra(MediaStore.EXTRA_CLIP_DATA);
    final ContentValues values = intent.getParcelableExtra(MediaStore.EXTRA_CONTENT_VALUES);
    final String method = intent.getAction();
    final int n = clip == null ? 0 : clip.getItemCount();
    String what;
    switch (method == null ? "" : method) {
      case MediaStore.CREATE_DELETE_REQUEST_CALL: what = "delete"; break;
      case MediaStore.CREATE_TRASH_REQUEST_CALL:
        what = values != null && Integer.valueOf(0).equals(values.getAsInteger(MediaStore.MediaColumns.IS_TRASHED)) ? "restore" : "move to trash";
        break;
      case MediaStore.CREATE_FAVORITE_REQUEST_CALL:
        what = values != null && Integer.valueOf(0).equals(values.getAsInteger(MediaStore.MediaColumns.IS_FAVORITE)) ? "remove from favorites" : "add to favorites";
        break;
      default: what = "modify"; break;
    }
    CharSequence label = from.getApplicationInfo().loadLabel(from.getPackageManager());
    final boolean[] answered = {false};
    final java.util.function.Consumer<Boolean> done = allowed -> {
      if (answered[0]) return;
      answered[0] = true;
      if (allowed) {
        ContentResolver cr = from.getContentResolver();
        for (int i = 0; i < n; i++) {
          Uri u = clip.getItemAt(i).getUri();
          if (MediaStore.CREATE_DELETE_REQUEST_CALL.equals(method)) cr.delete(u, null, null);
          else if (values != null && !MediaStore.CREATE_WRITE_REQUEST_CALL.equals(method)) cr.update(u, values, null, null);
        }
      }
      if (requestCode >= 0) {
        int code = allowed ? Activity.RESULT_OK : Activity.RESULT_CANCELED;
        new Handler(Looper.getMainLooper()).post(() -> android.app.ActivityHooks.result(from, requestCode, code, null));
      }
    };
    new android.app.AlertDialog.Builder(from)
        .setMessage("Allow " + label + " to " + what + " " + (n == 1 ? "this item" : "these " + n + " items") + "?")
        .setPositiveButton("Allow", (d, w) -> done.accept(true))
        .setNegativeButton("Deny", (d, w) -> done.accept(false))
        .setOnCancelListener(d -> done.accept(false))
        .show();
  }
}
