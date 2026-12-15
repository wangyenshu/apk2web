// android.adservices.ondevicepersonalization.OnDevicePersonalizationManager: the page has no on-device
// personalization service, so requests fail as AOSP's do when personalization is disabled by the device's
// configuration.
package android.adservices.ondevicepersonalization;

public class OnDevicePersonalizationManager {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public OnDevicePersonalizationManager(a2w.Hidden hidden) { }
  /** @hide AOSP's message for STATUS_PERSONALIZATION_DISABLED */
  static final String DISABLED_MESSAGE = "Personalization disabled by device configuration.";
  /** @hide */
  static Exception disabled() {
    return new OnDevicePersonalizationException(OnDevicePersonalizationException.ERROR_PERSONALIZATION_DISABLED, DISABLED_MESSAGE);
  }
  public void execute(android.content.ComponentName service, android.os.PersistableBundle params, java.util.concurrent.Executor executor, android.os.OutcomeReceiver<android.adservices.ondevicepersonalization.OnDevicePersonalizationManager.ExecuteResult, java.lang.Exception> receiver) { java.util.Objects.requireNonNull(executor); java.util.Objects.requireNonNull(receiver); executor.execute(() -> receiver.onError(disabled())); }
  public void executeInIsolatedService(android.adservices.ondevicepersonalization.ExecuteInIsolatedServiceRequest request, java.util.concurrent.Executor executor, android.os.OutcomeReceiver<android.adservices.ondevicepersonalization.ExecuteInIsolatedServiceResponse, java.lang.Exception> receiver) { java.util.Objects.requireNonNull(executor); java.util.Objects.requireNonNull(receiver); executor.execute(() -> receiver.onError(disabled())); }
  public void requestSurfacePackage(android.adservices.ondevicepersonalization.SurfacePackageToken surfacePackageToken, android.os.IBinder surfaceViewHostToken, int displayId, int width, int height, java.util.concurrent.Executor executor, android.os.OutcomeReceiver<android.view.SurfaceControlViewHost.SurfacePackage, java.lang.Exception> receiver) { java.util.Objects.requireNonNull(executor); java.util.Objects.requireNonNull(receiver); executor.execute(() -> receiver.onError(disabled())); }

    public static class ExecuteResult {
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public ExecuteResult(a2w.Hidden hidden) { this(null, null); }
    private final SurfacePackageToken mSurfacePackageToken;
    private final byte[] mOutputData;
    /** @hide */
    ExecuteResult(SurfacePackageToken surfacePackageToken, byte[] outputData) {
      mSurfacePackageToken = surfacePackageToken;
      mOutputData = outputData;
    }
    public byte[] getOutputData() { return mOutputData; }
    public android.adservices.ondevicepersonalization.SurfacePackageToken getSurfacePackageToken() { return mSurfacePackageToken; }
  }
}
