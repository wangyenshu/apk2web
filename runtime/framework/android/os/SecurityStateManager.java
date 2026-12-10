// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.os;

public class SecurityStateManager {
  public static final java.lang.String KEY_KERNEL_VERSION = "kernel_version";
  public static final java.lang.String KEY_SYSTEM_SPL = "system_spl";
  public static final java.lang.String KEY_VENDOR_SPL = "vendor_spl";
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SecurityStateManager(a2w.Hidden hidden) { }
  public android.os.Bundle getGlobalSecurityState() { Bundle b = new Bundle();
    b.putString(KEY_SYSTEM_SPL, Build.VERSION.SECURITY_PATCH);
    b.putString(KEY_VENDOR_SPL, Build.VERSION.SECURITY_PATCH);
    b.putString(KEY_KERNEL_VERSION, System.getProperty("os.version", "3.4.0"));
    return b; }
}
