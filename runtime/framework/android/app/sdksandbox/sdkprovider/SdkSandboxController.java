// The SDK sandbox's controller (AOSP's API): it answers only in an SDK's context inside the sandbox
// (a SandboxedSdkContext), which the page never makes, so each call fails as AOSP's does outside one.
package android.app.sdksandbox.sdkprovider;

import android.app.sdksandbox.AppOwnedSdkSandboxInterface;
import android.app.sdksandbox.LoadSdkException;
import android.app.sdksandbox.SandboxedSdk;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.IBinder;
import android.os.OutcomeReceiver;
import java.util.List;
import java.util.concurrent.Executor;

public class SdkSandboxController {
  public static final String SDK_SANDBOX_CONTROLLER_SERVICE = "sdk_sandbox_controller_service";
  private Context mContext;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SdkSandboxController(a2w.Hidden hidden) { }
  /** @hide */
  public SdkSandboxController(Context context) { mContext = context; }
  /** @hide */
  public SdkSandboxController initialize(Context context) {
    mContext = context;
    return this;
  }

  private void enforceSandboxedSdkContextInitialization() {
    throw new UnsupportedOperationException("Only available from the context obtained by calling "
        + "android.app.sdksandbox.SandboxedSdkProvider#getContext()");
  }

  public List<AppOwnedSdkSandboxInterface> getAppOwnedSdkSandboxInterfaces() {
    enforceSandboxedSdkContextInitialization();
    return null;
  }
  public List<SandboxedSdk> getSandboxedSdks() {
    enforceSandboxedSdkContextInitialization();
    return null;
  }
  public void loadSdk(String sdkName, Bundle params, Executor executor, OutcomeReceiver<SandboxedSdk, LoadSdkException> receiver) {
    enforceSandboxedSdkContextInitialization();
  }
  public SharedPreferences getClientSharedPreferences() {
    enforceSandboxedSdkContextInitialization();
    return null;
  }
  public IBinder registerSdkSandboxActivityHandler(SdkSandboxActivityHandler sdkSandboxActivityHandler) {
    enforceSandboxedSdkContextInitialization();
    return null;
  }
  public void unregisterSdkSandboxActivityHandler(SdkSandboxActivityHandler sdkSandboxActivityHandler) {
    enforceSandboxedSdkContextInitialization();
  }
  public String getClientPackageName() {
    enforceSandboxedSdkContextInitialization();
    return null;
  }
  public void registerSdkSandboxClientImportanceListener(Executor executor, SdkSandboxClientImportanceListener listener) {
    enforceSandboxedSdkContextInitialization();
  }
  public void unregisterSdkSandboxClientImportanceListener(SdkSandboxClientImportanceListener listener) {
    enforceSandboxedSdkContextInitialization();
  }
}
