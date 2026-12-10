package a2w;

import android.accounts.Account;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.ISyncAdapter;
import android.content.ISyncContext;
import android.content.Intent;
import android.content.PeriodicSync;
import android.content.ServiceConnection;
import android.content.SyncAdapterType;
import android.content.SyncInfo;
import android.content.SyncResult;
import android.content.SyncStatusObserver;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.content.res.XmlResourceParser;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.RemoteException;
import android.util.AttributeSet;
import android.util.Log;
import android.util.Xml;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * SyncManager and SyncStorageEngine in the app's process: the app's sync adapters (services for
 * android.content.SyncAdapter with sync-adapter meta-data), the sync settings of each account and authority (syncable,
 * automatic sync, periodic syncs, the master switch) kept in the page's storage, and the syncs themselves: a request the
 * settings allow (or a manual one) binds the adapter's service and starts the sync through its ISyncAdapter, one at a
 * time per adapter unless it allows parallel syncs, an unknown syncable state gets an initialization sync first, periodic
 * syncs run on timers (at least 15 minutes apart), and status observers hear of settings, pending and active changes.
 */
public final class Syncs {
  private static final String TAG = "SyncManager";
  private static final String STORE = "a2w.sync";
  private static final String NS = "http://schemas.android.com/apk/res/android";
  private static final long MIN_PERIOD_SECONDS = 15 * 60;   // JobInfo.getMinPeriodMillis

  private Syncs() {}

  private static final Object sLock = new Object();
  private static boolean sCallingFromSystem;
  private static List<Object[]> sAdapters;   // {SyncAdapterType, ComponentName}
  private static Boolean sMaster;
  private static LinkedHashMap<String, Auth> sAuthorities;
  private static final ArrayList<Op> sPending = new ArrayList<>();
  private static final ArrayList<Op> sActive = new ArrayList<>();
  private static final ArrayList<Object[]> sObservers = new ArrayList<>();   // {mask, observer}
  private static Handler sHandler;
  private static int sNextAuthorityId = 1;

  /** an account and authority's settings */
  private static final class Auth {
    final Account account;
    final String authority;
    final int id = sNextAuthorityId++;
    int syncable = -1;
    boolean auto;
    final ArrayList<PeriodicSync> periodic = new ArrayList<>();
    final ArrayList<Runnable> timers = new ArrayList<>();

    Auth(Account account, String authority) {
      this.account = account;
      this.authority = authority;
    }
  }

  /** a sync to run or running */
  private static final class Op extends ISyncContext.Stub implements ServiceConnection {
    final Account account;
    final String authority;
    final Bundle extras;
    final SyncAdapterType type;
    final ComponentName component;
    ISyncAdapter adapter;
    long startTime;
    boolean done;

    Op(Account account, String authority, Bundle extras, SyncAdapterType type, ComponentName component) {
      this.account = account;
      this.authority = authority;
      this.extras = extras;
      this.type = type;
      this.component = component;
    }

    @Override public void sendHeartbeat() { }

    @Override public void onFinished(SyncResult result) { handler().post(() -> finished(this, result)); }

    @Override public void onServiceConnected(ComponentName name, IBinder service) {
      adapter = ISyncAdapter.Stub.asInterface(service);
      if (adapter == null) { finished(this, null); return; }
      sCallingFromSystem = true;
      try {
        adapter.startSync(this, authority, account, extras);
      } catch (RemoteException e) {
        finished(this, null);
      } finally {
        sCallingFromSystem = false;
      }
    }

    @Override public void onServiceDisconnected(ComponentName name) { finished(this, null); }

    boolean matches(Account a, String auth) {
      return (a == null || a.equals(account)) && (auth == null || auth.equals(authority));
    }
  }

  /** the caller of a sync adapter's ISyncAdapter is the system: the runtime's sync manager */
  public static boolean callingFromSystem() { return sCallingFromSystem; }

  private static Handler handler() {
    synchronized (sLock) {
      if (sHandler == null) sHandler = new Handler(Looper.getMainLooper());
      return sHandler;
    }
  }

