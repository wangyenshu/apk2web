package a2w;

import android.app.slice.ISliceManager;
import android.app.slice.SliceProvider;
import android.app.slice.SliceSpec;
import android.content.ContentProviderClient;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ProviderInfo;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Process;
import android.util.Log;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * (not API) The slice service (AOSP's SliceManagerService) for the app: pins by token with their specs merged as AOSP
 * merges them, the provider told (as the system) when its slice is first pinned and last unpinned; slice access
 * granted by providers to packages, or by the user from the permission prompt (for one slice or all of an app's);
 * and the auto-grant permissions a caller holds. No app is the default launcher or assistant here, so none has full
 * slice access.
 */
public final class SliceService extends ISliceManager.Stub {
  private static final String TAG = "SliceService";
  private static SliceService sInstance;
  public static synchronized SliceService get() {
    if (sInstance == null) sInstance = new SliceService();
    return sInstance;
  }
  private SliceService() {}

  /** a pinned slice: its provider's package and its pins */
  private static final class Pinned {
    final Uri uri;
    final String providerPkg;
    final LinkedHashMap<IBinder, SliceSpec[]> pins = new LinkedHashMap<>();
    Pinned(Uri uri, String providerPkg) { this.uri = uri; this.providerPkg = providerPkg; }
  }
  private final LinkedHashMap<Uri, Pinned> mPinned = new LinkedHashMap<>();
  /** package -> the slice uris (and authorities for all of an app's) it may bind */
  private final HashMap<String, Set<String>> mGrants = new HashMap<>();
  private final Set<String> mFullAccess = new LinkedHashSet<>();
  private Handler mHandler;

  private static Context ctx() { return ActivityThread.baseContext(); }
  private synchronized Handler handler() {
    if (mHandler == null) {
      HandlerThread t = new HandlerThread(TAG);
      t.start();
      mHandler = new Handler(t.getLooper());
    }
    return mHandler;
  }

  private static void verifyCaller(String pkg) {
    if (pkg == null || !pkg.equals(ctx().getPackageName())) {
      throw new SecurityException("Package " + pkg + " does not belong to " + Binder.getCallingUid());
    }
  }
  private static String providerPkg(Uri uri) {
    ProviderInfo pi = ctx().getPackageManager().resolveContentProvider(uri.getAuthority(), 0);
    return pi == null ? null : pi.packageName;
  }
  private static Uri key(Uri uri) {
    // (one user: the uri without a user id)
    String auth = uri.getAuthority();
    if (auth != null && auth.indexOf('@') >= 0) uri = uri.buildUpon().encodedAuthority(auth.substring(auth.lastIndexOf('@') + 1)).build();
    return uri;
  }
  private void enforceAccess(String pkg, Uri uri) {
    if (checkAccess(pkg, uri) != PackageManager.PERMISSION_GRANTED && !Objects.equals(pkg, providerPkg(uri))) {
      throw new SecurityException("Access to slice " + uri + " is required");
    }
  }
  private int checkAccess(String pkg, Uri uri) {
    return checkSlicePermission(uri, null, pkg, Binder.getCallingPid(), Binder.getCallingUid(), null);
  }

  /** the provider called as the system: METHOD_PIN or METHOD_UNPIN */
  private void tellProvider(Uri uri, String method) {
    handler().post(() -> Binder.a2w$asSystem(() -> {
      try (ContentProviderClient client = ctx().getContentResolver().acquireUnstableContentProviderClient(uri)) {
        if (client == null) return null;
        Bundle b = new Bundle();
        b.putParcelable(SliceProvider.EXTRA_BIND_URI, uri);
        client.call(method, null, b);
      } catch (Exception e) {
        Log.w(TAG, "Unable to contact " + uri, e);
      }
      return null;
    }));
  }

  /** the specs both lists support, at the lower revision (AOSP's PinnedSliceState.mergeSpecs) */
  private static SliceSpec[] merge(SliceSpec[] supported, SliceSpec[] newSpecs) {
    if (supported == null) return newSpecs;
    ArrayList<SliceSpec> out = new ArrayList<>();
    for (SliceSpec s : supported) {
      for (SliceSpec n : newSpecs) {
        if (Objects.equals(s.getType(), n.getType())) {
          out.add(s.getRevision() < n.getRevision() ? s : n);
          break;
        }
      }
    }
    return out.toArray(new SliceSpec[0]);
  }

  @Override public void pinSlice(String pkg, Uri uri, SliceSpec[] specs, IBinder token) {
    verifyCaller(pkg);
    enforceAccess(pkg, uri);
    Uri k = key(uri);
    boolean first;
    synchronized (this) {
      Pinned p = mPinned.get(k);
      if (p == null) {
        p = new Pinned(k, providerPkg(k));
        mPinned.put(k, p);
      }
      first = p.pins.isEmpty();
      p.pins.put(token, specs);
    }
    if (first) tellProvider(k, SliceProvider.METHOD_PIN);
  }

  @Override public void unpinSlice(String pkg, Uri uri, IBinder token) {
    verifyCaller(pkg);
    enforceAccess(pkg, uri);
    Uri k = key(uri);
    boolean last = false;
    synchronized (this) {
      Pinned p = mPinned.get(k);
      if (p != null && p.pins.remove(token) != null && p.pins.isEmpty()) {
        mPinned.remove(k);
        last = true;
      }
    }
    if (last) tellProvider(k, SliceProvider.METHOD_UNPIN);
  }

  @Override public boolean hasSliceAccess(String pkg) {
    verifyCaller(pkg);
    return mFullAccess.contains(pkg);
  }

  @Override public synchronized SliceSpec[] getPinnedSpecs(Uri uri, String pkg) {
    verifyCaller(pkg);
    enforceAccess(pkg, uri);
    Pinned p = mPinned.get(key(uri));
    if (p == null) throw new IllegalStateException(String.format("Slice %s not pinned", uri.toString()));
    SliceSpec[] specs = null;
    for (SliceSpec[] s : p.pins.values()) specs = merge(specs, s);
    return specs == null ? new SliceSpec[0] : specs;
  }

  @Override public synchronized Uri[] getPinnedSlices(String pkg) {
    verifyCaller(pkg);
    ArrayList<Uri> out = new ArrayList<>();
    for (Pinned p : mPinned.values()) if (Objects.equals(p.providerPkg, pkg)) out.add(p.uri);
    return out.toArray(new Uri[0]);
  }

  @Override public byte[] getBackupPayload(int user) {
    if (Binder.getCallingUid() != Process.SYSTEM_UID) throw new SecurityException("Caller must be system");
    return new byte[0];
  }
  @Override public void applyRestore(byte[] payload, int user) {
    if (Binder.getCallingUid() != Process.SYSTEM_UID) throw new SecurityException("Caller must be system");
  }

  private void enforceOwner(String pkg, Uri uri) {
    if (!Objects.equals(providerPkg(uri), pkg) || pkg == null) throw new SecurityException("Caller must own " + uri);
  }
  private synchronized void grant(String toPkg, String what) {
    mGrants.computeIfAbsent(toPkg, k -> new LinkedHashSet<>()).add(what);
  }
  private static String uriKey(Uri uri) { return key(uri).toString(); }

  @Override public void grantSlicePermission(String callingPkg, String toPkg, Uri uri) {
    verifyCaller(callingPkg);
    enforceOwner(callingPkg, uri);
    grant(toPkg, uriKey(uri));
  }

  @Override public synchronized void revokeSlicePermission(String callingPkg, String toPkg, Uri uri) {
    verifyCaller(callingPkg);
    enforceOwner(callingPkg, uri);
    Set<String> s = mGrants.get(toPkg);
    if (s != null) s.remove(uriKey(uri));
  }

  /** a granted slice, or one under a granted slice (AOSP's grants cover a slice's descendants) */
  private synchronized boolean granted(String pkg, Uri uri) {
    Set<String> s = mGrants.get(pkg);
    if (s == null) return false;
    String u = uriKey(uri);
    String auth = "authority:" + key(uri).getAuthority();
    if (s.contains(auth)) return true;
    for (String g : s) if (u.equals(g) || u.startsWith(g.endsWith("/") ? g : g + "/")) return true;
    return false;
  }

  @Override public int checkSlicePermission(Uri uri, String callingPkg, int pid, int uid, String[] autoGrantPermissions) {
    return checkSlicePermission(uri, callingPkg, ctx().getPackageName(), pid, uid, autoGrantPermissions);
  }
  private int checkSlicePermission(Uri uri, String callingPkg, String pkg, int pid, int uid, String[] autoGrantPermissions) {
    if (mFullAccess.contains(pkg)) return PackageManager.PERMISSION_GRANTED;
    if (granted(pkg, uri)) return PackageManager.PERMISSION_GRANTED;
    if (autoGrantPermissions != null && callingPkg != null) {
      for (String perm : autoGrantPermissions) {
        if (ctx().checkPermission(perm, pid, uid) == PackageManager.PERMISSION_GRANTED) {
          String providerPkg = providerPkg(uri);
          if (Objects.equals(providerPkg, callingPkg)) grant(pkg, uriKey(uri));
          return PackageManager.PERMISSION_GRANTED;
        }
      }
    }
    if (ctx().checkUriPermission(uri, pid, uid, Intent.FLAG_GRANT_WRITE_URI_PERMISSION) == PackageManager.PERMISSION_GRANTED) {
      return PackageManager.PERMISSION_GRANTED;
    }
    return PackageManager.PERMISSION_DENIED;
  }

  /** the user's answer in the permission prompt: every app's slices, or all of this provider's */
  @Override public void grantPermissionFromUser(Uri uri, String pkg, String callingPkg, boolean allSlices) {
    verifyCaller(callingPkg);
    ctx().enforceCallingOrSelfPermission("android.permission.MANAGE_SLICE_PERMISSIONS", "Slice granting requires MANAGE_SLICE_PERMISSIONS");
    grantFromUser(uri, pkg, allSlices);
  }
  private void grantFromUser(Uri uri, String pkg, boolean allSlices) {
    if (allSlices) {
      synchronized (this) { mFullAccess.add(pkg); }
    } else {
      grant(pkg, "authority:" + key(uri).getAuthority());
    }
    ctx().getContentResolver().notifyChange(uri, null);
  }

  /** the permission slice's intent: the component the platform names (SystemUI's SlicePermissionActivity) */
  public static boolean isRequest(Intent intent) {
    android.content.ComponentName c = intent.getComponent();
    if (c == null) return false;
    String name = ctx().getResources().getString(Values.frameworkId("string/config_slicePermissionComponent"));
    return c.equals(android.content.ComponentName.unflattenFromString(name));
  }

  /** SystemUI's prompt: "Allow app to show provider slices?", with "from any app" (full slice access) */
  public static void request(final android.app.Activity from, Intent intent, int requestCode) {
    final Context c = from != null ? from : ctx();
    final Uri uri = intent.getParcelableExtra(SliceProvider.EXTRA_BIND_URI, Uri.class);
    final String callingPkg = intent.getStringExtra(SliceProvider.EXTRA_PKG);
    if (uri == null || callingPkg == null) {
      Log.e(TAG, "Bad slice permission request: " + intent);
      return;
    }
    PackageManager pm = c.getPackageManager();
    ProviderInfo provider = pm.resolveContentProvider(uri.getAuthority(), 0);
    String providerPkg = provider != null ? provider.packageName : null;
    CharSequence app1 = label(pm, callingPkg), app2 = label(pm, providerPkg != null ? providerPkg : callingPkg);
    Context dialogContext = new android.view.ContextThemeWrapper(c.getApplicationContext(), Values.frameworkId("style/Theme.Material.Light.Dialog.Alert"));
    android.widget.LinearLayout box = new android.widget.LinearLayout(dialogContext);
    box.setOrientation(android.widget.LinearLayout.VERTICAL);
    int pad = Math.round(24 * dialogContext.getResources().getDisplayMetrics().density);
    box.setPadding(pad, pad / 2, pad, 0);
    android.widget.TextView text = new android.widget.TextView(dialogContext);
    text.setText("- It can read information from " + app2 + "\n- It can take actions inside " + app2 + "\n");
    final android.widget.CheckBox all = new android.widget.CheckBox(dialogContext);
    all.setText("Allow " + app1 + " to show slices from any app");
    box.addView(text);
    box.addView(all);
    new android.app.AlertDialog.Builder(dialogContext)
        .setTitle("Allow " + app1 + " to show " + app2 + " slices?")
        .setView(box)
        .setNegativeButton("Deny", null)
        .setPositiveButton("Allow", (d, w) -> get().grantFromUser(uri, callingPkg, all.isChecked()))
        .show();
  }
  private static CharSequence label(PackageManager pm, String pkg) {
    try {
      return pm.getApplicationInfo(pkg, 0).loadLabel(pm);
    } catch (PackageManager.NameNotFoundException e) {
      return pkg;
    }
  }
  /** (runtime) whether the package has every app's slices, for the checks */
  public synchronized boolean hasFullAccess(String pkg) { return mFullAccess.contains(pkg); }

  /** (runtime) the pinned slices, for the checks */
  public synchronized List<Uri> pinned() { return new ArrayList<>(mPinned.keySet()); }
  /** (runtime) the grants, for the checks */
  public synchronized Map<String, Set<String>> grants() { return new HashMap<>(mGrants); }
}
