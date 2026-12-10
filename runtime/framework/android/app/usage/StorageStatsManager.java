package android.app.usage;

import a2w.jdk.util.UUID;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.StatFs;
import android.os.UserHandle;
import android.os.storage.StorageManager;
import java.io.File;
import java.io.IOException;

/**
 * android.app.usage.StorageStatsManager: the one storage device (StorageManager.UUID_DEFAULT) sized by StatFs, and
 * the app's own usage from its directories in the virtual file system (code is the app's files under its code path).
 * Other packages, uids and users need the usage access the user grants in settings: SecurityException, as on Android.
 */
public class StorageStatsManager {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public StorageStatsManager(a2w.Hidden hidden) { }

  private static void checkUuid(UUID uuid) throws IOException {
    if (uuid == null) throw new NullPointerException();
    if (!StorageManager.UUID_DEFAULT.equals(uuid)) throw new IOException("Failed to find storage device for UUID " + uuid);
  }

  private static StatFs fs() { return new StatFs(android.os.Environment.getDataDirectory().getPath()); }

  public long getTotalBytes(UUID storageUuid) throws IOException {
    checkUuid(storageUuid);
    StatFs s = fs();
    return s.getBlockCountLong() * s.getBlockSizeLong();
  }

  public long getFreeBytes(UUID storageUuid) throws IOException {
    checkUuid(storageUuid);
    StatFs s = fs();
    return s.getAvailableBlocksLong() * s.getBlockSizeLong();
  }

  private static long size(File f) {
    if (f == null || !f.exists()) return 0;
    if (f.isFile()) return f.length();
    long s = 0;
    File[] l = f.listFiles();
    if (l != null) for (File c : l) s += size(c);
    return s;
  }

  /** the app's bytes: data (its data directory and external files, caches included), caches, external caches */
  private static StorageStats own() {
    Context c = android.app.ActivityThread.currentApplication();
    StorageStats st = new StorageStats();
    if (c == null) return st;
    File cache = c.getCacheDir(), code = c.getCodeCacheDir(), extCache = c.getExternalCacheDir();
    st.cacheBytes = size(cache) + size(code) + size(extCache);
    st.externalCacheBytes = size(extCache);
    File ext = c.getExternalFilesDir(null);
    st.dataBytes = size(c.getDataDir()) + (ext == null ? 0 : size(ext.getParentFile()));
    String apk = c.getApplicationInfo() == null ? null : c.getApplicationInfo().sourceDir;
    st.codeBytes = apk == null ? 0 : size(new File(apk));
    return st;
  }

  public StorageStats queryStatsForPackage(UUID storageUuid, String packageName, UserHandle user)
      throws PackageManager.NameNotFoundException, IOException {
    checkUuid(storageUuid);
    Context c = android.app.ActivityThread.currentApplication();
    if (c != null && c.getPackageName().equals(packageName) && (user == null || user.equals(android.os.Process.myUserHandle()))) return own();
    if (c != null) c.getPackageManager().getPackageInfo(packageName, 0);   // NameNotFoundException for one not installed
    throw new SecurityException("Permission Denial: package " + packageName + " belongs to another app");
  }

  public StorageStats queryStatsForUid(UUID storageUuid, int uid) throws IOException {
    checkUuid(storageUuid);
    if (uid == android.os.Process.myUid()) return own();
    throw new SecurityException("Permission Denial: uid " + uid + " belongs to another app");
  }

  public StorageStats queryStatsForUser(UUID storageUuid, UserHandle user) throws IOException {
    checkUuid(storageUuid);
    throw new SecurityException("Permission Denial: the user's storage statistics need usage access");
  }

  public ExternalStorageStats queryExternalStatsForUser(UUID storageUuid, UserHandle user) throws IOException {
    checkUuid(storageUuid);
    throw new SecurityException("Permission Denial: the user's storage statistics need usage access");
  }
}