  private static Context context() {
    Context c = ActivityThread.application();
    if (c == null) throw new IllegalStateException("no application");
    return c;
  }

  // ---------------------------------------------------------------- adapters

  private static List<Object[]> adapters() {
    synchronized (sLock) {
      if (sAdapters != null) return sAdapters;
      sAdapters = new ArrayList<>();
      try {
        Context c = context();
        PackageManager pm = c.getPackageManager();
        for (ResolveInfo ri : pm.queryIntentServices(new Intent("android.content.SyncAdapter"), PackageManager.GET_META_DATA)) {
          ServiceInfo si = ri.serviceInfo;
          if (si == null) continue;
          SyncAdapterType t = parse(c, pm, si);
          if (t != null) sAdapters.add(new Object[] {t, new ComponentName(si.packageName, si.name)});
        }
      } catch (Exception e) {
        Log.w(TAG, "sync adapters", e);
      }
      return sAdapters;
    }
  }

  /** SyncAdaptersCache.parseServiceAttributes over the service's sync-adapter meta-data */
  private static SyncAdapterType parse(Context c, PackageManager pm, ServiceInfo si) throws Exception {
    XmlResourceParser parser = si.loadXmlMetaData(pm, "android.content.SyncAdapter");
    if (parser == null) return null;
    try {
      int type;
      while ((type = parser.next()) != XmlResourceParser.END_DOCUMENT && type != XmlResourceParser.START_TAG) { }
      if (type != XmlResourceParser.START_TAG || !"sync-adapter".equals(parser.getName())) {
        Log.w(TAG, "Meta-data does not start with sync-adapter tag");
        return null;
      }
      AttributeSet attrs = Xml.asAttributeSet(parser);
      String authority = string(c, attrs, "contentAuthority"), accountType = string(c, attrs, "accountType");
      if (authority == null || accountType == null || authority.isEmpty() || accountType.isEmpty()) return null;
      return new SyncAdapterType(authority, accountType, attrs.getAttributeBooleanValue(NS, "userVisible", true),
          attrs.getAttributeBooleanValue(NS, "supportsUploading", true), attrs.getAttributeBooleanValue(NS, "isAlwaysSyncable", false),
          attrs.getAttributeBooleanValue(NS, "allowParallelSyncs", false), attrs.getAttributeValue(NS, "settingsActivity"), si.packageName);
    } finally {
      parser.close();
    }
  }

  private static String string(Context c, AttributeSet attrs, String name) {
    int id = attrs.getAttributeResourceValue(NS, name, 0);
    if (id != 0) {
      try { return c.getResources().getString(id); } catch (RuntimeException e) { return null; }
    }
    return attrs.getAttributeValue(NS, name);
  }

  private static Object[] adapter(String authority, String accountType) {
    for (Object[] a : adapters()) {
      SyncAdapterType t = (SyncAdapterType) a[0];
      if (t.authority.equals(authority) && t.accountType.equals(accountType)) return a;
    }
    return null;
  }

  public static SyncAdapterType[] getSyncAdapterTypes() {
    List<Object[]> l = adapters();
    SyncAdapterType[] out = new SyncAdapterType[l.size()];
    for (int i = 0; i < out.length; i++) out[i] = (SyncAdapterType) l.get(i)[0];
    return out;
  }

  // ---------------------------------------------------------------- settings

  private static String key(Account a, String authority) { return a.type + "\u0000" + a.name + "\u0000" + authority; }

