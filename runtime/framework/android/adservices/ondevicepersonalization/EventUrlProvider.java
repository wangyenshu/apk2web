// android.adservices.ondevicepersonalization.EventUrlProvider: event tracking URLs the platform's personalization
// service mints for a request; the page has no such service, so none can be made.
package android.adservices.ondevicepersonalization;

import android.net.Uri;
import android.os.PersistableBundle;
import java.util.Objects;

public class EventUrlProvider {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public EventUrlProvider(a2w.Hidden hidden) { }
  public Uri createEventTrackingUrlWithResponse(PersistableBundle eventParams, byte[] responseData, String mimeType) {
    Objects.requireNonNull(eventParams);
    throw new IllegalStateException(OnDevicePersonalizationManager.DISABLED_MESSAGE);
  }
  public Uri createEventTrackingUrlWithRedirect(PersistableBundle eventParams, Uri destinationUrl) {
    Objects.requireNonNull(eventParams);
    throw new IllegalStateException(OnDevicePersonalizationManager.DISABLED_MESSAGE);
  }
}
