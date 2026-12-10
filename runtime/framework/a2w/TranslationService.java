package a2w;

import android.content.ComponentName;
import android.os.Bundle;
import android.os.IBinder;
import android.os.IRemoteCallback;
import android.os.RemoteException;
import android.os.ResultReceiver;
import android.util.Log;
import android.view.autofill.AutofillId;
import android.view.translation.ITranslationManager;
import android.view.translation.TranslationContext;
import android.view.translation.TranslationManager;
import android.view.translation.TranslationSpec;
import android.view.translation.UiTranslationManager;
import android.view.translation.UiTranslationSpec;
import com.android.internal.os.IResultReceiver;
import java.util.ArrayList;
import java.util.List;

/**
 * (not API) The translation manager service (TranslationManagerService) of a device with no translation service
 * installed: capability requests, translator sessions and the settings activity request fail, as the platform's do
 * when no service is set, so the app's managers report no capabilities and make no translators. UI translation state
 * changes (UiTranslationManager's system API) reach the app's state callbacks.
 */
public final class TranslationService extends ITranslationManager.Stub {
  private static final String TAG = "TranslationService";
  private static TranslationService sInstance;
  public static synchronized TranslationService get() {
    if (sInstance == null) sInstance = new TranslationService();
    return sInstance;
  }
  private TranslationService() {}

  private final ArrayList<IRemoteCallback> mCapabilityCallbacks = new ArrayList<>();
  private final ArrayList<IRemoteCallback> mUiCallbacks = new ArrayList<>();

  @Override public void onTranslationCapabilitiesRequest(int sourceFormat, int destFormat, ResultReceiver receiver, int userId) {
    receiver.send(TranslationManager.STATUS_SYNC_CALL_FAIL, null);
  }
  @Override public synchronized void registerTranslationCapabilityCallback(IRemoteCallback callback, int userId) {
    if (!mCapabilityCallbacks.contains(callback)) mCapabilityCallbacks.add(callback);
  }
  @Override public synchronized void unregisterTranslationCapabilityCallback(IRemoteCallback callback, int userId) {
    mCapabilityCallbacks.remove(callback);
  }
  @Override public void onSessionCreated(TranslationContext translationContext, int sessionId, IResultReceiver receiver, int userId) {
    try {
      receiver.send(TranslationManager.STATUS_SYNC_CALL_FAIL, null);
    } catch (RemoteException e) {
      Log.w(TAG, "session result", e);
    }
  }
  @Override public void updateUiTranslationState(int state, TranslationSpec sourceSpec, TranslationSpec targetSpec, List<AutofillId> viewIds,
      IBinder token, int taskId, UiTranslationSpec uiTranslationSpec, int userId) {
    ActivityThread.baseContext().enforceCallingOrSelfPermission("android.permission.MANAGE_UI_TRANSLATION", "updateUiTranslationState");
    Bundle b = new Bundle();
    b.putInt(UiTranslationManager.EXTRA_STATE, state);
    b.putString(UiTranslationManager.EXTRA_PACKAGE_NAME, ActivityThread.baseContext().getPackageName());
    if (sourceSpec != null) b.putSerializable(UiTranslationManager.EXTRA_SOURCE_LOCALE, sourceSpec.getLocale());
    if (targetSpec != null) b.putSerializable(UiTranslationManager.EXTRA_TARGET_LOCALE, targetSpec.getLocale());
    List<IRemoteCallback> now;
    synchronized (this) { now = new ArrayList<>(mUiCallbacks); }
    for (IRemoteCallback c : now) {
      try {
        c.sendResult(b);
      } catch (RemoteException | RuntimeException e) {
        Log.w(TAG, "ui translation callback", e);
      }
    }
  }
  @Override public synchronized void registerUiTranslationStateCallback(IRemoteCallback callback, int userId) {
    if (!mUiCallbacks.contains(callback)) mUiCallbacks.add(callback);
  }
  @Override public synchronized void unregisterUiTranslationStateCallback(IRemoteCallback callback, int userId) {
    mUiCallbacks.remove(callback);
  }
  @Override public void getServiceSettingsActivity(IResultReceiver result, int userId) {
    try {
      result.send(TranslationManager.STATUS_SYNC_CALL_FAIL, null);
    } catch (RemoteException e) {
      Log.w(TAG, "settings result", e);
    }
  }
  @Override public void onTranslationFinished(boolean activityDestroyed, IBinder token, ComponentName componentName, int userId) {}
}
