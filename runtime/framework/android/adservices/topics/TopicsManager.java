// From the Android SDK's declaration (tools/genapi.sh), moved here: AdServices on a device where its service is not
// available (the page has none, and SdkExtensions reports AD_SERVICES 0): each request's receiver gets the
// IllegalStateException AOSP's managers give when the service cannot be found.
package android.adservices.topics;

public final class TopicsManager {
  static final String EMPTY_SDK = "";
  static final boolean RECORD_OBSERVATION_DEFAULT = true;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public TopicsManager(a2w.Hidden hidden) { }
  public static android.adservices.topics.TopicsManager get(android.content.Context context) { return new TopicsManager((a2w.Hidden) null); }
  public void getTopics(android.adservices.topics.GetTopicsRequest getTopicsRequest, java.util.concurrent.Executor executor, android.os.OutcomeReceiver<android.adservices.topics.GetTopicsResponse, java.lang.Exception> callback) { java.util.Objects.requireNonNull(executor); java.util.Objects.requireNonNull(callback); executor.execute(() -> callback.onError(new IllegalStateException("Unable to find the service"))); }
}
