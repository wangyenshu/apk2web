// Ported from AOSP platform/frameworks/base@cc8bb19595c6 INotificationManager.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py. Only the methods the notification listener and
// condition provider services call (a2w.NotificationListeners implements them).
package android.app;

import android.app.NotificationChannel;
import android.content.ComponentName;
import android.content.pm.ParceledListSlice;
import android.os.IBinder;
import android.os.RemoteException;
import android.os.UserHandle;
import android.service.notification.Condition;
import android.service.notification.IConditionProvider;
import android.service.notification.INotificationListener;
import java.util.List;

/** @hide */
public interface INotificationManager extends android.os.IInterface {
  void registerListener(INotificationListener listener, ComponentName component, int userid) throws RemoteException;
  void unregisterListener(INotificationListener listener, int userid) throws RemoteException;
  void cancelNotificationFromListener(INotificationListener token, String pkg, String tag, int id) throws RemoteException;
  void cancelNotificationsFromListener(INotificationListener token, String[] keys) throws RemoteException;
  void snoozeNotificationUntilContextFromListener(INotificationListener token, String key, String snoozeCriterionId) throws RemoteException;
  void snoozeNotificationUntilFromListener(INotificationListener token, String key, long until) throws RemoteException;
  void requestBindListener(ComponentName component) throws RemoteException;
  void requestUnbindListener(INotificationListener token) throws RemoteException;
  void requestUnbindListenerComponent(ComponentName component) throws RemoteException;
  void requestBindProvider(ComponentName component) throws RemoteException;
  void requestUnbindProvider(IConditionProvider token) throws RemoteException;
  void setNotificationsShownFromListener(INotificationListener token, String[] keys) throws RemoteException;
  ParceledListSlice getActiveNotificationsFromListener(INotificationListener token, String[] keys, int trim) throws RemoteException;
  ParceledListSlice getSnoozedNotificationsFromListener(INotificationListener token, int trim) throws RemoteException;
  void clearRequestedListenerHints(INotificationListener token) throws RemoteException;
  void requestHintsFromListener(INotificationListener token, int hints) throws RemoteException;
  int getHintsFromListener(INotificationListener token) throws RemoteException;
  void requestInterruptionFilterFromListener(INotificationListener token, int interruptionFilter) throws RemoteException;
  int getInterruptionFilterFromListener(INotificationListener token) throws RemoteException;
  void setOnNotificationPostedTrimFromListener(INotificationListener token, int trim) throws RemoteException;
  void updateNotificationChannelFromPrivilegedListener(INotificationListener token, String pkg, UserHandle user, NotificationChannel channel) throws RemoteException;
  ParceledListSlice getNotificationChannelsFromPrivilegedListener(INotificationListener token, String pkg, UserHandle user) throws RemoteException;
  ParceledListSlice getNotificationChannelGroupsFromPrivilegedListener(INotificationListener token, String pkg, UserHandle user) throws RemoteException;
  void notifyConditions(String pkg, IConditionProvider provider, Condition[] conditions) throws RemoteException;
  void migrateNotificationFilter(INotificationListener token, int defaultTypes, List<String> disallowedPkgs) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements INotificationManager {
    public static final String DESCRIPTOR = "android.app.INotificationManager";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static INotificationManager asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof INotificationManager ? (INotificationManager) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
