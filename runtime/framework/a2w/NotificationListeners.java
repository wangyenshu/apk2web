package a2w;

import android.app.Activity;
import android.app.INotificationManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.content.pm.ParceledListSlice;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.RemoteException;
import android.os.UserHandle;
import android.provider.Settings;
import android.service.notification.Condition;
import android.service.notification.IConditionProvider;
import android.service.notification.INotificationListener;
import android.service.notification.IStatusBarNotificationHolder;
import android.service.notification.NotificationListenerService;
import android.service.notification.NotificationRankingUpdate;
import android.service.notification.StatusBarNotification;
import android.util.Log;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * (not API) The notification listeners' side of NotificationManagerService: the app's listener services
 * (BIND_NOTIFICATION_LISTENER_SERVICE) that the user turned on in Settings' notification access screen
 * (Settings.Secure enabled_notification_listeners, as on a device) are bound at the app's start and when turned on,
 * and hear the notifications posted and removed (with why) with their rankings; they read the active and snoozed
 * notifications, cancel and snooze them, set hints and do not disturb's interruption filter. Settings'
 * notification access screens are dialogs. Condition providers are bound only with notification policy access,
 * which no app has here, so their conditions go unheard.
 */
public final class NotificationListeners extends INotificationManager.Stub {
  private static final String TAG = "NotificationListeners";
  private static final String ENABLED = "enabled_notification_listeners";
  private static NotificationListeners sInstance;
  public static synchronized NotificationListeners get() {
    if (sInstance == null) sInstance = new NotificationListeners();
    return sInstance;
  }
  private NotificationListeners() {}

  /** a bound listener: its component, the connection and binder, what it asked for */
  private static final class Listener {
    final ComponentName component;
    ServiceConnection conn;
    INotificationListener binder;
    int hints, trim;
    Listener(ComponentName component) { this.component = component; }
  }
  private static final ArrayList<Listener> sListeners = new ArrayList<>();
  /** listeners that asked to be unbound (requestUnbind) until they ask to be bound again */
  private static final Set<ComponentName> sUnbound = new LinkedHashSet<>();
  /** listeners that asked to be bound though they don't bind by default */
  private static final Set<ComponentName> sRebind = new LinkedHashSet<>();
  private static final LinkedHashMap<String, StatusBarNotification> sSnoozed = new LinkedHashMap<>();
  private static int sInterruptionFilter = NotificationManager.INTERRUPTION_FILTER_ALL;
  private static int sHints;

  private static Context ctx() { return ActivityThread.baseContext(); }
  private static Handler main() { return new Handler(Looper.getMainLooper()); }

  // ---------------------------------------------------------------- installed and enabled listeners

  /** the app's listener services that require BIND_NOTIFICATION_LISTENER_SERVICE */
  public static List<ResolveInfo> installed() {
    ArrayList<ResolveInfo> out = new ArrayList<>();
    Context c = ctx();
    if (c == null) return out;
    for (ResolveInfo ri : c.getPackageManager().queryIntentServices(new Intent(NotificationListenerService.SERVICE_INTERFACE)
        .setPackage(c.getPackageName()), PackageManager.GET_META_DATA)) {
      if (ri.serviceInfo == null) continue;
      if (!android.Manifest.permission.BIND_NOTIFICATION_LISTENER_SERVICE.equals(ri.serviceInfo.permission)) {
        Log.w(TAG, "Skipping notification listener service " + new ComponentName(ri.serviceInfo.packageName, ri.serviceInfo.name).flattenToShortString()
            + ": it does not require the permission " + android.Manifest.permission.BIND_NOTIFICATION_LISTENER_SERVICE);
        continue;
      }
      out.add(ri);
    }
    return out;
  }
  private static ComponentName name(ResolveInfo ri) { return new ComponentName(ri.serviceInfo.packageName, ri.serviceInfo.name); }

