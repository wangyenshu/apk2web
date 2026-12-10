package android.app.admin;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

/** Receives the broadcasts of delegated device administration (certificate selection, logs), as AOSP's. */
public class DelegatedAdminReceiver extends BroadcastReceiver {
  public DelegatedAdminReceiver() {}
  public String onChoosePrivateKeyAlias(Context context, Intent intent, int uid, Uri uri, String alias) {
    throw new UnsupportedOperationException("onChoosePrivateKeyAlias should be implemented");
  }
  public void onNetworkLogsAvailable(Context context, Intent intent, long batchToken, int networkLogsCount) {
    throw new UnsupportedOperationException("onNetworkLogsAvailable should be implemented");
  }
  public void onSecurityLogsAvailable(Context context, Intent intent) {
    throw new UnsupportedOperationException("onSecurityLogsAvailable should be implemented");
  }
  @Override public final void onReceive(Context context, Intent intent) {
    String action = intent.getAction();
    if (DeviceAdminReceiver.ACTION_CHOOSE_PRIVATE_KEY_ALIAS.equals(action)) {
      int uid = intent.getIntExtra(DeviceAdminReceiver.EXTRA_CHOOSE_PRIVATE_KEY_SENDER_UID, -1);
      Uri uri = intent.getParcelableExtra(DeviceAdminReceiver.EXTRA_CHOOSE_PRIVATE_KEY_URI);
      String alias = intent.getStringExtra(DeviceAdminReceiver.EXTRA_CHOOSE_PRIVATE_KEY_ALIAS);
      setResultData(onChoosePrivateKeyAlias(context, intent, uid, uri, alias));
    } else if (DeviceAdminReceiver.ACTION_NETWORK_LOGS_AVAILABLE.equals(action)) {
      onNetworkLogsAvailable(context, intent, intent.getLongExtra(DeviceAdminReceiver.EXTRA_NETWORK_LOGS_TOKEN, -1),
          intent.getIntExtra(DeviceAdminReceiver.EXTRA_NETWORK_LOGS_COUNT, 0));
    } else if (DeviceAdminReceiver.ACTION_SECURITY_LOGS_AVAILABLE.equals(action)) {
      onSecurityLogsAvailable(context, intent);
    }
  }
}
