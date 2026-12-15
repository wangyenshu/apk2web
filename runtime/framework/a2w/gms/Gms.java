package a2w.gms;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.content.pm.Signature;
import android.content.pm.SigningInfo;
import android.os.Binder;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Parcel;
import android.os.RemoteException;
import android.util.Log;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.function.Consumer;

/**
 * Google Play services for apps that use them, as microG (GmsCore, Apache License 2.0) provides them: the packages
 * com.google.android.gms, com.google.android.gsf and com.android.vending exist, signed with Google's certificate (the
 * one microG's signature spoofing shows), at microG's version; their services are binders here that speak the
 * protocols of the app's own client libraries (play-services-*, Firebase), parcel by parcel, as microG's AIDL files
 * define them (tools/microg.py, pinned). The app's copies of Google's classes stay the app's: nothing here has their
 * names.
 *
 * What the services do: the service broker hands out the fused location provider (over LocationManager) and
 * answers API_UNAVAILABLE for the rest; the advertising id is the zero id with ad tracking limited; push
 * registration (Firebase Cloud Messaging, GCM) answers SERVICE_NOT_AVAILABLE, as microG does without a device
 * check-in; ProviderInstaller's provider is the platform's; Google's activities (sign-in, account pickers, the
 * Play Store) are cancelled, as when the user backs out. The Play Store's services for the Play libraries (reviews,
 * updates, the install referrer, Play Integrity, split installs, asset packs) are Vending's. The page turns these packages on (config "gms") when the
 * converter found the app using Google Play services or Firebase.
 */
public final class Gms {
  private Gms() {}
  static final String TAG = "GmsCore";
  public static final String PACKAGE = "com.google.android.gms", GSF = "com.google.android.gsf", VENDING = "com.android.vending";
  /** microG v0.3.18.252432 (GmsCore 25.24.32; the Play Store companion 40.2.26), as its build.gradle numbers them */
  public static final int VERSION_CODE = 252432036, VENDING_VERSION_CODE = 84022636;
  public static final String VERSION_NAME = "0.3.18.252432", VENDING_VERSION_NAME = "0.3.18.40226";
  /** Google Play services and the services framework share a uid (sharedUserId com.google.uid.shared) */
  public static final int UID = 10019, VENDING_UID = 10020;
  /**
   * Google's platform certificate (CN=Android, O=Google Inc., SHA-1 38918a453d07199354f8b19af05ec6562ced5788): the
   * one Google Play services and the Play Store are signed with, which microG shows through signature spoofing
   * (microG fake-signature/src/main/res/values/signature.xml). A public certificate.
   */
  static final String CERT = "308204433082032ba003020102020900c2e08746644a308d300d06092a864886f70d01010405003074310b3009060355040613025553311330110603550408130a43616c69666f726e6961311630140603550407130d4d6f756e7461696e205669657731143012060355040a130b476f6f676c6520496e632e3110300e060355040b1307416e64726f69643110300e06035504031307416e64726f6964301e170d3038303832313233313333345a170d3336303130373233313333345a3074310b3009060355040613025553311330110603550408130a43616c69666f726e6961311630140603550407130d4d6f756e7461696e205669657731143012060355040a130b476f6f676c6520496e632e3110300e060355040b1307416e64726f69643110300e06035504031307416e64726f696430820120300d06092a864886f70d01010105000382010d00308201080282010100ab562e00d83ba208ae0a966f124e29da11f2ab56d08f58e2cca91303e9b754d372f640a71b1dcb130967624e4656a7776a92193db2e5bfb724a91e77188b0e6a47a43b33d9609b77183145ccdf7b2e586674c9e1565b1f4c6a5955bff251a63dabf9c55c27222252e875e4f8154a645f897168c0b1bfc612eabf785769bb34aa7984dc7e2ea2764cae8307d8c17154d7ee5f64a51a44a602c249054157dc02cd5f5c0e55fbef8519fbe327f0b1511692c5a06f19d18385f5c4dbc2d6b93f68cc2979c70e18ab93866b3bd5db8999552a0e3b4c99df58fb918bedc182ba35e003c1b4b10dd244a8ee24fffd333872ab5221985edab0fc0d0b145b6aa192858e79020103a381d93081d6301d0603551d0e04160414c77d8cc2211756259a7fd382df6be398e4d786a53081a60603551d2304819e30819b8014c77d8cc2211756259a7fd382df6be398e4d786a5a178a4763074310b3009060355040613025553311330110603550408130a43616c69666f726e6961311630140603550407130d4d6f756e7461696e205669657731143012060355040a130b476f6f676c6520496e632e3110300e060355040b1307416e64726f69643110300e06035504031307416e64726f6964820900c2e08746644a308d300c0603551d13040530030101ff300d06092a864886f70d010104050003820101006dd252ceef85302c360aaace939bcff2cca904bb5d7a1661f8ae46b2994204d0ff4a68c7ed1a531ec4595a623ce60763b167297a7ae35712c407f208f0cb109429124d7b106219c084ca3eb3f9ad5fb871ef92269a8be28bf16d44c8d9a08e6cb2f005bb3fe2cb96447e868e731076ad45b33f6009ea19c161e62641aa99271dfd5228c5c587875ddb7f452758d661f6cc0cccb7352e424cc4365c523532f7325137593c4ae341f4db41edda0d0b1071a7c440f0fe9ea01cb627ca674369d084bd2fd911ff06cdbf2cfa10dc0f893ae35762919048c7efc64c7144178342f70581c9de573af55b390dd7fdb9418631895d5f759f30112687ff621410c069308a";

