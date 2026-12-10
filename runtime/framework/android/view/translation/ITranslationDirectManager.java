// Ported from AOSP platform/frameworks/base@cc8bb19595c6 ITranslationDirectManager.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.view.translation;

import android.os.IBinder;
import android.os.ICancellationSignal;
import android.os.RemoteException;
import android.service.translation.ITranslationCallback;
import android.view.translation.TranslationRequest;
import java.util.List;
import java.util.Map;

/** @hide */
public interface ITranslationDirectManager extends android.os.IInterface {
  void onTranslationRequest(TranslationRequest request, int sessionId, ICancellationSignal transport, ITranslationCallback callback) throws RemoteException;
  void onFinishTranslationSession(int sessionId) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements ITranslationDirectManager {
    public static final String DESCRIPTOR = "android.view.translation.ITranslationDirectManager";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static ITranslationDirectManager asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof ITranslationDirectManager ? (ITranslationDirectManager) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
