package com.a2w.jnitest;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.os.Bundle;
import android.widget.RemoteViews;

/** An app widget provider: its updates set the widget's text; it records what it hears. */
public class TestWidgetProvider extends AppWidgetProvider {
  @Override public void onEnabled(Context context) { TestNotificationListener.add("widget:enabled"); }
  @Override public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
    for (int id : appWidgetIds) {
      RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget);
      views.setTextViewText(R.id.widget_text, "Updated " + id);
      appWidgetManager.updateAppWidget(id, views);
      TestNotificationListener.add("widget:update:" + id);
    }
  }
  @Override public void onAppWidgetOptionsChanged(Context context, AppWidgetManager appWidgetManager, int appWidgetId, Bundle newOptions) {
    TestNotificationListener.add("widget:options:" + appWidgetId + ":" + newOptions.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH));
  }
  @Override public void onDeleted(Context context, int[] appWidgetIds) { TestNotificationListener.add("widget:deleted:" + appWidgetIds[0]); }
  @Override public void onDisabled(Context context) { TestNotificationListener.add("widget:disabled"); }
}
