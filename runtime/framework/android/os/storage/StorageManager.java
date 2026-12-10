package android.os.storage;

import a2w.jdk.util.UUID;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.os.Process;
import android.os.StatFs;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.Executor;

/**
 * StorageManager, written for the runtime: one volume, the emulated primary shared storage (the virtual file system's
 * /sdcard), on the internal storage device (UUID_DEFAULT); allocatable bytes from StatFs; the app's cache size from its
 * cache directories; cache behaviors kept per directory. OBB images cannot be mounted (listeners hear
 * ERROR_COULD_NOT_MOUNT), and proxy file descriptors (appfuse) are not available.
 */
public class StorageManager {
    public static final String ACTION_CLEAR_APP_CACHE = "android.os.storage.action.CLEAR_APP_CACHE";
    public static final String ACTION_MANAGE_STORAGE = "android.os.storage.action.MANAGE_STORAGE";
    public static final String EXTRA_REQUESTED_BYTES = "android.os.storage.extra.REQUESTED_BYTES";
    public static final String EXTRA_UUID = "android.os.storage.extra.UUID";
    /** @hide */ public static final String UUID_PRIVATE_INTERNAL = null;
    /** @hide */ public static final String UUID_PRIMARY_PHYSICAL = "primary_physical";
    public static final UUID UUID_DEFAULT = UUID.fromString("41217664-9172-527a-b3d5-edabb50a7d69");
    /** @hide */ public static final UUID UUID_PRIMARY_PHYSICAL_ = UUID.fromString("0f95a519-dae7-5abf-9519-fbd6209e05fd");

    private static final HashSet<String> sCacheGroups = new HashSet<>(), sCacheTombstones = new HashSet<>();
    private final ArrayList<StorageVolumeCallback> mCallbacks = new ArrayList<>();
    private StorageVolume mPrimary;

    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public StorageManager(a2w.Hidden hidden) {}

    public static class StorageVolumeCallback {
        /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
        public StorageVolumeCallback(a2w.Hidden hidden) {}
        public StorageVolumeCallback() { this((a2w.Hidden) null); }
        public void onStateChanged(StorageVolume volume) {}
    }

    /** @hide */
    public static UUID convert(String uuid) {
        if (uuid == null) return UUID_DEFAULT;
        if (UUID_PRIMARY_PHYSICAL.equals(uuid)) return UUID_PRIMARY_PHYSICAL_;
        return UUID.fromString(uuid);
    }

    /** @hide */
    public static String convert(UUID storageUuid) {
        if (UUID_DEFAULT.equals(storageUuid)) return UUID_PRIVATE_INTERNAL;
        if (UUID_PRIMARY_PHYSICAL_.equals(storageUuid)) return UUID_PRIMARY_PHYSICAL;
        return storageUuid.toString();
    }

    private static Context context() {
        return android.app.ActivityThread.currentApplication();
    }

    private synchronized StorageVolume primary() {
        if (mPrimary == null) {
            File path = Environment.getExternalStorageDirectory();
            mPrimary = new StorageVolume("emulated;" + android.os.UserHandle.myUserId(), path, path, "Internal shared storage", true,
                false, true, false, false, 0, Process.myUserHandle(), null, null, Environment.MEDIA_MOUNTED);
        }
        return mPrimary;
    }

    public StorageVolume getPrimaryStorageVolume() { return primary(); }

    /** (hidden) the volumes, as an array */
    public StorageVolume[] getVolumeList() { return getStorageVolumes().toArray(new StorageVolume[0]); }

    public List<StorageVolume> getStorageVolumes() {
        List<StorageVolume> l = new ArrayList<>();
        l.add(primary());
        return l;
    }

    public List<StorageVolume> getStorageVolumesIncludingSharedProfiles() { return getStorageVolumes(); }

    public List<StorageVolume> getRecentStorageVolumes() { return getStorageVolumes(); }

    private static boolean onShared(File file) {
        String p;
        try {
            p = file.getCanonicalPath();
        } catch (IOException e) {
            p = file.getAbsolutePath();
        }
        String root = Environment.getExternalStorageDirectory().getAbsolutePath();
        return p.equals(root) || p.startsWith(root + "/") || p.startsWith("/storage/emulated/");
    }

    public StorageVolume getStorageVolume(File file) {
        if (onShared(file)) return primary();
        throw new IllegalStateException("No storage found for path " + file);
    }

    public StorageVolume getStorageVolume(Uri uri) {
        List<String> seg = uri.getPathSegments();
        String volumeName = "media".equals(uri.getAuthority()) && !seg.isEmpty() ? seg.get(0) : null;
        if ("external".equals(volumeName) || "external_primary".equals(volumeName)) return primary();
        throw new IllegalArgumentException("Unknown volume for " + uri);
    }