  /** the listeners the setting names */
  public static Set<ComponentName> enabled() {
    Set<ComponentName> s = new LinkedHashSet<>();
    Context c = ctx();
    if (c == null) return s;
    String v = Settings.Secure.getString(c.getContentResolver(), ENABLED);
    if (v != null) for (String part : v.split(":")) {
      ComponentName n = ComponentName.unflattenFromString(part.trim());
      if (n != null) s.add(n);
    }
    return s;
  }
  private static void write(Set<ComponentName> s) {
    StringBuilder b = new StringBuilder();
    for (ComponentName c : s) {
      if (b.length() > 0) b.append(':');
      b.append(c.flattenToString());
    }
    Settings.runAsSystem(() -> Settings.Secure.putString(ctx().getContentResolver(), ENABLED, b.toString()));
  }
  /** whether the user gave the listener notification access (it is the app's and turned on) */
  public static boolean isGranted(ComponentName c) {
    if (c == null) return false;
    if (!enabled().contains(c)) return false;
    for (ResolveInfo ri : installed()) if (name(ri).equals(c)) return true;
    return false;
  }
  public static void enable(ComponentName c) {
    Set<ComponentName> s = enabled();
    if (s.add(c)) write(s);
    sync();
  }
  public static void disable(ComponentName c) {
    Set<ComponentName> s = enabled();
    if (s.remove(c)) write(s);
    sync();
  }

  /** binds the turned-on listeners not yet bound (those that bind by default or asked to), unbinds the others */
  public static void sync() {
    if (Looper.myLooper() != Looper.getMainLooper()) {
      main().post(NotificationListeners::sync);
      return;
    }
    Set<ComponentName> want = new LinkedHashSet<>();
    Set<ComponentName> on = enabled();
    for (ResolveInfo ri : installed()) {
      ComponentName c = name(ri);
      if (!on.contains(c)) { sRebind.remove(c); sUnbound.remove(c); continue; }
      Bundle md = ri.serviceInfo.metaData;
      boolean auto = md == null || md.getBoolean(NotificationListenerService.META_DATA_DEFAULT_AUTOBIND, true);
      if ((auto || sRebind.contains(c)) && !sUnbound.contains(c)) want.add(c);
    }
    ArrayList<Listener> drop = new ArrayList<>();
    synchronized (sListeners) {
      for (Listener l : sListeners) if (!want.contains(l.component)) drop.add(l);
      sListeners.removeAll(drop);
    }
    for (Listener l : drop) unbind(l);
    for (ComponentName c : want) {
      boolean have = false;
      synchronized (sListeners) { for (Listener l : sListeners) if (l.component.equals(c)) have = true; }
      if (!have) bind(new Listener(c));
    }
  }

  private static void bind(final Listener l) {
    synchronized (sListeners) { sListeners.add(l); }
    l.conn = new ServiceConnection() {
      @Override public void onServiceConnected(ComponentName name, IBinder binder) {
        synchronized (sListeners) { if (!sListeners.contains(l)) return; }
        l.binder = INotificationListener.Stub.asInterface(binder);
        Log.i(TAG, "Connected notification listener " + name.flattenToShortString());
        try {
          l.binder.onListenerConnected(update());
        } catch (RemoteException | RuntimeException e) {
          Log.w(TAG, "notification listener " + name.flattenToShortString() + " failed to connect", e);
        }
      }
      @Override public void onServiceDisconnected(ComponentName name) { }
    };
    ActivityThread.bindService(ctx(), new Intent(NotificationListenerService.SERVICE_INTERFACE).setComponent(l.component), l.conn);
  }
  private static void unbind(Listener l) {
    if (l.conn != null) ActivityThread.unbindService(l.conn);
    l.binder = null;
    Log.i(TAG, "Unbound notification listener " + l.component.flattenToShortString());
    recomputeHints();
  }
  private static List<Listener> connected() {
    ArrayList<Listener> out = new ArrayList<>();
    synchronized (sListeners) { for (Listener l : sListeners) if (l.binder != null) out.add(l); }
    return out;
  }
  private static Listener listener(INotificationListener token) {
    if (token != null) {
      IBinder b = token.asBinder();
      synchronized (sListeners) { for (Listener l : sListeners) if (l.binder != null && l.binder.asBinder() == b) return l; }
    }
    throw new SecurityException("Disallowed call from unknown notification listener: " + token);
  }

