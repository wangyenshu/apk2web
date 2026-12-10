package dalvik.system;

/** dalvik.system.DexFile: names the APK; classes come from the page. */
public final class DexFile {
  private final String name;
  public DexFile(java.io.File file) throws java.io.IOException { name = file.getPath(); }
  public DexFile(String fileName) throws java.io.IOException { name = fileName; }
  public static DexFile loadDex(String sourcePathName, String outputPathName, int flags) throws java.io.IOException { return new DexFile(sourcePathName); }
  public String getName() { return name; }
  public void close() {}
  public Class<?> loadClass(String name, ClassLoader loader) { try { return a2w.Reflection.forName(name.replace('/', '.')); } catch (ClassNotFoundException e) { return null; } }
  public java.util.Enumeration<String> entries() { return java.util.Collections.enumeration(java.util.Arrays.asList(a2w.Reflection.classNames())); }
  public static boolean isDexOptNeeded(String fileName) { return false; }

  /** (hidden) a dex file's state: the app's code is translated into the page's code ahead of time ("speed") */
  public static OptimizationInfo getDexFileOptimizationInfo(String fileName, String instructionSet) { return OptimizationInfo.PAGE; }

  /** how far a dex file's code is verified and compiled (its compiler filter and the reason for it) */
  public static final class OptimizationInfo {
    static final OptimizationInfo PAGE = new OptimizationInfo("speed", "install");
    private final String status, reason;
    private OptimizationInfo(String status, String reason) { this.status = status; this.reason = reason; }
    /** @hide */
    public String getStatus() { return status; }
    /** @hide */
    public String getReason() { return reason; }
    public boolean isVerified() { return isOptimized() || "verify".equals(status); }
    public boolean isOptimized() { return "speed".equals(status) || "speed-profile".equals(status) || "everything".equals(status); }
    public boolean isFullyCompiled() { return "speed".equals(status) || "everything".equals(status); }
  }
}
