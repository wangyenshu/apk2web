package android.app.admin;

import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.PersistableBundle;
import android.os.UserHandle;

/**
 * Receives device administration broadcasts and dispatches them to the callbacks (as AOSP's DeviceAdminReceiver). A
 * converted app is never made a device admin, so the system sends none; an app may still send them itself.
 */
public class DeviceAdminReceiver extends BroadcastReceiver {
  public static final String ACTION_CHOOSE_PRIVATE_KEY_ALIAS = "android.app.action.CHOOSE_PRIVATE_KEY_ALIAS";
  public static final String ACTION_DEVICE_ADMIN_DISABLED = "android.app.action.DEVICE_ADMIN_DISABLED";
  public static final String ACTION_DEVICE_ADMIN_DISABLE_REQUESTED = "android.app.action.DEVICE_ADMIN_DISABLE_REQUESTED";
  public static final String ACTION_DEVICE_ADMIN_ENABLED = "android.app.action.DEVICE_ADMIN_ENABLED";
  public static final String ACTION_LOCK_TASK_ENTERING = "android.app.action.LOCK_TASK_ENTERING";
  public static final String ACTION_LOCK_TASK_EXITING = "android.app.action.LOCK_TASK_EXITING";
  public static final String ACTION_NETWORK_LOGS_AVAILABLE = "android.app.action.NETWORK_LOGS_AVAILABLE";
  public static final String ACTION_PASSWORD_CHANGED = "android.app.action.ACTION_PASSWORD_CHANGED";
  public static final String ACTION_PASSWORD_EXPIRING = "android.app.action.ACTION_PASSWORD_EXPIRING";
  public static final String ACTION_PASSWORD_FAILED = "android.app.action.ACTION_PASSWORD_FAILED";
  public static final String ACTION_PASSWORD_SUCCEEDED = "android.app.action.ACTION_PASSWORD_SUCCEEDED";
  public static final String ACTION_PROFILE_PROVISIONING_COMPLETE = "android.app.action.PROFILE_PROVISIONING_COMPLETE";
  public static final String ACTION_SECURITY_LOGS_AVAILABLE = "android.app.action.SECURITY_LOGS_AVAILABLE";
  public static final int BUGREPORT_FAILURE_FAILED_COMPLETING = 0;
  public static final int BUGREPORT_FAILURE_FILE_NO_LONGER_AVAILABLE = 1;
  public static final String DEVICE_ADMIN_META_DATA = "android.app.device_admin";
  public static final String EXTRA_DISABLE_WARNING = "android.app.extra.DISABLE_WARNING";
  public static final String EXTRA_LOCK_TASK_PACKAGE = "android.app.extra.LOCK_TASK_PACKAGE";
  public static final String EXTRA_TRANSFER_OWNERSHIP_ADMIN_EXTRAS_BUNDLE = "android.app.extra.TRANSFER_OWNERSHIP_ADMIN_EXTRAS_BUNDLE";
  public static final String ACTION_USER_ADDED = "android.app.action.USER_ADDED", ACTION_USER_REMOVED = "android.app.action.USER_REMOVED",
      ACTION_USER_STARTED = "android.app.action.USER_STARTED", ACTION_USER_STOPPED = "android.app.action.USER_STOPPED",
      ACTION_USER_SWITCHED = "android.app.action.USER_SWITCHED";
  static final String ACTION_NOTIFY_PENDING_SYSTEM_UPDATE = "android.app.action.NOTIFY_PENDING_SYSTEM_UPDATE",
      EXTRA_SYSTEM_UPDATE_RECEIVED_TIME = "android.app.extra.SYSTEM_UPDATE_RECEIVED_TIME",
      ACTION_BUGREPORT_SHARING_DECLINED = "android.app.action.BUGREPORT_SHARING_DECLINED", ACTION_BUGREPORT_FAILED = "android.app.action.BUGREPORT_FAILED",
      ACTION_BUGREPORT_SHARE = "android.app.action.BUGREPORT_SHARE", EXTRA_BUGREPORT_FAILURE_REASON = "android.app.extra.BUGREPORT_FAILURE_REASON",
      EXTRA_BUGREPORT_HASH = "android.app.extra.BUGREPORT_HASH", EXTRA_CHOOSE_PRIVATE_KEY_SENDER_UID = "android.app.extra.CHOOSE_PRIVATE_KEY_SENDER_UID",
      EXTRA_CHOOSE_PRIVATE_KEY_URI = "android.app.extra.CHOOSE_PRIVATE_KEY_URI", EXTRA_CHOOSE_PRIVATE_KEY_ALIAS = "android.app.extra.CHOOSE_PRIVATE_KEY_ALIAS",
      EXTRA_NETWORK_LOGS_TOKEN = "android.app.extra.EXTRA_NETWORK_LOGS_TOKEN", EXTRA_NETWORK_LOGS_COUNT = "android.app.extra.EXTRA_NETWORK_LOGS_COUNT",
      ACTION_TRANSFER_OWNERSHIP_COMPLETE = "android.app.action.TRANSFER_OWNERSHIP_COMPLETE",
      ACTION_AFFILIATED_PROFILE_TRANSFER_OWNERSHIP_COMPLETE = "android.app.action.AFFILIATED_PROFILE_TRANSFER_OWNERSHIP_COMPLETE",
      ACTION_OPERATION_SAFETY_STATE_CHANGED = "android.app.action.OPERATION_SAFETY_STATE_CHANGED",
      EXTRA_OPERATION_SAFETY_REASON = "android.app.extra.OPERATION_SAFETY_REASON", EXTRA_OPERATION_SAFETY_STATE = "android.app.extra.OPERATION_SAFETY_STATE",
      ACTION_COMPLIANCE_ACKNOWLEDGEMENT_REQUIRED = "android.app.action.COMPLIANCE_ACKNOWLEDGEMENT_REQUIRED";
  private DevicePolicyManager mManager;
  private ComponentName mWho;
  public DeviceAdminReceiver() {}

