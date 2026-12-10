package android.widget;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BlendMode;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Bundle;
import android.os.Parcel;
import android.util.SizeF;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import java.util.ArrayList;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * A layout and a list of actions on its views, applied when the views are inflated (apply) or again (reapply). Setters
 * named by string (setInt(id, "setVisibility", ...)) are called directly for the platform's remotable setters, else
 * through the runtime's reflection. Remote adapters from a RemoteViewsService are not bound (the page has no widget
 * host); RemoteCollectionItems are.
 */
public class RemoteViews implements android.os.Parcelable, LayoutInflater.Filter, Cloneable {
  public static final String EXTRA_CHECKED = "android.widget.extra.CHECKED";
  public static final String EXTRA_SHARED_ELEMENT_BOUNDS = "android.widget.extra.SHARED_ELEMENT_BOUNDS";
  public static final int MARGIN_BOTTOM = 3;
  public static final int MARGIN_END = 5;
  public static final int MARGIN_LEFT = 0;
  public static final int MARGIN_RIGHT = 2;
  public static final int MARGIN_START = 4;
  public static final int MARGIN_TOP = 1;
  private static final WeakHashMap<View, PendingIntent> TEMPLATES = new WeakHashMap<>();

  private final String mPackage;
  private int mLayoutId;
  private int mViewId, mLightBackgroundLayoutId;
  private ArrayList<Action> mActions = new ArrayList<>();
  private RemoteViews mLandscape, mPortrait;
  private Map<SizeF, RemoteViews> mSized;
  private DrawInstructions mDrawInstructions;

  /** an action on a view of the tree */
  interface Action { void apply(View root, ViewGroup rootParent, Context context); }

  public RemoteViews(String packageName, int layoutId) { this(packageName, layoutId, View.NO_ID); }
  public RemoteViews(String packageName, int layoutId, int viewId) {
    mPackage = packageName;
    mLayoutId = layoutId;
    mViewId = viewId;
  }
  public RemoteViews(RemoteViews landscape, RemoteViews portrait) {
    if (landscape == null || portrait == null) throw new IllegalArgumentException("Both RemoteViews must be non-null");
    if (!java.util.Objects.equals(landscape.mPackage, portrait.mPackage)) throw new IllegalArgumentException("Both RemoteViews must share the same package");
    mPackage = portrait.mPackage;
    mLayoutId = portrait.mLayoutId;
    mViewId = portrait.mViewId;
    mLandscape = landscape;
    mPortrait = portrait;
  }
  public RemoteViews(Map<SizeF, RemoteViews> remoteViews) {
    if (remoteViews.isEmpty()) throw new IllegalArgumentException("The set of RemoteViews cannot be empty");
    RemoteViews first = remoteViews.values().iterator().next();
    for (RemoteViews r : remoteViews.values()) {
      if (!java.util.Objects.equals(r.mPackage, first.mPackage)) throw new IllegalArgumentException("All RemoteViews must share the same package");
    }
    mPackage = first.mPackage;
    mLayoutId = first.mLayoutId;
    mViewId = first.mViewId;
    mSized = new java.util.LinkedHashMap<>(remoteViews);
  }
  public RemoteViews(RemoteViews src) {
    mPackage = src.mPackage;
    mLayoutId = src.mLayoutId;
    mViewId = src.mViewId;
    mLightBackgroundLayoutId = src.mLightBackgroundLayoutId;
    mActions = new ArrayList<>(src.mActions);
    mLandscape = src.mLandscape == null ? null : new RemoteViews(src.mLandscape);
    mPortrait = src.mPortrait == null ? null : new RemoteViews(src.mPortrait);
    if (src.mSized != null) {
      mSized = new java.util.LinkedHashMap<>();
      for (Map.Entry<SizeF, RemoteViews> e : src.mSized.entrySet()) mSized.put(e.getKey(), new RemoteViews(e.getValue()));
    }
    mDrawInstructions = src.mDrawInstructions;
  }
  public RemoteViews(Parcel parcel) { this(((Wire) parcel.readSerializable()).views); }
  /** draw instructions (remote compose documents) are kept; the page has no player for them */
  public RemoteViews(DrawInstructions drawInstructions) {
    this((String) null, 0);
    if (drawInstructions == null) throw new IllegalArgumentException("drawInstructions cannot be null");
    mDrawInstructions = drawInstructions;
  }
  @Override public RemoteViews clone() { return new RemoteViews(this); }
  public String getPackage() { return mPackage; }
  public int getLayoutId() { return mLayoutId; }
  public int getViewId() { return mViewId; }
  public void setLightBackgroundLayoutId(int layoutId) { mLightBackgroundLayoutId = layoutId; }
  /** @hide (runtime) these views on a light background: with the light background layout, when one is set */
  public RemoteViews a2w$onLightBackground() {
    if (mLightBackgroundLayoutId == 0) return this;
    RemoteViews r = new RemoteViews(this);
    r.mLayoutId = mLightBackgroundLayoutId;
    return r;
  }
  /** @hide (AOSP's) a partial update merged in: the other views' actions after these */
  public void mergeRemoteViews(RemoteViews newRv) {
    if (newRv == null) return;
    mActions.addAll(new RemoteViews(newRv).mActions);
  }
  /** the platform's remotable views; an app's own view classes are accepted (their @RemoteView is not read) */
  @Override public boolean onLoadClass(Class clazz) {
    for (Class<?> c : REMOTABLE) if (clazz == c) return true;
    String n = clazz.getName();
    return !n.startsWith("android.") && !n.startsWith("java.");
  }
  private static final Class<?>[] REMOTABLE = {FrameLayout.class, LinearLayout.class, RelativeLayout.class, GridLayout.class, AnalogClock.class,
      Button.class, Chronometer.class, ImageButton.class, ImageView.class, ProgressBar.class, TextView.class, ViewFlipper.class, ListView.class,
      GridView.class, StackView.class, AdapterViewFlipper.class, TextClock.class, CheckBox.class, Switch.class, RadioButton.class, RadioGroup.class,
      android.view.ViewStub.class};
  private void add(Action a) { mActions.add(a); }
  private interface ViewAction { void apply(View v, Context context); }
  private void onView(int viewId, ViewAction a) {
    add((root, parent, context) -> {
      View v = root.findViewById(viewId);
      if (v != null) a.apply(v, context);
    });
  }

