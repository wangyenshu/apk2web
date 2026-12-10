// Ported from AOSP platform/frameworks/base@cc8bb19595c6 ITranslationServiceCallback.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.view.translation;

import android.os.IBinder;
import android.os.RemoteException;
import android.view.translation.TranslationCapability;
import java.util.List;
import java.util.Map;

/** @hide */
public interface ITranslationServiceCallback extends android.os.IInterface {
  void updateTranslationCapability(TranslationCapability capability) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements ITranslationServiceCallback {
    public static final String DESCRIPTOR = "android.view.translation.ITranslationServiceCallback";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static ITranslationServiceCallback asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof ITranslationServiceCallback ? (ITranslationServiceCallback) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