  private static LinkedHashMap<String, Auth> authorities() {
    synchronized (sLock) {
      if (sAuthorities != null) return sAuthorities;
      sAuthorities = new LinkedHashMap<>();
      String json = Host.prefsLoad(STORE);
      if (json != null && !json.isEmpty()) {
        try {
          org.json.JSONObject root = new org.json.JSONObject(json);
          sMaster = root.optBoolean("master", true);
          org.json.JSONArray a = root.optJSONArray("authorities");
          for (int i = 0; a != null && i < a.length(); i++) {
            org.json.JSONObject o = a.getJSONObject(i);
            Auth au = new Auth(new Account(o.getString("name"), o.getString("type")), o.getString("authority"));
            au.syncable = o.optInt("syncable", -1);
            au.auto = o.optBoolean("auto", false);
            org.json.JSONArray p = o.optJSONArray("periodic");
            for (int k = 0; p != null && k < p.length(); k++) {
              org.json.JSONObject ps = p.getJSONObject(k);
              au.periodic.add(new PeriodicSync(au.account, au.authority, bundle(ps.optJSONObject("extras")), ps.getLong("period"),
                  ps.optLong("flex", 0)));
            }
            sAuthorities.put(key(au.account, au.authority), au);
          }
        } catch (Exception e) {
          Log.w(TAG, "sync settings not read", e);
        }
      }
      for (Auth au : sAuthorities.values()) for (PeriodicSync ps : au.periodic) schedulePeriodic(au, ps);
      return sAuthorities;
    }
  }

  private static Bundle bundle(org.json.JSONObject o) throws org.json.JSONException {
    Bundle b = new Bundle();
    if (o == null) return b;
    for (Iterator<String> it = o.keys(); it.hasNext(); ) {
      String k = it.next();
      org.json.JSONArray v = o.getJSONArray(k);
      String t = v.getString(0);
      switch (t) {
        case "s": b.putString(k, v.getString(1)); break;
        case "b": b.putBoolean(k, v.getBoolean(1)); break;
        case "i": b.putInt(k, v.getInt(1)); break;
        case "l": b.putLong(k, v.getLong(1)); break;
        case "d": b.putDouble(k, v.getDouble(1)); break;
        case "f": b.putFloat(k, (float) v.getDouble(1)); break;
        default: break;
      }
    }
    return b;
  }

  private static org.json.JSONObject json(Bundle b) throws org.json.JSONException {
    org.json.JSONObject o = new org.json.JSONObject();
    for (String k : b.keySet()) {
      Object v = b.get(k);
      String t = v instanceof String ? "s" : v instanceof Boolean ? "b" : v instanceof Integer ? "i" : v instanceof Long ? "l"
          : v instanceof Double ? "d" : v instanceof Float ? "f" : null;
      if (t != null) o.put(k, new org.json.JSONArray().put(t).put(v));
    }
    return o;
  }

  private static void save() {
    try {
      org.json.JSONObject root = new org.json.JSONObject();
      org.json.JSONArray a = new org.json.JSONArray();
      synchronized (sLock) {
        root.put("master", getMasterSyncAutomatically());
        for (Auth au : authorities().values()) {
          org.json.JSONObject o = new org.json.JSONObject();
          o.put("name", au.account.name).put("type", au.account.type).put("authority", au.authority)
              .put("syncable", au.syncable).put("auto", au.auto);
          org.json.JSONArray p = new org.json.JSONArray();
          for (PeriodicSync ps : au.periodic) {
            p.put(new org.json.JSONObject().put("extras", json(ps.extras)).put("period", ps.period).put("flex", ps.flexTime));
          }
          o.put("periodic", p);
          a.put(o);
        }
      }
      root.put("authorities", a);
      Host.prefsSave(STORE, root.toString());
    } catch (Exception e) {
      Log.w(TAG, "sync settings not saved", e);
    }
  }

  private static Auth auth(Account account, String authority, boolean create) {
    synchronized (sLock) {
      String k = key(account, authority);
      Auth au = authorities().get(k);
      if (au == null && create) {
        au = new Auth(account, authority);
        authorities().put(k, au);
      }
      return au;
    }
  }

  public static boolean getMasterSyncAutomatically() {
    synchronized (sLock) {
      authorities();
      return sMaster == null || sMaster;
    }
  }

  public static void setMasterSyncAutomatically(boolean sync) {
    boolean was;
    synchronized (sLock) {
      was = getMasterSyncAutomatically();
      sMaster = sync;
    }
    if (was == sync) return;
    save();
    if (sync) {
      for (Auth au : new ArrayList<>(authorities().values())) if (au.auto) schedule(au.account, au.authority, new Bundle());
    }
    report(ContentResolver.SYNC_OBSERVER_TYPE_SETTINGS);
  }