  /** whether the page has Google Play services (the converter found the app using them) */
  public static boolean enabled() { return a2w.Host.config("gms") != null; }
  /** one of Google Play services' packages, when the page has them */
  public static boolean isPackage(String p) { return p != null && (PACKAGE.equals(p) || GSF.equals(p) || VENDING.equals(p)) && enabled(); }
  public static Signature signature() { return new Signature(CERT); }

  public static int uid(String p) { return VENDING.equals(p) ? VENDING_UID : UID; }
  /** the packages of a uid of Google Play services (null for other uids) */
  public static String[] packagesForUid(int uid) {
    if (!enabled()) return null;
    return uid == UID ? new String[] {PACKAGE, GSF} : uid == VENDING_UID ? new String[] {VENDING} : null;
  }
  public static ApplicationInfo applicationInfo(String p) {
    if (!isPackage(p)) return null;
    ApplicationInfo a = new ApplicationInfo();
    a.packageName = p;
    a.processName = PACKAGE.equals(p) ? "com.google.android.gms.persistent" : p;
    String dir = VENDING.equals(p) ? "Phonesky" : GSF.equals(p) ? "GoogleServicesFramework" : "GmsCore";
    a.sourceDir = a.publicSourceDir = "/system/priv-app/" + dir + "/" + dir + ".apk";
    a.dataDir = "/data/data/" + p;
    a.deviceProtectedDataDir = "/data/user_de/0/" + p;
    a.nativeLibraryDir = "/system/priv-app/" + dir + "/lib";
    a.flags = ApplicationInfo.FLAG_SYSTEM | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP | ApplicationInfo.FLAG_HAS_CODE
        | ApplicationInfo.FLAG_INSTALLED | ApplicationInfo.FLAG_PERSISTENT * (PACKAGE.equals(p) ? 1 : 0);
    a.uid = uid(p);
    a.enabled = true;
    a.minSdkVersion = 19;
    a.targetSdkVersion = 34;
    a.nonLocalizedLabel = VENDING.equals(p) ? "Google Play Store" : GSF.equals(p) ? "Google Services Framework" : "Google Play services";
    a.metaData = new android.os.Bundle();
    return a;
  }
  public static PackageInfo packageInfo(String p, int flags) {
    if (!isPackage(p)) return null;
    PackageInfo i = new PackageInfo();
    i.packageName = p;
    i.applicationInfo = applicationInfo(p);
    boolean vending = VENDING.equals(p);
    i.versionCode = vending ? VENDING_VERSION_CODE : VERSION_CODE;
    i.versionName = vending ? VENDING_VERSION_NAME : VERSION_NAME;
    i.sharedUserId = vending ? null : "com.google.uid.shared";
    i.signatures = new Signature[] {signature()};
    i.signingInfo = new SigningInfo(SigningInfo.VERSION_JAR, Collections.singletonList(signature()), null, Collections.singletonList(signature()));
    i.firstInstallTime = 1230768000000L;   // (a system app's: the platform's build time)
    i.lastUpdateTime = 1750000000000L;
    if ((flags & PackageManager.GET_SERVICES) != 0) {
      ArrayList<ServiceInfo> l = new ArrayList<>();
      if (!vending) for (String a : SERVICES) l.add(serviceInfo(p, a));
      else for (String[] v : Vending.SERVICES) l.add(vendingServiceInfo(v[1]));
      i.services = l.toArray(new ServiceInfo[0]);
    }
    return i;
  }

  /**
   * Context.createPackageContext for Google Play services: the app's context under their package name and
   * application info; its class loader finds the classes clients load from it (ProviderInstallerImpl)
   */
  public static Context packageContext(Context base, String p) {
    ApplicationInfo info = applicationInfo(p);
    return new android.content.ContextWrapper(base) {
      @Override public String getPackageName() { return p; }
      @Override public ApplicationInfo getApplicationInfo() { return info; }
      @Override public String getOpPackageName() { return p; }
      @Override public Context getApplicationContext() { return this; }
    };
  }

