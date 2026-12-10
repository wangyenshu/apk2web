package android.content;

import android.content.res.AssetFileDescriptor;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import java.io.FileNotFoundException;
import java.util.ArrayList;
import java.util.Objects;

/**
 * A client of one of the app's providers: the calls go to the provider as ContentProvider.Transport makes them (a query
 * in its Bundle form, opens with their cancellation signal), checked for null arguments as AOSP's client checks them.
 */
public class ContentProviderClient implements AutoCloseable {
  private final ContentResolver mContentResolver;
  private final ContentProvider mProvider;
  private boolean mClosed;

  ContentProviderClient(ContentResolver r, ContentProvider p) {
    mContentResolver = r;
    mProvider = p;
  }

  // ---- queries
  public Cursor query(Uri url, String[] projection, String selection, String[] selectionArgs, String sortOrder) throws android.os.RemoteException {
    return query(url, projection, selection, selectionArgs, sortOrder, null);
  }
  public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder, CancellationSignal signal) throws android.os.RemoteException {
    return query(uri, projection, ContentResolver.createSqlQueryBundle(selection, selectionArgs, sortOrder), signal);
  }
  public Cursor query(Uri uri, String[] projection, Bundle queryArgs, CancellationSignal cancellationSignal) throws android.os.RemoteException {
    Objects.requireNonNull(uri, "url");
    if (cancellationSignal != null) cancellationSignal.throwIfCanceled();
    return mProvider.query(uri, projection, queryArgs, cancellationSignal);
  }
  public String getType(Uri url) throws android.os.RemoteException {
    Objects.requireNonNull(url, "url");
    return mProvider.getType(url);
  }
  public String[] getStreamTypes(Uri url, String mimeTypeFilter) throws android.os.RemoteException {
    Objects.requireNonNull(url, "url");
    Objects.requireNonNull(mimeTypeFilter, "mimeTypeFilter");
    return mProvider.getStreamTypes(url, mimeTypeFilter);
  }
  public final Uri canonicalize(Uri url) throws android.os.RemoteException {
    Objects.requireNonNull(url, "url");
    return mProvider.canonicalize(url);
  }
  public final Uri uncanonicalize(Uri url) throws android.os.RemoteException {
    Objects.requireNonNull(url, "url");
    return mProvider.uncanonicalize(url);
  }
  public boolean refresh(Uri url, Bundle extras, CancellationSignal cancellationSignal) throws android.os.RemoteException {
    Objects.requireNonNull(url, "url");
    return mProvider.refresh(url, extras, cancellationSignal);
  }

  // ---- changes
  public Uri insert(Uri url, ContentValues initialValues) throws android.os.RemoteException { return insert(url, initialValues, null); }
  public Uri insert(Uri uri, ContentValues values, Bundle extras) throws android.os.RemoteException {
    Objects.requireNonNull(uri, "url");
    return mProvider.insert(uri, values, extras);
  }
  public int bulkInsert(Uri url, ContentValues[] initialValues) throws android.os.RemoteException {
    Objects.requireNonNull(url, "url");
    Objects.requireNonNull(initialValues, "initialValues");
    return mProvider.bulkInsert(url, initialValues);
  }
  public int delete(Uri url, String selection, String[] selectionArgs) throws android.os.RemoteException {
    return delete(url, ContentResolver.createSqlQueryBundle(selection, selectionArgs, null));
  }
  public int delete(Uri url, Bundle extras) throws android.os.RemoteException {
    Objects.requireNonNull(url, "url");
    return mProvider.delete(url, extras);
  }
  public int update(Uri url, ContentValues values, String selection, String[] selectionArgs) throws android.os.RemoteException {
    return update(url, values, ContentResolver.createSqlQueryBundle(selection, selectionArgs, null));
  }
  public int update(Uri uri, ContentValues values, Bundle extras) throws android.os.RemoteException {
    Objects.requireNonNull(uri, "url");
    return mProvider.update(uri, values, extras);
  }

  // ---- files
  public ParcelFileDescriptor openFile(Uri url, String mode) throws android.os.RemoteException, FileNotFoundException { return openFile(url, mode, null); }
  public ParcelFileDescriptor openFile(Uri url, String mode, CancellationSignal signal) throws android.os.RemoteException, FileNotFoundException {
    Objects.requireNonNull(url, "url");
    Objects.requireNonNull(mode, "mode");
    return mProvider.openFile(url, mode, signal);
  }
  public AssetFileDescriptor openAssetFile(Uri url, String mode) throws android.os.RemoteException, FileNotFoundException { return openAssetFile(url, mode, null); }
  public AssetFileDescriptor openAssetFile(Uri url, String mode, CancellationSignal signal) throws android.os.RemoteException, FileNotFoundException {
    Objects.requireNonNull(url, "url");
    Objects.requireNonNull(mode, "mode");
    return mProvider.openAssetFile(url, mode, signal);
  }
  public final AssetFileDescriptor openTypedAssetFileDescriptor(Uri uri, String mimeType, Bundle opts) throws android.os.RemoteException, FileNotFoundException {
    return openTypedAssetFileDescriptor(uri, mimeType, opts, null);
  }
  public final AssetFileDescriptor openTypedAssetFileDescriptor(Uri uri, String mimeType, Bundle opts, CancellationSignal signal)
      throws FileNotFoundException {
    return openTypedAssetFile(uri, mimeType, opts, signal);
  }
  public final AssetFileDescriptor openTypedAssetFile(Uri uri, String mimeTypeFilter, Bundle opts, CancellationSignal signal)
      throws FileNotFoundException {
    Objects.requireNonNull(uri, "uri");
    Objects.requireNonNull(mimeTypeFilter, "mimeTypeFilter");
    return mProvider.openTypedAssetFile(uri, mimeTypeFilter, opts, signal);
  }

  // ---- batches and calls
  public ContentProviderResult[] applyBatch(ArrayList<ContentProviderOperation> operations) throws android.os.RemoteException, OperationApplicationException {
    return applyBatch(mProvider.authorities() != null && mProvider.authorities().length > 0 ? mProvider.authorities()[0] : "", operations);
  }
  public ContentProviderResult[] applyBatch(String authority, ArrayList<ContentProviderOperation> operations) throws android.os.RemoteException, OperationApplicationException {
    Objects.requireNonNull(operations, "operations");
    return mProvider.applyBatch(authority, operations);
  }
  public Bundle call(String method, String arg, Bundle extras) throws android.os.RemoteException {
    return call(mProvider.authorities() != null && mProvider.authorities().length > 0 ? mProvider.authorities()[0] : "", method, arg, extras);
  }
  public Bundle call(String authority, String method, String arg, Bundle extras) throws android.os.RemoteException {
    Objects.requireNonNull(authority, "authority");
    Objects.requireNonNull(method, "method");
    return mProvider.call(authority, method, arg, extras);
  }

  public ContentProvider getLocalContentProvider() { return mProvider; }

  /** @hide the resolver the client came from */
  public ContentResolver getContentResolver() { return mContentResolver; }

  @Override public void close() { mClosed = true; }

  @Deprecated public boolean release() {
    boolean was = !mClosed;
    close();
    return was;
  }

  /** @hide */
  public static void closeQuietly(ContentProviderClient client) {
    if (client != null) {
      try { client.close(); } catch (Exception ignored) { }
    }
  }

  /** @hide */
  public static void releaseQuietly(ContentProviderClient client) { closeQuietly(client); }

  /** @hide the provider runs in the app's process: it is never "not responding" */
  public void setDetectNotResponding(long timeoutMillis) { }
}