  public static boolean getSyncAutomatically(Account account, String authority) {
    Auth au = auth(account, authority, false);
    return au != null && au.auto;
  }

  public static void setSyncAutomatically(Account account, String authority, boolean sync) {
    Auth au = auth(account, authority, true);
    if (au.auto == sync) return;
    au.auto = sync;
    save();
    if (sync) schedule(account, authority, new Bundle());
    report(ContentResolver.SYNC_OBSERVER_TYPE_SETTINGS);
  }

  public static int getIsSyncable(Account account, String authority) {
    if (adapter(authority, account.type) == null) return 0;
    Auth au = auth(account, authority, false);
    return au == null ? -1 : au.syncable;
  }

  public static void setIsSyncable(Account account, String authority, int syncable) {
    if (syncable < -1) syncable = -1;
    else if (syncable > 1) syncable = 1;
    Auth au = auth(account, authority, true);
    int old = au.syncable;
    if (old == syncable) return;
    au.syncable = syncable;
    save();
    if (old <= 0 && syncable > 0) schedule(account, authority, new Bundle());
    report(ContentResolver.SYNC_OBSERVER_TYPE_SETTINGS);
  }

  // ---------------------------------------------------------------- periodic syncs

  public static void addPeriodicSync(Account account, String authority, Bundle extras, long pollFrequency) {
    if (pollFrequency < MIN_PERIOD_SECONDS) {
      Log.w(TAG, "Requested poll frequency of " + pollFrequency + " seconds being rounded up to " + MIN_PERIOD_SECONDS + "s.");
      pollFrequency = MIN_PERIOD_SECONDS;
    }
    long flex = Math.max((long) (pollFrequency * 0.04), 5);   // SyncStorageEngine.calculateDefaultFlexTime: 4% (at least 5 s)
    Auth au = auth(account, authority, true);
    synchronized (sLock) {
      for (Iterator<PeriodicSync> it = au.periodic.iterator(); it.hasNext(); ) {
        PeriodicSync ps = it.next();
        if (PeriodicSync.syncExtrasEquals(ps.extras, extras)) it.remove();
      }
      PeriodicSync ps = new PeriodicSync(account, authority, new Bundle(extras), pollFrequency, flex);
      au.periodic.add(ps);
      rescheduleTimers(au);
    }
    save();
  }

  public static void removePeriodicSync(Account account, String authority, Bundle extras) {
    Auth au = auth(account, authority, false);
    if (au == null) return;
    synchronized (sLock) {
      au.periodic.removeIf(ps -> PeriodicSync.syncExtrasEquals(ps.extras, extras));
      rescheduleTimers(au);
    }
    save();
  }

  public static List<PeriodicSync> getPeriodicSyncs(Account account, String authority) {
    ArrayList<PeriodicSync> out = new ArrayList<>();
    Auth au = auth(account, authority, false);
    if (au != null) synchronized (sLock) { for (PeriodicSync ps : au.periodic) out.add(new PeriodicSync(ps)); }
    return out;
  }

  private static void rescheduleTimers(Auth au) {
    for (Runnable r : au.timers) handler().removeCallbacks(r);
    au.timers.clear();
    for (PeriodicSync ps : au.periodic) schedulePeriodic(au, ps);
  }

  private static void schedulePeriodic(final Auth au, final PeriodicSync ps) {
    final long period = ps.period * 1000;
    Runnable r = new Runnable() {
      @Override public void run() {
        if (!au.periodic.contains(ps)) return;
        schedule(au.account, au.authority, new Bundle(ps.extras));
        handler().postDelayed(this, period);
      }
    };
    au.timers.add(r);
    handler().postDelayed(r, period);
  }

  // ---------------------------------------------------------------- requests

  private static Account[] accounts(String accountType) {
    try {
      return Accounts.service().getAccountsAsUser(accountType, 0, Res.pkg());
    } catch (RemoteException e) {
      return new Account[0];
    }
  }