  // ---------------------------------------------------------------- what listeners hear

  /** a notification's holder: the listener takes it once */
  private static final class Holder extends IStatusBarNotificationHolder.Stub {
    private StatusBarNotification mValue;
    Holder(StatusBarNotification value) { mValue = value; }
    @Override public synchronized StatusBarNotification get() {
      StatusBarNotification v = mValue;
      mValue = null;
      return v;
    }
  }
  private static StatusBarNotification trimmed(StatusBarNotification sbn, int trim) {
    if (trim != NotificationListenerService.TRIM_LIGHT) return sbn;
    StatusBarNotification c = sbn.clone();
    Notification n = c.getNotification();
    n.extras = new Bundle();
    n.contentView = null;
    n.bigContentView = null;
    n.headsUpContentView = null;
    return c;
  }

  private static int importance(StatusBarNotification sbn) {
    NotificationChannel ch = NotificationManager.a2w$channel(sbn.getNotification());
    return ch != null ? ch.getImportance() : NotificationManager.IMPORTANCE_DEFAULT;
  }
  private static boolean matchesFilter(StatusBarNotification sbn) {
    switch (sInterruptionFilter) {
      case NotificationManager.INTERRUPTION_FILTER_NONE: return false;
      case NotificationManager.INTERRUPTION_FILTER_ALARMS:
      case NotificationManager.INTERRUPTION_FILTER_PRIORITY: return Notification.CATEGORY_ALARM.equals(sbn.getNotification().category);
      default: return true;
    }
  }
  /** the ranking of the active notifications: by importance, then the newest first */
  private static NotificationRankingUpdate update() {
    List<StatusBarNotification> active = new ArrayList<>(NotificationManager.a2w$active());
    Collections.reverse(active);
    active.sort((a, b) -> Integer.compare(importance(b), importance(a)));
    NotificationListenerService.Ranking[] rankings = new NotificationListenerService.Ranking[active.size()];
    for (int i = 0; i < rankings.length; i++) {
      StatusBarNotification sbn = active.get(i);
      NotificationChannel ch = NotificationManager.a2w$channel(sbn.getNotification());
      int importance = importance(sbn);
      boolean noisy = importance >= NotificationManager.IMPORTANCE_DEFAULT && (ch == null || ch.getSound() != null || ch.shouldVibrate());
      int visibility = ch != null ? ch.getLockscreenVisibility() : NotificationManager.VISIBILITY_NO_OVERRIDE;
      NotificationListenerService.Ranking r = new NotificationListenerService.Ranking();
      r.populate(sbn.getKey(), i, matchesFilter(sbn), visibility, 0, importance, null, null, ch, null, null,
          ch == null || ch.canShowBadge(), NotificationListenerService.Ranking.USER_SENTIMENT_NEUTRAL, false,
          noisy ? sbn.getPostTime() : 0, noisy, new ArrayList<>(), new ArrayList<>(), false, false, false, null,
          NotificationListenerService.Ranking.RANKING_UNCHANGED, false, NotificationManager.IMPORTANCE_UNSPECIFIED, false);
      rankings[i] = r;
    }
    return new NotificationRankingUpdate(rankings);
  }

  /** NotificationManager posted (or updated) a notification */
  public static void posted(StatusBarNotification sbn, boolean update) {
    sSnoozed.remove(sbn.getKey());
    for (Listener l : connected()) {
      try {
        l.binder.onNotificationPosted(new Holder(trimmed(sbn, l.trim)), update());
      } catch (RemoteException | RuntimeException e) {
        Log.w(TAG, "notification listener " + l.component.flattenToShortString() + " failed", e);
      }
    }
  }
  /** NotificationManager removed a notification, for the reason (NotificationListenerService.REASON_*) */
  public static void removed(StatusBarNotification sbn, int reason) {
    for (Listener l : connected()) {
      try {
        l.binder.onNotificationRemoved(new Holder(trimmed(sbn, l.trim)), update(), null, reason);
      } catch (RemoteException | RuntimeException e) {
        Log.w(TAG, "notification listener " + l.component.flattenToShortString() + " failed", e);
      }
    }
  }
  /** do not disturb's interruption filter */
  public static int interruptionFilter() { return sInterruptionFilter; }

