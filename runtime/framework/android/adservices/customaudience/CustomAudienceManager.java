// From the Android SDK's declaration (tools/genapi.sh), moved here: AdServices on a device where its service is not
// available (the page has none, and SdkExtensions reports AD_SERVICES 0): each request's receiver gets the
// IllegalStateException AOSP's managers give when the service cannot be found.
package android.adservices.customaudience;

public class CustomAudienceManager {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public CustomAudienceManager(a2w.Hidden hidden) { }
  public void fetchAndJoinCustomAudience(android.adservices.customaudience.FetchAndJoinCustomAudienceRequest fetchAndJoinCustomAudienceRequest, java.util.concurrent.Executor executor, android.os.OutcomeReceiver<java.lang.Object, java.lang.Exception> receiver) { java.util.Objects.requireNonNull(executor); java.util.Objects.requireNonNull(receiver); executor.execute(() -> receiver.onError(new IllegalStateException("Unable to find the service"))); }
  public static android.adservices.customaudience.CustomAudienceManager get(android.content.Context context) { return new CustomAudienceManager((a2w.Hidden) null); }
  public android.adservices.customaudience.TestCustomAudienceManager getTestCustomAudienceManager() { return new TestCustomAudienceManager((a2w.Hidden) null); }
  public void joinCustomAudience(android.adservices.customaudience.JoinCustomAudienceRequest joinCustomAudienceRequest, java.util.concurrent.Executor executor, android.os.OutcomeReceiver<java.lang.Object, java.lang.Exception> receiver) { java.util.Objects.requireNonNull(executor); java.util.Objects.requireNonNull(receiver); executor.execute(() -> receiver.onError(new IllegalStateException("Unable to find the service"))); }
  public void leaveCustomAudience(android.adservices.customaudience.LeaveCustomAudienceRequest leaveCustomAudienceRequest, java.util.concurrent.Executor executor, android.os.OutcomeReceiver<java.lang.Object, java.lang.Exception> receiver) { java.util.Objects.requireNonNull(executor); java.util.Objects.requireNonNull(receiver); executor.execute(() -> receiver.onError(new IllegalStateException("Unable to find the service"))); }
  public void scheduleCustomAudienceUpdate(android.adservices.customaudience.ScheduleCustomAudienceUpdateRequest request, java.util.concurrent.Executor executor, android.adservices.common.AdServicesOutcomeReceiver<java.lang.Object, java.lang.Exception> receiver) { java.util.Objects.requireNonNull(executor); java.util.Objects.requireNonNull(receiver); executor.execute(() -> receiver.onError(new IllegalStateException("Unable to find the service"))); }
}