  // ------------------------------------------------------------ services
  /** the actions of the services here (the broker's GmsService actions are added) */
  static final String ADS_ID = "com.google.android.gms.ads.identifier.service.START", C2DM_REGISTER = "com.google.android.c2dm.intent.REGISTER",
      C2DM_UNREGISTER = "com.google.android.c2dm.intent.UNREGISTER", C2DM_REGISTRATION = "com.google.android.c2dm.intent.REGISTRATION",
      IID_TOKEN_REQUEST = "com.google.iid.TOKEN_REQUEST";
  static final String[] SERVICES = {ADS_ID, C2DM_REGISTER, GmsService.GOOGLE_LOCATION_MANAGER.ACTION};

  static ServiceInfo serviceInfo(String pkg, String action) {
    ServiceInfo s = new ServiceInfo();
    s.packageName = pkg;
    s.name = "org.microg.gms." + (ADS_ID.equals(action) ? "ads.AdvertisingIdService" : action.startsWith("com.google.android.c2dm") ? "gcm.PushRegisterService"
        : "BaseService");
    s.exported = true;
    s.enabled = true;
    s.applicationInfo = applicationInfo(pkg);
    return s;
  }
  static ServiceInfo vendingServiceInfo(String cls) {
    ServiceInfo s = new ServiceInfo();
    s.packageName = VENDING;
    s.name = cls;
    s.exported = true;
    s.enabled = true;
    s.applicationInfo = applicationInfo(VENDING);
    return s;
  }
  /** whether an intent goes to Google Play services (by package or component) */
  public static boolean targets(Intent i) {
    if (i == null) return false;
    ComponentName c = i.getComponent();
    return isPackage(c != null ? c.getPackageName() : i.getPackage());
  }
  /** the binder a service of Google Play services gives for an intent, or null when it has no such service */
  static IBinder binder(Intent i) {
    String a = i.getAction();
    if (a == null) return null;
    if (ADS_ID.equals(a)) return AdvertisingIdService.get();
    if (C2DM_REGISTER.equals(a)) return Push.messenger();
    GmsService s = GmsService.byAction(a);
    return s != GmsService.UNKNOWN ? Broker.get() : null;
  }
  /** the content providers of Google Play services the client libraries look for (microG's chimera provider) */
  public static android.content.pm.ProviderInfo providerInfo(String authority) {
    if (!enabled() || !"com.google.android.gms.chimera".equals(authority)) return null;
    android.content.pm.ProviderInfo p = new android.content.pm.ProviderInfo();
    p.packageName = PACKAGE;
    p.name = "org.microg.gms.chimera.ServiceProvider";
    p.authority = authority;
    p.exported = true;
    p.enabled = true;
    p.applicationInfo = applicationInfo(PACKAGE);
    return p;
  }
  private static android.content.ContentProvider chimera;
  /** ContentResolver: Google Play services' provider of an authority (null when it has none) */
  public static synchronized android.content.ContentProvider provider(String authority) {
    if (providerInfo(authority) == null) return null;
    if (chimera == null) chimera = new ChimeraProvider();
    return chimera;
  }
  /** microG's chimera ServiceProvider: no module configurations (an empty cursor), so DynamiteModule finds none there */
  static final class ChimeraProvider extends android.content.ContentProvider {
    @Override public boolean onCreate() { return true; }
    @Override public android.database.Cursor query(android.net.Uri uri, String[] projection, String selection, String[] args, String sort) {
      return new android.database.MatrixCursor(new String[] {"version", "apkPath", "loaderPath", "apkDescStr"});
    }
    @Override public String getType(android.net.Uri uri) { return null; }
    @Override public android.net.Uri insert(android.net.Uri uri, android.content.ContentValues values) { return null; }
    @Override public int delete(android.net.Uri uri, String selection, String[] args) { return 0; }
    @Override public int update(android.net.Uri uri, android.content.ContentValues values, String selection, String[] args) { return 0; }
  }

