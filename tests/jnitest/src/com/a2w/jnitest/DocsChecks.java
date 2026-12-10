package com.a2w.jnitest;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import java.io.InputStream;
import java.io.OutputStream;

/** DocumentsContract against the app's DocumentsProvider (TestDocumentsProvider). */
final class DocsChecks {
  private DocsChecks() {}

  private static String names(Cursor c) {
    StringBuilder b = new StringBuilder();
    if (c == null) return "null";
    int i = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME);
    while (c.moveToNext()) b.append(c.getString(i)).append(',');
    c.close();
    return b.toString();
  }

  static void run(final MainActivity t) {
    try {
      final String AUTH = TestDocumentsProvider.AUTHORITY;
      ContentResolver cr = t.getContentResolver();
      StringBuilder b = new StringBuilder();
      // uris
      Uri dir = DocumentsContract.buildDocumentUri(AUTH, "dir");
      Uri tree = DocumentsContract.buildTreeDocumentUri(AUTH, "dir");
      Uri treeChildren = DocumentsContract.buildChildDocumentsUriUsingTree(tree, "dir");
      boolean uris = "dir".equals(DocumentsContract.getDocumentId(dir)) && DocumentsContract.isDocumentUri(t, dir)
          && DocumentsContract.isTreeUri(tree) && "dir".equals(DocumentsContract.getTreeDocumentId(tree))
          && "root".equals(DocumentsContract.getRootId(DocumentsContract.buildRootUri(AUTH, "root")))
          && treeChildren.toString().equals("content://" + AUTH + "/tree/dir/document/dir/children");
      b.append(uris ? "uris " : "uris? " + dir + ' ' + tree + ' ' + treeChildren + ' ');
      // roots and listing
      Cursor roots = cr.query(DocumentsContract.buildRootsUri(AUTH), null, null, null, null);
      boolean rootOk = roots != null && roots.moveToFirst()
          && "dir".equals(roots.getString(roots.getColumnIndex(DocumentsContract.Root.COLUMN_DOCUMENT_ID)));
      if (roots != null) roots.close();
      Uri children = DocumentsContract.buildChildDocumentsUri(AUTH, "dir");
      for (String n : new String[] {"a.txt", "c.txt", "b.txt", "pic.png"}) {
        Uri u = DocumentsContract.buildDocumentUri(AUTH, "dir/" + n);
        try { DocumentsContract.deleteDocument(cr, u); } catch (Exception e) { /* not there */ }
      }
      String before = names(cr.query(children, null, null, null, null));
      // create, write, read, rename, delete
      Uri a = DocumentsContract.createDocument(cr, dir, "text/plain", "a.txt");
      OutputStream out = cr.openOutputStream(a);
      out.write("hello".getBytes("UTF-8"));
      out.close();
      InputStream in = cr.openInputStream(a);
      byte[] buf = new byte[16];
      int n = in.read(buf);
      in.close();
      String read = new String(buf, 0, Math.max(0, n), "UTF-8");
      Uri c = DocumentsContract.renameDocument(cr, a, "c.txt");
      boolean child = DocumentsContract.isChildDocument(cr, dir, c);
      Uri bdoc = DocumentsContract.createDocument(cr, dir, "text/plain", "b.txt");
      String listed = names(cr.query(children, null, null, null, null));
      boolean deleted = DocumentsContract.deleteDocument(cr, bdoc);
      String after = names(cr.query(children, null, null, null, null));
      String type = cr.getType(c);
      boolean docs = rootOk && before.isEmpty() && "hello".equals(read) && c != null && c.toString().endsWith("/document/dir%2Fc.txt")
          && child && listed.equals("b.txt,c.txt,") && deleted && after.equals("c.txt,") && "text/plain".equals(type);
      b.append(docs ? "documents " : "documents? " + rootOk + " [" + before + "] " + read + ' ' + c + ' ' + child + " [" + listed + "] "
          + deleted + " [" + after + "] " + type + ' ');
      // a thumbnail through the provider's typed open
      Uri pic = DocumentsContract.createDocument(cr, dir, "image/png", "pic.png");
      android.graphics.Bitmap src = android.graphics.Bitmap.createBitmap(64, 32, android.graphics.Bitmap.Config.ARGB_8888);
      src.eraseColor(0xFF00FF00);
      OutputStream po = cr.openOutputStream(pic);
      src.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, po);
      po.close();
      android.graphics.Bitmap thumb = DocumentsContract.getDocumentThumbnail(cr, pic, new android.graphics.Point(32, 16), null);
      boolean thumbOk = thumb != null && thumb.getWidth() == 32 && thumb.getHeight() == 16 && thumb.getPixel(1, 1) == 0xFF00FF00;
      b.append(thumbOk ? "thumbnail" : "thumbnail? " + (thumb == null ? "null" : thumb.getWidth() + "x" + thumb.getHeight()));
      // a client of the provider, and a resolver wrapping it
      android.content.ContentProviderClient client = cr.acquireContentProviderClient(AUTH);
      String viaClient = names(client.query(children, null, null, null, null));
      String clientType = client.getType(c);
      client.close();
      ContentResolver wrapped = ContentResolver.wrap(cr.acquireContentProviderClient(AUTH));
      String viaWrap = names(wrapped.query(children, null, null, null, null));
      boolean clients = viaClient.equals("c.txt,pic.png,") && "text/plain".equals(clientType) && viaWrap.equals(viaClient);
      b.append(clients ? " clients" : " clients? " + viaClient + ' ' + clientType + ' ' + viaWrap);
      thumbOk &= clients;
      DocumentsContract.deleteDocument(cr, pic);
      DocumentsContract.deleteDocument(cr, c);
      // URLUtil
      String guessed = android.webkit.URLUtil.guessUrl("example.com");
      boolean url = "http://example.com/".equals(guessed) && android.webkit.URLUtil.isHttpsUrl("https://x")
          && !android.webkit.URLUtil.isValidUrl("foo") && android.webkit.URLUtil.isNetworkUrl("http://a")
          && android.webkit.URLUtil.isAssetUrl("file:///android_asset/a") && android.webkit.URLUtil.isContentUrl("content://x/y")
          && android.webkit.URLUtil.isDataUrl("data:text/plain,a") && android.webkit.URLUtil.isJavaScriptUrl("javascript:void(0)")
          && android.webkit.URLUtil.isAboutUrl("about:blank") && android.webkit.URLUtil.isFileUrl("file:///sdcard/a")
          && "file.pdf".equals(android.webkit.URLUtil.guessFileName("http://example.com/dir/file.pdf", null, null))
          && "report.txt".equals(android.webkit.URLUtil.guessFileName("http://example.com/download", "attachment; filename=\"report.txt\"", "text/plain"))
          && "http://s?q=a+b".equals(android.webkit.URLUtil.composeSearchUrl("a b", "http://s?q=%s", "%s"))
          && "http://a/b".equals(android.webkit.URLUtil.stripAnchor("http://a/b#c"))
          && "a b".equals(new String(android.webkit.URLUtil.decode("a%20b".getBytes())));
      b.append(url ? " URLUtil" : " URLUtil? " + guessed);
      t.check("DocumentsContract and DocumentsProvider: document and tree uris, roots, children, create, write and read, rename, "
          + "child test, delete, MIME type, thumbnails; ContentProviderClient, ContentResolver.wrap; URLUtil", uris && docs && thumbOk && url, b.toString());
    } catch (Throwable e) { t.check("DocumentsContract", false, String.valueOf(e)); android.util.Log.e("JNITEST", "documents", e); }
  }
}
