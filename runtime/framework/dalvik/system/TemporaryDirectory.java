// From the Android SDK's declaration (tools/genapi.sh), moved here: Dalvik's setting up of java.io.tmpdir (API 1-8).
package dalvik.system;

public class TemporaryDirectory {
  private static boolean configured;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public TemporaryDirectory(a2w.Hidden hidden) { }
  public TemporaryDirectory() { this((a2w.Hidden) null); }
  public static void setUpDirectory(java.lang.String baseDir) { setUpDirectory(new java.io.File(baseDir)); }
  /** makes baseDir/tmp the temporary directory (java.io.tmpdir), once */
  public static synchronized void setUpDirectory(java.io.File baseDir) {
    if (configured) {
      android.util.Log.w("TemporaryDirectory", "Temporary directory already configured to: " + System.getProperty("java.io.tmpdir"));
      return;
    }
    java.io.File dir = new java.io.File(baseDir, "tmp");
    if (dir.exists() ? !dir.isDirectory() : !dir.mkdirs()) {
      android.util.Log.w("TemporaryDirectory", "Unable to use temporary directory: " + dir);
      return;
    }
    System.setProperty("java.io.tmpdir", dir.getAbsolutePath());
    configured = true;
  }
}
