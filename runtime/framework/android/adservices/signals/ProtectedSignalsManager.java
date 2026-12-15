// From the Android SDK's declaration (tools/genapi.sh), moved here: AdServices on a device where its service is not
// available (the page has none, and SdkExtensions reports AD_SERVICES 0): each request's receiver gets the
// IllegalStateException AOSP's managers give when the service cannot be found.
package android.adservices.signals;

public class ProtectedSignalsManager {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public ProtectedSignalsManager(a2w.Hidden hidden) { }
  public static android.adservices.signals.ProtectedSignalsManager get(android.content.Context context) { return new ProtectedSignalsManager((a2w.Hidden) null); }
  public void updateSignals(android.adservices.signals.UpdateSignalsRequest updateSignalsRequest, java.util.concurrent.Executor executor, android.os.OutcomeReceiver<java.lang.Object, java.lang.Exception> receiver) { java.util.Objects.requireNonNull(executor); java.util.Objects.requireNonNull(receiver); executor.execute(() -> receiver.onError(new IllegalStateException("Unable to find the service"))); }
}
