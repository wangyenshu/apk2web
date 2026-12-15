// From the Android SDK's declaration (tools/genapi.sh), moved here: AOSP's SdkExtensions (packages/modules/
// SdkExtensions), with the extension versions of the framework the runtime implements.
package android.os.ext;

import android.os.Build;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public class SdkExtensions {
  public static final int AD_SERVICES = 1000000;
  /**
   * the SDK extension level of Android 15's release (13), for each SDK the page answers as (none above the app's
   * Build.VERSION.SDK_INT); AdServices is not provided, so its extension is 0
   */
  private static final int EXTENSION_LEVEL = 13;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SdkExtensions(a2w.Hidden hidden) { }

  public static int getExtensionVersion(int extension) {
    if (extension < Build.VERSION_CODES.R) throw new IllegalArgumentException("not a valid extension: " + extension);
    if (extension == AD_SERVICES) return 0;
    if (extension > Build.VERSION_CODES.VANILLA_ICE_CREAM) return 0;
    return extension <= Build.VERSION.SDK_INT ? EXTENSION_LEVEL : 0;
  }

  public static Map<Integer, Integer> getAllExtensionVersions() {
    Map<Integer, Integer> m = new HashMap<>();
    for (int sdk = Build.VERSION_CODES.R; sdk <= Build.VERSION_CODES.VANILLA_ICE_CREAM; sdk++) {
      if (sdk <= Build.VERSION.SDK_INT) m.put(sdk, EXTENSION_LEVEL);
    }
    m.put(AD_SERVICES, 0);
    return Collections.unmodifiableMap(m);
  }
}
