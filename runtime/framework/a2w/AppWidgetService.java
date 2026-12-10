package a2w;

import android.app.Activity;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.appwidget.PendingHostUpdate;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentSender;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ParceledListSlice;
import android.content.pm.ResolveInfo;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.content.res.XmlResourceParser;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Parcel;
import android.os.RemoteException;
import android.util.AttributeSet;
import android.util.Log;
import android.util.TypedValue;
import android.util.Xml;
import android.view.View;
import android.widget.RemoteViews;
import com.android.internal.appwidget.IAppWidgetHost;
import com.android.internal.appwidget.IAppWidgetService;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/**
 * (not API) The app widget service (AOSP's AppWidgetServiceImpl) for the app: its providers are the app's receivers
 * with an android.appwidget.provider metadata (parsed as AOSP parses it), its hosts the app's AppWidgetHosts. Widget
 * ids are allocated per host, bound to a provider when the user allowed the host to bind widgets (Settings' dialog
 * for ACTION_APPWIDGET_BIND: BIND_APPWIDGET is a system permission), and the providers hear ENABLED, UPDATE,
 * OPTIONS_CHANGED, DELETED and DISABLED as on a device, with periodic updates while the app runs. Views go to the
 * listening hosts (or wait for them to listen); generated previews are kept per category. Hosts, widgets, options and
 * the bind grants are kept in the system's user data; views are not (AOSP keeps none either).
 */
public final class AppWidgetService extends IAppWidgetService.Stub {
  private static final String TAG = "AppWidgetService";
  private static final long MIN_UPDATE_PERIOD = 30 * 60 * 1000L;   // AOSP's minimum updatePeriodMillis
  private static AppWidgetService sInstance;
  public static synchronized AppWidgetService get() {
    if (sInstance == null) sInstance = new AppWidgetService();
    return sInstance;
  }
  private AppWidgetService() {}

  private static final class Provider {
    final ComponentName component;
    AppWidgetProviderInfo info;
    final ArrayList<Widget> widgets = new ArrayList<>();
    final HashMap<Integer, RemoteViews> previews = new HashMap<>();
    Runnable periodic;
    Provider(ComponentName component) { this.component = component; }
  }
  private static final class Host {
    final String pkg;
    final int hostId;
    IAppWidgetHost callbacks;
    final ArrayList<Widget> widgets = new ArrayList<>();
    Host(String pkg, int hostId) { this.pkg = pkg; this.hostId = hostId; }
  }
  private static final class Widget {
    final int id;
    final Host host;
    Provider provider;
    Bundle options = new Bundle();
    RemoteViews views;
    Widget(int id, Host host) { this.id = id; this.host = host; }
  }

  private final LinkedHashMap<ComponentName, Provider> mProviders = new LinkedHashMap<>();
  private final ArrayList<Host> mHosts = new ArrayList<>();
  private final LinkedHashMap<Integer, Widget> mWidgets = new LinkedHashMap<>();
  private final Set<String> mBindGranted = new LinkedHashSet<>();
  private int mNextWidgetId = 1;
  private boolean mLoaded;

  private static Context ctx() { return ActivityThread.baseContext(); }
  private static Handler main() { return new Handler(Looper.getMainLooper()); }
  private static String self() { return ctx().getPackageName(); }

  private synchronized void ensureLoaded() {
    if (mLoaded) return;
    mLoaded = true;
    loadProviders();
    load();
  }

  // ---------------------------------------------------------------- providers (AOSP's parseAppWidgetProviderInfo)

