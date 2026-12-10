// Ported from AOSP platform/frameworks/base@cc8bb19595c6 IBiometricServiceReceiver.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.hardware.biometrics;

import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IBiometricServiceReceiver extends android.os.IInterface {
  void onAuthenticationSucceeded(int authenticationType) throws RemoteException;
  void onAuthenticationFailed() throws RemoteException;
  void onError(int modality, int error, int vendorCode) throws RemoteException;
  void onAcquired(int acquiredInfo, String message) throws RemoteException;
  void onDialogDismissed(int reason) throws RemoteException;
  void onSystemEvent(int event) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IBiometricServiceReceiver {
    public static final String DESCRIPTOR = "android.hardware.biometrics.IBiometricServiceReceiver";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IBiometricServiceReceiver asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IBiometricServiceReceiver ? (IBiometricServiceReceiver) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
