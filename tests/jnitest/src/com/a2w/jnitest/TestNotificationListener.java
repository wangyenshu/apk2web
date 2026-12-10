package com.a2w.jnitest;

import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import java.util.ArrayList;

/** A notification listener the checks turn on through Settings' notification access screen; it records what it hears. */
public class TestNotificationListener extends NotificationListenerService {
  static volatile TestNotificationListener instance;
  static final ArrayList<String> events = new ArrayList<>();
  static volatile RankingMap lastRanking;

  static void add(String e) {
    synchronized (events) {
      events.add(e);
      events.notifyAll();
    }
  }
  /** waits for an event starting with the prefix (and takes it) */
  static String await(String prefix, long ms) throws InterruptedException {
    long until = System.currentTimeMillis() + ms;
    synchronized (events) {
      while (true) {
        for (int i = 0; i < events.size(); i++) if (events.get(i).startsWith(prefix)) return events.remove(i);
        long left = until - System.currentTimeMillis();
        if (left <= 0) return null;
        events.wait(left);
      }
    }
  }

  @Override public void onListenerConnected() { instance = this; add("connected"); }
  @Override public void onListenerDisconnected() { instance = null; add("disconnected"); }
  @Override public void onNotificationPosted(StatusBarNotification sbn, RankingMap rankingMap) {
    lastRanking = rankingMap;
    add("posted:" + sbn.getId() + ":" + sbn.getKey());
  }
  @Override public void onNotificationRemoved(StatusBarNotification sbn, RankingMap rankingMap, int reason) {
    lastRanking = rankingMap;
    add("removed:" + sbn.getId() + ":" + reason);
  }
  @Override public void onInterruptionFilterChanged(int interruptionFilter) { add("filter:" + interruptionFilter); }
  @Override public void onListenerHintsChanged(int hints) { add("hints:" + hints); }
}
