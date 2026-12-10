// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/android/speech/IRecognitionSupportCallback.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.speech;

import android.os.Bundle;
import android.os.IBinder;
import android.os.RemoteException;
import android.speech.RecognitionSupport;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IRecognitionSupportCallback extends android.os.IInterface {
  void onSupportResult(RecognitionSupport recognitionSupport) throws RemoteException;
  void onError(int error) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IRecognitionSupportCallback {
    public static final String DESCRIPTOR = "android.speech.IRecognitionSupportCallback";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IRecognitionSupportCallback asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IRecognitionSupportCallback ? (IRecognitionSupportCallback) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
