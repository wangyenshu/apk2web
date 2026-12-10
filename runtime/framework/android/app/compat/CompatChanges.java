package android.app.compat;

import android.os.UserHandle;

/**
 * (hidden) Whether an app compatibility change applies to this app. AOSP's compat framework reads the changes'
 * annotations (enabled after or since a target SDK, or disabled); the runtime keeps those of the changes its ported
 * code checks, and treats any other change as enabled.
 */
public final class CompatChanges {
  private CompatChanges() {}
  /** change id, and the target SDK after which it is enabled */
  private static final long[][] ENABLED_AFTER = {
    {241766793L, android.os.Build.VERSION_CODES.TIRAMISU},   // TileService START_ACTIVITY_NEEDS_PENDING_INTENT
    {215656264L, android.os.Build.VERSION_CODES.S},   // SoftApConfiguration FORCE_MUTUAL_EXCLUSIVE_BSSID_MAC_RAMDONIZATION_SETTING
    {213289672L, android.os.Build.VERSION_CODES.S},   // SoftApConfiguration REMOVE_ZERO_FOR_TIMEOUT_SETTING
  };
  private static int targetSdk() {
    android.content.Context c = a2w.ActivityThread.baseContext();
    return c == null || c.getApplicationInfo() == null ? android.os.Build.VERSION.SDK_INT : c.getApplicationInfo().targetSdkVersion;
  }
  public static boolean isChangeEnabled(long changeId) {
    for (long[] c : ENABLED_AFTER) if (c[0] == changeId) return targetSdk() > c[1];
    return true;
  }
  public static boolean isChangeEnabled(long changeId, String packageName, UserHandle user) { return isChangeEnabled(changeId); }
  public static boolean isChangeEnabled(long changeId, int uid) { return isChangeEnabled(changeId); }
}
