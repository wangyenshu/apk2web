// From the Android SDK's declaration (tools/genapi.sh), moved here: AdServices on a device where its service is not
// available (the page has none, and SdkExtensions reports AD_SERVICES 0): each request's receiver gets the
// IllegalStateException AOSP's managers give when the service cannot be found.
package android.adservices.customaudience;

public class TestCustomAudienceManager {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public TestCustomAudienceManager(a2w.Hidden hidden) { }
  public void overrideCustomAudienceRemoteInfo(android.adservices.customaudience.AddCustomAudienceOverrideRequest request, java.util.concurrent.Executor executor, android.os.OutcomeReceiver<java.lang.Object, java.lang.Exception> receiver) { java.util.Objects.requireNonNull(executor); java.util.Objects.requireNonNull(receiver); executor.execute(() -> receiver.onError(new IllegalStateException("Unable to find the service"))); }
  public void removeCustomAudienceRemoteInfoOverride(android.adservices.customaudience.RemoveCustomAudienceOverrideRequest request, java.util.concurrent.Executor executor, android.os.OutcomeReceiver<java.lang.Object, java.lang.Exception> receiver) { java.util.Objects.requireNonNull(executor); java.util.Objects.requireNonNull(receiver); executor.execute(() -> receiver.onError(new IllegalStateException("Unable to find the service"))); }
  public void resetAllCustomAudienceOverrides(java.util.concurrent.Executor executor, android.os.OutcomeReceiver<java.lang.Object, java.lang.Exception> receiver) { java.util.Objects.requireNonNull(executor); java.util.Objects.requireNonNull(receiver); executor.execute(() -> receiver.onError(new IllegalStateException("Unable to find the service"))); }
}
