// Ported from AOSP platform/frameworks/base@cc8bb19595c6 ITranslationManager.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.view.translation;

import android.content.ComponentName;
import android.os.IBinder;
import android.os.IRemoteCallback;
import android.os.RemoteException;
import android.os.ResultReceiver;
import android.view.autofill.AutofillId;
import android.view.translation.TranslationContext;
import android.view.translation.TranslationSpec;
import android.view.translation.UiTranslationSpec;
import com.android.internal.os.IResultReceiver;
import java.util.List;
import java.util.Map;

/** @hide */
public interface ITranslationManager extends android.os.IInterface {
  void onTranslationCapabilitiesRequest(int sourceFormat, int destFormat, ResultReceiver receiver, int userId) throws RemoteException;
  void registerTranslationCapabilityCallback(IRemoteCallback callback, int userId) throws RemoteException;
  void unregisterTranslationCapabilityCallback(IRemoteCallback callback, int userId) throws RemoteException;
  void onSessionCreated(TranslationContext translationContext, int sessionId, IResultReceiver receiver, int userId) throws RemoteException;
  void updateUiTranslationState(int state, TranslationSpec sourceSpec, TranslationSpec targetSpec, List<AutofillId> viewIds, IBinder token, int taskId, UiTranslationSpec uiTranslationSpec, int userId) throws RemoteException;
  void registerUiTranslationStateCallback(IRemoteCallback callback, int userId) throws RemoteException;
  void unregisterUiTranslationStateCallback(IRemoteCallback callback, int userId) throws RemoteException;
  void getServiceSettingsActivity(IResultReceiver result, int userId) throws RemoteException;
  void onTranslationFinished(boolean activityDestroyed, IBinder token, ComponentName componentName, int userId) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements ITranslationManager {
    public static final String DESCRIPTOR = "android.view.translation.ITranslationManager";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static ITranslationManager asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof ITranslationManager ? (ITranslationManager) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
