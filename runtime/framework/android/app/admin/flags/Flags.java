package android.app.admin.flags;

/**
 * (not API) The device policy feature flags the ported classes read (AOSP's aconfig flags), at their Android 15
 * values: the headless single-user compatibility fix came later.
 */
public final class Flags {
  private Flags() {}
  public static boolean headlessSingleUserCompatibilityFix() { return false; }
}
