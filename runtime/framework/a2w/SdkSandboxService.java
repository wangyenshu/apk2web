package a2w;

import android.app.sdksandbox.AppOwnedSdkSandboxInterface;
import android.app.sdksandbox.ILoadSdkCallback;
import android.app.sdksandbox.IRequestSurfacePackageCallback;
import android.app.sdksandbox.ISdkSandboxManager;
import android.app.sdksandbox.ISdkSandboxProcessDeathCallback;
import android.app.sdksandbox.ISharedPreferencesSyncCallback;
import android.app.sdksandbox.LoadSdkException;
import android.app.sdksandbox.SandboxLatencyInfo;
import android.app.sdksandbox.SandboxedSdk;
import android.app.sdksandbox.SdkSandboxManager;
import android.app.sdksandbox.SharedPreferencesUpdate;
import android.os.Bundle;
import android.os.IBinder;
import android.os.RemoteException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The runtime's SdkSandboxManagerService with the sandbox disabled (the page runs one process): runtime-enabled SDKs
 * cannot be loaded (the app uses its in-process SDKs, as when the sandbox is disabled), so there are no sandboxed
 * SDKs or surface packages; the app's own SDK interfaces are kept, and preferences have no sandbox to sync to.
 */
public final class SdkSandboxService extends ISdkSandboxManager.Stub {
  private static SdkSandboxService sInstance;
  public static synchronized SdkSandboxService get() {
    if (sInstance == null) sInstance = new SdkSandboxService();
    return sInstance;
  }

  private final Map<String, AppOwnedSdkSandboxInterface> mAppOwned = new LinkedHashMap<>();
  private final List<ISdkSandboxProcessDeathCallback> mDeathCallbacks = new ArrayList<>();

  @Override public void addSdkSandboxProcessDeathCallback(String callingPackageName, SandboxLatencyInfo info,
      ISdkSandboxProcessDeathCallback callback) {
    synchronized (mDeathCallbacks) { mDeathCallbacks.add(callback); }
  }
  @Override public void removeSdkSandboxProcessDeathCallback(String callingPackageName, SandboxLatencyInfo info,
      ISdkSandboxProcessDeathCallback callback) {
    synchronized (mDeathCallbacks) {
      for (int i = 0; i < mDeathCallbacks.size(); i++) {
        if (mDeathCallbacks.get(i).asBinder() == callback.asBinder()) { mDeathCallbacks.remove(i); break; }
      }
    }
  }
  @Override public void registerAppOwnedSdkSandboxInterface(String callingPackageName, AppOwnedSdkSandboxInterface iface,
      SandboxLatencyInfo info) {
    synchronized (mAppOwned) {
      if (mAppOwned.containsKey(iface.getName())) {
        throw new IllegalStateException("Already registered interface of name " + iface.getName());
      }
      mAppOwned.put(iface.getName(), iface);
    }
  }
  @Override public void unregisterAppOwnedSdkSandboxInterface(String callingPackageName, String name, SandboxLatencyInfo info) {
    synchronized (mAppOwned) { mAppOwned.remove(name); }
  }
  @Override public List<AppOwnedSdkSandboxInterface> getAppOwnedSdkSandboxInterfaces(String callingPackageName,
      SandboxLatencyInfo info) {
    synchronized (mAppOwned) { return new ArrayList<>(mAppOwned.values()); }
  }
  @Override public void loadSdk(String callingPackageName, IBinder appProcessToken, String sdkName, SandboxLatencyInfo info,
      Bundle params, ILoadSdkCallback callback) {
    try {
      callback.onLoadSdkFailure(new LoadSdkException(SdkSandboxManager.LOAD_SDK_SDK_SANDBOX_DISABLED,
          "SDK sandbox is disabled"), info);
    } catch (RemoteException e) {
      // the caller is in this process
    }
  }
  @Override public void unloadSdk(String callingPackageName, String sdkName, SandboxLatencyInfo info) { }
  @Override public void requestSurfacePackage(String callingPackageName, String sdkName, IBinder hostToken, int displayId,
      int width, int height, SandboxLatencyInfo info, Bundle params, IRequestSurfacePackageCallback callback) {
    try {
      callback.onSurfacePackageError(SdkSandboxManager.REQUEST_SURFACE_PACKAGE_SDK_NOT_LOADED,
          "SDK " + sdkName + " is not loaded", info);
    } catch (RemoteException e) {
      // the caller is in this process
    }
  }
  @Override public List<SandboxedSdk> getSandboxedSdks(String callingPackageName, SandboxLatencyInfo info) {
    return new ArrayList<>();
  }
  @Override public void syncDataFromClient(String callingPackageName, SandboxLatencyInfo info, SharedPreferencesUpdate update,
      ISharedPreferencesSyncCallback callback) {
    try {
      callback.onError(ISharedPreferencesSyncCallback.SANDBOX_NOT_AVAILABLE, "Sandbox not available");
    } catch (RemoteException e) {
      // the caller is in this process
    }
  }
  @Override public boolean isSdkSandboxServiceRunning(String callingPackageName) { return false; }
  @Override public void stopSdkSandbox(String callingPackageName) { }
  @Override public void logSandboxApiLatency(SandboxLatencyInfo info) { }
  @Override public void logSandboxActivityApiLatency(int method, int callResult, int latencyMillis) { }
  @Override public IBinder getAdServicesManager() { return null; }
}
