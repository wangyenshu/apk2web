// Ported from AOSP platform/frameworks/base@cc8bb19595c6 IChooserTargetResult.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.service.chooser;

import android.os.IBinder;
import android.os.RemoteException;
import android.service.chooser.ChooserTarget;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IChooserTargetResult extends android.os.IInterface {
  void sendResult(List<ChooserTarget> targets) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IChooserTargetResult {
    public static final String DESCRIPTOR = "android.service.chooser.IChooserTargetResult";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IChooserTargetResult asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IChooserTargetResult ? (IChooserTargetResult) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
