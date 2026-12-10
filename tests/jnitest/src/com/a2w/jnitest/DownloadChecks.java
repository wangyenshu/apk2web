package com.a2w.jnitest;

import android.app.DownloadManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.Cursor;
import android.net.Uri;
import android.os.Environment;
import android.os.Handler;
import android.os.ParcelFileDescriptor;
import java.io.File;
import java.io.FileInputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * DownloadManager: downloads from the page's own server into the app's external files directory and into the shared
 * Download/ directory (scanned into the media store), an HTTP error, the completion broadcasts, the cursor's columns,
 * opening the file, addCompletedDownload and remove.
 */
final class DownloadChecks {
  private DownloadChecks() {}

  static void run(final MainActivity t) {
    final StringBuilder b = new StringBuilder();
    try {
      final DownloadManager dm = t.getSystemService(DownloadManager.class);
      boolean scheme = false;
      try { new DownloadManager.Request(Uri.parse("ftp://example.com/x")); } catch (IllegalArgumentException e) { scheme = true; }
      String page = System.getProperty("a2w.page.url");
      final String res = new java.net.URL(new java.net.URL(page), "res.json").toString();
      final String missing = new java.net.URL(new java.net.URL(page), "no-such-file.bin").toString();
      final Map<Long, Integer> heard = new HashMap<>();
      t.registerReceiver(new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
          long id = i.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1);
          Integer n = heard.get(id);
          heard.put(id, n == null ? 1 : n + 1);
        }
      }, new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE));
      final long own = dm.enqueue(new DownloadManager.Request(Uri.parse(res)).setTitle("res").setDescription("resources")
          .setDestinationInExternalFilesDir(t, Environment.DIRECTORY_DOWNLOADS, "res.json").addRequestHeader("X-Test", "1")
          .setNotificationVisibility(DownloadManager.Request.VISIBILITY_HIDDEN));
      final long shared = dm.enqueue(new DownloadManager.Request(Uri.parse(res)).setTitle("shared")
          .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "a2w-res.json")
          .setNotificationVisibility(DownloadManager.Request.VISIBILITY_HIDDEN));
      final long notFound = dm.enqueue(new DownloadManager.Request(Uri.parse(missing))
          .setNotificationVisibility(DownloadManager.Request.VISIBILITY_HIDDEN));
      int queuedStatus;
      try (Cursor c = dm.query(new DownloadManager.Query().setFilterById(own))) {
        c.moveToFirst();
        queuedStatus = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
        b.append("queued=").append(c.getCount() == 1 && "res".equals(c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE)))
            && res.equals(c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_URI)))
            && (queuedStatus == DownloadManager.STATUS_PENDING || queuedStatus == DownloadManager.STATUS_RUNNING) && scheme);
      }
      final long started = android.os.SystemClock.elapsedRealtime();
      new Handler().postDelayed(new Runnable() {
        @Override public void run() {
          boolean all = heard.containsKey(own) && heard.containsKey(shared) && heard.containsKey(notFound);
          if (!all && android.os.SystemClock.elapsedRealtime() - started < 10000) { new Handler().postDelayed(this, 100); return; }
          try {
            finish(t, dm, b, own, shared, notFound, heard);
          } catch (Throwable e) { t.check("DownloadManager", false, b + " " + e); android.util.Log.e("JNITEST", "downloads", e); }
        }
      }, 100);
    } catch (Throwable e) { t.check("DownloadManager", false, b + " " + e); android.util.Log.e("JNITEST", "downloads", e); }
  }

  static void finish(MainActivity t, DownloadManager dm, StringBuilder b, long own, long shared, long notFound, Map<Long, Integer> heard) throws Exception {
    b.append(" heard=").append(heard.get(own) != null && heard.get(own) == 1 && heard.containsKey(shared) && heard.containsKey(notFound));
    // the app's own directory: the file, its size and type, local_uri; opened through the provider
    File expected = new File(t.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "res.json");
    try (Cursor c = dm.query(new DownloadManager.Query().setFilterById(own))) {
      c.moveToFirst();
      long total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
      boolean ok = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) == DownloadManager.STATUS_SUCCESSFUL
          && c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON)) == 0 && total > 0
          && total == c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
          && Uri.fromFile(expected).toString().equals(c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI)))
          && expected.length() == total && "application/json".equals(c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_MEDIA_TYPE)));
      b.append(" own=").append(ok);
      if (!ok) b.append("(").append(c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))).append(" ")
          .append(c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI))).append(" ").append(total).append(" ")
          .append(c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_MEDIA_TYPE))).append(")");
    }
    Uri content = dm.getUriForDownloadedFile(own);
    int first;
    try (ParcelFileDescriptor pfd = dm.openDownloadedFile(own); FileInputStream in = new FileInputStream(pfd.getFileDescriptor())) {
      first = in.read();
    }
    b.append(" open=").append(("content://downloads/all_downloads/" + own).equals(String.valueOf(content)) && first == '{'
        && "application/json".equals(dm.getMimeTypeForDownloadedFile(own)));
    // shared storage: Download/a2w-res.json, in the media store's downloads
    try (Cursor c = dm.query(new DownloadManager.Query().setFilterById(shared))) {
      c.moveToFirst();
      String local = c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI));
      String media = c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_MEDIAPROVIDER_URI));
      b.append(" shared=").append(c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) == DownloadManager.STATUS_SUCCESSFUL
          && local != null && local.endsWith("/Download/a2w-res.json") && media != null && media.startsWith("content://media/"));
      if (!b.toString().endsWith("true")) b.append("(").append(local).append(" ").append(media).append(")");
    }
    // an HTTP error ends the download with its code
    try (Cursor c = dm.query(new DownloadManager.Query().setFilterById(notFound))) {
      c.moveToFirst();
      b.append(" notFound=").append(c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) == DownloadManager.STATUS_FAILED
          && c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON)) == 404 && dm.getUriForDownloadedFile(notFound) == null);
    }
    try (Cursor c = dm.query(new DownloadManager.Query().setFilterByStatus(DownloadManager.STATUS_FAILED))) {
      b.append(" failedFilter=").append(c.getCount() == 1);
    }
    // addCompletedDownload: a file the app made, listed as done
    long added = dm.addCompletedDownload("made", "by the app", false, "application/json", expected.getAbsolutePath(), expected.length(), false);
    try (Cursor c = dm.query(new DownloadManager.Query().setFilterById(added))) {
      c.moveToFirst();
      b.append(" added=").append(added > 0 && c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) == DownloadManager.STATUS_SUCCESSFUL
          && "made".equals(c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE))));
    }
    // remove: rows and files go
    int removed = dm.remove(shared, notFound);
    boolean gone = !new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "a2w-res.json").exists();
    try (Cursor c = dm.query(new DownloadManager.Query().setFilterById(shared, notFound))) {
      b.append(" remove=").append(removed == 2 && gone && c.getCount() == 0);
    }
    String l = b.toString();
    t.check("DownloadManager: downloads into the app's and the shared directories (media store), an HTTP error, completion "
        + "broadcasts, cursor columns, openDownloadedFile, addCompletedDownload, remove", !l.contains("false") && !l.contains("("), l);
  }
}
