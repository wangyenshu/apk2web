package a2w;

import android.app.Activity;
import android.app.Application;
import android.content.*;
import android.os.Bundle;
import android.os.Handler;
import android.util.Log;
import java.util.ArrayList;
import java.util.HashMap;

/** Activity stack and lifecycle (what ActivityManagerService + ActivityThread do on a device). */
public final class ActivityThread {
  private ActivityThread() {}
  static final String TAG = "ActivityManager";
  static Application app;
  static ContextImpl base;
  static final ArrayList<Activity> stack = new ArrayList<>();
  static boolean pageHidden;
  static Handler h() { return ViewRoot.mainHandler(); }

  public static Application application() { return app; }
  public static Context baseContext() { return base; }

  public static void main() {
    base = new ContextImpl();
    // handleBindApplication: the app's network security config (the AndroidNSSP provider, the cleartext policy)
    try {
      android.security.net.config.NetworkSecurityConfigProvider.install(base);
    } catch (Throwable t) {
      android.util.Log.w("ActivityThread", "Unable to install the network security config", t);
    }
    // handleBindApplication: zip entry names with ".." or a leading "/" refused for apps targeting Android 14 and up
    // (SafeZipPathValidatorCallback.VALIDATE_ZIP_PATH_FOR_PATH_TRAVERSAL)
    if (base.getApplicationInfo().targetSdkVersion >= 34) {
      dalvik.system.ZipPathValidator.setCallback(new com.android.internal.os.SafeZipPathValidatorCallback());
    }
    String appName = Res.application();
    // LoadedApk.makeApplication: the manifest's class, else android.app.Application, through the AppComponentFactory
    app = Components.application(appName == null || appName.isEmpty() ? "android.app.Application" : appName);
    if (app == null) app = new Application();
    app.attach(base);
    base.app = app;
    Processes.started(base);   // the previous load's exit, this start
    installProviders();
    try { app.onCreate(); } catch (Throwable t) { Host.uncaught(t); }
    Processes.applicationCreated();
    A11yServices.sync();   // the accessibility services the user turned on (bound by the system on a device)
    Imes.sync();   // the app's input method the user picked (bound by the system on a device)
    Voice.sync();   // the app's digital assistant the user picked (bound by the system on a device)
    NotificationListeners.sync();   // the app's notification listeners the user gave access (bound by the system on a device)
    Intent launch = base.getPackageManager().getLaunchIntentForPackage(base.getPackageName());
    if (launch != null) {
      launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
      startActivity(null, launch, -1, false, null);
    } else if (!Wallpapers.startWithoutLauncher()) {
      // (a live wallpaper app shows its wallpaper's preview, as the picker would)
      android.util.Log.w("ActivityThread", "The app has no launcher activity");
    }
    Wallpapers.started();
  }

  /** the manifest's content providers, created before Application.onCreate as on a device */
  static void installProviders() {
    SettingsProvider.install(app);   // the device's settings (content://settings) and default sounds
    MediaProvider.install(app);   // the device's media store (content://media)
    DownloadProvider.install(app);   // the download manager's provider (content://downloads)
    String joined = Res.componentsJoined(Intents.PROVIDERS);
    if (joined == null || joined.isEmpty()) return;
    String[] kv = Res.split(joined);
    for (int i = 0; i + 1 < kv.length; i += 2) {
      String cls = kv[i], auth = kv[i + 1];
      Object o = Components.provider(cls);
      if (!(o instanceof ContentProvider)) continue;
      // the manifest's provider: permissions, exported, grantUriPermissions and the rest (as installProvider gets it)
      android.content.pm.ProviderInfo info;
      try {
        info = app.getPackageManager().getProviderInfo(new android.content.ComponentName(Res.pkg(), cls), 0);
      } catch (Exception e) {
        info = new android.content.pm.ProviderInfo();
        info.name = cls; info.packageName = Res.pkg();
        info.applicationInfo = android.content.pm.ApplicationInfo.app();
      }
      info.authority = auth;
      ContentProvider p = (ContentProvider) o;
      ContentResolver.installProvider(p);
      try { p.attachInfo(app, info); } catch (Throwable t) { Host.uncaught(t); }
    }
  }

  /** the activity's options menu changed: the page's menu button follows whether the top activity has one */
  public static void menuChanged(Activity a) {
    if (a != top() || !a.mResumed) return;
    h().post(() -> { if (a == top() && a.mResumed) Host.menuButton(a.hasOptionsMenu()); });
  }

