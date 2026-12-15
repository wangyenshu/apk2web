// Ported from AOSP platform/packages/modules/AdServices@563c71466805 sdksandbox/framework/java/android/app/sdksandbox/ISdkSandboxManager.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.app.sdksandbox;

import android.app.sdksandbox.AppOwnedSdkSandboxInterface;
import android.app.sdksandbox.ILoadSdkCallback;
import android.app.sdksandbox.IRequestSurfacePackageCallback;
import android.app.sdksandbox.ISdkSandboxProcessDeathCallback;
import android.app.sdksandbox.ISharedPreferencesSyncCallback;
import android.app.sdksandbox.SandboxLatencyInfo;
import android.app.sdksandbox.SandboxedSdk;
import android.app.sdksandbox.SharedPreferencesUpdate;
import android.os.Bundle;
import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface ISdkSandboxManager extends android.os.IInterface {
  String LOAD_SDK = "LOAD_SDK";
  String REQUEST_SURFACE_PACKAGE = "REQUEST_SURFACE_PACKAGE";
  void addSdkSandboxProcessDeathCallback(String callingPackageName, SandboxLatencyInfo sandboxLatencyInfo, ISdkSandboxProcessDeathCallback callback) throws RemoteException;
  void removeSdkSandboxProcessDeathCallback(String callingPackageName, SandboxLatencyInfo sandboxLatencyInfo, ISdkSandboxProcessDeathCallback callback) throws RemoteException;
  void registerAppOwnedSdkSandboxInterface(String callingPackageName, AppOwnedSdkSandboxInterface appOwnedSdkSandboxInterface, SandboxLatencyInfo sandboxLatencyInfo) throws RemoteException;
  void unregisterAppOwnedSdkSandboxInterface(String callingPackageName, String name, SandboxLatencyInfo sandboxLatencyInfo) throws RemoteException;
  void loadSdk(String callingPackageName, IBinder appProcessToken, String sdkName, SandboxLatencyInfo sandboxLatencyInfo, Bundle params, ILoadSdkCallback callback) throws RemoteException;
  void unloadSdk(String callingPackageName, String sdkName, SandboxLatencyInfo sandboxLatencyInfo) throws RemoteException;
  void requestSurfacePackage(String callingPackageName, String sdkName, IBinder hostToken, int displayId, int width, int height, SandboxLatencyInfo sandboxLatencyInfo, Bundle params, IRequestSurfacePackageCallback callback) throws RemoteException;
  List<AppOwnedSdkSandboxInterface> getAppOwnedSdkSandboxInterfaces(String callingPackageName, SandboxLatencyInfo sandboxLatencyInfo) throws RemoteException;
  List<SandboxedSdk> getSandboxedSdks(String callingPackageName, SandboxLatencyInfo sandboxLatencyInfo) throws RemoteException;
  void syncDataFromClient(String callingPackageName, SandboxLatencyInfo sandboxLatencyInfo, SharedPreferencesUpdate update, ISharedPreferencesSyncCallback callback) throws RemoteException;
  boolean isSdkSandboxServiceRunning(String callingPackageName) throws RemoteException;
  void stopSdkSandbox(String callingPackageName) throws RemoteException;
  void logSandboxApiLatency(SandboxLatencyInfo sandboxLatencyInfo) throws RemoteException;
  void logSandboxActivityApiLatency(int method, int callResult, int latencyMillis) throws RemoteException;
  IBinder getAdServicesManager() throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements ISdkSandboxManager {
    public static final String DESCRIPTOR = "android.app.sdksandbox.ISdkSandboxManager";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static ISdkSandboxManager asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof ISdkSandboxManager ? (ISdkSandboxManager) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
