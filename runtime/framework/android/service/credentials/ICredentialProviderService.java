// Ported from AOSP platform/frameworks/base@cc8bb19595c6 ICredentialProviderService.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.service.credentials;

import android.os.IBinder;
import android.os.ICancellationSignal;
import android.os.RemoteException;
import android.service.credentials.BeginCreateCredentialRequest;
import android.service.credentials.BeginGetCredentialRequest;
import android.service.credentials.ClearCredentialStateRequest;
import android.service.credentials.IBeginCreateCredentialCallback;
import android.service.credentials.IBeginGetCredentialCallback;
import android.service.credentials.IClearCredentialStateCallback;
import java.util.List;
import java.util.Map;

/** @hide */
public interface ICredentialProviderService extends android.os.IInterface {
  void onBeginGetCredential(BeginGetCredentialRequest request, IBeginGetCredentialCallback callback) throws RemoteException;
  void onBeginCreateCredential(BeginCreateCredentialRequest request, IBeginCreateCredentialCallback callback) throws RemoteException;
  void onClearCredentialState(ClearCredentialStateRequest request, IClearCredentialStateCallback callback) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements ICredentialProviderService {
    public static final String DESCRIPTOR = "android.service.credentials.ICredentialProviderService";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static ICredentialProviderService asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof ICredentialProviderService ? (ICredentialProviderService) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