  public static boolean isRoot(Activity a) { return !stack.isEmpty() && stack.get(0) == a; }
  /** the activity in front (Instrumentation's key events go there) */
  public static Activity front() { return top(); }
  public static Activity top() { return stack.isEmpty() ? null : stack.get(stack.size() - 1); }
  public static android.content.ComponentName topComponent() { Activity a = top(); return a == null ? null : a.getComponentName(); }
  public static int stackSize() { return stack.size(); }
  /** the page's activities as the one task's info (ActivityManager) */
  public static void fillTask(android.app.TaskInfo t) {
    t.taskId = android.app.ActivityManager.TASK_ID;
    t.userId = 0;
    t.displayId = android.view.Display.DEFAULT_DISPLAY;
    t.isRunning = !stack.isEmpty();
    Activity base = stack.isEmpty() ? null : stack.get(0), topA = top();
    t.baseIntent = base != null ? base.getIntent() : null;
    t.baseActivity = base != null ? base.getComponentName() : null;
    t.realActivity = t.baseActivity;
    t.topActivity = topA != null ? topA.getComponentName() : null;
    t.numActivities = stack.size();
    t.lastActiveTime = android.os.SystemClock.elapsedRealtime();
    t.isVisible = Power.visible() && !stack.isEmpty();
    t.isVisibleRequested = t.isVisible;
    t.isFocused = t.isVisible;
    t.isSleeping = !Power.visible();
    t.resizeMode = 2;   // RESIZE_MODE_RESIZEABLE
    // as Task.updateTaskDescription: from the top activity down, each fills what those above it left unset
    android.app.ActivityManager.TaskDescription td = new android.app.ActivityManager.TaskDescription();
    for (int i = stack.size() - 1; i >= 0; i--) {
      android.app.ActivityManager.TaskDescription d = android.app.ActivityHooks.taskDescription(stack.get(i));
      if (d == null) continue;
      if (td.getLabel() == null) td.setLabel(d.getLabel());
      if (td.getRawIcon() == null) td.setIcon(d.getRawIcon());
      if (td.getIconFilename() == null) td.setIconFilename(d.getIconFilename());
      if (td.getPrimaryColor() == 0) td.setPrimaryColor(d.getPrimaryColor());
      if (td.getBackgroundColor() == 0) td.setBackgroundColor(d.getBackgroundColor());
      if (td.getStatusBarColor() == 0) td.setStatusBarColor(d.getStatusBarColor());
      if (td.getNavigationBarColor() == 0) td.setNavigationBarColor(d.getNavigationBarColor());
    }
    if (td.getLabel() == null && base != null) {
      CharSequence l = base.getTitle();
      if (l != null) td.setLabel(l.toString());
    }
    t.taskDescription = td;
  }
  /** the services that run, as ActivityManager.getRunningServices lists them */
  public static java.util.List<android.app.ActivityManager.RunningServiceInfo> runningServices() {
    java.util.ArrayList<android.app.ActivityManager.RunningServiceInfo> out = new java.util.ArrayList<>();
    for (Running r : services.values()) {
      android.app.ActivityManager.RunningServiceInfo i = new android.app.ActivityManager.RunningServiceInfo();
      i.service = new ComponentName(base.getPackageName(), r.cls);
      i.pid = android.os.Process.myPid();
      i.uid = android.os.Process.myUid();
      i.process = base.getPackageName();
      i.started = r.started;
      i.foreground = android.app.ActivityHooks.isForeground(r.service);
      i.clientCount = r.conns.size();
      i.activeSince = r.activeSince;
      i.lastActivityTime = r.lastActivity;
      i.flags = (r.started ? android.app.ActivityManager.RunningServiceInfo.FLAG_STARTED : 0)
          | (i.foreground ? android.app.ActivityManager.RunningServiceInfo.FLAG_FOREGROUND : 0);
      out.add(i);
    }
    return out;
  }
  public static boolean hasRunningServices() { return !services.isEmpty(); }
  /** whether a service runs in the foreground as the type (ActivityManagerInternal.hasRunningForegroundService) */
  public static boolean hasForegroundService(int type) {
    for (Running r : services.values()) if (r.service != null && (r.service.getForegroundServiceType() & type) != 0) return true;
    return false;
  }
  static int sLastTrimLevel;
  public static int lastTrimLevel() { return sLastTrimLevel; }
  /**
   * A change of the app's configuration (its locales, its night mode), as ActivityThread.handleConfigurationChanged
   * and the relaunch of activities do: the resources take it; the application, services and providers hear of it;
   * an activity whose manifest android:configChanges covers every change gets onConfigurationChanged (and its views),
   * the others are recreated.
   */
  public static void configurationChanged(android.content.res.Configuration newConfig) {
    android.content.res.Configuration cur = ContextImpl.RESOURCES.getConfiguration();
    int diff = cur.diff(newConfig);
    if (diff == 0) return;
    cur.setTo(newConfig);
    ArrayList<ComponentCallbacks> cbs = new ArrayList<>();
    if (app != null) cbs.add(app);
    for (Running r : services.values()) cbs.add(r.service);
    for (ContentProvider p : ContentResolver.installedProviders()) cbs.add(p);
    for (ComponentCallbacks cb : cbs) {
      try { cb.onConfigurationChanged(new android.content.res.Configuration(newConfig)); } catch (Throwable t) { Host.uncaught(t); }
    }
    if ((diff & (android.content.pm.ActivityInfo.CONFIG_SCREEN_SIZE | android.content.pm.ActivityInfo.CONFIG_ORIENTATION
        | android.content.pm.ActivityInfo.CONFIG_DENSITY)) != 0) android.hardware.display.DisplayManager.a2w$displayChanged(android.view.Display.DEFAULT_DISPLAY);
    // stopped activities take it when they come back (ActivityRecord.ensureActivityConfiguration skips invisible ones)
    for (Activity a : new ArrayList<>(stack)) if (!a.isFinishing() && !a.mDestroyed && !a.mStopped) applyConfiguration(a);
  }
  /** the configuration each activity was last given */
  static final HashMap<Activity, android.content.res.Configuration> appliedConfigs = new HashMap<>();
  static void configured(Activity a) { appliedConfigs.put(a, new android.content.res.Configuration(ContextImpl.RESOURCES.getConfiguration())); }
  /** an activity behind the current configuration: onConfigurationChanged when it handles every change, else recreated */
  static void applyConfiguration(Activity a) {
    android.content.res.Configuration had = appliedConfigs.get(a), cur = ContextImpl.RESOURCES.getConfiguration();
    int diff = had == null ? 0 : had.diff(cur);
    if (diff == 0) return;
    configured(a);
    int handled = 0;
    try { handled = base.getPackageManager().getActivityInfo(a.getComponentName(), 0).configChanges; } catch (Exception e) { }
    if ((diff & ~handled) == 0) {
      android.content.res.Configuration c = new android.content.res.Configuration(cur);
      try {
        a.onConfigurationChanged(c);
        if (a.getWindow() != null && a.getWindow().peekDecorView() != null) a.getWindow().peekDecorView().dispatchConfigurationChanged(c);
      } catch (Throwable t) { Host.uncaught(t); }
    } else {
      recreate(a);
    }
  }
  /** ActivityThread.handleTrimMemory: the activities, services, providers and the application (and its callbacks) */
  static void trimMemory(int level) {
    sLastTrimLevel = level;
    ArrayList<android.content.ComponentCallbacks2> cbs = new ArrayList<>();
    for (Activity a : stack) cbs.add(a);
    for (Running r : services.values()) cbs.add(r.service);
    for (ContentProvider p : ContentResolver.installedProviders()) cbs.add(p);
    if (app != null) cbs.add(app);
    for (android.content.ComponentCallbacks2 cb : cbs) {
      try { cb.onTrimMemory(level); } catch (Throwable t) { Host.uncaught(t); }
    }
  }
  static int sLockTaskMode;
  public static int lockTaskMode() { return sLockTaskMode; }
  /** Activity.startLockTask and stopLockTask: the app pins its task (the page has nothing else to switch to) */
  public static void setLockTaskMode(int mode) { sLockTaskMode = mode; }
  static String debugStack() {
    StringBuilder b = new StringBuilder();
    for (Activity a : stack) b.append(a.getClass().getSimpleName()).append(a.isFinishing() ? "(finishing)" : "").append(a.mResumed ? "(resumed)" : "").append(a.mStopped ? "(stopped)" : "").append(' ');
    return b.append(" pending=").append(pendingLaunches).toString();
  }
  /** launches posted but not yet performed (a finishing activity then does not resume the one below) */
  static int pendingLaunches;

