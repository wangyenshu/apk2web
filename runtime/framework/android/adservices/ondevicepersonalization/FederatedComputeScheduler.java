// android.adservices.ondevicepersonalization.FederatedComputeScheduler: federated training jobs the platform's
// personalization service runs; the page has no such service, so jobs cannot be scheduled.
package android.adservices.ondevicepersonalization;

public class FederatedComputeScheduler {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public FederatedComputeScheduler(a2w.Hidden hidden) { }
  public void cancel(android.adservices.ondevicepersonalization.FederatedComputeInput input) { java.util.Objects.requireNonNull(input); throw new IllegalStateException(OnDevicePersonalizationManager.DISABLED_MESSAGE); }
  public void schedule(android.adservices.ondevicepersonalization.FederatedComputeScheduler.Params params, android.adservices.ondevicepersonalization.FederatedComputeInput input) { java.util.Objects.requireNonNull(params); java.util.Objects.requireNonNull(input); throw new IllegalStateException(OnDevicePersonalizationManager.DISABLED_MESSAGE); }

    public static class Params {
    /** (state of the property trainingInterval, not part of the API) */ public android.adservices.ondevicepersonalization.TrainingInterval a2w$trainingInterval;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Params(a2w.Hidden hidden) { }
    @a2w.Derived public Params(android.adservices.ondevicepersonalization.TrainingInterval trainingInterval) { this((a2w.Hidden) null); this.a2w$trainingInterval = trainingInterval; }
    @a2w.Derived public android.adservices.ondevicepersonalization.TrainingInterval getTrainingInterval() { return this.a2w$trainingInterval; }
  }
}
