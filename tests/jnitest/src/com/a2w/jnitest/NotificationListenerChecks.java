package com.a2w.jnitest;

import android.app.Notification;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Intent;
import android.net.Uri;
import android.os.Parcel;
import android.provider.Settings;
import android.service.notification.Condition;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import java.util.Arrays;

/** Notification listeners: access through Settings, posted and removed notifications with rankings, cancel, snooze, filters, hints. */
final class NotificationListenerChecks {
  private NotificationListenerChecks() {}

  static void run(MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean pass;
      try {
        // after the voice interaction check, the last of the checks with windows and dialogs this one's would cover
        VoiceChecks.DONE.await(150, java.util.concurrent.TimeUnit.SECONDS);
        pass = checks(t, b);
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "notification listener", e);
        b.append(' ').append(e);
        pass = false;
      }
      final boolean ok = pass;
      t.runOnUiThread(() -> {
        t.check("NotificationListenerService: access, posted and removed notifications, rankings, cancel, snooze, filters", ok, b.toString());
        DONE.countDown();
      });
    }).start();
  }
  static final java.util.concurrent.CountDownLatch DONE = new java.util.concurrent.CountDownLatch(1);

  @SuppressWarnings("deprecation")
  static Notification note(MainActivity t, String title, boolean ongoing) {
    return new Notification.Builder(t).setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title).setOngoing(ongoing).build();
  }

  static boolean checks(MainActivity t, StringBuilder b) throws Exception {
    NotificationManager nm = (NotificationManager) t.getSystemService(android.content.Context.NOTIFICATION_SERVICE);
    ComponentName cn = new ComponentName(t, TestNotificationListener.class);
    boolean before = !nm.isNotificationListenerAccessGranted(cn);

    // the user allows access in the listener's details screen
    AccessibilityServiceChecks.onMain(() -> t.startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
        .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, cn.flattenToString())));
    boolean allowed = AccessibilityServiceChecks.click("Allow");
    boolean connected = TestNotificationListener.await("connected", 5000) != null;
    TestNotificationListener l = TestNotificationListener.instance;
    boolean granted = nm.isNotificationListenerAccessGranted(cn);
    b.append("access:").append(before).append(allowed).append(connected).append(granted);
    if (l == null) return false;

    // a posted notification, its ranking; the listener reads and cancels it
    nm.notify("nl", 1, note(t, "first", false));
    String posted = TestNotificationListener.await("posted:1:", 3000);
    String key = posted == null ? "" : posted.substring("posted:1:".length());
    NotificationListenerService.RankingMap map = TestNotificationListener.lastRanking;
    NotificationListenerService.Ranking r = new NotificationListenerService.Ranking();
    boolean ranked = map != null && map.getRanking(key, r) && r.getRank() == 0 && r.matchesInterruptionFilter()
        && Arrays.asList(map.getOrderedKeys()).contains(key) && key.equals(r.getKey());
    Parcel p = Parcel.obtain();
    map.writeToParcel(p, 0);
    p.setDataPosition(0);
    NotificationListenerService.RankingMap map2 = NotificationListenerService.RankingMap.CREATOR.createFromParcel(p);
    p.recycle();
    ranked &= map2.equals(map);
    StatusBarNotification[] active = l.getActiveNotifications();
    StatusBarNotification[] one = l.getActiveNotifications(new String[] {key});
    boolean read = active.length == 1 && one.length == 1 && one[0].getId() == 1 && "nl".equals(one[0].getTag())
        && "first".equals(one[0].getNotification().extras.getString(Notification.EXTRA_TITLE));
    l.cancelNotification(key);
    boolean canceled = ("removed:1:" + NotificationListenerService.REASON_LISTENER_CANCEL).equals(TestNotificationListener.await("removed:1:", 3000))
        && nm.getActiveNotifications().length == 0;
    b.append(" posted:").append(posted != null).append(ranked).append(read).append(canceled);

    // cancel all leaves the ongoing; the app's own cancel
    nm.notify(2, note(t, "ongoing", true));
    nm.notify(3, note(t, "plain", false));
    TestNotificationListener.await("posted:2:", 3000);
    TestNotificationListener.await("posted:3:", 3000);
    l.cancelAllNotifications();
    boolean all = ("removed:3:" + NotificationListenerService.REASON_LISTENER_CANCEL_ALL).equals(TestNotificationListener.await("removed:3:", 3000))
        && l.getActiveNotifications().length == 1;
    nm.cancel(2);
    all &= ("removed:2:" + NotificationListenerService.REASON_APP_CANCEL).equals(TestNotificationListener.await("removed:2:", 3000));
    b.append(" cancelAll:").append(all);

    // snoozed for half a second, then posted again
    nm.notify(4, note(t, "later", false));
    String p4 = TestNotificationListener.await("posted:4:", 3000);
    String k4 = p4 == null ? "" : p4.substring("posted:4:".length());
    l.snoozeNotification(k4, 500);
    boolean snoozed = ("removed:4:" + NotificationListenerService.REASON_SNOOZED).equals(TestNotificationListener.await("removed:4:", 3000))
        && l.getSnoozedNotifications().length == 1;
    snoozed &= TestNotificationListener.await("posted:4:", 3000) != null && l.getSnoozedNotifications().length == 0;
    nm.cancel(4);
    TestNotificationListener.await("removed:4:", 3000);
    b.append(" snooze:").append(snoozed);

    // do not disturb and hints
    l.requestInterruptionFilter(NotificationListenerService.INTERRUPTION_FILTER_PRIORITY);
    boolean filter = ("filter:" + NotificationListenerService.INTERRUPTION_FILTER_PRIORITY).equals(TestNotificationListener.await("filter:", 3000))
        && nm.getCurrentInterruptionFilter() == NotificationManager.INTERRUPTION_FILTER_PRIORITY
        && l.getCurrentInterruptionFilter() == NotificationListenerService.INTERRUPTION_FILTER_PRIORITY;
    l.requestInterruptionFilter(NotificationListenerService.INTERRUPTION_FILTER_ALL);
    filter &= TestNotificationListener.await("filter:", 3000) != null && nm.getCurrentInterruptionFilter() == NotificationManager.INTERRUPTION_FILTER_ALL;
    l.requestListenerHints(NotificationListenerService.HINT_HOST_DISABLE_EFFECTS);
    boolean hints = ("hints:" + NotificationListenerService.HINT_HOST_DISABLE_EFFECTS).equals(TestNotificationListener.await("hints:", 3000))
        && l.getCurrentListenerHints() == NotificationListenerService.HINT_HOST_DISABLE_EFFECTS;
    l.clearRequestedListenerHints();
    hints &= "hints:0".equals(TestNotificationListener.await("hints:", 3000));
    b.append(" filter:").append(filter).append(" hints:").append(hints);

    // unbinding and rebinding; then the user turns access off
    l.requestUnbind();
    boolean unbound = TestNotificationListener.await("disconnected", 3000) != null;
    NotificationListenerService.requestRebind(cn);
    boolean rebound = TestNotificationListener.await("connected", 3000) != null;
    AccessibilityServiceChecks.onMain(() -> t.startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
        .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, cn.flattenToString())));
    boolean off = AccessibilityServiceChecks.click("Turn off") && TestNotificationListener.await("disconnected", 3000) != null
        && !nm.isNotificationListenerAccessGranted(cn);
    b.append(" binding:").append(unbound).append(rebound).append(off);

    // conditions (for condition providers)
    Uri id = Condition.newId(t).appendPath("rule").build();
    Condition c = new Condition(id, "Until 9:00", "line one", "line two", 0, Condition.STATE_TRUE, Condition.SOURCE_SCHEDULE, Condition.FLAG_RELEVANT_NOW);
    Parcel cp = Parcel.obtain();
    c.writeToParcel(cp, 0);
    cp.setDataPosition(0);
    Condition c2 = Condition.CREATOR.createFromParcel(cp);
    cp.recycle();
    boolean cond = c.equals(c2) && c.copy().equals(c) && c2.source == Condition.SOURCE_SCHEDULE && Condition.isValidId(id, t.getPackageName())
        && "STATE_TRUE".equals(Condition.stateToString(Condition.STATE_TRUE)) && c.toString().contains("Until 9:00") && c2.flags == Condition.FLAG_RELEVANT_NOW
        && new Condition(id, "s", Condition.STATE_FALSE).source == Condition.SOURCE_UNKNOWN;
    b.append(" condition:").append(cond);
    return before && allowed && connected && granted && posted != null && ranked && read && canceled && all && snoozed && filter && hints
        && unbound && rebound && off && cond;
  }
}
