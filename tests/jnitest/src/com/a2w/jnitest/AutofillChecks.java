package com.a2w.jnitest;

import android.app.Instrumentation;
import android.app.assist.AssistStructure;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.service.autofill.Dataset;
import android.service.autofill.FillEventHistory;
import android.service.autofill.FillRequest;
import android.service.autofill.SaveInfo;
import android.service.autofill.SaveRequest;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.view.autofill.AutofillId;
import android.view.autofill.AutofillManager;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** The app's own autofill service: set through Settings' request, then filling and saving a login form. */
final class AutofillChecks {
  private AutofillChecks() {}
  static final String TITLE = "autofill service: Settings' request, fill request with the AssistStructure, dataset dropdown, "
      + "filling, fill event history, save UI and save request, manual request, callbacks, data class checks";

  static void run(final MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean ok;
      try {
        ImeChecks.DONE.await(90, TimeUnit.SECONDS);   // after the input method check's activity
        ok = all(t, b);
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "autofill service", e);
        b.append(" error=").append(e);
        ok = false;
      }
      final boolean pass = ok;
      MAIN.post(() -> { t.check(TITLE, pass, b.toString()); DONE.countDown(); });
    }).start();
  }
  /** the check is over (the voice check waits for it) */
  static final CountDownLatch DONE = new CountDownLatch(1);

  static final Handler MAIN = new Handler(Looper.getMainLooper());
  static void onMain(Runnable r) throws InterruptedException {
    CountDownLatch l = new CountDownLatch(1);
    MAIN.post(() -> { try { r.run(); } finally { l.countDown(); } });
    l.await(5, TimeUnit.SECONDS);
  }
  /** a node with the text in any window */
  static AccessibilityNodeInfo findAnywhere(String text) throws InterruptedException {
    for (int i = 0; i < 40; i++) {
      for (AccessibilityWindowInfo w : new Instrumentation().getUiAutomation().getWindows()) {
        AccessibilityNodeInfo root = w.getRoot();
        if (root == null) continue;
        List<AccessibilityNodeInfo> l = root.findAccessibilityNodeInfosByText(text);
        if (!l.isEmpty()) return l.get(0);
      }
      Thread.sleep(100);
    }
    return null;
  }
  /** a tap at a node with the text in any window, once it is laid out */
  static boolean tapAnywhere(String text) throws InterruptedException {
    Rect r = new Rect();
    for (int i = 0; i < 40; i++) {
      AccessibilityNodeInfo n = findAnywhere(text);
      if (n == null) return false;
      n.getBoundsInScreen(r);
      if (!r.isEmpty()) break;
      Thread.sleep(100);
    }
    if (r.isEmpty()) return false;
    ImeChecks.tapAt(r.exactCenterX(), r.exactCenterY());
    return true;
  }
  static String text(android.widget.EditText e) throws InterruptedException {
    final String[] s = new String[1];
    onMain(() -> s[0] = e.getText().toString());
    return s[0];
  }
  static boolean hasEvent(FillEventHistory h, int type, String datasetId) {
    if (h == null || h.getEvents() == null) return false;
    for (FillEventHistory.Event e : h.getEvents()) {
      if (e.getType() == type && (datasetId == null || datasetId.equals(e.getDatasetId())) && e.getClientState() != null
          && "v".equals(e.getClientState().getString("k"))) return true;
    }
    return false;
  }

  static boolean all(final MainActivity t, StringBuilder b) throws Exception {
    final AutofillManager afm = t.getSystemService(AutofillManager.class);
    final ComponentName cn = new ComponentName(t, TestAutofillService.class);
    boolean before = afm.isAutofillSupported() && !afm.isEnabled() && !afm.hasEnabledAutofillServices() && afm.getAutofillServiceComponentName() == null;

    // the data classes' checks, as AOSP's
    boolean classes = false;
    try { new Dataset.Builder().build(); } catch (IllegalStateException e) { classes = true; }
    try { new SaveInfo.Builder(SaveInfo.SAVE_DATA_TYPE_PASSWORD, new AutofillId[0]); classes = false; } catch (IllegalArgumentException e) { /* expected */ }
    android.app.assist.AssistContent ac = new android.app.assist.AssistContent();
    ac.setWebUri(Uri.parse("https://example.com/a"));
    ac.setIntent(new Intent(Intent.ACTION_VIEW));
    ac.setStructuredData("{\"@type\":\"Thing\"}");
    android.os.Parcel acp = android.os.Parcel.obtain();
    ac.writeToParcel(acp, 0);
    acp.setDataPosition(0);
    android.app.assist.AssistContent ac2 = android.app.assist.AssistContent.CREATOR.createFromParcel(acp);
    acp.recycle();
    classes &= ac.isAppProvidedIntent() && "https://example.com/a".equals(String.valueOf(ac2.getWebUri())) && ac2.isAppProvidedIntent()
        && ac2.getStructuredData().contains("Thing") && Intent.ACTION_VIEW.equals(ac2.getIntent().getAction());

    // set through Settings' request
    onMain(() -> t.startActivity(new Intent(Settings.ACTION_REQUEST_SET_AUTOFILL_SERVICE, Uri.parse("package:" + t.getPackageName()))));
    boolean set = AccessibilityServiceChecks.click("OK");
    Thread.sleep(200);
    boolean enabled = afm.isEnabled() && afm.hasEnabledAutofillServices() && cn.equals(afm.getAutofillServiceComponentName())
        && cn.flattenToString().equals(Settings.Secure.getString(t.getContentResolver(), "autofill_service"));

    // a login form: focusing the username sends a fill request with the activity's structure
    final List<Integer> events = new ArrayList<>();
    final AutofillManager.AutofillCallback cb = new AutofillManager.AutofillCallback() {
      @Override public void onAutofillEvent(View view, int event) { synchronized (events) { events.add(event); } }
    };
    afm.registerCallback(cb);
    AutofillActivity.instance = null;
    onMain(() -> t.startActivity(new Intent(t, AutofillActivity.class)));
    for (int i = 0; i < 50 && (AutofillActivity.instance == null || !AutofillActivity.instance.hasWindowFocus()); i++) Thread.sleep(100);
    final AutofillActivity a = AutofillActivity.instance;
    if (a == null) { b.append(" activity=false"); return false; }
    onMain(() -> a.username.requestFocus());
    for (int i = 0; i < 50 && TestAutofillService.lastFill == null; i++) Thread.sleep(100);
    FillRequest req = TestAutofillService.lastFill;
    boolean request = false;
    if (req != null) {
      AssistStructure s = req.getFillContexts().get(0).getStructure();
      AssistStructure.ViewNode user = TestAutofillService.find(s, "username"), pass = TestAutofillService.find(s, "password");
      request = req.getFlags() == 0 && user != null && pass != null && user.getAutofillId().equals(a.username.getAutofillId())
          && user.getAutofillType() == View.AUTOFILL_TYPE_TEXT && "Username".contentEquals(user.getHint())
          && (pass.getInputType() & android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD) != 0
          && new ComponentName(t, AutofillActivity.class).equals(s.getActivityComponent())
          && a.username.getAutofillId().equals(req.getFillContexts().get(0).getFocusedId());
    }

    // the dataset in the dropdown: picking it fills both fields
    boolean picked = tapAnywhere("user1 dataset");
    for (int i = 0; i < 30 && !"pw1".equals(text(a.password)); i++) Thread.sleep(100);
    boolean filled = "user1".equals(text(a.username)) && "pw1".equals(text(a.password));
    boolean callbacks;
    synchronized (events) { callbacks = events.contains(AutofillManager.AutofillCallback.EVENT_INPUT_SHOWN) && events.contains(AutofillManager.AutofillCallback.EVENT_INPUT_HIDDEN); }
    FillEventHistory h = null;
    for (int i = 0; i < 20 && h == null; i++) { Thread.sleep(50); h = TestAutofillService.instance != null ? TestAutofillService.instance.getFillEventHistory() : null; }
    boolean history = hasEvent(h, FillEventHistory.Event.TYPE_DATASET_SELECTED, "ds1") && hasEvent(h, FillEventHistory.Event.TYPE_DATASETS_SHOWN, null);

    // a new password, then commit: the save UI, and the save request with the values
    onMain(() -> a.password.setText("pw2"));
    onMain(afm::commit);
    boolean saveUi = AccessibilityServiceChecks.click("Save");
    for (int i = 0; i < 30 && TestAutofillService.lastSave == null; i++) Thread.sleep(100);
    SaveRequest sr = TestAutofillService.lastSave;
    boolean saved = false;
    if (sr != null) {
      AssistStructure s = sr.getFillContexts().get(0).getStructure();
      AssistStructure.ViewNode pass = TestAutofillService.find(s, "password");
      saved = pass != null && pass.getAutofillValue() != null && "pw2".contentEquals(pass.getAutofillValue().getTextValue())
          && sr.getClientState() != null && "v".equals(sr.getClientState().getString("k"))
          && sr.getDatasetIds() != null && sr.getDatasetIds().contains("ds1");
    }

    // a manual request starts a new session with the manual flag
    int fillsBefore = TestAutofillService.fills;
    onMain(() -> afm.requestAutofill(a.username));
    for (int i = 0; i < 30 && TestAutofillService.fills == fillsBefore; i++) Thread.sleep(100);
    boolean manual = TestAutofillService.fills > fillsBefore && (TestAutofillService.lastFill.getFlags() & FillRequest.FLAG_MANUAL_REQUEST) != 0;
    onMain(afm::cancel);
    afm.unregisterCallback(cb);
    onMain(a::finish);
    Thread.sleep(200);
    onMain(afm::disableAutofillServices);
    boolean disabled = !afm.isEnabled() && afm.getAutofillServiceComponentName() == null;

    boolean all = before && classes && set && enabled && request && picked && filled && callbacks && history && saveUi && saved && manual && disabled;
    if (!all) {
      b.append(" before=").append(before).append(" classes=").append(classes).append(" set=").append(set).append(" enabled=").append(enabled)
          .append(" request=").append(request).append(" picked=").append(picked).append(" filled=").append(filled).append('/').append(text(a.username))
          .append(',').append(text(a.password)).append(" callbacks=").append(callbacks).append(events).append(" history=").append(history).append(h)
          .append(" saveUi=").append(saveUi).append(" saved=").append(saved).append(" manual=").append(manual).append(" disabled=").append(disabled)
          .append(" log=").append(TestAutofillService.log);
    }
    return all;
  }
}
