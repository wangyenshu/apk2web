package a2w;

import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.graphics.drawable.Icon;
import android.os.Binder;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Parcel;
import android.os.RemoteException;
import android.provider.Settings;
import android.service.quicksettings.IQSService;
import android.service.quicksettings.IQSTileService;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.util.Log;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * (not API) SystemUI's quick settings tiles for the app (TileServices, CustomTile, TileLifecycleManager): the added
 * tiles are the "custom(...)" entries of Settings.Secure sysui_qs_tiles, as on a device; a tile's service is bound with
 * this IQSService and the tile's token, told it was added or removed, and listens while the shade shows it (an active
 * tile also when it asks with requestListeningState, for a few seconds). Clicks go to the service, or start the tile's
 * activityLaunchForClick; there is no keyguard, so unlockAndRun runs at once.
 */
public final class QsService extends IQSService.Stub {
  private static final String TAG = "QsService";
  static final String SETTING = "sysui_qs_tiles";
  /** how long an active tile listens after requestListeningState */
  static final long REQUEST_LISTENING_MS = 5000;
  private static QsService sInstance;
  public static synchronized QsService get() {
    if (sInstance == null) sInstance = new QsService();
    return sInstance;
  }
  private QsService() {}

  private static Context ctx() { return ActivityThread.baseContext(); }
  private static Handler main() { return new Handler(Looper.getMainLooper()); }

  /** a tile: its service, the token its calls carry, its state as the service last updated it */
  static final class Record {
    final ComponentName component;
    final IBinder token = new Binder();
    Tile tile;
    boolean active, toggleable;
    ServiceConnection conn;
    IQSTileService binder;
    final ArrayList<Runnable> pending = new ArrayList<>();
    boolean listening, shadeListening, requestListening;
    Runnable stopRequest;
    Record(ComponentName component) { this.component = component; }
  }
  private final LinkedHashMap<IBinder, Record> mRecords = new LinkedHashMap<>();

  // ---------------------------------------------------------------- the app's tile services and the added tiles

  /** the app's tile services: ACTION_QS_TILE, guarded by BIND_QUICK_SETTINGS_TILE */
  public static List<ComponentName> tileServices() {
    ArrayList<ComponentName> out = new ArrayList<>();
    for (ResolveInfo ri : ctx().getPackageManager().queryIntentServices(
        new Intent(TileService.ACTION_QS_TILE).setPackage(ctx().getPackageName()), PackageManager.GET_META_DATA)) {
      if (!android.Manifest.permission.BIND_QUICK_SETTINGS_TILE.equals(ri.serviceInfo.permission)) continue;
      out.add(new ComponentName(ri.serviceInfo.packageName, ri.serviceInfo.name));
    }
    return out;
  }
  private static String spec(ComponentName c) { return "custom(" + c.flattenToShortString() + ")"; }

  /** the added tiles, in the setting's order (those still the app's tile services) */
  public synchronized List<ComponentName> added() {
    ArrayList<ComponentName> out = new ArrayList<>();
    String s = Settings.Secure.getString(ctx().getContentResolver(), SETTING);
    if (s == null || s.isEmpty()) return out;
    List<ComponentName> services = tileServices();
    for (String e : s.split(",")) {
      if (!e.startsWith("custom(") || !e.endsWith(")")) continue;
      ComponentName c = ComponentName.unflattenFromString(e.substring(7, e.length() - 1));
      if (c != null && services.contains(c) && !out.contains(c)) out.add(c);
    }
    return out;
  }
  public synchronized boolean isAdded(ComponentName c) { return added().contains(c); }

  private synchronized void writeAdded(List<ComponentName> l) {
    StringBuilder b = new StringBuilder();
    String old = Settings.Secure.getString(ctx().getContentResolver(), SETTING);
    if (old != null) {   // (other entries, as SystemUI's own tiles, are kept)
      for (String e : old.split(",")) if (!e.isEmpty() && !e.startsWith("custom(")) b.append(b.length() > 0 ? "," : "").append(e);
    }
    for (ComponentName c : l) b.append(b.length() > 0 ? "," : "").append(spec(c));
    Settings.runAsSystem(() -> Settings.Secure.putString(ctx().getContentResolver(), SETTING, b.toString()));
  }

