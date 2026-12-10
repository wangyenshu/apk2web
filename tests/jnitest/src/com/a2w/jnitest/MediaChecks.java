package com.a2w.jnitest;

import android.app.PendingIntent;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.database.ContentObserver;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import java.io.File;
import java.io.OutputStream;
import java.util.Collections;
import java.util.Set;

/** MediaStore: inserting pending media, writing it, publishing, querying with match arguments, renaming, versions, requests. */
final class MediaChecks {
  private MediaChecks() {}

  private static int count(ContentResolver cr, Uri uri, Bundle args) {
    try (Cursor c = cr.query(uri, new String[] {MediaStore.MediaColumns._ID}, args, null)) {
      return c == null ? -1 : c.getCount();
    }
  }

  static void run(final MainActivity t) {
    try {
      final ContentResolver cr = t.getContentResolver();
      final StringBuilder b = new StringBuilder();
      Set<String> volumes = MediaStore.getExternalVolumeNames(t);
      Uri images = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
      final int[] changes = {0};
      ContentObserver o = new ContentObserver(new android.os.Handler()) {
        @Override public void onChange(boolean selfChange) { changes[0]++; }
      };
      cr.registerContentObserver(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, true, o);
      long gen0 = MediaStore.getGeneration(t, MediaStore.VOLUME_EXTERNAL_PRIMARY);
      String version = MediaStore.getVersion(t);

      ContentValues v = new ContentValues();
      v.put(MediaStore.MediaColumns.DISPLAY_NAME, "a2w-check");
      v.put(MediaStore.MediaColumns.MIME_TYPE, "image/png");
      v.put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/a2w");
      v.put(MediaStore.MediaColumns.IS_PENDING, 1);
      Uri item = cr.insert(images, v);
      int pendingHidden = count(cr, images, null);
      Bundle includePending = new Bundle();
      includePending.putInt(MediaStore.QUERY_ARG_MATCH_PENDING, MediaStore.MATCH_INCLUDE);
      int pendingShown = count(cr, images, includePending);
      Bitmap bmp = Bitmap.createBitmap(12, 7, Bitmap.Config.ARGB_8888);
      bmp.eraseColor(Color.MAGENTA);
      try (OutputStream out = cr.openOutputStream(item)) {
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
      }
      ContentValues publish = new ContentValues();
      publish.put(MediaStore.MediaColumns.IS_PENDING, 0);
      int published = cr.update(item, publish, null, null);
      String name = null, rel = null, type = null, path = null;
      long size = 0, gen = 0;
      int width = 0, height = 0;
      try (Cursor c = cr.query(item, null, null, null, null)) {
        if (c.moveToFirst()) {
          name = c.getString(c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME));
          rel = c.getString(c.getColumnIndexOrThrow(MediaStore.MediaColumns.RELATIVE_PATH));
          type = c.getString(c.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE));
          path = c.getString(c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATA));
          size = c.getLong(c.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE));
          width = c.getInt(c.getColumnIndexOrThrow(MediaStore.MediaColumns.WIDTH));
          height = c.getInt(c.getColumnIndexOrThrow(MediaStore.MediaColumns.HEIGHT));
          gen = c.getLong(c.getColumnIndexOrThrow(MediaStore.MediaColumns.GENERATION_MODIFIED));
        }
      }
      long gen1 = MediaStore.getGeneration(t, MediaStore.VOLUME_EXTERNAL_PRIMARY);
      boolean stored = "a2w-check.png".equals(name) && "Pictures/a2w/".equals(rel) && "image/png".equals(type) && size > 0
          && width == 12 && height == 7 && path != null && new File(path).length() == size && gen > gen0 && gen1 >= gen;
      // a second item of the same name gets a unique one; the wrong directory or type is refused
      Uri twin = cr.insert(images, v);
      String twinName = null;
      try (Cursor c = cr.query(twin, new String[] {MediaStore.MediaColumns.DISPLAY_NAME}, null, null)) {
        if (c.moveToFirst()) twinName = c.getString(0);
      }
      boolean badDir = false, badType = false;
      ContentValues wrong = new ContentValues(v);
      wrong.put(MediaStore.MediaColumns.RELATIVE_PATH, "Music/");
      try { cr.insert(images, wrong); } catch (IllegalArgumentException e) { badDir = true; }
      wrong = new ContentValues(v);
      wrong.put(MediaStore.MediaColumns.MIME_TYPE, "audio/mpeg");
      try { cr.insert(images, wrong); } catch (IllegalArgumentException e) { badType = true; }
      // renaming moves the file
      ContentValues rename = new ContentValues();
      rename.put(MediaStore.MediaColumns.DISPLAY_NAME, "a2w-renamed.png");
      cr.update(item, rename, null, null);
      String moved = null;
      try (Cursor c = cr.query(item, new String[] {MediaStore.MediaColumns.DATA}, null, null)) {
        if (c.moveToFirst()) moved = c.getString(0);
      }
      boolean renamed = moved != null && moved.endsWith("/Pictures/a2w/a2w-renamed.png") && new File(moved).exists() && !new File(path).exists();
      // trash and favorites as query arguments
      ContentValues trash = new ContentValues();
      trash.put(MediaStore.MediaColumns.IS_TRASHED, 1);
      cr.update(twin, trash, null, null);
      Bundle onlyTrashed = new Bundle();
      onlyTrashed.putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY);
      onlyTrashed.putInt(MediaStore.QUERY_ARG_MATCH_PENDING, MediaStore.MATCH_INCLUDE);   // the twin is still pending
      boolean trashed = count(cr, images, null) == pendingHidden + 1 && count(cr, images, onlyTrashed) == 1;
      // a legacy insert, the mime type and the request intents
      String legacy = MediaStore.Images.Media.insertImage(cr, bmp, "legacy", "from insertImage");
      Uri legacyUri = legacy == null ? null : Uri.parse(legacy);
      String legacyType = legacyUri == null ? null : cr.getType(legacyUri);
      PendingIntent del = MediaStore.createDeleteRequest(cr, Collections.singletonList(item));
      PendingIntent fav = MediaStore.createFavoriteRequest(cr, Collections.singletonList(item), true);
      Bitmap thumb = cr.loadThumbnail(item, new android.util.Size(6, 6), null);
      String volumeOf = MediaStore.getVolumeName(item);
      // clean up
      int deleted = cr.delete(item, null, null) + cr.delete(twin, null, null) + (legacyUri == null ? 0 : cr.delete(legacyUri, null, null));
      boolean gone = !new File(moved == null ? "/" : moved).exists() && count(cr, images, includePending) == pendingHidden;
      cr.unregisterContentObserver(o);
      b.append("volumes=").append(volumes).append(" version=").append(version != null).append(" item=").append(item != null)
          .append(" pending=").append(pendingHidden).append('/').append(pendingShown).append(" published=").append(published)
          .append(" stored=").append(stored).append(" twin=").append(twinName).append(" refused=").append(badDir && badType)
          .append(" renamed=").append(renamed).append(" trashed=").append(trashed).append(" legacy=").append(legacyType)
          .append(" requests=").append(del != null && fav != null).append(" thumb=").append(thumb == null ? "null" : thumb.getWidth() + "x" + thumb.getHeight())
          .append(" volume=").append(volumeOf).append(" deleted=").append(deleted).append(" gone=").append(gone);
      final boolean ok = volumes.contains(MediaStore.VOLUME_EXTERNAL_PRIMARY) && version != null && item != null && pendingShown == pendingHidden + 1
          && published == 1 && stored && "a2w-check (1).png".equals(twinName) && badDir && badType && renamed && trashed
          && "image/jpeg".equals(legacyType) && del != null && fav != null && thumb != null && thumb.getWidth() == 6 && thumb.getHeight() == 4
          && MediaStore.VOLUME_EXTERNAL_PRIMARY.equals(volumeOf) && deleted == 3 && gone;
      new android.os.Handler().postDelayed(() -> {
        b.append(" changes=").append(changes[0]);
        t.check("MediaStore: pending inserts, writing and publishing, scanning, unique names, directory and type rules, renames, "
            + "trash and match arguments, generations, insertImage, thumbnails, requests, observers", ok && changes[0] > 0, b.toString());
      }, 300);
    } catch (Throwable e) { t.check("MediaStore", false, String.valueOf(e)); android.util.Log.e("JNITEST", "media", e); }
  }

  /** RingtoneManager and Ringtone: the device's sounds, the default sounds' settings and uris, playing, titles */
  static void ringtones(final MainActivity t) {
    try {
      final StringBuilder b = new StringBuilder();
      android.media.RingtoneManager rm = new android.media.RingtoneManager(t);
      rm.setType(android.media.RingtoneManager.TYPE_RINGTONE);
      Cursor c = rm.getCursor();
      int count = c.getCount();
      String firstTitle = c.moveToFirst() ? c.getString(android.media.RingtoneManager.TITLE_COLUMN_INDEX) : null;
      Uri first = rm.getRingtoneUri(0);
      int position = rm.getRingtonePosition(first);
      int stream = rm.inferStreamType();
      Uri notification = android.media.RingtoneManager.getActualDefaultRingtoneUri(t, android.media.RingtoneManager.TYPE_NOTIFICATION);
      Uri alarmDefault = android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_ALARM);
      boolean defaults = android.media.RingtoneManager.isDefault(android.provider.Settings.System.DEFAULT_RINGTONE_URI)
          && android.media.RingtoneManager.getDefaultType(android.provider.Settings.System.DEFAULT_NOTIFICATION_URI) == android.media.RingtoneManager.TYPE_NOTIFICATION
          && android.provider.Settings.System.DEFAULT_ALARM_ALERT_URI.equals(alarmDefault)
          && android.media.RingtoneManager.getValidRingtoneUri(t) != null;
      String notificationTitle = null;
      if (notification != null) {
        try (Cursor n = t.getContentResolver().query(notification, new String[] {MediaStore.MediaColumns.TITLE}, null, null, null)) {
          if (n != null && n.moveToFirst()) notificationTitle = n.getString(0);
        }
      }
      // the default sound's file through the settings provider, and the media player on it
      byte[] head = new byte[4];
      try (java.io.InputStream in = t.getContentResolver().openInputStream(android.provider.Settings.System.DEFAULT_NOTIFICATION_URI)) {
        in.read(head);
      }
      android.media.MediaPlayer mp = android.media.MediaPlayer.create(t, android.provider.Settings.System.DEFAULT_ALARM_ALERT_URI);
      boolean player = mp != null;
      if (mp != null) mp.release();
      android.media.Ringtone r = android.media.RingtoneManager.getRingtone(t, android.provider.Settings.System.DEFAULT_NOTIFICATION_URI);
      String defaultTitle = r.getTitle(t);
      r.setLooping(true);
      r.setVolume(0.25f);
      boolean props = r.isLooping() && Math.abs(r.getVolume() - 0.25f) < 1e-6
          && r.getAudioAttributes().getUsage() == android.media.AudioAttributes.USAGE_NOTIFICATION_RINGTONE;
      r.setLooping(false);
      r.play();
      boolean playing = r.isPlaying();
      r.stop();
      boolean stopped = !r.isPlaying();
      android.media.Ringtone bell = rm.getRingtone(0);
      String bellTitle = bell.getTitle(t);
      int[] settingsRows = {0};
      try (Cursor s = t.getContentResolver().query(android.provider.Settings.System.CONTENT_URI, null, "name=?",
          new String[] {android.provider.Settings.System.NOTIFICATION_SOUND}, null)) {
        if (s != null && s.moveToFirst()) settingsRows[0] = s.getCount() * (notification != null && notification.toString().equals(s.getString(s.getColumnIndexOrThrow("value"))) ? 1 : -1);
      }
      b.append("count=").append(count).append(" first=").append(firstTitle).append(" position=").append(position).append(" stream=").append(stream)
          .append(" notification=").append(notificationTitle).append(" defaults=").append(defaults).append(" head=").append(new String(head))
          .append(" player=").append(player).append(" title=").append(defaultTitle).append(" props=").append(props)
          .append(" playing=").append(playing).append('/').append(stopped).append(" bell=").append(bellTitle).append(" settingsRow=").append(settingsRows[0]);
      t.check("RingtoneManager and Ringtone: the device's sounds, default sound settings, content://settings sounds, playing, titles",
          count == 2 && "Bell".equals(firstTitle) && position == 0 && stream == android.media.AudioManager.STREAM_RING
              && "Ping".equals(notificationTitle) && defaults && "RIFF".equals(new String(head)) && player
              && "Default (Ping)".equals(defaultTitle) && props && playing && stopped && "Bell".equals(bellTitle) && settingsRows[0] == 1,
          b.toString());
    } catch (Throwable e) { t.check("RingtoneManager", false, String.valueOf(e)); android.util.Log.e("JNITEST", "ringtones", e); }
  }

  /** FileUtils: stream and descriptor copies with progress, quiet closes */
  static void fileUtils(final MainActivity t) {
    try {
      byte[] data = new byte[600 * 1024];
      for (int i = 0; i < data.length; i++) data[i] = (byte) (i * 7);
      java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
      final long[] progress = {0};
      long n = android.os.FileUtils.copy(new java.io.ByteArrayInputStream(data), out, null, Runnable::run, p -> progress[0] = p);
      boolean same = java.util.Arrays.equals(data, out.toByteArray());
      File a = new File(t.getCacheDir(), "fu-a"), bFile = new File(t.getCacheDir(), "fu-b");
      try (java.io.FileOutputStream o = new java.io.FileOutputStream(a)) { o.write(data, 0, 5000); }
      long m, during;
      try (android.os.ParcelFileDescriptor in = android.os.ParcelFileDescriptor.open(a, android.os.ParcelFileDescriptor.MODE_READ_ONLY);
           android.os.ParcelFileDescriptor dst = android.os.ParcelFileDescriptor.open(bFile, android.os.ParcelFileDescriptor.MODE_WRITE_ONLY
               | android.os.ParcelFileDescriptor.MODE_CREATE | android.os.ParcelFileDescriptor.MODE_TRUNCATE)) {
        m = android.os.FileUtils.copy(in.getFileDescriptor(), dst.getFileDescriptor());
        during = bFile.length();
      }
      android.os.FileUtils.closeQuietly((AutoCloseable) null);
      android.os.FileUtils.closeQuietly(new java.io.ByteArrayInputStream(data));
      boolean copied = bFile.length() == 5000;
      // RandomAccessFile: what it writes is in the file once it closes
      File rf = new File(t.getCacheDir(), "raf-check");
      rf.delete();
      try (java.io.RandomAccessFile raf = new java.io.RandomAccessFile(rf, "rw")) {
        raf.writeInt(0x12345678);
        raf.writeUTF("h\u00e9llo");
        raf.seek(2);
        raf.write(0x7f);
        raf.seek(raf.length());
        raf.writeBytes("line one\r\nline two\n");
      }
      boolean rafOk;
      try (java.io.RandomAccessFile raf = new java.io.RandomAccessFile(rf, "r")) {
        int v = raf.readInt();
        String u = raf.readUTF();
        String l1 = raf.readLine(), l2 = raf.readLine(), l3 = raf.readLine();
        boolean readOnly = false;
        try { raf.write(1); } catch (java.io.IOException e) { readOnly = true; }
        rafOk = v == 0x12347f78 && "h\u00e9llo".equals(u) && "line one".equals(l1) && "line two".equals(l2) && l3 == null && readOnly
            && rf.length() == raf.length();
      }
      try (java.io.RandomAccessFile raf = new java.io.RandomAccessFile(rf, "rws")) { raf.setLength(3); }
      rafOk &= rf.length() == 3;
      boolean badMode = false;
      try { new java.io.RandomAccessFile(rf, "w"); } catch (IllegalArgumentException e) { badMode = true; }
      rafOk &= badMode;
      // FileChannel: a RandomAccessFile's, a FileInputStream's, FileChannel.open, locks, transfers, Channels
      try (java.io.RandomAccessFile raf = new java.io.RandomAccessFile(rf, "rw")) {
        java.nio.channels.FileChannel ch = raf.getChannel();
        ch.write(java.nio.ByteBuffer.wrap("channel bytes".getBytes()));
        boolean pos = ch.position() == 13 && raf.getFilePointer() == 13 && ch.size() == 13;
        ch.write(java.nio.ByteBuffer.wrap("C".getBytes()), 0);
        ch.truncate(7);
        java.nio.channels.FileLock lock = ch.lock(0, 4, false);
        boolean overlap = false;
        try { ch.tryLock(2, 4, false); } catch (java.nio.channels.OverlappingFileLockException e) { overlap = true; }
        boolean locks = lock.isValid() && overlap && !lock.isShared() && lock.overlaps(3, 1);
        lock.release();
        locks &= !lock.isValid() && ch.tryLock(2, 4, false) != null;
        java.io.ByteArrayOutputStream sink = new java.io.ByteArrayOutputStream();
        long sent = ch.transferTo(0, 100, java.nio.channels.Channels.newChannel(sink));
        rafOk &= pos && locks && sent == 7 && "Channel".equals(sink.toString());
      }
      try (java.io.FileInputStream in = new java.io.FileInputStream(rf)) {
        java.nio.channels.FileChannel ch = in.getChannel();
        java.nio.ByteBuffer bb = java.nio.ByteBuffer.allocate(3);
        ch.position(4);
        ch.read(bb);
        boolean readOnly = false;
        try { ch.write(java.nio.ByteBuffer.wrap(new byte[1])); } catch (java.nio.channels.NonWritableChannelException e) { readOnly = true; }
        rafOk &= "nel".equals(new String(bb.array())) && in.read() == -1 && readOnly;
      }
      java.nio.file.Path path = java.nio.file.Paths.get(rf.getPath() + "-2");
      try (java.nio.channels.FileChannel ch = java.nio.channels.FileChannel.open(path, java.nio.file.StandardOpenOption.CREATE,
          java.nio.file.StandardOpenOption.WRITE)) {
        java.io.Writer w = java.nio.channels.Channels.newWriter(ch, "UTF-8");
        w.write("w\u00f6rds");
        w.flush();
      }
      try (java.nio.channels.FileChannel ch = java.nio.channels.FileChannel.open(path)) {
        java.io.BufferedReader r = new java.io.BufferedReader(java.nio.channels.Channels.newReader(ch, "UTF-8"));
        rafOk &= "w\u00f6rds".equals(r.readLine()) && ch.size() == 6;
      }
      boolean exists = false;
      try { java.nio.channels.FileChannel.open(path, java.nio.file.StandardOpenOption.CREATE_NEW, java.nio.file.StandardOpenOption.WRITE); }
      catch (java.nio.file.FileAlreadyExistsException e) { exists = true; }
      rafOk &= exists;
      new File(rf.getPath() + "-2").delete();
      rf.delete();
      copied &= rafOk;
      a.delete();
      bFile.delete();
      t.check("FileUtils: copies of streams (with progress) and descriptors, quiet closes; RandomAccessFile writes, modes, data; FileChannel and Channels", n == data.length && same && progress[0] == data.length
          && m == 5000 && copied, n + " " + same + " " + progress[0] + " " + m + " " + copied + " " + during + " " + bFile.length());
    } catch (Throwable e) { t.check("FileUtils", false, String.valueOf(e)); android.util.Log.e("JNITEST", "fileutils", e); }
  }

  /** ParcelFileDescriptor and AssetFileDescriptor: pipes, reliable pipes, socket pairs, numbers, parts, parcels, listeners */
  static void descriptors(final MainActivity t) {
    try {
      StringBuilder b = new StringBuilder();
      android.os.ParcelFileDescriptor[] pipe = android.os.ParcelFileDescriptor.createPipe();
      try (java.io.OutputStream o = new android.os.ParcelFileDescriptor.AutoCloseOutputStream(pipe[1])) { o.write("piped".getBytes()); }
      byte[] buf = new byte[16];
      int n;
      try (java.io.InputStream in = new android.os.ParcelFileDescriptor.AutoCloseInputStream(pipe[0])) { n = in.read(buf); }
      boolean piped = "piped".equals(new String(buf, 0, n)) && pipe[0].getStatSize() == -1;
      // a reliable pipe: the reader learns the writer's error
      android.os.ParcelFileDescriptor[] reliable = android.os.ParcelFileDescriptor.createReliablePipe();
      boolean detect = reliable[0].canDetectErrors() && !pipe[0].canDetectErrors();
      reliable[1].closeWithError("boom");
      String error = null;
      try { reliable[0].checkError(); } catch (java.io.IOException e) { error = e.getMessage(); }
      reliable[0].close();
      // a socket pair: both ways
      android.os.ParcelFileDescriptor[] pair = android.os.ParcelFileDescriptor.createSocketPair();
      android.system.Os.write(pair[0].getFileDescriptor(), "ping".getBytes(), 0, 4);
      android.system.Os.write(pair[1].getFileDescriptor(), "pong".getBytes(), 0, 4);
      byte[] x = new byte[4], y = new byte[4];
      android.system.Os.read(pair[1].getFileDescriptor(), x, 0, 4);
      android.system.Os.read(pair[0].getFileDescriptor(), y, 0, 4);
      boolean socket = "ping".equals(new String(x)) && "pong".equals(new String(y))
          && android.system.OsConstants.S_ISSOCK(android.system.Os.fstat(pair[0].getFileDescriptor()).st_mode);
      pair[0].close();
      pair[1].close();
      // numbers: fromFd duplicates, adoptFd takes over, detachFd leaves the number open
      File f = new File(t.getCacheDir(), "pfd-check");
      try (java.io.FileOutputStream o = new java.io.FileOutputStream(f)) { o.write("0123456789".getBytes()); }
      android.os.ParcelFileDescriptor p = android.os.ParcelFileDescriptor.open(f, android.os.ParcelFileDescriptor.MODE_READ_WRITE);
      int fd = p.getFd();
      android.os.ParcelFileDescriptor q = android.os.ParcelFileDescriptor.fromFd(fd);
      boolean numbers = fd >= 0 && q.getFd() != fd && q.getStatSize() == 10;
      int detached = q.detachFd();
      boolean detachedClosed = false;
      try { q.getFd(); } catch (IllegalStateException e) { detachedClosed = true; }
      android.os.ParcelFileDescriptor adopted = android.os.ParcelFileDescriptor.adoptFd(detached);
      numbers &= adopted.getFd() == detached && detachedClosed;
      adopted.close();
      android.os.ParcelFileDescriptor dup = p.dup();
      numbers &= dup.getFd() != fd;
      dup.close();
      // a part of the file: reading and writing within it
      android.content.res.AssetFileDescriptor afd = new android.content.res.AssetFileDescriptor(p, 2, 5);
      String part;
      try (java.io.InputStream in = afd.createInputStream()) {
        byte[] r = new byte[16];
        int k = in.read(r);
        part = new String(r, 0, Math.max(0, k));
      }
      android.content.res.AssetFileDescriptor w = new android.content.res.AssetFileDescriptor(
          android.os.ParcelFileDescriptor.open(f, android.os.ParcelFileDescriptor.MODE_READ_WRITE), 3, 2);
      try (java.io.OutputStream o = w.createOutputStream()) { o.write("abcdef".getBytes()); }
      byte[] all = new byte[10];
      try (java.io.FileInputStream in = new java.io.FileInputStream(f)) { in.read(all); }
      boolean parts = "23456".equals(part) && "012ab56789".equals(new String(all)) && afd.getLength() == 5 && afd.getDeclaredLength() == 5;
      // a parcel round trip, and an open with a listener
      android.os.Parcel parcel = android.os.Parcel.obtain();
      android.os.ParcelFileDescriptor r = android.os.ParcelFileDescriptor.open(f, android.os.ParcelFileDescriptor.MODE_READ_ONLY);
      r.writeToParcel(parcel, 0);
      parcel.setDataPosition(0);
      android.os.ParcelFileDescriptor back = android.os.ParcelFileDescriptor.CREATOR.createFromParcel(parcel);
      parcel.recycle();
      boolean parcels = back != null && back.getStatSize() == 10 && r.describeContents() == android.os.Parcelable.CONTENTS_FILE_DESCRIPTOR;
      back.close();
      r.close();
      final String[] heard = {null};
      android.os.ParcelFileDescriptor l = android.os.ParcelFileDescriptor.open(f, android.os.ParcelFileDescriptor.MODE_READ_ONLY,
          new android.os.Handler(), e -> heard[0] = e == null ? "closed" : e.getMessage());
      l.closeWithError("bad");
      f.delete();
      b.append(piped).append(' ').append(detect).append(' ').append(error).append(' ').append(socket).append(' ').append(numbers)
          .append(' ').append(part).append(' ').append(new String(all)).append(' ').append(parcels);
      final boolean ok = piped && detect && "Remote error: boom".equals(error) && socket && numbers && parts && parcels;
      new android.os.Handler().post(() -> t.check("ParcelFileDescriptor and AssetFileDescriptor: pipes, reliable pipes, socket pairs, numbers, "
          + "parts, parcels, close listeners", ok && "Remote error: bad".equals(heard[0]), b + " " + heard[0]));
    } catch (Throwable e) { t.check("ParcelFileDescriptor", false, String.valueOf(e)); android.util.Log.e("JNITEST", "descriptors", e); }
  }

  /** Looper and MessageQueue: quitSafely, idleness, message logging, dumps, descriptor events */
  static void loopers(final MainActivity t) {
    try {
      final StringBuilder b = new StringBuilder();
      final android.os.HandlerThread ht = new android.os.HandlerThread("quit-safely");
      ht.start();
      final android.os.Looper looper = ht.getLooper();
      final java.util.List<String> ran = java.util.Collections.synchronizedList(new java.util.ArrayList<String>());
      final java.util.List<String> logged = java.util.Collections.synchronizedList(new java.util.ArrayList<String>());
      looper.setMessageLogging(logged::add);
      android.os.Handler h = new android.os.Handler(looper);
      h.post(() -> ran.add("due"));
      h.postDelayed(() -> ran.add("later"), 5000);
      final StringBuilder dump = new StringBuilder();
      looper.dump(x -> dump.append(x).append('\n'), "");
      boolean quit = ht.quitSafely();
      ht.join(2000);
      boolean posted = h.post(() -> ran.add("after"));
      b.append(ran).append(' ').append(logged.size()).append(' ').append(quit).append(' ').append(posted).append(' ')
          .append(dump.toString().contains("Total messages: 2")).append(' ').append(ht.getThreadId() != -1);
      boolean safe = ran.equals(java.util.Collections.singletonList("due")) && quit && !posted && !ht.isAlive()
          && logged.size() == 2 && logged.get(0).startsWith(">>>>> Dispatching to") && logged.get(1).startsWith("<<<<< Finished to")
          && dump.toString().contains("Total messages: 2") && looper.getQueue().isIdle();
      // a pipe's reader hears when bytes arrive (on the main looper)
      final android.os.ParcelFileDescriptor[] pipe = android.os.ParcelFileDescriptor.createPipe();
      final int[] events = {0};
      final byte[] got = new byte[8];
      final int[] n = {0};
      android.os.Looper.myQueue().addOnFileDescriptorEventListener(pipe[0].getFileDescriptor(),
          android.os.MessageQueue.OnFileDescriptorEventListener.EVENT_INPUT, (fd, ev) -> {
            events[0] |= ev;
            try { n[0] = android.system.Os.read(fd, got, 0, got.length); } catch (Exception e) { n[0] = -1; }
            return 0;   // once
          });
      boolean current = android.os.Looper.getMainLooper().isCurrentThread() && !looper.isCurrentThread();
      android.system.Os.write(pipe[1].getFileDescriptor(), "fd!".getBytes(), 0, 3);
      final boolean ok = safe && current;
      new android.os.Handler().postDelayed(() -> {
        b.append(" fd=").append(events[0]).append(' ').append(n[0] > 0 ? new String(got, 0, n[0]) : "-");
        try { pipe[0].close(); pipe[1].close(); } catch (java.io.IOException e) { /* closed */ }
        t.check("Looper and MessageQueue: quitSafely, idleness, message logging, dumps, descriptor events", ok
            && events[0] == android.os.MessageQueue.OnFileDescriptorEventListener.EVENT_INPUT && "fd!".equals(new String(got, 0, Math.max(0, n[0]))),
            b.toString());
      }, 200);
    } catch (Throwable e) { t.check("Looper", false, String.valueOf(e)); android.util.Log.e("JNITEST", "loopers", e); }
  }
}
