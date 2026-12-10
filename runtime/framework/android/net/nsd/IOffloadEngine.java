// Ported from AOSP platform/packages/modules/Connectivity@355670c19612 framework-t/src/android/net/nsd/IOffloadEngine.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.net.nsd;

import android.net.nsd.OffloadServiceInfo;
import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IOffloadEngine extends android.os.IInterface {
  void onOffloadServiceUpdated(OffloadServiceInfo info) throws RemoteException;
  void onOffloadServiceRemoved(OffloadServiceInfo info) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IOffloadEngine {
    public static final String DESCRIPTOR = "android.net.nsd.IOffloadEngine";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IOffloadEngine asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IOffloadEngine ? (IOffloadEngine) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
