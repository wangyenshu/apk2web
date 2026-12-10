package a2w;

import android.app.blob.BlobHandle;
import android.app.blob.BlobInfo;
import android.app.blob.BlobStoreManager;
import android.app.blob.IBlobCommitCallback;
import android.app.blob.IBlobStoreManager;
import android.app.blob.IBlobStoreSession;
import android.app.blob.LeaseInfo;
import android.os.LimitExceededException;
import android.os.Parcel;
import android.os.ParcelFileDescriptor;
import android.os.ParcelableException;
import android.os.RemoteCallback;
import android.os.RemoteException;
import android.util.Log;
import java.io.File;
import a2w.jdk.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import a2w.jdk.io.RandomAccessFile;
import a2w.jdk.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * (not API) The blob store (BlobStoreManagerService): blobs committed by sessions and kept, as the platform keeps them,
 * in the system's data (/data/system/blobstore), each with its committers, the packages allowed to read it and its
 * leases. A session's data is checked against the handle's SHA-256 digest when committed. The device has one app,
 * so "other packages" are names the app allows, and a blob is the app's own when it committed it.
 */
public final class BlobStoreService extends IBlobStoreManager.Stub {
  private static final String TAG = "BlobStoreService";
  /** BlobStoreConfig's limits */
  static final int MAX_ACTIVE_SESSIONS = 250;
  static final int MAX_BLOB_ACCESS_PERMITTED_PACKAGES = 300;
  static final long TOTAL_BYTES_PER_APP_LIMIT_FLOOR = 300L * 1024 * 1024;
  static final float TOTAL_BYTES_PER_APP_LIMIT_FRACTION = 0.01f;
  static final long LEASE_DESC_CHAR_LIMIT = 300;

  private static BlobStoreService sInstance;
  public static synchronized BlobStoreService get() {
    if (sInstance == null) sInstance = new BlobStoreService();
    return sInstance;
  }

  /** a committed blob */
  static final class Blob {
    long id;
    BlobHandle handle;
    final ArrayList<String> committers = new ArrayList<>();
    final ArrayList<String> allowed = new ArrayList<>();
    boolean publicAccess, sameSignature;
    final HashMap<String, Lease> leases = new HashMap<>();
  }
  static final class Lease {
    long expiryMs;
    int descriptionResId;
    CharSequence description;
  }
  /** an open (or closed, still committable) session */
  final class Session extends IBlobStoreSession.Stub {
    long id;
    BlobHandle handle;
    String owner;
    boolean closed;
    boolean done;
    final ArrayList<String> allowed = new ArrayList<>();
    final ArrayList<byte[]> allowedCerts = new ArrayList<>();
    boolean sameSignature, publicAccess;

