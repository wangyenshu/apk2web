package com.a2w.jnitest;

import android.app.ActivityOptions;
import android.app.Instrumentation;
import android.app.KeyguardManager;
import android.app.LocaleManager;
import android.app.PendingIntent;
import android.app.Presentation;
import android.app.ProgressDialog;
import android.app.TaskStackBuilder;
import android.app.UiModeManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;
import android.os.Handler;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.TextView;

/**
 * android.app: callers, TaskStackBuilder, ActivityOptions (refused displays and lock task, a usage time report),
 * activity monitors, per-app locales and night mode, the keyguard, contrast, ProgressDialog, Presentation and the
 * manifest's AppComponentFactory.
 */
final class AppChecks {
  private AppChecks() {}

  static void run(final MainActivity t) {
    final StringBuilder b = new StringBuilder();
    try {
      String pkg = t.getPackageName();
      // the page started this activity, as a launcher of another uid would
      b.append("caller=").append(t.getInitialCaller() != null && t.getInitialCaller().getUid() == android.os.Process.INVALID_UID
          && t.getInitialCaller().getPackage() == null && t.getLaunchedFromUid() == android.os.Process.INVALID_UID && t.getReferrer() == null);
      // the manifest's AppComponentFactory made the application, activities and the documents provider
      b.append(" factory=").append(TestComponentFactory.applications == 1 && TestComponentFactory.activities >= 2
          && TestComponentFactory.providers >= 1);
      // TaskStackBuilder: the probe's parent stack from the manifest
      TaskStackBuilder tsb = TaskStackBuilder.create(t).addNextIntentWithParentStack(new Intent(t, ProbeActivity.class));
      Intent[] stack = tsb.getIntents();
      boolean tasks = tsb.getIntentCount() == 2 && stack[0].getComponent().getClassName().equals(MainActivity.class.getName())
          && (stack[0].getFlags() & Intent.FLAG_ACTIVITY_CLEAR_TASK) != 0 && tsb.editIntentAt(1).getComponent().getClassName().equals(ProbeActivity.class.getName())
          && tsb.getPendingIntent(1, PendingIntent.FLAG_IMMUTABLE) != null;
      b.append(" stack=").append(tasks);
      // ActivityOptions: the Bundle form; another display and lock task mode are refused
      Bundle custom = ActivityOptions.makeCustomAnimation(t, android.R.anim.fade_in, android.R.anim.fade_out).toBundle();
      View anchor = t.getWindow().getDecorView();
      Bundle scene = ActivityOptions.makeSceneTransitionAnimation(t, anchor, "hero").toBundle();
      ActivityOptions bounds = ActivityOptions.makeBasic().setLaunchBounds(new android.graphics.Rect(1, 2, 3, 4));
      boolean opts = custom.getInt("android:activity.animType") == 1 && custom.getInt("android:activity.animEnterRes") == android.R.anim.fade_in
          && scene.getInt("android:activity.animType") == 6 && bounds.getLaunchBounds().right == 3 && ActivityOptions.makeBasic().getLaunchDisplayId() == -1;
      boolean refusedDisplay = false, refusedLock = false;
      try { t.startActivity(new Intent(t, ProbeActivity.class), ActivityOptions.makeBasic().setLaunchDisplayId(3).toBundle()); }
      catch (SecurityException e) { refusedDisplay = e.getMessage().contains("launchDisplayId=3"); }
      try { t.startActivity(new Intent(t, ProbeActivity.class), ActivityOptions.makeBasic().setLockTaskEnabled(true).toBundle()); }
      catch (SecurityException e) { refusedLock = e.getMessage().contains("lockTaskMode=true"); }
      b.append(" options=").append(opts && refusedDisplay && refusedLock);
      // the keyguard never shows; it is secure with a platform authenticator (the credential can then be confirmed);
      // dismissing it fails, after the call
      KeyguardManager km = t.getSystemService(KeyguardManager.class);
      final String[] dismissed = {"none"};
      km.requestDismissKeyguard(t, new KeyguardManager.KeyguardDismissCallback() {
        @Override public void onDismissError() { dismissed[0] = "error"; }
        @Override public void onDismissSucceeded() { dismissed[0] = "succeeded"; }
      });
      boolean secure = t.getSystemService(android.hardware.biometrics.BiometricManager.class)
          .canAuthenticate(android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL) == android.hardware.biometrics.BiometricManager.BIOMETRIC_SUCCESS;
      boolean keyguard = km.isDeviceSecure() == secure && km.isKeyguardSecure() == secure && !km.isKeyguardLocked() && !km.isDeviceLocked()
          && (km.createConfirmDeviceCredentialIntent("a", "b") != null) == secure
          && "none".equals(dismissed[0]);
      // UI mode and locales: a normal device; the app has no locales of its own yet
      UiModeManager um = t.getSystemService(UiModeManager.class);
      LocaleManager lm = t.getSystemService(LocaleManager.class);
      boolean ui = um.getCurrentModeType() == android.content.res.Configuration.UI_MODE_TYPE_NORMAL && um.getContrast() == 0f
          && lm.getApplicationLocales().isEmpty() && !lm.getSystemLocales().isEmpty() && lm.getOverrideLocaleConfig() == null;
      boolean otherPkg = false;
      try { lm.getApplicationLocales("com.example.other"); } catch (SecurityException e) { otherPkg = true; }
      lm.setOverrideLocaleConfig(new android.app.LocaleConfig(android.os.LocaleList.forLanguageTags("de,fr")));
      ui &= otherPkg && "de,fr".equals(lm.getOverrideLocaleConfig().getSupportedLocales().toLanguageTags())
          && new android.app.LocaleConfig(t).getStatus() == android.app.LocaleConfig.STATUS_SUCCESS;
      lm.setOverrideLocaleConfig(null);
      ui &= new android.app.LocaleConfig(t).getStatus() == android.app.LocaleConfig.STATUS_NOT_SPECIFIED;
      // a presentation needs a presentation display: the page's is not one
      boolean presentation = false;
      try { new Presentation(t, t.getWindowManager().getDefaultDisplay()).show(); } catch (WindowManager.InvalidDisplayException e) { presentation = true; }
      // ProgressDialog (AOSP's): the horizontal style's number and percent
      final ProgressDialog pd = new ProgressDialog(t);
      pd.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);
      pd.setMax(200);
      pd.setMessage("loading");
      pd.show();
      pd.setProgress(50);
      pd.setSecondaryProgress(80);
      pd.incrementSecondaryProgressBy(10);
      // the probe: started with a usage time report; a non-blocking monitor sees it made
      final long[] usage = {-1};
      t.registerReceiver(new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
          usage[0] = i.getLongExtra(ActivityOptions.EXTRA_USAGE_TIME_REPORT, -1);
          Bundle p = i.getBundleExtra(ActivityOptions.EXTRA_USAGE_TIME_REPORT_PACKAGES);
          if (p == null || p.getLong(c.getPackageName(), -1) != usage[0]) usage[0] = -2;
        }
      }, new IntentFilter("com.a2w.jnitest.USAGE"));
      ActivityOptions ao = ActivityOptions.makeCustomAnimation(t, android.R.anim.fade_in, android.R.anim.fade_out);
      ao.requestUsageTimeReport(PendingIntent.getBroadcast(t, 3, new Intent("com.a2w.jnitest.USAGE").setPackage(pkg), PendingIntent.FLAG_IMMUTABLE));
      final Instrumentation.ActivityMonitor seen = new Instrumentation().addMonitor(ProbeActivity.class.getName(), null, false);
      t.startActivity(new Intent(t, ProbeActivity.class), ao.toBundle());
      final boolean keyguard0 = keyguard, ui0 = ui, presentation0 = presentation;
      new Handler().postDelayed(() -> {
        String texts = texts(pd.getWindow().getDecorView());
        boolean progress = texts.contains("50/200") && texts.contains("25%") && pd.getSecondaryProgress() == 90 && pd.getMax() == 200;
        pd.dismiss();
        b.append(" keyguard=").append(keyguard0 && "error".equals(dismissed[0])).append(" ui=").append(ui0)
            .append(" presentation=").append(presentation0).append(" progress=").append(progress);
        if (!progress) b.append(" (").append(texts).append(")");
      }, 60);
      final long started = android.os.SystemClock.elapsedRealtime();
      new Handler().postDelayed(new Runnable() {
        @Override public void run() {
          if ((!ProbeActivity.done || usage[0] == -1) && android.os.SystemClock.elapsedRealtime() - started < 5000) { new Handler().postDelayed(this, 100); return; }
          new Instrumentation().removeMonitor(seen);
          b.append(" probe=[").append(ProbeActivity.log).append("] monitor=").append(seen.getHits() == 1 && seen.getLastActivity() instanceof ProbeActivity)
              .append(" usage=").append(usage[0]).append(" factory.last=").append(TestComponentFactory.lastActivity);
          String l = b.toString();
          boolean ok = !l.contains("false") && l.contains("configChanges=4") && usage[0] >= 200 && l.contains("monitor=true");
          t.check("android.app: callers, AppComponentFactory, TaskStackBuilder, ActivityOptions (usage time report, refused displays "
              + "and lock task), activity monitors, per-app locales and night mode, keyguard, ProgressDialog, Presentation", ok, l);
        }
      }, 400);
    } catch (Throwable e) { t.check("android.app", false, b + " " + e); android.util.Log.e("JNITEST", "app", e); }
  }

  static String texts(View v) {
    StringBuilder sb = new StringBuilder();
    if (v instanceof TextView) sb.append(((TextView) v).getText()).append('|');
    if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) sb.append(texts(((ViewGroup) v).getChildAt(i)));
    return sb.toString();
  }
}
