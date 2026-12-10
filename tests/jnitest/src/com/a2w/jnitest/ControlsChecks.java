package com.a2w.jnitest;

import android.app.Instrumentation;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Bundle;
import android.os.Parcel;
import android.service.controls.Control;
import android.service.controls.ControlsProviderService;
import android.service.controls.DeviceTypes;
import android.service.controls.actions.BooleanAction;
import android.service.controls.actions.ControlAction;
import android.service.controls.actions.FloatAction;
import android.service.controls.templates.ControlButton;
import android.service.controls.templates.ControlTemplate;
import android.service.controls.templates.RangeTemplate;
import android.service.controls.templates.TemperatureControlTemplate;
import android.service.controls.templates.ToggleRangeTemplate;
import android.service.controls.templates.ToggleTemplate;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.concurrent.TimeUnit;

/** Device controls: the data classes, requestAddControl's prompt, the controls panel (state, toggles, a PIN challenge), the editor. */
final class ControlsChecks {
  private ControlsChecks() {}

  static void run(MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean pass;
      try {
        SliceChecks.DONE.await(250, TimeUnit.SECONDS);   // after its dialog
        pass = checks(t, b);
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "controls", e);
        b.append(' ').append(e);
        pass = false;
      } finally {
        DONE.countDown();
      }
      final boolean ok = pass;
      t.runOnUiThread(() -> t.check("Device controls: controls and templates, add prompt, panel and actions, PIN challenge, editor", ok, b.toString()));
    }).start();
  }

  static final java.util.concurrent.CountDownLatch DONE = new java.util.concurrent.CountDownLatch(1);

  static <T extends android.os.Parcelable> T parcel(T in, android.os.Parcelable.Creator<T> creator) {
    Parcel p = Parcel.obtain();
    in.writeToParcel(p, 0);
    p.setDataPosition(0);
    T out = creator.createFromParcel(p);
    p.recycle();
    return out;
  }

  /** waits for a node showing the text */
  static boolean waitText(String text) throws InterruptedException {
    for (int i = 0; i < 40; i++) {
      AccessibilityNodeInfo root = new Instrumentation().getUiAutomation().getRootInActiveWindow();
      if (root != null && !root.findAccessibilityNodeInfosByText(text).isEmpty()) return true;
      Thread.sleep(100);
    }
    return false;
  }

  /** waits until no node shows the text */
  static boolean waitGone(String text) throws InterruptedException {
    for (int i = 0; i < 40; i++) {
      AccessibilityNodeInfo root = new Instrumentation().getUiAutomation().getRootInActiveWindow();
      if (root != null && root.findAccessibilityNodeInfosByText(text).isEmpty()) return true;
      Thread.sleep(100);
    }
    return false;
  }

  static AccessibilityNodeInfo editText(AccessibilityNodeInfo n) {
    if (n == null) return null;
    if ("android.widget.EditText".contentEquals(n.getClassName() == null ? "" : n.getClassName())) return n;
    for (int i = 0; i < n.getChildCount(); i++) {
      AccessibilityNodeInfo e = editText(n.getChild(i));
      if (e != null) return e;
    }
    return null;
  }

  static boolean checks(final MainActivity t, StringBuilder b) throws Exception {
    // ---- the data classes
    Control stateless = TestControlsProvider.stateless(t, "light");
    Control back = parcel(stateless, Control.CREATOR);
    boolean data = "Porch light".contentEquals(back.getTitle()) && back.getDeviceType() == DeviceTypes.TYPE_LIGHT
        && back.getStatus() == Control.STATUS_UNKNOWN && back.getControlTemplate().getTemplateType() == ControlTemplate.TYPE_NO_TEMPLATE
        && "Porch".contentEquals(back.getZone()) && back.getAppIntent() != null;
    Control stateful = new Control.StatefulBuilder("t", TestControlsProvider.appIntent(t)).setTitle("Heat").setStatus(Control.STATUS_OK)
        .setControlTemplate(new TemperatureControlTemplate("temp", new ToggleRangeTemplate("tr", true, "Heat on",
            new RangeTemplate("r", 10, 30, 21.5f, 0.5f, "%.1f")), TemperatureControlTemplate.MODE_HEAT, TemperatureControlTemplate.MODE_HEAT,
            TemperatureControlTemplate.FLAG_MODE_HEAT | TemperatureControlTemplate.FLAG_MODE_OFF)).setAuthRequired(false).build();
    Control sb = parcel(stateful, Control.CREATOR);
    ControlTemplate tt = sb.getControlTemplate();
    data &= tt instanceof TemperatureControlTemplate && ((TemperatureControlTemplate) tt).getCurrentMode() == TemperatureControlTemplate.MODE_HEAT
        && ((TemperatureControlTemplate) tt).getTemplate() instanceof ToggleRangeTemplate
        && ((ToggleRangeTemplate) ((TemperatureControlTemplate) tt).getTemplate()).getRange().getCurrentValue() == 21.5f
        && !sb.isAuthRequired();
    boolean threw = false;
    try { new RangeTemplate("bad", 10, 0, 5, 1, null); } catch (IllegalArgumentException e) { threw = true; }
    BooleanAction ba = new BooleanAction("x", true, "1234");
    data &= threw && ba.getActionType() == ControlAction.TYPE_BOOLEAN && "1234".equals(ba.getChallengeValue())
        && new FloatAction("f", 2f).getActionType() == ControlAction.TYPE_FLOAT && ControlAction.isValidResponse(ControlAction.RESPONSE_CHALLENGE_PIN)
        && new ToggleTemplate("tg", new ControlButton(true, "d")).isChecked();
    b.append(" data:").append(data);

    // ---- requestAddControl: SystemUI's prompt, then a favorite
    final ComponentName cn = new ComponentName(t, TestControlsProvider.class);
    AccessibilityServiceChecks.onMain(() -> ControlsProviderService.requestAddControl(t, cn, TestControlsProvider.stateless(t, "light")));
    boolean prompt = waitText("Add to device controls") && waitText("Suggested by") && AppWidgetChecks.clickExact("Add");
    Thread.sleep(300);
    AccessibilityServiceChecks.onMain(() -> ControlsProviderService.requestAddControl(t, cn, TestControlsProvider.stateless(t, "lock")));
    prompt &= waitText("Front lock") && AppWidgetChecks.clickExact("Add");
    b.append(" add:").append(prompt);
    Thread.sleep(300);

    // ---- the panel: the favorites' state; a toggle; the lock's PIN
    final Intent panel = new Intent().setComponent(ComponentName.unflattenFromString("com.android.systemui/com.android.systemui.controls.ui.ControlsActivity"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    AccessibilityServiceChecks.onMain(() -> t.startActivity(panel));
    String sub = TestNotificationListener.await("controls:subscribe:", 4000);
    boolean shown = "controls:subscribe:light,lock".equals(sub) && waitText("Device controls") && waitText("Off") && waitText("Locked");
    b.append(" panel:").append(shown).append(' ').append(sub);
    boolean toggled = AccessibilityServiceChecks.click("Porch light")
        && "controls:action:light:true".equals(TestNotificationListener.await("controls:action:light", 3000)) && waitGone("Off");
    b.append(" toggle:").append(toggled);
    boolean pin = AccessibilityServiceChecks.click("Front lock") && "controls:challenge:lock".equals(TestNotificationListener.await("controls:challenge:", 3000))
        && waitText("Enter PIN for Front lock");
    if (pin) {
      AccessibilityNodeInfo input = editText(new Instrumentation().getUiAutomation().getRootInActiveWindow());
      Bundle args = new Bundle();
      args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, "1234");
      pin = input != null && input.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args) && AppWidgetChecks.clickExact("OK")
          && "controls:action:lock:false:1234".equals(TestNotificationListener.await("controls:action:lock", 3000)) && waitText("Unlocked");
    }
    b.append(" pin:").append(pin);

    // ---- the editor lists every control; cancelling it brings the panel back; closing cancels the subscription
    boolean editor = AppWidgetChecks.clickExact("Edit controls") && "controls:load".equals(TestNotificationListener.await("controls:load", 3000))
        && waitText("Choose controls") && waitText("Dimmer (Hall)") && AppWidgetChecks.clickExact("Cancel")
        && TestNotificationListener.await("controls:subscribe:", 4000) != null && waitText("Device controls");
    while (TestNotificationListener.await("controls:cancel", 300) != null) { }   // (the first panel's and the editor's)
    editor &= AppWidgetChecks.clickExact("Done") && "controls:cancel".equals(TestNotificationListener.await("controls:cancel", 3000));
    b.append(" editor:").append(editor);
    return data && prompt && shown && toggled && pin && editor;
  }
}
