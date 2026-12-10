package com.a2w.jnitest;

import android.app.Instrumentation;
import android.app.role.RoleManager;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.service.voice.VoiceInteractionService;
import android.service.voice.VoiceInteractionSession;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** The app's own digital assistant: picked in Settings, its session with the assist data, a voice activity's confirmation. */
final class VoiceChecks {
  private VoiceChecks() {}
  static final String TITLE = "voice interaction: Settings' assistant screen, role, service ready, session shown with assist data and screenshot, "
      + "voice activity and its confirmation request, hide and finish, shutdown";

  static void run(final MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean ok;
      try {
        InlineChecks.DONE.await(200, TimeUnit.SECONDS);   // after the autofill and inline checks' activities
        ok = all(t, b);
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "voice interaction", e);
        b.append(" error=").append(e);
        ok = false;
      }
      final boolean pass = ok;
      MAIN.post(() -> { t.check(TITLE, pass, b.toString()); DONE.countDown(); });
    }).start();
  }
  static final CountDownLatch DONE = new CountDownLatch(1);

  static final Handler MAIN = new Handler(Looper.getMainLooper());
  static void onMain(Runnable r) throws InterruptedException {
    CountDownLatch l = new CountDownLatch(1);
    MAIN.post(() -> { try { r.run(); } finally { l.countDown(); } });
    l.await(5, TimeUnit.SECONDS);
  }
  /** a tap on a list item of the active window, once it is laid out */
  static boolean tapItem(String text) throws InterruptedException {
    for (int i = 0; i < 40; i++) {
      AccessibilityNodeInfo root = new Instrumentation().getUiAutomation().getRootInActiveWindow();
      if (root != null) {
        for (AccessibilityNodeInfo n : root.findAccessibilityNodeInfosByText(text)) {
          Rect r = new Rect();
          n.getBoundsInScreen(r);
          if (!r.isEmpty()) { ImeChecks.tapAt(r.exactCenterX(), r.exactCenterY()); return true; }
        }
      }
      Thread.sleep(100);
    }
    return false;
  }

  static boolean all(final MainActivity t, StringBuilder b) throws Exception {
    final RoleManager rm = t.getSystemService(RoleManager.class);
    final ComponentName cn = new ComponentName(t, TestVoiceService.class);
    Intent req = rm.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT);
    boolean roles = rm.isRoleAvailable(RoleManager.ROLE_ASSISTANT) && !rm.isRoleHeld(RoleManager.ROLE_ASSISTANT)
        && !rm.isRoleAvailable(RoleManager.ROLE_EMERGENCY) && RoleManager.ROLE_ASSISTANT.equals(req.getStringExtra("android.intent.extra.ROLE_NAME"))
        && !VoiceInteractionService.isActiveService(t, cn);

    // picked in Settings' assistant screen: the service is bound and ready
    onMain(() -> t.startActivity(new Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)));
    boolean picked = tapItem("jnitest voice");
    boolean ready = TestVoiceService.await("ready", 5000) && rm.isRoleHeld(RoleManager.ROLE_ASSISTANT) && VoiceInteractionService.isActiveService(t, cn);
    if (!ready) { b.append(" roles=").append(roles).append(" picked=").append(picked).append(" ready=false log=").append(TestVoiceService.log); return false; }

    // a session with the assist data and a screenshot
    final Bundle args = new Bundle();
    args.putString("q", "hi");
    onMain(() -> TestVoiceService.instance.showSession(args, VoiceInteractionSession.SHOW_WITH_ASSIST | VoiceInteractionSession.SHOW_WITH_SCREENSHOT));
    boolean shown = TestVoiceService.await("show", 5000) && TestVoiceSession.showArgs != null && "hi".equals(TestVoiceSession.showArgs.getString("q"))
        && (TestVoiceSession.showFlags & VoiceInteractionSession.SHOW_WITH_ASSIST) != 0 && TestVoiceService.saw("prepare");
    boolean assist = TestVoiceService.await("assist", 5000);
    VoiceInteractionSession.AssistState st = TestVoiceSession.assist;
    if (assist) {
      assist = st.getAssistStructure() != null && st.getAssistStructure().getWindowNodeCount() > 0 && st.getAssistStructure().getActivityComponent() != null
          && st.getAssistContent() != null && st.getAssistContent().getIntent() != null
          && st.getAssistData() != null && t.getPackageName().equals(st.getAssistData().getString(Intent.EXTRA_ASSIST_PACKAGE))
          && st.getActivityId() != null && st.getIndex() == 0 && st.getCount() == 1;
    }
    boolean screenshot = TestVoiceService.await("screenshot", 5000) && TestVoiceSession.screenshot != null && TestVoiceSession.screenshot.getWidth() > 0;
    boolean window = AutofillChecks.findAnywhere("jnitest assistant") != null;

    // a voice activity: started by the session, it is a voice interaction root, and its confirmation is answered
    onMain(() -> TestVoiceSession.instance.startVoiceActivity(new Intent("com.a2w.jnitest.VOICE").setClass(t, VoiceActivity.class)));
    boolean voiceActivity = TestVoiceService.await("confirmed", 5000) && VoiceActivity.voice && VoiceActivity.root && VoiceActivity.localSupported
        && VoiceActivity.confirmed && "v".equals(VoiceActivity.result) && "Are you sure?".equals(TestVoiceSession.prompt);

    // hidden, then finished
    onMain(() -> TestVoiceSession.instance.hide());
    boolean hidden = TestVoiceService.await("hide", 3000);
    onMain(() -> TestVoiceSession.instance.finish());
    boolean finished = TestVoiceService.await("session destroy", 3000);

    // "None": the service shuts down
    onMain(() -> t.startActivity(new Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)));
    boolean none = tapItem("None") && TestVoiceService.await("shutdown", 5000) && !rm.isRoleHeld(RoleManager.ROLE_ASSISTANT);

    boolean all = roles && picked && ready && shown && assist && screenshot && window && voiceActivity && hidden && finished && none;
    if (!all) {
      b.append(" roles=").append(roles).append(" picked=").append(picked).append(" shown=").append(shown).append(" assist=").append(assist)
          .append(" screenshot=").append(screenshot).append(" window=").append(window).append(" voiceActivity=").append(voiceActivity)
          .append('/').append(VoiceActivity.voice).append(VoiceActivity.root).append(VoiceActivity.localSupported).append(VoiceActivity.confirmed)
          .append(VoiceActivity.result).append(TestVoiceSession.prompt).append(" hidden=").append(hidden).append(" finished=").append(finished)
          .append(" none=").append(none).append(" log=").append(TestVoiceService.log);
    }
    return all;
  }
}