  // ---------------------------------------------------------------- setters by name
  public void setBoolean(int viewId, String methodName, boolean value) { reflection(viewId, methodName, boolean.class, value); }
  public void setByte(int viewId, String methodName, byte value) { reflection(viewId, methodName, byte.class, value); }
  public void setShort(int viewId, String methodName, short value) { reflection(viewId, methodName, short.class, value); }
  public void setInt(int viewId, String methodName, int value) { reflection(viewId, methodName, int.class, value); }
  public void setLong(int viewId, String methodName, long value) { reflection(viewId, methodName, long.class, value); }
  public void setFloat(int viewId, String methodName, float value) { reflection(viewId, methodName, float.class, value); }
  public void setDouble(int viewId, String methodName, double value) { reflection(viewId, methodName, double.class, value); }
  public void setChar(int viewId, String methodName, char value) { reflection(viewId, methodName, char.class, value); }
  public void setString(int viewId, String methodName, String value) { reflection(viewId, methodName, String.class, value); }
  public void setCharSequence(int viewId, String methodName, CharSequence value) { reflection(viewId, methodName, CharSequence.class, value); }
  public void setUri(int viewId, String methodName, Uri value) { reflection(viewId, methodName, Uri.class, value); }
  public void setBitmap(int viewId, String methodName, Bitmap value) { reflection(viewId, methodName, Bitmap.class, value); }
  public void setBlendMode(int viewId, String methodName, BlendMode value) { reflection(viewId, methodName, BlendMode.class, value); }
  public void setBundle(int viewId, String methodName, Bundle value) { reflection(viewId, methodName, Bundle.class, value); }
  public void setIntent(int viewId, String methodName, Intent value) { reflection(viewId, methodName, Intent.class, value); }
  public void setIcon(int viewId, String methodName, Icon value) { reflection(viewId, methodName, Icon.class, value); }
  public void setColor(int viewId, String methodName, int colorResource) {
    resolved(viewId, methodName, int.class, ctx -> ctx.getResources().getColor(colorResource, ctx.getTheme()));
  }
  public void setColorAttr(int viewId, String methodName, int colorAttribute) {
    resolved(viewId, methodName, int.class, ctx -> {
      TypedValue tv = new TypedValue();
      ctx.getTheme().resolveAttribute(colorAttribute, tv, true);
      return tv.resourceId != 0 ? ctx.getResources().getColor(tv.resourceId, ctx.getTheme()) : tv.data;
    });
  }
  public void setColorInt(int viewId, String methodName, int notNight, int night) {
    resolved(viewId, methodName, int.class, ctx -> isNight(ctx) ? night : notNight);
  }
  public void setColorStateList(int viewId, String methodName, ColorStateList value) { reflection(viewId, methodName, ColorStateList.class, value); }
  public void setColorStateList(int viewId, String methodName, ColorStateList notNight, ColorStateList night) {
    resolved(viewId, methodName, ColorStateList.class, ctx -> isNight(ctx) ? night : notNight);
  }
  public void setColorStateList(int viewId, String methodName, int colorResource) {
    resolved(viewId, methodName, ColorStateList.class, ctx -> ctx.getResources().getColorStateList(colorResource, ctx.getTheme()));
  }
  public void setColorStateListAttr(int viewId, String methodName, int colorAttr) {
    resolved(viewId, methodName, ColorStateList.class, ctx -> {
      TypedValue tv = new TypedValue();
      ctx.getTheme().resolveAttribute(colorAttr, tv, true);
      return tv.resourceId != 0 ? ctx.getResources().getColorStateList(tv.resourceId, ctx.getTheme()) : ColorStateList.valueOf(tv.data);
    });
  }
  public void setIcon(int viewId, String methodName, Icon notNight, Icon night) { resolved(viewId, methodName, Icon.class, ctx -> isNight(ctx) ? night : notNight); }
  public void setIntDimen(int viewId, String methodName, int dimenResource) {
    resolved(viewId, methodName, int.class, ctx -> ctx.getResources().getDimensionPixelSize(dimenResource));
  }
  public void setIntDimen(int viewId, String methodName, float value, int unit) {
    resolved(viewId, methodName, int.class, ctx -> Math.round(TypedValue.applyDimension(unit, value, ctx.getResources().getDisplayMetrics())));
  }
  public void setIntDimenAttr(int viewId, String methodName, int dimenAttr) {
    resolved(viewId, methodName, int.class, ctx -> Math.round(attrDimension(ctx, dimenAttr)));
  }
  public void setFloatDimen(int viewId, String methodName, int dimenResource) {
    resolved(viewId, methodName, float.class, ctx -> ctx.getResources().getDimension(dimenResource));
  }
  public void setFloatDimen(int viewId, String methodName, float value, int unit) {
    resolved(viewId, methodName, float.class, ctx -> TypedValue.applyDimension(unit, value, ctx.getResources().getDisplayMetrics()));
  }
  public void setFloatDimenAttr(int viewId, String methodName, int dimenAttr) { resolved(viewId, methodName, float.class, ctx -> attrDimension(ctx, dimenAttr)); }
  public void setCharSequence(int viewId, String methodName, int stringResource) {
    resolved(viewId, methodName, CharSequence.class, ctx -> ctx.getResources().getText(stringResource));
  }
  public void setCharSequenceAttr(int viewId, String methodName, int stringAttribute) {
    resolved(viewId, methodName, CharSequence.class, ctx -> {
      TypedValue tv = new TypedValue();
      ctx.getTheme().resolveAttribute(stringAttribute, tv, true);
      return tv.resourceId != 0 ? ctx.getResources().getText(tv.resourceId) : tv.string;
    });
  }
  private static boolean isNight(Context ctx) {
    return (ctx.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
        == android.content.res.Configuration.UI_MODE_NIGHT_YES;
  }
  private static float attrDimension(Context ctx, int attr) {
    TypedValue tv = new TypedValue();
    ctx.getTheme().resolveAttribute(attr, tv, true);
    return tv.getDimension(ctx.getResources().getDisplayMetrics());
  }
  private interface Resolver { Object value(Context ctx); }
  private void reflection(int viewId, String methodName, Class<?> type, Object value) {
    onView(viewId, (v, ctx) -> call(v, methodName, type, value));
  }
  private void resolved(int viewId, String methodName, Class<?> type, Resolver r) {
    onView(viewId, (v, ctx) -> call(v, methodName, type, r.value(ctx)));
  }
  /** the platform's remotable setters directly; others through the runtime's reflection */
  static void call(View v, String m, Class<?> type, Object value) {
    if (Setters.apply(v, m, type, value)) return;
    try {
      a2w.jdk.reflect.Method method = a2w.jdk.Compat.Class_getMethod(v.getClass(), m, new Class<?>[] {type});
      method.invoke(v, value);
    } catch (NoSuchMethodException e) {
      throw new ActionException("view: " + v.getClass().getName() + " doesn't have method: " + m + "(" + type.getName() + ")");
    } catch (a2w.jdk.reflect.InvocationTargetException e) {
      throw new ActionException(e);
    } catch (IllegalAccessException e) {
      throw new ActionException(e);
    }
  }

  // ---------------------------------------------------------------- view actions
  public void setViewVisibility(int viewId, int visibility) { setInt(viewId, "setVisibility", visibility); }
  public void setTextViewText(int viewId, CharSequence text) { setCharSequence(viewId, "setText", text); }
  public void setTextViewTextSize(int viewId, int units, float size) { onView(viewId, (v, ctx) -> ((TextView) v).setTextSize(units, size)); }
  public void setTextViewCompoundDrawables(int viewId, int left, int top, int right, int bottom) {
    onView(viewId, (v, ctx) -> ((TextView) v).setCompoundDrawablesWithIntrinsicBounds(left, top, right, bottom));
  }
  public void setTextViewCompoundDrawablesRelative(int viewId, int start, int top, int end, int bottom) {
    onView(viewId, (v, ctx) -> ((TextView) v).setCompoundDrawablesRelativeWithIntrinsicBounds(start, top, end, bottom));
  }
  public void setTextColor(int viewId, int color) { setInt(viewId, "setTextColor", color); }
  public void setImageViewResource(int viewId, int srcId) { setInt(viewId, "setImageResource", srcId); }
  public void setImageViewUri(int viewId, Uri uri) { setUri(viewId, "setImageURI", uri); }
  public void setImageViewBitmap(int viewId, Bitmap bitmap) { setBitmap(viewId, "setImageBitmap", bitmap); }
  public void setImageViewIcon(int viewId, Icon icon) { setIcon(viewId, "setImageIcon", icon); }
  public void setEmptyView(int viewId, int emptyViewId) {
    add((root, parent, ctx) -> {
      View v = root.findViewById(viewId), empty = root.findViewById(emptyViewId);
      if (v instanceof AdapterView && empty != null) ((AdapterView<?>) v).setEmptyView(empty);
    });
  }
  public void setChronometer(int viewId, long base, String format, boolean started) {
    onView(viewId, (v, ctx) -> {
      Chronometer c = (Chronometer) v;
      c.setBase(base);
      c.setFormat(format);
      if (started) c.start(); else c.stop();
    });
  }
  public void setChronometerCountDown(int viewId, boolean isCountDown) { onView(viewId, (v, ctx) -> ((Chronometer) v).setCountDown(isCountDown)); }
  public void setProgressBar(int viewId, int max, int progress, boolean indeterminate) {
    onView(viewId, (v, ctx) -> {
      ProgressBar p = (ProgressBar) v;
      p.setIndeterminate(indeterminate);
      if (!indeterminate) {
        p.setMax(max);
        p.setProgress(progress);
      }
    });
  }
  public void setContentDescription(int viewId, CharSequence contentDescription) { setCharSequence(viewId, "setContentDescription", contentDescription); }
  public void setAccessibilityTraversalBefore(int viewId, int nextId) { onView(viewId, (v, ctx) -> v.setAccessibilityTraversalBefore(nextId)); }
  public void setAccessibilityTraversalAfter(int viewId, int nextId) { onView(viewId, (v, ctx) -> v.setAccessibilityTraversalAfter(nextId)); }
  public void setLabelFor(int viewId, int labeledId) { onView(viewId, (v, ctx) -> v.setLabelFor(labeledId)); }
  public void setCompoundButtonChecked(int viewId, boolean checked) { onView(viewId, (v, ctx) -> ((CompoundButton) v).setChecked(checked)); }
  public void setRadioGroupChecked(int viewId, int checkedId) { onView(viewId, (v, ctx) -> ((RadioGroup) v).check(checkedId)); }
  public void setViewPadding(int viewId, int left, int top, int right, int bottom) { onView(viewId, (v, ctx) -> v.setPadding(left, top, right, bottom)); }
  public void setScrollPosition(int viewId, int position) { onView(viewId, (v, ctx) -> ((AbsListView) v).smoothScrollToPosition(position)); }
  public void setRelativeScrollPosition(int viewId, int offset) {
    onView(viewId, (v, ctx) -> { AbsListView l = (AbsListView) v; l.smoothScrollToPosition(Math.max(0, l.getFirstVisiblePosition() + offset)); });
  }
  public void setDisplayedChild(int viewId, int childIndex) {
    onView(viewId, (v, ctx) -> {
      if (v instanceof ViewAnimator) ((ViewAnimator) v).setDisplayedChild(childIndex);
      else if (v instanceof AdapterViewAnimator) ((AdapterViewAnimator) v).setDisplayedChild(childIndex);
    });
  }
  public void showNext(int viewId) {
    onView(viewId, (v, ctx) -> {
      if (v instanceof ViewAnimator) ((ViewAnimator) v).showNext();
      else if (v instanceof AdapterViewAnimator) ((AdapterViewAnimator) v).showNext();
    });
  }
  public void showPrevious(int viewId) {
    onView(viewId, (v, ctx) -> {
      if (v instanceof ViewAnimator) ((ViewAnimator) v).showPrevious();
      else if (v instanceof AdapterViewAnimator) ((AdapterViewAnimator) v).showPrevious();
    });
  }
  public void addView(int viewId, RemoteViews nestedView) { addStableView(viewId, nestedView, View.NO_ID); }
  public void addStableView(int viewId, RemoteViews nestedView, int stableId) {
    onView(viewId, (v, ctx) -> { ViewGroup g = (ViewGroup) v; g.addView(nestedView.apply(ctx, g)); });
  }
  public void removeAllViews(int viewId) { onView(viewId, (v, ctx) -> ((ViewGroup) v).removeAllViews()); }

  // ---------------------------------------------------------------- layout parameters and outline
  private static int px(Context ctx, float value, int units) {
    if (units == TypedValue.COMPLEX_UNIT_PX && (value == ViewGroup.LayoutParams.MATCH_PARENT || value == ViewGroup.LayoutParams.WRAP_CONTENT)) return (int) value;
    return Math.round(TypedValue.applyDimension(units, value, ctx.getResources().getDisplayMetrics()));
  }
  private interface Size { int px(Context ctx); }
  private void layoutWidth(int viewId, Size s) {
    onView(viewId, (v, ctx) -> { ViewGroup.LayoutParams lp = v.getLayoutParams(); if (lp != null) { lp.width = s.px(ctx); v.setLayoutParams(lp); } });
  }
  private void layoutHeight(int viewId, Size s) {
    onView(viewId, (v, ctx) -> { ViewGroup.LayoutParams lp = v.getLayoutParams(); if (lp != null) { lp.height = s.px(ctx); v.setLayoutParams(lp); } });
  }
  private void margin(int viewId, int type, Size s) {
    onView(viewId, (v, ctx) -> {
      if (!(v.getLayoutParams() instanceof ViewGroup.MarginLayoutParams lp)) return;
      int px = s.px(ctx);
      switch (type) {
        case MARGIN_LEFT: lp.leftMargin = px; break;
        case MARGIN_TOP: lp.topMargin = px; break;
        case MARGIN_RIGHT: lp.rightMargin = px; break;
        case MARGIN_BOTTOM: lp.bottomMargin = px; break;
        case MARGIN_START: lp.setMarginStart(px); break;
        case MARGIN_END: lp.setMarginEnd(px); break;
        default: throw new IllegalArgumentException("Unknown margin type " + type);
      }
      v.setLayoutParams(lp);
    });
  }
  public void setViewLayoutWidth(int viewId, float width, int units) { layoutWidth(viewId, ctx -> px(ctx, width, units)); }
  public void setViewLayoutWidthDimen(int viewId, int widthDimen) { layoutWidth(viewId, ctx -> widthDimen == 0 ? 0 : ctx.getResources().getDimensionPixelSize(widthDimen)); }
  public void setViewLayoutWidthAttr(int viewId, int widthAttr) { layoutWidth(viewId, ctx -> Math.round(attrDimension(ctx, widthAttr))); }
  public void setViewLayoutHeight(int viewId, float height, int units) { layoutHeight(viewId, ctx -> px(ctx, height, units)); }
  public void setViewLayoutHeightDimen(int viewId, int heightDimen) { layoutHeight(viewId, ctx -> heightDimen == 0 ? 0 : ctx.getResources().getDimensionPixelSize(heightDimen)); }
  public void setViewLayoutHeightAttr(int viewId, int heightAttr) { layoutHeight(viewId, ctx -> Math.round(attrDimension(ctx, heightAttr))); }
  public void setViewLayoutMargin(int viewId, int type, float value, int units) { margin(viewId, type, ctx -> px(ctx, value, units)); }
  public void setViewLayoutMarginDimen(int viewId, int type, int dimen) { margin(viewId, type, ctx -> dimen == 0 ? 0 : ctx.getResources().getDimensionPixelSize(dimen)); }
  public void setViewLayoutMarginAttr(int viewId, int type, int attr) { margin(viewId, type, ctx -> Math.round(attrDimension(ctx, attr))); }
  private void radius(int viewId, Resolver r) {
    onView(viewId, (v, ctx) -> {
      v.setOutlineProvider(new RemoteViewOutlineProvider((Float) r.value(ctx)));
      v.setClipToOutline(true);
    });
  }
  public void setViewOutlinePreferredRadius(int viewId, float radius, int units) {
    radius(viewId, ctx -> TypedValue.applyDimension(units, radius, ctx.getResources().getDisplayMetrics()));
  }
  public void setViewOutlinePreferredRadiusDimen(int viewId, int resId) { radius(viewId, ctx -> ctx.getResources().getDimension(resId)); }
  public void setViewOutlinePreferredRadiusAttr(int viewId, int attrId) { radius(viewId, ctx -> attrDimension(ctx, attrId)); }

  // ---------------------------------------------------------------- clicks and collections
  public void setOnClickPendingIntent(int viewId, PendingIntent pendingIntent) { setOnClickResponse(viewId, RemoteResponse.fromPendingIntent(pendingIntent)); }
  public void setOnClickFillInIntent(int viewId, Intent fillInIntent) { setOnClickResponse(viewId, RemoteResponse.fromFillInIntent(fillInIntent)); }
  public void setOnClickResponse(int viewId, RemoteResponse response) {
    onView(viewId, (v, ctx) -> v.setOnClickListener(view -> response.send(view, null)));
  }
  public void setOnCheckedChangeResponse(int viewId, RemoteResponse response) {
    onView(viewId, (v, ctx) -> ((CompoundButton) v).setOnCheckedChangeListener((button, checked) -> {
      Intent extra = new Intent().putExtra(EXTRA_CHECKED, checked);
      response.send(button, extra);
    }));
  }
  /** (no stylus on the page) */
  public void setOnStylusHandwritingPendingIntent(int viewId, PendingIntent pendingIntent) {}
  public void setPendingIntentTemplate(int viewId, PendingIntent pendingIntentTemplate) {
    onView(viewId, (v, ctx) -> TEMPLATES.put(v, pendingIntentTemplate));
  }
  public void setRemoteAdapter(int viewId, RemoteCollectionItems items) {
    onView(viewId, (v, ctx) -> {
      @SuppressWarnings("unchecked") AdapterView<Adapter> av = (AdapterView<Adapter>) v;
      av.setAdapter(new ItemsAdapter(items, ctx));
    });
  }
  /** a RemoteViewsService of this app feeds the collection (RemoteViewsAdapter) */
  @Deprecated public void setRemoteAdapter(int appWidgetId, int viewId, Intent intent) { setRemoteAdapter(viewId, intent); }
  @Deprecated public void setRemoteAdapter(int viewId, Intent intent) {
    onView(viewId, (v, ctx) -> {
      if (v instanceof AbsListView) ((AbsListView) v).setRemoteViewsAdapter(intent);
      else if (v instanceof AdapterViewAnimator) ((AdapterViewAnimator) v).setRemoteViewsAdapter(intent);
      else throw new ActionException("setRemoteAdapter: view " + viewId + " is not a collection view");
    });
  }
  /** (hidden) handles a click in RemoteViews (instead of sending its pending intent) */
  public interface InteractionHandler {
    boolean onInteraction(View view, PendingIntent pendingIntent, RemoteResponse response);
  }
  private static final class ItemsAdapter extends BaseAdapter {
    private final RemoteCollectionItems items;
    private final Context context;
    ItemsAdapter(RemoteCollectionItems items, Context context) { this.items = items; this.context = context; }
    @Override public int getCount() { return items.getItemCount(); }
    @Override public Object getItem(int position) { return items.getItemView(position); }
    @Override public long getItemId(int position) { return items.getItemId(position); }
    @Override public boolean hasStableIds() { return items.hasStableIds(); }
    @Override public int getViewTypeCount() { return Math.max(1, items.getViewTypeCount()); }
    @Override public View getView(int position, View convertView, ViewGroup parent) { return items.getItemView(position).apply(context, parent); }
  }

  // ---------------------------------------------------------------- applying
  private RemoteViews chooseLayout(Context context, ViewGroup parent) {
    if (mLandscape != null) {
      return context.getResources().getConfiguration().orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE ? mLandscape : mPortrait;
    }
    if (mSized != null) {
      float density = context.getResources().getDisplayMetrics().density;
      float w = parent != null && parent.getWidth() > 0 ? parent.getWidth() / density : Float.MAX_VALUE;
      float h = parent != null && parent.getHeight() > 0 ? parent.getHeight() / density : Float.MAX_VALUE;
      RemoteViews best = null, smallest = null;
      float bestArea = -1, smallestArea = Float.MAX_VALUE;
      for (Map.Entry<SizeF, RemoteViews> e : mSized.entrySet()) {
        SizeF s = e.getKey();
        float area = s.getWidth() * s.getHeight();
        if (area < smallestArea) { smallestArea = area; smallest = e.getValue(); }
        if (s.getWidth() <= w && s.getHeight() <= h && area > bestArea) { bestArea = area; best = e.getValue(); }
      }
      return best != null ? best : smallest;
    }
    return this;
  }
  public View apply(Context context, ViewGroup parent) {
    if (mDrawInstructions != null) return new FrameLayout(context);
    RemoteViews rv = chooseLayout(context, parent);
    LayoutInflater inflater = LayoutInflater.from(context).cloneInContext(context);
    inflater.setFilter(rv);
    View result = inflater.inflate(rv.mLayoutId, parent, false);
    if (rv.mViewId != View.NO_ID) result.setId(rv.mViewId);
    rv.performApply(result, parent, context);
    return result;
  }
  public void reapply(Context context, View v) {
    RemoteViews rv = chooseLayout(context, v.getParent() instanceof ViewGroup ? (ViewGroup) v.getParent() : null);
    rv.performApply(v, v.getParent() instanceof ViewGroup ? (ViewGroup) v.getParent() : null, context);
  }
  private void performApply(View v, ViewGroup parent, Context context) {
    for (Action a : mActions) a.apply(v, parent, context);
  }

  // ---------------------------------------------------------------- parcels (in the process: by reference)
  private static final class Wire implements java.io.Serializable {
    final transient RemoteViews views;
    Wire(RemoteViews views) { this.views = views; }
  }
  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel dest, int flags) { dest.writeSerializable(new Wire(new RemoteViews(this))); }
  public static final Creator<RemoteViews> CREATOR = new Creator<RemoteViews>() {
    @Override public RemoteViews createFromParcel(Parcel parcel) { return new RemoteViews(parcel); }
    @Override public RemoteViews[] newArray(int size) { return new RemoteViews[size]; }
  };

