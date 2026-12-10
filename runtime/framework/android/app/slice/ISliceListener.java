// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/android/app/slice/ISliceListener.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.app.slice;

import android.app.slice.ISliceManager;
import android.app.slice.Slice;
import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface ISliceListener extends android.os.IInterface {
  void onSliceUpdated(Slice s) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements ISliceListener {
    public static final String DESCRIPTOR = "android.app.slice.ISliceListener";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static ISliceListener asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof ISliceListener ? (ISliceListener) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
