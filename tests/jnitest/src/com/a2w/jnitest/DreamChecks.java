package com.a2w.jnitest;

import android.app.Instrumentation;
import android.app.UiAutomation;
import android.content.Intent;
import android.provider.Settings;
import java.util.concurrent.TimeUnit;

/** Dreams: Settings' screen saver screen, a dream's window and lifecycle, waking it, interactive dreams, the shell. */
final class DreamChecks {
  private DreamChecks() {}

  static void run(MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean pass;
      try {
        TileChecks.DONE.await(250, TimeUnit.SECONDS);   // after its dialogs
        pass = checks(t, b);
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "dreams", e);
        b.append(' ').append(e);
        pass = false;
      } finally {
        DONE.countDown();
      }
      final boolean ok = pass;
      t.runOnUiThread(() -> t.check("Dreams: screen saver settings, start now, window and lifecycle, waking, interactive dreams, shell", ok, b.toString()));
    }).start();
  }

  static final java.util.concurrent.CountDownLatch DONE = new java.util.concurrent.CountDownLatch(1);

  static String ev(String prefix, long ms) throws InterruptedException { return TestNotificationListener.await(prefix, ms); }

  static boolean checks(final MainActivity t, StringBuilder b) throws Exception {
    UiAutomation ui = new Instrumentation().getUiAutomation();
    // ---- Settings' screen saver screen: "Start now"
    final Intent settings = new Intent(Settings.ACTION_DREAM_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    AccessibilityServiceChecks.onMain(() -> t.startActivity(settings));
    boolean start = ControlsChecks.waitText("Screen saver") && ControlsChecks.waitText("Test dream") && AppWidgetChecks.clickExact("Start now")
        && "dream:attached:truetruefalse".equals(ev("dream:attached:", 3000)) && "dream:started:true".equals(ev("dream:started:", 3000))
        && ControlsChecks.waitText("Dreaming of sheep");
    b.append(" start:").append(start);

    // ---- a tap wakes a non-interactive dream: it finishes
    int w = t.getWindow().getDecorView().getWidth(), h = t.getWindow().getDecorView().getHeight();
    DisplayChecks.shell(ui, "input tap " + (w / 2) + " " + (h / 2));
    boolean wake = "dream:wakeup".equals(ev("dream:wakeup", 3000)) && "dream:stopped".equals(ev("dream:stopped", 3000))
        && "dream:detached".equals(ev("dream:detached", 3000)) && ControlsChecks.waitGone("Dreaming of sheep");
    b.append(" wake:").append(wake);

    // ---- the shell starts and stops the chosen dream (no wake up: stopped by the system)
    DisplayChecks.shell(ui, "cmd dreams start-dreaming");
    boolean shell = "dream:attached:truetruefalse".equals(ev("dream:attached:", 3000)) && "dream:started:true".equals(ev("dream:started:", 3000));
    DisplayChecks.shell(ui, "cmd dreams stop-dreaming");
    shell &= "dream:stopped".equals(ev("dream:stopped", 3000)) && "dream:detached".equals(ev("dream:detached", 3000))
        && TestNotificationListener.await("dream:wakeup", 500) == null;
    b.append(" shell:").append(shell);

    // ---- an interactive dream takes keys; back wakes it
    TestDreamService.interactiveNext = true;
    DisplayChecks.shell(ui, "cmd dreams start-dreaming");
    boolean interactive = "dream:attached:truetruetrue".equals(ev("dream:attached:", 3000)) && "dream:started:true".equals(ev("dream:started:", 3000));
    Thread.sleep(300);
    DisplayChecks.shell(ui, "input keyevent KEYCODE_A");
    interactive &= TestNotificationListener.await("dream:wakeup", 700) == null;
    DisplayChecks.shell(ui, "input keyevent BACK");
    interactive &= "dream:wakeup".equals(ev("dream:wakeup", 3000)) && "dream:stopped".equals(ev("dream:stopped", 3000));
    TestDreamService.interactiveNext = false;
    b.append(" interactive:").append(interactive);
    while (ev("dream:detached", 300) != null) { }
    return start && wake && shell && interactive;
  }
}
