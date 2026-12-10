package android.app;

/**
 * (not API) The android.app feature flags the ported classes read (AOSP's aconfig flags), at their Android 15
 * values: the modes API is in its SDK; the ranking map in shared memory and the lifetime extension refactor are not.
 */
public final class Flags {
  private Flags() {}
  public static boolean modesApi() { return true; }
  public static boolean rankingUpdateAshmem() { return false; }
  public static boolean lifetimeExtensionRefactor() { return false; }
}
