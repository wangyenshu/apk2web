package android.widget;

import android.app.Service;
import android.content.Intent;
import android.os.Binder;
import android.os.IBinder;
import java.util.HashMap;

/**
 * A service whose factories give a collection view (a list, grid or stack) its items as RemoteViews. Binding hands
 * back the factory for the intent (one per intent, made and created on first use): a RemoteViewsAdapter in the same
 * app reads it directly.
 */
public abstract class RemoteViewsService extends Service {
  public interface RemoteViewsFactory {
    void onCreate();
    void onDataSetChanged();
    void onDestroy();
    int getCount();
    RemoteViews getViewAt(int position);
    RemoteViews getLoadingView();
    int getViewTypeCount();
    long getItemId(int position);
    boolean hasStableIds();
  }
  private final HashMap<Intent.FilterComparison, RemoteViewsFactory> mFactories = new HashMap<>();

  public RemoteViewsService() {}
  public abstract RemoteViewsFactory onGetViewFactory(Intent intent);
  @Override public IBinder onBind(Intent intent) {
    Intent.FilterComparison key = new Intent.FilterComparison(intent);
    RemoteViewsFactory f;
    synchronized (mFactories) {
      f = mFactories.get(key);
      if (f == null) {
        f = onGetViewFactory(intent);
        mFactories.put(key, f);
        f.onCreate();
      }
    }
    return new FactoryBinder(f);
  }
  @Override public void onDestroy() {
    synchronized (mFactories) {
      for (RemoteViewsFactory f : mFactories.values()) f.onDestroy();
      mFactories.clear();
    }
    super.onDestroy();
  }
  /** (hidden) the binder a bound adapter reads the factory from */
  static final class FactoryBinder extends Binder {
    final RemoteViewsFactory factory;
    FactoryBinder(RemoteViewsFactory factory) { this.factory = factory; }
  }
}
