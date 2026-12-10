package a2w;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.content.res.TypedArray;
import android.content.res.XmlResourceParser;
import android.os.Binder;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.RemoteException;
import android.provider.Settings;
import android.service.dreams.DreamService;
import android.service.dreams.IDreamService;
import android.util.AttributeSet;
import android.util.Log;
import android.util.Xml;
import java.util.ArrayList;
import java.util.List;

/**
 * (not API) The dream manager (DreamManagerService and DreamController's part for the app): the dreams are the app's
 * services that take {@link DreamService#SERVICE_INTERFACE} and require BIND_DREAM_SERVICE; the chosen one is Settings'
 * (Settings.Secure screensaver_components, as on a device), or the app's first. Settings' screen saver screen
 * (ACTION_DREAM_SETTINGS) is a dialog to choose one, open its settings activity and "Start now"; `cmd dreams
 * start-dreaming` and `stop-dreaming` do as the shell's. Dreaming binds the dream with a token of its own, attaches it
 * (its window takes that token) and unbinds it when it finishes or is stopped.
 */
public final class Dreams {
  private static final String TAG = "DreamManager";
  static final String COMPONENTS = "screensaver_components";
  private Dreams() {}

  private static Context ctx() { return ActivityThread.baseContext(); }
  private static Handler main() { return new Handler(Looper.getMainLooper()); }

  /** the dream going on */
  private static ComponentName sDream;
  private static IBinder sToken;
  private static ServiceConnection sConn;
  private static IDreamService sService;

  /** the app's dreams */
  public static List<ComponentName> dreams() {
    ArrayList<ComponentName> out = new ArrayList<>();
    for (ResolveInfo ri : ctx().getPackageManager().queryIntentServices(
        new Intent(DreamService.SERVICE_INTERFACE).setPackage(ctx().getPackageName()), PackageManager.GET_META_DATA)) {
      if (!android.Manifest.permission.BIND_DREAM_SERVICE.equals(ri.serviceInfo.permission)) {
        Log.w(TAG, "Dream " + ri.serviceInfo.name + " is not guarded by " + android.Manifest.permission.BIND_DREAM_SERVICE);
        continue;
      }
      out.add(new ComponentName(ri.serviceInfo.packageName, ri.serviceInfo.name));
    }
    return out;
  }

  /** the chosen dream: Settings', or the app's first */
  public static ComponentName chosen() {
    List<ComponentName> dreams = dreams();
    String s = Settings.Secure.getString(ctx().getContentResolver(), COMPONENTS);
    if (s != null) {
      for (String e : s.split(",")) {
        ComponentName c = ComponentName.unflattenFromString(e.trim());
        if (c != null && dreams.contains(c)) return c;
      }
    }
    return dreams.isEmpty() ? null : dreams.get(0);
  }
  private static void choose(ComponentName c) {
    Settings.runAsSystem(() -> Settings.Secure.putString(ctx().getContentResolver(), COMPONENTS, c.flattenToString()));
  }

  public static synchronized boolean isDreaming() { return sDream != null; }
  /** the window token a dream's window takes */
  public static synchronized boolean isWindowToken(IBinder token) { return token != null && token == sToken; }

