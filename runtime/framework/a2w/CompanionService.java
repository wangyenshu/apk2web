package a2w;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.companion.AssociationInfo;
import android.companion.AssociationRequest;
import android.companion.CompanionDeviceManager;
import android.companion.CompanionException;
import android.companion.DeviceNotAssociatedException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentSender;
import android.os.Handler;
import android.os.Looper;
import android.os.OutcomeReceiver;
import android.os.Parcel;
import android.provider.Settings;
import android.util.Log;
import java.io.File;
import a2w.jdk.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Executor;

/**
 * (not API) The companion device manager service (CompanionDeviceManagerService and its CompanionDeviceManager
 * activity): the associations the user approved, kept with the device's other system data. The page has no Bluetooth
 * or Wi-Fi scanning, so a request for a device looks for one in vain and times out (or is canceled); a self-managed
 * request, which names its device itself, gets the confirmation dialog and, approved, an association.
 */
public final class CompanionService {
  private static final String TAG = "CompanionService";
  public static final String PACKAGE = "com.android.companiondevicemanager";
  public static final String ACTIVITY = PACKAGE + ".CompanionAssociationActivity";
  public static final String PERMISSION_ACTIVITY = PACKAGE + ".PermissionTransferActivity";
  private static final String EXTRA_REQUEST = "a2w.companion.REQUEST";
  private static final String EXTRA_CANCEL = "a2w.companion.CANCEL";
  private static final String EXTRA_ASSOCIATION_ID = "a2w.companion.ASSOCIATION_ID";
  /** CompanionDeviceDiscoveryService's discovery time limit */
  static long DISCOVERY_TIMEOUT_MS = 20_000;

  private CompanionService() {}
  private static Context ctx() { return ActivityThread.baseContext(); }

  // ---------------------------------------------------------------- the store
  private static final ArrayList<AssociationInfo> sAssociations = new ArrayList<>();
  private static final ArrayList<Integer> sConsented = new ArrayList<>();
  private static boolean sLoaded;
  private static File file() { return new File(new File(android.os.Environment.getDataDirectory(), "system_de/0/companion"), "associations"); }
  private static synchronized void ensureLoaded() {
    if (sLoaded) return;
    sLoaded = true;
    File f = file();
    if (!f.exists()) return;
    Parcel p = Parcel.obtain();
    try (FileInputStream in = new FileInputStream(f)) {
      byte[] b = in.readAllBytes();
      p.unmarshall(b, 0, b.length);
      p.setDataPosition(0);
      if (p.readInt() != 1) return;
      int n = p.readInt();
      for (int i = 0; i < n; i++) sAssociations.add(AssociationInfo.CREATOR.createFromParcel(p));
      n = p.readInt();
      for (int i = 0; i < n; i++) sConsented.add(p.readInt());
    } catch (IOException | RuntimeException e) {
      Log.w(TAG, "Unable to read the companion associations", e);
    } finally {
      p.recycle();
    }
  }
  private static synchronized void save() {
    Parcel p = Parcel.obtain();
    try {
      p.writeInt(1);
      p.writeInt(sAssociations.size());
      for (AssociationInfo a : sAssociations) a.writeToParcel(p, 0);
      p.writeInt(sConsented.size());
      for (int id : sConsented) p.writeInt(id);
      File f = file();
      File dir = f.getParentFile();
      if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("can't create " + dir);
      try (FileOutputStream out = new FileOutputStream(f)) { out.write(p.marshall()); }
    } catch (IOException | RuntimeException e) {
      Log.w(TAG, "Unable to write the companion associations", e);
    } finally {
      p.recycle();
    }
  }
  public static synchronized List<AssociationInfo> associations() {
    ensureLoaded();
    return new ArrayList<>(sAssociations);
  }
  private static synchronized AssociationInfo byId(int id) {
    ensureLoaded();
    for (AssociationInfo a : sAssociations) if (a.getId() == id) return a;
    return null;
  }
  private static synchronized AssociationInfo byAddress(String address) {
    ensureLoaded();
    for (AssociationInfo a : sAssociations) {
      if (a.getDeviceMacAddress() != null && a.getDeviceMacAddress().toString().equalsIgnoreCase(address)) return a;
    }
    return null;
  }
  private static synchronized AssociationInfo add(AssociationRequest request, String pkg) {
    ensureLoaded();
    int id = 1;
    for (AssociationInfo a : sAssociations) id = Math.max(id, a.getId() + 1);
    AssociationInfo info = new AssociationInfo.Builder(id, ctx().getUserId(), pkg)
        .setDisplayName(request.getDisplayName())
        .setDeviceProfile(request.getDeviceProfile())
        .setSelfManaged(request.isSelfManaged())
        .setTimeApproved(System.currentTimeMillis())
        .setLastTimeConnected(Long.MAX_VALUE)
        .build();
    sAssociations.add(info);
    save();
    return info;
  }
  private static synchronized void replace(AssociationInfo info) {
    for (int i = 0; i < sAssociations.size(); i++) if (sAssociations.get(i).getId() == info.getId()) sAssociations.set(i, info);
    save();
  }
  /** an association of this app, or the service's exception for one that isn't */
  private static AssociationInfo checked(int id) {
    AssociationInfo a = byId(id);
    if (a == null) {
      throw new IllegalArgumentException("Association with ID " + id + " does not exist or belongs to a different package "
          + "or belongs to a different user");
    }
    return a;
  }
  private static AssociationInfo associated(int id) throws DeviceNotAssociatedException {
    AssociationInfo a = byId(id);
    if (a == null) throw new DeviceNotAssociatedException("Association with ID " + id + " does not exist");
    return a;
  }

