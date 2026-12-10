package com.a2w.jnitest;

import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Bundle;
import android.os.Parcel;
import android.os.Process;
import android.util.SizeF;
import android.view.View;
import android.view.ViewGroup;
import android.widget.RemoteViews;
import android.widget.TextView;
import java.util.Arrays;
import java.util.List;

/** App widgets: providers and their info, a host binding a widget through the bind dialog, updates, options, previews, deletion. */
final class AppWidgetChecks {
  private AppWidgetChecks() {}

  static void run(MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean pass;
      try {
        NotificationListenerChecks.DONE.await(200, java.util.concurrent.TimeUnit.SECONDS);   // after its dialogs
        pass = checks(t, b);
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "app widgets", e);
        b.append(' ').append(e);
        pass = false;
      } finally {
        DONE.countDown();
      }
      final boolean ok = pass;
      t.runOnUiThread(() -> t.check("App widgets: providers, host and bind dialog, updates, options, previews, deletion", ok, b.toString()));
    }).start();
  }

  static final java.util.concurrent.CountDownLatch DONE = new java.util.concurrent.CountDownLatch(1);

  /** clicks the clickable node whose text is exactly the text (the dialog's checkbox also says "create") */
  static boolean clickExact(String text) throws InterruptedException {
    for (int i = 0; i < 30; i++) {
      android.view.accessibility.AccessibilityNodeInfo root = new android.app.Instrumentation().getUiAutomation().getRootInActiveWindow();
      if (root != null) {
        for (android.view.accessibility.AccessibilityNodeInfo n : root.findAccessibilityNodeInfosByText(text)) {
          if (n.isClickable() && n.getText() != null && text.equalsIgnoreCase(n.getText().toString())) {
            return n.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK);
          }
        }
      }
      Thread.sleep(100);
    }
    return false;
  }

  static String text(View v) {
    if (v instanceof TextView) return ((TextView) v).getText().toString();
    if (v instanceof ViewGroup) {
      for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
        String s = text(((ViewGroup) v).getChildAt(i));
        if (s != null) return s;
      }
    }
    return null;
  }
  static String textOnMain(View v) throws InterruptedException {
    String[] s = new String[1];
    AccessibilityServiceChecks.onMain(() -> s[0] = text(v));
    return s[0];
  }

  static boolean checks(MainActivity t, StringBuilder b) throws Exception {
    AppWidgetManager awm = AppWidgetManager.getInstance(t);
    ComponentName cn = new ComponentName(t, TestWidgetProvider.class);
    AppWidgetProviderInfo info = null;
    for (AppWidgetProviderInfo i : awm.getInstalledProviders()) if (cn.equals(i.provider)) info = i;
    float density = t.getResources().getDisplayMetrics().density;
    boolean infoOk = info != null && info.minWidth == Math.round(110 * density) && info.minResizeWidth == Math.round(60 * density)
        && info.initialLayout == R.layout.widget && info.resizeMode == (AppWidgetProviderInfo.RESIZE_HORIZONTAL | AppWidgetProviderInfo.RESIZE_VERTICAL)
        && info.widgetCategory == (AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN | AppWidgetProviderInfo.WIDGET_CATEGORY_KEYGUARD)
        && info.targetCellWidth == 2 && "Test widget".equals(info.loadLabel(t.getPackageManager()))
        && awm.getInstalledProvidersForPackage(t.getPackageName(), Process.myUserHandle()).size() == 1
        && awm.getInstalledProvidersForProfile(Process.myUserHandle()).size() == 1;
    Parcel p = Parcel.obtain();
    info.writeToParcel(p, 0);
    p.setDataPosition(0);
    AppWidgetProviderInfo info2 = AppWidgetProviderInfo.CREATOR.createFromParcel(p);
    p.recycle();
    infoOk &= cn.equals(info2.provider) && info2.initialLayout == info.initialLayout && info2.toString().contains("TestWidgetProvider");
    b.append("info:").append(infoOk);

    // a host's widget: not bindable until the user allows it in the bind dialog ("always allow")
    AppWidgetHost host = new AppWidgetHost(t, 1024);
    AccessibilityServiceChecks.onMain(host::startListening);
    int id = host.allocateAppWidgetId();
    boolean refused = !awm.bindAppWidgetIdIfAllowed(id, cn);
    AccessibilityServiceChecks.onMain(() -> t.startActivity(new Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id).putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, cn)));
    boolean asked = AccessibilityServiceChecks.click("Always allow") && clickExact("Create");
    boolean enabled = TestNotificationListener.await("widget:enabled", 3000) != null;
    boolean updated = ("widget:update:" + id).equals(TestNotificationListener.await("widget:update:", 3000));
    b.append(" bind:").append(refused).append(asked).append(enabled).append(updated);

    // the host's view shows the provider's update
    AppWidgetHostView[] hv = new AppWidgetHostView[1];
    AppWidgetProviderInfo bound = awm.getAppWidgetInfo(id);
    AccessibilityServiceChecks.onMain(() -> hv[0] = host.createView(t, id, bound));
    Thread.sleep(200);
    boolean viewOk = hv[0].getAppWidgetId() == id && cn.equals(hv[0].getAppWidgetInfo().provider) && ("Updated " + id).equals(textOnMain(hv[0]))
        && Arrays.equals(awm.getAppWidgetIds(cn), new int[] {id}) && Arrays.equals(host.getAppWidgetIds(), new int[] {id})
        && awm.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY) == AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN
        && hv[0].getPaddingLeft() == Math.round(8 * density);
    RemoteViews partial = new RemoteViews(t.getPackageName(), R.layout.widget);
    partial.setTextViewText(R.id.widget_text, "Partial");
    awm.partiallyUpdateAppWidget(id, partial);
    Thread.sleep(200);
    viewOk &= "Partial".equals(textOnMain(hv[0]));
    awm.notifyAppWidgetViewDataChanged(id, R.id.widget_text);
    b.append(" view:").append(viewOk);

    // sizes the host reports reach the provider as options (less the default padding)
    List<SizeF> sizes = Arrays.asList(new SizeF(200, 100), new SizeF(300, 120));
    AccessibilityServiceChecks.onMain(() -> hv[0].updateAppWidgetSize(new Bundle(), sizes));
    String opts = TestNotificationListener.await("widget:options:" + id + ":", 3000);
    boolean optionsOk = ("widget:options:" + id + ":184").equals(opts)
        && awm.getAppWidgetOptions(id).getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES).size() == 2;
    b.append(" options:").append(opts);

    // generated previews; no pinning without a launcher
    RemoteViews preview = new RemoteViews(t.getPackageName(), R.layout.widget);
    boolean previews = awm.setWidgetPreview(cn, AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN, preview)
        && awm.getWidgetPreview(cn, Process.myUserHandle(), AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN) != null
        && (awm.getInstalledProviders().get(0).generatedPreviewCategories & AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN) != 0;
    awm.removeWidgetPreview(cn, AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN);
    previews &= awm.getWidgetPreview(cn, Process.myUserHandle(), AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN) == null
        && !awm.isRequestPinAppWidgetSupported() && !awm.requestPinAppWidget(cn, null, null);
    b.append(" previews:").append(previews);

    // always allowed now: a second widget binds without asking; deleting them disables the provider
    int id2 = host.allocateAppWidgetId();
    boolean again = awm.bindAppWidgetIdIfAllowed(id2, cn) && ("widget:update:" + id2).equals(TestNotificationListener.await("widget:update:", 3000));
    host.deleteAppWidgetId(id);
    host.deleteAppWidgetId(id2);
    boolean deleted = ("widget:deleted:" + id).equals(TestNotificationListener.await("widget:deleted:" + id, 3000))
        && TestNotificationListener.await("widget:deleted:" + id2, 3000) != null && TestNotificationListener.await("widget:disabled", 3000) != null
        && host.getAppWidgetIds().length == 0 && awm.getAppWidgetIds(cn).length == 0;
    AccessibilityServiceChecks.onMain(host::stopListening);
    host.deleteHost();
    b.append(" delete:").append(again).append(deleted);
    return infoOk && refused && asked && enabled && updated && viewOk && optionsOk && previews && again && deleted;
  }
}
