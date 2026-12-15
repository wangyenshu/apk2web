package android.content;

import android.accounts.Account;
import android.content.res.AssetFileDescriptor;
import android.database.ContentObserver;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.util.Log;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/** Content URIs: this app's own providers (called in-process), files and android.resource; other apps' providers are absent. */
public class ContentResolver {
  public static final String EXTRA_HONORED_ARGS = "android.content.extra.HONORED_ARGS";
  public static final String EXTRA_REFRESH_SUPPORTED = "android.content.extra.REFRESH_SUPPORTED";
  public static final String EXTRA_SIZE = "android.content.extra.SIZE";
  /** @hide */ public static final String EXTRA_ORIENTATION = "android.content.extra.ORIENTATION";
  public static final String EXTRA_TOTAL_COUNT = "android.content.extra.TOTAL_COUNT";
  public static final String QUERY_ARG_GROUP_COLUMNS = "android:query-arg-group-columns";
  public static final String QUERY_ARG_SORT_COLLATION = "android:query-arg-sort-collation";
  public static final String QUERY_ARG_SORT_DIRECTION = "android:query-arg-sort-direction";
  public static final String QUERY_ARG_SORT_LOCALE = "android:query-arg-sort-locale";
  public static final int QUERY_SORT_DIRECTION_ASCENDING = 0;
  public static final int QUERY_SORT_DIRECTION_DESCENDING = 1;
  public static final String SYNC_EXTRAS_ACCOUNT = "account";
  public static final String SYNC_EXTRAS_DISCARD_LOCAL_DELETIONS = "discard_deletions";
  public static final String SYNC_EXTRAS_DO_NOT_RETRY = "do_not_retry";
  public static final String SYNC_EXTRAS_FORCE = "force";
  public static final String SYNC_EXTRAS_IGNORE_BACKOFF = "ignore_backoff";
  public static final String SYNC_EXTRAS_IGNORE_SETTINGS = "ignore_settings";
  public static final String SYNC_EXTRAS_INITIALIZE = "initialize";
  public static final String SYNC_EXTRAS_OVERRIDE_TOO_MANY_DELETIONS = "deletions_override";
  public static final String SYNC_EXTRAS_REQUIRE_CHARGING = "require_charging";
  public static final String SYNC_EXTRAS_SCHEDULE_AS_EXPEDITED_JOB = "schedule_as_expedited_job";
  private static final String TAG = "ContentResolver";
  public static final String SCHEME_CONTENT = "content", SCHEME_ANDROID_RESOURCE = "android.resource", SCHEME_FILE = "file";
  public static final String CURSOR_ITEM_BASE_TYPE = "vnd.android.cursor.item", CURSOR_DIR_BASE_TYPE = "vnd.android.cursor.dir", ANY_CURSOR_ITEM_TYPE = "vnd.android.cursor.item/*";
  public static final String QUERY_ARG_SQL_SELECTION = "android:query-arg-sql-selection", QUERY_ARG_SQL_SELECTION_ARGS = "android:query-arg-sql-selection-args",
      QUERY_ARG_SQL_SORT_ORDER = "android:query-arg-sql-sort-order", QUERY_ARG_SQL_GROUP_BY = "android:query-arg-sql-group-by",
      QUERY_ARG_SQL_HAVING = "android:query-arg-sql-having", QUERY_ARG_SQL_LIMIT = "android:query-arg-sql-limit",
      QUERY_ARG_LIMIT = "android:query-arg-limit", QUERY_ARG_OFFSET = "android:query-arg-offset", QUERY_ARG_SORT_COLUMNS = "android:query-arg-sort-columns";
  public static final String SYNC_EXTRAS_MANUAL = "force", SYNC_EXTRAS_EXPEDITED = "expedited", SYNC_EXTRAS_UPLOAD = "upload";
  public static final int SYNC_OBSERVER_TYPE_SETTINGS = 1, SYNC_OBSERVER_TYPE_PENDING = 2, SYNC_OBSERVER_TYPE_ACTIVE = 4;
  public static final int NOTIFY_SYNC_TO_NETWORK = 1, NOTIFY_SKIP_NOTIFY_FOR_DESCENDANTS = 2, NOTIFY_INSERT = 4, NOTIFY_UPDATE = 8, NOTIFY_DELETE = 16;