  // ---------------------------------------------------------------- the manager's calls
  /** a request waiting for its activity to be started */
  static final class Pending {
    final AssociationRequest request;
    final Executor executor;
    final CompanionDeviceManager.Callback callback;
    final String pkg;
    AlertDialog dialog;
    Activity from;
    int requestCode = -1;
    boolean done;
    Pending(AssociationRequest request, Executor executor, CompanionDeviceManager.Callback callback, String pkg) {
      this.request = request; this.executor = executor; this.callback = callback; this.pkg = pkg;
    }
  }
  private static final Map<Integer, Pending> sPending = new HashMap<>();
  private static int sNextRequest = 1;
  private static Pending sShowing;

  /** the roles' permissions (PermissionsUtils.DEVICE_PROFILE_TO_PERMISSION) */
  private static String profilePermission(String profile) {
    if (profile == null) return null;
    switch (profile) {
      case AssociationRequest.DEVICE_PROFILE_WATCH: return "android.permission.REQUEST_COMPANION_PROFILE_WATCH";
      case AssociationRequest.DEVICE_PROFILE_GLASSES: return "android.permission.REQUEST_COMPANION_PROFILE_GLASSES";
      case AssociationRequest.DEVICE_PROFILE_APP_STREAMING: return "android.permission.REQUEST_COMPANION_PROFILE_APP_STREAMING";
      case AssociationRequest.DEVICE_PROFILE_AUTOMOTIVE_PROJECTION: return "android.permission.REQUEST_COMPANION_PROFILE_AUTOMOTIVE_PROJECTION";
      case AssociationRequest.DEVICE_PROFILE_COMPUTER: return "android.permission.REQUEST_COMPANION_PROFILE_COMPUTER";
      case AssociationRequest.DEVICE_PROFILE_NEARBY_DEVICE_STREAMING: return "android.permission.REQUEST_COMPANION_PROFILE_NEARBY_DEVICE_STREAMING";
      default: throw new IllegalArgumentException("Unsupported device profile: " + profile);
    }
  }

