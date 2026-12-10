// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/android/net/vcn/IVcnUnderlyingNetworkPolicyListener.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.net.vcn;

import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IVcnUnderlyingNetworkPolicyListener extends android.os.IInterface {
  void onPolicyChanged() throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IVcnUnderlyingNetworkPolicyListener {
    public static final String DESCRIPTOR = "android.net.vcn.IVcnUnderlyingNetworkPolicyListener";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IVcnUnderlyingNetworkPolicyListener asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IVcnUnderlyingNetworkPolicyListener ? (IVcnUnderlyingNetworkPolicyListener) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