    public void registerStorageVolumeCallback(Executor executor, StorageVolumeCallback callback) {
        synchronized (mCallbacks) {
            mCallbacks.add(callback);
        }
    }

    public void unregisterStorageVolumeCallback(StorageVolumeCallback callback) {
        synchronized (mCallbacks) {
            mCallbacks.remove(callback);
        }
    }

    public UUID getUuidForPath(File path) throws IOException {
        if (path == null) throw new NullPointerException();
        File p = path;
        while (p != null && !p.exists()) p = p.getParentFile();
        if (p == null) throw new FileNotFoundException("Failed to find a storage device for " + path);
        return UUID_DEFAULT;
    }

    private static long available() {
        StatFs s = new StatFs(Environment.getDataDirectory().getPath());
        return (long) s.getAvailableBlocks() * s.getBlockSize();
    }

    private static long total() {
        StatFs s = new StatFs(Environment.getDataDirectory().getPath());
        return (long) s.getBlockCount() * s.getBlockSize();
    }

    public long getAllocatableBytes(UUID storageUuid) throws IOException {
        checkUuid(storageUuid);
        return available();
    }

    public void allocateBytes(UUID storageUuid, long bytes) throws IOException {
        checkUuid(storageUuid);
        long allocatable = available();
        if (bytes > allocatable) {
            throw new IOException("Failed to allocate " + bytes + " because only " + allocatable + " allocatable");
        }
    }

    /** grows the file to at least the given size (fallocate) */
    public void allocateBytes(a2w.jdk.FileDescriptor fd, long bytes) throws IOException {
        allocateBytes(UUID_DEFAULT, bytes);
        try {
            long size = android.system.Os.fstat(fd).st_size;
            if (size < bytes) android.system.Os.ftruncate(fd, bytes);
        } catch (android.system.ErrnoException e) {
            throw new IOException(e);
        }
    }

    public boolean isAllocationSupported(a2w.jdk.FileDescriptor fd) {
        try {
            return android.system.OsConstants.S_ISREG(android.system.Os.fstat(fd).st_mode);
        } catch (android.system.ErrnoException e) {
            return false;
        }
    }

    private static void checkUuid(UUID storageUuid) throws IOException {
        if (storageUuid == null) throw new NullPointerException();
        if (!UUID_DEFAULT.equals(storageUuid)) throw new IOException("Failed to find a storage device for " + storageUuid);
    }

    /** a twentieth of the device, as a modest quota for one app */
    public long getCacheQuotaBytes(UUID storageUuid) throws IOException {
        checkUuid(storageUuid);
        return total() / 20;
    }

    /** the sizes of the files in the app's cache directories */
    public long getCacheSizeBytes(UUID storageUuid) throws IOException {
        checkUuid(storageUuid);
        Context c = context();
        if (c == null) return 0;
        long size = size(c.getCacheDir()) + size(c.getCodeCacheDir());
        File ext = c.getExternalCacheDir();
        if (ext != null) size += size(ext);
        return size;
    }

    private static long size(File f) {
        if (f == null || !f.exists()) return 0;
        if (f.isFile()) return f.length();
        long s = 0;
        File[] l = f.listFiles();
        if (l != null) for (File c : l) s += size(c);
        return s;
    }

    private static String key(File path) throws IOException {
        if (!path.isDirectory()) throw new IOException("Cache behavior can only be set on directories");
        return path.getCanonicalPath();
    }

    public void setCacheBehaviorGroup(File path, boolean group) throws IOException {
        String k = key(path);
        synchronized (sCacheGroups) {
            if (group) sCacheGroups.add(k);
            else sCacheGroups.remove(k);
        }
    }

    public boolean isCacheBehaviorGroup(File path) throws IOException {
        String k = key(path);
        synchronized (sCacheGroups) {
            return sCacheGroups.contains(k);
        }
    }

    public void setCacheBehaviorTombstone(File path, boolean tombstone) throws IOException {
        String k = key(path);
        synchronized (sCacheGroups) {
            if (tombstone) sCacheTombstones.add(k);
            else sCacheTombstones.remove(k);
        }
    }

    public boolean isCacheBehaviorTombstone(File path) throws IOException {
        String k = key(path);
        synchronized (sCacheGroups) {
            return sCacheTombstones.contains(k);
        }
    }

    public boolean isCheckpointSupported() { return false; }

    /** the device's storage is encrypted (file-based encryption) */
    public boolean isEncrypted(File file) { return true; }

