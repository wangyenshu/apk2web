package com.a2w.jnitest;

import android.app.Instrumentation;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Parcel;
import android.preference.EditTextPreference;
import android.preference.Preference;
import android.preference.PreferenceActivity;
import android.preference.PreferenceManager;
import android.preference.PreferenceScreen;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/** android.preference: headers, a fragment's preferences, their rows, dialogs, the sound picker, a nested screen. */
@SuppressWarnings("deprecation")
final class PreferenceChecks {
  private PreferenceChecks() {}

  static void run(MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean pass;
      try {
        NsdCompanionChecks.DONE.await(250, TimeUnit.SECONDS);   // after its dialogs
        pass = checks(t, b);
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "preferences", e);
        b.append(' ').append(e);
        pass = false;
      }
      final boolean ok = pass;
      t.runOnUiThread(() -> { t.check("Preferences: headers, fragment, rows, dialogs, sound picker, nested screen", ok, b.toString()); DONE.countDown(); });
    }).start();
  }
  static final java.util.concurrent.CountDownLatch DONE = new java.util.concurrent.CountDownLatch(1);

  static volatile String lastMiss;
  /** clicks the clickable node holding the text (a list row: the row) */
  static boolean clickRow(String text) throws InterruptedException {
    for (int i = 0; i < 40; i++) {
      AccessibilityNodeInfo root = new Instrumentation().getUiAutomation().getRootInActiveWindow();
      if (root != null) {
        for (AccessibilityNodeInfo n : root.findAccessibilityNodeInfosByText(text)) {
          if (n.getText() == null || !text.contentEquals(n.getText())) continue;
          for (AccessibilityNodeInfo p = n; p != null; p = p.getParent()) {
            if (!p.isClickable()) continue;
            // on the UI thread, as a touch would be (the action runs on the caller's thread)
            final AccessibilityNodeInfo row = p;
            final boolean[] done = {false, false};
            AccessibilityServiceChecks.onMain(() -> { done[1] = true; done[0] = row.performAction(AccessibilityNodeInfo.ACTION_CLICK); });
            if (!done[0]) {
              lastMiss = text + ":ran=" + done[1] + ",enabled=" + row.isEnabled() + ",visible=" + row.isVisibleToUser() + ",refresh=" + row.refresh()
                  + ",actions=" + row.getActionList();
            }
            return done[0];
          }
        }
      }
      Thread.sleep(100);
    }
    return false;
  }

  /** the nodes holding the text and their ancestors (class:clickable), for a failure's message */
  static String describe(String text) {
    StringBuilder d = new StringBuilder();
    AccessibilityNodeInfo root = new Instrumentation().getUiAutomation().getRootInActiveWindow();
    if (root == null) return "[no root]";
    for (AccessibilityNodeInfo n : root.findAccessibilityNodeInfosByText(text)) {
      d.append('[');
      for (AccessibilityNodeInfo p = n; p != null; p = p.getParent()) d.append(p.getClassName()).append(':').append(p.isClickable()).append(' ');
      d.append(']');
    }
    return d.length() == 0 ? "[none in " + root.getClassName() + "]" : d.toString();
  }

  interface Cond { boolean ok(); }
  static boolean poll(Cond c) throws InterruptedException {
    for (int i = 0; i < 40; i++) { if (c.ok()) return true; Thread.sleep(100); }
    return false;
  }

  static boolean checks(final MainActivity t, StringBuilder b) throws Exception {
    final SharedPreferences sp = PreferenceManager.getDefaultSharedPreferences(t);
    sp.edit().clear().commit();
    boolean name = (t.getPackageName() + "_preferences").equals(PreferenceManager.getDefaultSharedPreferencesName(t));

    // ---- a header, parceled
    PreferenceActivity.Header h = new PreferenceActivity.Header();
    h.id = 7;
    h.title = "Title";
    h.summaryRes = 0x7f000001;
    h.fragment = "com.example.F";
    h.fragmentArguments = new Bundle();
    h.fragmentArguments.putString("k", "v");
    h.intent = new Intent("x.y");
    Parcel p = Parcel.obtain();
    h.writeToParcel(p, 0);
    p.setDataPosition(0);
    PreferenceActivity.Header h2 = PreferenceActivity.Header.CREATOR.createFromParcel(p);
    p.recycle();
    boolean parcel = h2.id == 7 && "Title".contentEquals(h2.title) && h2.summaryRes == 0x7f000001 && "com.example.F".equals(h2.fragment)
        && "v".equals(h2.fragmentArguments.getString("k")) && "x.y".equals(h2.intent.getAction());
    b.append(" header:").append(name).append(parcel);

    // ---- the headers
    AccessibilityServiceChecks.onMain(() -> t.startActivity(new Intent(t, TestPrefActivity.class)));
    boolean headersShown = ControlsChecks.waitText("The usual settings") && ControlsChecks.waitText("Opens a link");
    final TestPrefActivity ha = TestPrefActivity.sHeaders;
    List<PreferenceActivity.Header> hs = TestPrefActivity.sBuilt;
    boolean headers = headersShown && ha != null && hs != null && ha.hasHeaders() && hs.size() == 2 && hs.get(0).id == R.id.header_general
        && "general".equals(hs.get(0).fragmentArguments.getString("which")) && TestPrefFragment.class.getName().equals(hs.get(0).fragment)
        && hs.get(1).intent != null && "http://example.com/".equals(String.valueOf(hs.get(1).intent.getData())) && !ha.isMultiPane();
    b.append(" headers:").append(headersShown).append(headers);

    // ---- "General": its fragment in an activity of its own, the defaults persisted
    boolean clicked = clickRow("General");
    if (!clicked) b.append(describe("General"));
    boolean open = clicked && ControlsChecks.waitText("Check box") && poll(() -> TestPrefFragment.sInstance != null);
    if (clicked && !open) b.append("[fragment ").append(TestPrefFragment.sInstance).append(' ').append(describe("Basics")).append(']');
    final TestPrefFragment f = TestPrefFragment.sInstance;
    boolean defaults = sp.getBoolean("cb", false) && "Ann".equals(sp.getString("name", null)) && "g".equals(sp.getString("color", null))
        && !sp.getBoolean("sw", true) && ControlsChecks.waitText("It is on") && ControlsChecks.waitText("Picked: Green")
        && ControlsChecks.waitText("Basics") && f != null && f.getPreferenceScreen().getPreferenceCount() == 3
;
    b.append(" open:").append(open).append(defaults);
    if (f == null) return false;
    boolean args = f.getArguments() != null && "general".equals(f.getArguments().getString("which"));

    // ---- rows: the check box (its dependent disabled with it), the switch
    boolean checkBox = clickRow("Check box") && poll(() -> !sp.getBoolean("cb", true)) && ControlsChecks.waitText("It is off")
        && poll(() -> !f.findPreference("dep").isEnabled());
    boolean sw = clickRow("Switch row") && poll(() -> sp.getBoolean("sw", false));
    b.append(" rows:").append(args).append(checkBox).append(sw);

    // ---- dialogs: a list, a text, a multiple choice
    boolean list = clickRow("Color") && ControlsChecks.waitText("Blue") && clickRow("Blue")
        && poll(() -> "b".equals(sp.getString("color", null))) && ControlsChecks.waitText("Picked: Blue");
    boolean nameRow = clickRow("Name");
    boolean text = nameRow && ControlsChecks.waitText("Your name");
    if (!text) b.append("[name ").append(nameRow).append(describe("Name")).append(describe("Your name")).append(']');
    AccessibilityServiceChecks.onMain(() -> ((EditTextPreference) f.findPreference("name")).getEditText().setText("Bob"));
    boolean ok1 = clickRow("OK");
    text &= ok1 && poll(() -> "Bob".equals(sp.getString("name", null)));
    if (!text) b.append("[ok ").append(lastMiss).append(' ').append(ok1).append(' ').append(sp.getString("name", null)).append(describe("OK")).append(']');
    boolean d1 = clickRow("Days"), d2 = d1 && ControlsChecks.waitText("Wednesday"), d3 = d2 && clickRow("Monday"), d4 = d3 && clickRow("Wednesday"),
        d5 = d4 && clickRow("OK");
    boolean multi = d5 && poll(() -> new HashSet<>(Arrays.asList("mon", "wed")).equals(sp.getStringSet("days", null)));
    if (!multi) b.append("[days ").append(d1).append(d2).append(d3).append(d4).append(d5).append(sp.getStringSet("days", null)).append(describe("Days")).append(']');
    b.append(" dialogs:").append(list).append(text).append(multi);

    // ---- the sound picker
    boolean t1 = clickRow("Tone"), t2 = t1 && ControlsChecks.waitText("Notification sound"), t3 = t2 && ControlsChecks.waitText("Default notification sound"),
        t4 = t3 && clickRow("None"), t5 = t4 && clickRow("OK");
    boolean tone = t5 && poll(() -> "".equals(sp.getString("tone", null)));
    b.append(" tone:").append(tone);
    if (!tone) b.append('[').append(t1).append(t2).append(t3).append(t4).append(t5).append(sp.getString("tone", null)).append(describe("Tone")).append(']');

    // ---- a nested screen: its own dialog
    boolean n1 = clickRow("More settings");
    boolean nested = n1 && ControlsChecks.waitText("Inner row");
    if (!nested) b.append("[more ").append(n1).append(describe("More settings")).append(']');
    final PreferenceScreen more = (PreferenceScreen) f.findPreference("more");
    nested &= more.getDialog() != null && more.getDialog().isShowing();
    AccessibilityServiceChecks.onMain(() -> { if (more.getDialog() != null) more.getDialog().dismiss(); });
    nested &= ControlsChecks.waitGone("Inner row");
    Preference inner = f.findPreference("inner");
    nested &= inner != null && "Inner row".contentEquals(inner.getTitle()) && inner.getParent() == more;
    b.append(" nested:").append(nested);

    // ---- the window's insets controller (EditTextPreference shows the input method with it)
    // (one pane: the headers' activity shows the fragment itself)
    final android.app.Activity host = TestPrefActivity.sFragmentHost != null ? TestPrefActivity.sFragmentHost : ha;
    final android.view.WindowInsetsController ic = host.getWindow().getInsetsController();
    final int[] controllable = {-1};
    boolean insets = ic != null && ic == host.getWindow().getDecorView().getWindowInsetsController()
        && new android.view.View(t).getWindowInsetsController() == null;
    if (ic != null) {
      ic.setSystemBarsAppearance(android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS, android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
      ic.addOnControllableInsetsChangedListener((c, types) -> controllable[0] = types);
      insets &= ic.getSystemBarsAppearance() == android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS && controllable[0] == 0;
    }
    b.append(" insets:").append(insets);

    AccessibilityServiceChecks.onMain(() -> {
      if (TestPrefActivity.sFragmentHost != null) TestPrefActivity.sFragmentHost.finish();
      ha.finish();
    });
    return insets && name && parcel && headers && open && defaults && args && checkBox && sw && list && text && multi && tone && nested;
  }
}
