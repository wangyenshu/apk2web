// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/android/service/quicksettings/IQSService.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.service.quicksettings;

import android.app.PendingIntent;
import android.content.ComponentName;
import android.graphics.drawable.Icon;
import android.os.IBinder;
import android.os.RemoteException;
import android.service.quicksettings.Tile;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IQSService extends android.os.IInterface {
  Tile getTile(IBinder tile) throws RemoteException;
  void updateQsTile(Tile tile, IBinder service) throws RemoteException;
  void updateStatusIcon(IBinder tile, Icon icon, String contentDescription) throws RemoteException;
  void onShowDialog(IBinder tile) throws RemoteException;
  void onStartActivity(IBinder tile) throws RemoteException;
  void startActivity(IBinder tile, PendingIntent pendingIntent) throws RemoteException;
  boolean isLocked() throws RemoteException;
  boolean isSecure() throws RemoteException;
  void startUnlockAndRun(IBinder tile) throws RemoteException;
  void onDialogHidden(IBinder tile) throws RemoteException;
  void onStartSuccessful(IBinder tile) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IQSService {
    public static final String DESCRIPTOR = "android.service.quicksettings.IQSService";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IQSService asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IQSService ? (IQSService) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