  // ---------------------------------------------------------------- starting
  public static void startActivity(Activity from, Intent intent, int requestCode) { startActivity(from, intent, requestCode, true, null); }
  /** a start with ActivityOptions (in their Bundle form) */
  public static void startActivity(Activity from, Intent intent, int requestCode, Bundle options) {
    startActivity(from, intent, requestCode, true, android.app.ActivityOptions.fromBundle(options));
  }
  /** byApp: the app starts the activity (false: the page, as a launcher would, starts the launch activity) */
  static void startActivity(Activity from, Intent intent, int requestCode, boolean byApp, android.app.ActivityOptions options) {
    // Instrumentation.execStartActivity: the activity monitors see the start first; a blocking one answers it
    if (byApp) {
      boolean[] blocked = {false};
      android.app.Instrumentation.ActivityResult ar = android.app.Instrumentation.checkStart(from != null ? from : base, intent,
          options == null ? null : options.toBundle(), requestCode, blocked);
      if (blocked[0]) {
        if (ar != null && from != null) {
          h().post(() -> { try { android.app.ActivityHooks.result(from, requestCode, ar.getResultCode(), ar.getResultData()); } catch (Throwable t) { Host.uncaught(t); } });
        }
        return;
      }
    }
    ComponentName c = intent.getComponent();
    if (a2w.gms.Gms.targets(intent)) { a2w.gms.Gms.startActivity(from, intent, requestCode); return; }   // Google Play services' and the Play Store's
    if (Accounts.isChooser(intent)) { Accounts.chooseTypeAndAccount(from, intent, requestCode); return; }   // the platform's account chooser
    if (MediaProvider.isRequest(intent)) { MediaProvider.request(from, intent, requestCode); return; }   // MediaStore's write/trash/delete prompts
    if (MediaProjectionService.isRequest(intent)) { MediaProjectionService.request(from, intent, requestCode); return; }   // the screen capture consent
    if (VpnManagerService.isRequest(intent)) { VpnManagerService.request(from, intent, requestCode); return; }   // the VPN consent
    if (A11yServices.isRequest(intent)) { A11yServices.request(from, intent, requestCode); return; }   // Settings' accessibility screen
    if (NotificationListeners.isRequest(intent)) { NotificationListeners.request(from, intent, requestCode); return; }   // Settings' notification access
    if (AppWidgetService.isRequest(intent)) { AppWidgetService.request(from, intent, requestCode); return; }   // the widget bind dialog
    if (RingtonePicker.isRequest(intent) && Intents.resolveOne(Intents.ACTIVITIES, intent) == null) { RingtonePicker.request(from, intent, requestCode); return; }   // the sound picker
    if (CompanionService.isRequest(intent)) { CompanionService.request(from, intent, requestCode); return; }   // CompanionDeviceManager's association and permission sync dialogs
    if (SliceService.isRequest(intent)) { SliceService.request(from, intent, requestCode); return; }   // SystemUI's slice permission prompt
    if (ControlsService.isPanelRequest(intent)) { ControlsService.showPanel(from, intent); return; }   // SystemUI's device controls
    if (Dreams.isRequest(intent)) { Dreams.request(from, intent, requestCode); return; }   // Settings' screen saver screen
    if (Wallpapers.isRequest(intent)) { Wallpapers.request(from, intent, requestCode); return; }   // the live wallpaper picker
    if (Imes.isRequest(intent)) { Imes.request(from, intent, requestCode); return; }   // Settings' input method screens
    if (Autofills.isRequest(intent)) { Autofills.request(from, intent, requestCode); return; }   // Settings' autofill service request
    if (Voice.isRequest(intent)) { Voice.request(from, intent, requestCode); return; }   // Settings' assistant screen
    if (Roles.isRequest(intent)) { Roles.request(from, intent, requestCode); return; }   // the role request dialog
    if (AuthService.isConfirmRequest(intent)) { AuthService.confirmCredential(from, intent, requestCode); return; }   // Settings' credential confirmation
    if (CredentialService.isSelectorRequest(intent)) { CredentialService.showSelector(from, intent); return; }   // the credential selector
    if (PackageInstallerService.isRequest(intent) && Intents.resolveOne(Intents.ACTIVITIES, intent) == null) { PackageInstallerService.request(from, intent, requestCode); return; }   // the package installer and uninstaller
    String cls = Intents.resolveOne(Intents.ACTIVITIES, intent);
    if (cls == null) {
      if (c != null) throw new ActivityNotFoundException("Unable to find explicit activity class " + c.toShortString() + "; have you declared this activity in your AndroidManifest.xml?");
      String action = intent.getAction();
      android.net.Uri data = intent.getData();
      // what other apps on a device would handle: the browser for web links, mail and the like
      if (data != null && (Intent.ACTION_VIEW.equals(action) || Intent.ACTION_SENDTO.equals(action) || "android.intent.action.DIAL".equals(action))) {
        Host.log(4, "I/" + TAG + ": open " + data); openUrl(data.toString()); return;
      }
      if (Intent.ACTION_MAIN.equals(action) && intent.hasCategory(Intent.CATEGORY_HOME)) { return; }
      Intent chooser = null;
      if (Intent.ACTION_CHOOSER.equals(action)) {
        chooser = intent;
        Intent t = intent.getParcelableExtra(Intent.EXTRA_INTENT);
        String target = t == null ? null : Intents.resolveOne(Intents.ACTIVITIES, t);
        if (target != null) {
          startActivity(from, t, requestCode);
          chosen(from, chooser, new ComponentName(Res.pkg(), target));
          return;
        }
        if (t != null) intent = t; action = intent.getAction();
      }
      if (Intent.ACTION_SEND.equals(action)) {
        CharSequence text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT);
        String subject = intent.getStringExtra(Intent.EXTRA_SUBJECT);
        Host.share(text != null ? text.toString() : subject != null ? subject : "", subject);
        // (the page's share sheet does not say where the share went)
        if (chooser != null) chosen(from, chooser, null);
        return;
      }
      throw new ActivityNotFoundException("No Activity found to handle " + intent);
    }
    if (options != null) checkStartOptions(intent, options);
    final Intent in = c != null && c.getClassName().equals(cls) ? new Intent(intent) : Intents.explicit(intent, cls);
    pendingLaunches++;
    h().post(() -> { pendingLaunches--; launch(from, in, requestCode, byApp, options); });
  }
  /**
   * The chooser's senders hear what was chosen: the component (EXTRA_CHOSEN_COMPONENT) and a ChooserResult
   * (EXTRA_CHOOSER_RESULT; its type unknown when the page's share sheet took the intent).
   */
  static void chosen(Context from, Intent chooser, ComponentName component) {
    Context c = from != null ? from : application();
    android.content.IntentSender componentSender = chooser.getParcelableExtra(Intent.EXTRA_CHOSEN_COMPONENT_INTENT_SENDER);
    android.content.IntentSender resultSender = chooser.getParcelableExtra(Intent.EXTRA_CHOOSER_RESULT_INTENT_SENDER);
    android.service.chooser.ChooserResult result = new android.service.chooser.ChooserResult(
        component != null ? android.service.chooser.ChooserResult.CHOOSER_RESULT_SELECTED_COMPONENT : android.service.chooser.ChooserResult.CHOOSER_RESULT_UNKNOWN,
        component, false);
    for (android.content.IntentSender s : new android.content.IntentSender[] {componentSender, resultSender}) {
      if (s == null || (s == resultSender && s == componentSender)) continue;
      Intent fill = new Intent();
      if (component != null) fill.putExtra(Intent.EXTRA_CHOSEN_COMPONENT, component);
      fill.putExtra(Intent.EXTRA_CHOOSER_RESULT, result);
      try { s.sendIntent(c, 0, fill, null, null); } catch (android.content.IntentSender.SendIntentException e) { Host.log(5, "W/" + TAG + ": chooser result not sent: " + e); }
    }
    if (resultSender != null && resultSender == componentSender) {
      Intent fill = new Intent();
      if (component != null) fill.putExtra(Intent.EXTRA_CHOSEN_COMPONENT, component);
      fill.putExtra(Intent.EXTRA_CHOOSER_RESULT, result);
      try { resultSender.sendIntent(c, 0, fill, null, null); } catch (android.content.IntentSender.SendIntentException e) { /* gone */ }
    }
  }
  static void openUrl(String url) {
    if (url.startsWith("market://details?")) url = "https://play.google.com/store/apps/details?" + url.substring(17);
    Host.openUrl(url);
  }

  static void launch(Activity from, Intent intent, int requestCode, boolean byApp, android.app.ActivityOptions options) {
    String cls = intent.getComponent().getClassName();
    int flags = intent.getFlags();
    ArrayList<Activity> toFinish = new ArrayList<>();
    if ((flags & Intent.FLAG_ACTIVITY_CLEAR_TASK) != 0 && (flags & Intent.FLAG_ACTIVITY_NEW_TASK) != 0) toFinish.addAll(stack);
    else if ((flags & Intent.FLAG_ACTIVITY_CLEAR_TOP) != 0) {
      int idx = -1;
      for (int i = stack.size() - 1; i >= 0; i--) if (stack.get(i).getClass().getName().equals(cls) && !stack.get(i).isFinishing()) { idx = i; break; }
      if (idx >= 0) {
        Activity existing = stack.get(idx);
        for (int i = stack.size() - 1; i > idx; i--) toFinish.add(stack.get(i));
        if ((flags & Intent.FLAG_ACTIVITY_SINGLE_TOP) != 0) {
          Activity t = top();
          if (t != null && t != existing && t.mResumed) performPause(t);
          for (Activity a : toFinish) { a.mFinished = true; }
          if (existing.mStopped) performRestart(existing);
          deliverNewIntent(existing, intent);
          for (Activity a : toFinish) destroy(a);
          resume(existing);
          return;
        }
        toFinish.add(existing);
      }
    } else if ((flags & Intent.FLAG_ACTIVITY_SINGLE_TOP) != 0) {
      Activity t = top();
      if (t != null && t.getClass().getName().equals(cls) && !t.isFinishing()) {
        if (t.mResumed) performPause(t);
        deliverNewIntent(t, intent);
        resume(t);
        return;
      }
    }
    Activity a = Components.activity(cls, intent);
    if (a == null) return;
    Activity prev = top();
    if (prev != null && prev.mResumed) performPause(prev);
    for (Activity f : toFinish) f.mFinished = true;
    String theme = Res.activityTheme(cls);
    int themeId = theme == null || theme.isEmpty() ? Values.refId(Res.appTheme()) : Values.refId(theme);
    a.attachWeb(base, app, intent, themeId);
    configured(a);
    Splash.launching(a, themeId);   // the app's starting window, for its first activity
    Voice.attached(a, intent);   // a voice session's activity gets its interactor
    android.app.ActivityHooks.launchedBy(a, byApp);
    if (requestCode >= 0 && from != null) { a.mCaller = from; a.mRequestCode = requestCode; }
    // the usage time report of ActivityOptions: a tracker of its own, else the one of the activity that starts it
    TimeTracker tracker = options != null && options.getUsageTimeReport() != null ? new TimeTracker(options.getUsageTimeReport())
        : from != null ? trackers.get(from) : null;
    if (tracker != null) trackers.put(a, tracker);
    stack.add(a);
    Log.i(TAG, "START " + intent);
    try {
      a.mCalled = false;
      android.app.Instrumentation.prePerformCreate(a);
      android.app.ActivityHooks.create(a, null);
      if (!a.isFinishing()) {
        a.mStarted = true; android.app.ActivityHooks.call(a, "onStart");
        android.app.ActivityHooks.call(a, "onPostCreate");
      }
    } catch (Throwable t) { Host.uncaught(t); }
    if (!a.isFinishing()) resume(a);
    // what is now hidden behind the new activity stops; cleared activities go away
    for (Activity f : toFinish) destroy(f);
    if (prev != null && !prev.isFinishing() && stack.contains(prev) && !a.isFinishing() && !a.mWindow.isFloating()) performStop(prev);
    if (a.isFinishing()) completeFinish(a);
  }
  /** Activity.recreate: the old instance saves its state and is destroyed; a new one of the class takes its place with the state */
  public static void recreate(Activity old) {
    h().post(() -> {
      if (!stack.contains(old) || old.isFinishing() || old.mDestroyed) return;
      boolean wasResumed = old.mResumed, top = top() == old;
      if (old.mResumed) performPause(old);
      Bundle state = null;
      Object nonConfig = null;
      try { state = android.app.ActivityHooks.saveState(old); nonConfig = android.app.ActivityHooks.retainNonConfiguration(old); } catch (Throwable t) { Host.uncaught(t); }
      int index = stack.indexOf(old);
      old.mChangingConfigurations = true;
      destroy(old);
      String cls = old.getClass().getName();
      Activity a = Components.activity(cls, old.getIntent());
      if (a == null) return;
      String theme = Res.activityTheme(cls);
      int themeId = theme == null || theme.isEmpty() ? Values.refId(Res.appTheme()) : Values.refId(theme);
      a.attachWeb(base, app, old.getIntent(), themeId);
      configured(a);
      android.app.ActivityHooks.launchedBy(a, android.app.ActivityHooks.launchedByApp(old));
      a.mCaller = old.mCaller; a.mRequestCode = old.mRequestCode;
      android.app.ActivityHooks.setLastNonConfiguration(a, nonConfig);
      for (Activity o : stack) if (o.mCaller == old) o.mCaller = a;
      stack.add(Math.min(index, stack.size()), a);
      Log.i(TAG, "RECREATE " + cls);
      try {
        android.app.Instrumentation.prePerformCreate(a);
        android.app.ActivityHooks.create(a, state);
        if (!a.isFinishing()) {
          a.mStarted = true; android.app.ActivityHooks.call(a, "onStart");
          if (state != null) android.app.ActivityHooks.restoreState(a, state);
          android.app.ActivityHooks.postCreate(a, state);
        }
      } catch (Throwable t) { Host.uncaught(t); }
      android.app.ActivityHooks.setLastNonConfiguration(a, null);
      if (!a.isFinishing() && top && wasResumed) resume(a);
      else if (!a.isFinishing() && !top) performStop(a);
      if (a.isFinishing()) completeFinish(a);
    });
  }
  /** an activity hosted inside another (LocalActivityManager): created and started, its window never shown on its own */
  public static Activity embed(Activity parent, Intent intent) {
    String cls = Intents.resolveOne(Intents.ACTIVITIES, intent);
    if (cls == null) { Log.e(TAG, "No Activity found to handle " + intent); return null; }
    Activity a = Components.activity(cls, intent);
    if (a == null) return null;
    String theme = Res.activityTheme(cls);
    int themeId = theme == null || theme.isEmpty() ? Values.refId(Res.appTheme()) : Values.refId(theme);
    a.attachWeb(base, app, Intents.explicit(intent, cls), themeId);
    a.mParent = parent;
    Log.i(TAG, "START (embedded) " + intent);
    try {
      android.app.ActivityHooks.create(a, null);
      if (!a.isFinishing()) { a.mStarted = true; android.app.ActivityHooks.call(a, "onStart"); android.app.ActivityHooks.call(a, "onPostCreate"); }
    } catch (Throwable t) { Host.uncaught(t); }
    return a;
  }
  static void deliverNewIntent(Activity a, Intent intent) {
    try { android.app.ActivityHooks.newIntent(a, intent); } catch (Throwable t) { Host.uncaught(t); }
  }

  // ---------------------------------------------------------------- lifecycle steps
  static void resume(Activity a) {
    if (a.mResumed || a.mDestroyed || pageHidden) return;
    trackResumed(trackers.get(a));
    deliverResult(a);
    try {
      android.app.ActivityHooks.call(a, "onResume");
      a.mResumed = true;
      android.app.ActivityHooks.call(a, "onPostResume");
    } catch (Throwable t) { Host.uncaught(t); }
    if (a.isFinishing()) return;
    a.mWindow.show(null);
    if (!a.mVisible) a.mWindow.setVisible(false);
    menuChanged(a);
    Splash.resumed(a);
  }
  static void performPause(Activity a) {
    if (!a.mResumed) return;
    a.mResumed = false;
    try { android.app.ActivityHooks.call(a, "onPause"); } catch (Throwable t) { Host.uncaught(t); }
    TextInput.hide();
  }
  static void performStop(Activity a) {
    if (a.mStopped) return;
    if (a.mResumed) performPause(a);
    a.mStopped = true;
    a.mWindow.hide();
    try { android.app.ActivityHooks.call(a, "onStop"); } catch (Throwable t) { Host.uncaught(t); }
  }
  static void performRestart(Activity a) {
    if (!a.mStopped) return;
    applyConfiguration(a);   // a configuration change while it was stopped
    a.mStopped = false;
    try { android.app.ActivityHooks.call(a, "onRestart"); a.mStarted = true; android.app.ActivityHooks.call(a, "onStart"); } catch (Throwable t) { Host.uncaught(t); }
  }
  static void destroy(Activity a) {
    if (a.mDestroyed) return;
    a.mFinished = true;
    if (a.mResumed) performPause(a);
    // (an activity that finished in onCreate was never started: it goes straight to onDestroy, as on Android)
    if (!a.mStopped && a.mStarted) { a.mStopped = true; try { android.app.ActivityHooks.call(a, "onStop"); } catch (Throwable t) { Host.uncaught(t); } }
    a.mDestroyed = true;
    Splash.destroyed(a, pendingLaunches > 0);
    try { android.app.ActivityHooks.call(a, "onDestroy"); } catch (Throwable t) { Host.uncaught(t); }
    a.mWindow.remove();
    android.app.ActivityHooks.dismissDialogs(a);
    stack.remove(a);
    trackers.remove(a);
    appliedConfigs.remove(a);
  }

  /** ActivityOptions checks of ActivityTaskSupervisor.checkStartAnyActivityPermission, for an app that is not allowlisted */
  static void checkStartOptions(Intent intent, android.app.ActivityOptions options) {
    String caller = base.getPackageName() + " (pid=" + android.os.Process.myPid() + ", uid=" + android.os.Process.myUid() + ")";
    int display = options.getLaunchDisplayId();
    if (display != android.view.Display.INVALID_DISPLAY && display != android.view.Display.DEFAULT_DISPLAY) {
      String msg = "Permission Denial: starting " + intent + " from " + caller + " with launchDisplayId=" + display;
      Log.w(TAG, msg);
      throw new SecurityException(msg);
    }
    if (options.getLockTaskMode()) {
      String msg = "Permission Denial: starting " + intent + " from " + caller + " with lockTaskMode=true";
      Log.w(TAG, msg);
      throw new SecurityException(msg);
    }
  }

  /**
   * AppTimeTracker: the time the user spends in the flow of an activity started with
   * ActivityOptions.requestUsageTimeReport (it and the activities it starts), reported to its PendingIntent when an
   * activity outside the flow is resumed or the page is hidden.
   */
  static final class TimeTracker {
    final android.app.PendingIntent receiver;
    long total, started;
    final java.util.LinkedHashMap<String, Long> packages = new java.util.LinkedHashMap<>();
    TimeTracker(android.app.PendingIntent receiver) { this.receiver = receiver; }
    void start() { if (started == 0) started = android.os.SystemClock.elapsedRealtime(); }
    void stop() {
      if (started == 0) return;
      long t = android.os.SystemClock.elapsedRealtime() - started;
      started = 0;
      total += t;
      packages.merge(base.getPackageName(), t, Long::sum);
    }
    void deliver() {
      stop();
      Bundle pkgs = new Bundle();
      for (java.util.Map.Entry<String, Long> e : packages.entrySet()) pkgs.putLong(e.getKey(), e.getValue());
      Intent fill = new Intent();
      fill.putExtra(android.app.ActivityOptions.EXTRA_USAGE_TIME_REPORT, total);
      fill.putExtra(android.app.ActivityOptions.EXTRA_USAGE_TIME_REPORT_PACKAGES, pkgs);
      total = 0;
      packages.clear();
      try { receiver.send(base, 0, fill); } catch (android.app.PendingIntent.CanceledException e) { Log.w(TAG, "Unable to report usage time: " + e); }
    }
  }
  static final HashMap<Activity, TimeTracker> trackers = new HashMap<>();
  static TimeTracker currentTracker;
  /** ActivityTaskManagerService.setResumedActivityUncheckLocked: the resumed activity's tracker runs, another one reports */
  static void trackResumed(TimeTracker t) {
    if (currentTracker != t) {
      if (currentTracker != null) { TimeTracker done = currentTracker; done.stop(); h().post(done::deliver); }
      currentTracker = t;
    }
    if (t != null) t.start();
  }
  static void deliverResult(Activity a) {
    Object[] r = pendingResults.remove(a);
    if (r != null) {
      try { android.app.ActivityHooks.result(a, (Integer) r[0], (Integer) r[1], (Intent) r[2]); } catch (Throwable t) { Host.uncaught(t); }
    }
  }
  static final HashMap<Activity, Object[]> pendingResults = new HashMap<>();

  // ---------------------------------------------------------------- finishing
  public static void finish(Activity a) {
    if (a.mFinished && !stack.contains(a)) return;
    boolean already = a.mFinished;
    a.mFinished = true;
    if (!already) h().post(() -> completeFinish(a));
  }
  public static void finishActivity(Activity from, int requestCode) {
    for (Activity a : new ArrayList<>(stack)) if (a.mCaller == from && a.mRequestCode == requestCode) finish(a);
  }
  public static void finishAll() { for (Activity a : new ArrayList<>(stack)) finish(a); }
  /** Activity.navigateUpTo: finishes the activities above the target's (or the caller alone when the target is not in the stack) and gives it the intent */
  public static boolean navigateUpTo(Activity from, ComponentName target, Intent upIntent) {
    int idx = -1;
    for (int i = stack.indexOf(from) - 1; i >= 0; i--) if (target.getClassName().equals(stack.get(i).getComponentName().getClassName())) { idx = i; break; }
    if (idx < 0) { finish(from); return false; }
    Activity dest = stack.get(idx);
    for (Activity a : new ArrayList<>(stack.subList(idx + 1, stack.size()))) finish(a);
    h().post(() -> deliverNewIntent(dest, upIntent));
    return true;
  }
  static void completeFinish(Activity a) {
    if (!stack.contains(a)) return;
    boolean wasTop = top() == a;
    if (a.mCaller != null && a.mRequestCode >= 0 && stack.contains(a.mCaller)) pendingResults.put(a.mCaller, new Object[] {a.mRequestCode, a.mResultCode, a.mResultData});
    if (wasTop) {
      performPause(a);
      int i = stack.indexOf(a);
      Activity next = null;
      for (int k = i - 1; k >= 0; k--) if (!stack.get(k).isFinishing()) { next = stack.get(k); break; }
      if (next != null && pendingLaunches == 0) {
        if (next.mStopped) performRestart(next);
        resume(next);
      }
      destroy(a);
      // finish anything else that was marked meanwhile
      for (Activity o : new ArrayList<>(stack)) if (o.isFinishing() && o != next) destroy(o);
    } else destroy(a);
    if (stack.isEmpty() && pendingLaunches == 0) {
      Log.i(TAG, "all activities finished");
      Processes.exiting(android.app.ApplicationExitInfo.REASON_OTHER, 0, "all activities finished");
      Host.exitApp();
    }
  }

  // ---------------------------------------------------------------- page visibility (like Home / back to the app)
  static void onPageVisibility(boolean visible) {
    Processes.alive();
    Activity t = top();
    if (!visible) {
      pageHidden = true;
      if (t != null) { performPause(t); performStop(t); }
      Audio.pageHidden(true);
      trackResumed(null);   // home: the user left the tracked flow
      // the app's UI is no longer visible: ActivityManagerService trims it with TRIM_MEMORY_UI_HIDDEN
      trimMemory(android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN);
    } else {
      pageHidden = false;
      sLastTrimLevel = 0;
      Audio.pageHidden(false);
      if (t != null) { performRestart(t); resume(t); }
    }
  }

  // ---------------------------------------------------------------- broadcasts & services
  static void broadcast(Context c, Intent intent) {
    if (ControlsService.isAddRequest(intent)) { ControlsService.requestAdd(intent); return; }   // SystemUI's ControlsRequestReceiver
    if (a2w.gms.Gms.targets(intent)) { a2w.gms.Gms.broadcast(c, intent); return; }   // Google Play services' receivers
    Broadcasts.send(c, intent);
  }

  // services: created on first start/bind, destroyed when stopped and unbound (ActiveServices)
  static final class Running {
    final String cls; final android.app.Service service;
    boolean started; int lastStartId, jobs;
    android.os.IBinder binder; boolean bound;
    final ArrayList<ServiceConnection> conns = new ArrayList<>();
    final long activeSince = android.os.SystemClock.elapsedRealtime();
    long lastActivity = activeSince;
    Running(String cls, android.app.Service s) { this.cls = cls; service = s; }
  }
  static final HashMap<String, Running> services = new HashMap<>();
  static final HashMap<ServiceConnection, Running> connections = new HashMap<>();

  /** the binder of a running, bound service the intent names (BroadcastReceiver.peekService) */
  public static android.os.IBinder peekService(Intent intent) {
    String cls = Intents.resolveOne(Intents.SERVICES, intent);
    Running r = cls == null ? null : services.get(cls);
    return r != null && r.bound ? r.binder : null;
  }
  static Running service(String cls) {
    Running r = services.get(cls);
    if (r != null) return r;
    android.app.Service s = Components.service(cls, null);
    if (s == null) return null;
    s.attachWeb(base);
    r = new Running(cls, s);
    services.put(cls, r);
    Log.i(TAG, "Start service " + cls);
    try { s.onCreate(); } catch (Throwable t) { Host.uncaught(t); }
    return r;
  }
  /** a JobService for a job that starts (created if needed); releaseJobService when it ends */
  public static android.app.Service jobService(String cls) {
    Running r = service(cls);
    if (r == null) return null;
    r.jobs++;
    return r.service;
  }
  public static void releaseJobService(String cls) {
    Running r = services.get(cls);
    if (r == null) return;
    r.jobs = Math.max(0, r.jobs - 1);
    if (r.jobs == 0) maybeDestroy(r);
  }
  static ComponentName startService(Context c, Intent s) {
    if (a2w.gms.Gms.targets(s)) return a2w.gms.Gms.startService(c, s);   // Google Play services (a2w.gms)
    String cls = Intents.resolveOne(Intents.SERVICES, s);
    if (cls == null) { Log.w(TAG, "Unable to start service " + s + ": not found"); return null; }
    Intent in = Intents.explicit(s, cls);
    h().post(() -> {
      Running r = service(cls);
      if (r == null) return;
      r.started = true;
      int id = ++r.lastStartId;
      try { r.service.onStartCommand(in, 0, id); } catch (Throwable t) { Host.uncaught(t); }
    });
    return in.getComponent();
  }
  static boolean stopService(Intent s) {
    String cls = Intents.resolveOne(Intents.SERVICES, s);
    Running r = cls == null ? null : services.get(cls);
    if (r == null) return false;
    r.started = false;
    maybeDestroy(r);
    return true;
  }
  /** Service.stopSelf(startId): only when no newer start arrived (startId < 0: unconditionally) */
  public static boolean stopSelf(android.app.Service s, int startId) {
    for (Running r : services.values()) {
      if (r.service != s) continue;
      if (startId >= 0 && startId != r.lastStartId) return false;
      r.started = false;
      h().post(() -> maybeDestroy(r));
      return true;
    }
    return false;
  }
  static boolean bindService(Context c, Intent s, ServiceConnection conn) {
    if (a2w.gms.Gms.targets(s)) return a2w.gms.Gms.bind(s, conn);   // Google Play services (a2w.gms)
    String cls = Intents.resolveOne(Intents.SERVICES, s);
    if (cls == null) { Log.w(TAG, "Unable to bind service " + s + ": not found"); return false; }
    Intent in = Intents.explicit(s, cls);
    h().post(() -> {
      Running r = service(cls);
      if (r == null) return;
      if (!r.bound) {
        try { r.binder = r.service.onBind(in); } catch (Throwable t) { Host.uncaught(t); }
        r.bound = true;
      }
      if (!r.conns.contains(conn)) r.conns.add(conn);
      connections.put(conn, r);
      try {
        if (r.binder != null) conn.onServiceConnected(in.getComponent(), r.binder);
        else conn.onNullBinding(in.getComponent());   // (Android calls only this when onBind returns null)
      } catch (Throwable t) { Host.uncaught(t); }
    });
    return true;
  }
  static void unbindService(ServiceConnection conn) {
    if (a2w.gms.Gms.unbind(conn)) return;
    Running r = connections.remove(conn);
    if (r == null) return;
    r.conns.remove(conn);
    if (r.conns.isEmpty() && r.bound) {
      r.bound = false;
      try { r.service.onUnbind(new Intent().setComponent(new ComponentName(Res.pkg(), r.cls))); } catch (Throwable t) { Host.uncaught(t); }
      maybeDestroy(r);
    }
  }
  static void maybeDestroy(Running r) {
    if (r.started || r.jobs > 0 || !r.conns.isEmpty() || services.get(r.cls) != r) return;
    services.remove(r.cls);
    Log.i(TAG, "Stop service " + r.cls);
    try { r.service.onDestroy(); } catch (Throwable t) { Host.uncaught(t); }
  }
}
