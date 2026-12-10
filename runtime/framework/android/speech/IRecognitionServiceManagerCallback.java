// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/android/speech/IRecognitionServiceManagerCallback.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.speech;

import android.os.IBinder;
import android.os.RemoteException;
import android.speech.IRecognitionService;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IRecognitionServiceManagerCallback extends android.os.IInterface {
  void onSuccess(IRecognitionService service) throws RemoteException;
  void onError(int errorCode) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IRecognitionServiceManagerCallback {
    public static final String DESCRIPTOR = "android.speech.IRecognitionServiceManagerCallback";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IRecognitionServiceManagerCallback asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IRecognitionServiceManagerCallback ? (IRecognitionServiceManagerCallback) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