  /** ContentResolver.requestSync: what the settings allow (or a manual request) is queued */
  public static void requestSync(Account account, String authority, Bundle extras) {
    if (extras == null) throw new IllegalArgumentException("Must call requestSync with a non-null extras bundle.");
    ContentResolver.validateSyncExtrasBundle(extras);
    schedule(account, authority, new Bundle(extras));
  }

  /** SyncManager.scheduleSync over the app's adapters */
  private static void schedule(Account requested, String authority, Bundle extras) {
    boolean manual = extras.getBoolean(ContentResolver.SYNC_EXTRAS_MANUAL, false);
    boolean ignoreSettings = manual || extras.getBoolean(ContentResolver.SYNC_EXTRAS_IGNORE_SETTINGS, false);
    boolean upload = extras.getBoolean(ContentResolver.SYNC_EXTRAS_UPLOAD, false);
    boolean changed = false;
    for (Object[] a : new ArrayList<>(adapters())) {
      SyncAdapterType t = (SyncAdapterType) a[0];
      if (authority != null && !authority.equals(t.authority)) continue;
      if (requested != null && !requested.type.equals(t.accountType)) continue;
      if (upload && !t.supportsUploading()) continue;
      for (Account account : accounts(t.accountType)) {
        if (requested != null && !requested.equals(account)) continue;
        int syncable = getIsSyncable(account, t.authority);
        if (syncable < 0 && t.isAlwaysSyncable()) {
          Auth au = auth(account, t.authority, true);
          au.syncable = 1;
          save();
          syncable = 1;
        }
        if (syncable == 0) continue;
        Bundle opExtras = new Bundle(extras);
        if (syncable < 0) {
          // an initialization sync: the adapter says whether it syncs this account
          opExtras = new Bundle();
          opExtras.putBoolean(ContentResolver.SYNC_EXTRAS_INITIALIZE, true);
        } else if (!ignoreSettings && (!getMasterSyncAutomatically() || !getSyncAutomatically(account, t.authority))) {
          continue;
        }
        synchronized (sLock) {
          boolean dup = false;
          for (Op p : sPending) {
            if (p.account.equals(account) && p.authority.equals(t.authority) && PeriodicSync.syncExtrasEquals(p.extras, opExtras)) dup = true;
          }
          if (!dup) {
            sPending.add(new Op(account, t.authority, opExtras, t, (ComponentName) a[1]));
            changed = true;
          }
        }
      }
    }
    if (changed) {
      report(ContentResolver.SYNC_OBSERVER_TYPE_PENDING);
      handler().post(Syncs::dispatch);
    }
  }

  /** start what can start: one sync per adapter at a time unless it allows parallel syncs (then one per account) */
  private static void dispatch() {
    ArrayList<Op> start = new ArrayList<>();
    synchronized (sLock) {
      for (Iterator<Op> it = sPending.iterator(); it.hasNext(); ) {
        Op p = it.next();
        boolean busy = false;
        for (Op a : sActive) {
          if (a.component.equals(p.component) && (!p.type.allowParallelSyncs() || a.account.equals(p.account))) busy = true;
        }
        for (Op s : start) {
          if (s.component.equals(p.component) && (!p.type.allowParallelSyncs() || s.account.equals(p.account))) busy = true;
        }
        if (busy) continue;
        it.remove();
        start.add(p);
      }
      sActive.addAll(start);
    }
    if (start.isEmpty()) return;
    for (Op op : start) {
      op.startTime = System.currentTimeMillis();
      boolean bound;
      try {
        bound = context().bindService(new Intent("android.content.SyncAdapter").setComponent(op.component), op, Context.BIND_AUTO_CREATE);
      } catch (RuntimeException e) {
        bound = false;
      }
      if (!bound) {
        Log.w(TAG, "bind attempt failed for " + op.component);
        finished(op, null);
      }
    }
    report(ContentResolver.SYNC_OBSERVER_TYPE_ACTIVE | ContentResolver.SYNC_OBSERVER_TYPE_PENDING);
  }