  /** adds a tile: the service is told (onTileAdded) */
  public void add(ComponentName c) {
    List<ComponentName> l = added();
    if (l.contains(c)) return;
    l.add(c);
    writeAdded(l);
    Record r = record(c);
    with(r, b -> b.onTileAdded());
    release(r);
    Shade.refresh();
  }
  /** removes a tile: the service is told (onTileRemoved) and unbound */
  public void remove(ComponentName c) {
    List<ComponentName> l = added();
    if (!l.remove(c)) return;
    writeAdded(l);
    Record r = recordOf(c);
    if (r == null) r = record(c);
    r.shadeListening = false;
    r.requestListening = false;
    final Record rec = r;
    with(rec, b -> b.onTileRemoved());
    rec.listening = false;
    main().postDelayed(() -> {
      if (isAdded(rec.component)) return;   // (added again meanwhile)
      unbind(rec);
      synchronized (this) { mRecords.remove(rec.token); }
    }, UNBIND_DELAY_MS);
    Shade.refresh();
  }

  /** the record of an added tile (made with its default tile: the service's label and icon) */
  synchronized Record record(ComponentName c) {
    Record r = recordOf(c);
    if (r != null) return r;
    r = new Record(c);
    Tile t = new Tile();
    try {
      ServiceInfo si = ctx().getPackageManager().getServiceInfo(c, PackageManager.GET_META_DATA);
      t.setLabel(si.loadLabel(ctx().getPackageManager()));
      int icon = si.getIconResource();
      if (icon != 0) t.setIcon(Icon.createWithResource(c.getPackageName(), icon));
      r.active = si.metaData != null && si.metaData.getBoolean(TileService.META_DATA_ACTIVE_TILE, false);
      r.toggleable = si.metaData != null && si.metaData.getBoolean(TileService.META_DATA_TOGGLEABLE_TILE, false);
    } catch (PackageManager.NameNotFoundException e) {
      t.setLabel(c.getShortClassName());
    }
    r.tile = t;
    mRecords.put(r.token, r);
    return r;
  }
  synchronized Record recordOf(ComponentName c) {
    for (Record r : mRecords.values()) if (r.component.equals(c)) return r;
    return null;
  }
  /** the shade's tiles: the added ones' records */
  synchronized List<Record> tiles() {
    ArrayList<Record> out = new ArrayList<>();
    for (ComponentName c : added()) out.add(record(c));
    return out;
  }

  // ---------------------------------------------------------------- binding (TileLifecycleManager)

  interface Call { void run(IQSTileService b) throws RemoteException; }

  /** runs once the tile's service is bound */
  void with(final Record r, final Call call) {
    Runnable run = () -> {
      if (r.binder == null) return;
      try { call.run(r.binder); } catch (RemoteException | RuntimeException e) { Log.w(TAG, "tile " + r.component.flattenToShortString(), e); }
    };
    if (r.binder != null) { run.run(); return; }
    r.pending.add(run);
    if (r.conn != null) return;
    r.conn = new ServiceConnection() {
      @Override public void onServiceConnected(ComponentName name, IBinder b) {
        r.binder = IQSTileService.Stub.asInterface(b);
        ArrayList<Runnable> l = new ArrayList<>(r.pending);
        r.pending.clear();
        for (Runnable p : l) p.run();
      }
      @Override public void onServiceDisconnected(ComponentName name) { r.binder = null; }
      @Override public void onNullBinding(ComponentName name) {
        Log.w(TAG, "Tile service " + name.flattenToShortString() + " returned no binder");
        r.pending.clear();
      }
    };
    Bundle extras = new Bundle();
    extras.putBinder(TileService.EXTRA_SERVICE, this);
    extras.putBinder(TileService.EXTRA_TOKEN, r.token);
    Intent intent = new Intent(TileService.ACTION_QS_TILE).setComponent(r.component).putExtras(extras);
    Binder.a2w$asSystem(() -> ActivityThread.bindService(ctx(), intent, r.conn));
  }
  private void unbind(Record r) {
    if (r.conn != null) ActivityThread.unbindService(r.conn);
    r.conn = null;
    r.binder = null;
    r.pending.clear();
  }
  /** unbinds a tile nothing listens to, a while after the calls the service has queued (as SystemUI keeps it bound) */
  void release(final Record r) {
    main().postDelayed(() -> { if (!r.shadeListening && !r.requestListening && !r.listening) unbind(r); }, UNBIND_DELAY_MS);
  }
  static final long UNBIND_DELAY_MS = 1000;
  private void updateListening(Record r) {
    boolean want = r.shadeListening || r.requestListening;
    if (want == r.listening) return;
    r.listening = want;
    if (want) with(r, b -> b.onStartListening());
    else {
      with(r, b -> b.onStopListening());
      release(r);
    }
  }
  /** the shade shows (or hides) the tiles */
  void setShadeListening(boolean listening) {
    for (Record r : tiles()) {
      r.shadeListening = listening;
      updateListening(r);
    }
  }
  /** StatusBarManager.requestTileServiceListeningState: an added active tile listens for a while */
  public void requestListening(ComponentName c) {
    if (!isAdded(c)) {
      Log.w(TAG, "Tile " + c.flattenToShortString() + " is not added: not listening");
      return;
    }
    final Record r = record(c);
    if (!r.active) {
      Log.w(TAG, "Tile " + c.flattenToShortString() + " is not an active tile: not listening");
      return;
    }
    main().post(() -> {
      r.requestListening = true;
      updateListening(r);
      if (r.stopRequest != null) main().removeCallbacks(r.stopRequest);
      r.stopRequest = () -> { r.requestListening = false; r.stopRequest = null; updateListening(r); };
      main().postDelayed(r.stopRequest, REQUEST_LISTENING_MS);
    });
  }

