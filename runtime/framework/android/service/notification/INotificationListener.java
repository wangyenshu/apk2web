// Ported from AOSP platform/frameworks/base@cc8bb19595c6 INotificationListener.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.service.notification;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationChannelGroup;
import android.content.pm.ParceledListSlice;
import android.os.Bundle;
import android.os.IBinder;
import android.os.RemoteException;
import android.os.UserHandle;
import android.service.notification.IStatusBarNotificationHolder;
import android.service.notification.NotificationRankingUpdate;
import android.service.notification.NotificationStats;
import android.service.notification.StatusBarNotification;
import java.util.List;
import java.util.Map;

/** @hide */
public interface INotificationListener extends android.os.IInterface {
  void onListenerConnected(NotificationRankingUpdate update) throws RemoteException;
  void onNotificationPosted(IStatusBarNotificationHolder notificationHolder, NotificationRankingUpdate update) throws RemoteException;
  void onStatusBarIconsBehaviorChanged(boolean hideSilentStatusIcons) throws RemoteException;
  void onNotificationRemoved(IStatusBarNotificationHolder notificationHolder, NotificationRankingUpdate update, NotificationStats stats, int reason) throws RemoteException;
  void onNotificationRankingUpdate(NotificationRankingUpdate update) throws RemoteException;
  void onListenerHintsChanged(int hints) throws RemoteException;
  void onInterruptionFilterChanged(int interruptionFilter) throws RemoteException;
  void onNotificationChannelModification(String pkgName, UserHandle user, NotificationChannel channel, int modificationType) throws RemoteException;
  void onNotificationChannelGroupModification(String pkgName, UserHandle user, NotificationChannelGroup group, int modificationType) throws RemoteException;
  void onNotificationEnqueuedWithChannel(IStatusBarNotificationHolder notificationHolder, NotificationChannel channel, NotificationRankingUpdate update) throws RemoteException;
  void onNotificationSnoozedUntilContext(IStatusBarNotificationHolder notificationHolder, String snoozeCriterionId) throws RemoteException;
  void onNotificationsSeen(List<String> keys) throws RemoteException;
  void onPanelRevealed(int items) throws RemoteException;
  void onPanelHidden() throws RemoteException;
  void onNotificationVisibilityChanged(String key, boolean isVisible) throws RemoteException;
  void onNotificationExpansionChanged(String key, boolean userAction, boolean expanded) throws RemoteException;
  void onNotificationDirectReply(String key) throws RemoteException;
  void onSuggestedReplySent(String key, CharSequence reply, int source) throws RemoteException;
  void onActionClicked(String key, Notification.Action action, int source) throws RemoteException;
  void onNotificationClicked(String key) throws RemoteException;
  void onAllowedAdjustmentsChanged() throws RemoteException;
  void onNotificationFeedbackReceived(String key, NotificationRankingUpdate update, Bundle feedback) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements INotificationListener {
    public static final String DESCRIPTOR = "android.service.notification.INotificationListener";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static INotificationListener asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof INotificationListener ? (INotificationListener) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
