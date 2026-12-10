// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.service.autofill;

import android.content.Intent;
import android.os.CancellationSignal;
import android.os.IBinder;

/**
 * An AutofillService is a service used to automatically fill the contents of the screen on behalf of a given user.
 * The system's side (a2w.Autofills) binds it while an app's autofill session needs it: onConnected, the fill and
 * save requests, onDisconnected.
 */
public abstract class AutofillService extends android.app.Service {
  private static final String TAG = "AutofillService";
  /** The Intent that must be declared as handled by the service. */
  public static final String SERVICE_INTERFACE = "android.service.autofill.AutofillService";
  /** Name under which a AutoFillService component publishes information about itself. */
  public static final String SERVICE_META_DATA = "android.autofill";
  /** Name of the FillResponse extra used to return a delayed fill response. */
  public static final String EXTRA_FILL_RESPONSE = "android.service.autofill.extra.FILL_RESPONSE";
  /** (hidden) Name of the Bundle extra used to send an error, and the result receiver's */
  public static final String EXTRA_ERROR = "error";
  public static final String EXTRA_RESULT = "result";

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public AutofillService(a2w.Hidden hidden) { super(); }
  public AutofillService() { super(); }

  @Override public void onCreate() { super.onCreate(); }

  /** the runtime binds the service: the binder is the service itself, for a2w.Autofills */
  @Override public final IBinder onBind(Intent intent) {
    if (SERVICE_INTERFACE.equals(intent.getAction())) return a2w.Autofills.client(this);
    android.util.Log.w(TAG, "Tried to bind to wrong intent (should be " + SERVICE_INTERFACE + ": " + intent);
    return null;
  }

  /** Called when the Android system connects to service. */
  public void onConnected() { }

  /** Called by the Android system do decide if a screen can be autofilled by the service. */
  public abstract void onFillRequest(FillRequest request, CancellationSignal cancellationSignal, FillCallback callback);

  /** Called when the user requests the service to save the contents of a screen. */
  public abstract void onSaveRequest(SaveRequest request, SaveCallback callback);

  /** Called from system settings to display information about the datasets the user saved to this service. */
  public void onSavedDatasetsInfoRequest(SavedDatasetsInfoCallback callback) {
    callback.onError(SavedDatasetsInfoCallback.ERROR_UNSUPPORTED);
  }

  /** Called when the Android system disconnects from the service. */
  public void onDisconnected() { }

  /** Gets the events that happened after the last AutofillService#onFillRequest call: the last session's. */
  public final FillEventHistory getFillEventHistory() { return a2w.Autofills.fillEventHistory(this); }
}