  /** a tap on a tile in the shade */
  void click(Record r, IBinder windowToken) {
    Tile t = r.tile;
    if (t.getState() == Tile.STATE_UNAVAILABLE) return;
    PendingIntent launch = t.getActivityLaunchForClick();
    if (launch != null) {
      startActivity(r.token, launch);
      return;
    }
    with(r, b -> b.onClick(windowToken));
  }
  /** a long press: the app's tile preferences activity, or the app's details */
  void longClick(Record r) {
    Intent prefs = new Intent(TileService.ACTION_QS_TILE_PREFERENCES).setPackage(r.component.getPackageName())
        .putExtra(Intent.EXTRA_COMPONENT_NAME, r.component).putExtra(TileService.EXTRA_STATE, r.tile.getState())
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    if (ctx().getPackageManager().resolveActivity(prefs, 0) == null) {
      prefs = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", r.component.getPackageName(), null))
          .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }
    Shade.collapse();
    ctx().startActivity(prefs);
  }

  private static Tile copy(Tile t) {
    Parcel p = Parcel.obtain();
    try {
      t.writeToParcel(p, 0);
      p.setDataPosition(0);
      return Tile.CREATOR.createFromParcel(p);
    } finally {
      p.recycle();
    }
  }
  private synchronized Record byToken(IBinder token) {
    Record r = mRecords.get(token);
    if (r == null) throw new SecurityException("Couldn't find tile for " + token);
    return r;
  }

  // ---------------------------------------------------------------- IQSService (what the tile's service calls)

  @Override public Tile getTile(IBinder token) {
    Record r = byToken(token);
    return copy(r.tile);   // (a binder call: the service gets a copy)
  }
  @Override public void updateQsTile(Tile tile, IBinder token) {
    Record r = byToken(token);
    r.tile = copy(tile);
    Shade.refresh();
  }
  @Override public void updateStatusIcon(IBinder token, Icon icon, String contentDescription) {
    byToken(token);
    Log.i(TAG, "status icon " + (icon == null ? "hidden" : "shown") + (contentDescription != null ? ": " + contentDescription : ""));
  }
  @Override public void onShowDialog(IBinder token) { byToken(token); }
  @Override public void onDialogHidden(IBinder token) { byToken(token); Shade.collapse(); }
  @Override public void onStartActivity(IBinder token) { byToken(token); Shade.collapse(); }
  @Override public void startActivity(IBinder token, PendingIntent pendingIntent) {
    byToken(token);
    Shade.collapse();
    try {
      pendingIntent.send(ctx(), 0, null);
    } catch (PendingIntent.CanceledException e) {
      Log.w(TAG, "tile activity: " + e);
    }
  }
  /** no keyguard here */
  @Override public boolean isLocked() { return false; }
  @Override public boolean isSecure() { return false; }
  @Override public void startUnlockAndRun(IBinder token) {
    Record r = byToken(token);
    with(r, b -> b.onUnlockComplete());
  }
  @Override public void onStartSuccessful(IBinder token) { byToken(token); }
}