  private void loadProviders() {
    PackageManager pm = ctx().getPackageManager();
    for (ResolveInfo ri : pm.queryBroadcastReceivers(new Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE).setPackage(self()), PackageManager.GET_META_DATA)) {
      ActivityInfo ai = ri.activityInfo;
      if (ai == null || ai.metaData == null || ai.metaData.getInt(AppWidgetManager.META_DATA_APPWIDGET_PROVIDER) == 0) continue;
      ComponentName c = new ComponentName(ai.packageName, ai.name);
      AppWidgetProviderInfo info = parse(ai, c, AppWidgetManager.META_DATA_APPWIDGET_PROVIDER);
      if (info == null) continue;
      info.isExtendedFromAppWidgetProvider = extendsProvider(c);
      Provider p = new Provider(c);
      p.info = info;
      mProviders.put(c, p);
    }
  }
  private static boolean extendsProvider(ComponentName c) {
    try {
      return android.appwidget.AppWidgetProvider.class.isAssignableFrom(Class.forName(c.getClassName()));
    } catch (ClassNotFoundException | RuntimeException e) {
      return false;
    }
  }

  private static AppWidgetProviderInfo parse(ActivityInfo activityInfo, ComponentName component, String metadataKey) {
    PackageManager pm = ctx().getPackageManager();
    try (XmlResourceParser parser = activityInfo.loadXmlMetaData(pm, metadataKey)) {
      if (parser == null) {
        Log.w(TAG, "No " + metadataKey + " meta-data for AppWidget provider '" + component + '\'');
        return null;
      }
      AttributeSet attrs = Xml.asAttributeSet(parser);
      int type;
      while ((type = parser.next()) != XmlPullParser.END_DOCUMENT && type != XmlPullParser.START_TAG) { }
      if (!"appwidget-provider".equals(parser.getName())) {
        Log.w(TAG, "Meta-data does not start with appwidget-provider tag for AppWidget provider " + component);
        return null;
      }
      AppWidgetProviderInfo info = new AppWidgetProviderInfo();
      info.provider = component;
      info.providerInfo = activityInfo;
      Resources resources = ctx().getResources();
      TypedArray sa = resources.obtainAttributes(attrs, com.android.internal.R.styleable.AppWidgetProviderInfo);
      // the dimensions as complex data, converted by AppWidgetManager (updateDimensions)
      TypedValue value = sa.peekValue(com.android.internal.R.styleable.AppWidgetProviderInfo_minWidth);
      info.minWidth = value != null ? value.data : 0;
      value = sa.peekValue(com.android.internal.R.styleable.AppWidgetProviderInfo_minHeight);
      info.minHeight = value != null ? value.data : 0;
      value = sa.peekValue(com.android.internal.R.styleable.AppWidgetProviderInfo_minResizeWidth);
      info.minResizeWidth = value != null ? value.data : info.minWidth;
      value = sa.peekValue(com.android.internal.R.styleable.AppWidgetProviderInfo_minResizeHeight);
      info.minResizeHeight = value != null ? value.data : info.minHeight;
      value = sa.peekValue(com.android.internal.R.styleable.AppWidgetProviderInfo_maxResizeWidth);
      info.maxResizeWidth = value != null ? value.data : 0;
      value = sa.peekValue(com.android.internal.R.styleable.AppWidgetProviderInfo_maxResizeHeight);
      info.maxResizeHeight = value != null ? value.data : 0;
      info.targetCellWidth = sa.getInt(com.android.internal.R.styleable.AppWidgetProviderInfo_targetCellWidth, 0);
      info.targetCellHeight = sa.getInt(com.android.internal.R.styleable.AppWidgetProviderInfo_targetCellHeight, 0);
      info.updatePeriodMillis = sa.getInt(com.android.internal.R.styleable.AppWidgetProviderInfo_updatePeriodMillis, 0);
      info.initialLayout = sa.getResourceId(com.android.internal.R.styleable.AppWidgetProviderInfo_initialLayout, 0);
      info.initialKeyguardLayout = sa.getResourceId(com.android.internal.R.styleable.AppWidgetProviderInfo_initialKeyguardLayout, 0);
      String className = sa.getString(com.android.internal.R.styleable.AppWidgetProviderInfo_configure);
      if (className != null) {
        if (className.startsWith(".")) className = component.getPackageName() + className;
        info.configure = new ComponentName(component.getPackageName(), className);
      }
      info.label = activityInfo.loadLabel(pm).toString();
      info.icon = activityInfo.getIconResource();
      info.previewImage = sa.getResourceId(com.android.internal.R.styleable.AppWidgetProviderInfo_previewImage, 0);
      info.previewLayout = sa.getResourceId(com.android.internal.R.styleable.AppWidgetProviderInfo_previewLayout, 0);
      info.autoAdvanceViewId = sa.getResourceId(com.android.internal.R.styleable.AppWidgetProviderInfo_autoAdvanceViewId, View.NO_ID);
      info.resizeMode = sa.getInt(com.android.internal.R.styleable.AppWidgetProviderInfo_resizeMode, AppWidgetProviderInfo.RESIZE_NONE);
      info.widgetCategory = sa.getInt(com.android.internal.R.styleable.AppWidgetProviderInfo_widgetCategory, AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN);
      info.widgetFeatures = sa.getInt(com.android.internal.R.styleable.AppWidgetProviderInfo_widgetFeatures, 0);
      info.descriptionRes = sa.getResourceId(com.android.internal.R.styleable.AppWidgetProviderInfo_description, 0);
      sa.recycle();
      return info;
    } catch (IOException | XmlPullParserException | RuntimeException e) {
      Log.w(TAG, "XML parsing failed for AppWidget provider " + component, e);
      return null;
    }
  }

  // ---------------------------------------------------------------- broadcasts to providers

  private static void send(Provider p, Intent intent) {
    intent.setComponent(p.component);
    ctx().sendBroadcast(intent);
  }
  private static int[] ids(List<Widget> widgets) {
    int[] out = new int[widgets.size()];
    for (int i = 0; i < out.length; i++) out[i] = widgets.get(i).id;
    return out;
  }
  private void sendUpdate(Provider p, int[] ids) {
    if (ids.length == 0) return;
    send(p, new Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE).putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids));
  }
  /** the provider's periodic updates (at least every 30 minutes), while it has widgets and the app runs */
  private void schedulePeriodic(Provider p) {
    if (p.periodic != null || p.info.updatePeriodMillis <= 0) return;
    long period = Math.max(MIN_UPDATE_PERIOD, p.info.updatePeriodMillis);
    p.periodic = new Runnable() {
      @Override public void run() {
        synchronized (AppWidgetService.this) {
          if (p.periodic != this || p.widgets.isEmpty()) return;
          sendUpdate(p, ids(p.widgets));
        }
        main().postDelayed(this, period);
      }
    };
    main().postDelayed(p.periodic, period);
  }
  private void cancelPeriodic(Provider p) {
    if (p.periodic != null) main().removeCallbacks(p.periodic);
    p.periodic = null;
  }

  // ---------------------------------------------------------------- hosts and widgets

  private Host host(String pkg, int hostId, boolean create) {
    for (Host h : mHosts) if (h.pkg.equals(pkg) && h.hostId == hostId) return h;
    if (!create) return null;
    Host h = new Host(pkg, hostId);
    mHosts.add(h);
    return h;
  }
  private static void checkPackage(String pkg) {
    if (pkg == null || !pkg.equals(self())) throw new SecurityException("Package " + pkg + " does not belong to " + android.os.Process.myUid());
  }
  /** the widget the caller may touch: as its host or its provider (null: none such) */
  private Widget widget(int id, String pkg) {
    Widget w = mWidgets.get(id);
    if (w == null) return null;
    if (w.host.pkg.equals(pkg) || (w.provider != null && w.provider.component.getPackageName().equals(pkg))) return w;
    return null;
  }
  private void notifyHost(Widget w, RemoteViews views) {
    IAppWidgetHost cb = w.host.callbacks;
    if (cb == null) return;
    try { cb.updateAppWidget(w.id, views == null ? null : new RemoteViews(views)); } catch (RemoteException | RuntimeException e) { Log.w(TAG, "host", e); }
  }
  private void deleteWidget(Widget w) {
    w.host.widgets.remove(w);
    mWidgets.remove(w.id);
    Provider p = w.provider;
    if (p != null) {
      p.widgets.remove(w);
      send(p, new Intent(AppWidgetManager.ACTION_APPWIDGET_DELETED).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, w.id));
      if (p.widgets.isEmpty()) {
        cancelPeriodic(p);
        send(p, new Intent(AppWidgetManager.ACTION_APPWIDGET_DISABLED));
      }
    }
  }

  @Override public synchronized ParceledListSlice startListening(IAppWidgetHost host, String callingPackage, int hostId, int[] appWidgetIds) {
    ensureLoaded();
    checkPackage(callingPackage);
    Host h = host(callingPackage, hostId, true);
    h.callbacks = host;
    ArrayList<PendingHostUpdate> updates = new ArrayList<>();
    for (int id : appWidgetIds) {
      Widget w = mWidgets.get(id);
      if (w == null || w.host != h) {
        updates.add(PendingHostUpdate.appWidgetRemoved(id));
      } else if (w.views != null) {
        updates.add(PendingHostUpdate.updateAppWidget(id, new RemoteViews(w.views)));
      }
    }
    return new ParceledListSlice<>(updates);
  }
  @Override public synchronized void stopListening(String callingPackage, int hostId) {
    ensureLoaded();
    checkPackage(callingPackage);
    Host h = host(callingPackage, hostId, false);
    if (h != null) h.callbacks = null;
  }
  @Override public synchronized int allocateAppWidgetId(String callingPackage, int hostId) {
    ensureLoaded();
    checkPackage(callingPackage);
    Host h = host(callingPackage, hostId, true);
    Widget w = new Widget(mNextWidgetId++, h);
    h.widgets.add(w);
    mWidgets.put(w.id, w);
    save();
    return w.id;
  }
  @Override public synchronized void deleteAppWidgetId(String callingPackage, int appWidgetId) {
    ensureLoaded();
    checkPackage(callingPackage);
    Widget w = widget(appWidgetId, callingPackage);
    if (w == null) return;
    deleteWidget(w);
    save();
  }
  @Override public synchronized void deleteHost(String packageName, int hostId) {
    ensureLoaded();
    checkPackage(packageName);
    Host h = host(packageName, hostId, false);
    if (h == null) return;
    for (Widget w : new ArrayList<>(h.widgets)) deleteWidget(w);
    mHosts.remove(h);
    save();
  }
  @Override public synchronized void deleteAllHosts() {
    ensureLoaded();
    for (Host h : new ArrayList<>(mHosts)) {
      if (!h.pkg.equals(self())) continue;
      for (Widget w : new ArrayList<>(h.widgets)) deleteWidget(w);
      mHosts.remove(h);
    }
    save();
  }
  @Override public synchronized RemoteViews getAppWidgetViews(String callingPackage, int appWidgetId) {
    ensureLoaded();
    checkPackage(callingPackage);
    Widget w = widget(appWidgetId, callingPackage);
    return w == null || w.views == null ? null : new RemoteViews(w.views);
  }
  @Override public synchronized int[] getAppWidgetIdsForHost(String callingPackage, int hostId) {
    ensureLoaded();
    checkPackage(callingPackage);
    Host h = host(callingPackage, hostId, false);
    return h == null ? new int[0] : ids(h.widgets);
  }
  @Override public void setAppWidgetHidden(String callingPackage, int hostId) { checkPackage(callingPackage); }
  @Override public synchronized IntentSender createAppWidgetConfigIntentSender(String callingPackage, int appWidgetId, int intentFlags) {
    ensureLoaded();
    checkPackage(callingPackage);
    Widget w = widget(appWidgetId, callingPackage);
    if (w == null) throw new IllegalArgumentException("Bad widget id " + appWidgetId);
    if (w.provider == null) throw new IllegalArgumentException("Widget not bound " + appWidgetId);
    if (w.provider.info.configure == null) throw new IllegalArgumentException("No configure activity for widget " + appWidgetId);
    Intent intent = new Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        .setComponent(w.provider.info.configure).addFlags(intentFlags & ~(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION));
    return PendingIntent.getActivity(ctx(), 0, intent, PendingIntent.FLAG_ONE_SHOT | PendingIntent.FLAG_CANCEL_CURRENT | PendingIntent.FLAG_IMMUTABLE)
        .getIntentSender();
  }

  // ---------------------------------------------------------------- the providers' calls

  private void update(int[] appWidgetIds, RemoteViews views, boolean partial, String callingPackage) {
    for (int id : appWidgetIds) {
      Widget w = widget(id, callingPackage);
      if (w == null || w.provider == null) continue;
      if (partial) {
        if (w.views == null) continue;   // (a partial update without views to update is dropped)
        w.views.mergeRemoteViews(views);
      } else {
        w.views = views == null ? null : new RemoteViews(views);
      }
      notifyHost(w, w.views);
    }
  }
  @Override public synchronized void updateAppWidgetIds(String callingPackage, int[] appWidgetIds, RemoteViews views) {
    ensureLoaded();
    checkPackage(callingPackage);
    update(appWidgetIds, views, false, callingPackage);
  }
  @Override public synchronized void partiallyUpdateAppWidgetIds(String callingPackage, int[] appWidgetIds, RemoteViews views) {
    ensureLoaded();
    checkPackage(callingPackage);
    update(appWidgetIds, views, true, callingPackage);
  }
  @Override public synchronized void updateAppWidgetProvider(ComponentName provider, RemoteViews views) {
    ensureLoaded();
    checkPackage(provider.getPackageName());
    Provider p = mProviders.get(provider);
    if (p == null) {
      Log.w(TAG, "Updating for a provider that is not installed: " + provider);
      return;
    }
    update(ids(p.widgets), views, false, provider.getPackageName());
  }
  @Override public synchronized void updateAppWidgetProviderInfo(ComponentName provider, String metadataKey) {
    ensureLoaded();
    checkPackage(provider.getPackageName());
    Provider p = mProviders.get(provider);
    if (p == null) throw new IllegalArgumentException(provider + " is not a valid AppWidget provider");
    String key = metadataKey == null ? AppWidgetManager.META_DATA_APPWIDGET_PROVIDER : metadataKey;
    Bundle md = p.info.providerInfo.metaData;
    if (md == null || md.getInt(key) == 0) throw new IllegalArgumentException("Invalid metadata key " + key);
    AppWidgetProviderInfo info = parse(p.info.providerInfo, provider, key);
    if (info == null) throw new IllegalArgumentException("Unable to parse " + key + " meta-data to a valid AppWidget provider");
    info.isExtendedFromAppWidgetProvider = p.info.isExtendedFromAppWidgetProvider;
    info.generatedPreviewCategories = p.info.generatedPreviewCategories;
    p.info = info;
    for (Widget w : p.widgets) {
      IAppWidgetHost cb = w.host.callbacks;
      if (cb == null) continue;
      try { cb.providerChanged(w.id, info.clone()); } catch (RemoteException | RuntimeException e) { Log.w(TAG, "host", e); }
    }
  }
  @Override public synchronized void notifyAppWidgetViewDataChanged(String packageName, int[] appWidgetIds, int viewId) {
    ensureLoaded();
    checkPackage(packageName);
    for (int id : appWidgetIds) {
      Widget w = widget(id, packageName);
      if (w == null || w.host.callbacks == null) continue;
      try { w.host.callbacks.viewDataChanged(id, viewId); } catch (RemoteException | RuntimeException e) { Log.w(TAG, "host", e); }
    }
  }
  @Override public synchronized ParceledListSlice getInstalledProvidersForProfile(int categoryFilter, int profileId, String packageName) {
    ensureLoaded();
    ArrayList<AppWidgetProviderInfo> out = new ArrayList<>();
    for (Provider p : mProviders.values()) {
      if ((p.info.widgetCategory & categoryFilter) == 0) continue;
      if (packageName != null && !packageName.equals(p.component.getPackageName())) continue;
      out.add(p.info.clone());
    }
    return new ParceledListSlice<>(out);
  }
  @Override public synchronized AppWidgetProviderInfo getAppWidgetInfo(String callingPackage, int appWidgetId) {
    ensureLoaded();
    checkPackage(callingPackage);
    Widget w = widget(appWidgetId, callingPackage);
    return w == null || w.provider == null ? null : w.provider.info.clone();
  }
  @Override public synchronized void updateAppWidgetOptions(String callingPackage, int appWidgetId, Bundle extras) {
    ensureLoaded();
    checkPackage(callingPackage);
    Widget w = widget(appWidgetId, callingPackage);
    if (w == null) return;
    w.options.putAll(extras);
    save();
    if (w.provider != null) {
      send(w.provider, new Intent(AppWidgetManager.ACTION_APPWIDGET_OPTIONS_CHANGED).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, w.id)
          .putExtra(AppWidgetManager.EXTRA_APPWIDGET_OPTIONS, new Bundle(w.options)));
    }
  }
  @Override public synchronized Bundle getAppWidgetOptions(String callingPackage, int appWidgetId) {
    ensureLoaded();
    checkPackage(callingPackage);
    Widget w = widget(appWidgetId, callingPackage);
    return w == null ? Bundle.EMPTY : new Bundle(w.options);
  }

  // ---------------------------------------------------------------- binding

  @Override public synchronized boolean hasBindAppWidgetPermission(String packageName, int userId) {
    ensureLoaded();
    return mBindGranted.contains(packageName);
  }
  @Override public synchronized void setBindAppWidgetPermission(String packageName, int userId, boolean permission) {
    ensureLoaded();
    if (permission ? mBindGranted.add(packageName) : mBindGranted.remove(packageName)) save();
  }
  /** whether the caller may bind widgets: the user allowed it, or the shell's identity (BIND_APPWIDGET) */
  private boolean mayBind(String pkg) {
    return mBindGranted.contains(pkg) || android.app.UiAutomation.a2w$adopted(android.Manifest.permission.BIND_APPWIDGET);
  }
  @Override public synchronized boolean bindAppWidgetId(String callingPackage, int appWidgetId, int providerProfileId, ComponentName providerComponent,
      Bundle options) {
    ensureLoaded();
    checkPackage(callingPackage);
    if (!mayBind(callingPackage)) return false;
    return bindLocked(callingPackage, appWidgetId, providerComponent, options);
  }
  private boolean bindLocked(String callingPackage, int appWidgetId, ComponentName providerComponent, Bundle options) {
    Widget w = mWidgets.get(appWidgetId);
    if (w == null || !w.host.pkg.equals(callingPackage)) {
      Log.e(TAG, "Bad widget id " + appWidgetId);
      return false;
    }
    if (w.provider != null) {
      Log.e(TAG, "Widget id " + appWidgetId + " already bound to: " + w.provider.component);
      return false;
    }
    Provider p = mProviders.get(providerComponent);
    if (p == null) {
      Log.e(TAG, "No widget provider " + providerComponent + " for profile 0");
      return false;
    }
    w.provider = p;
    w.options = options != null ? new Bundle(options) : new Bundle();
    if (!w.options.containsKey(AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY)) {
      w.options.putInt(AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY, AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN);
    }
    p.widgets.add(w);
    save();
    if (p.widgets.size() == 1) send(p, new Intent(AppWidgetManager.ACTION_APPWIDGET_ENABLED));
    sendUpdate(p, new int[] {appWidgetId});
    schedulePeriodic(p);
    return true;
  }
  /** Settings' dialog binds for the user (the system holds BIND_APPWIDGET) */
  synchronized boolean bindForUser(String callingPackage, int appWidgetId, ComponentName providerComponent, Bundle options) {
    ensureLoaded();
    return bindLocked(callingPackage, appWidgetId, providerComponent, options);
  }
  synchronized AppWidgetProviderInfo provider(ComponentName c) {
    ensureLoaded();
    Provider p = mProviders.get(c);
    return p == null ? null : p.info;
  }
  @Override public void notifyProviderInheritance(ComponentName[] componentNames) { }
  @Override public synchronized int[] getAppWidgetIds(ComponentName providerComponent) {
    ensureLoaded();
    Provider p = mProviders.get(providerComponent);
    if (p == null || !providerComponent.getPackageName().equals(self())) return new int[0];
    return ids(p.widgets);
  }
  @Override public boolean isBoundWidgetPackage(String packageName, int userId) {
    throw new SecurityException("Only the system process can call this");
  }
  /** no launcher here pins widgets */
  @Override public boolean requestPinAppWidget(String packageName, ComponentName providerComponent, Bundle extras, IntentSender resultIntent) { return false; }
  @Override public boolean isRequestPinAppWidgetSupported() { return false; }
  @Override public void noteAppWidgetTapped(String callingPackage, int appWidgetId) { }

  // ---------------------------------------------------------------- generated previews

  @Override public synchronized boolean setWidgetPreview(ComponentName providerComponent, int widgetCategories, RemoteViews preview) {
    ensureLoaded();
    checkPackage(providerComponent.getPackageName());
    Provider p = mProviders.get(providerComponent);
    if (p == null) throw new IllegalArgumentException("No provider " + providerComponent);
    for (int bit = 1; bit != 0 && bit <= widgetCategories; bit <<= 1) {
      if ((widgetCategories & bit) != 0) p.previews.put(bit, new RemoteViews(preview));
    }
    p.info.generatedPreviewCategories |= widgetCategories;
    providersChanged();
    return true;
  }
  @Override public synchronized RemoteViews getWidgetPreview(String callingPackage, ComponentName providerComponent, int profileId, int widgetCategory) {
    ensureLoaded();
    checkPackage(callingPackage);
    Provider p = mProviders.get(providerComponent);
    if (p == null) return null;
    for (int bit = 1; bit != 0 && bit <= widgetCategory; bit <<= 1) {
      if ((widgetCategory & bit) != 0 && p.previews.containsKey(bit)) return new RemoteViews(p.previews.get(bit));
    }
    return null;
  }
  @Override public synchronized void removeWidgetPreview(ComponentName providerComponent, int widgetCategories) {
    ensureLoaded();
    checkPackage(providerComponent.getPackageName());
    Provider p = mProviders.get(providerComponent);
    if (p == null) return;
    for (int bit = 1; bit != 0 && bit <= widgetCategories; bit <<= 1) if ((widgetCategories & bit) != 0) p.previews.remove(bit);
    p.info.generatedPreviewCategories &= ~widgetCategories;
    providersChanged();
  }
  private void providersChanged() {
    for (Host h : mHosts) {
      if (h.callbacks == null) continue;
      try { h.callbacks.providersChanged(); } catch (RemoteException | RuntimeException e) { Log.w(TAG, "host", e); }
    }
  }

  // ---------------------------------------------------------------- persistence

  private static File file() {
    return new File(new File(android.os.Environment.getDataDirectory(), "system_ce/0"), "appwidgets");
  }
  private void load() {
    File f = file();
    if (!f.exists()) return;
    Parcel p = Parcel.obtain();
    try (FileInputStream in = new FileInputStream(f)) {
      byte[] b = in.readAllBytes();
      p.unmarshall(b, 0, b.length);
      p.setDataPosition(0);
      if (p.readInt() != 1) return;
      mNextWidgetId = p.readInt();
      int grants = p.readInt();
      for (int i = 0; i < grants; i++) mBindGranted.add(p.readString());
      int hosts = p.readInt();
      for (int i = 0; i < hosts; i++) {
        Host h = host(p.readString(), p.readInt(), true);
        int widgets = p.readInt();
        for (int j = 0; j < widgets; j++) {
          Widget w = new Widget(p.readInt(), h);
          String provider = p.readString();
          Bundle options = p.readBundle(getClass().getClassLoader());
          w.options = options != null ? options : new Bundle();
          Provider pr = provider == null ? null : mProviders.get(ComponentName.unflattenFromString(provider));
          w.provider = pr;
          if (pr != null) pr.widgets.add(w);
          h.widgets.add(w);
          mWidgets.put(w.id, w);
        }
      }
      for (Provider pr : mProviders.values()) if (!pr.widgets.isEmpty()) schedulePeriodic(pr);
    } catch (IOException | RuntimeException e) {
      Log.w(TAG, "Unable to read the app widgets", e);
    } finally {
      p.recycle();
    }
  }
  private void save() {
    Parcel p = Parcel.obtain();
    try {
      p.writeInt(1);
      p.writeInt(mNextWidgetId);
      p.writeInt(mBindGranted.size());
      for (String s : mBindGranted) p.writeString(s);
      p.writeInt(mHosts.size());
      for (Host h : mHosts) {
        p.writeString(h.pkg);
        p.writeInt(h.hostId);
        p.writeInt(h.widgets.size());
        for (Widget w : h.widgets) {
          p.writeInt(w.id);
          p.writeString(w.provider == null ? null : w.provider.component.flattenToString());
          p.writeBundle(w.options);
        }
      }
      File f = file();
      File dir = f.getParentFile();
      if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("can't create " + dir);
      try (FileOutputStream out = new FileOutputStream(f)) { out.write(p.marshall()); }
    } catch (IOException | RuntimeException e) {
      Log.w(TAG, "Unable to write the app widgets", e);
    } finally {
      p.recycle();
    }
  }

  // ---------------------------------------------------------------- Settings' dialog for ACTION_APPWIDGET_BIND

  public static boolean isRequest(Intent intent) { return AppWidgetManager.ACTION_APPWIDGET_BIND.equals(intent.getAction()); }

  /** "Create widget and allow access?", with "always allow" (the bind grant); the result carries the widget id */
  public static void request(final Activity from, Intent intent, final int requestCode) {
    final Context c = from != null ? from : ctx();
    final int id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
    final ComponentName provider = intent.getParcelableExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER);
    final Bundle options = intent.getBundleExtra(AppWidgetManager.EXTRA_APPWIDGET_OPTIONS);
    final String pkg = self();
    final boolean[] answered = {false};
    final java.util.function.IntConsumer result = code -> {
      if (from != null && requestCode >= 0) {
        Intent data = new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        main().post(() -> android.app.ActivityHooks.result(from, requestCode, code, data));
      }
    };
    AppWidgetProviderInfo info = provider == null ? null : get().provider(provider);
    if (id == AppWidgetManager.INVALID_APPWIDGET_ID || info == null) {
      Log.e(TAG, "Bad widget bind request: id " + id + ", provider " + provider);
      result.accept(Activity.RESULT_CANCELED);
      return;
    }
    if (get().hasBindAppWidgetPermission(pkg, 0)) {   // always allowed: bound without asking
      result.accept(get().bindForUser(pkg, id, provider, options) ? Activity.RESULT_OK : Activity.RESULT_CANCELED);
      return;
    }
    Context dialogContext = new android.view.ContextThemeWrapper(c.getApplicationContext(), Values.frameworkId("style/Theme.Material.Light.Dialog.Alert"));
    PackageManager pm = c.getPackageManager();
    CharSequence app = pm.getApplicationLabel(c.getApplicationInfo());
    android.widget.LinearLayout box = new android.widget.LinearLayout(dialogContext);
    box.setOrientation(android.widget.LinearLayout.VERTICAL);
    int pad = Math.round(24 * dialogContext.getResources().getDisplayMetrics().density);
    box.setPadding(pad, pad / 2, pad, 0);
    android.widget.TextView message = new android.widget.TextView(dialogContext);
    message.setText("After you create the widget, the application can access everything displayed.\n\nApplication: " + app + "\nWidget: "
        + info.loadLabel(pm) + "\n");
    final android.widget.CheckBox always = new android.widget.CheckBox(dialogContext);
    always.setText("Always allow " + app + " to create widgets and access their data");
    box.addView(message);
    box.addView(always);
    new android.app.AlertDialog.Builder(dialogContext)
        .setTitle("Create widget and allow access?")
        .setView(box)
        .setPositiveButton("Create", (d, w) -> {
          if (answered[0]) return;
          answered[0] = true;
          if (always.isChecked()) get().setBindAppWidgetPermission(pkg, 0, true);
          result.accept(get().bindForUser(pkg, id, provider, options) ? Activity.RESULT_OK : Activity.RESULT_CANCELED);
        })
        .setNegativeButton(android.R.string.cancel, (d, w) -> { if (!answered[0]) { answered[0] = true; result.accept(Activity.RESULT_CANCELED); } })
        .setOnCancelListener(d -> { if (!answered[0]) { answered[0] = true; result.accept(Activity.RESULT_CANCELED); } })
        .show();
  }
}
