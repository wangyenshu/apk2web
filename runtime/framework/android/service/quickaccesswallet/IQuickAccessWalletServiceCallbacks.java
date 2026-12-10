// Ported from AOSP platform/frameworks/base@cc8bb19595c6 IQuickAccessWalletServiceCallbacks.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.service.quickaccesswallet;

import android.app.PendingIntent;
import android.os.IBinder;
import android.os.RemoteException;
import android.service.quickaccesswallet.GetWalletCardsError;
import android.service.quickaccesswallet.GetWalletCardsResponse;
import android.service.quickaccesswallet.WalletServiceEvent;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IQuickAccessWalletServiceCallbacks extends android.os.IInterface {
  void onGetWalletCardsSuccess(GetWalletCardsResponse response) throws RemoteException;
  void onGetWalletCardsFailure(GetWalletCardsError error) throws RemoteException;
  void onWalletServiceEvent(WalletServiceEvent event) throws RemoteException;
  void onTargetActivityPendingIntentReceived(PendingIntent pendingIntent) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IQuickAccessWalletServiceCallbacks {
    public static final String DESCRIPTOR = "android.service.quickaccesswallet.IQuickAccessWalletServiceCallbacks";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IQuickAccessWalletServiceCallbacks asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IQuickAccessWalletServiceCallbacks ? (IQuickAccessWalletServiceCallbacks) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
