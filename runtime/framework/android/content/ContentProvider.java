package android.content;

import android.content.pm.ProviderInfo;
import android.content.res.AssetFileDescriptor;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import java.io.File;
import java.io.FileNotFoundException;
import java.util.ArrayList;

/** A content provider of this app (manifest <provider>), called directly by the ContentResolver. */
public abstract class ContentProvider implements ComponentCallbacks2 {
  private Context mContext;
  private String mReadPermission, mWritePermission;
  private String[] mAuthorities;
  private boolean mExported;
  public ContentProvider() {}
  /** (hidden) a uid's permission to the uri granted by the provider itself: none, unless it says so */
  public int checkUriPermission(android.net.Uri uri, int uid, int modeFlags) { return android.content.pm.PackageManager.PERMISSION_DENIED; }
  /** (hidden) a provider with its context and permissions, not attached (MockContentProvider) */
  public ContentProvider(Context context, String readPermission, String writePermission, android.content.pm.PathPermission[] pathPermissions) {
    mContext = context;
    mReadPermission = readPermission;
    mWritePermission = writePermission;
    mPathPermissions = pathPermissions;
  }
  public final Context getContext() { return mContext; }
  public final Context requireContext() { if (mContext == null) throw new IllegalStateException("Cannot find context from the provider."); return mContext; }
  public final String getCallingPackage() { return mContext == null ? null : mContext.getPackageName(); }
  public final String getCallingAttributionTag() { return null; }
  protected final void setAuthorities(String authorities) { mAuthorities = authorities == null ? null : authorities.split(";"); }
  protected final void setReadPermission(String permission) { mReadPermission = permission; }
  public final String getReadPermission() { return mReadPermission; }
  protected final void setWritePermission(String permission) { mWritePermission = permission; }
  public final String getWritePermission() { return mWritePermission; }
  private android.content.pm.PathPermission[] mPathPermissions;
  protected final void setPathPermissions(android.content.pm.PathPermission[] permissions) { mPathPermissions = permissions; }
  public final android.content.pm.PathPermission[] getPathPermissions() { return mPathPermissions; }
  /** the calling package without the check that it is the caller's (the app calls itself) */
  public final String getCallingPackageUnchecked() { return getCallingPackage(); }
  /** the calling package changed during a call (it doesn't: the app calls itself) */
  public void onCallingPackageChanged() { }
  /** the identity of the provider's own process while it calls out */
  public final CallingIdentity clearCallingIdentity() { return new CallingIdentity(android.os.Binder.clearCallingIdentity(), getCallingPackage()); }
  public final void restoreCallingIdentity(CallingIdentity identity) { android.os.Binder.restoreCallingIdentity(identity.binderToken); }
  public static final class CallingIdentity {
    final long binderToken;
    final String callingPackage;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public CallingIdentity(a2w.Hidden hidden) { this(0, null); }
    CallingIdentity(long binderToken, String callingPackage) { this.binderToken = binderToken; this.callingPackage = callingPackage; }
  }
  /** a pipe whose write end the writer fills on a background thread; the read end is returned */
  public <T> android.os.ParcelFileDescriptor openPipeHelper(Uri uri, String mimeType, Bundle opts, T args, PipeDataWriter<T> func) throws java.io.FileNotFoundException {
    try {
      final android.os.ParcelFileDescriptor[] fds = android.os.ParcelFileDescriptor.createPipe();
      new Thread(() -> {
        func.writeDataToPipe(fds[1], uri, mimeType, opts, args);
        try { fds[1].close(); } catch (java.io.IOException e) { android.util.Log.w("ContentProvider", "Failure closing pipe", e); }
      }, "ContentProvider pipe").start();
      return fds[0];
    } catch (java.io.IOException e) {
      throw new java.io.FileNotFoundException("failure making pipe");
    }
  }
  public interface PipeDataWriter<T> {
    void writeDataToPipe(android.os.ParcelFileDescriptor output, Uri uri, String mimeType, Bundle opts, T args);
  }
  public abstract boolean onCreate();
  public void onConfigurationChanged(android.content.res.Configuration newConfig) {}
  public void onLowMemory() {}
  public void onTrimMemory(int level) {}
  public abstract Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder);
  public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder, android.os.CancellationSignal cancellationSignal) { return query(uri, projection, selection, selectionArgs, sortOrder); }
  public Cursor query(Uri uri, String[] projection, Bundle queryArgs, android.os.CancellationSignal cancellationSignal) {
    if (queryArgs == null) queryArgs = Bundle.EMPTY;
    String sortOrder = queryArgs.getString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER);
    // no SQL sort order: one built from the QUERY_ARG_SORT_* arguments
    if (sortOrder == null && queryArgs.containsKey(ContentResolver.QUERY_ARG_SORT_COLUMNS)) sortOrder = ContentResolver.createSqlSortClause(queryArgs);
    return query(uri, projection, queryArgs.getString(ContentResolver.QUERY_ARG_SQL_SELECTION), queryArgs.getStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS), sortOrder, cancellationSignal);
  }
  public abstract String getType(Uri uri);
  public Uri canonicalize(Uri url) { return null; }
  public Uri uncanonicalize(Uri url) { return url; }
  public boolean refresh(Uri uri, Bundle args, android.os.CancellationSignal cancellationSignal) { return false; }
  public abstract Uri insert(Uri uri, ContentValues values);
  public Uri insert(Uri uri, ContentValues values, Bundle extras) { return insert(uri, values); }
  public int bulkInsert(Uri uri, ContentValues[] values) {
    int numValues = values.length;
    for (int i = 0; i < numValues; i++) insert(uri, values[i]);
    return numValues;
  }
  public abstract int delete(Uri uri, String selection, String[] selectionArgs);
  public int delete(Uri uri, Bundle extras) { extras = extras == null ? Bundle.EMPTY : extras; return delete(uri, extras.getString(ContentResolver.QUERY_ARG_SQL_SELECTION), extras.getStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS)); }
  public abstract int update(Uri uri, ContentValues values, String selection, String[] selectionArgs);
  public int update(Uri uri, ContentValues values, Bundle extras) { extras = extras == null ? Bundle.EMPTY : extras; return update(uri, values, extras.getString(ContentResolver.QUERY_ARG_SQL_SELECTION), extras.getStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS)); }
  public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException { throw new FileNotFoundException("No files supported by provider at " + uri); }
  public ParcelFileDescriptor openFile(Uri uri, String mode, android.os.CancellationSignal signal) throws FileNotFoundException { return openFile(uri, mode); }
  public AssetFileDescriptor openAssetFile(Uri uri, String mode) throws FileNotFoundException {
    ParcelFileDescriptor fd = openFile(uri, mode);
    return fd != null ? new AssetFileDescriptor(fd, 0, -1) : null;
  }
  public AssetFileDescriptor openAssetFile(Uri uri, String mode, android.os.CancellationSignal signal) throws FileNotFoundException { return openAssetFile(uri, mode); }
  protected final ParcelFileDescriptor openFileHelper(Uri uri, String mode) throws FileNotFoundException {
    Cursor c = query(uri, new String[] {"_data"}, null, null, null);
    int count = (c != null) ? c.getCount() : 0;
    if (count != 1) {
      if (c != null) c.close();
      if (count == 0) throw new FileNotFoundException("No entry for " + uri);
      throw new FileNotFoundException("Multiple items at " + uri);
    }
    c.moveToFirst();
    int i = c.getColumnIndex("_data");
    String path = (i >= 0 ? c.getString(i) : null);
    c.close();
    if (path == null) throw new FileNotFoundException("Column _data not found.");
    return ParcelFileDescriptor.open(new File(path), ParcelFileDescriptor.parseMode(mode));
  }
  public String[] getStreamTypes(Uri uri, String mimeTypeFilter) { return null; }
  public AssetFileDescriptor openTypedAssetFile(Uri uri, String mimeTypeFilter, Bundle opts) throws FileNotFoundException {
    if ("*/*".equals(mimeTypeFilter)) return openAssetFile(uri, "r");   // anything: the untyped open is good enough
    String baseType = getType(uri);
    if (baseType != null && ClipDescription.compareMimeTypes(baseType, mimeTypeFilter)) return openAssetFile(uri, "r");
    throw new FileNotFoundException("Can't open " + uri + " as type " + mimeTypeFilter);
  }
  public AssetFileDescriptor openTypedAssetFile(Uri uri, String mimeTypeFilter, Bundle opts, android.os.CancellationSignal signal) throws FileNotFoundException {
    return openTypedAssetFile(uri, mimeTypeFilter, opts);
  }
  /** an unrestricted getType that reveals nothing sensitive (by default getType's answer) */
  public String getTypeAnonymous(Uri uri) { return getType(uri); }
  /** the app itself calls its providers: its own attribution */
  public final AttributionSource getCallingAttributionSource() {
    return new AttributionSource.Builder(android.os.Process.myUid()).setPid(android.os.Process.myPid())
        .setPackageName(mContext == null ? null : mContext.getPackageName()).build();
  }
  /** @hide */
  public void attachInfoForTesting(Context context, ProviderInfo info) { attachInfo(context, info); }
  /** @hide the caller is the app, which holds its own provider's permissions */
  protected int enforceReadPermissionInner(Uri uri, AttributionSource attributionSource) throws SecurityException { return 0; }
  /** @hide */
  protected int enforceWritePermissionInner(Uri uri, AttributionSource attributionSource) throws SecurityException { return 0; }
  /** @hide ContentProvider.validateIncomingUri: the uri is for this provider's authorities; empty path segments go */
  public Uri validateIncomingUri(Uri uri) throws SecurityException {
    String auth = getAuthorityWithoutUserId(uri.getAuthority());
    boolean ours = false;
    if (mAuthorities != null) for (String a : mAuthorities) if (a.equals(auth)) ours = true;
    if (!ours) {
      throw new SecurityException("The authority of the uri " + uri + " does not match the one of the contentProvider: "
          + java.util.Arrays.toString(mAuthorities));
    }
    String encodedPath = uri.getEncodedPath();
    if (encodedPath != null && encodedPath.indexOf("//") != -1) {
      Uri normalized = uri.buildUpon().encodedPath(encodedPath.replaceAll("//+", "/")).build();
      android.util.Log.w("ContentProvider", "Normalized " + uri + " to " + normalized + " to avoid possible security issues");
      return normalized;
    }
    return uri;
  }
  /** @hide */
  /** @hide */
  public static int getUserIdFromUri(Uri uri, int defaultUserId) {
    return uri == null ? defaultUserId : getUserIdFromAuthority(uri.getAuthority(), defaultUserId);
  }
  /** @hide */
  public static int getUserIdFromUri(Uri uri) { return getUserIdFromUri(uri, android.os.UserHandle.USER_CURRENT); }
  /** @hide */
  public static int getUserIdFromAuthority(String auth) { return getUserIdFromAuthority(auth, android.os.UserHandle.USER_CURRENT); }
  /** @hide */
  public static int getUserIdFromAuthority(String auth, int defaultUserId) {
    if (auth == null) return defaultUserId;
    int end = auth.lastIndexOf('@');
    if (end == -1) return defaultUserId;
    try { return Integer.parseInt(auth.substring(0, end)); } catch (NumberFormatException e) { return -10000; /* UserHandle.USER_NULL */ }
  }
  /** @hide */
  public static String getAuthorityWithoutUserId(String auth) {
    if (auth == null) return null;
    return auth.substring(auth.lastIndexOf('@') + 1);
  }
  /** @hide */
  public static boolean uriHasUserId(Uri uri) {
    if (uri == null) return false;
    return !android.text.TextUtils.isEmpty(uri.getUserInfo());
  }
  /** @hide */
  public static Uri getUriWithoutUserId(Uri uri) {
    if (uri == null) return null;
    Uri.Builder builder = uri.buildUpon();
    builder.authority(getAuthorityWithoutUserId(uri.getAuthority()));
    return builder.build();
  }
  /** @hide a content uri for a user: its authority prefixed with the user id */
  public static Uri createContentUriForUser(Uri contentUri, android.os.UserHandle userHandle) {
    if (!ContentResolver.SCHEME_CONTENT.equals(contentUri.getScheme())) {
      throw new IllegalArgumentException(String.format("Given URI [%s] is not a content URI: ", contentUri));
    }
    int userId = userHandle.getIdentifier();
    if (uriHasUserId(contentUri)) {
      if (String.valueOf(userId).equals(contentUri.getUserInfo())) return contentUri;
      throw new IllegalArgumentException(String.format("Given URI [%s] already has a user ID, different from given user handle [%s]", contentUri, userId));
    }
    Uri.Builder builder = contentUri.buildUpon();
    builder.encodedAuthority("" + userHandle.getIdentifier() + "@" + contentUri.getEncodedAuthority());
    return builder.build();
  }
  /** @hide */
  public static Uri maybeAddUserId(Uri uri, int userId) {
    if (uri == null) return null;
    if (userId != -2 /* UserHandle.USER_CURRENT */ && ContentResolver.SCHEME_CONTENT.equals(uri.getScheme()) && !uriHasUserId(uri)) {
      Uri.Builder builder = uri.buildUpon();
      builder.encodedAuthority("" + userId + "@" + uri.getEncodedAuthority());
      return builder.build();
    }
    return uri;
  }
  public ContentProviderResult[] applyBatch(ArrayList<ContentProviderOperation> operations) throws OperationApplicationException {
    final int numOperations = operations.size();
    final ContentProviderResult[] results = new ContentProviderResult[numOperations];
    for (int i = 0; i < numOperations; i++) results[i] = operations.get(i).apply(this, results, i);
    return results;
  }
  public ContentProviderResult[] applyBatch(String authority, ArrayList<ContentProviderOperation> operations) throws OperationApplicationException { return applyBatch(operations); }
  public Bundle call(String method, String arg, Bundle extras) { return null; }
  public Bundle call(String authority, String method, String arg, Bundle extras) { return call(method, arg, extras); }
  public void shutdown() {}
  public void dump(a2w.jdk.FileDescriptor fd, java.io.PrintWriter writer, String[] args) {}
  public final boolean isTemporary() { return false; }
  public void attachInfo(Context context, ProviderInfo info) {
    if (mContext == null) {
      mContext = context;
      if (info != null) {
        setReadPermission(info.readPermission);
        setWritePermission(info.writePermission);
        setAuthorities(info.authority);
        mExported = info.exported;
      }
      ContentProvider.this.onCreate();
    }
  }
  public final String[] authorities() { return mAuthorities; }
  public final boolean isExported() { return mExported; }
}
