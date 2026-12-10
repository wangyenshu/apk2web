package android.appwidget;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.PointF;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.Parcelable;
import android.util.AttributeSet;
import android.util.Log;
import android.util.SizeF;
import android.util.SparseArray;
import android.util.SparseIntArray;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Adapter;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.RemoteViews;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

/**
 * The view an app widget host shows a widget in: the provider's RemoteViews applied (reapplied when the layout is the
 * same), its initial layout until the first update, or an error view when they can't be inflated. Its padding, the
 * size options it reports to the provider and its saved state are AOSP's; the views are applied synchronously (an
 * executor is kept but not needed), and color resources and the light background choose what is applied again.
 */
public class AppWidgetHostView extends FrameLayout implements AppWidgetHost.AppWidgetHostListener {
  static final String TAG = "AppWidgetHostView";
  private static final String KEY_JAILED_ARRAY = "jail";
  private static final String KEY_INFLATION_ID = "inflation_id";
  /** AOSP's default_app_widget_padding_* (8dp each) */
  private static final int DEFAULT_PADDING_DP = 8;

  int mAppWidgetId;
  AppWidgetProviderInfo mInfo;
  View mView;
  int mViewMode = VIEW_MODE_NOINIT;
  static final int VIEW_MODE_NOINIT = 0, VIEW_MODE_CONTENT = 1, VIEW_MODE_ERROR = 2, VIEW_MODE_DEFAULT = 3;
  private int mLayoutId = -1;
  private RemoteViews mLastInflatedRemoteViews;
  private long mLastInflatedRemoteViewsId = -1;
  private RemoteViews.InteractionHandler mInteractionHandler;
  private Executor mAsyncExecutor;
  private SparseIntArray mColorMapping;
  private boolean mOnLightBackground;

  public AppWidgetHostView(Context context) { this(context, android.R.anim.fade_in, android.R.anim.fade_out); }
  /** @hide */
  public AppWidgetHostView(Context context, RemoteViews.InteractionHandler handler) {
    this(context, android.R.anim.fade_in, android.R.anim.fade_out);
    mInteractionHandler = handler;
  }
  /** (the animations were never used: AOSP ignores them) */
  @SuppressWarnings("unused")
  public AppWidgetHostView(Context context, int animationIn, int animationOut) {
    super(context);
  }

  /** @hide */
  public void setInteractionHandler(RemoteViews.InteractionHandler handler) { mInteractionHandler = handler; }

  public void setExecutor(Executor executor) { mAsyncExecutor = executor; }

  public void setColorResources(SparseIntArray colorMapping) {
    if (sameMapping(mColorMapping, colorMapping)) return;
    mColorMapping = colorMapping == null ? null : colorMapping.clone();
    reapplyLastRemoteViews();
  }
  public void resetColorResources() {
    if (mColorMapping == null) return;
    mColorMapping = null;
    reapplyLastRemoteViews();
  }
  private static boolean sameMapping(SparseIntArray a, SparseIntArray b) {
    if (a == null || b == null) return a == b;
    if (a.size() != b.size()) return false;
    for (int i = 0; i < a.size(); i++) if (a.keyAt(i) != b.keyAt(i) || a.valueAt(i) != b.valueAt(i)) return false;
    return true;
  }

  public void setOnLightBackground(boolean onLightBackground) {
    if (mOnLightBackground == onLightBackground) return;
    mOnLightBackground = onLightBackground;
    reapplyLastRemoteViews();
  }

  public void setAppWidget(int appWidgetId, AppWidgetProviderInfo info) {
    mAppWidgetId = appWidgetId;
    mInfo = info;
    Rect padding = getDefaultPadding();
    setPadding(padding.left, padding.top, padding.right, padding.bottom);
    if (info != null) {
      String description = info.loadLabel(getContext().getPackageManager());
      setContentDescription(description);
    }
  }

  /** the padding a host gives a widget (AOSP's default_app_widget_padding_*) */
  public static Rect getDefaultPaddingForWidget(Context context, ComponentName component, Rect padding) {
    if (padding == null) padding = new Rect(0, 0, 0, 0);
    int p = Math.round(DEFAULT_PADDING_DP * context.getResources().getDisplayMetrics().density);
    padding.set(p, p, p, p);
    return padding;
  }
  private Rect getDefaultPadding() { return getDefaultPaddingForWidget(getContext(), null, null); }

