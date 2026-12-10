package a2w;

import android.app.DownloadManager;
import android.app.NotificationManager;
import android.content.ActivityNotFoundException;
import android.content.ContentProvider;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.UriMatcher;
import android.content.pm.ProviderInfo;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.database.sqlite.SQLiteQueryBuilder;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.FileUtils;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.os.SystemClock;
import android.provider.Downloads;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.text.TextUtils;
import android.util.Log;
import android.webkit.MimeTypeMap;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * DownloadProvider in the app's process (AOSP packages/providers/DownloadProvider, Apache License 2.0, rewritten for
 * the page): content://downloads as its downloads and request_headers tables in SQLite, with its column mapping for
 * DownloadManager's cursors, its insert checks (destinations the app may write to) and defaults. Each download runs on
 * a thread of its own as DownloadThread does, over the page's HTTP (same-origin or CORS-enabled servers): the file is
 * named as Helpers.generateSaveFile names it, the row follows (running, sizes, the server's type), HTTP errors end it
 * with their status, a failed connection waits for the network or retries with DownloadInfo's back-off up to 5 times.
 * The finished download is scanned into the media store when it is in shared storage, the app hears
 * ACTION_DOWNLOAD_COMPLETE, and DownloadNotifier's notifications show its progress and result. Downloads left
 * unfinished by an earlier load start again when the app next uses the provider. (The browser does not hand partial
 * bodies to the page: a download's bytes arrive at once.)
 */
public final class DownloadProvider extends ContentProvider {
    private static final String TAG = "DownloadManager";
    private static final String DB_TABLE = "downloads";
    private static final String HEADERS_TABLE = Downloads.Impl.RequestHeaders.HEADERS_DB_TABLE;
    private static final String ETAG = "etag", UID = "uid", RETRY_AFTER = "method";
    private static final int MAX_RETRIES = 5, RETRY_FIRST_DELAY = 30;
    private static final long MIN_PROGRESS_TIME = 2000;
    private static final int MIN_PROGRESS_STEP = 65536;

    private static final int MY_DOWNLOADS = 1, MY_DOWNLOADS_ID = 2, MY_DOWNLOADS_ID_HEADERS = 3, ALL_DOWNLOADS = 4,
            ALL_DOWNLOADS_ID = 5, ALL_DOWNLOADS_ID_HEADERS = 6, PUBLIC_DOWNLOAD_ID = 7;
    private static final UriMatcher sURIMatcher = new UriMatcher(UriMatcher.NO_MATCH);
    static {
        sURIMatcher.addURI("downloads", "my_downloads", MY_DOWNLOADS);
        sURIMatcher.addURI("downloads", "my_downloads/#", MY_DOWNLOADS_ID);
        sURIMatcher.addURI("downloads", "all_downloads", ALL_DOWNLOADS);
        sURIMatcher.addURI("downloads", "all_downloads/#", ALL_DOWNLOADS_ID);
        sURIMatcher.addURI("downloads", "my_downloads/#/" + Downloads.Impl.RequestHeaders.URI_SEGMENT, MY_DOWNLOADS_ID_HEADERS);
        sURIMatcher.addURI("downloads", "all_downloads/#/" + Downloads.Impl.RequestHeaders.URI_SEGMENT, ALL_DOWNLOADS_ID_HEADERS);
        // temporary, for backwards compatibility
        sURIMatcher.addURI("downloads", "download", MY_DOWNLOADS);
        sURIMatcher.addURI("downloads", "download/#", MY_DOWNLOADS_ID);
        sURIMatcher.addURI("downloads", "download/#/" + Downloads.Impl.RequestHeaders.URI_SEGMENT, MY_DOWNLOADS_ID_HEADERS);
        sURIMatcher.addURI("downloads", Downloads.Impl.PUBLICLY_ACCESSIBLE_DOWNLOADS_URI_SEGMENT + "/#", PUBLIC_DOWNLOAD_ID);
    }

    /** DownloadProvider's sDownloadsMap: the public columns, OpenableColumns, and the table's own */
    private static final Map<String, String> sDownloadsMap = new LinkedHashMap<>();
    private static void addMapping(String column) { if (!sDownloadsMap.containsKey(column)) sDownloadsMap.put(column, column); }
    private static void addMapping(String column, String raw) { if (!sDownloadsMap.containsKey(column)) sDownloadsMap.put(column, raw + " AS " + column); }
    private static final String[] COLUMNS = {
        Downloads.Impl.COLUMN_URI + " TEXT", RETRY_AFTER + " INTEGER", Downloads.Impl.COLUMN_APP_DATA + " TEXT",
        Downloads.Impl.COLUMN_NO_INTEGRITY + " BOOLEAN", Downloads.Impl.COLUMN_FILE_NAME_HINT + " TEXT", "otaupdate BOOLEAN",
        Downloads.Impl._DATA + " TEXT", Downloads.Impl.COLUMN_MIME_TYPE + " TEXT", Downloads.Impl.COLUMN_DESTINATION + " INTEGER",
        "no_system BOOLEAN", Downloads.Impl.COLUMN_VISIBILITY + " INTEGER", Downloads.Impl.COLUMN_CONTROL + " INTEGER",
        Downloads.Impl.COLUMN_STATUS + " INTEGER", Downloads.Impl.COLUMN_FAILED_CONNECTIONS + " INTEGER",
        Downloads.Impl.COLUMN_LAST_MODIFICATION + " BIGINT", Downloads.Impl.COLUMN_NOTIFICATION_PACKAGE + " TEXT",
        Downloads.Impl.COLUMN_NOTIFICATION_CLASS + " TEXT", Downloads.Impl.COLUMN_NOTIFICATION_EXTRAS + " TEXT",
        Downloads.Impl.COLUMN_COOKIE_DATA + " TEXT", Downloads.Impl.COLUMN_USER_AGENT + " TEXT", Downloads.Impl.COLUMN_REFERER + " TEXT",
        Downloads.Impl.COLUMN_TOTAL_BYTES + " INTEGER", Downloads.Impl.COLUMN_CURRENT_BYTES + " INTEGER", ETAG + " TEXT",
        UID + " INTEGER", Downloads.Impl.COLUMN_OTHER_UID + " INTEGER", Downloads.Impl.COLUMN_TITLE + " TEXT",
        Downloads.Impl.COLUMN_DESCRIPTION + " TEXT", Downloads.Impl.COLUMN_MEDIA_SCANNED + " BOOLEAN",
        // the columns of DownloadProvider's upgrades
        Downloads.Impl.COLUMN_IS_PUBLIC_API + " INTEGER NOT NULL DEFAULT 0",
        Downloads.Impl.COLUMN_ALLOW_ROAMING + " INTEGER NOT NULL DEFAULT 0",
        Downloads.Impl.COLUMN_ALLOWED_NETWORK_TYPES + " INTEGER NOT NULL DEFAULT 0",
        Downloads.Impl.COLUMN_IS_VISIBLE_IN_DOWNLOADS_UI + " INTEGER NOT NULL DEFAULT 1",
        Downloads.Impl.COLUMN_BYPASS_RECOMMENDED_SIZE_LIMIT + " INTEGER NOT NULL DEFAULT 0",
        Downloads.Impl.COLUMN_MEDIAPROVIDER_URI + " TEXT", Downloads.Impl.COLUMN_DELETED + " BOOLEAN NOT NULL DEFAULT 0",
        Downloads.Impl.COLUMN_ERROR_MSG + " TEXT", Downloads.Impl.COLUMN_ALLOW_METERED + " INTEGER NOT NULL DEFAULT 1",
        Downloads.Impl.COLUMN_ALLOW_WRITE + " BOOLEAN NOT NULL DEFAULT 0", Downloads.Impl.COLUMN_FLAGS + " INTEGER NOT NULL DEFAULT 0",
        Downloads.Impl.COLUMN_MEDIASTORE_URI + " TEXT DEFAULT NULL", Downloads.Impl.COLUMN_LAST_UPDATESRC + " INTEGER NOT NULL DEFAULT 0",
    };
    static {
        addMapping(DownloadManager.COLUMN_ID, Downloads.Impl._ID);
        addMapping(DownloadManager.COLUMN_LOCAL_FILENAME, Downloads.Impl._DATA);
        addMapping(DownloadManager.COLUMN_MEDIAPROVIDER_URI);
        addMapping(DownloadManager.COLUMN_DESTINATION);
        addMapping(DownloadManager.COLUMN_TITLE);
        addMapping(DownloadManager.COLUMN_DESCRIPTION);
        addMapping(DownloadManager.COLUMN_URI);
        addMapping(DownloadManager.COLUMN_STATUS);
        addMapping(DownloadManager.COLUMN_FILE_NAME_HINT);
        addMapping(DownloadManager.COLUMN_MEDIA_TYPE, Downloads.Impl.COLUMN_MIME_TYPE);
        addMapping(DownloadManager.COLUMN_TOTAL_SIZE_BYTES, Downloads.Impl.COLUMN_TOTAL_BYTES);
        addMapping(DownloadManager.COLUMN_LAST_MODIFIED_TIMESTAMP, Downloads.Impl.COLUMN_LAST_MODIFICATION);
        addMapping(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR, Downloads.Impl.COLUMN_CURRENT_BYTES);
        addMapping(DownloadManager.COLUMN_ALLOW_WRITE);
        addMapping(DownloadManager.COLUMN_LOCAL_URI, "'placeholder'");
        addMapping(DownloadManager.COLUMN_REASON, "'placeholder'");
        addMapping(OpenableColumns.DISPLAY_NAME, Downloads.Impl.COLUMN_TITLE);
        addMapping(OpenableColumns.SIZE, Downloads.Impl.COLUMN_TOTAL_BYTES);
        addMapping(Downloads.Impl._ID);
        for (String c : COLUMNS) addMapping(c.substring(0, c.indexOf(' ')));
    }
    private static final Map<String, String> sHeadersMap = new LinkedHashMap<>();
    static {
        sHeadersMap.put("id", "id");
        sHeadersMap.put(Downloads.Impl.RequestHeaders.COLUMN_DOWNLOAD_ID, Downloads.Impl.RequestHeaders.COLUMN_DOWNLOAD_ID);
        sHeadersMap.put(Downloads.Impl.RequestHeaders.COLUMN_HEADER, Downloads.Impl.RequestHeaders.COLUMN_HEADER);
        sHeadersMap.put(Downloads.Impl.RequestHeaders.COLUMN_VALUE, Downloads.Impl.RequestHeaders.COLUMN_VALUE);
    }

    private static DownloadProvider sInstance;
    private SQLiteOpenHelper mHelper;
    private Handler mHandler;
    private boolean mResumed;
    /** downloads with a thread at work, and those told to stop (deleted, paused) */
    private final HashSet<Long> mActive = new HashSet<>(), mStopped = new HashSet<>();

    /** the provider on the page (authority downloads): installed before the app's own */
    public static void install(Context app) {
        DownloadProvider p = new DownloadProvider();
        sInstance = p;
        ContentResolver.installProvider(p);
        ProviderInfo info = new ProviderInfo();
        info.authority = Downloads.Impl.AUTHORITY;
        info.name = DownloadProvider.class.getName();
        info.packageName = "com.android.providers.downloads";
        info.exported = true;
        p.attachInfo(app, info);
    }

    @Override public boolean onCreate() {
        Context c = getContext();
        File dir = new File(c.getApplicationInfo().dataDir, ".a2w");
        dir.mkdirs();
        mHandler = new Handler(Looper.getMainLooper());
        mHelper = new SQLiteOpenHelper(c, new File(dir, "downloads.db").getPath(), null, 1) {
            @Override public void onCreate(SQLiteDatabase db) {
                db.execSQL("CREATE TABLE " + DB_TABLE + "(" + Downloads.Impl._ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                        + TextUtils.join(", ", COLUMNS) + ")");
                db.execSQL("CREATE TABLE " + HEADERS_TABLE + "(id INTEGER PRIMARY KEY AUTOINCREMENT, "
                        + Downloads.Impl.RequestHeaders.COLUMN_DOWNLOAD_ID + " INTEGER NOT NULL, "
                        + Downloads.Impl.RequestHeaders.COLUMN_HEADER + " TEXT NOT NULL, "
                        + Downloads.Impl.RequestHeaders.COLUMN_VALUE + " TEXT NOT NULL)");
            }
            @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) { }
        };
        return true;
    }

    /** the database; on first use, downloads an earlier load left unfinished start again (as after a reboot) */
    private SQLiteDatabase db() {
        if (!Sql.available()) throw new IllegalStateException("DownloadManager needs the page's SQLite");
        SQLiteDatabase db = mHelper.getWritableDatabase();
        if (!mResumed) {
            mResumed = true;
            ContentValues v = new ContentValues();
            v.put(Downloads.Impl.COLUMN_CURRENT_BYTES, 0);
            v.put(Downloads.Impl.COLUMN_STATUS, Downloads.Impl.STATUS_PENDING);
            db.update(DB_TABLE, v, Downloads.Impl.COLUMN_STATUS + "=" + Downloads.Impl.STATUS_RUNNING, null);
            try (Cursor c = db.rawQuery("SELECT _id FROM " + DB_TABLE + " WHERE " + Downloads.Impl.COLUMN_DELETED + "=0 AND "
                    + Downloads.Impl.COLUMN_STATUS + " IN (190, 194, 195, 196)", null)) {
                while (c.moveToNext()) { final long id = c.getLong(0); mHandler.post(() -> schedule(id)); }
            }
        }
        return db;
    }

    // ------------------------------------------------------------------------------------------ the provider

    @Override public String getType(Uri uri) {
        switch (sURIMatcher.match(uri)) {
            case MY_DOWNLOADS:
            case ALL_DOWNLOADS:
                return "vnd.android.cursor.dir/download";
            case MY_DOWNLOADS_ID:
            case ALL_DOWNLOADS_ID:
            case PUBLIC_DOWNLOAD_ID: {
                String mime = stringOf(ContentUris.parseId(uri), Downloads.Impl.COLUMN_MIME_TYPE);
                return TextUtils.isEmpty(mime) ? "vnd.android.cursor.item/download" : mime;
            }
            default:
                throw new IllegalArgumentException("Unknown URI: " + uri);
        }
    }

    @Override public Uri insert(Uri uri, ContentValues values) {
        SQLiteDatabase db = db();
        if (sURIMatcher.match(uri) != MY_DOWNLOADS) {
            Log.d(TAG, "calling insert on an unknown/invalid URI: " + uri);
            throw new IllegalArgumentException("Unknown/Invalid URI " + uri);
        }
        ContentValues filtered = new ContentValues();
        boolean isPublicApi = values.getAsBoolean(Downloads.Impl.COLUMN_IS_PUBLIC_API) == Boolean.TRUE;
        Integer dest = values.getAsInteger(Downloads.Impl.COLUMN_DESTINATION);
        if (dest != null) {
            if (dest == Downloads.Impl.DESTINATION_CACHE_PARTITION || dest == Downloads.Impl.DESTINATION_CACHE_PARTITION_NOROAMING
                    || dest == Downloads.Impl.DESTINATION_SYSTEMCACHE_PARTITION) {
                // PERMISSION_ACCESS_ADVANCED is a signature permission
                throw new SecurityException("setting destination to : " + dest + " not allowed, unless PERMISSION_ACCESS_ADVANCED is granted");
            }
            if (dest == Downloads.Impl.DESTINATION_FILE_URI) checkFileUriDestination(values);
            else if (dest == Downloads.Impl.DESTINATION_NON_DOWNLOADMANAGER_DOWNLOAD) checkDownloadedFilePath(values);
            filtered.put(Downloads.Impl.COLUMN_DESTINATION, dest);
        }
        ensureDefaultColumns(values);
        copy(Downloads.Impl.COLUMN_URI, values, filtered);
        copy(Downloads.Impl.COLUMN_APP_DATA, values, filtered);
        copy(Downloads.Impl.COLUMN_NO_INTEGRITY, values, filtered);
        copy(Downloads.Impl.COLUMN_FILE_NAME_HINT, values, filtered);
        copy(Downloads.Impl.COLUMN_MIME_TYPE, values, filtered);
        copy(Downloads.Impl.COLUMN_IS_PUBLIC_API, values, filtered);
        Integer vis = values.getAsInteger(Downloads.Impl.COLUMN_VISIBILITY);
        if (vis == null) {
            filtered.put(Downloads.Impl.COLUMN_VISIBILITY, dest != null && dest == Downloads.Impl.DESTINATION_EXTERNAL
                    ? Downloads.Impl.VISIBILITY_VISIBLE_NOTIFY_COMPLETED : Downloads.Impl.VISIBILITY_HIDDEN);
        } else {
            filtered.put(Downloads.Impl.COLUMN_VISIBILITY, vis);
        }
        copy(Downloads.Impl.COLUMN_CONTROL, values, filtered);
        boolean completed = dest != null && dest == Downloads.Impl.DESTINATION_NON_DOWNLOADMANAGER_DOWNLOAD;
        if (completed) {
            // DownloadManager.addCompletedDownload
            filtered.put(Downloads.Impl.COLUMN_STATUS, Downloads.Impl.STATUS_SUCCESS);
            filtered.put(Downloads.Impl.COLUMN_TOTAL_BYTES, values.getAsLong(Downloads.Impl.COLUMN_TOTAL_BYTES));
            filtered.put(Downloads.Impl.COLUMN_CURRENT_BYTES, 0);
            copy(Downloads.Impl._DATA, values, filtered);
            copy(Downloads.Impl.COLUMN_ALLOW_WRITE, values, filtered);
        } else {
            filtered.put(Downloads.Impl.COLUMN_STATUS, Downloads.Impl.STATUS_PENDING);
            filtered.put(Downloads.Impl.COLUMN_TOTAL_BYTES, -1);
            filtered.put(Downloads.Impl.COLUMN_CURRENT_BYTES, 0);
        }
        filtered.put(Downloads.Impl.COLUMN_LAST_MODIFICATION, System.currentTimeMillis());
        String pckg = values.getAsString(Downloads.Impl.COLUMN_NOTIFICATION_PACKAGE);
        String clazz = values.getAsString(Downloads.Impl.COLUMN_NOTIFICATION_CLASS);
        if (pckg != null && (clazz != null || isPublicApi) && pckg.equals(getContext().getPackageName())) {
            filtered.put(Downloads.Impl.COLUMN_NOTIFICATION_PACKAGE, pckg);
            if (clazz != null) filtered.put(Downloads.Impl.COLUMN_NOTIFICATION_CLASS, clazz);
        }
        copy(Downloads.Impl.COLUMN_NOTIFICATION_EXTRAS, values, filtered);
        copy(Downloads.Impl.COLUMN_COOKIE_DATA, values, filtered);
        copy(Downloads.Impl.COLUMN_USER_AGENT, values, filtered);
        copy(Downloads.Impl.COLUMN_REFERER, values, filtered);
        filtered.put(UID, android.os.Process.myUid());
        String title = values.getAsString(Downloads.Impl.COLUMN_TITLE);
        filtered.put(Downloads.Impl.COLUMN_TITLE, title == null ? "" : title);
        String desc = values.getAsString(Downloads.Impl.COLUMN_DESCRIPTION);
        filtered.put(Downloads.Impl.COLUMN_DESCRIPTION, desc == null ? "" : desc);
        copy(Downloads.Impl.COLUMN_IS_VISIBLE_IN_DOWNLOADS_UI, values, filtered);
        if (isPublicApi) {
            copy(Downloads.Impl.COLUMN_ALLOWED_NETWORK_TYPES, values, filtered);
            copy(Downloads.Impl.COLUMN_ALLOW_ROAMING, values, filtered);
            copy(Downloads.Impl.COLUMN_ALLOW_METERED, values, filtered);
            copy(Downloads.Impl.COLUMN_FLAGS, values, filtered);
        }
        Integer scanned = values.getAsInteger(Downloads.Impl.COLUMN_MEDIA_SCANNED);
        filtered.put(Downloads.Impl.COLUMN_MEDIA_SCANNED, scanned == null ? Downloads.Impl.MEDIA_NOT_SCANNED : scanned);
        long id = db.insert(DB_TABLE, null, filtered);
        if (id == -1) {
            Log.d(TAG, "couldn't insert into downloads database");
            return null;
        }
        // the request's headers (DownloadManager.Request.addRequestHeader)
        for (Map.Entry<String, Object> e : values.valueSet()) {
            if (!e.getKey().startsWith(Downloads.Impl.RequestHeaders.INSERT_KEY_PREFIX)) continue;
            String line = String.valueOf(e.getValue());
            int colon = line.indexOf(':');
            if (colon < 0) throw new IllegalArgumentException("Invalid HTTP header line: " + line);
            ContentValues h = new ContentValues();
            h.put(Downloads.Impl.RequestHeaders.COLUMN_DOWNLOAD_ID, id);
            h.put(Downloads.Impl.RequestHeaders.COLUMN_HEADER, line.substring(0, colon).trim());
            h.put(Downloads.Impl.RequestHeaders.COLUMN_VALUE, line.substring(colon + 1).trim());
            db.insert(HEADERS_TABLE, null, h);
        }
        if (completed) {
            // shown to the user: in the media store's downloads (as MediaStore.scanFile and its downloads columns)
            String data = filtered.getAsString(Downloads.Impl._DATA);
            Boolean visible = filtered.getAsBoolean(Downloads.Impl.COLUMN_IS_VISIBLE_IN_DOWNLOADS_UI);
            if (data != null && ((visible != null && visible)
                    || filtered.getAsInteger(Downloads.Impl.COLUMN_MEDIA_SCANNED) == Downloads.Impl.MEDIA_NOT_SCANNED)) {
                scan(id, new File(data));
            }
            Integer v = filtered.getAsInteger(Downloads.Impl.COLUMN_VISIBILITY);
            if (v != null && (v == Downloads.Impl.VISIBILITY_VISIBLE_NOTIFY_COMPLETED || v == DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_ONLY_COMPLETION)) {
                mHandler.post(() -> notifyOf(id));
            }
        }
        changed(id);
        if (!completed) mHandler.post(() -> schedule(id));
        return ContentUris.withAppendedId(Downloads.Impl.CONTENT_URI, id);
    }

    /**
     * DownloadProvider.ensureDefaultColumns: whether the download is the media scanner's and the user's to see follows
     * its destination (the app's own directories are neither; shared Download/ is both; other shared places are scanned)
     */
    private void ensureDefaultColumns(ContentValues values) {
        Integer dest = values.getAsInteger(Downloads.Impl.COLUMN_DESTINATION);
        if (dest == null) {
            if (!values.containsKey(Downloads.Impl.COLUMN_IS_VISIBLE_IN_DOWNLOADS_UI)) values.put(Downloads.Impl.COLUMN_IS_VISIBLE_IN_DOWNLOADS_UI, true);
            return;
        }
        int scannable;
        boolean visible;
        if (dest == Downloads.Impl.DESTINATION_EXTERNAL) {
            scannable = Downloads.Impl.MEDIA_NOT_SCANNED;
            visible = true;
        } else if (dest != Downloads.Impl.DESTINATION_FILE_URI && dest != Downloads.Impl.DESTINATION_NON_DOWNLOADMANAGER_DOWNLOAD) {
            scannable = Downloads.Impl.MEDIA_NOT_SCANNABLE;
            visible = false;
        } else {
            File file = dest == Downloads.Impl.DESTINATION_FILE_URI
                    ? new File(Uri.parse(values.getAsString(Downloads.Impl.COLUMN_FILE_NAME_HINT)).getPath())
                    : new File(values.getAsString(Downloads.Impl._DATA));
            String root = Environment.getExternalStorageDirectory().getAbsolutePath() + "/";
            String path = file.getAbsolutePath();
            if (Pattern.compile("(?i)^" + Pattern.quote(root) + "Android/(?:data|obb|media)/.+").matcher(path).matches()) {
                scannable = Downloads.Impl.MEDIA_NOT_SCANNABLE;
                visible = false;
            } else if (path.toLowerCase().startsWith((root + Environment.DIRECTORY_DOWNLOADS + "/").toLowerCase())) {
                scannable = Downloads.Impl.MEDIA_NOT_SCANNED;
                visible = true;
            } else {
                scannable = Downloads.Impl.MEDIA_NOT_SCANNED;
                visible = false;
            }
        }
        values.put(Downloads.Impl.COLUMN_MEDIA_SCANNED, scannable);
        values.put(Downloads.Impl.COLUMN_IS_VISIBLE_IN_DOWNLOADS_UI, visible);
    }

    /** DownloadProvider.checkFileUriDestination with Helpers.checkDestinationFilePathRestrictions */
    private void checkFileUriDestination(ContentValues values) {
        String fileUri = values.getAsString(Downloads.Impl.COLUMN_FILE_NAME_HINT);
        if (fileUri == null) {
            throw new IllegalArgumentException("DESTINATION_FILE_URI must include a file URI under COLUMN_FILE_NAME_HINT");
        }
        Uri uri = Uri.parse(fileUri);
        if (!ContentResolver.SCHEME_FILE.equals(uri.getScheme())) throw new IllegalArgumentException("Not a file URI: " + uri);
        String path = uri.getPath();
        if (path == null || ("/" + path + "/").contains("/../")) throw new IllegalArgumentException("Invalid file URI: " + uri);
        File file;
        try {
            file = new File(path).getCanonicalFile();
        } catch (IOException e) {
            throw new SecurityException(e);
        }
        values.put(Downloads.Impl.COLUMN_FILE_NAME_HINT, Uri.fromFile(file).toString());
        checkDestination(file, false);
    }

    private void checkDownloadedFilePath(ContentValues values) {
        String path = values.getAsString(Downloads.Impl._DATA);
        if (path == null || ("/" + path + "/").contains("/../")) {
            throw new IllegalArgumentException("Invalid file path: " + (path == null ? "null" : path));
        }
        File file;
        try {
            file = new File(path).getCanonicalFile();
        } catch (IOException e) {
            throw new SecurityException(e);
        }
        values.put(Downloads.Impl._DATA, file.getPath());
        if (!file.exists()) throw new IllegalArgumentException("File doesn't exist: " + file);
        // (the calling process is the provider's own on the page: AOSP checks no further then)
    }

    /**
     * the app's external directories, the shared standard directories (Download/ only, for addCompletedDownload),
     * else, for legacy storage, the rest of shared storage outside Android/ (with WRITE_EXTERNAL_STORAGE)
     */
    private void checkDestination(File file, boolean downloadsDirOnly) {
        String path = file.getAbsolutePath();
        String root = Environment.getExternalStorageDirectory().getAbsolutePath() + "/";
        String own = root + "Android/data/" + getContext().getPackageName() + "/";
        String ownMedia = root + "Android/media/" + getContext().getPackageName() + "/";
        if (path.startsWith(own) || path.startsWith(ownMedia)) return;
        if (path.startsWith(root)) {
            String rel = path.substring(root.length());
            int slash = rel.indexOf('/');
            String top = slash > 0 ? rel.substring(0, slash) : null;
            if (top != null && (downloadsDirOnly ? top.equalsIgnoreCase(Environment.DIRECTORY_DOWNLOADS) : Environment.isStandardDirectory(top))) return;
            if (top != null && top.equalsIgnoreCase("Android")) throw new SecurityException("Unsupported path " + file);
            if (Environment.isExternalStorageLegacy()) {
                getContext().enforceCallingOrSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE, "No permission to write to " + file);
                return;
            }
        }
        throw new SecurityException("Unsupported path " + file);
    }

    @Override public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sort) {
        SQLiteDatabase db = db();
        int match = sURIMatcher.match(uri);
        if (match == -1) throw new IllegalArgumentException("Unknown URI: " + uri);
        if (match == MY_DOWNLOADS_ID_HEADERS || match == ALL_DOWNLOADS_ID_HEADERS) {
            if (projection != null || selection != null || sort != null) {
                throw new UnsupportedOperationException("Request header queries do not support projections, selections or sorting");
            }
            SQLiteQueryBuilder qb = new SQLiteQueryBuilder();
            qb.setTables(HEADERS_TABLE);
            qb.setProjectionMap(sHeadersMap);
            qb.setStrict(true);
            qb.appendWhere(Downloads.Impl.RequestHeaders.COLUMN_DOWNLOAD_ID + "=" + Long.parseLong(uri.getPathSegments().get(1)));
            return qb.query(db, new String[] {Downloads.Impl.RequestHeaders.COLUMN_HEADER, Downloads.Impl.RequestHeaders.COLUMN_VALUE},
                    null, null, null, null, null);
        }
        SQLiteQueryBuilder qb = builder(uri, match);
        Cursor ret = qb.query(db, projection, selection, selectionArgs, null, null, sort);
        if (ret != null) ret.setNotificationUri(getContext().getContentResolver(), uri);
        return ret;
    }

    private static SQLiteQueryBuilder builder(Uri uri, int match) {
        SQLiteQueryBuilder qb = new SQLiteQueryBuilder();
        qb.setTables(DB_TABLE);
        qb.setProjectionMap(sDownloadsMap);
        qb.setStrict(true);
        if (match == MY_DOWNLOADS_ID || match == ALL_DOWNLOADS_ID || match == PUBLIC_DOWNLOAD_ID) {
            qb.appendWhere(Downloads.Impl._ID + "=" + Long.parseLong(uri.getPathSegments().get(1)));
        }
        return qb;
    }

    /**
     * An app's update: the columns DownloadProvider lets a caller of another process change (application data,
     * visibility, control, title, description, media provider uri, deleted). Deleting stops the download and removes
     * the row and its file; pausing or resuming (control) stops or schedules it.
     */
    @Override public int update(Uri uri, ContentValues values, String where, String[] whereArgs) {
        SQLiteDatabase db = db();
        int match = sURIMatcher.match(uri);
        if (match != MY_DOWNLOADS && match != MY_DOWNLOADS_ID && match != ALL_DOWNLOADS && match != ALL_DOWNLOADS_ID) {
            Log.d(TAG, "updating unknown/invalid URI: " + uri);
            throw new UnsupportedOperationException("Cannot update URI: " + uri);
        }
        ContentValues filtered = new ContentValues();
        copy(Downloads.Impl.COLUMN_APP_DATA, values, filtered);
        copy(Downloads.Impl.COLUMN_VISIBILITY, values, filtered);
        copy(Downloads.Impl.COLUMN_CONTROL, values, filtered);
        copy(Downloads.Impl.COLUMN_TITLE, values, filtered);
        copy(Downloads.Impl.COLUMN_MEDIAPROVIDER_URI, values, filtered);
        copy(Downloads.Impl.COLUMN_DESCRIPTION, values, filtered);
        copy(Downloads.Impl.COLUMN_DELETED, values, filtered);
        if (filtered.size() == 0) return 0;
        Integer control = filtered.getAsInteger(Downloads.Impl.COLUMN_CONTROL);
        if (control != null && control == Downloads.Impl.CONTROL_PAUSED) {
            filtered.put(Downloads.Impl.COLUMN_STATUS, Downloads.Impl.STATUS_PAUSED_BY_APP);
        }
        long[] ids = ids(uri, match, where, whereArgs);
        if (control != null && control == Downloads.Impl.CONTROL_RUN) {
            // resuming: only downloads the app paused
            filtered.put(Downloads.Impl.COLUMN_STATUS, Downloads.Impl.STATUS_PENDING);
        }
        int count = 0;
        for (long id : ids) {
            ContentValues v = new ContentValues(filtered);
            if (control != null && control == Downloads.Impl.CONTROL_RUN && intOf(id, Downloads.Impl.COLUMN_STATUS) != Downloads.Impl.STATUS_PAUSED_BY_APP) {
                v.remove(Downloads.Impl.COLUMN_STATUS);
            }
            count += db.update(DB_TABLE, v, Downloads.Impl._ID + "=" + id, null);
            Boolean deleted = filtered.getAsBoolean(Downloads.Impl.COLUMN_DELETED);
            if (deleted != null && deleted) {
                deleteDownload(db, id);
            } else if (control != null) {
                if (control == Downloads.Impl.CONTROL_PAUSED) stop(id);
                else mHandler.post(() -> schedule(id));
            }
            changed(id);
        }
        return count;
    }

    @Override public int delete(Uri uri, String where, String[] whereArgs) {
        SQLiteDatabase db = db();
        int match = sURIMatcher.match(uri);
        if (match != MY_DOWNLOADS && match != MY_DOWNLOADS_ID && match != ALL_DOWNLOADS && match != ALL_DOWNLOADS_ID) {
            Log.d(TAG, "deleting unknown/invalid URI: " + uri);
            throw new UnsupportedOperationException("Cannot delete URI: " + uri);
        }
        int count = 0;
        for (long id : ids(uri, match, where, whereArgs)) {
            count += deleteDownload(db, id);
            changed(id);
        }
        return count;
    }

    /** the row, its headers, its file (when it is one the downloads own or the app's) and its media store item */
    private int deleteDownload(SQLiteDatabase db, long id) {
        stop(id);
        String path = null, media = null;
        try (Cursor c = db.rawQuery("SELECT " + Downloads.Impl._DATA + ", " + Downloads.Impl.COLUMN_MEDIASTORE_URI + ", "
                + Downloads.Impl.COLUMN_STATUS + ", " + Downloads.Impl.COLUMN_VISIBILITY + " FROM " + DB_TABLE + " WHERE _id=" + id, null)) {
            if (!c.moveToFirst()) return 0;
            path = c.getString(0);
            media = c.getString(1);
        }
        NotificationManager.cancelSystem("download:" + id);
        if (!TextUtils.isEmpty(path)) {
            File f = new File(path);
            if (f.exists() && !f.delete()) Log.w(TAG, "Failed to delete " + f);
        }
        if (!TextUtils.isEmpty(media)) {
            try { getContext().getContentResolver().delete(Uri.parse(media), null, null); } catch (RuntimeException e) { Log.w(TAG, "media store: " + e); }
        }
        db.delete(HEADERS_TABLE, Downloads.Impl.RequestHeaders.COLUMN_DOWNLOAD_ID + "=" + id, null);
        return db.delete(DB_TABLE, "_id=" + id, null);
    }

    private long[] ids(Uri uri, int match, String where, String[] whereArgs) {
        SQLiteQueryBuilder qb = builder(uri, match);
        try (Cursor c = qb.query(db(), new String[] {Downloads.Impl._ID}, where, whereArgs, null, null, null)) {
            long[] ids = new long[c.getCount()];
            for (int i = 0; c.moveToNext(); i++) ids[i] = c.getLong(0);
            return ids;
        }
    }

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        int match = sURIMatcher.match(uri);
        if (match != MY_DOWNLOADS_ID && match != ALL_DOWNLOADS_ID && match != PUBLIC_DOWNLOAD_ID) {
            throw new FileNotFoundException("Invalid URI: " + uri);
        }
        long id = ContentUris.parseId(uri);
        String path;
        boolean allowWrite;
        try (Cursor c = db().rawQuery("SELECT " + Downloads.Impl._DATA + ", " + Downloads.Impl.COLUMN_ALLOW_WRITE + ", "
                + Downloads.Impl.COLUMN_DELETED + " FROM " + DB_TABLE + " WHERE _id=" + id, null)) {
            if (!c.moveToFirst() || c.getInt(2) != 0) throw new FileNotFoundException("No file found for " + uri + " as UID " + android.os.Process.myUid());
            path = c.getString(0);
            allowWrite = c.getInt(1) != 0;
        }
        if (path == null) throw new FileNotFoundException("No filename found.");
        File file = new File(path);
        if (!file.exists()) throw new FileNotFoundException("No file found for " + uri);
        int pfdMode = ParcelFileDescriptor.parseMode(mode);
        if (pfdMode != ParcelFileDescriptor.MODE_READ_ONLY && !allowWrite) {
            throw new SecurityException("Insufficient permissions to open file for writing: " + uri);
        }
        return ParcelFileDescriptor.open(file, pfdMode);
    }

    @Override public Bundle call(String method, String arg, Bundle extras) {
        switch (method) {
            case Downloads.CALL_CREATE_EXTERNAL_PUBLIC_DIR: {
                String dirType = extras.getString(Downloads.DIR_TYPE);
                if (!Environment.isStandardDirectory(dirType)) throw new IllegalStateException("Not one of standard directories: " + dirType);
                File dir = Environment.getExternalStoragePublicDirectory(dirType);
                if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("Unable to create directory: " + dir.getAbsolutePath());
                return null;
            }
            case Downloads.CALL_MEDIASTORE_DOWNLOADS_DELETED: {
                long[] ids = extras.getLongArray(Downloads.EXTRA_IDS);
                if (ids != null) for (long id : ids) deleteDownload(db(), id);
                return null;
            }
            case Downloads.CALL_REVOKE_MEDIASTORE_URI_PERMS:
                return null;
            default:
                throw new UnsupportedOperationException("Unsupported call: " + method);
        }
    }

    // ------------------------------------------------------------------------------------------ downloading

    /** DownloadJobService: a thread for a download that should run (not deleted, paused or finished) */
    private void schedule(long id) {
        if (mActive.contains(id)) return;
        int status;
        boolean deleted;
        try (Cursor c = db().rawQuery("SELECT " + Downloads.Impl.COLUMN_STATUS + ", " + Downloads.Impl.COLUMN_DELETED + ", "
                + Downloads.Impl.COLUMN_CONTROL + " FROM " + DB_TABLE + " WHERE _id=" + id, null)) {
            if (!c.moveToFirst()) return;
            status = c.getInt(0);
            deleted = c.getInt(1) != 0;
            if (c.getInt(2) == Downloads.Impl.CONTROL_PAUSED) return;
        }
        if (deleted || Downloads.Impl.isStatusCompleted(status) || status == Downloads.Impl.STATUS_PAUSED_BY_APP) return;
        mActive.add(id);
        mStopped.remove(id);
        Thread t = new Thread(() -> {
            try {
                run(id);
            } catch (Throwable e) {
                Log.w(TAG, "Download " + id + " failed", e);
            } finally {
                mHandler.post(() -> mActive.remove(id));
            }
        }, "DownloadThread " + id);
        t.start();
    }

    private void stop(long id) { if (mActive.contains(id)) mStopped.add(id); }

    /** the request as DownloadThread makes it, and the row as it goes */
    private void run(long id) {
        String url, hint, mime, cookie, agent, referer;
        int destination, numFailed, visibility;
        boolean allowMetered;
        try (Cursor c = db().rawQuery("SELECT uri, hint, mimetype, cookiedata, useragent, referer, destination, numfailed, visibility, "
                + "allow_metered FROM " + DB_TABLE + " WHERE _id=" + id, null)) {
            if (!c.moveToFirst()) return;
            url = c.getString(0); hint = c.getString(1); mime = c.getString(2); cookie = c.getString(3); agent = c.getString(4);
            referer = c.getString(5); destination = c.getInt(6); numFailed = c.getInt(7); visibility = c.getInt(8);
            allowMetered = c.getInt(9) != 0;
        }
        // the network the request allows (DownloadInfo.checkCanUseNetwork)
        Net.State net = Net.state();
        if (!net.online) { waitFor(id, Downloads.Impl.STATUS_WAITING_FOR_NETWORK, 0); return; }
        if (!allowMetered && "cellular".equals(net.type)) { waitFor(id, Downloads.Impl.STATUS_QUEUED_FOR_WIFI, 0); return; }
        ContentValues v = new ContentValues();
        v.put(Downloads.Impl.COLUMN_STATUS, Downloads.Impl.STATUS_RUNNING);
        update(id, v);
        mHandler.post(() -> notifyOf(id));
        File file = null;
        try {
            HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setInstanceFollowRedirects(true);
            try (Cursor h = db().rawQuery("SELECT header, value FROM " + HEADERS_TABLE + " WHERE download_id=" + id, null)) {
                while (h.moveToNext()) conn.addRequestProperty(h.getString(0), h.getString(1));
            }
            if (cookie != null && conn.getRequestProperty("Cookie") == null) conn.addRequestProperty("Cookie", cookie);
            if (referer != null && conn.getRequestProperty("Referer") == null) conn.addRequestProperty("Referer", referer);
            if (conn.getRequestProperty("User-Agent") == null) {
                conn.addRequestProperty("User-Agent", agent != null ? agent : System.getProperty("http.agent"));
            }
            conn.setRequestProperty("Accept-Encoding", "identity");
            int code = conn.getResponseCode();
            if (stopped(id)) return;
            if (code < 200 || code >= 300) {
                // DownloadThread: errors end the download with their HTTP code; other codes are unhandled
                int status = code >= 400 && code < 600 ? code : code >= 300 && code < 400 ? Downloads.Impl.STATUS_UNHANDLED_REDIRECT
                        : Downloads.Impl.STATUS_UNHANDLED_HTTP_CODE;
                finish(id, status, "Unhandled HTTP response: " + code + " " + conn.getResponseMessage());
                return;
            }
            String type = conn.getContentType();
            if (mime == null && type != null) mime = Intent.normalizeMimeType(type);
            long length = conn.getContentLengthLong();
            file = new File(generateSaveFile(url, hint, conn.getHeaderField("Content-Disposition"), conn.getHeaderField("Content-Location"),
                    mime, destination));
            v = new ContentValues();
            v.put(Downloads.Impl._DATA, file.getAbsolutePath());
            v.put(Downloads.Impl.COLUMN_MIME_TYPE, mime);
            v.put(Downloads.Impl.COLUMN_TOTAL_BYTES, length);
            String etag = conn.getHeaderField("ETag");
            if (etag != null) v.put(ETAG, etag);
            update(id, v);
            long written = 0, lastUpdate = SystemClock.elapsedRealtime(), lastBytes = 0;
            try (InputStream in = conn.getInputStream(); OutputStream out = new FileOutputStream(file)) {
                byte[] buf = new byte[8192];
                for (int n; (n = in.read(buf)) > 0; ) {
                    if (stopped(id)) return;
                    out.write(buf, 0, n);
                    written += n;
                    long now = SystemClock.elapsedRealtime();
                    if (written - lastBytes > MIN_PROGRESS_STEP && now - lastUpdate > MIN_PROGRESS_TIME) {
                        ContentValues p = new ContentValues();
                        p.put(Downloads.Impl.COLUMN_CURRENT_BYTES, written);
                        update(id, p);
                        lastBytes = written;
                        lastUpdate = now;
                    }
                }
            }
            if (length >= 0 && written != length) {
                finish(id, Downloads.Impl.STATUS_HTTP_DATA_ERROR, "Content length mismatch; found " + written + " instead of " + length);
                return;
            }
            v = new ContentValues();
            v.put(Downloads.Impl.COLUMN_CURRENT_BYTES, written);
            v.put(Downloads.Impl.COLUMN_TOTAL_BYTES, written);
            v.put(Downloads.Impl.COLUMN_FAILED_CONNECTIONS, 0);
            update(id, v);
            // a download the user sees (in shared storage): the media store's downloads have it
            boolean visible = intOf(id, Downloads.Impl.COLUMN_IS_VISIBLE_IN_DOWNLOADS_UI) != 0
                    || intOf(id, Downloads.Impl.COLUMN_MEDIA_SCANNED) != Downloads.Impl.MEDIA_NOT_SCANNABLE;
            if (visible && (destination == Downloads.Impl.DESTINATION_EXTERNAL || destination == Downloads.Impl.DESTINATION_FILE_URI)) scan(id, file);
            finish(id, Downloads.Impl.STATUS_SUCCESS, null);
        } catch (IOException e) {
            if (stopped(id)) return;
            if (file != null) file.delete();
            // a failed connection: wait for the network, or retry with back-off (DownloadInfo.restartTime)
            if (!Net.state().online) { waitFor(id, Downloads.Impl.STATUS_WAITING_FOR_NETWORK, 0); return; }
            numFailed++;
            if (numFailed < MAX_RETRIES) {
                ContentValues f = new ContentValues();
                f.put(Downloads.Impl.COLUMN_FAILED_CONNECTIONS, numFailed);
                f.put(Downloads.Impl.COLUMN_ERROR_MSG, String.valueOf(e.getMessage()));
                update(id, f);
                long delay = RETRY_FIRST_DELAY * (1000L + new Random().nextInt(1001)) * (1L << (numFailed - 1));
                waitFor(id, Downloads.Impl.STATUS_WAITING_TO_RETRY, delay);
            } else {
                finish(id, Downloads.Impl.STATUS_HTTP_DATA_ERROR, String.valueOf(e.getMessage()));
            }
        }
    }

    private boolean stopped(long id) { return mStopped.contains(id); }

    /** a paused status, checked again after delay ms (0: when the page is online) */
    private void waitFor(long id, int status, long delay) {
        ContentValues v = new ContentValues();
        v.put(Downloads.Impl.COLUMN_STATUS, status);
        update(id, v);
        mHandler.post(() -> notifyOf(id));
        mHandler.postDelayed(new Runnable() {
            @Override public void run() {
                if (mActive.contains(id)) return;
                if (delay == 0 && !Net.state().online) { mHandler.postDelayed(this, 2000); return; }
                schedule(id);
            }
        }, delay == 0 ? 2000 : delay);
    }

    /** the final status: the row, the notification, and ACTION_DOWNLOAD_COMPLETE (DownloadInfo.sendIntentIfRequested) */
    private void finish(long id, int status, String error) {
        ContentValues v = new ContentValues();
        v.put(Downloads.Impl.COLUMN_STATUS, status);
        if (error != null) v.put(Downloads.Impl.COLUMN_ERROR_MSG, error);
        if (!Downloads.Impl.isStatusSuccess(status)) {
            String path = stringOf(id, Downloads.Impl._DATA);
            if (path != null) new File(path).delete();
            v.putNull(Downloads.Impl._DATA);
        }
        update(id, v);
        if (error != null) Log.w(TAG, "Download " + id + " finished with status " + status + ": " + error);
        mHandler.post(() -> {
            notifyOf(id);
            String pkg = stringOf(id, Downloads.Impl.COLUMN_NOTIFICATION_PACKAGE);
            if (pkg == null) return;
            String cls = stringOf(id, Downloads.Impl.COLUMN_NOTIFICATION_CLASS);
            Intent intent = new Intent(DownloadManager.ACTION_DOWNLOAD_COMPLETE);
            if (intOf(id, Downloads.Impl.COLUMN_IS_PUBLIC_API) != 0) {
                intent.setPackage(pkg);
            } else {
                if (cls == null) return;
                intent.setClassName(pkg, cls);
                String extras = stringOf(id, Downloads.Impl.COLUMN_NOTIFICATION_EXTRAS);
                if (extras != null) intent.putExtra(Downloads.Impl.COLUMN_NOTIFICATION_EXTRAS, extras);
                intent.setData(ContentUris.withAppendedId(Downloads.Impl.ALL_DOWNLOADS_CONTENT_URI, id));
            }
            intent.putExtra(DownloadManager.EXTRA_DOWNLOAD_ID, id);
            getContext().sendBroadcast(intent);
        });
    }

    /** MediaStore.scanFile of a download in shared storage (outside Android/), and its downloads columns */
    private void scan(long id, File file) {
        String root = Environment.getExternalStorageDirectory().getAbsolutePath() + "/";
        String path = file.getAbsolutePath();
        if (!path.startsWith(root) || path.startsWith(root + "Android/")) return;
        try {
            Uri media = MediaStore.scanFile(getContext().getContentResolver(), file);
            if (media == null) return;
            ContentValues mv = new ContentValues();
            mv.put(MediaStore.Downloads.DOWNLOAD_URI, stringOf(id, Downloads.Impl.COLUMN_URI));
            mv.put(MediaStore.Downloads.REFERER_URI, stringOf(id, Downloads.Impl.COLUMN_REFERER));
            Uri downloads = MediaStore.Downloads.getContentUri(MediaStore.getVolumeName(media), ContentUris.parseId(media));
            getContext().getContentResolver().update(downloads, mv, null, null);
            ContentValues v = new ContentValues();
            v.put(Downloads.Impl.COLUMN_MEDIASTORE_URI, media.toString());
            v.put(Downloads.Impl.COLUMN_MEDIAPROVIDER_URI, media.toString());
            v.put(Downloads.Impl.COLUMN_MEDIA_SCANNED, Downloads.Impl.MEDIA_SCANNED);
            update(id, v);
        } catch (RuntimeException e) {
            Log.w(TAG, "Failed to scan " + file + ": " + e);
        }
    }

    // ------------------------------------------------------------------------------------------ notifications

    /** DownloadNotifier: the running download (VISIBLE, VISIBLE_NOTIFY_COMPLETED), the finished one (NOTIFY_COMPLETED, ONLY_COMPLETION) */
    private void notifyOf(long id) {
        String title, pkg;
        int status, visibility;
        long total, current;
        try (Cursor c = db().rawQuery("SELECT title, status, visibility, total_bytes, current_bytes, notificationpackage, deleted FROM "
                + DB_TABLE + " WHERE _id=" + id, null)) {
            if (!c.moveToFirst() || c.getInt(6) != 0) { NotificationManager.cancelSystem("download:" + id); return; }
            title = c.getString(0); status = c.getInt(1); visibility = c.getInt(2); total = c.getLong(3); current = c.getLong(4);
            pkg = c.getString(5);
        }
        if (TextUtils.isEmpty(title)) title = "<Untitled>";
        String key = "download:" + id;
        boolean done = Downloads.Impl.isStatusCompleted(status);
        boolean showRunning = visibility == Downloads.Impl.VISIBILITY_VISIBLE || visibility == Downloads.Impl.VISIBILITY_VISIBLE_NOTIFY_COMPLETED;
        boolean showDone = visibility == Downloads.Impl.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
                || visibility == DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_ONLY_COMPLETION;
        if (!done) {
            if (!showRunning) return;
            String text = status == Downloads.Impl.STATUS_WAITING_FOR_NETWORK || status == Downloads.Impl.STATUS_QUEUED_FOR_WIFI
                    ? "Waiting for network connection" : total > 0 ? (int) (current * 100 / total) + "%" : "Downloading\u2026";
            NotificationManager.showSystem(key, title, text, true, true, () -> clickedRunning(id, pkg), null);
        } else if (showDone) {
            boolean ok = Downloads.Impl.isStatusSuccess(status);
            NotificationManager.showSystem(key, title, ok ? "Download complete" : "Download unsuccessful", false, false,
                    ok ? () -> open(id) : () -> clickedRunning(id, pkg), null);
        } else {
            NotificationManager.cancelSystem(key);
        }
    }

    /** DownloadReceiver's ACTION_LIST: the app hears ACTION_NOTIFICATION_CLICKED */
    private void clickedRunning(long id, String pkg) {
        if (pkg == null) return;
        Intent i = new Intent(DownloadManager.ACTION_NOTIFICATION_CLICKED);
        i.setPackage(pkg);
        i.putExtra(DownloadManager.EXTRA_NOTIFICATION_CLICK_DOWNLOAD_IDS, new long[] {id});
        getContext().sendBroadcast(i);
    }

    /** DownloadReceiver's ACTION_OPEN: the file in an activity that views its type, else a toast */
    private void open(long id) {
        Uri uri = ContentUris.withAppendedId(Downloads.Impl.ALL_DOWNLOADS_CONTENT_URI, id);
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(uri, stringOf(id, Downloads.Impl.COLUMN_MIME_TYPE));
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            getContext().startActivity(i);
        } catch (ActivityNotFoundException e) {
            android.widget.Toast.makeText(getContext(), "Can't open file", android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    // ------------------------------------------------------------------------------------------ file names

    private static final Pattern CONTENT_DISPOSITION_PATTERN = Pattern.compile("attachment;\\s*filename\\s*=\\s*\"([^\"]*)\"");
    private static final Object sUniqueLock = new Object();
    private static final Random sRandom = new Random(SystemClock.uptimeMillis());

    /** Helpers.generateSaveFile: the file the download goes to, made to reserve it */
    private String generateSaveFile(String url, String hint, String contentDisposition, String contentLocation, String mimeType,
            int destination) throws IOException {
        File parent;
        String name;
        if (destination == Downloads.Impl.DESTINATION_FILE_URI) {
            File file = new File(Uri.parse(hint).getPath());
            parent = file.getParentFile().getAbsoluteFile();
            name = file.getName();
        } else {
            parent = destination == Downloads.Impl.DESTINATION_EXTERNAL
                    ? new File(Environment.getExternalStorageDirectory(), Environment.DIRECTORY_DOWNLOADS)
                    : new File(new File(getContext().getApplicationInfo().dataDir, ".a2w"), "downloads");
            name = chooseFilename(url, hint, contentDisposition, contentLocation);
        }
        if (!(parent.isDirectory() || parent.mkdirs())) throw new IOException("Failed to create parent for " + parent);
        String prefix, suffix;
        int dotIndex = name.lastIndexOf('.');
        boolean missingExtension = dotIndex < 0;
        if (destination == Downloads.Impl.DESTINATION_FILE_URI) {
            prefix = missingExtension ? name : name.substring(0, dotIndex);
            suffix = missingExtension ? "" : name.substring(dotIndex);
        } else if (missingExtension) {
            prefix = name;
            suffix = chooseExtensionFromMimeType(mimeType, true);
        } else {
            prefix = name.substring(0, dotIndex);
            suffix = chooseExtensionFromFilename(mimeType, name, dotIndex);
        }
        synchronized (sUniqueLock) {
            name = generateAvailableFilename(parent, prefix, suffix);
            File file = new File(parent, name);
            file.createNewFile();
            return file.getAbsolutePath();
        }
    }

    private static String chooseFilename(String url, String hint, String contentDisposition, String contentLocation) {
        String filename = null;
        if (hint != null && !hint.endsWith("/")) {
            int index = hint.lastIndexOf('/') + 1;
            filename = index > 0 ? hint.substring(index) : hint;
        }
        if (filename == null && contentDisposition != null) {
            Matcher m = CONTENT_DISPOSITION_PATTERN.matcher(contentDisposition);
            if (m.find()) {
                filename = m.group(1);
                int index = filename.lastIndexOf('/') + 1;
                if (index > 0) filename = filename.substring(index);
            }
        }
        if (filename == null && contentLocation != null) {
            String decoded = Uri.decode(contentLocation);
            if (decoded != null && !decoded.endsWith("/") && decoded.indexOf('?') < 0) {
                int index = decoded.lastIndexOf('/') + 1;
                filename = index > 0 ? decoded.substring(index) : decoded;
            }
        }
        if (filename == null) {
            String decoded = Uri.decode(url);
            if (decoded != null && !decoded.endsWith("/") && decoded.indexOf('?') < 0) {
                int index = decoded.lastIndexOf('/') + 1;
                if (index > 0) filename = decoded.substring(index);
            }
        }
        if (filename == null) filename = "downloadfile";
        return FileUtils.buildValidFatFilename(filename);
    }

    private static String chooseExtensionFromMimeType(String mimeType, boolean useDefaults) {
        String extension = null;
        if (mimeType != null) {
            extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType);
            if (extension != null) extension = "." + extension;
        }
        if (extension == null) {
            if (mimeType != null && mimeType.toLowerCase().startsWith("text/")) {
                if (mimeType.equalsIgnoreCase("text/html")) extension = ".html";
                else if (useDefaults) extension = ".txt";
            } else if (useDefaults) {
                extension = ".bin";
            }
        }
        return extension;
    }

    private static String chooseExtensionFromFilename(String mimeType, String filename, int lastDotIndex) {
        String extension = null;
        if (mimeType != null) {
            String typeFromExt = MimeTypeMap.getSingleton().getMimeTypeFromExtension(filename.substring(lastDotIndex + 1));
            if (typeFromExt == null || !typeFromExt.equalsIgnoreCase(mimeType)) extension = chooseExtensionFromMimeType(mimeType, false);
        }
        if (extension == null) extension = filename.substring(lastDotIndex);
        return extension;
    }

    /** [prefix][suffix], else [prefix]-[sequence][suffix] with the sequence growing as Helpers grows it */
    private static String generateAvailableFilename(File parent, String prefix, String suffix) throws IOException {
        String name = FileUtils.buildValidFatFilename(prefix + suffix);
        if (!"recovery".equalsIgnoreCase(name) && !new File(parent, name).exists()) return name;
        int sequence = 1;
        for (int magnitude = 1; magnitude < 1000000000; magnitude *= 10) {
            for (int iteration = 0; iteration < 9; ++iteration) {
                name = FileUtils.buildValidFatFilename(prefix + "-" + sequence + suffix);
                if (!new File(parent, name).exists()) return name;
                sequence += sRandom.nextInt(magnitude) + 1;
            }
        }
        throw new IOException("Failed to generate an available filename");
    }

    // ------------------------------------------------------------------------------------------ helpers

    private void update(long id, ContentValues v) {
        v.put(Downloads.Impl.COLUMN_LAST_MODIFICATION, System.currentTimeMillis());
        db().update(DB_TABLE, v, "_id=" + id, null);
        changed(id);
    }

    /** observers of the download (either base uri) and of the lists hear of a change */
    private void changed(long id) {
        ContentResolver cr = getContext().getContentResolver();
        cr.notifyChange(ContentUris.withAppendedId(Downloads.Impl.CONTENT_URI, id), null);
        cr.notifyChange(ContentUris.withAppendedId(Downloads.Impl.ALL_DOWNLOADS_CONTENT_URI, id), null);
    }

    private String stringOf(long id, String column) {
        try (Cursor c = db().rawQuery("SELECT " + column + " FROM " + DB_TABLE + " WHERE _id=" + id, null)) {
            return c.moveToFirst() ? c.getString(0) : null;
        }
    }

    private int intOf(long id, String column) {
        try (Cursor c = db().rawQuery("SELECT " + column + " FROM " + DB_TABLE + " WHERE _id=" + id, null)) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    private static void copy(String key, ContentValues from, ContentValues to) {
        if (!from.containsKey(key)) return;
        Object o = from.get(key);
        if (o == null) to.putNull(key);
        else if (o instanceof Boolean) to.put(key, (Boolean) o);
        else if (o instanceof Integer) to.put(key, (Integer) o);
        else if (o instanceof Long) to.put(key, (Long) o);
        else to.put(key, o.toString());
    }
}