  public static void associate(Context c, AssociationRequest request, Executor executor, CompanionDeviceManager.Callback callback) {
    Objects.requireNonNull(request, "Request must not be null");
    Objects.requireNonNull(callback, "Callback must not be null");
    String perm = profilePermission(request.getDeviceProfile());
    if (perm != null) c.enforceCallingOrSelfPermission(perm, "associate");
    if (request.isSelfManaged()) c.enforceCallingOrSelfPermission("android.permission.REQUEST_COMPANION_SELF_MANAGED", "associate");
    Pending p = new Pending(request, executor, callback, c.getPackageName());
    int id;
    synchronized (CompanionService.class) {
      id = sNextRequest++;
      sPending.put(id, p);
    }
    Intent i = new Intent().setComponent(new ComponentName(PACKAGE, ACTIVITY)).putExtra(EXTRA_REQUEST, id);
    PendingIntent pi = PendingIntent.getActivity(c, id, i, PendingIntent.FLAG_ONE_SHOT | PendingIntent.FLAG_CANCEL_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    IntentSender sender = pi.getIntentSender();
    executor.execute(() -> callback.onAssociationPending(sender));
  }

  /** what cancels the association dialog of the app's pending request */
  public static IntentSender cancellationIntent(Context c) {
    Intent i = new Intent().setComponent(new ComponentName(PACKAGE, ACTIVITY)).putExtra(EXTRA_CANCEL, true);
    return PendingIntent.getActivity(c, 0, i, PendingIntent.FLAG_ONE_SHOT | PendingIntent.FLAG_CANCEL_CURRENT | PendingIntent.FLAG_IMMUTABLE).getIntentSender();
  }

  public static void disassociate(int id) {
    AssociationInfo a = checked(id);
    synchronized (CompanionService.class) {
      sAssociations.remove(a);
      sConsented.remove((Integer) id);
      save();
    }
    sTransports.remove(id);
  }
  public static void disassociate(String address) {
    AssociationInfo a = byAddress(Objects.requireNonNull(address));
    if (a == null) throw new IllegalArgumentException("Association for " + address + " doesn't exist");
    disassociate(a.getId());
  }

  public static boolean hasNotificationAccess(Context c, ComponentName component) {
    checkNotificationApi(c, component);
    return ((android.app.NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).isNotificationListenerAccessGranted(component);
  }
  /** Settings' notification access screen for the component (the app must have an association) */
  public static void requestNotificationAccess(Context c, ComponentName component) {
    checkNotificationApi(c, component);
    Intent i = new Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
        .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component.flattenToString())
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    c.startActivity(i);
  }
  private static void checkNotificationApi(Context c, ComponentName component) {
    if (!c.getPackageName().equals(component.getPackageName())) {
      throw new SecurityException("Calling package " + c.getPackageName() + " doesn't match " + component.getPackageName());
    }
    if (associations().isEmpty()) throw new IllegalStateException("App must have an association before calling this API");
  }

  public static void observePresence(Context c, String address, boolean start) throws DeviceNotAssociatedException {
    c.enforceCallingOrSelfPermission("android.permission.REQUEST_OBSERVE_COMPANION_DEVICE_PRESENCE", "observeDevicePresence");
    android.net.MacAddress.fromString(Objects.requireNonNull(address, "address cannot be null"));
    if (byAddress(address) == null) {
      throw new DeviceNotAssociatedException("App " + c.getPackageName() + " is not associated with device " + address + " for user " + c.getUserId());
    }
  }

  // ---------------------------------------------------------------- system data transfer
  private static final Map<Integer, Object[]> sTransports = new HashMap<>();
  public static void attachTransport(Context c, int id, InputStream in, OutputStream out) throws DeviceNotAssociatedException {
    c.enforceCallingOrSelfPermission("android.permission.DELIVER_COMPANION_MESSAGES", "attachSystemDataTransport");
    associated(id);
    sTransports.put(id, new Object[] {Objects.requireNonNull(in), Objects.requireNonNull(out)});
  }
  public static void detachTransport(Context c, int id) throws DeviceNotAssociatedException {
    c.enforceCallingOrSelfPermission("android.permission.DELIVER_COMPANION_MESSAGES", "detachSystemDataTransport");
    associated(id);
    sTransports.remove(id);
  }
  public static IntentSender permissionTransferIntent(Context c, int id) throws DeviceNotAssociatedException {
    associated(id);
    Intent i = new Intent().setComponent(new ComponentName(PACKAGE, PERMISSION_ACTIVITY)).putExtra(EXTRA_ASSOCIATION_ID, id);
    return PendingIntent.getActivity(c, id, i, PendingIntent.FLAG_ONE_SHOT | PendingIntent.FLAG_CANCEL_CURRENT | PendingIntent.FLAG_IMMUTABLE).getIntentSender();
  }
  public static synchronized boolean consented(int id) {
    ensureLoaded();
    return byId(id) != null && sConsented.contains(id);
  }
  /** the permissions go to the device over its transport: with no device here, there is none to carry them */
  public static void startTransfer(int id, Executor executor, OutcomeReceiver<Void, CompanionException> result) throws DeviceNotAssociatedException {
    associated(id);
    CompanionException e;
    if (!consented(id)) e = new CompanionException("User " + ctx().getUserId() + " hasn't consented permission sync for association [" + id + "].");
    else if (!sTransports.containsKey(id)) e = new CompanionException("Association " + id + " doesn't have a transport attached.");
    else e = new CompanionException("Association " + id + "'s device didn't respond.");
    executor.execute(() -> result.onError(e));
  }
  public static void setSyncFlags(int id, int flags, boolean enable) {
    AssociationInfo a = checked(id);
    int f = enable ? a.getSystemDataSyncFlags() | flags : a.getSystemDataSyncFlags() & ~flags;
    synchronized (CompanionService.class) { replace(new AssociationInfo.Builder(a).setSystemDataSyncFlags(f).build()); }
  }

  // ---------------------------------------------------------------- the activities
  public static boolean isRequest(Intent intent) {
    ComponentName c = intent.getComponent();
    return c != null && PACKAGE.equals(c.getPackageName()) && (ACTIVITY.equals(c.getClassName()) || PERMISSION_ACTIVITY.equals(c.getClassName()));
  }

  public static void request(Activity from, Intent intent, int requestCode) {
    if (PERMISSION_ACTIVITY.equals(intent.getComponent().getClassName())) { permissionTransfer(from, intent, requestCode); return; }
    if (intent.getBooleanExtra(EXTRA_CANCEL, false)) {
      Pending s = sShowing;
      if (s != null) finish(s, Activity.RESULT_CANCELED, CompanionDeviceManager.REASON_CANCELED, null);
      return;
    }
    Pending p;
    synchronized (CompanionService.class) { p = sPending.remove(intent.getIntExtra(EXTRA_REQUEST, -1)); }
    if (p == null) {
      if (from != null && requestCode >= 0) result(from, requestCode, Activity.RESULT_CANCELED, null);
      return;
    }
    p.from = from;
    p.requestCode = requestCode;
    if (sShowing != null) finish(sShowing, Activity.RESULT_CANCELED, CompanionDeviceManager.REASON_CANCELED, null);
    sShowing = p;
    Context base = from != null ? from : ctx();
    Context dc = new android.view.ContextThemeWrapper(base.getApplicationContext(), Values.frameworkId("style/Theme.Material.Light.Dialog.Alert"));
    CharSequence app = base.getApplicationInfo().loadLabel(base.getPackageManager());
    AlertDialog.Builder b = new AlertDialog.Builder(dc);
    if (p.request.isSelfManaged()) {
      String profile = profileName(p.request.getDeviceProfile());
      b.setTitle("Allow " + app + " to access " + p.request.getDisplayName() + "?")
          .setMessage(profile == null
              ? app + " will be able to manage " + p.request.getDisplayName() + " and interact with it."
              : "This app is needed to manage your " + profile + ". " + app + " will be allowed to interact with "
                  + p.request.getDisplayName() + ".")
          .setPositiveButton("Allow", (d, w) -> {
            AssociationInfo info = add(p.request, p.pkg);
            finish(p, Activity.RESULT_OK, null, info);
          })
          .setNegativeButton("Don’t allow", (d, w) -> finish(p, CompanionDeviceManager.RESULT_USER_REJECTED, CompanionDeviceManager.REASON_USER_REJECTED, null));
    } else {
      String profile = profileName(p.request.getDeviceProfile());
      b.setTitle("Choose a " + (profile == null ? "device" : profile) + " to be managed by " + app)
          .setMessage("Looking for devices…")
          .setNegativeButton("Cancel", (d, w) -> finish(p, Activity.RESULT_CANCELED, CompanionDeviceManager.REASON_CANCELED, null));
      new Handler(Looper.getMainLooper()).postDelayed(() -> {
        if (!p.done) finish(p, CompanionDeviceManager.RESULT_DISCOVERY_TIMEOUT, CompanionDeviceManager.REASON_DISCOVERY_TIMEOUT, null);
      }, DISCOVERY_TIMEOUT_MS);
    }
    b.setOnCancelListener(d -> finish(p, Activity.RESULT_CANCELED, CompanionDeviceManager.REASON_CANCELED, null));
    p.dialog = b.create();
    p.dialog.show();
  }

  private static String profileName(String profile) {
    if (profile == null) return null;
    switch (profile) {
      case AssociationRequest.DEVICE_PROFILE_WATCH: return "watch";
      case AssociationRequest.DEVICE_PROFILE_GLASSES: return "glasses";
      case AssociationRequest.DEVICE_PROFILE_COMPUTER: return "computer";
      case AssociationRequest.DEVICE_PROFILE_AUTOMOTIVE_PROJECTION: return "car";
      default: return "device";
    }
  }

  /** the request's end: the callback hears the association or the failure, the activity that started it the result */
  private static void finish(Pending p, int resultCode, String reason, AssociationInfo info) {
    if (p.done) return;
    p.done = true;
    if (sShowing == p) sShowing = null;
    if (p.dialog != null && p.dialog.isShowing()) p.dialog.dismiss();
    p.executor.execute(() -> {
      if (info != null) p.callback.onAssociationCreated(info);
      else p.callback.onFailure(reason);
    });
    if (p.from != null && p.requestCode >= 0) {
      Intent data = null;
      if (info != null) data = new Intent().putExtra(CompanionDeviceManager.EXTRA_ASSOCIATION, info);
      result(p.from, p.requestCode, resultCode, data);
    }
  }

  private static void result(Activity from, int requestCode, int code, Intent data) {
    new Handler(Looper.getMainLooper()).post(() -> android.app.ActivityHooks.result(from, requestCode, code, data));
  }

  private static void permissionTransfer(Activity from, Intent intent, int requestCode) {
    int id = intent.getIntExtra(EXTRA_ASSOCIATION_ID, -1);
    AssociationInfo a = byId(id);
    if (a == null) {
      if (from != null && requestCode >= 0) result(from, requestCode, Activity.RESULT_CANCELED, null);
      return;
    }
    Context base = from != null ? from : ctx();
    Context dc = new android.view.ContextThemeWrapper(base.getApplicationContext(), Values.frameworkId("style/Theme.Material.Light.Dialog.Alert"));
    boolean[] answered = {false};
    java.util.function.Consumer<Boolean> done = ok -> {
      if (answered[0]) return;
      answered[0] = true;
      synchronized (CompanionService.class) {
        sConsented.remove((Integer) id);
        if (ok) sConsented.add(id);
        save();
      }
      if (from != null && requestCode >= 0) result(from, requestCode, ok ? Activity.RESULT_OK : Activity.RESULT_CANCELED, null);
    };
    new AlertDialog.Builder(dc)
        .setTitle("Give apps on " + a.getDisplayName() + " the same permissions as on this device?")
        .setMessage("This may include microphone, camera and location access, and other sensitive permissions on "
            + a.getDisplayName() + ". You can change these permissions any time in your Settings on " + a.getDisplayName() + ".")
        .setPositiveButton("Allow", (d, w) -> done.accept(true))
        .setNegativeButton("Don’t allow", (d, w) -> done.accept(false))
        .setOnCancelListener(d -> done.accept(false))
        .show();
  }
}