  private static final ArrayList<ContentProvider> providers = new ArrayList<>();
  private static final ArrayList<Object[]> observers = new ArrayList<>();   // {Uri, Boolean descendants, ContentObserver}
  private final Context mContext;
  public ContentResolver(Context context) { mContext = context; }
  /** (hidden) the key of a remote callback's result */
  public static final String REMOTE_CALLBACK_RESULT = "result";

  /** web: a provider of this app, created at startup (ActivityThread installs them before Application.onCreate) */
  public static void installProvider(ContentProvider p) { providers.add(p); }
  /** web: the app's providers (ActivityThread's component callbacks reach them) */
  public static ContentProvider[] installedProviders() { return providers.toArray(new ContentProvider[0]); }
  static ContentProvider provider(String authority) {
    if (authority == null) return null;
    authority = ContentProvider.getAuthorityWithoutUserId(authority);   // "user@authority" names the device's one user
    for (ContentProvider p : providers) {
      String[] a = p.authorities();
      if (a != null) for (String s : a) if (s.equals(authority)) return p;
    }
    return a2w.gms.Gms.provider(authority);   // Google Play services' (when the page has them)
  }
  /** wrap(): every call of this resolver goes to the one provider */
  private ContentProvider mWrapped;
  /** a resolver whose calls all go to the provider (ContentResolver.wrap) */
  public static ContentResolver wrap(ContentProvider wrapped) {
    java.util.Objects.requireNonNull(wrapped);
    ContentResolver r = new ContentResolver(wrapped.getContext());
    r.mWrapped = wrapped;
    return r;
  }
  public static ContentResolver wrap(ContentProviderClient wrapped) { return wrap(wrapped.getLocalContentProvider()); }
  private ContentProvider providerOf(String authority) { return mWrapped != null ? mWrapped : a2w$acquireProvider(authority); }
  /** (hidden) the provider of an authority: the app's (a mock resolver has its own; AOSP's acquireProvider) */
  protected ContentProvider a2w$acquireProvider(String authority) { return provider(authority); }
  private ContentProvider provider(Uri uri) {
    if (mWrapped != null) return mWrapped;
    if (!SCHEME_CONTENT.equals(uri.getScheme())) return null;
    ContentProvider p = a2w$acquireProvider(uri.getAuthority());
    if (p == null) Log.w(TAG, "Failed to find provider info for " + uri.getAuthority());
    return p;
  }