  public DevicePolicyManager getManager(Context context) {
    if (mManager == null) mManager = (DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE);
    return mManager;
  }
  public ComponentName getWho(Context context) {
    if (mWho == null) mWho = new ComponentName(context, getClass());
    return mWho;
  }

  public void onEnabled(Context context, Intent intent) {}
  public CharSequence onDisableRequested(Context context, Intent intent) { return null; }
  public void onDisabled(Context context, Intent intent) {}
  @Deprecated public void onPasswordChanged(Context context, Intent intent) {}
  public void onPasswordChanged(Context context, Intent intent, UserHandle user) { onPasswordChanged(context, intent); }
  @Deprecated public void onPasswordFailed(Context context, Intent intent) {}
  public void onPasswordFailed(Context context, Intent intent, UserHandle user) { onPasswordFailed(context, intent); }
  @Deprecated public void onPasswordSucceeded(Context context, Intent intent) {}
  public void onPasswordSucceeded(Context context, Intent intent, UserHandle user) { onPasswordSucceeded(context, intent); }
  @Deprecated public void onPasswordExpiring(Context context, Intent intent) {}
  public void onPasswordExpiring(Context context, Intent intent, UserHandle user) { onPasswordExpiring(context, intent); }
  public void onProfileProvisioningComplete(Context context, Intent intent) {}
  @Deprecated public void onReadyForUserInitialization(Context context, Intent intent) {}
  public void onLockTaskModeEntering(Context context, Intent intent, String pkg) {}
  public void onLockTaskModeExiting(Context context, Intent intent) {}
  public String onChoosePrivateKeyAlias(Context context, Intent intent, int uid, Uri uri, String alias) { return null; }
  public void onSystemUpdatePending(Context context, Intent intent, long receivedTime) {}
  public void onBugreportSharingDeclined(Context context, Intent intent) {}
  public void onBugreportShared(Context context, Intent intent, String bugreportHash) {}
  public void onBugreportFailed(Context context, Intent intent, int failureCode) {}
  public void onSecurityLogsAvailable(Context context, Intent intent) {}
  public void onNetworkLogsAvailable(Context context, Intent intent, long batchToken, int networkLogsCount) {}
  public void onUserAdded(Context context, Intent intent, UserHandle addedUser) {}
  public void onUserRemoved(Context context, Intent intent, UserHandle removedUser) {}
  public void onUserStarted(Context context, Intent intent, UserHandle startedUser) {}
  public void onUserStopped(Context context, Intent intent, UserHandle stoppedUser) {}
  public void onUserSwitched(Context context, Intent intent, UserHandle switchedUser) {}
  public void onTransferOwnershipComplete(Context context, PersistableBundle bundle) {}
  public void onTransferAffiliatedProfileOwnershipComplete(Context context, UserHandle user) {}
  public void onOperationSafetyStateChanged(Context context, int reason, boolean isSafe) {}
  public void onComplianceAcknowledgementRequired(Context context, Intent intent) {}