  private static void recomputeHints() {
    int h = 0;
    for (Listener l : connected()) h |= l.hints;
    if (h == sHints) return;
    sHints = h;
    for (Listener l : connected()) {
      try { l.binder.onListenerHintsChanged(h); } catch (RemoteException | RuntimeException e) { Log.w(TAG, "hints", e); }
    }
  }

  // ---------------------------------------------------------------- INotificationManager: the listeners' calls

  @Override public void registerListener(INotificationListener listener, ComponentName component, int userid) {
    throw new SecurityException("Disallowed call for uid " + android.os.Process.myUid());   // (system services only)
  }
  @Override public void unregisterListener(INotificationListener listener, int userid) {
    throw new SecurityException("Disallowed call for uid " + android.os.Process.myUid());
  }
  private static void checkOwn(ComponentName c) {
    if (c == null || !c.getPackageName().equals(ctx().getPackageName())) {
      throw new SecurityException("Calling uid " + android.os.Process.myUid() + " does not own " + c);
    }
  }
  @Override public void requestBindListener(ComponentName component) {
    checkOwn(component);
    sUnbound.remove(component);
    sRebind.add(component);
    sync();
  }
  @Override public void requestUnbindListener(INotificationListener token) {
    Listener l = listener(token);
    sUnbound.add(l.component);
    sync();
  }
  @Override public void requestUnbindListenerComponent(ComponentName component) {
    checkOwn(component);
    sUnbound.add(component);
    sync();
  }

  @Override public void cancelNotificationFromListener(INotificationListener token, String pkg, String tag, int id) {
    listener(token);
    for (StatusBarNotification sbn : NotificationManager.a2w$active()) {
      if (sbn.getPackageName().equals(pkg) && sbn.getId() == id && java.util.Objects.equals(sbn.getTag(), tag)) {
        NotificationManager.a2w$cancel(sbn.getKey(), Notification.FLAG_ONGOING_EVENT, NotificationListenerService.REASON_LISTENER_CANCEL);
      }
    }
  }
  @Override public void cancelNotificationsFromListener(INotificationListener token, String[] keys) {
    listener(token);
    if (keys == null) {
      // as the user's "clear all": the clearable ones
      for (StatusBarNotification sbn : NotificationManager.a2w$active()) {
        NotificationManager.a2w$cancel(sbn.getKey(), Notification.FLAG_ONGOING_EVENT | Notification.FLAG_NO_CLEAR,
            NotificationListenerService.REASON_LISTENER_CANCEL_ALL);
      }
      return;
    }
    for (String k : keys) NotificationManager.a2w$cancel(k, Notification.FLAG_ONGOING_EVENT, NotificationListenerService.REASON_LISTENER_CANCEL);
  }
  @Override public void snoozeNotificationUntilContextFromListener(INotificationListener token, String key, String snoozeCriterionId) {
    snooze(token, key, -1);
  }
  @Override public void snoozeNotificationUntilFromListener(INotificationListener token, String key, long duration) {
    if (duration <= 0) throw new IllegalArgumentException("Invalid snooze duration " + duration);
    snooze(token, key, duration);
  }
  private void snooze(INotificationListener token, String key, long duration) {
    listener(token);
    StatusBarNotification found = null;
    for (StatusBarNotification sbn : NotificationManager.a2w$active()) if (sbn.getKey().equals(key)) found = sbn;
    if (found == null || !found.isClearable()) return;
    final StatusBarNotification s = found;
    if (!NotificationManager.a2w$cancel(key, Notification.FLAG_ONGOING_EVENT | Notification.FLAG_NO_CLEAR, NotificationListenerService.REASON_SNOOZED)) return;
    sSnoozed.put(key, s);
    if (duration > 0) {
      main().postDelayed(() -> {
        if (sSnoozed.remove(key) != null) NotificationManager.a2w$repost(s);
      }, duration);
    }
  }
  @Override public ParceledListSlice getActiveNotificationsFromListener(INotificationListener token, String[] keys, int trim) {
    listener(token);
    List<StatusBarNotification> all = NotificationManager.a2w$active();
    ArrayList<StatusBarNotification> out = new ArrayList<>();
    if (keys == null) {
      for (StatusBarNotification sbn : all) out.add(trimmed(sbn, trim));
    } else {
      for (String k : keys) for (StatusBarNotification sbn : all) if (sbn.getKey().equals(k)) out.add(trimmed(sbn, trim));
    }
    return new ParceledListSlice<>(out);
  }
  @Override public ParceledListSlice getSnoozedNotificationsFromListener(INotificationListener token, int trim) {
    listener(token);
    ArrayList<StatusBarNotification> out = new ArrayList<>();
    for (StatusBarNotification sbn : sSnoozed.values()) out.add(trimmed(sbn, trim));
    return new ParceledListSlice<>(out);
  }
  @Override public void setNotificationsShownFromListener(INotificationListener token, String[] keys) { listener(token); }
  @Override public void setOnNotificationPostedTrimFromListener(INotificationListener token, int trim) { listener(token).trim = trim; }
  @Override public void migrateNotificationFilter(INotificationListener token, int defaultTypes, List<String> disallowedPkgs) { listener(token); }