  // ---------------------------------------------------------------- nested types
  public static class ActionException extends RuntimeException {
    public ActionException(Exception ex) { super(ex); }
    public ActionException(String message) { super(message); }
  }
  @java.lang.annotation.Retention(java.lang.annotation.RetentionPolicy.RUNTIME)
  @java.lang.annotation.Target(java.lang.annotation.ElementType.TYPE)
  public @interface RemoteView {}
  /** what a click sends: a pending intent, or a fill-in intent for the collection's template */
  public static class RemoteResponse {
    private PendingIntent mPendingIntent;
    private Intent mFillIntent;
    private final ArrayList<Integer> mElementIds = new ArrayList<>();
    private final ArrayList<String> mElementNames = new ArrayList<>();
    public RemoteResponse() {}
    public static RemoteResponse fromPendingIntent(PendingIntent pendingIntent) {
      RemoteResponse r = new RemoteResponse();
      r.mPendingIntent = pendingIntent;
      return r;
    }
    public static RemoteResponse fromFillInIntent(Intent fillIntent) {
      RemoteResponse r = new RemoteResponse();
      r.mFillIntent = fillIntent;
      return r;
    }
    public RemoteResponse addSharedElement(int viewId, String sharedElementName) {
      mElementIds.add(viewId);
      mElementNames.add(sharedElementName);
      return this;
    }
    void send(View v, Intent extra) {
      android.graphics.Rect bounds = new android.graphics.Rect();
      int[] loc = new int[2];
      v.getLocationOnScreen(loc);
      bounds.set(loc[0], loc[1], loc[0] + v.getWidth(), loc[1] + v.getHeight());
      PendingIntent pi = mPendingIntent;
      Intent fill = new Intent();
      if (pi == null && mFillIntent != null) {
        for (View p = v; p != null; p = p.getParent() instanceof View ? (View) p.getParent() : null) {
          if (TEMPLATES.containsKey(p)) { pi = TEMPLATES.get(p); break; }
        }
        fill = new Intent(mFillIntent);
      }
      if (pi == null) return;
      if (extra != null) fill.putExtras(extra);
      fill.setSourceBounds(bounds);
      try {
        pi.send(v.getContext(), 0, fill);
      } catch (PendingIntent.CanceledException e) {
        android.util.Log.e("RemoteViews", "Cannot send pending intent: ", e);
      }
    }
  }
  public static final class RemoteCollectionItems implements android.os.Parcelable {
    private final long[] mIds;
    private final RemoteViews[] mViews;
    private final boolean mHasStableIds;
    private final int mViewTypeCount;
    RemoteCollectionItems(long[] ids, RemoteViews[] views, boolean hasStableIds, int viewTypeCount) {
      mIds = ids;
      mViews = views;
      mHasStableIds = hasStableIds;
      mViewTypeCount = viewTypeCount;
    }
    public int getItemCount() { return mIds.length; }
    public long getItemId(int position) { return mIds[position]; }
    public RemoteViews getItemView(int position) { return mViews[position]; }
    public boolean hasStableIds() { return mHasStableIds; }
    public int getViewTypeCount() { return mViewTypeCount; }
    @Override public int describeContents() { return 0; }
    @Override public void writeToParcel(Parcel dest, int flags) {
      dest.writeBoolean(mHasStableIds);
      dest.writeInt(mViewTypeCount);
      dest.writeLongArray(mIds);
      dest.writeTypedArray(mViews, flags);
    }
    public static final Creator<RemoteCollectionItems> CREATOR = new Creator<RemoteCollectionItems>() {
      @Override public RemoteCollectionItems createFromParcel(Parcel in) {
        boolean stable = in.readBoolean();
        int types = in.readInt();
        long[] ids = in.createLongArray();
        RemoteViews[] views = in.createTypedArray(RemoteViews.CREATOR);
        return new RemoteCollectionItems(ids, views, stable, types);
      }
      @Override public RemoteCollectionItems[] newArray(int size) { return new RemoteCollectionItems[size]; }
    };
    public static final class Builder {
      private final ArrayList<Long> mIds = new ArrayList<>();
      private final ArrayList<RemoteViews> mViews = new ArrayList<>();
      private boolean mHasStableIds;
      private int mViewTypeCount;
      public Builder() {}
      public Builder addItem(long id, RemoteViews view) {
        if (view == null) throw new NullPointerException();
        mIds.add(id);
        mViews.add(view);
        return this;
      }
      public Builder setHasStableIds(boolean hasStableIds) { mHasStableIds = hasStableIds; return this; }
      public Builder setViewTypeCount(int viewTypeCount) { mViewTypeCount = viewTypeCount; return this; }
      public RemoteCollectionItems build() {
        java.util.HashSet<Integer> layouts = new java.util.HashSet<>();
        for (RemoteViews v : mViews) layouts.add(v.getLayoutId());
        if (mViewTypeCount < 1) mViewTypeCount = layouts.size();
        if (layouts.size() > mViewTypeCount) {
          throw new IllegalArgumentException("View type count is set to " + mViewTypeCount + ", but the collection contains " + layouts.size()
              + " different layout ids");
        }
        long[] ids = new long[mIds.size()];
        for (int i = 0; i < ids.length; i++) ids[i] = mIds.get(i);
        return new RemoteCollectionItems(ids, mViews.toArray(new RemoteViews[0]), mHasStableIds, Math.max(mViewTypeCount, 1));
      }
    }
  }
  /** (API 35) a remote compose document's instructions */
  public static final class DrawInstructions {
    final java.util.List<byte[]> mInstructions;
    private DrawInstructions(java.util.List<byte[]> instructions) { mInstructions = instructions; }
    public static long getSupportedVersion() { return 1; }
    public static final class Builder {
      private final java.util.List<byte[]> mInstructions;
      public Builder(java.util.List<byte[]> instructions) {
        if (instructions == null) throw new NullPointerException();
        mInstructions = new ArrayList<>(instructions);
      }
      public DrawInstructions build() { return new DrawInstructions(mInstructions); }
    }
  }
  /** an outline with rounded corners of the preferred radius */
  public static final class RemoteViewOutlineProvider extends android.view.ViewOutlineProvider {
    private final float mRadius;
    public RemoteViewOutlineProvider(float radius) { mRadius = radius; }
    public float getRadius() { return mRadius; }
    @Override public void getOutline(View view, android.graphics.Outline outline) {
      outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), mRadius);
    }
  }

  /** the platform's remotable setters (@RemotableViewMethod) called without reflection */
  static final class Setters {
    private Setters() {}
    static boolean apply(View v, String m, Class<?> type, Object value) {
      if (type == int.class) {
        int i = (Integer) value;
        switch (m) {
          case "setVisibility": v.setVisibility(i); return true;
          case "setBackgroundColor": v.setBackgroundColor(i); return true;
          case "setBackgroundResource": v.setBackgroundResource(i); return true;
          case "setMinimumHeight": v.setMinimumHeight(i); return true;
          case "setMinimumWidth": v.setMinimumWidth(i); return true;
          case "setLayoutDirection": v.setLayoutDirection(i); return true;
          default: break;
        }
        if (v instanceof TextView t) {
          switch (m) {
            case "setTextColor": t.setTextColor(i); return true;
            case "setHintTextColor": t.setHintTextColor(i); return true;
            case "setLinkTextColor": t.setLinkTextColor(i); return true;
            case "setGravity": t.setGravity(i); return true;
            case "setMaxLines": t.setMaxLines(i); return true;
            case "setMinLines": t.setMinLines(i); return true;
            case "setLines": t.setLines(i); return true;
            case "setCompoundDrawablePadding": t.setCompoundDrawablePadding(i); return true;
            case "setPaintFlags": t.setPaintFlags(i); return true;
            case "setText": t.setText(i); return true;
            case "setHint": t.setHint(i); return true;
            default: break;
          }
        }
        if (v instanceof ImageView iv) {
          switch (m) {
            case "setImageResource": iv.setImageResource(i); return true;
            case "setImageAlpha": iv.setImageAlpha(i); return true;
            case "setAlpha": iv.setAlpha(i); return true;
            case "setImageLevel": iv.setImageLevel(i); return true;
            case "setColorFilter": iv.setColorFilter(i); return true;
            case "setMaxHeight": iv.setMaxHeight(i); return true;
            case "setMaxWidth": iv.setMaxWidth(i); return true;
            default: break;
          }
        }
        if (v instanceof ProgressBar p) {
          switch (m) {
            case "setProgress": p.setProgress(i); return true;
            case "setMax": p.setMax(i); return true;
            case "setMin": p.setMin(i); return true;
            case "setSecondaryProgress": p.setSecondaryProgress(i); return true;
            default: break;
          }
        }
        if (v instanceof ViewAnimator a && m.equals("setDisplayedChild")) { a.setDisplayedChild(i); return true; }
        return false;
      }
      if (type == boolean.class) {
        boolean b = (Boolean) value;
        switch (m) {
          case "setEnabled": v.setEnabled(b); return true;
          case "setClipToOutline": v.setClipToOutline(b); return true;
          case "setFocusable": v.setFocusable(b); return true;
          case "setClickable": v.setClickable(b); return true;
          default: break;
        }
        if (v instanceof TextView t) {
          switch (m) {
            case "setSingleLine": t.setSingleLine(b); return true;
            case "setAllCaps": t.setAllCaps(b); return true;
            default: break;
          }
        }
        if (v instanceof CompoundButton c && m.equals("setChecked")) { c.setChecked(b); return true; }
        if (v instanceof ProgressBar p && m.equals("setIndeterminate")) { p.setIndeterminate(b); return true; }
        if (v instanceof ImageView iv && m.equals("setAdjustViewBounds")) { iv.setAdjustViewBounds(b); return true; }
        if (v instanceof Chronometer c && m.equals("setStarted")) { if (b) c.start(); else c.stop(); return true; }
        if (v instanceof Chronometer c && m.equals("setCountDown")) { c.setCountDown(b); return true; }
        return false;
      }
      if (type == float.class) {
        float f = (Float) value;
        switch (m) {
          case "setAlpha": v.setAlpha(f); return true;
          case "setTranslationX": v.setTranslationX(f); return true;
          case "setTranslationY": v.setTranslationY(f); return true;
          case "setRotation": v.setRotation(f); return true;
          case "setScaleX": v.setScaleX(f); return true;
          case "setScaleY": v.setScaleY(f); return true;
          case "setElevation": v.setElevation(f); return true;
          default: break;
        }
        if (v instanceof TextView t && m.equals("setTextSize")) { t.setTextSize(f); return true; }
        return false;
      }
      if (type == long.class && v instanceof Chronometer c && m.equals("setBase")) { c.setBase((Long) value); return true; }
      if (type == CharSequence.class || type == String.class) {
        CharSequence s = (CharSequence) value;
        switch (m) {
          case "setContentDescription": v.setContentDescription(s); return true;
          case "setStateDescription": v.setStateDescription(s); return true;
          case "setTooltipText": v.setTooltipText(s); return true;
          default: break;
        }
        if (v instanceof TextView t) {
          if (m.equals("setText")) { t.setText(s); return true; }
          if (m.equals("setHint")) { t.setHint(s); return true; }
        }
        if (v instanceof Chronometer c && m.equals("setFormat")) { c.setFormat(s == null ? null : s.toString()); return true; }
        return false;
      }
      if (type == Uri.class && v instanceof ImageView iv && m.equals("setImageURI")) { iv.setImageURI((Uri) value); return true; }
      if (type == Bitmap.class && v instanceof ImageView iv && m.equals("setImageBitmap")) { iv.setImageBitmap((Bitmap) value); return true; }
      if (type == Icon.class && v instanceof ImageView iv && m.equals("setImageIcon")) { iv.setImageIcon((Icon) value); return true; }
      if (type == ColorStateList.class) {
        ColorStateList c = (ColorStateList) value;
        switch (m) {
          case "setBackgroundTintList": v.setBackgroundTintList(c); return true;
          case "setForegroundTintList": v.setForegroundTintList(c); return true;
          default: break;
        }
        if (v instanceof TextView t && m.equals("setTextColor")) { t.setTextColor(c); return true; }
        if (v instanceof ImageView iv && m.equals("setImageTintList")) { iv.setImageTintList(c); return true; }
        if (v instanceof ProgressBar p && m.equals("setProgressTintList")) { p.setProgressTintList(c); return true; }
        if (v instanceof ProgressBar p && m.equals("setProgressBackgroundTintList")) { p.setProgressBackgroundTintList(c); return true; }
        if (v instanceof ProgressBar p && m.equals("setIndeterminateTintList")) { p.setIndeterminateTintList(c); return true; }
        return false;
      }
      return false;
    }
  }
}
