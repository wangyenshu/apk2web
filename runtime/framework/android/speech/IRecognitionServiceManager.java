// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/android/speech/IRecognitionServiceManager.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.speech;

import android.content.ComponentName;
import android.os.IBinder;
import android.os.RemoteException;
import android.speech.IRecognitionServiceManagerCallback;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IRecognitionServiceManager extends android.os.IInterface {
  void createSession(ComponentName componentName, IBinder clientToken, boolean onDevice, IRecognitionServiceManagerCallback callback) throws RemoteException;
  void setTemporaryComponent(ComponentName componentName) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IRecognitionServiceManager {
    public static final String DESCRIPTOR = "android.speech.IRecognitionServiceManager";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IRecognitionServiceManager asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IRecognitionServiceManager ? (IRecognitionServiceManager) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
