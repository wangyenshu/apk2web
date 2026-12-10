// Ported from AOSP platform/frameworks/base@cc8bb19595c6 IChooserTargetService.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.service.chooser;

import android.content.ComponentName;
import android.content.IntentFilter;
import android.os.IBinder;
import android.os.RemoteException;
import android.service.chooser.IChooserTargetResult;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IChooserTargetService extends android.os.IInterface {
  void getChooserTargets(ComponentName targetComponentName, IntentFilter matchedFilter, IChooserTargetResult result) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IChooserTargetService {
    public static final String DESCRIPTOR = "android.service.chooser.IChooserTargetService";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IChooserTargetService asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IChooserTargetService ? (IChooserTargetService) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