  @Override public void requestHintsFromListener(INotificationListener token, int hints) {
    listener(token).hints = hints;
    recomputeHints();
  }
  @Override public void clearRequestedListenerHints(INotificationListener token) {
    listener(token).hints = 0;
    recomputeHints();
  }
  @Override public int getHintsFromListener(INotificationListener token) {
    listener(token);
    return sHints;
  }
  @Override public int getInterruptionFilterFromListener(INotificationListener token) {
    listener(token);
    return sInterruptionFilter;
  }
  @Override public void requestInterruptionFilterFromListener(INotificationListener token, int interruptionFilter) {
    listener(token);
    if (interruptionFilter < NotificationManager.INTERRUPTION_FILTER_ALL || interruptionFilter > NotificationManager.INTERRUPTION_FILTER_ALARMS
        || interruptionFilter == sInterruptionFilter) return;
    sInterruptionFilter = interruptionFilter;
    for (Listener l : connected()) {
      try { l.binder.onInterruptionFilterChanged(interruptionFilter); } catch (RemoteException | RuntimeException e) { Log.w(TAG, "filter", e); }
    }
    ctx().sendBroadcast(new Intent(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED).addFlags(Intent.FLAG_RECEIVER_REGISTERED_ONLY));
    for (Listener l : connected()) {
      try { l.binder.onNotificationRankingUpdate(update()); } catch (RemoteException | RuntimeException e) { Log.w(TAG, "ranking", e); }
    }
  }

  /** channels for a companion device's listener: the app has no companion device associations here */
  private static void checkPrivileged(INotificationListener token) {
    listener(token);
    throw new SecurityException("Disallowed call for uid " + android.os.Process.myUid());
  }
  @Override public void updateNotificationChannelFromPrivilegedListener(INotificationListener token, String pkg, UserHandle user, NotificationChannel channel) {
    checkPrivileged(token);
  }
  @Override public ParceledListSlice getNotificationChannelsFromPrivilegedListener(INotificationListener token, String pkg, UserHandle user) {
    checkPrivileged(token);
    return null;
  }
  @Override public ParceledListSlice getNotificationChannelGroupsFromPrivilegedListener(INotificationListener token, String pkg, UserHandle user) {
    checkPrivileged(token);
    return null;
  }

  // condition providers: bound only with notification policy access, which the app has not
  @Override public void requestBindProvider(ComponentName component) { checkOwn(component); }
  @Override public void requestUnbindProvider(IConditionProvider token) { }
  @Override public void notifyConditions(String pkg, IConditionProvider provider, Condition[] conditions) {
    Log.w(TAG, "Ignoring the conditions of an unbound provider of " + pkg);
  }