  /** a label and icon for a MIME type's kind (images, video, audio, text, documents, archives, else a file) */
  public final MimeTypeInfo getTypeInfo(String mimeType) {
    java.util.Objects.requireNonNull(mimeType);
    String m = mimeType.toLowerCase(java.util.Locale.ROOT);
    String label;
    int icon;
    if (m.startsWith("image/")) { label = "Image"; icon = android.R.drawable.ic_menu_gallery; }
    else if (m.startsWith("video/")) { label = "Video"; icon = android.R.drawable.ic_media_play; }
    else if (m.startsWith("audio/")) { label = "Audio"; icon = android.R.drawable.ic_lock_silent_mode_off; }
    else if (m.equals("application/pdf")) { label = "PDF document"; icon = android.R.drawable.ic_menu_agenda; }
    else if (m.startsWith("text/") || m.contains("document") || m.contains("msword") || m.contains("rtf")) { label = "Document"; icon = android.R.drawable.ic_menu_edit; }
    else if (m.contains("spreadsheet") || m.contains("excel") || m.contains("csv")) { label = "Spreadsheet"; icon = android.R.drawable.ic_menu_sort_by_size; }
    else if (m.contains("presentation") || m.contains("powerpoint")) { label = "Presentation"; icon = android.R.drawable.ic_menu_slideshow; }
    else if (m.contains("zip") || m.contains("tar") || m.contains("compressed") || m.contains("archive") || m.contains("rar") || m.contains("7z")) { label = "Archive"; icon = android.R.drawable.ic_menu_save; }
    else if (m.equals("application/vnd.android.package-archive")) { label = "App"; icon = android.R.drawable.sym_def_app_icon; }
    else { label = "File"; icon = android.R.drawable.ic_menu_info_details; }
    return new MimeTypeInfo(android.graphics.drawable.Icon.createWithResource("android", icon), label, label);
  }
  public static final class MimeTypeInfo {
    private final android.graphics.drawable.Icon mIcon;
    private final CharSequence mLabel, mContentDescription;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public MimeTypeInfo(a2w.Hidden hidden) { this(null, "", ""); }
    MimeTypeInfo(android.graphics.drawable.Icon icon, CharSequence label, CharSequence contentDescription) { mIcon = icon; mLabel = label; mContentDescription = contentDescription; }
    public android.graphics.drawable.Icon getIcon() { return mIcon; }
    public CharSequence getLabel() { return mLabel; }
    public CharSequence getContentDescription() { return mContentDescription; }
  }
  public final String getType(Uri url) { ContentProvider p = provider(url); return p == null ? null : p.getType(url); }
  public String[] getStreamTypes(Uri url, String mimeTypeFilter) { ContentProvider p = provider(url); return p == null ? null : p.getStreamTypes(url, mimeTypeFilter); }
  // every query reaches the provider as its Bundle form, as ContentProvider.Transport makes it
  public final Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
    return query(uri, projection, selection, selectionArgs, sortOrder, null);
  }
  public final Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder, android.os.CancellationSignal cs) {
    return query(uri, projection, createSqlQueryBundle(selection, selectionArgs, sortOrder), cs);
  }
  /** @hide the Bundle form of an SQL query's selection, arguments and order (null when there are none) */
  public static Bundle createSqlQueryBundle(String selection, String[] selectionArgs, String sortOrder) {
    if (selection == null && selectionArgs == null && sortOrder == null) return null;
    Bundle queryArgs = new Bundle();
    if (selection != null) queryArgs.putString(QUERY_ARG_SQL_SELECTION, selection);
    if (selectionArgs != null) queryArgs.putStringArray(QUERY_ARG_SQL_SELECTION_ARGS, selectionArgs);
    if (sortOrder != null) queryArgs.putString(QUERY_ARG_SQL_SORT_ORDER, sortOrder);
    return queryArgs;
  }
  public final Cursor query(Uri uri, String[] projection, Bundle queryArgs, android.os.CancellationSignal cs) {
    ContentProvider p = provider(uri);
    return p == null ? null : p.query(uri, projection, queryArgs, cs);
  }
  /** @hide the canonical form, or the uri itself when there is none */
  public final Uri canonicalizeOrElse(Uri uri) {
    Uri c = canonicalize(uri);
    return c != null ? c : uri;
  }
  /** @hide */
  public static final String MIME_TYPE_DEFAULT = "application/octet-stream";
  public final Uri canonicalize(Uri url) { ContentProvider p = provider(url); return p == null ? null : p.canonicalize(url); }
  public final Uri uncanonicalize(Uri url) { ContentProvider p = provider(url); return p == null ? null : p.uncanonicalize(url); }
  public final boolean refresh(Uri url, Bundle args, android.os.CancellationSignal cs) { ContentProvider p = provider(url); return p != null && p.refresh(url, args, cs); }
  public final Uri insert(Uri url, ContentValues values) {
    ContentProvider p = provider(url);
    if (p == null) throw new IllegalArgumentException("Unknown URL " + url);
    return p.insert(url, values);
  }
  public final Uri insert(Uri url, ContentValues values, Bundle extras) { return insert(url, values); }
  public ContentProviderResult[] applyBatch(String authority, ArrayList<ContentProviderOperation> operations) throws OperationApplicationException {
    ContentProvider p = providerOf(authority);
    if (p == null) throw new IllegalArgumentException("Unknown authority " + authority);
    return p.applyBatch(operations);
  }
  public final int bulkInsert(Uri url, ContentValues[] values) {
    ContentProvider p = provider(url);
    if (p == null) throw new IllegalArgumentException("Unknown URL " + url);
    return p.bulkInsert(url, values);
  }
  public final int delete(Uri url, String where, String[] selectionArgs) {
    ContentProvider p = provider(url);
    if (p == null) throw new IllegalArgumentException("Unknown URL " + url);
    return p.delete(url, where, selectionArgs);
  }
  public final int delete(Uri url, Bundle extras) { ContentProvider p = provider(url); if (p == null) throw new IllegalArgumentException("Unknown URL " + url); return p.delete(url, extras); }
  public final int update(Uri uri, ContentValues values, String where, String[] selectionArgs) {
    ContentProvider p = provider(uri);
    if (p == null) throw new IllegalArgumentException("Unknown URI " + uri);
    return p.update(uri, values, where, selectionArgs);
  }
  public final int update(Uri uri, ContentValues values, Bundle extras) { ContentProvider p = provider(uri); if (p == null) throw new IllegalArgumentException("Unknown URI " + uri); return p.update(uri, values, extras); }
  public final Bundle call(Uri uri, String method, String arg, Bundle extras) { java.util.Objects.requireNonNull(uri, "uri"); return call(uri.getAuthority(), method, arg, extras); }
  public final Bundle call(String authority, String method, String arg, Bundle extras) {
    java.util.Objects.requireNonNull(authority, "authority");
    java.util.Objects.requireNonNull(method, "method");
    ContentProvider p = providerOf(authority);
    if (p == null) throw new IllegalArgumentException("Unknown authority " + authority);
    return p.call(ContentProvider.getAuthorityWithoutUserId(authority), method, arg, extras);
  }

  // ---------------------------------------------------------------- streams
  public final InputStream openInputStream(Uri uri) throws FileNotFoundException {
    String scheme = uri.getScheme();
    if (SCHEME_ANDROID_RESOURCE.equals(scheme)) {
      int id = resourceId(uri);
      try { return mContext.getResources().openRawResource(id); } catch (RuntimeException e) { throw new FileNotFoundException("Resource does not exist: " + uri); }
    }
    if (SCHEME_FILE.equals(scheme) || scheme == null) {
      String path = uri.getPath();
      if (path != null && path.startsWith("/android_asset/")) {
        try { return mContext.getAssets().open(path.substring("/android_asset/".length())); } catch (java.io.IOException e) { throw new FileNotFoundException(e.getMessage()); }
      }
      return new FileInputStream(new File(path));
    }
    AssetFileDescriptor fd = openAssetFileDescriptor(uri, "r");
    if (fd == null) throw new FileNotFoundException("No content provider: " + uri);
    try { return fd.createInputStream(); } catch (java.io.IOException e) { throw new FileNotFoundException("Unable to create stream: " + e.getMessage()); }
  }
  public final OutputStream openOutputStream(Uri uri) throws FileNotFoundException { return openOutputStream(uri, "w"); }
  public final OutputStream openOutputStream(Uri uri, String mode) throws FileNotFoundException {
    if (SCHEME_FILE.equals(uri.getScheme())) return new FileOutputStream(new File(uri.getPath()), mode.contains("a"));
    AssetFileDescriptor fd = openAssetFileDescriptor(uri, mode);
    if (fd == null) throw new FileNotFoundException("No content provider: " + uri);
    try { return fd.createOutputStream(); } catch (java.io.IOException e) { throw new FileNotFoundException(e.getMessage()); }
  }
  public final ParcelFileDescriptor openFileDescriptor(Uri uri, String mode) throws FileNotFoundException {
    if (SCHEME_FILE.equals(uri.getScheme())) return ParcelFileDescriptor.open(new File(uri.getPath()), ParcelFileDescriptor.parseMode(mode));
    ContentProvider p = provider(uri);
    if (p == null) throw new FileNotFoundException("No content provider: " + uri);
    return p.openFile(uri, mode, null);
  }
  public final ParcelFileDescriptor openFileDescriptor(Uri uri, String mode, android.os.CancellationSignal cs) throws FileNotFoundException {
    if (SCHEME_FILE.equals(uri.getScheme())) return openFileDescriptor(uri, mode);
    ContentProvider p = provider(uri);
    if (p == null) throw new FileNotFoundException("No content provider: " + uri);
    return p.openFile(uri, mode, cs);
  }
  public final AssetFileDescriptor openAssetFileDescriptor(Uri uri, String mode) throws FileNotFoundException {
    if (SCHEME_FILE.equals(uri.getScheme())) return new AssetFileDescriptor(ParcelFileDescriptor.open(new File(uri.getPath()), ParcelFileDescriptor.parseMode(mode)), 0, -1);
    ContentProvider p = provider(uri);
    if (p == null) throw new FileNotFoundException("No content provider: " + uri);
    return p.openAssetFile(uri, mode, null);
  }
  public final AssetFileDescriptor openAssetFileDescriptor(Uri uri, String mode, android.os.CancellationSignal cs) throws FileNotFoundException {
    if (SCHEME_FILE.equals(uri.getScheme())) return openAssetFileDescriptor(uri, mode);
    ContentProvider p = provider(uri);
    if (p == null) throw new FileNotFoundException("No content provider: " + uri);
    return p.openAssetFile(uri, mode, cs);
  }
  public final AssetFileDescriptor openTypedAssetFileDescriptor(Uri uri, String mimeType, Bundle opts) throws FileNotFoundException {
    return openTypedAssetFileDescriptor(uri, mimeType, opts, null);
  }
  public final AssetFileDescriptor openTypedAssetFileDescriptor(Uri uri, String mimeType, Bundle opts, android.os.CancellationSignal cs) throws FileNotFoundException {
    java.util.Objects.requireNonNull(uri, "uri");
    java.util.Objects.requireNonNull(mimeType, "mimeType");
    ContentProvider p = provider(uri);
    if (p == null) throw new FileNotFoundException("No content provider: " + uri);
    return p.openTypedAssetFile(uri, mimeType, opts, cs);
  }
  public final ParcelFileDescriptor openFile(Uri uri, String mode, android.os.CancellationSignal signal) throws FileNotFoundException {
    return openFileDescriptor(uri, mode, signal);
  }
  public final AssetFileDescriptor openAssetFile(Uri uri, String mode, android.os.CancellationSignal signal) throws FileNotFoundException {
    return openAssetFileDescriptor(uri, mode, signal);
  }
  public final AssetFileDescriptor openTypedAssetFile(Uri uri, String mimeTypeFilter, Bundle opts, android.os.CancellationSignal signal) throws FileNotFoundException {
    return openTypedAssetFileDescriptor(uri, mimeTypeFilter, opts, signal);
  }

  /** a thumbnail of the content: the provider's typed image/* stream at about the size, decoded (and rotated by its orientation) */
  public android.graphics.Bitmap loadThumbnail(Uri uri, android.util.Size size, android.os.CancellationSignal signal) throws java.io.IOException {
    return loadThumbnail(this, uri, size, signal, android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE);
  }
  /** @hide */
  public static android.graphics.Bitmap loadThumbnail(ContentResolver content, Uri uri, android.util.Size size, android.os.CancellationSignal signal,
      int allocator) throws java.io.IOException {
    java.util.Objects.requireNonNull(content);
    java.util.Objects.requireNonNull(uri);
    java.util.Objects.requireNonNull(size);
    final Bundle opts = new Bundle();
    opts.putParcelable(EXTRA_SIZE, new android.graphics.Point(size.getWidth(), size.getHeight()));
    final int[] orientation = {0};
    android.graphics.Bitmap bitmap = android.graphics.ImageDecoder.decodeBitmap(android.graphics.ImageDecoder.createSource(() -> {
      AssetFileDescriptor afd = content.openTypedAssetFile(uri, "image/*", opts, signal);
      Bundle extras = afd.getExtras();
      orientation[0] = extras != null ? extras.getInt(EXTRA_ORIENTATION, 0) : 0;
      return afd;
    }), (decoder, info, source) -> {
      decoder.setAllocator(allocator);
      if (signal != null) signal.throwIfCanceled();
      int widthSample = info.getSize().getWidth() / size.getWidth();
      int heightSample = info.getSize().getHeight() / size.getHeight();
      int sample = Math.max(widthSample, heightSample);
      if (sample > 1) decoder.setTargetSampleSize(sample);
    });
    if (orientation[0] != 0) {
      int width = bitmap.getWidth(), height = bitmap.getHeight();
      android.graphics.Matrix m = new android.graphics.Matrix();
      m.setRotate(orientation[0], width / 2, height / 2);
      bitmap = android.graphics.Bitmap.createBitmap(bitmap, 0, 0, width, height, m, false);
    }
    return bitmap;
  }

  /** @hide the SQL ORDER BY of a query's sort arguments */
  public static String createSqlSortClause(Bundle queryArgs) {
    String[] columns = queryArgs.getStringArray(QUERY_ARG_SORT_COLUMNS);
    if (columns == null || columns.length == 0) throw new IllegalArgumentException("Can't create sort clause without columns.");
    String query = android.text.TextUtils.join(", ", columns);
    int collation = queryArgs.getInt(QUERY_ARG_SORT_COLLATION, 3 /* Collator.IDENTICAL */);
    if (collation == 0 /* PRIMARY */ || collation == 1 /* SECONDARY */) query += " COLLATE NOCASE";
    int sortDir = queryArgs.getInt(QUERY_ARG_SORT_DIRECTION, Integer.MIN_VALUE);
    if (sortDir != Integer.MIN_VALUE) {
      switch (sortDir) {
        case QUERY_SORT_DIRECTION_ASCENDING: query += " ASC"; break;
        case QUERY_SORT_DIRECTION_DESCENDING: query += " DESC"; break;
        default: throw new IllegalArgumentException("Unsupported sort direction value. See ContentResolver documentation for details.");
      }
    }
    return query;
  }
  private int resourceId(Uri uri) throws FileNotFoundException {
    List<String> path = uri.getPathSegments();
    int len = path.size();
    if (len == 1) { try { return Integer.parseInt(path.get(0)); } catch (NumberFormatException e) { throw new FileNotFoundException("Single path segment is not a resource ID: " + uri); } }
    if (len == 2) {
      int id = mContext.getResources().getIdentifier(path.get(1), path.get(0), uri.getAuthority());
      if (id == 0) throw new FileNotFoundException("No resource found for: " + uri);
      return id;
    }
    throw new FileNotFoundException("More than two path segments: " + uri);
  }

  // ---------------------------------------------------------------- change notification
  public final void registerContentObserver(Uri uri, boolean notifyForDescendants, ContentObserver observer) {
    if (observer == null) throw new NullPointerException("observer");
    synchronized (observers) { observers.add(new Object[] {uri, notifyForDescendants, observer}); }
  }
  public final void unregisterContentObserver(ContentObserver observer) {
    synchronized (observers) { observers.removeIf(o -> o[2] == observer); }
  }
  public void notifyChange(Uri uri, ContentObserver observer) { notifyChange(uri, observer, true); }
  public void notifyChange(Uri uri, ContentObserver observer, boolean syncToNetwork) {
    if (syncToNetwork) a2w.Syncs.contentChanged(uri.getAuthority());   // an upload sync of the authority's adapters
    String target = uri.toString();
    ArrayList<ContentObserver> hit = new ArrayList<>();
    synchronized (observers) {
      for (Object[] o : observers) {
        String reg = o[0].toString();
        boolean descendants = (Boolean) o[1];
        // an observer of a URI hears about it, its ancestors' observers with notifyForDescendants, and it hears about its descendants
        if (target.equals(reg) || descendants && target.startsWith(reg.endsWith("/") ? reg : reg + "/") || reg.startsWith(target.endsWith("/") ? target : target + "/")) hit.add((ContentObserver) o[2]);
      }
    }
    for (ContentObserver o : hit) {
      boolean self = o == observer;
      if (self && !o.deliverSelfNotifications()) continue;
      o.dispatchChange(self, uri);
    }
  }
  public void notifyChange(Uri uri, ContentObserver observer, int flags) { notifyChange(uri, observer, true); }
  public void notifyChange(java.util.Collection<Uri> uris, ContentObserver observer, int flags) { for (Uri u : uris) notifyChange(u, observer, flags); }

  // ---------------------------------------------------------------- providers
  public final ContentProviderClient acquireContentProviderClient(Uri uri) { ContentProvider p = provider(uri); return p == null ? null : new ContentProviderClient(this, p); }
  public final ContentProviderClient acquireContentProviderClient(String name) { ContentProvider p = provider(name); return p == null ? null : new ContentProviderClient(this, p); }
  public final ContentProviderClient acquireUnstableContentProviderClient(Uri uri) { return acquireContentProviderClient(uri); }
  public final ContentProviderClient acquireUnstableContentProviderClient(String name) { return acquireContentProviderClient(name); }
  public void takePersistableUriPermission(Uri uri, int modeFlags) {}
  public void releasePersistableUriPermission(Uri uri, int modeFlags) {}
  public List<UriPermission> getPersistedUriPermissions() { return new ArrayList<>(); }
  /** the persisted grants this app made to other apps: none (there are no other apps) */
  public List<UriPermission> getOutgoingPersistedUriPermissions() { return new ArrayList<>(); }
  // ---- sync: the app's sync adapters, run by the runtime's sync manager (a2w.Syncs)
  /** @hide */ public static final String SYNC_EXTRAS_DISALLOW_METERED = "allow_metered";
  public static void requestSync(Account account, String authority, Bundle extras) {
    if (extras == null) throw new IllegalArgumentException("Must call requestSync with a non-null extras bundle.");
    requestSync(new SyncRequest.Builder().setSyncAdapter(account, authority).setExtras(extras).syncOnce().build());
  }
  public static void requestSync(SyncRequest request) {
    if (request == null) throw new IllegalArgumentException("request cannot be null");
    Bundle extras = request.getBundle();
    if (request.isPeriodic()) a2w.Syncs.addPeriodicSync(request.getAccount(), request.getProvider(), extras, request.getSyncRunTime());
    else a2w.Syncs.requestSync(request.getAccount(), request.getProvider(), extras);
  }
  @Deprecated
  public void startSync(Uri uri, Bundle extras) {
    Account account = null;
    if (extras != null) {
      String accountName = extras.getString(SYNC_EXTRAS_ACCOUNT);
      if (!android.text.TextUtils.isEmpty(accountName)) account = new Account(accountName, "com.google");   // AOSP's legacy default
      extras.remove(SYNC_EXTRAS_ACCOUNT);
    }
    requestSync(account, uri != null ? uri.getAuthority() : null, extras);
  }
  public static void cancelSync(Account account, String authority) { a2w.Syncs.cancelSync(account, authority); }
  public static void cancelSync(SyncRequest request) {
    if (request == null) throw new IllegalArgumentException("request cannot be null");
    if (request.isPeriodic()) a2w.Syncs.removePeriodicSync(request.getAccount(), request.getProvider(), request.getBundle());
    a2w.Syncs.cancelSync(request.getAccount(), request.getProvider());
  }
  @Deprecated
  public void cancelSync(Uri uri) { cancelSync(null, uri != null ? uri.getAuthority() : null); }
  public static boolean getSyncAutomatically(Account account, String authority) { return a2w.Syncs.getSyncAutomatically(account, authority); }
  public static void setSyncAutomatically(Account account, String authority, boolean sync) { a2w.Syncs.setSyncAutomatically(account, authority, sync); }
  public static void addPeriodicSync(Account account, String authority, Bundle extras, long pollFrequency) {
    validateSyncExtrasBundle(extras);
    if (invalidPeriodicExtras(extras)) throw new IllegalArgumentException("illegal extras were set");
    if (account == null) throw new IllegalArgumentException("account must not be null");
    if (authority == null) throw new IllegalArgumentException("authority must not be null");
    a2w.Syncs.addPeriodicSync(account, authority, extras, pollFrequency);
  }
  public static void removePeriodicSync(Account account, String authority, Bundle extras) {
    validateSyncExtrasBundle(extras);
    if (account == null) throw new IllegalArgumentException("account must not be null");
    if (authority == null) throw new IllegalArgumentException("authority must not be null");
    a2w.Syncs.removePeriodicSync(account, authority, extras);
  }
  public static List<PeriodicSync> getPeriodicSyncs(Account account, String authority) {
    if (account == null) throw new IllegalArgumentException("account must not be null");
    if (authority == null) throw new IllegalArgumentException("authority must not be null");
    return a2w.Syncs.getPeriodicSyncs(account, authority);
  }
  public static int getIsSyncable(Account account, String authority) { return a2w.Syncs.getIsSyncable(account, authority); }
  public static void setIsSyncable(Account account, String authority, int syncable) { a2w.Syncs.setIsSyncable(account, authority, syncable); }
  public static boolean getMasterSyncAutomatically() { return a2w.Syncs.getMasterSyncAutomatically(); }
  public static void setMasterSyncAutomatically(boolean sync) { a2w.Syncs.setMasterSyncAutomatically(sync); }
  public static boolean isSyncActive(Account account, String authority) {
    if (account == null) throw new IllegalArgumentException("account must not be null");
    if (authority == null) throw new IllegalArgumentException("authority must not be null");
    return a2w.Syncs.isSyncActive(account, authority);
  }
  public static boolean isSyncPending(Account account, String authority) { return a2w.Syncs.isSyncPending(account, authority); }
  @Deprecated
  public static SyncInfo getCurrentSync() {
    List<SyncInfo> l = getCurrentSyncs();
    return l.isEmpty() ? null : l.get(0);
  }
  public static List<SyncInfo> getCurrentSyncs() { return a2w.Syncs.getCurrentSyncs(); }
  public static SyncAdapterType[] getSyncAdapterTypes() { return a2w.Syncs.getSyncAdapterTypes(); }
  public static Object addStatusChangeListener(int mask, SyncStatusObserver callback) { return a2w.Syncs.addStatusChangeListener(mask, callback); }
  public static void removeStatusChangeListener(Object handle) { a2w.Syncs.removeStatusChangeListener(handle); }
  /** extras a sync request may carry: primitive values, strings and accounts */
  public static void validateSyncExtrasBundle(Bundle extras) {
    try {
      for (String key : extras.keySet()) {
        Object value = extras.get(key);
        if (value == null || value instanceof Long || value instanceof Integer || value instanceof Boolean || value instanceof Float
            || value instanceof Double || value instanceof String || value instanceof Account) continue;
        throw new IllegalArgumentException("unexpected value type: " + value.getClass().getName());
      }
    } catch (IllegalArgumentException e) {
      throw e;
    } catch (RuntimeException exc) {
      throw new IllegalArgumentException("error unparceling Bundle", exc);
    }
  }
  /** @hide */
  public static boolean invalidPeriodicExtras(Bundle extras) {
    return extras.getBoolean(SYNC_EXTRAS_MANUAL, false) || extras.getBoolean(SYNC_EXTRAS_DO_NOT_RETRY, false)
        || extras.getBoolean(SYNC_EXTRAS_IGNORE_BACKOFF, false) || extras.getBoolean(SYNC_EXTRAS_IGNORE_SETTINGS, false)
        || extras.getBoolean(SYNC_EXTRAS_INITIALIZE, false) || extras.getBoolean(SYNC_EXTRAS_FORCE, false)
        || extras.getBoolean(SYNC_EXTRAS_EXPEDITED, false);
  }
  /** @hide */
  public static boolean hasInvalidScheduleAsEjExtras(Bundle extras) {
    return extras.getBoolean(SYNC_EXTRAS_SCHEDULE_AS_EXPEDITED_JOB) && extras.getBoolean(SYNC_EXTRAS_EXPEDITED);
  }
}
