// Ported from AOSP platform/packages/modules/Wifi@63706364976a framework/java/android/net/wifi/IListListener.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.net.wifi;

import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IListListener extends android.os.IInterface {
  void onResult(List value) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IListListener {
    public static final String DESCRIPTOR = "android.net.wifi.IListListener";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IListListener asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IListListener ? (IListListener) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
