// From the Android SDK's declaration (tools/genapi.sh), moved here so the runtime can create it as a system service:
// AOSP's self-targeting path (an app's own fabricated overlays, OverlayManagerImpl), which is the one an app without
// the system's overlay permissions has.
package android.content.om;

import android.content.pm.PackageManager;
import com.android.internal.content.om.OverlayManagerImpl;
import java.io.IOException;
import java.util.List;

public class OverlayManager {
  private OverlayManagerImpl mImpl;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public OverlayManager(a2w.Hidden hidden) { }

  private synchronized OverlayManagerImpl impl() {
    if (mImpl == null) mImpl = new OverlayManagerImpl(android.app.ActivityThread.currentApplication());
    return mImpl;
  }
  public void commit(OverlayManagerTransaction transaction) {
    try {
      impl().commit(transaction);
    } catch (PackageManager.NameNotFoundException | IOException e) {
      throw new RuntimeException(e);
    }
  }
  public List<OverlayInfo> getOverlayInfosForTarget(String targetPackageName) {
    return impl().getOverlayInfosForTarget(targetPackageName);
  }
}