  private static void finished(Op op, SyncResult result) {
    synchronized (sLock) {
      if (op.done) return;
      op.done = true;
      sActive.remove(op);
    }
    try { context().unbindService(op); } catch (RuntimeException e) { /* not bound */ }
    if (result != null && result.hasError()) Log.i(TAG, "sync of " + op.authority + " for " + op.account + " failed: " + result);
    report(ContentResolver.SYNC_OBSERVER_TYPE_ACTIVE);
    handler().post(Syncs::dispatch);
  }

  /** ContentResolver.cancelSync: pending syncs go, running ones are told to stop */
  public static void cancelSync(Account account, String authority) {
    ArrayList<Op> cancel = new ArrayList<>();
    boolean pending;
    synchronized (sLock) {
      pending = sPending.removeIf(p -> p.matches(account, authority));
      for (Op a : sActive) if (a.matches(account, authority)) cancel.add(a);
    }
    for (Op op : cancel) {
      if (op.adapter != null) {
        sCallingFromSystem = true;
        try { op.adapter.cancelSync(op); } catch (RemoteException e) { /* in process */ } finally { sCallingFromSystem = false; }
      }
      finished(op, null);
    }
    if (pending) report(ContentResolver.SYNC_OBSERVER_TYPE_PENDING);
  }

  public static boolean isSyncActive(Account account, String authority) {
    synchronized (sLock) {
      for (Op a : sActive) if (a.matches(account, authority)) return true;
    }
    return false;
  }

  public static boolean isSyncPending(Account account, String authority) {
    synchronized (sLock) {
      for (Op p : sPending) if (p.matches(account, authority)) return true;
    }
    return false;
  }

  public static List<SyncInfo> getCurrentSyncs() {
    ArrayList<SyncInfo> out = new ArrayList<>();
    synchronized (sLock) {
      for (Op a : sActive) {
        Auth au = auth(a.account, a.authority, true);
        out.add(new SyncInfo(au.id, a.account, a.authority, a.startTime));
      }
    }
    return out;
  }

  // ---------------------------------------------------------------- status observers

  public static Object addStatusChangeListener(int mask, SyncStatusObserver callback) {
    if (callback == null) throw new IllegalArgumentException("you passed in a null callback");
    Object[] handle = {mask, callback};
    synchronized (sObservers) { sObservers.add(handle); }
    return handle;
  }

  public static void removeStatusChangeListener(Object handle) {
    if (handle == null) throw new IllegalArgumentException("you passed in a null handle");
    synchronized (sObservers) { sObservers.remove(handle); }
  }

  private static void report(int which) {
    ArrayList<Object[]> l;
    synchronized (sObservers) { l = new ArrayList<>(sObservers); }
    for (Object[] o : l) {
      int mask = (Integer) o[0];
      if ((mask & which) == 0) continue;
      SyncStatusObserver obs = (SyncStatusObserver) o[1];
      handler().post(() -> obs.onStatusChanged(which));
    }
  }

  /** ContentResolver.notifyChange with syncToNetwork: an upload sync of the authority's adapters */
  public static void contentChanged(String authority) {
    if (authority == null) return;
    boolean any = false;
    for (Object[] a : adapters()) if (((SyncAdapterType) a[0]).authority.equals(authority)) any = true;
    if (!any) return;
    Bundle extras = new Bundle();
    extras.putBoolean(ContentResolver.SYNC_EXTRAS_UPLOAD, true);
    schedule(null, authority, extras);
  }

  /** for tests of the runtime's state: the settings and syncs forgotten */
  static void reset() {
    synchronized (sLock) {
      sAuthorities = null;
      sMaster = null;
      sPending.clear();
    }
  }

  static Map<String, Integer> debug() {
    LinkedHashMap<String, Integer> m = new LinkedHashMap<>();
    synchronized (sLock) {
      m.put("pending", sPending.size());
      m.put("active", sActive.size());
    }
    return m;
  }
}