  // ---------------------------------------------------------------- Settings' notification access screens

  public static boolean isRequest(Intent intent) {
    String a = intent.getAction();
    if (!Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS.equals(a) && !Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS.equals(a)) return false;
    return !installed().isEmpty();
  }

  /**
   * The notification access screen: the app's listeners with switches; a listener's details screen asks to allow
   * its access, or to turn it off when it is on.
   */
  public static void request(final Activity from, Intent intent, final int requestCode) {
    final Context c = from != null ? from : ctx();
    final List<ResolveInfo> infos = installed();
    final Runnable result = () -> {
      if (from != null && requestCode >= 0) {
        main().post(() -> android.app.ActivityHooks.result(from, requestCode, Activity.RESULT_CANCELED, null));
      }
    };
    Context dialogContext = new android.view.ContextThemeWrapper(c.getApplicationContext(), Values.frameworkId("style/Theme.Material.Light.Dialog.Alert"));
    PackageManager pm = c.getPackageManager();
    if (Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS.equals(intent.getAction())) {
      String only = intent.getStringExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME);
      ComponentName oc = only != null ? ComponentName.unflattenFromString(only) : null;
      ResolveInfo detail = null;
      for (ResolveInfo ri : infos) if (name(ri).equals(oc)) detail = ri;
      if (detail == null) {
        Log.w(TAG, "No notification listener " + only + " to show");
        result.run();
        return;
      }
      final ComponentName dc = name(detail);
      final boolean isOn = enabled().contains(dc);
      CharSequence label = detail.loadLabel(pm);
      final boolean[] answered = {false};
      android.app.AlertDialog.Builder b = new android.app.AlertDialog.Builder(dialogContext);
      if (isOn) {
        b.setTitle("Turn off notification access for " + label + "?")
            .setMessage("If you turn off notification access for " + label + ", Do Not Disturb access may also be turned off.")
            .setPositiveButton("Turn off", (d, w) -> { answered[0] = true; disable(dc); result.run(); });
      } else {
        b.setTitle("Allow notification access for " + label + "?")
            .setMessage(label + " will be able to read all notifications, including personal information such as contact names, photos, and "
                + "the text of messages you receive. This app will also be able to snooze or dismiss notifications or take action on "
                + "buttons in notifications, including answering phone calls.\n\nThis will also give the app the ability to turn Do Not "
                + "Disturb on or off and change related settings.")
            .setPositiveButton("Allow", (d, w) -> { answered[0] = true; enable(dc); result.run(); });
      }
      b.setNegativeButton(isOn ? "Cancel" : "Don’t allow", (d, w) -> { if (!answered[0]) { answered[0] = true; result.run(); } })
          .setOnCancelListener(d -> { if (!answered[0]) { answered[0] = true; result.run(); } })
          .show();
      return;
    }
    Set<ComponentName> on = enabled();
    final CharSequence[] labels = new CharSequence[infos.size()];
    final boolean[] checked = new boolean[infos.size()];
    for (int i = 0; i < infos.size(); i++) {
      labels[i] = infos.get(i).loadLabel(pm);
      checked[i] = on.contains(name(infos.get(i)));
    }
    final boolean[] answered = {false};
    new android.app.AlertDialog.Builder(dialogContext)
        .setTitle("Notification read, reply & control")
        .setMultiChoiceItems(labels, checked, (d, which, isChecked) -> checked[which] = isChecked)
        .setPositiveButton("Done", (d, w) -> {
          if (answered[0]) return;
          answered[0] = true;
          Set<ComponentName> s = enabled();
          for (int i = 0; i < infos.size(); i++) {
            if (checked[i]) s.add(name(infos.get(i)));
            else s.remove(name(infos.get(i)));
          }
          write(s);
          sync();
          result.run();
        })
        .setNegativeButton(android.R.string.cancel, (d, w) -> { if (!answered[0]) { answered[0] = true; result.run(); } })
        .setOnCancelListener(d -> { if (!answered[0]) { answered[0] = true; result.run(); } })
        .show();
  }
}
