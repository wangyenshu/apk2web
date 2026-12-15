package android.content.res;

import android.content.res.loader.AssetsProvider;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import a2w.jdk.FileDescriptor;
import a2w.jdk.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import a2w.jdk.util.zip.ZipInputStream;

/**
 * (hidden; AOSP's ApkAssets for resource loaders) one source of a ResourcesProvider: an APK's resource table and
 * files, a resources.arsc alone, a directory, a fabricated overlay, or only an AssetsProvider. The page reads the
 * table's simple values (a2w.ResTable); its files are read from the APK or directory, the AssetsProvider first.
 */
public final class ApkAssets {
  public static final int PROPERTY_SYSTEM = 1 << 0;
  public static final int PROPERTY_DYNAMIC = 1 << 1;
  public static final int PROPERTY_LOADER = 1 << 2;
  public static final int PROPERTY_OVERLAY = 1 << 3;
  public static final int PROPERTY_DISABLE_INCREMENTAL_HARDENING = 1 << 4;
  public static final int PROPERTY_ONLY_OVERLAYABLES = 1 << 5;

  private final String mName;
  private final a2w.ResTable mTable;
  private final Map<String, byte[]> mFiles;
  private final File mDir;
  private final AssetsProvider mAssets;
  private boolean mClosed;

  private ApkAssets(String name, a2w.ResTable table, Map<String, byte[]> files, File dir, AssetsProvider assets) {
    mName = name;
    mTable = table == null ? new a2w.ResTable() : table;
    mFiles = files;
    mDir = dir;
    mAssets = assets;
  }

  private static byte[] read(InputStream in) throws IOException {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    byte[] buf = new byte[16384];
    for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
    return out.toByteArray();
  }
  private static byte[] read(FileDescriptor fd, long offset, long length) throws IOException {
    byte[] all = read(new FileInputStream(fd));
    if (offset < 0 && length < 0) return all;
    int from = (int) Math.max(0, offset), to = length < 0 ? all.length : (int) Math.min(all.length, from + length);
    return java.util.Arrays.copyOfRange(all, from, to);
  }
  private static Map<String, byte[]> unzip(byte[] apk) throws IOException {
    Map<String, byte[]> m = new HashMap<>();
    try (ZipInputStream z = new ZipInputStream(new ByteArrayInputStream(apk))) {
      for (ZipEntry e; (e = z.getNextEntry()) != null; ) if (!e.isDirectory()) m.put(e.getName(), read(z));
    }
    if (m.isEmpty()) throw new IOException("Failed to load asset path (not an APK)");
    return m;
  }

  public static ApkAssets loadFromFd(FileDescriptor fd, String friendlyName, int flags, AssetsProvider assets) throws IOException {
    return loadFromFd(fd, friendlyName, -1, -1, flags, assets);
  }
  public static ApkAssets loadFromFd(FileDescriptor fd, String friendlyName, long offset, long length, int flags,
      AssetsProvider assets) throws IOException {
    Map<String, byte[]> files = unzip(read(fd, offset, length));
    return new ApkAssets(friendlyName, a2w.ResTable.parse(files.get("resources.arsc")), files, null, assets);
  }
  public static ApkAssets loadTableFromFd(FileDescriptor fd, String friendlyName, int flags, AssetsProvider assets) throws IOException {
    return loadTableFromFd(fd, friendlyName, -1, -1, flags, assets);
  }
  public static ApkAssets loadTableFromFd(FileDescriptor fd, String friendlyName, long offset, long length, int flags,
      AssetsProvider assets) throws IOException {
    byte[] arsc = read(fd, offset, length);
    if (arsc.length < 12 || (arsc[0] & 0xff) != 2 || arsc[1] != 0) throw new IOException("Failed to load resources table " + friendlyName);
    return new ApkAssets(friendlyName, a2w.ResTable.parse(arsc), new HashMap<>(), null, assets);
  }
  /** an APK file or a directory with a resources.arsc and its files */
  public static ApkAssets loadFromPath(String path, int flags, AssetsProvider assets) throws IOException {
    File f = new File(path);
    if (f.isDirectory()) {
      File arsc = new File(f, "resources.arsc");
      a2w.ResTable t = arsc.isFile() ? a2w.ResTable.parse(read(new FileInputStream(arsc))) : new a2w.ResTable();
      return new ApkAssets(path, t, new HashMap<>(), f, assets);
    }
    if (!f.isFile()) throw new IOException("Failed to load asset path " + path);
    Map<String, byte[]> files = unzip(read(new FileInputStream(f)));
    return new ApkAssets(path, a2w.ResTable.parse(files.get("resources.arsc")), files, null, assets);
  }
  public static ApkAssets loadEmptyForLoader(int flags, AssetsProvider assets) {
    return new ApkAssets("empty", new a2w.ResTable(), new HashMap<>(), null, assets);
  }
  /** a fabricated overlay: its values by the ids the idmap resolved (com.android.internal.content.om.OverlayManagerImpl) */
  public static ApkAssets loadOverlayFromPath(String idmapPath, int flags) throws IOException {
    a2w.ResTable t = new a2w.ResTable();
    Map<String, byte[]> files = new HashMap<>();
    com.android.internal.content.om.OverlayManagerImpl.readOverlay(idmapPath, t, files);
    return new ApkAssets(idmapPath, t, files, null, null);
  }

  /** the value of a resource the source has, for the device's configuration; null when it has none */
  public a2w.ResTable.Value value(int id, Configuration c, int dpi) {
    if (mClosed) return null;
    return mTable.best(id, c, dpi, android.os.Build.VERSION.SDK_INT);
  }
  /** a file of the source (res/..., assets/...): the AssetsProvider's first, then the APK's or the directory's */
  public byte[] file(String path) throws IOException {
    if (mClosed) return null;
    if (mAssets != null) {
      AssetFileDescriptor afd = mAssets.loadAssetFd(path, AssetManager.ACCESS_STREAMING);
      if (afd != null) {
        try (InputStream in = afd.createInputStream()) {
          byte[] all = read(in);
          long len = afd.getDeclaredLength();
          return len >= 0 && len < all.length ? java.util.Arrays.copyOf(all, (int) len) : all;
        }
      }
    }
    if (mFiles != null && mFiles.containsKey(path)) return mFiles.get(path);
    if (mDir != null) {
      File f = new File(mDir, path);
      if (f.isFile()) return read(new FileInputStream(f));
    }
    return null;
  }
  public String getDebugName() { return mName; }
  public boolean isUpToDate() { return true; }
  public void close() { mClosed = true; }
  @Override public String toString() { return "ApkAssets{path=" + mName + "}"; }
}