  public int getAppWidgetId() { return mAppWidgetId; }
  public AppWidgetProviderInfo getAppWidgetInfo() { return mInfo; }

  // ---------------------------------------------------------------- state saved under the widget's id

  @Override public void dispatchSaveInstanceState(SparseArray<Parcelable> container) {
    SparseArray<Parcelable> jail = new SparseArray<>();
    super.dispatchSaveInstanceState(jail);
    Bundle bundle = new Bundle();
    bundle.putSparseParcelableArray(KEY_JAILED_ARRAY, jail);
    bundle.putLong(KEY_INFLATION_ID, mLastInflatedRemoteViewsId);
    container.put(generateId(), bundle);
  }
  private int generateId() {
    int id = getId();
    return id == View.NO_ID ? mAppWidgetId : id;
  }
  @Override public void dispatchRestoreInstanceState(SparseArray<Parcelable> container) {
    Parcelable parcelable = container.get(generateId());
    SparseArray<Parcelable> jail = null;
    long inflationId = -1;
    if (parcelable instanceof Bundle) {
      Bundle bundle = (Bundle) parcelable;
      jail = bundle.getSparseParcelableArray(KEY_JAILED_ARRAY);
      inflationId = bundle.getLong(KEY_INFLATION_ID, -1);
    }
    if (jail == null) jail = new SparseArray<>();
    if (inflationId != -1 && inflationId != mLastInflatedRemoteViewsId) return;   // other views than were saved
    try {
      super.dispatchRestoreInstanceState(jail);
    } catch (Exception e) {
      Log.e(TAG, "failed to restoreInstanceState for widget id: " + mAppWidgetId + ", "
          + (mInfo == null ? "null" : mInfo.provider), e);
    }
  }

