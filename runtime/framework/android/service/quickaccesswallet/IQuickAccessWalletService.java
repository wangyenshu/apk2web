// Ported from AOSP platform/frameworks/base@cc8bb19595c6 IQuickAccessWalletService.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.service.quickaccesswallet;

import android.os.IBinder;
import android.os.RemoteException;
import android.service.quickaccesswallet.GetWalletCardsRequest;
import android.service.quickaccesswallet.IQuickAccessWalletServiceCallbacks;
import android.service.quickaccesswallet.SelectWalletCardRequest;
import android.service.quickaccesswallet.WalletServiceEvent;
import android.service.quickaccesswallet.WalletServiceEventListenerRequest;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IQuickAccessWalletService extends android.os.IInterface {
  void onWalletCardsRequested(GetWalletCardsRequest request, IQuickAccessWalletServiceCallbacks callback) throws RemoteException;
  void onWalletCardSelected(SelectWalletCardRequest request) throws RemoteException;
  void onWalletDismissed() throws RemoteException;
  void registerWalletServiceEventListener(WalletServiceEventListenerRequest request, IQuickAccessWalletServiceCallbacks callback) throws RemoteException;
  void unregisterWalletServiceEventListener(WalletServiceEventListenerRequest request) throws RemoteException;
  void onTargetActivityIntentRequested(IQuickAccessWalletServiceCallbacks callbacks) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IQuickAccessWalletService {
    public static final String DESCRIPTOR = "android.service.quickaccesswallet.IQuickAccessWalletService";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IQuickAccessWalletService asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IQuickAccessWalletService ? (IQuickAccessWalletService) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
