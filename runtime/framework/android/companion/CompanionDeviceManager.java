package android.companion;

import android.content.ComponentName;
import android.content.Context;
import android.content.IntentSender;
import android.os.Handler;
import android.os.OutcomeReceiver;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Executor;

/**
 * The companion device associations of the app, kept by a2w.CompanionService: the association request goes through
 * the CompanionDeviceManager dialog the app launches from {@link Callback#onAssociationPending}.
 */
public final class CompanionDeviceManager {
  public static final String EXTRA_ASSOCIATION = "android.companion.extra.ASSOCIATION";
  @Deprecated public static final String EXTRA_DEVICE = "android.companion.extra.DEVICE";
  public static final int FLAG_CALL_METADATA = 1;
  public static final int RESULT_CANCELED = 0;
  public static final int RESULT_DISCOVERY_TIMEOUT = 2;
  public static final int RESULT_INTERNAL_ERROR = 3;
  public static final int RESULT_OK = -1;
  public static final int RESULT_USER_REJECTED = 1;
  /** (hidden) the failure reasons the callback hears */
  public static final String REASON_USER_REJECTED = "user_rejected", REASON_DISCOVERY_TIMEOUT = "discovery_timeout",
      REASON_INTERNAL_ERROR = "internal_error", REASON_CANCELED = "canceled";

  private final Context mContext;
  /** (hidden) the manager of the context's app */
  public CompanionDeviceManager(Context context) { mContext = context; }

  public void associate(AssociationRequest request, Callback callback, Handler handler) {
    Objects.requireNonNull(request, "Request cannot be null");
    Objects.requireNonNull(callback, "Callback cannot be null");
    Handler h = handler != null ? handler : Handler.getMain();
    a2w.CompanionService.associate(mContext, request, h::post, callback);
  }
  public void associate(AssociationRequest request, Executor executor, Callback callback) {
    Objects.requireNonNull(request, "Request cannot be null");
    Objects.requireNonNull(executor, "Executor cannot be null");
    Objects.requireNonNull(callback, "Callback cannot be null");
    a2w.CompanionService.associate(mContext, request, executor, callback);
  }
  public IntentSender buildAssociationCancellationIntent() { return a2w.CompanionService.cancellationIntent(mContext); }

  /** the MAC addresses of the app's associations with devices that have one */
  @Deprecated public List<String> getAssociations() {
    List<String> out = new ArrayList<>();
    for (AssociationInfo a : getMyAssociations()) {
      if (a.getDeviceMacAddress() != null) out.add(a.getDeviceMacAddress().toString());
    }
    return out;
  }
  public List<AssociationInfo> getMyAssociations() { return a2w.CompanionService.associations(); }
  @Deprecated public void disassociate(String deviceMacAddress) { a2w.CompanionService.disassociate(deviceMacAddress); }
  public void disassociate(int associationId) { a2w.CompanionService.disassociate(associationId); }

  @Deprecated public void requestNotificationAccess(ComponentName component) { a2w.CompanionService.requestNotificationAccess(mContext, component); }
  @Deprecated public boolean hasNotificationAccess(ComponentName component) { return a2w.CompanionService.hasNotificationAccess(mContext, component); }

  public void startObservingDevicePresence(String deviceAddress) throws DeviceNotAssociatedException {
    a2w.CompanionService.observePresence(mContext, deviceAddress, true);
  }
  public void stopObservingDevicePresence(String deviceAddress) throws DeviceNotAssociatedException {
    a2w.CompanionService.observePresence(mContext, deviceAddress, false);
  }

  public void attachSystemDataTransport(int associationId, InputStream in, OutputStream out) throws DeviceNotAssociatedException {
    a2w.CompanionService.attachTransport(mContext, associationId, in, out);
  }
  public void detachSystemDataTransport(int associationId) throws DeviceNotAssociatedException {
    a2w.CompanionService.detachTransport(mContext, associationId);
  }
  public IntentSender buildPermissionTransferUserConsentIntent(int associationId) throws DeviceNotAssociatedException {
    return a2w.CompanionService.permissionTransferIntent(mContext, associationId);
  }
  @Deprecated public boolean isPermissionTransferUserConsented(int associationId) { return a2w.CompanionService.consented(associationId); }
  public void startSystemDataTransfer(int associationId, Executor executor, OutcomeReceiver<Void, CompanionException> result)
      throws DeviceNotAssociatedException {
    Objects.requireNonNull(executor, "executor cannot be null");
    Objects.requireNonNull(result, "result cannot be null");
    a2w.CompanionService.startTransfer(associationId, executor, result);
  }
  public void enableSystemDataSyncForTypes(int associationId, int flags) { a2w.CompanionService.setSyncFlags(associationId, flags, true); }
  public void disableSystemDataSyncForTypes(int associationId, int flags) { a2w.CompanionService.setSyncFlags(associationId, flags, false); }

  public abstract static class Callback {
    public Callback() {}
    /** the activity to start for the user's confirmation; the default calls the deprecated onDeviceFound */
    public void onAssociationPending(IntentSender intentSender) { onDeviceFound(intentSender); }
    @Deprecated public void onDeviceFound(IntentSender intentSender) {}
    public void onAssociationCreated(AssociationInfo associationInfo) {}
    public abstract void onFailure(CharSequence error);
  }
}