  /** dreams the chosen dream (stopping one going on) */
  public static void startDreaming(final boolean preview) {
    final ComponentName dream = chosen();
    if (dream == null) {
      Log.i(TAG, "No dream to start");
      return;
    }
    main().post(() -> {
      stopDreamingNow();
      final IBinder token = new Binder();
      final ServiceConnection conn = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder b) {
          synchronized (Dreams.class) {
            if (sToken != token) return;
            sService = IDreamService.Stub.asInterface(b);
          }
          try {
            sService.attach(token, false, preview, null);
          } catch (RemoteException | RuntimeException e) {
            Log.e(TAG, "The dream " + name.flattenToShortString() + " failed to attach", e);
            stopDreaming();
          }
        }
        @Override public void onServiceDisconnected(ComponentName name) { stopDreaming(); }
        @Override public void onNullBinding(ComponentName name) {
          Log.w(TAG, "The dream " + name.flattenToShortString() + " returned no binder");
          stopDreaming();
        }
      };
      synchronized (Dreams.class) {
        sDream = dream;
        sToken = token;
        sConn = conn;
      }
      Log.i(TAG, "Starting dream " + dream.flattenToShortString() + (preview ? " (preview)" : ""));
      Intent intent = new Intent(DreamService.SERVICE_INTERFACE).setComponent(dream);
      Binder.a2w$asSystem(() -> ActivityThread.bindService(ctx(), intent, conn));
    });
  }

  /** stops the dream going on */
  public static void stopDreaming() { main().post(Dreams::stopDreamingNow); }
  private static void stopDreamingNow() {
    IDreamService service;
    ServiceConnection conn;
    ComponentName dream;
    synchronized (Dreams.class) {
      service = sService;
      conn = sConn;
      dream = sDream;
      sService = null;
      sConn = null;
      sDream = null;
      sToken = null;
    }
    if (dream == null) return;
    Log.i(TAG, "Stopping dream " + dream.flattenToShortString());
    if (service != null) {
      try { service.detach(); } catch (RemoteException | RuntimeException e) { Log.w(TAG, "detach", e); }
    }
    // (unbound after the dream's detach, which it runs on its handler)
    if (conn != null) main().post(() -> ActivityThread.unbindService(conn));
  }

  /** DreamService.finish: the dream ended itself (DreamManager.finishSelf) */
  public static void finished(DreamService dream, IBinder token) {
    synchronized (Dreams.class) {
      if (token == null || token != sToken) return;
    }
    stopDreaming();
  }

  // ---------------------------------------------------------------- Settings' screen saver screen

  public static boolean isRequest(Intent intent) { return Settings.ACTION_DREAM_SETTINGS.equals(intent.getAction()); }

  /** "Screen saver": the app's dreams to choose from, the chosen one's settings, "Start now" */
  public static void request(Activity from, Intent intent, int requestCode) {
    final Context c = new android.view.ContextThemeWrapper((from != null ? from : ctx()).getApplicationContext(),
        Values.frameworkId("style/Theme.Material.Light.Dialog.Alert"));
    final List<ComponentName> dreams = dreams();
    PackageManager pm = c.getPackageManager();
    CharSequence[] labels = new CharSequence[dreams.size()];
    ComponentName current = chosen();
    int checked = -1;
    for (int i = 0; i < labels.length; i++) {
      try {
        labels[i] = pm.getServiceInfo(dreams.get(i), 0).loadLabel(pm);
      } catch (PackageManager.NameNotFoundException e) {
        labels[i] = dreams.get(i).getShortClassName();
      }
      if (dreams.get(i).equals(current)) checked = i;
    }
    final int[] pick = {checked};
    AlertDialog.Builder b = new AlertDialog.Builder(c).setTitle("Screen saver");
    if (labels.length == 0) {
      b.setMessage("No screen savers").setPositiveButton(android.R.string.ok, null).show();
      return;
    }
    b.setSingleChoiceItems(labels, checked, (d, which) -> { pick[0] = which; choose(dreams.get(which)); })
        .setPositiveButton("Start now", (d, w) -> startDreaming(false))
        .setNeutralButton("Settings", (d, w) -> {
          ComponentName s = pick[0] < 0 ? null : settingsActivity(dreams.get(pick[0]));
          if (s != null) ctx().startActivity(new Intent().setComponent(s).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        })
        .setNegativeButton("Done", null)
        .show();
  }

  /** the dream's settings activity (its android.service.dream metadata's settingsActivity) */
  public static ComponentName settingsActivity(ComponentName dream) {
    PackageManager pm = ctx().getPackageManager();
    try {
      ServiceInfo si = pm.getServiceInfo(dream, PackageManager.GET_META_DATA);
      try (XmlResourceParser p = si.loadXmlMetaData(pm, DreamService.DREAM_META_DATA)) {
        if (p == null) return null;
        int type;
        while ((type = p.next()) != XmlResourceParser.END_DOCUMENT && type != XmlResourceParser.START_TAG) { }
        if (!"dream".equals(p.getName())) {
          Log.w(TAG, "Meta-data does not start with dream tag");
          return null;
        }
        AttributeSet attrs = Xml.asAttributeSet(p);
        TypedArray a = pm.getResourcesForApplication(si.applicationInfo).obtainAttributes(attrs, new int[] {android.R.attr.settingsActivity});
        String name = a.getString(0);
        a.recycle();
        if (name == null) return null;
        return name.indexOf('/') < 0 ? new ComponentName(dream.getPackageName(), name) : ComponentName.unflattenFromString(name);
      }
    } catch (Exception e) {
      Log.w(TAG, "Error parsing the dream's metadata", e);
      return null;
    }
  }
}
