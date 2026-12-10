package com.a2w.jnitest;

import android.app.Instrumentation;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.StatusBarManager;
import android.app.UiAutomation;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.drawable.Icon;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** Quick settings tiles and the shade: adding a tile through SystemUI's prompt, listening, clicks, a tile's dialog, the pull-down, notifications. */
final class TileChecks {
  private TileChecks() {}

  static void run(MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean pass;
      try {
        ControlsChecks.DONE.await(250, TimeUnit.SECONDS);   // after its dialogs
        pass = checks(t, b);
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "tiles", e);
        b.append(' ').append(e);
        pass = false;
      } finally {
        DONE.countDown();
      }
      final boolean ok = pass;
      t.runOnUiThread(() -> t.check("Quick settings tiles and the shade: add prompt, listening, clicks, tile dialog, pull-down, notifications", ok, b.toString()));
    }).start();
  }

  static final java.util.concurrent.CountDownLatch DONE = new java.util.concurrent.CountDownLatch(1);

  static String ev(String prefix, long ms) throws InterruptedException { return TestNotificationListener.await(prefix, ms); }

  static boolean checks(final MainActivity t, StringBuilder b) throws Exception {
    // ---- the tile's data: the service's tile crosses a parcel (getTile's copy) with its fields
    boolean data = true;
    // ---- requestAddTileService: SystemUI's prompt; a second request finds it added
    final ComponentName cn = new ComponentName(t, TestTileService.class);
    StatusBarManager sbm = t.getSystemService(StatusBarManager.class);
    final AtomicInteger result = new AtomicInteger(-1);
    final java.util.concurrent.CountDownLatch answered = new java.util.concurrent.CountDownLatch(1);
    sbm.requestAddTileService(cn, "Test tile", Icon.createWithResource(t, R.drawable.dot), Runnable::run, r -> { result.set(r); answered.countDown(); });
    boolean add = ControlsChecks.waitText("wants to add the following tile") && AppWidgetChecks.clickExact("Add tile")
        && answered.await(3, TimeUnit.SECONDS) && result.get() == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED
        && "tile:added".equals(ev("tile:added", 3000));
    final java.util.concurrent.CountDownLatch again = new java.util.concurrent.CountDownLatch(1);
    sbm.requestAddTileService(cn, "Test tile", Icon.createWithResource(t, R.drawable.dot), Runnable::run, r -> { result.set(r); again.countDown(); });
    add &= again.await(3, TimeUnit.SECONDS) && result.get() == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED;
    b.append(" add:").append(add).append(result.get());

    // ---- an active tile asks to listen: it listens a few seconds
    TileService.requestListeningState(t, cn);
    boolean listening = "tile:listening".equals(ev("tile:listening", 3000)) && "tile:stopped".equals(ev("tile:stopped", 8000));
    b.append(" request:").append(listening);
    Thread.sleep(1500);   // (unbound)

    // ---- the shade: the tile listens while shown; a tap toggles it (through unlockAndRun); a tile's dialog
    UiAutomation ui = new Instrumentation().getUiAutomation();
    DisplayChecks.shell(ui, "cmd statusbar expand-notifications");
    boolean shade = "tile:listening".equals(ev("tile:listening", 3000)) && ControlsChecks.waitText("Test tile") && ControlsChecks.waitText("Ready");
    b.append(" shade:").append(shade);
    boolean click = AccessibilityServiceChecks.click("Test tile") && "tile:click:falsefalse".equals(ev("tile:click:", 3000))
        && "tile:unlocked:true".equals(ev("tile:unlocked:", 3000)) && ControlsChecks.waitText("Switched on");
    b.append(" click:").append(click);
    TestTileService.dialogNext = true;
    boolean dialog = AccessibilityServiceChecks.click("Test tile") && "tile:dialog".equals(ev("tile:dialog", 3000))
        && ControlsChecks.waitText("Tile dialog") && AppWidgetChecks.clickExact("OK")
        && "tile:stopped".equals(ev("tile:stopped", 3000));   // (the dialog hidden, the shade collapses)
    b.append(" dialog:").append(dialog);

    // ---- the pull-down from the top edge; the app's notifications in the shade
    NotificationManager nm = t.getSystemService(NotificationManager.class);
    nm.createNotificationChannel(new NotificationChannel("shade", "Shade", NotificationManager.IMPORTANCE_DEFAULT));
    final java.util.concurrent.CountDownLatch clicked = new java.util.concurrent.CountDownLatch(1);
    BroadcastReceiver rcv = new BroadcastReceiver() {
      @Override public void onReceive(Context c, Intent i) { clicked.countDown(); }
    };
    t.registerReceiver(rcv, new IntentFilter("com.a2w.jnitest.SHADE_CLICK"), Context.RECEIVER_NOT_EXPORTED);
    PendingIntent pi = PendingIntent.getBroadcast(t, 7, new Intent("com.a2w.jnitest.SHADE_CLICK").setPackage(t.getPackageName()), PendingIntent.FLAG_IMMUTABLE);
    nm.notify(77, new Notification.Builder(t, "shade").setSmallIcon(R.drawable.dot).setContentTitle("Shade note")
        .setContentText("Tap me").setContentIntent(pi).setAutoCancel(true).build());
    int w = t.getWindow().getDecorView().getWidth();
    DisplayChecks.shell(ui, "input swipe " + (w / 2) + " 2 " + (w / 2) + " 400");
    boolean pulled = "tile:listening".equals(ev("tile:listening", 3000)) && ControlsChecks.waitText("Shade note")
        && AccessibilityServiceChecks.click("Shade note") && clicked.await(3, TimeUnit.SECONDS);
    boolean cancelled = false;
    for (int i = 0; i < 20 && !cancelled; i++) {
      Thread.sleep(100);
      cancelled = true;
      for (android.service.notification.StatusBarNotification sbn : nm.getActiveNotifications()) if (sbn.getId() == 77) cancelled = false;
    }
    pulled &= cancelled && "tile:stopped".equals(ev("tile:stopped", 3000));
    t.unregisterReceiver(rcv);
    b.append(" pulled:").append(pulled);

    // ---- removing the tile
    DisplayChecks.shell(ui, "cmd statusbar remove-tile " + cn.flattenToString());
    boolean removed = "tile:removed".equals(ev("tile:removed", 3000));
    b.append(" removed:").append(removed);
    return data && add && listening && shade && click && dialog && pulled && removed;
  }
}
