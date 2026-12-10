package com.a2w.jnitest;

import android.app.blob.BlobHandle;
import android.app.blob.BlobStoreManager;
import android.os.Parcel;
import android.os.ParcelFileDescriptor;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/** BlobStoreManager: sessions, digests checked on commit, opening, access, leases and their quota. */
final class BlobChecks {
  private BlobChecks() {}

  static void run(MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean pass;
      try {
        pass = checks(t, b);
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "blobs", e);
        b.append(' ').append(e);
        pass = false;
      }
      final boolean ok = pass;
      t.runOnUiThread(() -> t.check("Blob store: sessions, digest checks, opening, access, leases", ok, b.toString()));
    }).start();
  }

  static byte[] sha256(byte[] d) throws Exception { return MessageDigest.getInstance("SHA-256").digest(d); }

  static int commit(BlobStoreManager.Session s) throws Exception {
    final BlockingQueue<Integer> q = new LinkedBlockingQueue<>();
    s.commit(AccessibilityServiceChecks.MAIN_EXECUTOR, q::add);
    Integer r = q.poll(5, TimeUnit.SECONDS);
    return r == null ? -99 : r;
  }

  static boolean checks(MainActivity t, StringBuilder b) throws Exception {
    BlobStoreManager bsm = (BlobStoreManager) t.getSystemService(android.content.Context.BLOB_STORE_SERVICE);
    for (BlobHandle h : bsm.getLeasedBlobs()) bsm.releaseLease(h);
    byte[] data = ("blob data " + System.nanoTime()).getBytes(StandardCharsets.UTF_8);
    long expiry = System.currentTimeMillis() + 24L * 3600 * 1000;
    BlobHandle handle = BlobHandle.createWithSha256(sha256(data), "Test blob", expiry, "tag1");

    // ---- a session: write, size, access, commit
    long id = bsm.createSession(handle);
    boolean committed;
    BlobStoreManager.Session kept;
    try (BlobStoreManager.Session s = bsm.openSession(id)) {
      try (OutputStream out = new ParcelFileDescriptor.AutoCloseOutputStream(s.openWrite(0, data.length))) { out.write(data); }
      boolean size = s.getSize() == data.length;
      s.allowPackageAccess("com.example.other", new byte[32]);
      s.allowPublicAccess();
      boolean access = s.isPackageAccessAllowed("com.example.other", new byte[32]) && !s.isPackageAccessAllowed("com.example.nobody", new byte[32])
          && s.isPublicAccessAllowed() && !s.isSameSignatureAccessAllowed();
      committed = size && access && commit(s) == 0 /* COMMIT_RESULT_SUCCESS (hidden) */;
      kept = s;
      b.append(" session:").append(size).append(access).append(committed);
    }
    boolean afterCommit = false;
    try { kept.openWrite(0, 1); } catch (IllegalStateException e) { afterCommit = true; }

    // ---- opening the blob
    byte[] read;
    try (InputStream in = new ParcelFileDescriptor.AutoCloseInputStream(bsm.openBlob(handle))) {
      java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
      byte[] buf = new byte[256];
      for (int n; (n = in.read(buf)) > 0; ) bo.write(buf, 0, n);
      read = bo.toByteArray();
    }
    boolean open = Arrays.equals(data, read);
    BlobHandle other = BlobHandle.createWithSha256(sha256(new byte[] {1, 2, 3}), "Nothing", 0, "tag2");
    boolean noBlob = false;
    try { bsm.openBlob(other); } catch (SecurityException e) { noBlob = true; }
    b.append(" open:").append(afterCommit).append(open).append(noBlob);

    // ---- a wrong digest, an abandoned session
    long id2 = bsm.createSession(other);
    int wrong;
    try (BlobStoreManager.Session s2 = bsm.openSession(id2)) {
      try (OutputStream out = new ParcelFileDescriptor.AutoCloseOutputStream(s2.openWrite(0, -1))) { out.write(new byte[] {9, 9}); }
      wrong = commit(s2);
    }
    long id3 = bsm.createSession(other);
    bsm.abandonSession(id3);
    boolean abandoned = false;
    try { bsm.openSession(id3); } catch (SecurityException e) { abandoned = true; }
    boolean badLabel = false;
    char[] longLabel = new char[200];
    Arrays.fill(longLabel, 'x');
    try { BlobHandle.createWithSha256(sha256(data), new String(longLabel), 0, "t"); } catch (IllegalArgumentException e) { badLabel = true; }
    b.append(" errors:").append(wrong == 1 /* COMMIT_RESULT_ERROR (hidden) */).append(abandoned).append(badLabel);

    // ---- leases
    long before = bsm.getRemainingLeaseQuotaBytes();
    bsm.acquireLease(handle, "Kept for the test", expiry - 1000);
    boolean leased = bsm.getLeasedBlobs().contains(handle) && bsm.getRemainingLeaseQuotaBytes() == before - data.length;
    boolean pastExpiry = false;
    try { bsm.acquireLease(handle, "Too long", expiry + 1000); } catch (IllegalArgumentException e) { pastExpiry = true; }
    bsm.releaseLease(handle);
    boolean released = !bsm.getLeasedBlobs().contains(handle) && bsm.getRemainingLeaseQuotaBytes() == before;
    b.append(" leases:").append(leased).append(pastExpiry).append(released);

    // ---- the handle's parcel
    Parcel p = Parcel.obtain();
    handle.writeToParcel(p, 0);
    p.setDataPosition(0);
    BlobHandle back = BlobHandle.CREATOR.createFromParcel(p);
    p.recycle();
    boolean parcel = handle.equals(back) && handle.hashCode() == back.hashCode() && "tag1".equals(back.getTag()) && "Test blob".contentEquals(back.getLabel())
        && back.getExpiryTimeMillis() == expiry && Arrays.equals(sha256(data), back.getSha256Digest());
    b.append(" handle:").append(parcel);
    return committed && afterCommit && open && noBlob && wrong == 1 /* COMMIT_RESULT_ERROR (hidden) */ && abandoned && badLabel
        && leased && pastExpiry && released && parcel;
  }
}