    File file() { return new File(sessionsDir(), Long.toString(id)); }
    private void checkOpen(String what) {
      if (done || closed) throw new IllegalStateException("Not allowed to " + what + " in state: " + (done ? "COMMITTED/ABANDONED" : "CLOSED"));
    }
    @Override public ParcelFileDescriptor openWrite(long offsetBytes, long lengthBytes) {
      if (offsetBytes < 0) throw new IllegalArgumentException("offsetBytes must not be negative");
      if (lengthBytes < -1) throw new IllegalArgumentException("lengthBytes must not be less than -1");
      synchronized (BlobStoreService.this) { checkOpen("write"); }
      try {
        File f = file();
        File dir = f.getParentFile();
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("can't create " + dir);
        // the descriptor writes at the offset: the file is cut there, as a write from it replaces what follows
        // (TeaVM's RandomAccessFile doesn't create the file)
        if (!f.exists()) new FileOutputStream(f).close();
        try (RandomAccessFile raf = new RandomAccessFile(f, "rw")) {
          if (raf.length() < offsetBytes) throw new IllegalArgumentException("offsetBytes " + offsetBytes + " is past the data written");
          raf.setLength(offsetBytes);
        }
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_WRITE_ONLY | ParcelFileDescriptor.MODE_APPEND);
      } catch (IOException e) {
        throw new ParcelableException(e);
      }
    }
    @Override public ParcelFileDescriptor openRead() {
      synchronized (BlobStoreService.this) { checkOpen("read"); }
      try {
        File f = file();
        if (!f.exists()) {
          f.getParentFile().mkdirs();
          new FileOutputStream(f).close();
        }
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
      } catch (IOException e) {
        throw new ParcelableException(e);
      }
    }
    @Override public synchronized void allowPackageAccess(String packageName, byte[] certificate) {
      synchronized (BlobStoreService.this) { checkOpen("allow package access"); }
      if (allowed.size() >= MAX_BLOB_ACCESS_PERMITTED_PACKAGES) {
        throw new ParcelableException(new LimitExceededException("Too many packages permitted to access the blob: " + allowed.size()));
      }
      allowed.add(packageName);
      allowedCerts.add(certificate);
      saveSessions();
    }
    @Override public synchronized void allowSameSignatureAccess() {
      synchronized (BlobStoreService.this) { checkOpen("allow same signature access"); }
      sameSignature = true;
      saveSessions();
    }
    @Override public synchronized void allowPublicAccess() {
      synchronized (BlobStoreService.this) { checkOpen("allow public access"); }
      publicAccess = true;
      saveSessions();
    }
    @Override public synchronized boolean isPackageAccessAllowed(String packageName, byte[] certificate) {
      synchronized (BlobStoreService.this) { checkOpen("get allowed packages"); }
      for (int i = 0; i < allowed.size(); i++) {
        if (allowed.get(i).equals(packageName) && Arrays.equals(allowedCerts.get(i), certificate)) return true;
      }
      return false;
    }
    @Override public boolean isSameSignatureAccessAllowed() {
      synchronized (BlobStoreService.this) { checkOpen("get access type"); }
      return sameSignature;
    }
    @Override public boolean isPublicAccessAllowed() {
      synchronized (BlobStoreService.this) { checkOpen("get access type"); }
      return publicAccess;
    }
    @Override public long getSize() { return file().length(); }
    @Override public void close() {
      synchronized (BlobStoreService.this) {
        if (!done) closed = true;
      }
    }
    @Override public void abandon() {
      synchronized (BlobStoreService.this) {
        if (done) return;
        done = true;
        mSessions.remove(id);
        file().delete();
        saveSessions();
      }
    }
    @Override public void commit(IBlobCommitCallback callback) {
      int result;
      synchronized (BlobStoreService.this) {
        checkOpen("commit");
        done = true;
        mSessions.remove(id);
        result = commitLocked(this);
        saveSessions();
      }
      try {
        callback.onResult(result);
      } catch (RemoteException e) {
        Log.w(TAG, "commit callback", e);
      }
    }
  }

  private final HashMap<Long, Session> mSessions = new HashMap<>();
  private final ArrayList<Blob> mBlobs = new ArrayList<>();
  private final Random mRandom = new Random();
  private boolean mLoaded;

  private BlobStoreService() {}

  static File root() { return new File(android.os.Environment.getDataDirectory(), "system/blobstore"); }
  static File sessionsDir() { return new File(root(), "sessions"); }
  static File blobsDir() { return new File(root(), "blobs"); }
  static File blobFile(Blob b) { return new File(blobsDir(), Long.toString(b.id)); }

  // ---------------------------------------------------------------- persistence
  private synchronized void ensureLoaded() {
    if (mLoaded) return;
    mLoaded = true;
    byte[] data = read(new File(root(), "blobs.dat"));
    if (data != null) {
      Parcel p = Parcel.obtain();
      try {
        p.unmarshall(data, 0, data.length);
        p.setDataPosition(0);
        if (p.readInt() == 1) {
          for (int n = p.readInt(); n > 0; n--) {
            Blob b = new Blob();
            b.id = p.readLong();
            b.handle = BlobHandle.CREATOR.createFromParcel(p);
            p.readStringList(b.committers);
            p.readStringList(b.allowed);
            b.publicAccess = p.readInt() != 0;
            b.sameSignature = p.readInt() != 0;
            for (int m = p.readInt(); m > 0; m--) {
              String pkg = p.readString();
              Lease l = new Lease();
              l.expiryMs = p.readLong();
              l.descriptionResId = p.readInt();
              l.description = p.readCharSequence();
              b.leases.put(pkg, l);
            }
            if (blobFile(b).exists()) mBlobs.add(b);
          }
        }
      } catch (RuntimeException e) {
        Log.w(TAG, "Unable to read the blobs", e);
      } finally {
        p.recycle();
      }
    }
    data = read(new File(root(), "sessions.dat"));
    if (data != null) {
      Parcel p = Parcel.obtain();
      try {
        p.unmarshall(data, 0, data.length);
        p.setDataPosition(0);
        if (p.readInt() == 1) {
          for (int n = p.readInt(); n > 0; n--) {
            Session s = new Session();
            s.id = p.readLong();
            s.handle = BlobHandle.CREATOR.createFromParcel(p);
            s.owner = p.readString();
            s.closed = true;   // a session outlives its process closed
            p.readStringList(s.allowed);
            for (int i = 0; i < s.allowed.size(); i++) s.allowedCerts.add(p.createByteArray());
            s.sameSignature = p.readInt() != 0;
            s.publicAccess = p.readInt() != 0;
            mSessions.put(s.id, s);
          }
        }
      } catch (RuntimeException e) {
        Log.w(TAG, "Unable to read the sessions", e);
      } finally {
        p.recycle();
      }
    }
  }
  private static byte[] read(File f) {
    if (!f.exists()) return null;
    try (FileInputStream in = new FileInputStream(f)) { return in.readAllBytes(); } catch (IOException e) { return null; }
  }
  private static void write(File f, Parcel p) {
    try {
      File dir = f.getParentFile();
      if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("can't create " + dir);
      try (FileOutputStream out = new FileOutputStream(f)) { out.write(p.marshall()); }
    } catch (IOException e) {
      Log.w(TAG, "Unable to write " + f, e);
    }
  }
  private synchronized void saveBlobs() {
    Parcel p = Parcel.obtain();
    p.writeInt(1);
    p.writeInt(mBlobs.size());
    for (Blob b : mBlobs) {
      p.writeLong(b.id);
      b.handle.writeToParcel(p, 0);
      p.writeStringList(b.committers);
      p.writeStringList(b.allowed);
      p.writeInt(b.publicAccess ? 1 : 0);
      p.writeInt(b.sameSignature ? 1 : 0);
      p.writeInt(b.leases.size());
      for (Map.Entry<String, Lease> e : b.leases.entrySet()) {
        p.writeString(e.getKey());
        p.writeLong(e.getValue().expiryMs);
        p.writeInt(e.getValue().descriptionResId);
        p.writeCharSequence(e.getValue().description);
      }
    }
    write(new File(root(), "blobs.dat"), p);
    p.recycle();
  }
  private synchronized void saveSessions() {
    Parcel p = Parcel.obtain();
    p.writeInt(1);
    p.writeInt(mSessions.size());
    for (Session s : mSessions.values()) {
      p.writeLong(s.id);
      s.handle.writeToParcel(p, 0);
      p.writeString(s.owner);
      p.writeStringList(s.allowed);
      for (byte[] c : s.allowedCerts) p.writeByteArray(c);
      p.writeInt(s.sameSignature ? 1 : 0);
      p.writeInt(s.publicAccess ? 1 : 0);
    }
    write(new File(root(), "sessions.dat"), p);
    p.recycle();
  }

  // ---------------------------------------------------------------- blobs
  /** drops the blobs past their expiry, and leases past theirs (the service's idle maintenance) */
  private void maintainLocked() {
    long now = System.currentTimeMillis();
    boolean changed = false;
    for (int i = mBlobs.size() - 1; i >= 0; i--) {
      Blob b = mBlobs.get(i);
      changed |= b.leases.values().removeIf(l -> l.expiryMs != 0 && l.expiryMs <= now);
      if (b.handle.getExpiryTimeMillis() != 0 && b.handle.getExpiryTimeMillis() <= now) {
        blobFile(b).delete();
        mBlobs.remove(i);
        changed = true;
      }
    }
    if (changed) saveBlobs();
  }
  private Blob findLocked(BlobHandle h) {
    for (Blob b : mBlobs) if (b.handle.equals(h)) return b;
    return null;
  }
  private boolean accessibleLocked(Blob b, String pkg) {
    // (the same signature: every package of the device's, which has one signer)
    return b.publicAccess || b.sameSignature || b.committers.contains(pkg) || b.allowed.contains(pkg);
  }
  private Blob accessibleBlobLocked(BlobHandle h, String pkg) {
    ensureLoaded();
    maintainLocked();
    Blob b = findLocked(h);
    if (b == null || !accessibleLocked(b, pkg)) {
      throw new SecurityException("Caller not allowed to access " + h + "; callingUid=" + android.os.Process.myUid() + ", callingPackage=" + pkg);
    }
    return b;
  }

  private int commitLocked(Session s) {
    File f = s.file();
    byte[] digest;
    try (FileInputStream in = new FileInputStream(f)) {
      MessageDigest md = MessageDigest.getInstance("SHA-256");
      byte[] buf = new byte[8192];
      for (int n; (n = in.read(buf)) > 0; ) md.update(buf, 0, n);
      digest = md.digest();
    } catch (IOException | a2w.jdk.NoSuchAlgorithmException e) {
      f.delete();
      return BlobStoreManager.COMMIT_RESULT_ERROR;
    }
    if (!Arrays.equals(digest, s.handle.getSha256Digest())) {
      Log.e(TAG, "Digest of the data (" + android.util.Base64.encodeToString(digest, android.util.Base64.NO_WRAP)
          + ") didn't match the given BlobHandle.digest");
      f.delete();
      return BlobStoreManager.COMMIT_RESULT_ERROR;
    }
    maintainLocked();
    Blob b = findLocked(s.handle);
    if (b == null) {
      b = new Blob();
      b.id = newId();
      b.handle = s.handle;
      File dest = blobFile(b);
      dest.getParentFile().mkdirs();
      if (!f.renameTo(dest)) {
        f.delete();
        return BlobStoreManager.COMMIT_RESULT_ERROR;
      }
      mBlobs.add(b);
    } else {
      f.delete();   // the same data is stored already
    }
    if (!b.committers.contains(s.owner)) b.committers.add(s.owner);
    for (String pkg : s.allowed) if (!b.allowed.contains(pkg)) b.allowed.add(pkg);
    b.publicAccess |= s.publicAccess;
    b.sameSignature |= s.sameSignature;
    saveBlobs();
    return BlobStoreManager.COMMIT_RESULT_SUCCESS;
  }

  private long newId() {
    long id;
    do { id = mRandom.nextLong() & Long.MAX_VALUE; } while (id == 0 || mSessions.containsKey(id) || blobId(id));
    return id;
  }
  private boolean blobId(long id) {
    for (Blob b : mBlobs) if (b.id == id) return true;
    return false;
  }

  // ---------------------------------------------------------------- IBlobStoreManager
  @Override public synchronized long createSession(BlobHandle handle, String packageName) {
    ensureLoaded();
    java.util.Objects.requireNonNull(handle, "blobHandle must not be null");
    int count = 0;
    for (Session s : mSessions.values()) if (s.owner.equals(packageName)) count++;
    if (count >= MAX_ACTIVE_SESSIONS) {
      throw new ParcelableException(new LimitExceededException("Too many active sessions for the caller: " + count));
    }
    Session s = new Session();
    s.id = newId();
    s.handle = handle;
    s.owner = packageName;
    mSessions.put(s.id, s);
    saveSessions();
    return s.id;
  }
  @Override public synchronized IBlobStoreSession openSession(long sessionId, String packageName) {
    ensureLoaded();
    if (sessionId <= 0) throw new IllegalArgumentException("sessionId must be positive: " + sessionId);
    Session s = mSessions.get(sessionId);
    if (s == null || !s.owner.equals(packageName)) throw new SecurityException("Session not found: " + sessionId);
    s.closed = false;
    return s;
  }
  @Override public synchronized ParcelFileDescriptor openBlob(BlobHandle handle, String packageName) {
    Blob b = accessibleBlobLocked(handle, packageName);
    try {
      return ParcelFileDescriptor.open(blobFile(b), ParcelFileDescriptor.MODE_READ_ONLY);
    } catch (IOException e) {
      throw new ParcelableException(e);
    }
  }
  @Override public synchronized void abandonSession(long sessionId, String packageName) {
    ensureLoaded();
    if (sessionId <= 0) throw new IllegalArgumentException("sessionId must be positive: " + sessionId);
    Session s = mSessions.get(sessionId);
    if (s == null || !s.owner.equals(packageName)) throw new SecurityException("Session not found: " + sessionId);
    s.abandon();
  }
  @Override public synchronized void acquireLease(BlobHandle handle, int descriptionResId, CharSequence description,
      long leaseExpiryTimeMillis, String packageName) {
    if (description != null && description.length() > LEASE_DESC_CHAR_LIMIT) description = description.subSequence(0, (int) LEASE_DESC_CHAR_LIMIT);
    if (leaseExpiryTimeMillis < 0) throw new IllegalArgumentException("leaseExpiryTimeMillis must not be negative");
    Blob b = accessibleBlobLocked(handle, packageName);
    long blobExpiry = handle.getExpiryTimeMillis();
    if (blobExpiry != 0 && leaseExpiryTimeMillis != 0 && leaseExpiryTimeMillis > blobExpiry) {
      throw new IllegalArgumentException("Lease expiry cannot be later than blobs expiry time");
    }
    if (!b.leases.containsKey(packageName) && blobFile(b).length() > remainingQuotaLocked(packageName)) {
      throw new ParcelableException(new LimitExceededException("Total amount of data with an active lease is exceeding the max limit"));
    }
    Lease l = new Lease();
    l.expiryMs = leaseExpiryTimeMillis;
    l.descriptionResId = descriptionResId;
    l.description = description;
    b.leases.put(packageName, l);
    saveBlobs();
  }
  @Override public synchronized void releaseLease(BlobHandle handle, String packageName) {
    Blob b = accessibleBlobLocked(handle, packageName);
    if (b.leases.remove(packageName) != null) saveBlobs();
  }
  @Override public synchronized void releaseAllLeases(String packageName) {
    ensureLoaded();
    boolean changed = false;
    for (Blob b : mBlobs) changed |= b.leases.remove(packageName) != null;
    if (changed) saveBlobs();
  }
  private long remainingQuotaLocked(String packageName) {
    long total = new android.os.StatFs(android.os.Environment.getDataDirectory().getPath()).getTotalBytes();
    long limit = Math.max(TOTAL_BYTES_PER_APP_LIMIT_FLOOR, (long) (total * TOTAL_BYTES_PER_APP_LIMIT_FRACTION));
    long leased = 0;
    for (Blob b : mBlobs) if (b.leases.containsKey(packageName)) leased += blobFile(b).length();
    return Math.max(0, limit - leased);
  }
  @Override public synchronized long getRemainingLeaseQuotaBytes(String packageName) {
    ensureLoaded();
    maintainLocked();
    return remainingQuotaLocked(packageName);
  }
  @Override public void waitForIdle(RemoteCallback callback) { callback.sendResult(null); }
  @Override public synchronized List<BlobInfo> queryBlobsForUser(int userId) {
    ActivityThread.baseContext().enforceCallingOrSelfPermission("android.permission.ACCESS_BLOBS_ACROSS_USERS", "queryBlobsForUser");
    ensureLoaded();
    maintainLocked();
    ArrayList<BlobInfo> out = new ArrayList<>();
    for (Blob b : mBlobs) out.add(new BlobInfo(b.id, b.handle.getExpiryTimeMillis(), b.handle.getLabel(), blobFile(b).length(), leases(b)));
    return out;
  }
  @Override public synchronized void deleteBlob(long blobId) {
    ActivityThread.baseContext().enforceCallingOrSelfPermission("android.permission.ACCESS_BLOBS_ACROSS_USERS", "deleteBlob");
    ensureLoaded();
    for (int i = 0; i < mBlobs.size(); i++) {
      if (mBlobs.get(i).id == blobId) {
        blobFile(mBlobs.get(i)).delete();
        mBlobs.remove(i);
        saveBlobs();
        return;
      }
    }
  }
  @Override public synchronized List<BlobHandle> getLeasedBlobs(String packageName) {
    ensureLoaded();
    maintainLocked();
    ArrayList<BlobHandle> out = new ArrayList<>();
    for (Blob b : mBlobs) if (b.leases.containsKey(packageName)) out.add(b.handle);
    return out;
  }
  @Override public synchronized LeaseInfo getLeaseInfo(BlobHandle handle, String packageName) {
    Blob b = accessibleBlobLocked(handle, packageName);
    Lease l = b.leases.get(packageName);
    return l == null ? null : new LeaseInfo(packageName, l.expiryMs, l.descriptionResId, l.description);
  }
  private static List<LeaseInfo> leases(Blob b) {
    ArrayList<LeaseInfo> out = new ArrayList<>();
    for (Map.Entry<String, Lease> e : b.leases.entrySet()) {
      out.add(new LeaseInfo(e.getKey(), e.getValue().expiryMs, e.getValue().descriptionResId, e.getValue().description));
    }
    return out;
  }
}
