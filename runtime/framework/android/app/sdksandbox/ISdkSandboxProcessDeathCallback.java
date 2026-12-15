// Ported from AOSP platform/packages/modules/AdServices@563c71466805 sdksandbox/framework/java/android/app/sdksandbox/ISdkSandboxProcessDeathCallback.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.app.sdksandbox;

import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface ISdkSandboxProcessDeathCallback extends android.os.IInterface {
  void onSdkSandboxDied() throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements ISdkSandboxProcessDeathCallback {
    public static final String DESCRIPTOR = "android.app.sdksandbox.ISdkSandboxProcessDeathCallback";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static ISdkSandboxProcessDeathCallback asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof ISdkSandboxProcessDeathCallback ? (ISdkSandboxProcessDeathCallback) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
