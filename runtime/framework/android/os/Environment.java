package android.os;

import java.io.File;

public class Environment {
  public static final String MEDIA_BAD_REMOVAL = "bad_removal";
  public static final String MEDIA_CHECKING = "checking";
  public static final String MEDIA_EJECTING = "ejecting";
  public static final String MEDIA_NOFS = "nofs";
  public static final String MEDIA_UNKNOWN = "unknown";
  public static final String MEDIA_UNMOUNTABLE = "unmountable";
  public static final String MEDIA_MOUNTED = "mounted", MEDIA_REMOVED = "removed", MEDIA_UNMOUNTED = "unmounted",
      MEDIA_SHARED = "shared", MEDIA_MOUNTED_READ_ONLY = "mounted_ro";
  public static String DIRECTORY_DOWNLOADS = "Download", DIRECTORY_PICTURES = "Pictures", DIRECTORY_MUSIC = "Music", DIRECTORY_MOVIES = "Movies",
      DIRECTORY_DCIM = "DCIM", DIRECTORY_DOCUMENTS = "Documents", DIRECTORY_PODCASTS = "Podcasts", DIRECTORY_RINGTONES = "Ringtones",
      DIRECTORY_ALARMS = "Alarms", DIRECTORY_NOTIFICATIONS = "Notifications", DIRECTORY_AUDIOBOOKS = "Audiobooks", DIRECTORY_RECORDINGS = "Recordings", DIRECTORY_SCREENSHOTS = "Screenshots";
  public static File getExternalStorageDirectory() { return new File("/sdcard"); }
  public static File getDataDirectory() { return new File("/data"); }
  /** @hide a user's system configuration (the user's added and removed CA certificates live under it) */
  public static File getUserConfigDirectory(int userId) { return new File(new File(new File(getDataDirectory(), "misc"), "user"), Integer.toString(userId)); }
  public static File getRootDirectory() { return new File("/system"); }
  public static File getDownloadCacheDirectory() { return new File("/cache"); }
  public static File getExternalStoragePublicDirectory(String t) { return new File("/sdcard/" + t); }
  public static String getExternalStorageState() { return MEDIA_MOUNTED; }
  public static String getExternalStorageState(File path) { return MEDIA_MOUNTED; }
  public static String getStorageState(File path) { return MEDIA_MOUNTED; }
  public static boolean isExternalStorageRemovable() { return false; }
  public static boolean isExternalStorageEmulated() { return true; }
  public static boolean isExternalStorageRemovable(File path) { return false; }
  public static boolean isExternalStorageEmulated(File path) { return true; }
  /** the storage volumes' parent (/storage on a device; the page's shared storage is /sdcard) */
  public static File getStorageDirectory() { return new File("/storage"); }
  /** legacy storage (raw file access to shared storage): apps targeting below Q, as StorageManagerService decides */
  public static boolean isExternalStorageLegacy() {
    return android.content.pm.ApplicationInfo.app().targetSdkVersion < Build.VERSION_CODES.Q;
  }
  public static boolean isExternalStorageLegacy(File path) { return isExternalStorageLegacy(); }
  /** "all files access" (MANAGE_EXTERNAL_STORAGE): a special app access the user has not granted */
  public static boolean isExternalStorageManager() { return false; }
  public static boolean isExternalStorageManager(File path) { return false; }
  /** @hide whether the name is one of the standard shared directories */
  public static boolean isStandardDirectory(String dir) {
    for (String d : new String[] {DIRECTORY_MUSIC, DIRECTORY_PODCASTS, DIRECTORY_RINGTONES, DIRECTORY_ALARMS, DIRECTORY_NOTIFICATIONS,
        DIRECTORY_PICTURES, DIRECTORY_MOVIES, DIRECTORY_DOWNLOADS, DIRECTORY_DCIM, DIRECTORY_DOCUMENTS, DIRECTORY_AUDIOBOOKS, DIRECTORY_RECORDINGS})
      if (d.equals(dir)) return true;
    return false;
  }
}
