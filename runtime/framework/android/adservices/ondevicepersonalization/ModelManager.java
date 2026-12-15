// android.adservices.ondevicepersonalization.ModelManager: inference by the platform's personalization service, which
// the page does not have: each run fails as AOSP's does when personalization is disabled.
package android.adservices.ondevicepersonalization;

import android.os.OutcomeReceiver;
import java.util.Objects;
import java.util.concurrent.Executor;

public class ModelManager {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public ModelManager(a2w.Hidden hidden) { }
  public void run(InferenceInput input, Executor executor, OutcomeReceiver<InferenceOutput, Exception> receiver) {
    Objects.requireNonNull(input);
    Objects.requireNonNull(executor);
    Objects.requireNonNull(receiver);
    executor.execute(() -> receiver.onError(OnDevicePersonalizationManager.disabled()));
  }
}
