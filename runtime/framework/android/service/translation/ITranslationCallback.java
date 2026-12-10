// Ported from AOSP platform/frameworks/base@cc8bb19595c6 ITranslationCallback.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.service.translation;

import android.os.IBinder;
import android.os.RemoteException;
import android.view.translation.TranslationResponse;
import java.util.List;
import java.util.Map;

/** @hide */
public interface ITranslationCallback extends android.os.IInterface {
  void onTranslationResponse(TranslationResponse translationResponse) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements ITranslationCallback {
    public static final String DESCRIPTOR = "android.service.translation.ITranslationCallback";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static ITranslationCallback asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof ITranslationCallback ? (ITranslationCallback) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