  @Override public void onReceive(Context context, Intent intent) {
    String action = intent.getAction();
    UserHandle user = intent.getParcelableExtra(Intent.EXTRA_USER);
    if (action == null) return;
    switch (action) {
      case ACTION_PASSWORD_CHANGED: onPasswordChanged(context, intent, user); break;
      case ACTION_PASSWORD_FAILED: onPasswordFailed(context, intent, user); break;
      case ACTION_PASSWORD_SUCCEEDED: onPasswordSucceeded(context, intent, user); break;
      case ACTION_DEVICE_ADMIN_ENABLED: onEnabled(context, intent); break;
      case ACTION_DEVICE_ADMIN_DISABLE_REQUESTED: {
        CharSequence res = onDisableRequested(context, intent);
        if (res != null) getResultExtras(true).putCharSequence(EXTRA_DISABLE_WARNING, res);
        break;
      }
      case ACTION_DEVICE_ADMIN_DISABLED: onDisabled(context, intent); break;
      case ACTION_PASSWORD_EXPIRING: onPasswordExpiring(context, intent, user); break;
      case ACTION_PROFILE_PROVISIONING_COMPLETE: onProfileProvisioningComplete(context, intent); break;
      case ACTION_CHOOSE_PRIVATE_KEY_ALIAS: {
        int uid = intent.getIntExtra(EXTRA_CHOOSE_PRIVATE_KEY_SENDER_UID, -1);
        Uri uri = intent.getParcelableExtra(EXTRA_CHOOSE_PRIVATE_KEY_URI);
        String alias = intent.getStringExtra(EXTRA_CHOOSE_PRIVATE_KEY_ALIAS);
        setResultData(onChoosePrivateKeyAlias(context, intent, uid, uri, alias));
        break;
      }
      case ACTION_LOCK_TASK_ENTERING: onLockTaskModeEntering(context, intent, intent.getStringExtra(EXTRA_LOCK_TASK_PACKAGE)); break;
      case ACTION_LOCK_TASK_EXITING: onLockTaskModeExiting(context, intent); break;
      case ACTION_NOTIFY_PENDING_SYSTEM_UPDATE: onSystemUpdatePending(context, intent, intent.getLongExtra(EXTRA_SYSTEM_UPDATE_RECEIVED_TIME, -1)); break;
      case ACTION_BUGREPORT_SHARING_DECLINED: onBugreportSharingDeclined(context, intent); break;
      case ACTION_BUGREPORT_SHARE: onBugreportShared(context, intent, intent.getStringExtra(EXTRA_BUGREPORT_HASH)); break;
      case ACTION_BUGREPORT_FAILED:
        onBugreportFailed(context, intent, intent.getIntExtra(EXTRA_BUGREPORT_FAILURE_REASON, BUGREPORT_FAILURE_FAILED_COMPLETING));
        break;
      case ACTION_SECURITY_LOGS_AVAILABLE: onSecurityLogsAvailable(context, intent); break;
      case ACTION_NETWORK_LOGS_AVAILABLE:
        onNetworkLogsAvailable(context, intent, intent.getLongExtra(EXTRA_NETWORK_LOGS_TOKEN, -1), intent.getIntExtra(EXTRA_NETWORK_LOGS_COUNT, 0));
        break;
      case ACTION_USER_ADDED: onUserAdded(context, intent, user); break;
      case ACTION_USER_REMOVED: onUserRemoved(context, intent, user); break;
      case ACTION_USER_STARTED: onUserStarted(context, intent, user); break;
      case ACTION_USER_STOPPED: onUserStopped(context, intent, user); break;
      case ACTION_USER_SWITCHED: onUserSwitched(context, intent, user); break;
      case ACTION_TRANSFER_OWNERSHIP_COMPLETE:
        onTransferOwnershipComplete(context, (PersistableBundle) intent.getParcelableExtra(EXTRA_TRANSFER_OWNERSHIP_ADMIN_EXTRAS_BUNDLE));
        break;
      case ACTION_AFFILIATED_PROFILE_TRANSFER_OWNERSHIP_COMPLETE: onTransferAffiliatedProfileOwnershipComplete(context, user); break;
      case ACTION_OPERATION_SAFETY_STATE_CHANGED:
        onOperationSafetyStateChanged(context, intent.getIntExtra(EXTRA_OPERATION_SAFETY_REASON, -1), intent.getBooleanExtra(EXTRA_OPERATION_SAFETY_STATE, false));
        break;
      case ACTION_COMPLIANCE_ACKNOWLEDGEMENT_REQUIRED: onComplianceAcknowledgementRequired(context, intent); break;
      default: break;
    }
  }
}