    public PendingIntent getManageSpaceActivityIntent(String packageName, int requestCode) {
        Context c = context();
        if (c == null || !c.getPackageName().equals(packageName)) {
            throw new SecurityException("Only the package itself or a holder of MANAGE_EXTERNAL_STORAGE may ask for its space activity");
        }
        String activity = c.getApplicationInfo().manageSpaceActivityName;
        if (activity == null) return null;
        Intent intent = new Intent(Intent.ACTION_DEFAULT).setClassName(packageName, activity);
        return PendingIntent.getActivity(c, requestCode, intent, PendingIntent.FLAG_ONE_SHOT | PendingIntent.FLAG_IMMUTABLE);
    }

    public boolean mountObb(String rawPath, String key, OnObbStateChangeListener listener) {
        if (rawPath == null) throw new NullPointerException("rawPath cannot be null");
        if (listener == null) throw new NullPointerException("listener cannot be null");
        if (!new File(rawPath).isFile()) throw new IllegalArgumentException("Couldn't read file: " + rawPath);
        new Handler(Looper.getMainLooper()).post(() -> listener.onObbStateChange(rawPath, OnObbStateChangeListener.ERROR_COULD_NOT_MOUNT));
        return true;
    }

    public boolean unmountObb(String rawPath, boolean force, OnObbStateChangeListener listener) {
        if (rawPath == null) throw new NullPointerException("rawPath cannot be null");
        if (listener == null) throw new NullPointerException("listener cannot be null");
        new Handler(Looper.getMainLooper()).post(() -> listener.onObbStateChange(rawPath, OnObbStateChangeListener.ERROR_NOT_MOUNTED));
        return true;
    }

    public boolean isObbMounted(String rawPath) {
        if (rawPath == null) throw new NullPointerException("rawPath cannot be null");
        return false;
    }

    public String getMountedObbPath(String rawPath) {
        if (rawPath == null) throw new NullPointerException("rawPath cannot be null");
        return null;
    }

    /**
     * The callback's content in a private file the descriptor opens: read through the callback when opened, written
     * back through it (with a sync) when a writable descriptor closes; the callback then hears it is released.
     */
    public ParcelFileDescriptor openProxyFileDescriptor(int mode, android.os.ProxyFileDescriptorCallback callback, Handler handler)
            throws IOException {
        java.util.Objects.requireNonNull(callback);
        java.util.Objects.requireNonNull(handler);
        if ((mode & ParcelFileDescriptor.MODE_CREATE) != 0 || (mode & ParcelFileDescriptor.MODE_TRUNCATE) != 0 || (mode & ParcelFileDescriptor.MODE_APPEND) != 0) {
            throw new IllegalArgumentException("Invalid mode " + mode);
        }
        java.io.File dir = new java.io.File(System.getProperty("java.io.tmpdir", "/data/local/tmp"), "proxyfd");
        dir.mkdirs();
        java.io.File f = java.io.File.createTempFile("proxy", ".bin", dir);
        boolean writable = (mode & ParcelFileDescriptor.MODE_WRITE_ONLY) != 0 || (mode & ParcelFileDescriptor.MODE_READ_WRITE) == ParcelFileDescriptor.MODE_READ_WRITE;
        try (java.io.FileOutputStream out = new java.io.FileOutputStream(f)) {
            if ((mode & ParcelFileDescriptor.MODE_WRITE_ONLY) == 0 || (mode & ParcelFileDescriptor.MODE_READ_WRITE) == ParcelFileDescriptor.MODE_READ_WRITE) {
                long size = callback.onGetSize();
                byte[] buf = new byte[65536];
                for (long off = 0; off < size; ) {
                    int n = callback.onRead(off, (int) Math.min(buf.length, size - off), buf);
                    if (n <= 0) break;
                    out.write(buf, 0, n);
                    off += n;
                }
            }
        } catch (android.system.ErrnoException e) {
            f.delete();
            throw new IOException(e.getMessage(), e);
        }
        return ParcelFileDescriptor.open(f, (mode & ParcelFileDescriptor.MODE_READ_WRITE) == ParcelFileDescriptor.MODE_READ_WRITE ? ParcelFileDescriptor.MODE_READ_WRITE : mode, handler, e -> {
            try {
                if (writable) {
                    byte[] data = java.nio.file.Files.readAllBytes(f.toPath());
                    for (int off = 0; off < data.length; ) {
                        int n = Math.min(65536, data.length - off);
                        byte[] chunk = java.util.Arrays.copyOfRange(data, off, off + n);
                        int w = callback.onWrite(off, n, chunk);
                        if (w <= 0) break;
                        off += w;
                    }
                    callback.onFsync();
                }
            } catch (IOException | android.system.ErrnoException err) {
                android.util.Log.w("StorageManager", "proxy write back failed", err);
            } finally {
                f.delete();
                callback.onRelease();
            }
        });
    }
}
