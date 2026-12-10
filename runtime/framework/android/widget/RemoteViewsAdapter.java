package android.widget;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.IBinder;
import android.view.View;
import android.view.ViewGroup;
import java.lang.ref.WeakReference;
import java.util.ArrayList;

/**
 * (hidden) A collection view's adapter fed by a RemoteViewsService of this app: it binds the service, reads the
 * factory's items and inflates their RemoteViews (reapplying them to a recycled view of the same layout). The factory
 * runs on the main thread here (on a device, on a binder thread).
 */
public class RemoteViewsAdapter extends BaseAdapter {
  public interface RemoteAdapterConnectionCallback {
    boolean onRemoteAdapterConnected();
    void onRemoteAdapterDisconnected();
    void deferNotifyDataSetChanged();
    void setRemoteViewsAdapter(Intent intent, boolean isAsync);
  }
  /** sets a view's remote adapter later (RemoteViews applied asynchronously) */
  public static class AsyncRemoteAdapterAction implements Runnable {
    private final RemoteAdapterConnectionCallback mCallback;
    private final Intent mIntent;
    public AsyncRemoteAdapterAction(RemoteAdapterConnectionCallback callback, Intent intent) {
      mCallback = callback;
      mIntent = intent;
    }
    @Override public void run() { mCallback.setRemoteViewsAdapter(mIntent, true); }
  }

  /** the tag (a private id) holding the layout a view was inflated from */
  private static final int TAG_LAYOUT = 0x0102f100;
  private final Context mContext;
  private final Intent mIntent;
  private final WeakReference<RemoteAdapterConnectionCallback> mCallback;
  private RemoteViewsService.RemoteViewsFactory mFactory;
  private RemoteViews.InteractionHandler mInteractionHandler;
  private int mCount, mViewTypeCount = 1;
  private boolean mHasStableIds, mDataReady, mBound;
  /** the layouts seen, each a view type */
  private final ArrayList<Integer> mLayouts = new ArrayList<>();
  private final ServiceConnection mConnection = new ServiceConnection() {
    @Override public void onServiceConnected(ComponentName name, IBinder service) {
      if (!(service instanceof RemoteViewsService.FactoryBinder)) return;
      mFactory = ((RemoteViewsService.FactoryBinder) service).factory;
      mFactory.onDataSetChanged();
      loadMetaData();
      mDataReady = true;
      RemoteAdapterConnectionCallback cb = mCallback.get();
      if (cb == null || !cb.onRemoteAdapterConnected()) superNotifyDataSetChanged();
    }
    @Override public void onServiceDisconnected(ComponentName name) {
      mFactory = null;
      RemoteAdapterConnectionCallback cb = mCallback.get();
      if (cb != null) cb.onRemoteAdapterDisconnected();
    }
  };

  public RemoteViewsAdapter(Context context, Intent intent, RemoteAdapterConnectionCallback callback, boolean useAsyncLoader) {
    if (intent == null) throw new IllegalArgumentException("Non-null Intent must be specified.");
    mContext = context;
    mIntent = intent;
    mCallback = new WeakReference<>(callback);
    mBound = context.bindService(intent, mConnection, Context.BIND_AUTO_CREATE);
  }
  private void loadMetaData() {
    RemoteViewsService.RemoteViewsFactory f = mFactory;
    if (f == null) return;
    mCount = Math.max(0, f.getCount());
    mViewTypeCount = Math.max(1, f.getViewTypeCount());
    mHasStableIds = f.hasStableIds();
  }
  public boolean isDataReady() { return mDataReady; }
  public Intent getRemoteViewsServiceIntent() { return mIntent; }
  public void setRemoteViewsInteractionHandler(RemoteViews.InteractionHandler handler) { mInteractionHandler = handler; }
  /** the factory is the cache here */
  public void saveRemoteViewsCache() {}
  public void setVisibleRangeHint(int lowerBound, int upperBound) {}
  @Override public int getCount() { return mFactory == null ? 0 : mCount; }
  @Override public Object getItem(int position) { return null; }
  @Override public long getItemId(int position) { return mFactory == null ? position : mFactory.getItemId(position); }
  @Override public boolean hasStableIds() { return mHasStableIds; }
  @Override public int getViewTypeCount() { return mViewTypeCount + 1; }   // and the loading view
  @Override public int getItemViewType(int position) {
    RemoteViews rv = mFactory == null ? null : mFactory.getViewAt(position);
    if (rv == null) return mViewTypeCount;
    int i = mLayouts.indexOf(rv.getLayoutId());
    if (i < 0) { mLayouts.add(rv.getLayoutId()); i = mLayouts.size() - 1; }
    return Math.min(i, mViewTypeCount - 1);
  }
  @Override public View getView(int position, View convertView, ViewGroup parent) {
    RemoteViews rv = mFactory == null ? null : mFactory.getViewAt(position);
    if (rv == null && mFactory != null) rv = mFactory.getLoadingView();
    if (rv == null) {   // the default loading view: an empty row
      FrameLayout empty = new FrameLayout(mContext);
      empty.setMinimumHeight((int) (48 * mContext.getResources().getDisplayMetrics().density));
      return empty;
    }
    Object layout = convertView == null ? null : convertView.getTag(TAG_LAYOUT);
    if (layout instanceof Integer && (Integer) layout == rv.getLayoutId()) {
      try {
        rv.reapply(mContext, convertView);
        return convertView;
      } catch (RuntimeException e) {
        android.util.Log.w("RemoteViewsAdapter", "reapply failed: inflating again", e);
      }
    }
    View v = rv.apply(mContext, parent);
    v.setTagInternal(TAG_LAYOUT, rv.getLayoutId());
    return v;
  }
  @Override public boolean isEmpty() { return getCount() <= 0; }
  /** the factory refreshes its data first */
  @Override public void notifyDataSetChanged() {
    if (mFactory != null) {
      mFactory.onDataSetChanged();
      loadMetaData();
    } else {
      RemoteAdapterConnectionCallback cb = mCallback.get();
      if (cb != null) cb.deferNotifyDataSetChanged();
      return;
    }
    super.notifyDataSetChanged();
  }
  public void superNotifyDataSetChanged() { super.notifyDataSetChanged(); }
  @Override protected void finalize() throws Throwable {
    try { if (mBound) mContext.unbindService(mConnection); } catch (RuntimeException e) { } finally { super.finalize(); }
  }
}
