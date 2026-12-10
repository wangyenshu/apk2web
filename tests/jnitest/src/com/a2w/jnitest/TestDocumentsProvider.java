package com.a2w.jnitest;

import android.database.Cursor;
import android.database.MatrixCursor;
import android.graphics.Point;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.provider.DocumentsContract.Document;
import android.provider.DocumentsContract.Root;
import android.provider.DocumentsProvider;
import android.content.res.AssetFileDescriptor;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;

/** A documents provider over a folder of the app's files ("dir" and its files), for DocsChecks. */
public class TestDocumentsProvider extends DocumentsProvider {
  static final String AUTHORITY = "com.a2w.jnitest.documents";
  private static final String[] ROOT_COLUMNS = {Root.COLUMN_ROOT_ID, Root.COLUMN_FLAGS, Root.COLUMN_TITLE, Root.COLUMN_DOCUMENT_ID};
  private static final String[] DOC_COLUMNS = {Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE,
      Document.COLUMN_FLAGS, Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED};

  private File base() {
    File f = new File(getContext().getFilesDir(), "docs");
    f.mkdirs();
    new File(f, "dir").mkdirs();
    return f;
  }

  private File file(String docId) throws FileNotFoundException {
    if (docId.contains("..")) throw new FileNotFoundException(docId);
    File f = new File(base(), docId);
    if (!f.exists()) throw new FileNotFoundException("Missing document " + docId);
    return f;
  }

  @Override public boolean onCreate() { return true; }

  @Override public Cursor queryRoots(String[] projection) {
    MatrixCursor c = new MatrixCursor(projection != null ? projection : ROOT_COLUMNS);
    c.newRow().add(Root.COLUMN_ROOT_ID, "root").add(Root.COLUMN_FLAGS, Root.FLAG_SUPPORTS_CREATE | Root.FLAG_SUPPORTS_IS_CHILD)
        .add(Root.COLUMN_TITLE, "Test documents").add(Root.COLUMN_DOCUMENT_ID, "dir");
    return c;
  }

  private void row(MatrixCursor c, String docId, File f) {
    boolean dir = f.isDirectory();
    String name = f.getName();
    String mime = dir ? Document.MIME_TYPE_DIR : name.endsWith(".png") ? "image/png" : "text/plain";
    int flags = dir ? Document.FLAG_DIR_SUPPORTS_CREATE : Document.FLAG_SUPPORTS_WRITE | Document.FLAG_SUPPORTS_DELETE | Document.FLAG_SUPPORTS_RENAME
        | (name.endsWith(".png") ? Document.FLAG_SUPPORTS_THUMBNAIL : 0);
    c.newRow().add(Document.COLUMN_DOCUMENT_ID, docId).add(Document.COLUMN_DISPLAY_NAME, name).add(Document.COLUMN_MIME_TYPE, mime)
        .add(Document.COLUMN_FLAGS, flags).add(Document.COLUMN_SIZE, dir ? null : f.length()).add(Document.COLUMN_LAST_MODIFIED, f.lastModified());
  }

  @Override public Cursor queryDocument(String documentId, String[] projection) throws FileNotFoundException {
    MatrixCursor c = new MatrixCursor(projection != null ? projection : DOC_COLUMNS);
    row(c, documentId, file(documentId));
    return c;
  }

  @Override public Cursor queryChildDocuments(String parentDocumentId, String[] projection, String sortOrder) throws FileNotFoundException {
    MatrixCursor c = new MatrixCursor(projection != null ? projection : DOC_COLUMNS);
    String[] names = file(parentDocumentId).list();
    if (names != null) {
      java.util.Arrays.sort(names);
      for (String n : names) row(c, parentDocumentId + "/" + n, new File(file(parentDocumentId), n));
    }
    return c;
  }

  @Override public ParcelFileDescriptor openDocument(String documentId, String mode, CancellationSignal signal) throws FileNotFoundException {
    return ParcelFileDescriptor.open(file(documentId), ParcelFileDescriptor.parseMode(mode));
  }

  @Override public AssetFileDescriptor openDocumentThumbnail(String documentId, Point sizeHint, CancellationSignal signal) throws FileNotFoundException {
    return new AssetFileDescriptor(ParcelFileDescriptor.open(file(documentId), ParcelFileDescriptor.MODE_READ_ONLY), 0, AssetFileDescriptor.UNKNOWN_LENGTH);
  }

  @Override public String createDocument(String parentDocumentId, String mimeType, String displayName) throws FileNotFoundException {
    File f = new File(file(parentDocumentId), displayName);
    try {
      if (Document.MIME_TYPE_DIR.equals(mimeType)) f.mkdirs(); else new FileOutputStream(f).close();
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
    return parentDocumentId + "/" + displayName;
  }

  @Override public String renameDocument(String documentId, String displayName) throws FileNotFoundException {
    File f = file(documentId);
    File to = new File(f.getParentFile(), displayName);
    if (!f.renameTo(to)) throw new IllegalStateException("rename failed");
    return documentId.substring(0, documentId.lastIndexOf('/') + 1) + displayName;
  }

  @Override public void deleteDocument(String documentId) throws FileNotFoundException {
    if (!file(documentId).delete()) throw new IllegalStateException("delete failed");
  }

  @Override public boolean isChildDocument(String parentDocumentId, String documentId) {
    return documentId.startsWith(parentDocumentId + "/");
  }
}
