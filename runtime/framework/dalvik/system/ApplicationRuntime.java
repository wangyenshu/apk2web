package dalvik.system;

/** dalvik.system.ApplicationRuntime: what the runtime tells of the app's code. */
public final class ApplicationRuntime {
  private ApplicationRuntime() {}
  /** the base APK's code: translated ahead of time into the page's code, so verified and fully compiled */
  public static DexFile.OptimizationInfo getBaseApkOptimizationInfo() { return DexFile.OptimizationInfo.PAGE; }
}