  @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
    try {
      super.onLayout(changed, left, top, right, bottom);
    } catch (RuntimeException e) {
      Log.e(TAG, "Remote provider threw runtime exception, using error view instead.", e);
      handleViewError();
    }
  }
  @Override protected void dispatchDraw(Canvas canvas) {
    try {
      super.dispatchDraw(canvas);
    } catch (RuntimeException e) {
      Log.e(TAG, "Remote provider threw runtime exception, using error view instead.", e);
      handleViewError();
    }
  }
  private void handleViewError() {
    removeViewInLayout(mView);
    View child = getErrorView();
    prepareView(child);
    addViewInLayout(child, 0, child.getLayoutParams());
    measureChildWithMargins(child, android.view.View.MeasureSpec.makeMeasureSpec(getMeasuredWidth(), android.view.View.MeasureSpec.EXACTLY), 0,
        android.view.View.MeasureSpec.makeMeasureSpec(getMeasuredHeight(), android.view.View.MeasureSpec.EXACTLY), 0);
    child.layout(0, 0, child.getMeasuredWidth() + getPaddingLeft() + getPaddingRight(),
        child.getMeasuredHeight() + getPaddingTop() + getPaddingBottom());
    mView = child;
    mViewMode = VIEW_MODE_ERROR;
  }

  @Override public FrameLayout.LayoutParams generateLayoutParams(AttributeSet attrs) {
    return new FrameLayout.LayoutParams(getContext(), attrs);
  }

  // ---------------------------------------------------------------- sizes and options

  public void updateAppWidgetSize(Bundle newOptions, int minWidth, int minHeight, int maxWidth, int maxHeight) {
    updateAppWidgetSize(newOptions, minWidth, minHeight, maxWidth, maxHeight, false);
  }

  public void updateAppWidgetSize(Bundle newOptions, List<SizeF> sizes) {
    AppWidgetManager widgetManager = AppWidgetManager.getInstance(getContext());
    Rect padding = getDefaultPadding();
    float density = getResources().getDisplayMetrics().density;
    float xPaddingDips = (padding.left + padding.right) / density;
    float yPaddingDips = (padding.top + padding.bottom) / density;
    ArrayList<SizeF> paddedSizes = new ArrayList<>(sizes.size());
    float minWidth = Float.MAX_VALUE, maxWidth = 0, minHeight = Float.MAX_VALUE, maxHeight = 0;
    for (SizeF size : sizes) {
      SizeF paddedSize = new SizeF(Math.max(0.f, size.getWidth() - xPaddingDips), Math.max(0.f, size.getHeight() - yPaddingDips));
      paddedSizes.add(paddedSize);
      minWidth = Math.min(minWidth, paddedSize.getWidth());
      maxWidth = Math.max(maxWidth, paddedSize.getWidth());
      minHeight = Math.min(minHeight, paddedSize.getHeight());
      maxHeight = Math.max(maxHeight, paddedSize.getHeight());
    }
    if (paddedSizes.equals(widgetManager.getAppWidgetOptions(mAppWidgetId).<SizeF>getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES))) {
      return;
    }
    Bundle options = newOptions.deepCopy();
    options.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, (int) minWidth);
    options.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, (int) minHeight);
    options.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, (int) maxWidth);
    options.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, (int) maxHeight);
    options.putParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, paddedSizes);
    updateAppWidgetOptions(options);
  }

  /** @hide */
  public void updateAppWidgetSize(Bundle newOptions, int minWidth, int minHeight, int maxWidth, int maxHeight, boolean ignorePadding) {
    if (newOptions == null) newOptions = new Bundle();
    Rect padding = getDefaultPadding();
    float density = getResources().getDisplayMetrics().density;
    int xPaddingDips = (int) ((padding.left + padding.right) / density);
    int yPaddingDips = (int) ((padding.top + padding.bottom) / density);
    int newMinWidth = minWidth - (ignorePadding ? 0 : xPaddingDips);
    int newMinHeight = minHeight - (ignorePadding ? 0 : yPaddingDips);
    int newMaxWidth = maxWidth - (ignorePadding ? 0 : xPaddingDips);
    int newMaxHeight = maxHeight - (ignorePadding ? 0 : yPaddingDips);
    AppWidgetManager widgetManager = AppWidgetManager.getInstance(getContext());
    Bundle oldOptions = widgetManager.getAppWidgetOptions(mAppWidgetId);
    if (newMinWidth != oldOptions.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        || newMinHeight != oldOptions.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
        || newMaxWidth != oldOptions.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH)
        || newMaxHeight != oldOptions.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)) {
      newOptions.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, newMinWidth);
      newOptions.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, newMinHeight);
      newOptions.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, newMaxWidth);
      newOptions.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, newMaxHeight);
      newOptions.putParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, new ArrayList<PointF>());
      updateAppWidgetOptions(newOptions);
    }
  }

  public void updateAppWidgetOptions(Bundle options) {
    AppWidgetManager.getInstance(getContext()).updateAppWidgetOptions(mAppWidgetId, options);
  }

  // ---------------------------------------------------------------- the views

  /** @hide (the host's listener) the provider info changed */
  @Override public void onUpdateProviderInfo(AppWidgetProviderInfo info) {
    setAppWidget(mAppWidgetId, info);
    mViewMode = VIEW_MODE_NOINIT;
    updateAppWidget(null);
  }

  /** the provider's new views (null: the initial layout) */
  @Override public void updateAppWidget(RemoteViews remoteViews) {
    mLastInflatedRemoteViews = remoteViews;
    applyRemoteViews(remoteViews);
  }
  private void reapplyLastRemoteViews() {
    if (mViewMode == VIEW_MODE_NOINIT) return;
    applyRemoteViews(mLastInflatedRemoteViews);
  }
  /** @hide */
  protected void applyRemoteViews(RemoteViews remoteViews) {
    boolean recycled = false;
    View content = null;
    Exception exception = null;
    mLastInflatedRemoteViewsId = -1;
    if (remoteViews == null) {
      if (mViewMode == VIEW_MODE_DEFAULT) return;   // already showing the default
      content = getDefaultView();
      mLayoutId = -1;
      mViewMode = VIEW_MODE_DEFAULT;
    } else {
      RemoteViews rv = mOnLightBackground ? remoteViews.a2w$onLightBackground() : remoteViews;
      int layoutId = rv.getLayoutId();
      if (content == null && layoutId == mLayoutId && mView != null) {
        try {
          rv.reapply(getContext(), mView);
          content = mView;
          mLastInflatedRemoteViewsId = System.identityHashCode(remoteViews);
          recycled = true;
        } catch (RuntimeException e) {
          exception = e;
        }
      }
      if (content == null) {
        try {
          content = rv.apply(getContext(), this);
          mLastInflatedRemoteViewsId = System.identityHashCode(remoteViews);
        } catch (RuntimeException e) {
          exception = e;
        }
      }
      mLayoutId = layoutId;
      mViewMode = VIEW_MODE_CONTENT;
    }
    if (content == null) {
      if (mViewMode == VIEW_MODE_ERROR) return;
      if (exception != null) Log.w(TAG, "Error inflating RemoteViews", exception);
      content = getErrorView();
      mViewMode = VIEW_MODE_ERROR;
    }
    if (!recycled) {
      prepareView(content);
      addView(content);
    }
    if (mView != content) {
      removeView(mView);
      mView = content;
    }
  }

  /** @hide (the host's listener) a collection's data changed: its adapter is told */
  @Override public void onViewDataChanged(int viewId) {
    View v = findViewById(viewId);
    if (v instanceof AdapterView) {
      Adapter adapter = ((AdapterView<?>) v).getAdapter();
      if (adapter instanceof BaseAdapter) ((BaseAdapter) adapter).notifyDataSetChanged();
    }
  }

  /** a newly made view is centered in this one */
  protected void prepareView(View view) {
    FrameLayout.LayoutParams requested = (FrameLayout.LayoutParams) view.getLayoutParams();
    if (requested == null) requested = new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT);
    requested.gravity = Gravity.CENTER;
    view.setLayoutParams(requested);
  }

  /** the provider's initial layout (its keyguard one on the keyguard), or the error view */
  protected View getDefaultView() {
    View defaultView = null;
    Exception exception = null;
    try {
      if (mInfo != null) {
        Context theirContext = getContext();
        if (!theirContext.getPackageName().equals(mInfo.provider.getPackageName())) {
          theirContext = theirContext.createPackageContext(mInfo.provider.getPackageName(), Context.CONTEXT_RESTRICTED);
        }
        LayoutInflater inflater = LayoutInflater.from(theirContext).cloneInContext(theirContext);
        inflater.setFilter(clazz -> clazz.isAnnotationPresent(RemoteViews.RemoteView.class));
        Bundle options = AppWidgetManager.getInstance(getContext()).getAppWidgetOptions(mAppWidgetId);
        int layoutId = mInfo.initialLayout;
        if (options.containsKey(AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY)
            && options.getInt(AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY) == AppWidgetProviderInfo.WIDGET_CATEGORY_KEYGUARD) {
          int kgLayoutId = mInfo.initialKeyguardLayout;
          layoutId = kgLayoutId == 0 ? layoutId : kgLayoutId;
        }
        defaultView = inflater.inflate(layoutId, this, false);
        if (!(defaultView instanceof AdapterView)) {
          defaultView.setOnClickListener(this::onDefaultViewClicked);
        }
      } else {
        Log.w(TAG, "can't inflate defaultView because mInfo is missing");
      }
    } catch (PackageManager.NameNotFoundException | RuntimeException e) {
      exception = e;
    }
    if (exception != null) Log.w(TAG, "Error inflating AppWidget " + mInfo, exception);
    if (defaultView == null) defaultView = getErrorView();
    return defaultView;
  }
  private void onDefaultViewClicked(View view) {
    // (AOSP's: the widget may still be configuring; the host asks the provider's configure activity)
    if (mInfo != null && mInfo.configure != null) Log.i(TAG, "default view clicked for a widget not yet updated: " + mAppWidgetId);
  }

  /** the view shown when the widget can't be inflated */
  protected View getErrorView() {
    TextView tv = new TextView(getContext());
    tv.setText("Couldn't add widget.");
    tv.setBackgroundColor(Color.argb(127, 0, 0, 0));
    return tv;
  }
}
