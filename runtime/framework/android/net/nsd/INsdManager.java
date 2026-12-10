// Ported from AOSP platform/packages/modules/Connectivity@355670c19612 framework-t/src/android/net/nsd/INsdManager.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.net.nsd;

import android.net.nsd.INsdManagerCallback;
import android.net.nsd.INsdServiceConnector;
import android.os.IBinder;
import android.os.Messenger;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface INsdManager extends android.os.IInterface {
  INsdServiceConnector connect(INsdManagerCallback cb, boolean useJavaBackend) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements INsdManager {
    public static final String DESCRIPTOR = "android.net.nsd.INsdManager";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static INsdManager asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof INsdManager ? (INsdManager) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
