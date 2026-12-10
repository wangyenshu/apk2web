package com.a2w.jnitest;

import android.content.Intent;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;

/** A collection's items as RemoteViews, for ListView.setRemoteViewsAdapter. */
public class TestViewsService extends RemoteViewsService {
  @Override public RemoteViewsFactory onGetViewFactory(Intent intent) {
    final int count = intent.getIntExtra("count", 3);
    return new RemoteViewsFactory() {
      int changes;
      @Override public void onCreate() {}
      @Override public void onDataSetChanged() { changes++; }
      @Override public void onDestroy() {}
      @Override public int getCount() { return count; }
      @Override public RemoteViews getViewAt(int position) {
        RemoteViews rv = new RemoteViews(getPackageName(), R.layout.remote_item);
        rv.setTextViewText(R.id.remote_item, "row " + position + "/" + changes);
        return rv;
      }
      @Override public RemoteViews getLoadingView() { return null; }
      @Override public int getViewTypeCount() { return 1; }
      @Override public long getItemId(int position) { return 100 + position; }
      @Override public boolean hasStableIds() { return true; }
    };
  }
}