  /** PackageManager.queryIntentServices for Google Play services' package */
  public static List<ResolveInfo> queryServices(Intent i) {
    ArrayList<ResolveInfo> l = new ArrayList<>();
    if (!targets(i)) return l;
    ResolveInfo r = new ResolveInfo();
    if (VENDING.equals(pkgOf(i))) {   // the Play Store's (Vending)
      String c = Vending.serviceClass(i);
      if (c == null) return l;
      r.serviceInfo = vendingServiceInfo(c);
    } else {
      if (binder(i) == null) return l;
      r.serviceInfo = serviceInfo(PACKAGE, i.getAction());
    }
    r.match = 0x108000;
    l.add(r);
    return l;
  }
  /** PackageManager.queryBroadcastReceivers for Google Play services' package: the instance id token request */
  public static List<ResolveInfo> queryReceivers(Intent i) {
    ArrayList<ResolveInfo> l = new ArrayList<>();
    if (!targets(i) || !(IID_TOKEN_REQUEST.equals(i.getAction()) || C2DM_REGISTER.equals(i.getAction()))) return l;
    ResolveInfo r = new ResolveInfo();
    r.activityInfo = new android.content.pm.ActivityInfo();
    r.activityInfo.packageName = PACKAGE;
    r.activityInfo.name = "org.microg.gms.gcm.PushRegisterReceiver";
    r.activityInfo.exported = true;
    r.activityInfo.applicationInfo = applicationInfo(PACKAGE);
    r.match = 0x108000;
    l.add(r);
    return l;
  }
  static String pkgOf(Intent i) { return i.getComponent() != null ? i.getComponent().getPackageName() : i.getPackage(); }

  private static final IdentityHashMap<ServiceConnection, IBinder> bound = new IdentityHashMap<>();
  /** Context.bindService to Google Play services: false when there is no such service (the client falls back) */
  public static boolean bind(Intent i, ServiceConnection conn) {
    boolean vending = VENDING.equals(pkgOf(i));
    IBinder b = vending ? Vending.binder(i) : binder(i);
    if (b == null) { Log.w(TAG, "No service for " + i); return false; }
    ComponentName c = vending ? new ComponentName(VENDING, Vending.serviceClass(i)) : new ComponentName(PACKAGE, serviceInfo(PACKAGE, i.getAction()).name);
    synchronized (bound) { bound.put(conn, b); }
    post(() -> {
      synchronized (bound) { if (bound.get(conn) != b) return; }
      conn.onServiceConnected(c, b);
    });
    return true;
  }
  /** Context.unbindService: whether the connection was to Google Play services */
  public static boolean unbind(ServiceConnection conn) {
    synchronized (bound) { return bound.remove(conn) != null; }
  }
  /** Context.startService to Google Play services (push registration); null when there is no such service */
  public static ComponentName startService(Context c, Intent i) {
    String a = i.getAction();
    if (C2DM_REGISTER.equals(a) || C2DM_UNREGISTER.equals(a)) {
      Push.onIntent(c, i);
      return new ComponentName(PACKAGE, "org.microg.gms.gcm.PushRegisterService");
    }
    Log.w(TAG, "No service for " + i);
    return null;
  }
  /** Context.sendBroadcast to Google Play services: the instance id token request is a push registration */
  public static void broadcast(Context c, Intent i) {
    if (IID_TOKEN_REQUEST.equals(i.getAction()) || C2DM_REGISTER.equals(i.getAction())) Push.onIntent(c, i);
  }
  /**
   * An activity of Google Play services or the Play Store (sign-in, account and setting dialogs, the store's pages):
   * the result is RESULT_CANCELED, as when the user backs out of it.
   */
  public static void startActivity(Activity from, Intent i, int requestCode) {
    Log.i(TAG, "Cancelled " + i);
    if (from == null || requestCode < 0) return;
    post(() -> android.app.ActivityHooks.result(from, requestCode, Activity.RESULT_CANCELED, null));
  }

  // ------------------------------------------------------------ calls into the app's binders
  private static Handler handler;
  /** runs on the main thread later, as a call from Google Play services' process would arrive */
  static void post(Runnable r) {
    if (handler == null) handler = new Handler(Looper.getMainLooper());
    handler.post(() -> {
      try { asGms(r); } catch (Throwable t) { Log.w(TAG, "Call into the app failed", t); }
    });
  }
  /** runs as Google Play services (Binder.getCallingUid is its uid meanwhile) */
  static void asGms(Runnable r) { Binder.a2w$asCaller(UID, () -> { r.run(); return null; }); }
  /**
   * a transaction on one of the app's binders (an AIDL callback): writes the interface token and the arguments.
   * There is always a reply parcel (a one-way method's stub leaves it empty; another's writes the exception code).
   */
  static boolean call(IBinder b, String descriptor, int code, Consumer<Parcel> args) {
    if (b == null) return false;
    Parcel data = Parcel.obtain(), reply = Parcel.obtain();
    try {
      data.writeInterfaceToken(descriptor);
      if (args != null) args.accept(data);
      b.transact(code, data, reply, 0);
      if (reply.dataSize() > 0) reply.readException();
      return true;
    } catch (RemoteException | RuntimeException e) {
      Log.w(TAG, "Callback " + descriptor + "#" + code + " failed", e);
      return false;
    } finally {
      data.recycle();
      reply.recycle();
    }
  }
  /** the application's context (Google Play services work for the app's own package) */
  static Context context() {
    Context c = a2w.ActivityThread.application();
    return c != null ? c : a2w.ActivityThread.baseContext();
  }
}
