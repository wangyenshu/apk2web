package android.content.pm;

import android.content.ComponentName;
import android.content.Intent;
import java.util.ArrayList;
import java.util.List;

public class PackageManager {
  public static final int DELETE_ARCHIVE = 16;
  public static final String EXTRA_VERIFICATION_ID = "android.content.pm.extra.VERIFICATION_ID";
  public static final String EXTRA_VERIFICATION_RESULT = "android.content.pm.extra.VERIFICATION_RESULT";
  public static final String FEATURE_ACTIVITIES_ON_SECONDARY_DISPLAYS = "android.software.activities_on_secondary_displays";
  public static final String FEATURE_APP_WIDGETS = "android.software.app_widgets";
  public static final String FEATURE_AUDIO_LOW_LATENCY = "android.hardware.audio.low_latency";
  public static final String FEATURE_AUDIO_OUTPUT = "android.hardware.audio.output";
  public static final String FEATURE_AUDIO_PRO = "android.hardware.audio.pro";
  public static final String FEATURE_AUTOFILL = "android.software.autofill";
  public static final String FEATURE_AUTOMOTIVE = "android.hardware.type.automotive";
  public static final String FEATURE_BACKUP = "android.software.backup";
  public static final String FEATURE_BLUETOOTH = "android.hardware.bluetooth";
  public static final String FEATURE_BLUETOOTH_LE = "android.hardware.bluetooth_le";
  public static final String FEATURE_CAMERA = "android.hardware.camera";
  public static final String FEATURE_CAMERA_ANY = "android.hardware.camera.any";
  public static final String FEATURE_CAMERA_AR = "android.hardware.camera.ar";
  public static final String FEATURE_CAMERA_AUTOFOCUS = "android.hardware.camera.autofocus";
  public static final String FEATURE_CAMERA_CAPABILITY_MANUAL_POST_PROCESSING = "android.hardware.camera.capability.manual_post_processing";
  public static final String FEATURE_CAMERA_CAPABILITY_MANUAL_SENSOR = "android.hardware.camera.capability.manual_sensor";
  public static final String FEATURE_CAMERA_CAPABILITY_RAW = "android.hardware.camera.capability.raw";
  public static final String FEATURE_CAMERA_CONCURRENT = "android.hardware.camera.concurrent";
  public static final String FEATURE_CAMERA_EXTERNAL = "android.hardware.camera.external";
  public static final String FEATURE_CAMERA_FLASH = "android.hardware.camera.flash";
  public static final String FEATURE_CAMERA_FRONT = "android.hardware.camera.front";
  public static final String FEATURE_CAMERA_LEVEL_FULL = "android.hardware.camera.level.full";
  public static final String FEATURE_CANT_SAVE_STATE = "android.software.cant_save_state";
  public static final String FEATURE_COMPANION_DEVICE_SETUP = "android.software.companion_device_setup";
  public static final String FEATURE_CONNECTION_SERVICE = "android.software.connectionservice";
  public static final String FEATURE_CONSUMER_IR = "android.hardware.consumerir";
  public static final String FEATURE_CONTROLS = "android.software.controls";
  public static final String FEATURE_CREDENTIALS = "android.software.credentials";
  public static final String FEATURE_DEVICE_ADMIN = "android.software.device_admin";
  public static final String FEATURE_DEVICE_LOCK = "android.software.device_lock";
  public static final String FEATURE_EMBEDDED = "android.hardware.type.embedded";
  public static final String FEATURE_ETHERNET = "android.hardware.ethernet";
  public static final String FEATURE_EXPANDED_PICTURE_IN_PICTURE = "android.software.expanded_picture_in_picture";
  public static final String FEATURE_FACE = "android.hardware.biometrics.face";
  public static final String FEATURE_FAKETOUCH = "android.hardware.faketouch";
  public static final String FEATURE_FAKETOUCH_MULTITOUCH_DISTINCT = "android.hardware.faketouch.multitouch.distinct";
  public static final String FEATURE_FAKETOUCH_MULTITOUCH_JAZZHAND = "android.hardware.faketouch.multitouch.jazzhand";
  public static final String FEATURE_FINGERPRINT = "android.hardware.fingerprint";
  public static final String FEATURE_FREEFORM_WINDOW_MANAGEMENT = "android.software.freeform_window_management";
  public static final String FEATURE_GAMEPAD = "android.hardware.gamepad";
  public static final String FEATURE_HARDWARE_KEYSTORE = "android.hardware.hardware_keystore";
  public static final String FEATURE_HIFI_SENSORS = "android.hardware.sensor.hifi_sensors";
  public static final String FEATURE_HOME_SCREEN = "android.software.home_screen";
  public static final String FEATURE_IDENTITY_CREDENTIAL_HARDWARE = "android.hardware.identity_credential";
  public static final String FEATURE_IDENTITY_CREDENTIAL_HARDWARE_DIRECT_ACCESS = "android.hardware.identity_credential_direct_access";
  public static final String FEATURE_INPUT_METHODS = "android.software.input_methods";
  public static final String FEATURE_IPSEC_TUNNELS = "android.software.ipsec_tunnels";
  public static final String FEATURE_IPSEC_TUNNEL_MIGRATION = "android.software.ipsec_tunnel_migration";
  public static final String FEATURE_IRIS = "android.hardware.biometrics.iris";
  public static final String FEATURE_KEYSTORE_APP_ATTEST_KEY = "android.hardware.keystore.app_attest_key";
  public static final String FEATURE_KEYSTORE_LIMITED_USE_KEY = "android.hardware.keystore.limited_use_key";
  public static final String FEATURE_KEYSTORE_SINGLE_USE_KEY = "android.hardware.keystore.single_use_key";
  public static final String FEATURE_LEANBACK = "android.software.leanback";
  public static final String FEATURE_LEANBACK_ONLY = "android.software.leanback_only";
  public static final String FEATURE_LIVE_TV = "android.software.live_tv";
  public static final String FEATURE_LIVE_WALLPAPER = "android.software.live_wallpaper";
  public static final String FEATURE_LOCATION = "android.hardware.location";
  public static final String FEATURE_LOCATION_GPS = "android.hardware.location.gps";
  public static final String FEATURE_LOCATION_NETWORK = "android.hardware.location.network";
  public static final String FEATURE_MANAGED_USERS = "android.software.managed_users";
  public static final String FEATURE_MICROPHONE = "android.hardware.microphone";
  public static final String FEATURE_MIDI = "android.software.midi";
  public static final String FEATURE_NFC = "android.hardware.nfc";
  public static final String FEATURE_NFC_BEAM = "android.sofware.nfc.beam";
  public static final String FEATURE_NFC_HOST_CARD_EMULATION = "android.hardware.nfc.hce";
  public static final String FEATURE_NFC_HOST_CARD_EMULATION_NFCF = "android.hardware.nfc.hcef";
  public static final String FEATURE_NFC_OFF_HOST_CARD_EMULATION_ESE = "android.hardware.nfc.ese";
  public static final String FEATURE_NFC_OFF_HOST_CARD_EMULATION_UICC = "android.hardware.nfc.uicc";
  public static final String FEATURE_OPENGLES_DEQP_LEVEL = "android.software.opengles.deqp.level";
  public static final String FEATURE_OPENGLES_EXTENSION_PACK = "android.hardware.opengles.aep";
  public static final String FEATURE_PC = "android.hardware.type.pc";
  public static final String FEATURE_PICTURE_IN_PICTURE = "android.software.picture_in_picture";
  public static final String FEATURE_PRINTING = "android.software.print";
  public static final String FEATURE_RAM_LOW = "android.hardware.ram.low";
  public static final String FEATURE_RAM_NORMAL = "android.hardware.ram.normal";
  public static final String FEATURE_SCREEN_LANDSCAPE = "android.hardware.screen.landscape";
  public static final String FEATURE_SCREEN_PORTRAIT = "android.hardware.screen.portrait";
  public static final String FEATURE_SECURELY_REMOVES_USERS = "android.software.securely_removes_users";
  public static final String FEATURE_SECURE_LOCK_SCREEN = "android.software.secure_lock_screen";
  public static final String FEATURE_SECURITY_MODEL_COMPATIBLE = "android.hardware.security.model.compatible";
  public static final String FEATURE_SENSOR_ACCELEROMETER = "android.hardware.sensor.accelerometer";
  public static final String FEATURE_SENSOR_ACCELEROMETER_LIMITED_AXES = "android.hardware.sensor.accelerometer_limited_axes";
  public static final String FEATURE_SENSOR_ACCELEROMETER_LIMITED_AXES_UNCALIBRATED = "android.hardware.sensor.accelerometer_limited_axes_uncalibrated";
  public static final String FEATURE_SENSOR_AMBIENT_TEMPERATURE = "android.hardware.sensor.ambient_temperature";
  public static final String FEATURE_SENSOR_BAROMETER = "android.hardware.sensor.barometer";
  public static final String FEATURE_SENSOR_COMPASS = "android.hardware.sensor.compass";
  public static final String FEATURE_SENSOR_DYNAMIC_HEAD_TRACKER = "android.hardware.sensor.dynamic.head_tracker";
  public static final String FEATURE_SENSOR_GYROSCOPE = "android.hardware.sensor.gyroscope";
  public static final String FEATURE_SENSOR_GYROSCOPE_LIMITED_AXES = "android.hardware.sensor.gyroscope_limited_axes";
  public static final String FEATURE_SENSOR_GYROSCOPE_LIMITED_AXES_UNCALIBRATED = "android.hardware.sensor.gyroscope_limited_axes_uncalibrated";
  public static final String FEATURE_SENSOR_HEADING = "android.hardware.sensor.heading";
  public static final String FEATURE_SENSOR_HEART_RATE = "android.hardware.sensor.heartrate";
  public static final String FEATURE_SENSOR_HEART_RATE_ECG = "android.hardware.sensor.heartrate.ecg";
  public static final String FEATURE_SENSOR_HINGE_ANGLE = "android.hardware.sensor.hinge_angle";
  public static final String FEATURE_SENSOR_LIGHT = "android.hardware.sensor.light";
  public static final String FEATURE_SENSOR_PROXIMITY = "android.hardware.sensor.proximity";
  public static final String FEATURE_SENSOR_RELATIVE_HUMIDITY = "android.hardware.sensor.relative_humidity";
  public static final String FEATURE_SENSOR_STEP_COUNTER = "android.hardware.sensor.stepcounter";
  public static final String FEATURE_SENSOR_STEP_DETECTOR = "android.hardware.sensor.stepdetector";
  public static final String FEATURE_SE_OMAPI_ESE = "android.hardware.se.omapi.ese";
  public static final String FEATURE_SE_OMAPI_SD = "android.hardware.se.omapi.sd";
  public static final String FEATURE_SE_OMAPI_UICC = "android.hardware.se.omapi.uicc";
  public static final String FEATURE_SIP = "android.software.sip";
  public static final String FEATURE_SIP_VOIP = "android.software.sip.voip";
  public static final String FEATURE_STRONGBOX_KEYSTORE = "android.hardware.strongbox_keystore";
  public static final String FEATURE_TELECOM = "android.software.telecom";
  public static final String FEATURE_TELEPHONY_CALLING = "android.hardware.telephony.calling";
  public static final String FEATURE_TELEPHONY_CDMA = "android.hardware.telephony.cdma";
  public static final String FEATURE_TELEPHONY_DATA = "android.hardware.telephony.data";
  public static final String FEATURE_TELEPHONY_EUICC = "android.hardware.telephony.euicc";
  public static final String FEATURE_TELEPHONY_EUICC_MEP = "android.hardware.telephony.euicc.mep";
  public static final String FEATURE_TELEPHONY_GSM = "android.hardware.telephony.gsm";
  public static final String FEATURE_TELEPHONY_IMS = "android.hardware.telephony.ims";
  public static final String FEATURE_TELEPHONY_MBMS = "android.hardware.telephony.mbms";
  public static final String FEATURE_TELEPHONY_MESSAGING = "android.hardware.telephony.messaging";
  public static final String FEATURE_TELEPHONY_RADIO_ACCESS = "android.hardware.telephony.radio.access";
  public static final String FEATURE_TELEPHONY_SUBSCRIPTION = "android.hardware.telephony.subscription";
  public static final String FEATURE_TELEVISION = "android.hardware.type.television";
  public static final String FEATURE_TOUCHSCREEN_MULTITOUCH = "android.hardware.touchscreen.multitouch";
  public static final String FEATURE_TOUCHSCREEN_MULTITOUCH_DISTINCT = "android.hardware.touchscreen.multitouch.distinct";
  public static final String FEATURE_TOUCHSCREEN_MULTITOUCH_JAZZHAND = "android.hardware.touchscreen.multitouch.jazzhand";
  public static final String FEATURE_USB_ACCESSORY = "android.hardware.usb.accessory";
  public static final String FEATURE_USB_HOST = "android.hardware.usb.host";
  public static final String FEATURE_UWB = "android.hardware.uwb";
  public static final String FEATURE_VERIFIED_BOOT = "android.software.verified_boot";
  public static final String FEATURE_VR_HEADTRACKING = "android.hardware.vr.headtracking";
  public static final String FEATURE_VR_MODE = "android.software.vr.mode";
  public static final String FEATURE_VR_MODE_HIGH_PERFORMANCE = "android.hardware.vr.high_performance";
  public static final String FEATURE_VULKAN_DEQP_LEVEL = "android.software.vulkan.deqp.level";
  public static final String FEATURE_VULKAN_HARDWARE_COMPUTE = "android.hardware.vulkan.compute";
  public static final String FEATURE_VULKAN_HARDWARE_LEVEL = "android.hardware.vulkan.level";
  public static final String FEATURE_VULKAN_HARDWARE_VERSION = "android.hardware.vulkan.version";
  public static final String FEATURE_WALLET_LOCATION_BASED_SUGGESTIONS = "android.software.wallet_location_based_suggestions";
  public static final String FEATURE_WATCH = "android.hardware.type.watch";
  public static final String FEATURE_WEBVIEW = "android.software.webview";
  public static final String FEATURE_WIFI = "android.hardware.wifi";
  public static final String FEATURE_WIFI_AWARE = "android.hardware.wifi.aware";
  public static final String FEATURE_WIFI_DIRECT = "android.hardware.wifi.direct";
  public static final String FEATURE_WIFI_PASSPOINT = "android.hardware.wifi.passpoint";
  public static final String FEATURE_WIFI_RTT = "android.hardware.wifi.rtt";
  public static final String FEATURE_WINDOW_MAGNIFICATION = "android.software.window_magnification";
  public static final int FLAG_PERMISSION_WHITELIST_INSTALLER = 2;
  public static final int FLAG_PERMISSION_WHITELIST_SYSTEM = 1;
  public static final int FLAG_PERMISSION_WHITELIST_UPGRADE = 4;
  public static final int GET_ATTRIBUTIONS = -2147483648;
  public static final long GET_ATTRIBUTIONS_LONG = 2147483648l;
  public static final int GET_DISABLED_UNTIL_USED_COMPONENTS = 32768;
  public static final int GET_SIGNING_CERTIFICATES = 134217728;
  /** @hide install flags (PackageInstaller.SessionParams.installFlags) */
  public static final int INSTALL_ALLOW_TEST = 0x00000004, INSTALL_REQUEST_DOWNGRADE = 0x00000080,
      INSTALL_GRANT_ALL_REQUESTED_PERMISSIONS = 0x00000100, INSTALL_FORCE_PERMISSION_PROMPT = 0x00000400,
      INSTALL_INSTANT_APP = 0x00000800, INSTALL_DONT_KILL_APP = 0x00001000, INSTALL_FULL_APP = 0x00004000,
      INSTALL_ALLOCATE_AGGRESSIVE = 0x00008000, INSTALL_VIRTUAL_PRELOAD = 0x00010000, INSTALL_APEX = 0x00020000,
      INSTALL_ENABLE_ROLLBACK = 0x00040000, INSTALL_ALLOW_DOWNGRADE = 0x00100000, INSTALL_STAGED = 0x00200000,
      INSTALL_ALL_WHITELIST_RESTRICTED_PERMISSIONS = 0x00400000, INSTALL_REQUEST_UPDATE_OWNERSHIP = 1 << 25,
      INSTALL_UNARCHIVE = 1 << 30;
  /** @hide */
  public static final int ROLLBACK_DATA_POLICY_RESTORE = 0, ROLLBACK_USER_IMPACT_LOW = 0;
  public static final int INSTALL_REASON_DEVICE_RESTORE = 2;
  public static final int INSTALL_REASON_DEVICE_SETUP = 3;
  public static final int INSTALL_REASON_POLICY = 1;
  public static final int INSTALL_REASON_UNKNOWN = 0;
  public static final int INSTALL_REASON_USER = 4;
  public static final int INSTALL_SCENARIO_BULK = 2;
  public static final int INSTALL_SCENARIO_BULK_SECONDARY = 3;
  public static final int INSTALL_SCENARIO_DEFAULT = 0;
  public static final int INSTALL_SCENARIO_FAST = 1;
  public static final int MATCH_APEX = 1073741824;
  public static final long MATCH_ARCHIVED_PACKAGES = 4294967296l;
  public static final int MATCH_DIRECT_BOOT_AUTO = 268435456;
  public static final int MATCH_DIRECT_BOOT_AWARE = 524288;
  public static final int MATCH_DIRECT_BOOT_UNAWARE = 262144;
  public static final int MATCH_DISABLED_UNTIL_USED_COMPONENTS = 32768;
  public static final int MATCH_UNINSTALLED_PACKAGES = 8192;
  public static final long MAXIMUM_VERIFICATION_TIMEOUT = 3600000l;
  public static final String PROPERTY_COMPAT_OVERRIDE_LANDSCAPE_TO_PORTRAIT = "android.camera.PROPERTY_COMPAT_OVERRIDE_LANDSCAPE_TO_PORTRAIT";
  public static final String PROPERTY_MEDIA_CAPABILITIES = "android.media.PROPERTY_MEDIA_CAPABILITIES";
  public static final String PROPERTY_SELF_CERTIFIED_NETWORK_CAPABILITIES = "android.net.PROPERTY_SELF_CERTIFIED_NETWORK_CAPABILITIES";
  public static final String PROPERTY_SPECIAL_USE_FGS_SUBTYPE = "android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE";
  public static final int VERIFICATION_ALLOW = 1;
  public static final int VERIFICATION_REJECT = -1;
  public static final int VERSION_CODE_HIGHEST = -1;
  public static class NameNotFoundException extends Exception {
    public NameNotFoundException() {}
    public NameNotFoundException(String m) { super(m); }
  }
  public static final int GET_ACTIVITIES = 1, GET_RECEIVERS = 2, GET_SERVICES = 4, GET_PROVIDERS = 8, GET_INSTRUMENTATION = 16,
      GET_INTENT_FILTERS = 32, GET_SIGNATURES = 64, GET_RESOLVED_FILTER = 64, GET_META_DATA = 128, GET_GIDS = 256, GET_DISABLED_COMPONENTS = 512,
      GET_SHARED_LIBRARY_FILES = 1024, GET_URI_PERMISSION_PATTERNS = 2048, GET_PERMISSIONS = 4096, GET_UNINSTALLED_PACKAGES = 8192,
      GET_CONFIGURATIONS = 16384, MATCH_DEFAULT_ONLY = 65536, PERMISSION_GRANTED = 0, PERMISSION_DENIED = -1,
      COMPONENT_ENABLED_STATE_DEFAULT = 0, COMPONENT_ENABLED_STATE_ENABLED = 1, COMPONENT_ENABLED_STATE_DISABLED = 2, DONT_KILL_APP = 1;
  public static final String FEATURE_TOUCHSCREEN = "android.hardware.touchscreen", FEATURE_TELEPHONY = "android.hardware.telephony";

  android.content.Context ctx;
  public PackageManager(android.content.Context c) { ctx = c; }
  /** for subclasses (deprecated on the platform); the application's context */
  @Deprecated public PackageManager() { ctx = a2w.ActivityThread.application() != null ? a2w.ActivityThread.application() : a2w.ActivityThread.baseContext(); }
  String pkg() { return a2w.Res.pkg(); }

  public ApplicationInfo getApplicationInfo(String name, int flags) throws NameNotFoundException {
    if (a2w.gms.Gms.isPackage(name)) return a2w.gms.Gms.applicationInfo(name);   // Google Play services (microG)
    if (!pkg().equals(name)) throw new NameNotFoundException(name);
    return ApplicationInfo.app();
  }
  public android.content.res.Resources getResourcesForApplication(String name) throws NameNotFoundException {
    if (!pkg().equals(name) && !a2w.gms.Gms.isPackage(name)) throw new NameNotFoundException(name);
    return ctx.getResources();
  }
  public android.content.res.Resources getResourcesForApplication(ApplicationInfo app) throws NameNotFoundException {
    return getResourcesForApplication(app == null || app.packageName == null ? pkg() : app.packageName);
  }
  public android.content.res.Resources getResourcesForActivity(android.content.ComponentName activity) throws NameNotFoundException {
    return getResourcesForApplication(activity.getPackageName());
  }
  public PackageInfo getPackageInfo(String name, int flags) throws NameNotFoundException {
    if (a2w.gms.Gms.isPackage(name)) return a2w.gms.Gms.packageInfo(name, flags);   // Google Play services (microG)
    if (!pkg().equals(name)) throw new NameNotFoundException(name);
    PackageInfo p = new PackageInfo();
    p.packageName = name;
    p.versionName = a2w.Host.config("versionName");
    String vc = a2w.Host.config("versionCode");
    p.versionCode = vc == null ? 1 : Integer.parseInt(vc);
    p.applicationInfo = ApplicationInfo.app();
    p.signatures = new Signature[] {signature()};
    p.signingInfo = new SigningInfo(signingScheme(), java.util.Collections.singletonList(signature()), null, java.util.Collections.singletonList(signature()));
    if ((flags & GET_PERMISSIONS) != 0) {
      p.requestedPermissions = a2w.Res.permissions();
      p.requestedPermissionsFlags = new int[p.requestedPermissions.length];
      java.util.Arrays.fill(p.requestedPermissionsFlags, PackageInfo.REQUESTED_PERMISSION_GRANTED);
    }
    p.firstInstallTime = p.lastUpdateTime = System.currentTimeMillis();
    return p;
  }
  public Intent getLaunchIntentForPackage(String name) {
    if (!pkg().equals(name)) return null;
    String launcher = a2w.Res.launcher();
    if (launcher == null) return null;   // (no launcher activity)
    Intent i = new Intent(Intent.ACTION_MAIN);
    i.addCategory(Intent.CATEGORY_LAUNCHER);
    i.setClassName(name, launcher);
    return i;
  }
  public List<ResolveInfo> queryIntentActivities(Intent i, int flags) { return query(a2w.Intents.ACTIVITIES, i); }
  public List<ResolveInfo> queryIntentServices(Intent i, int flags) {
    return a2w.gms.Gms.targets(i) ? a2w.gms.Gms.queryServices(i) : query(a2w.Intents.SERVICES, i);
  }
  public List<ResolveInfo> queryBroadcastReceivers(Intent i, int flags) {
    return a2w.gms.Gms.targets(i) ? a2w.gms.Gms.queryReceivers(i) : query(a2w.Intents.RECEIVERS, i);
  }
  public List<ResolveInfo> queryIntentContentProviders(Intent i, int flags) { return query(a2w.Intents.PROVIDERS, i); }
  public ResolveInfo resolveActivity(Intent i, int flags) { List<ResolveInfo> l = queryIntentActivities(i, flags); return l.isEmpty() ? null : l.get(0); }
  public ResolveInfo resolveService(Intent i, int flags) { List<ResolveInfo> l = queryIntentServices(i, flags); return l.isEmpty() ? null : l.get(0); }
  List<ResolveInfo> query(String kind, Intent i) {
    ArrayList<ResolveInfo> out = new ArrayList<>();
    for (String cls : a2w.Intents.resolve(kind, i)) {
      if (disabled(cls)) continue;
      ResolveInfo r = new ResolveInfo();
      ComponentName c = new ComponentName(pkg(), cls);
      try {
        if (kind.equals(a2w.Intents.SERVICES)) r.serviceInfo = fill(new ServiceInfo(), kind, c);
        else if (kind.equals(a2w.Intents.PROVIDERS)) r.providerInfo = fill(new ProviderInfo(), kind, c);
        else r.activityInfo = fill(new ActivityInfo(), kind, c);
      } catch (NameNotFoundException e) {
        ActivityInfo ai = new ActivityInfo(); ai.name = cls; ai.packageName = pkg(); ai.applicationInfo = ApplicationInfo.app();
        if (kind.equals(a2w.Intents.SERVICES)) { ServiceInfo si = new ServiceInfo(); si.name = cls; si.packageName = pkg(); r.serviceInfo = si; } else r.activityInfo = ai;
      }
      r.match = 0x108000; r.isDefault = true;
      out.add(r);
    }
    return out;
  }
  public android.graphics.drawable.Drawable getDefaultActivityIcon() {
    int id = a2w.Res.id("mipmap", "ic_launcher");
    if (id == 0) id = a2w.Res.id("drawable", "icon");
    if (id == 0) id = a2w.Res.id("drawable", "ic_launcher");
    try { return id == 0 ? new android.graphics.drawable.ColorDrawable(0) : ctx.getResources().getDrawable(id); } catch (RuntimeException e) { return new android.graphics.drawable.ColorDrawable(0); }
  }
  /** the app itself, and Google Play services when the page has them: other packages are not visible on the page */
  public List<PackageInfo> getInstalledPackages(int flags) {
    ArrayList<PackageInfo> l = new ArrayList<>();
    try { l.add(getPackageInfo(pkg(), flags)); } catch (NameNotFoundException e) { }
    for (String g : GMS) if (a2w.gms.Gms.isPackage(g)) l.add(a2w.gms.Gms.packageInfo(g, flags));
    return l;
  }
  public List<ApplicationInfo> getInstalledApplications(int flags) {
    ArrayList<ApplicationInfo> l = new ArrayList<>();
    l.add(ApplicationInfo.app());
    for (String g : GMS) if (a2w.gms.Gms.isPackage(g)) l.add(a2w.gms.Gms.applicationInfo(g));
    return l;
  }
  static final String[] GMS = {a2w.gms.Gms.PACKAGE, a2w.gms.Gms.GSF, a2w.gms.Gms.VENDING};
  public int checkPermission(String perm, String pkg) { return PERMISSION_GRANTED; }
  /** the features the page has (Device: sensors, location; the screen and touch input) */
  public boolean hasSystemFeature(String f) { return f != null && features().contains(f); }
  public CharSequence getApplicationLabel(ApplicationInfo i) {
    if (i != null && i.packageName != null && !pkg().equals(i.packageName)) {
      // another package: an archive's (getPackageArchiveInfo)
      if (i.nonLocalizedLabel != null) return i.nonLocalizedLabel;
      CharSequence l = getText(i.packageName, i.labelRes, i);
      return l != null ? l : i.packageName;
    }
    // the app's: its manifest label (text or a string resource), else app_name, else the package name
    ApplicationInfo a = ApplicationInfo.app();
    if (a.nonLocalizedLabel != null) return a.nonLocalizedLabel;
    int id = a.labelRes != 0 ? a.labelRes : a2w.Res.id("string", "app_name");
    return id != 0 ? ctx.getText(id) : pkg();
  }
  public android.graphics.drawable.Drawable getApplicationIcon(String p) throws NameNotFoundException { return ctx.getResources().getDrawable(a2w.Res.id("drawable", "icon")); }
  public android.graphics.drawable.Drawable getApplicationIcon(ApplicationInfo i) {
    if (i != null && i.packageName != null && !pkg().equals(i.packageName)) {
      android.graphics.drawable.Drawable d = getDrawable(i.packageName, i.icon, i);
      return d != null ? d : getDefaultActivityIcon();
    }
    int id = i != null && i.icon != 0 ? i.icon : a2w.Res.id("drawable", "icon");
    if (id == 0) return getDefaultActivityIcon();
    try { return ctx.getResources().getDrawable(id); } catch (RuntimeException e) { return getDefaultActivityIcon(); }
  }
  public ActivityInfo getActivityInfo(ComponentName c, int flags) throws NameNotFoundException { return fill(new ActivityInfo(), "activities", c); }
  public ActivityInfo getReceiverInfo(ComponentName c, int flags) throws NameNotFoundException { return fill(new ActivityInfo(), "receivers", c); }
  public ServiceInfo getServiceInfo(ComponentName c, int flags) throws NameNotFoundException { return fill(new ServiceInfo(), "services", c); }
  public ProviderInfo getProviderInfo(ComponentName c, int flags) throws NameNotFoundException { return fill(new ProviderInfo(), "providers", c); }
  /** a manifest component's info, with its meta-data; NameNotFoundException when the manifest has no such component */
  <T extends PackageItemInfo> T fill(T info, String kind, ComponentName c) throws NameNotFoundException {
    String meta = a2w.Res.metaJoined(kind, c.getClassName());
    if (meta == null) throw new NameNotFoundException(c.flattenToString());
    info.name = c.getClassName();
    info.packageName = c.getPackageName();
    info.metaData = metaBundle(meta);
    String cls = c.getClassName();
    ApplicationInfo app = ApplicationInfo.app();
    String label = a2w.Res.componentAttr(kind, cls, "label");
    if (label != null) { if (a2w.Values.isRef(label)) info.labelRes = a2w.Values.refId(label); else info.nonLocalizedLabel = label; }
    info.icon = ref(a2w.Res.componentAttr(kind, cls, "icon"));
    info.logo = ref(a2w.Res.componentAttr(kind, cls, "logo"));
    info.banner = ref(a2w.Res.componentAttr(kind, cls, "banner"));
    if (info instanceof ComponentInfo) {
      ComponentInfo ci = (ComponentInfo) info;
      ci.applicationInfo = app;
      ci.enabled = bool(a2w.Res.componentAttr(kind, cls, "enabled"), true);
      String exported = a2w.Res.componentAttr(kind, cls, "exported");
      // without the attribute: exported when it has intent filters (providers: before API 17)
      boolean filters = !kind.equals(a2w.Intents.PROVIDERS) && hasFilters(kind, cls);
      ci.exported = exported != null ? bool(exported, false) : kind.equals(a2w.Intents.PROVIDERS) ? app.targetSdkVersion < 17 : filters;
      String proc = a2w.Res.componentAttr(kind, cls, "process");
      ci.processName = proc == null ? app.processName : proc.startsWith(":") ? app.packageName + proc : proc;
      ci.directBootAware = bool(a2w.Res.componentAttr(kind, cls, "directBootAware"), false);
      ci.descriptionRes = ref(a2w.Res.componentAttr(kind, cls, "description"));
      ci.splitName = a2w.Res.componentAttr(kind, cls, "splitName");
      String tags = a2w.Res.componentAttr(kind, cls, "attributionTags");
      if (tags != null) ci.attributionTags = tags.split("\\|");
    }
    if (info instanceof ActivityInfo) {
      ActivityInfo a = (ActivityInfo) info;
      a.theme = ref(a2w.Res.componentAttr(kind, cls, "theme"));
      a.launchMode = indexOf(a2w.Res.componentAttr(kind, cls, "launchMode"), LAUNCH_MODES, 0);
      a.screenOrientation = indexOf(a2w.Res.componentAttr(kind, cls, "screenOrientation"), ORIENTATIONS, -1);
      a.configChanges = flags(a2w.Res.componentAttr(kind, cls, "configChanges"), CONFIG_NAMES, CONFIG_BITS);
      a.softInputMode = flags(a2w.Res.componentAttr(kind, cls, "windowSoftInputMode"), SOFT_INPUT_NAMES, SOFT_INPUT_BITS);
      String aff = a2w.Res.componentAttr(kind, cls, "taskAffinity");
      a.taskAffinity = aff == null ? (app.taskAffinity != null ? app.taskAffinity : app.packageName) : aff.isEmpty() ? null : aff;
      String perm = a2w.Res.componentAttr(kind, cls, "permission");
      a.permission = perm != null ? perm : app.permission;
      String parent = a2w.Res.componentAttr(kind, cls, "parentActivityName");
      if (parent != null) a.parentActivityName = parent.startsWith(".") ? app.packageName + parent : parent;
      a.targetActivity = a2w.Res.componentAttr(kind, cls, "targetActivity");
      a.documentLaunchMode = indexOf(a2w.Res.componentAttr(kind, cls, "documentLaunchMode"), new String[] {"none", "intoExisting", "always", "never"}, 0);
      a.persistableMode = indexOf(a2w.Res.componentAttr(kind, cls, "persistableMode"), new String[] {"persistRootOnly", "persistNever", "persistAcrossReboots"}, 0);
      String max = a2w.Res.componentAttr(kind, cls, "maxRecents");
      a.maxRecents = max == null ? 16 : intOf(max, 16);
      a.uiOptions = "splitActionBarWhenNarrow".equals(a2w.Res.componentAttr(kind, cls, "uiOptions")) ? ActivityInfo.UIOPTION_SPLIT_ACTION_BAR_WHEN_NARROW : app.uiOptions;
      a.colorMode = indexOf(a2w.Res.componentAttr(kind, cls, "colorMode"), new String[] {"default", "wideColorGamut", "hdr"}, 0);
      int f = 0;
      String[][] bits = {{"multiprocess", "1"}, {"finishOnTaskLaunch", "2"}, {"clearTaskOnLaunch", "4"}, {"alwaysRetainTaskState", "8"},
          {"stateNotNeeded", "16"}, {"excludeFromRecents", "32"}, {"allowTaskReparenting", "64"}, {"noHistory", "128"},
          {"immersive", "2048"}, {"relinquishTaskIdentity", "4096"}, {"resumeWhilePausing", "16384"}, {"preferMinimalPostProcessing", "33554432"}};
      for (String[] bit : bits) if (bool(a2w.Res.componentAttr(kind, cls, bit[0]), false)) f |= Integer.parseInt(bit[1]);
      if (bool(a2w.Res.componentAttr(kind, cls, "hardwareAccelerated"), app.targetSdkVersion >= 14)) f |= ActivityInfo.FLAG_HARDWARE_ACCELERATED;
      a.flags = f;
    }
    if (info instanceof ServiceInfo) {
      ServiceInfo si = (ServiceInfo) info;
      String perm = a2w.Res.componentAttr(kind, cls, "permission");
      si.permission = perm != null ? perm : app.permission;
      int f = 0;
      if (bool(a2w.Res.componentAttr(kind, cls, "stopWithTask"), false)) f |= ServiceInfo.FLAG_STOP_WITH_TASK;
      if (bool(a2w.Res.componentAttr(kind, cls, "isolatedProcess"), false)) f |= ServiceInfo.FLAG_ISOLATED_PROCESS;
      if (bool(a2w.Res.componentAttr(kind, cls, "externalService"), false)) f |= ServiceInfo.FLAG_EXTERNAL_SERVICE;
      if (bool(a2w.Res.componentAttr(kind, cls, "useAppZygote"), false)) f |= ServiceInfo.FLAG_USE_APP_ZYGOTE;
      si.flags = f;
      si.mForegroundServiceType = flags(a2w.Res.componentAttr(kind, cls, "foregroundServiceType"), FGS_NAMES, FGS_BITS);
    }
    if (info instanceof ProviderInfo) {
      ProviderInfo p = (ProviderInfo) info;
      String perm = a2w.Res.componentAttr(kind, cls, "permission");
      String rp = a2w.Res.componentAttr(kind, cls, "readPermission"), wp = a2w.Res.componentAttr(kind, cls, "writePermission");
      p.readPermission = rp != null ? rp : perm != null ? perm : app.permission;
      p.writePermission = wp != null ? wp : perm != null ? perm : app.permission;
      p.grantUriPermissions = bool(a2w.Res.componentAttr(kind, cls, "grantUriPermissions"), false);
      p.forceUriPermissions = bool(a2w.Res.componentAttr(kind, cls, "forceUriPermissions"), false);
      p.multiprocess = bool(a2w.Res.componentAttr(kind, cls, "multiprocess"), false);
      p.initOrder = intOf(a2w.Res.componentAttr(kind, cls, "initOrder"), 0);
      p.isSyncable = bool(a2w.Res.componentAttr(kind, cls, "syncable"), false);
      for (String[] pr : providers()) if (pr[0].equals(cls)) p.authority = pr[1].isEmpty() ? null : pr[1];
    }
    return info;
  }
  private static boolean hasFilters(String kind, String cls) { return a2w.Res.componentHasFilters(kind, cls); }
  static final String[] LAUNCH_MODES = {"standard", "singleTop", "singleTask", "singleInstance", "singleInstancePerTask"};
  static final String[] ORIENTATIONS = {"landscape", "portrait", "user", "behind", "sensor", "nosensor", "sensorLandscape", "sensorPortrait",
      "reverseLandscape", "reversePortrait", "fullSensor", "userLandscape", "userPortrait", "fullUser", "locked"};
  static final String[] CONFIG_NAMES = {"mcc", "mnc", "locale", "touchscreen", "keyboard", "keyboardHidden", "navigation", "orientation",
      "screenLayout", "uiMode", "screenSize", "smallestScreenSize", "density", "layoutDirection", "colorMode", "grammaticalGender",
      "fontWeightAdjustment", "fontScale"};
  static final int[] CONFIG_BITS = {1, 2, 4, 8, 16, 32, 64, 128, 256, 512, 1024, 2048, 4096, 8192, 16384, 32768, 0x10000000, 0x40000000};
  static final String[] SOFT_INPUT_NAMES = {"stateUnspecified", "stateUnchanged", "stateHidden", "stateAlwaysHidden", "stateVisible",
      "stateAlwaysVisible", "adjustUnspecified", "adjustResize", "adjustPan", "adjustNothing"};
  static final int[] SOFT_INPUT_BITS = {0, 1, 2, 3, 4, 5, 0, 0x10, 0x20, 0x30};
  static final String[] FGS_NAMES = {"dataSync", "mediaPlayback", "phoneCall", "location", "connectedDevice", "mediaProjection", "camera",
      "microphone", "health", "remoteMessaging", "systemExempted", "shortService", "fileManagement", "mediaProcessing", "specialUse"};
  static final int[] FGS_BITS = {1, 2, 4, 8, 16, 32, 64, 128, 256, 512, 1024, 2048, 4096, 8192, 0x40000000};
  /** a reference attribute's resource id; 0 for none */
  static int ref(String v) { return v != null && a2w.Values.isRef(v) ? a2w.Values.refId(v) : 0; }
  /** a boolean attribute: "true", "false", or a reference to a bool resource */
  static boolean bool(String v, boolean def) {
    if (v == null) return def;
    if (a2w.Values.isRef(v)) { int id = a2w.Values.refId(v); return id != 0 ? a2w.Res.bool(id) : def; }
    return "true".equalsIgnoreCase(v.trim()) || "-1".equals(v.trim());
  }
  static int intOf(String v, int def) {
    if (v == null) return def;
    try { return v.startsWith("0x") ? (int) Long.parseLong(v.substring(2), 16) : Integer.parseInt(v.trim()); } catch (NumberFormatException e) { return def; }
  }
  /** an enum attribute, written by name or as its number */
  static int indexOf(String v, String[] names, int def) {
    if (v == null) return def;
    for (int i = 0; i < names.length; i++) if (names[i].equals(v)) return i;
    if ("unspecified".equals(v)) return -1;
    return intOf(v, def);
  }
  /** a flags attribute: names joined with '|', or a number */
  static int flags(String v, String[] names, int[] bits) {
    if (v == null || v.isEmpty()) return 0;
    if (Character.isDigit(v.charAt(0))) return intOf(v, 0);
    int r = 0;
    for (String part : v.split("\\|")) {
      for (int i = 0; i < names.length; i++) if (names[i].equals(part.trim())) r |= bits[i];
    }
    return r;
  }
  /** manifest meta-data ("name\u0001value..." from res.json) as the typed Bundle Android builds */
  static android.os.Bundle metaBundle(String joined) {
    android.os.Bundle b = new android.os.Bundle();
    if (joined == null || joined.isEmpty()) return b;
    String[] kv = a2w.Res.split(joined);
    for (int i = 0; i + 1 < kv.length; i += 2) {
      String k = kv[i], v = kv[i + 1];
      if (v.equals("true") || v.equals("false")) b.putBoolean(k, Boolean.parseBoolean(v));
      else if (v.startsWith("@")) b.putInt(k, a2w.Values.refId(v));
      else if (v.matches("-?\\d+")) { try { b.putInt(k, Integer.parseInt(v)); } catch (NumberFormatException e) { b.putString(k, v); } }
      else if (v.matches("-?\\d*\\.\\d+")) b.putFloat(k, Float.parseFloat(v));
      else b.putString(k, v);
    }
    return b;
  }
  // ------------------------------------------------------------ enabled states (kept for the session; resolution skips disabled components)
  public static final int COMPONENT_ENABLED_STATE_DISABLED_USER = 3, COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED = 4, SYNCHRONOUS = 2;
  public static final int MATCH_DISABLED_COMPONENTS = 0x200, MATCH_ALL = 0x20000, MATCH_SYSTEM_ONLY = 0x100000;
  static final java.util.HashMap<String, Integer> sEnabled = new java.util.HashMap<>();
  public void setComponentEnabledSetting(ComponentName c, int s, int f) {
    if (!pkg().equals(c.getPackageName())) throw new SecurityException("Attempt to change component state; pid=" + android.os.Process.myPid() + ", uid=" + android.os.Process.myUid() + ", component=" + c);
    if (a2w.Res.metaJoined("activities", c.getClassName()) == null && a2w.Res.metaJoined("services", c.getClassName()) == null
        && a2w.Res.metaJoined("receivers", c.getClassName()) == null && a2w.Res.metaJoined("providers", c.getClassName()) == null) {
      throw new IllegalArgumentException("Component class " + c.getClassName() + " does not exist in " + c.getPackageName());
    }
    sEnabled.put(c.flattenToString(), s);
  }
  public void setComponentEnabledSettings(List<ComponentEnabledSetting> settings) {
    for (ComponentEnabledSetting e : settings) {
      if (e.isComponent()) setComponentEnabledSetting(e.getComponentName(), e.getEnabledState(), e.getEnabledFlags());
      else setApplicationEnabledSetting(e.getPackageName(), e.getEnabledState(), e.getEnabledFlags());
    }
  }
  public int getComponentEnabledSetting(ComponentName c) {
    if (!pkg().equals(c.getPackageName())) throw new IllegalArgumentException("Unknown component: " + c);
    Integer s = sEnabled.get(c.flattenToString());
    return s == null ? COMPONENT_ENABLED_STATE_DEFAULT : s;
  }
  public void setApplicationEnabledSetting(String packageName, int newState, int flags) {
    if (!pkg().equals(packageName)) throw new IllegalArgumentException("Unknown package: " + packageName);
    sEnabled.put(packageName, newState);
  }
  public int getApplicationEnabledSetting(String packageName) {
    if (a2w.gms.Gms.isPackage(packageName)) return COMPONENT_ENABLED_STATE_DEFAULT;
    if (!pkg().equals(packageName)) throw new IllegalArgumentException("Unknown package: " + packageName);
    Integer s = sEnabled.get(packageName);
    return s == null ? COMPONENT_ENABLED_STATE_DEFAULT : s;
  }
  /** a component explicitly disabled */
  boolean disabled(String cls) {
    Integer s = sEnabled.get(new ComponentName(pkg(), cls).flattenToString());
    return s != null && (s == COMPONENT_ENABLED_STATE_DISABLED || s == COMPONENT_ENABLED_STATE_DISABLED_USER);
  }
  public String getInstallerPackageName(String p) { return "com.android.vending"; }
  public void setInstallerPackageName(String targetPackage, String installerPackageName) {
    throw new SecurityException("Caller " + pkg() + " does not have permission to change the installer of " + targetPackage);
  }
  public InstallSourceInfo getInstallSourceInfo(String packageName) throws NameNotFoundException {
    if (!pkg().equals(packageName)) throw new NameNotFoundException(packageName);
    return new InstallSourceInfo((a2w.Hidden) null);
  }

  // ------------------------------------------------------------ API 33 flag objects
  public static final class PackageInfoFlags {
    private final long mValue;
    private PackageInfoFlags(long value) { mValue = value; }
    public long getValue() { return mValue; }
    public static PackageInfoFlags of(long value) { return new PackageInfoFlags(value); }
  }
  public static final class ApplicationInfoFlags {
    private final long mValue;
    private ApplicationInfoFlags(long value) { mValue = value; }
    public long getValue() { return mValue; }
    public static ApplicationInfoFlags of(long value) { return new ApplicationInfoFlags(value); }
  }
  public static final class ComponentInfoFlags {
    private final long mValue;
    private ComponentInfoFlags(long value) { mValue = value; }
    public long getValue() { return mValue; }
    public static ComponentInfoFlags of(long value) { return new ComponentInfoFlags(value); }
  }
  public static final class ResolveInfoFlags {
    private final long mValue;
    private ResolveInfoFlags(long value) { mValue = value; }
    public long getValue() { return mValue; }
    public static ResolveInfoFlags of(long value) { return new ResolveInfoFlags(value); }
  }
  public static final class ComponentEnabledSetting implements android.os.Parcelable {
    private final String mPackageName;
    private final ComponentName mComponentName;
    private final int mEnabledState, mEnabledFlags;
    public ComponentEnabledSetting(ComponentName componentName, int newState, int flags) {
      if (componentName == null) throw new NullPointerException("componentName");
      mPackageName = componentName.getPackageName(); mComponentName = componentName; mEnabledState = newState; mEnabledFlags = flags;
    }
    private ComponentEnabledSetting(String packageName, ComponentName c, int newState, int flags) {
      mPackageName = packageName; mComponentName = c; mEnabledState = newState; mEnabledFlags = flags;
    }
    public ComponentName getComponentName() { return mComponentName; }
    public int getEnabledState() { return mEnabledState; }
    public int getEnabledFlags() { return mEnabledFlags; }
    String getPackageName() { return mPackageName; }
    boolean isComponent() { return mComponentName != null; }
    @Override public int describeContents() { return 0; }
    @Override public void writeToParcel(android.os.Parcel dest, int flags) {
      dest.writeString(mPackageName);
      dest.writeString(mComponentName == null ? null : mComponentName.flattenToString());
      dest.writeInt(mEnabledState);
      dest.writeInt(mEnabledFlags);
    }
    public static final android.os.Parcelable.Creator<ComponentEnabledSetting> CREATOR = new android.os.Parcelable.Creator<ComponentEnabledSetting>() {
      @Override public ComponentEnabledSetting createFromParcel(android.os.Parcel in) {
        String p = in.readString(), c = in.readString();
        return new ComponentEnabledSetting(p, c == null ? null : ComponentName.unflattenFromString(c), in.readInt(), in.readInt());
      }
      @Override public ComponentEnabledSetting[] newArray(int size) { return new ComponentEnabledSetting[size]; }
    };
  }
  /** a &lt;property&gt; of the manifest (API 31) */
  public static final class Property implements android.os.Parcelable {
    private static final int TYPE_BOOLEAN = 1, TYPE_FLOAT = 2, TYPE_INTEGER = 3, TYPE_RESOURCE = 4, TYPE_STRING = 5;
    private final String mName, mPackageName, mClassName, mStringValue;
    private final int mType, mIntegerValue;
    private final boolean mBooleanValue;
    private final float mFloatValue;
    Property(String name, int type, String packageName, String className, boolean b, int i, float f, String s) {
      mName = name; mType = type; mPackageName = packageName; mClassName = className; mBooleanValue = b; mIntegerValue = i;
      mFloatValue = f; mStringValue = s;
    }
    public String getName() { return mName; }
    public String getPackageName() { return mPackageName; }
    public String getClassName() { return mClassName; }
    public boolean getBoolean() { return mBooleanValue; }
    public boolean isBoolean() { return mType == TYPE_BOOLEAN; }
    public float getFloat() { return mFloatValue; }
    public boolean isFloat() { return mType == TYPE_FLOAT; }
    public int getInteger() { return mType == TYPE_INTEGER ? mIntegerValue : 0; }
    public boolean isInteger() { return mType == TYPE_INTEGER; }
    public int getResourceId() { return mType == TYPE_RESOURCE ? mIntegerValue : 0; }
    public boolean isResourceId() { return mType == TYPE_RESOURCE; }
    public String getString() { return mStringValue; }
    public boolean isString() { return mType == TYPE_STRING; }
    @Override public boolean equals(Object obj) {
      if (!(obj instanceof Property)) return false;
      Property o = (Property) obj;
      return mType == o.mType && java.util.Objects.equals(mName, o.mName) && java.util.Objects.equals(mPackageName, o.mPackageName)
          && java.util.Objects.equals(mClassName, o.mClassName) && mBooleanValue == o.mBooleanValue && mIntegerValue == o.mIntegerValue
          && Float.compare(mFloatValue, o.mFloatValue) == 0 && java.util.Objects.equals(mStringValue, o.mStringValue);
    }
    @Override public int hashCode() { return java.util.Objects.hash(mName, mType, mPackageName, mClassName, mBooleanValue, mFloatValue, mIntegerValue, mStringValue); }
    @Override public int describeContents() { return 0; }
    @Override public void writeToParcel(android.os.Parcel dest, int flags) {
      dest.writeString(mName); dest.writeInt(mType); dest.writeString(mPackageName); dest.writeString(mClassName);
      dest.writeInt(mBooleanValue ? 1 : 0); dest.writeInt(mIntegerValue); dest.writeFloat(mFloatValue); dest.writeString(mStringValue);
    }
    public static final android.os.Parcelable.Creator<Property> CREATOR = new android.os.Parcelable.Creator<Property>() {
      @Override public Property createFromParcel(android.os.Parcel in) {
        return new Property(in.readString(), in.readInt(), in.readString(), in.readString(), in.readInt() != 0, in.readInt(), in.readFloat(), in.readString());
      }
      @Override public Property[] newArray(int size) { return new Property[size]; }
    };
  }
  public interface OnChecksumsReadyListener { void onChecksumsReady(List<ApkChecksum> checksums); }

  public ApplicationInfo getApplicationInfo(String packageName, ApplicationInfoFlags flags) throws NameNotFoundException { return getApplicationInfo(packageName, (int) flags.getValue()); }
  public PackageInfo getPackageInfo(String packageName, PackageInfoFlags flags) throws NameNotFoundException { return getPackageInfo(packageName, (int) flags.getValue()); }
  public PackageInfo getPackageInfo(VersionedPackage versionedPackage, int flags) throws NameNotFoundException {
    PackageInfo p = getPackageInfo(versionedPackage.getPackageName(), flags);
    long v = versionedPackage.getLongVersionCode();
    if (v != -1 && v != p.versionCode) throw new NameNotFoundException(versionedPackage.toString());
    return p;
  }
  public PackageInfo getPackageInfo(VersionedPackage versionedPackage, PackageInfoFlags flags) throws NameNotFoundException { return getPackageInfo(versionedPackage, (int) flags.getValue()); }
  public List<PackageInfo> getInstalledPackages(PackageInfoFlags flags) { return getInstalledPackages((int) flags.getValue()); }
  public List<ApplicationInfo> getInstalledApplications(ApplicationInfoFlags flags) { return getInstalledApplications((int) flags.getValue()); }
  public ActivityInfo getActivityInfo(ComponentName component, ComponentInfoFlags flags) throws NameNotFoundException { return getActivityInfo(component, (int) flags.getValue()); }
  public ActivityInfo getReceiverInfo(ComponentName component, ComponentInfoFlags flags) throws NameNotFoundException { return getReceiverInfo(component, (int) flags.getValue()); }
  public ServiceInfo getServiceInfo(ComponentName component, ComponentInfoFlags flags) throws NameNotFoundException { return getServiceInfo(component, (int) flags.getValue()); }
  public ProviderInfo getProviderInfo(ComponentName component, ComponentInfoFlags flags) throws NameNotFoundException { return getProviderInfo(component, (int) flags.getValue()); }
  public List<ResolveInfo> queryIntentActivities(Intent intent, ResolveInfoFlags flags) { return queryIntentActivities(intent, (int) flags.getValue()); }
  public List<ResolveInfo> queryIntentServices(Intent intent, ResolveInfoFlags flags) { return queryIntentServices(intent, (int) flags.getValue()); }
  public List<ResolveInfo> queryBroadcastReceivers(Intent intent, ResolveInfoFlags flags) { return queryBroadcastReceivers(intent, (int) flags.getValue()); }
  public List<ResolveInfo> queryIntentContentProviders(Intent intent, ResolveInfoFlags flags) { return queryIntentContentProviders(intent, (int) flags.getValue()); }
  public ResolveInfo resolveActivity(Intent intent, ResolveInfoFlags flags) { return resolveActivity(intent, (int) flags.getValue()); }
  public ResolveInfo resolveService(Intent intent, ResolveInfoFlags flags) { return resolveService(intent, (int) flags.getValue()); }
  public List<ResolveInfo> queryIntentActivityOptions(ComponentName caller, Intent[] specifics, Intent intent, int flags) {
    ArrayList<ResolveInfo> out = new ArrayList<>();
    java.util.HashSet<String> seen = new java.util.HashSet<>();
    if (specifics != null) {
      for (Intent sp : specifics) {
        if (sp == null) continue;
        for (ResolveInfo r : queryIntentActivities(sp, flags)) {
          if (seen.add(r.activityInfo.name)) { r.specificIndex = out.size(); out.add(r); }
        }
      }
    }
    for (ResolveInfo r : queryIntentActivities(intent, flags)) if (seen.add(r.activityInfo.name)) out.add(r);
    return out;
  }
  public List<ResolveInfo> queryIntentActivityOptions(ComponentName caller, List<Intent> specifics, Intent intent, ResolveInfoFlags flags) {
    return queryIntentActivityOptions(caller, specifics == null ? null : specifics.toArray(new Intent[0]), intent, (int) flags.getValue());
  }

  // ------------------------------------------------------------ content providers of the manifest
  /** the manifest's providers: class name and authorities */
  private static List<String[]> providers() {
    ArrayList<String[]> l = new ArrayList<>();
    String j = a2w.Res.componentsJoined("providers");
    if (j == null || j.isEmpty()) return l;
    String[] kv = a2w.Res.split(j);
    for (int i = 0; i + 1 < kv.length; i += 2) l.add(new String[] {kv[i], kv[i + 1]});
    return l;
  }
  public ProviderInfo resolveContentProvider(String authority, int flags) {
    ProviderInfo gms = a2w.gms.Gms.providerInfo(authority);
    if (gms != null) return gms;
    for (String[] pr : providers()) {
      String cls = pr[0], auth = pr[1];
      for (String a : auth.split(";")) {
        if (a.trim().equals(authority)) {
          try {
            ProviderInfo p = getProviderInfo(new ComponentName(pkg(), cls), flags);
            p.authority = auth;
            return p;
          } catch (NameNotFoundException e) { return null; }
        }
      }
    }
    return null;
  }
  public ProviderInfo resolveContentProvider(String authority, ComponentInfoFlags flags) { return resolveContentProvider(authority, (int) flags.getValue()); }
  public List<ProviderInfo> queryContentProviders(String processName, int uid, int flags) {
    ArrayList<ProviderInfo> l = new ArrayList<>();
    if (uid != android.os.Process.myUid()) return l;
    for (String[] pr : providers()) {
      try {
        ProviderInfo p = getProviderInfo(new ComponentName(pkg(), pr[0]), flags);
        p.authority = pr[1];
        l.add(p);
      } catch (NameNotFoundException e) { }
    }
    return l;
  }
  public List<ProviderInfo> queryContentProviders(String processName, int uid, ComponentInfoFlags flags) { return queryContentProviders(processName, uid, (int) flags.getValue()); }

  // ------------------------------------------------------------ the app's identity
  public String getNameForUid(int uid) {
    if (uid == android.os.Process.myUid()) return pkg();
    String[] g = a2w.gms.Gms.packagesForUid(uid);
    return g == null ? null : uid == a2w.gms.Gms.UID ? "com.google.uid.shared:" + uid : g[0];
  }
  public String[] getPackagesForUid(int uid) { return uid == android.os.Process.myUid() ? new String[] {pkg()} : a2w.gms.Gms.packagesForUid(uid); }
  public int getPackageUid(String packageName, int flags) throws NameNotFoundException {
    if (a2w.gms.Gms.isPackage(packageName)) return a2w.gms.Gms.uid(packageName);
    if (!pkg().equals(packageName)) throw new NameNotFoundException(packageName);
    return android.os.Process.myUid();
  }
  public int getPackageUid(String packageName, PackageInfoFlags flags) throws NameNotFoundException { return getPackageUid(packageName, (int) flags.getValue()); }
  public int[] getPackageGids(String packageName) throws NameNotFoundException { return getPackageGids(packageName, 0); }
  public int[] getPackageGids(String packageName, int flags) throws NameNotFoundException {
    if (!pkg().equals(packageName)) throw new NameNotFoundException(packageName);
    return new int[] {3003};   // inet: apps have the INTERNET permission's group
  }
  public int[] getPackageGids(String packageName, PackageInfoFlags flags) throws NameNotFoundException { return getPackageGids(packageName, (int) flags.getValue()); }
  public String[] currentToCanonicalPackageNames(String[] packageNames) { return packageNames.clone(); }
  public String[] canonicalToCurrentPackageNames(String[] packageNames) { return packageNames.clone(); }
  public int getTargetSdkVersion(String packageName) throws NameNotFoundException {
    if (!pkg().equals(packageName)) throw new NameNotFoundException(packageName);
    int t = a2w.Res.targetSdk();
    return t > 0 ? t : android.os.Build.VERSION.SDK_INT;
  }
  public boolean canPackageQuery(String sourcePackageName, String targetPackageName) throws NameNotFoundException {
    if (!pkg().equals(sourcePackageName)) throw new NameNotFoundException(sourcePackageName);
    if (!pkg().equals(targetPackageName)) throw new NameNotFoundException(targetPackageName);
    return true;
  }
  public boolean[] canPackageQuery(String sourcePackageName, String[] targetPackageNames) throws NameNotFoundException {
    boolean[] r = new boolean[targetPackageNames.length];
    for (int i = 0; i < r.length; i++) r[i] = canPackageQuery(sourcePackageName, targetPackageNames[i]);
    return r;
  }
  public List<PackageInfo> getPackagesHoldingPermissions(String[] permissions, int flags) {
    ArrayList<PackageInfo> l = new ArrayList<>();
    java.util.List<String> have = java.util.Arrays.asList(a2w.Res.permissions());
    for (String p : permissions) {
      if (have.contains(p)) {
        try { l.add(getPackageInfo(pkg(), flags)); } catch (NameNotFoundException e) { }
        break;
      }
    }
    return l;
  }
  public List<PackageInfo> getPackagesHoldingPermissions(String[] permissions, PackageInfoFlags flags) { return getPackagesHoldingPermissions(permissions, (int) flags.getValue()); }

  // ------------------------------------------------------------ signatures: the app's own
  public static final int SIGNATURE_MATCH = 0, SIGNATURE_NEITHER_SIGNED = 1, SIGNATURE_FIRST_NOT_SIGNED = -1, SIGNATURE_SECOND_NOT_SIGNED = -2,
      SIGNATURE_NO_MATCH = -3, SIGNATURE_UNKNOWN_PACKAGE = -4, CERT_INPUT_RAW_X509 = 0, CERT_INPUT_SHA256 = 1;
  public static final List<a2w.jdk.security.cert.Certificate> TRUST_ALL = java.util.Collections.singletonList(null);
  public static final List<a2w.jdk.security.cert.Certificate> TRUST_NONE = java.util.Collections.singletonList(null);
  public int checkSignatures(String packageName1, String packageName2) {
    Signature a = signatureOf(packageName1), b = signatureOf(packageName2);
    return a == null || b == null ? SIGNATURE_UNKNOWN_PACKAGE : a.equals(b) ? SIGNATURE_MATCH : SIGNATURE_NO_MATCH;
  }
  public int checkSignatures(int uid1, int uid2) {
    String[] a = getPackagesForUid(uid1), b = getPackagesForUid(uid2);
    return a == null || b == null ? SIGNATURE_UNKNOWN_PACKAGE : checkSignatures(a[0], b[0]);
  }
  /** the certificate a package is signed with: the app's own (as the converter found it in the APK), Google's */
  static Signature signatureOf(String p) {
    if (p == null) return null;
    if (p.equals(a2w.Res.pkg())) return signature();
    return a2w.gms.Gms.isPackage(p) ? a2w.gms.Gms.signature() : null;
  }
  /** the app's signing certificate (DER), from the APK's signature (v3, v2 or v1); "00" for an unsigned APK */
  static Signature signature() {
    String hex = a2w.Host.config("signature");
    return new Signature(hex == null || hex.isEmpty() ? "00" : hex);
  }
  static int signingScheme() {
    String v = a2w.Host.config("signatureScheme");
    return v == null ? SigningInfo.VERSION_SIGNING_BLOCK_V2 : Integer.parseInt(v);
  }
  /** a package's certificate (its PackageInfo signature) or its SHA-256 */
  public boolean hasSigningCertificate(String packageName, byte[] certificate, int type) {
    Signature sig = signatureOf(packageName);
    if (sig == null || certificate == null) return false;
    byte[] mine = sig.toByteArray();
    if (type == CERT_INPUT_SHA256) {
      try { mine = a2w.jdk.MessageDigest.getInstance("SHA-256").digest(mine); } catch (a2w.jdk.NoSuchAlgorithmException e) { return false; }
    }
    return java.util.Arrays.equals(mine, certificate);
  }
  public boolean hasSigningCertificate(int uid, byte[] certificate, int type) {
    String[] p = getPackagesForUid(uid);
    return p != null && hasSigningCertificate(p[0], certificate, type);
  }
  public void requestChecksums(String packageName, boolean includeSplits, int required, List<a2w.jdk.security.cert.Certificate> trustedInstallers,
      OnChecksumsReadyListener onChecksumsReadyListener) throws a2w.jdk.security.cert.CertificateEncodingException, NameNotFoundException {
    if (!pkg().equals(packageName)) throw new NameNotFoundException(packageName);
    if (onChecksumsReadyListener == null) throw new NullPointerException("onChecksumsReadyListener");
    new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> onChecksumsReadyListener.onChecksumsReady(new ArrayList<>()));
  }

  // ------------------------------------------------------------ icons, logos, banners, labels and resources of the app
  private android.graphics.drawable.Drawable drawableOr(int id, android.graphics.drawable.Drawable fallback) {
    if (id == 0) return fallback;
    try { return ctx.getResources().getDrawable(id); } catch (RuntimeException e) { return fallback; }
  }
  private ComponentName resolved(Intent intent) throws NameNotFoundException {
    if (intent.getComponent() != null) return intent.getComponent();
    ResolveInfo r = resolveActivity(intent, MATCH_DEFAULT_ONLY);
    if (r == null) throw new NameNotFoundException(intent.toUri(0));
    return new ComponentName(r.activityInfo.packageName, r.activityInfo.name);
  }
  public android.graphics.drawable.Drawable getActivityIcon(ComponentName activityName) throws NameNotFoundException {
    ActivityInfo a = getActivityInfo(activityName, 0);
    return drawableOr(a.icon != 0 ? a.icon : ApplicationInfo.app().icon, getDefaultActivityIcon());
  }
  public android.graphics.drawable.Drawable getActivityIcon(Intent intent) throws NameNotFoundException { return getActivityIcon(resolved(intent)); }
  public android.graphics.drawable.Drawable getActivityLogo(ComponentName activityName) throws NameNotFoundException {
    ActivityInfo a = getActivityInfo(activityName, 0);
    return drawableOr(a.logo != 0 ? a.logo : ApplicationInfo.app().logo, null);
  }
  public android.graphics.drawable.Drawable getActivityLogo(Intent intent) throws NameNotFoundException { return getActivityLogo(resolved(intent)); }
  public android.graphics.drawable.Drawable getActivityBanner(ComponentName activityName) throws NameNotFoundException {
    ActivityInfo a = getActivityInfo(activityName, 0);
    return drawableOr(a.banner != 0 ? a.banner : ApplicationInfo.app().banner, null);
  }
  public android.graphics.drawable.Drawable getActivityBanner(Intent intent) throws NameNotFoundException { return getActivityBanner(resolved(intent)); }
  public android.graphics.drawable.Drawable getApplicationLogo(ApplicationInfo info) { return drawableOr(info == null ? 0 : info.logo, null); }
  public android.graphics.drawable.Drawable getApplicationLogo(String packageName) throws NameNotFoundException { return getApplicationLogo(getApplicationInfo(packageName, 0)); }
  public android.graphics.drawable.Drawable getApplicationBanner(ApplicationInfo info) { return drawableOr(info == null ? 0 : info.banner, null); }
  public android.graphics.drawable.Drawable getApplicationBanner(String packageName) throws NameNotFoundException { return getApplicationBanner(getApplicationInfo(packageName, 0)); }
  public android.graphics.drawable.Drawable getDrawable(String packageName, int resid, ApplicationInfo appInfo) {
    if (pkg().equals(packageName)) return drawableOr(resid, null);
    // an archive's bitmap (getPackageArchiveInfo's ApplicationInfo names its file)
    a2w.ApkArchive apk = archive(packageName, appInfo);
    byte[] png = apk == null || resid == 0 ? null : apk.image(resid);
    android.graphics.Bitmap bmp = png == null ? null : android.graphics.BitmapFactory.decodeByteArray(png, 0, png.length);
    return bmp == null ? null : new android.graphics.drawable.BitmapDrawable(ctx.getResources(), bmp);
  }
  private static a2w.ApkArchive archive(String packageName, ApplicationInfo appInfo) {
    if (appInfo == null || appInfo.sourceDir == null) return null;
    try {
      a2w.ApkArchive apk = a2w.ApkArchive.open(new java.io.File(appInfo.sourceDir));
      return apk.packageName().equals(packageName) ? apk : null;
    } catch (java.io.IOException e) {
      return null;
    }
  }
  public CharSequence getText(String packageName, int resid, ApplicationInfo appInfo) {
    if (!pkg().equals(packageName) && resid != 0) {
      a2w.ApkArchive apk = archive(packageName, appInfo);
      return apk == null ? null : apk.string(resid);
    }
    if (!pkg().equals(packageName) || resid == 0) return null;
    try { return ctx.getResources().getText(resid); } catch (RuntimeException e) { return null; }
  }
  public android.content.res.XmlResourceParser getXml(String packageName, int resid, ApplicationInfo appInfo) {
    if (!pkg().equals(packageName) || resid == 0) return null;
    try { return ctx.getResources().getXml(resid); } catch (RuntimeException e) { return null; }
  }
  public android.content.res.Resources getResourcesForApplication(ApplicationInfo app, android.content.res.Configuration configuration) throws NameNotFoundException {
    android.content.res.Resources r = getResourcesForApplication(app);
    if (configuration == null) return r;
    return ctx.createConfigurationContext(configuration).getResources();
  }
  /** one user, without a work profile: no badge */
  public android.graphics.drawable.Drawable getUserBadgedIcon(android.graphics.drawable.Drawable drawable, android.os.UserHandle user) { return drawable; }
  public android.graphics.drawable.Drawable getUserBadgedDrawableForDensity(android.graphics.drawable.Drawable drawable, android.os.UserHandle user,
      android.graphics.Rect badgeLocation, int badgeDensity) { return drawable; }
  public CharSequence getUserBadgedLabel(CharSequence label, android.os.UserHandle user) { return label; }
  public boolean isDefaultApplicationIcon(android.graphics.drawable.Drawable drawable) { return false; }
  public Intent getLeanbackLaunchIntentForPackage(String packageName) {
    if (!pkg().equals(packageName)) return null;
    Intent probe = new Intent(Intent.ACTION_MAIN).addCategory("android.intent.category.LEANBACK_LAUNCHER").setPackage(packageName);
    ResolveInfo r = resolveActivity(probe, 0);
    if (r == null) return null;
    return new Intent(Intent.ACTION_MAIN).addCategory("android.intent.category.LEANBACK_LAUNCHER").setClassName(packageName, r.activityInfo.name)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
  }
  public android.content.IntentSender getLaunchIntentSenderForPackage(String packageName) {
    Intent i = getLaunchIntentForPackage(packageName);
    if (i == null) throw new IllegalArgumentException("No launch intent for " + packageName);
    return android.app.PendingIntent.getActivity(ctx, 0, i, android.app.PendingIntent.FLAG_IMMUTABLE).getIntentSender();
  }

  // ------------------------------------------------------------ permissions
  static final String[][] DANGEROUS = {
      {"android.permission.READ_CALENDAR", "android.permission-group.CALENDAR"}, {"android.permission.WRITE_CALENDAR", "android.permission-group.CALENDAR"},
      {"android.permission.CAMERA", "android.permission-group.CAMERA"}, {"android.permission.READ_CONTACTS", "android.permission-group.CONTACTS"},
      {"android.permission.WRITE_CONTACTS", "android.permission-group.CONTACTS"}, {"android.permission.GET_ACCOUNTS", "android.permission-group.CONTACTS"},
      {"android.permission.ACCESS_FINE_LOCATION", "android.permission-group.LOCATION"}, {"android.permission.ACCESS_COARSE_LOCATION", "android.permission-group.LOCATION"},
      {"android.permission.ACCESS_BACKGROUND_LOCATION", "android.permission-group.LOCATION"}, {"android.permission.RECORD_AUDIO", "android.permission-group.MICROPHONE"},
      {"android.permission.READ_PHONE_STATE", "android.permission-group.PHONE"}, {"android.permission.CALL_PHONE", "android.permission-group.PHONE"},
      {"android.permission.READ_CALL_LOG", "android.permission-group.CALL_LOG"}, {"android.permission.WRITE_CALL_LOG", "android.permission-group.CALL_LOG"},
      {"android.permission.BODY_SENSORS", "android.permission-group.SENSORS"}, {"android.permission.ACTIVITY_RECOGNITION", "android.permission-group.ACTIVITY_RECOGNITION"},
      {"android.permission.SEND_SMS", "android.permission-group.SMS"}, {"android.permission.RECEIVE_SMS", "android.permission-group.SMS"},
      {"android.permission.READ_SMS", "android.permission-group.SMS"}, {"android.permission.READ_EXTERNAL_STORAGE", "android.permission-group.STORAGE"},
      {"android.permission.WRITE_EXTERNAL_STORAGE", "android.permission-group.STORAGE"}, {"android.permission.READ_MEDIA_IMAGES", "android.permission-group.READ_MEDIA_VISUAL"},
      {"android.permission.READ_MEDIA_VIDEO", "android.permission-group.READ_MEDIA_VISUAL"}, {"android.permission.READ_MEDIA_AUDIO", "android.permission-group.READ_MEDIA_AURAL"},
      {"android.permission.POST_NOTIFICATIONS", "android.permission-group.NOTIFICATIONS"}, {"android.permission.NEARBY_WIFI_DEVICES", "android.permission-group.NEARBY_DEVICES"},
      {"android.permission.BLUETOOTH_SCAN", "android.permission-group.NEARBY_DEVICES"}, {"android.permission.BLUETOOTH_CONNECT", "android.permission-group.NEARBY_DEVICES"}};
  static final String[] NORMAL = {"android.permission.INTERNET", "android.permission.ACCESS_NETWORK_STATE", "android.permission.ACCESS_WIFI_STATE",
      "android.permission.VIBRATE", "android.permission.WAKE_LOCK", "android.permission.RECEIVE_BOOT_COMPLETED", "android.permission.FOREGROUND_SERVICE",
      "android.permission.SET_WALLPAPER", "android.permission.CHANGE_NETWORK_STATE", "android.permission.CHANGE_WIFI_STATE", "android.permission.BLUETOOTH",
      "android.permission.NFC", "android.permission.MODIFY_AUDIO_SETTINGS", "android.permission.ACCESS_NOTIFICATION_POLICY", "android.permission.USE_FULL_SCREEN_INTENT",
      "android.permission.REQUEST_INSTALL_PACKAGES", "android.permission.SCHEDULE_EXACT_ALARM", "android.permission.USE_EXACT_ALARM", "android.permission.EXPAND_STATUS_BAR",
      "android.permission.GET_PACKAGE_SIZE", "android.permission.KILL_BACKGROUND_PROCESSES", "android.permission.READ_SYNC_SETTINGS",
      "android.permission.WRITE_SYNC_SETTINGS", "android.permission.TRANSMIT_IR", "android.permission.USE_BIOMETRIC", "android.permission.USE_FINGERPRINT"};
  public PermissionInfo getPermissionInfo(String permName, int flags) throws NameNotFoundException {
    if (permName == null) throw new NameNotFoundException("null");
    PermissionInfo p = new PermissionInfo();
    p.name = permName;
    for (String[] d : DANGEROUS) if (d[0].equals(permName)) { p.packageName = "android"; p.group = d[1]; p.protectionLevel = PermissionInfo.PROTECTION_DANGEROUS; return p; }
    for (String n : NORMAL) if (n.equals(permName)) { p.packageName = "android"; p.protectionLevel = PermissionInfo.PROTECTION_NORMAL; return p; }
    throw new NameNotFoundException(permName);
  }
  public PermissionGroupInfo getPermissionGroupInfo(String groupName, int flags) throws NameNotFoundException {
    for (String[] d : DANGEROUS) {
      if (d[1].equals(groupName)) {
        PermissionGroupInfo g = new PermissionGroupInfo();
        g.name = groupName;
        g.packageName = "android";
        return g;
      }
    }
    throw new NameNotFoundException(groupName);
  }
  public List<PermissionGroupInfo> getAllPermissionGroups(int flags) {
    ArrayList<PermissionGroupInfo> l = new ArrayList<>();
    java.util.LinkedHashSet<String> names = new java.util.LinkedHashSet<>();
    for (String[] d : DANGEROUS) names.add(d[1]);
    for (String n : names) try { l.add(getPermissionGroupInfo(n, flags)); } catch (NameNotFoundException e) { }
    return l;
  }
  public List<PermissionInfo> queryPermissionsByGroup(String permissionGroup, int flags) throws NameNotFoundException {
    ArrayList<PermissionInfo> l = new ArrayList<>();
    boolean known = permissionGroup == null;
    for (String[] d : DANGEROUS) {
      if (permissionGroup != null && !d[1].equals(permissionGroup)) continue;
      if (permissionGroup == null) continue;
      known = true;
      l.add(getPermissionInfo(d[0], flags));
    }
    if (permissionGroup == null) for (String n : NORMAL) l.add(getPermissionInfo(n, flags));
    if (!known) throw new NameNotFoundException(permissionGroup);
    return l;
  }
  public void getGroupOfPlatformPermission(String permissionName, java.util.concurrent.Executor executor, java.util.function.Consumer<String> callback) {
    String g = null;
    for (String[] d : DANGEROUS) if (d[0].equals(permissionName)) g = d[1];
    String group = g;
    executor.execute(() -> callback.accept(group));
  }
  public void getPlatformPermissionsForGroup(String permissionGroupName, java.util.concurrent.Executor executor, java.util.function.Consumer<List<String>> callback) {
    ArrayList<String> l = new ArrayList<>();
    for (String[] d : DANGEROUS) if (d[1].equals(permissionGroupName)) l.add(d[0]);
    executor.execute(() -> callback.accept(l));
  }
  public CharSequence getBackgroundPermissionOptionLabel() { return "Allow all the time"; }
  public boolean isPermissionRevokedByPolicy(String permName, String packageName) { return false; }
  private SecurityException noTree(String name) { return new SecurityException("No permission tree found for " + name); }
  public boolean addPermission(PermissionInfo info) { throw noTree(info.name); }
  public boolean addPermissionAsync(PermissionInfo info) { throw noTree(info.name); }
  public void removePermission(String permName) { throw noTree(permName); }
  public java.util.Set<String> getWhitelistedRestrictedPermissions(String packageName, int whitelistFlag) { return new java.util.HashSet<>(); }
  public boolean addWhitelistedRestrictedPermission(String packageName, String permName, int whitelistFlags) { return false; }
  public boolean removeWhitelistedRestrictedPermission(String packageName, String permName, int whitelistFlags) { return false; }
  public boolean isAutoRevokeWhitelisted() { return false; }
  public boolean isAutoRevokeWhitelisted(String packageName) { return false; }
  public boolean setAutoRevokeWhitelisted(String packageName, boolean whitelisted) { return false; }

  // ------------------------------------------------------------ preferred activities (deprecated: no effect on the platform either)
  @Deprecated public void addPackageToPreferred(String packageName) {}
  @Deprecated public void removePackageFromPreferred(String packageName) {}
  @Deprecated public List<PackageInfo> getPreferredPackages(int flags) { return new ArrayList<>(); }
  @Deprecated public void addPreferredActivity(android.content.IntentFilter filter, int match, ComponentName[] set, ComponentName activity) {}
  @Deprecated public void clearPackagePreferredActivities(String packageName) {}
  @Deprecated public int getPreferredActivities(List<android.content.IntentFilter> outFilters, List<ComponentName> outActivities, String packageName) { return 0; }

  // ------------------------------------------------------------ installs, modules and libraries of the device
  public boolean canRequestPackageInstalls() { return false; }
  public void verifyPendingInstall(int id, int verificationCode) { throw new SecurityException("Caller is not the package verifier"); }
  public void extendVerificationTimeout(int id, int verificationCodeAtTimeout, long millisecondsToDelay) { throw new SecurityException("Caller is not the package verifier"); }
  public void relinquishUpdateOwnership(String targetPackage) {
    if (!pkg().equals(targetPackage)) throw new SecurityException(targetPackage + " is not updated by " + pkg());
  }
  public void setApplicationCategoryHint(String packageName, int categoryHint) {
    throw new SecurityException("Caller " + pkg() + " is not the installer of " + packageName);
  }
  private PackageInstaller mInstaller;
  /** the package installer (a2w.PackageInstallerService) */
  public PackageInstaller getPackageInstaller() {
    synchronized (this) {
      if (mInstaller == null) {
        mInstaller = new PackageInstaller(a2w.PackageInstallerService.get(), ctx.getPackageName(), ctx.getAttributionTag(), android.os.UserHandle.myUserId());
      }
      return mInstaller;
    }
  }
  /** the APK's AndroidManifest.xml through an XmlResourceParser */
  public <T> T parseAndroidManifest(java.io.File apkFile, java.util.function.Function<android.content.res.XmlResourceParser, T> parserFunction)
      throws java.io.IOException {
    java.util.Objects.requireNonNull(apkFile, "apkFile cannot be null");
    java.util.Objects.requireNonNull(parserFunction, "parserFunction cannot be null");
    if (!apkFile.exists()) throw new java.io.IOException("File does not exist: " + apkFile);
    try (android.content.res.XmlResourceParser parser = new a2w.ApkXmlParser(a2w.ApkArchive.open(apkFile).manifest)) {
      return parserFunction.apply(parser);
    }
  }
  public PackageInfo getPackageArchiveInfo(String archiveFilePath, int flags) {
    if (ApplicationInfo.app().sourceDir.equals(archiveFilePath)) return safeInfo(flags);
    try {
      return a2w.ApkArchive.open(new java.io.File(archiveFilePath)).packageInfo(flags);
    } catch (java.io.IOException e) {
      android.util.Log.w("PackageManager", "Failed to parse " + archiveFilePath + ": " + e.getMessage());
      return null;
    }
  }
  public PackageInfo getPackageArchiveInfo(String archiveFilePath, PackageInfoFlags flags) { return getPackageArchiveInfo(archiveFilePath, (int) flags.getValue()); }
  private PackageInfo safeInfo(int flags) { try { return getPackageInfo(pkg(), flags); } catch (NameNotFoundException e) { return null; } }
  public ArchivedPackageInfo getArchivedPackage(String packageName) { return null; }
  public boolean isAppArchivable(String packageName) throws NameNotFoundException {
    if (!pkg().equals(packageName)) throw new NameNotFoundException(packageName);
    return false;
  }
  public List<ModuleInfo> getInstalledModules(int flags) { return new ArrayList<>(); }
  public ModuleInfo getModuleInfo(String packageName, int flags) throws NameNotFoundException { throw new NameNotFoundException(packageName); }
  public String[] getSystemSharedLibraryNames() { return new String[] {"android.test.base", "android.test.mock", "android.test.runner", "org.apache.http.legacy"}; }
  public List<SharedLibraryInfo> getSharedLibraries(int flags) { return new ArrayList<>(); }
  public List<SharedLibraryInfo> getSharedLibraries(PackageInfoFlags flags) { return new ArrayList<>(); }
  public ChangedPackages getChangedPackages(int sequenceNumber) { return null; }
  public InstrumentationInfo getInstrumentationInfo(ComponentName className, int flags) throws NameNotFoundException { throw new NameNotFoundException(className.toString()); }
  public List<InstrumentationInfo> queryInstrumentation(String targetPackage, int flags) { return new ArrayList<>(); }
  /** a manifest &lt;property&gt; of the application (cls null) or a component, typed as its value reads */
  private static Property property(String propertyName, String kind, String cls) {
    String[] kv = a2w.Res.split(a2w.Res.propsJoined(kind, cls));
    if (kv == null) return null;
    for (int i = 0; i + 2 < kv.length; i += 3) {
      if (!kv[i].equals(propertyName)) continue;
      String k = kv[i + 1], v = kv[i + 2];
      String c = cls;
      if ("r".equals(k)) return new Property(propertyName, 4, a2w.Res.pkg(), c, false, a2w.Values.refId(v), 0, null);
      if (v.equals("true") || v.equals("false")) return new Property(propertyName, 1, a2w.Res.pkg(), c, Boolean.parseBoolean(v), 0, 0, null);
      if (v.matches("-?\\d+")) {
        try { return new Property(propertyName, 3, a2w.Res.pkg(), c, false, Integer.parseInt(v), 0, null); } catch (NumberFormatException e) { }
      }
      if (v.matches("-?\\d*\\.\\d+([eE][-+]?\\d+)?")) return new Property(propertyName, 2, a2w.Res.pkg(), c, false, 0, Float.parseFloat(v), null);
      return new Property(propertyName, 5, a2w.Res.pkg(), c, false, 0, 0, v);
    }
    return null;
  }
  private static final String[] KINDS = {"activities", "services", "receivers", "providers"};
  public Property getProperty(String propertyName, String packageName) throws NameNotFoundException {
    java.util.Objects.requireNonNull(propertyName);
    if (!a2w.Res.pkg().equals(packageName)) throw new NameNotFoundException(packageName);
    Property p = property(propertyName, "application", null);
    if (p == null) throw new NameNotFoundException("Property " + propertyName + " not found in " + packageName);
    return p;
  }
  public Property getProperty(String propertyName, ComponentName component) throws NameNotFoundException {
    java.util.Objects.requireNonNull(propertyName);
    if (!a2w.Res.pkg().equals(component.getPackageName())) throw new NameNotFoundException(component.getPackageName());
    for (String kind : KINDS) {
      if (a2w.Res.propsJoined(kind, component.getClassName()) == null) continue;
      Property p = property(propertyName, kind, component.getClassName());
      if (p != null) return p;
      throw new NameNotFoundException("Property " + propertyName + " not found in " + component);
    }
    throw new NameNotFoundException(component.toString());
  }
  private static List<Property> queryProps(String propertyName, String kind) {
    List<Property> out = new ArrayList<>();
    if (kind == null) {
      Property p = property(propertyName, "application", null);
      if (p != null) out.add(p);
      return out;
    }
    String[] names = a2w.Res.split(a2w.Res.componentNames(kind));
    if (names != null) for (String n : names) {
      Property p = property(propertyName, kind, n);
      if (p != null) out.add(p);
    }
    return out;
  }
  public List<Property> queryApplicationProperty(String propertyName) { return queryProps(propertyName, null); }
  public List<Property> queryActivityProperty(String propertyName) { return queryProps(propertyName, "activities"); }
  public List<Property> queryProviderProperty(String propertyName) { return queryProps(propertyName, "providers"); }
  public List<Property> queryReceiverProperty(String propertyName) { return queryProps(propertyName, "receivers"); }
  public List<Property> queryServiceProperty(String propertyName) { return queryProps(propertyName, "services"); }
  static final java.util.HashMap<String, java.util.Set<String>> sMimeGroups = new java.util.HashMap<>();
  public void setMimeGroup(String mimeGroup, java.util.Set<String> mimeTypes) { sMimeGroups.put(mimeGroup, new java.util.HashSet<>(mimeTypes)); }
  public java.util.Set<String> getMimeGroup(String mimeGroup) {
    java.util.Set<String> s = sMimeGroups.get(mimeGroup);
    return s == null ? new java.util.HashSet<>() : new java.util.HashSet<>(s);
  }

  // ------------------------------------------------------------ the device
  /** (API 1-3) installing needs INSTALL_PACKAGES, a permission only system apps hold */
  public void installPackage(android.net.Uri packageURI) { installPackage(packageURI, null, 0); }
  public void installPackage(android.net.Uri packageURI, IPackageInstallObserver observer, int flags) {
    throw new SecurityException("Neither user " + android.os.Process.myUid()
        + " nor current process has android.permission.INSTALL_PACKAGES.");
  }
  /** @hide the SDK sandbox's package (the page runs no sandbox process from it) */
  public String getSdkSandboxPackageName() { return "com.android.sdksandbox"; }
  public boolean isSafeMode() { return false; }
  public boolean isDeviceUpgrading() { return false; }
  public boolean isInstantApp() { return false; }
  public boolean isInstantApp(String packageName) { return false; }
  public boolean isPackageSuspended() { return false; }
  public boolean isPackageSuspended(String packageName) throws NameNotFoundException {
    if (!pkg().equals(packageName)) throw new NameNotFoundException(packageName);
    return false;
  }
  public android.os.Bundle getSuspendedPackageAppExtras() { return null; }
  public boolean isPackageStopped(String packageName) throws NameNotFoundException {
    if (!pkg().equals(packageName)) throw new NameNotFoundException(packageName);
    return false;
  }
  public boolean getSyntheticAppDetailsActivityEnabled(String packageName) { return true; }
  public int getInstantAppCookieMaxBytes() { return 16384; }
  public byte[] getInstantAppCookie() {
    String s = ctx.getSharedPreferences("a2w.instant_cookie", 0).getString("cookie", null);
    return s == null ? new byte[0] : android.util.Base64.decode(s, android.util.Base64.NO_WRAP);
  }
  public void clearInstantAppCookie() { updateInstantAppCookie(null); }
  public void updateInstantAppCookie(byte[] cookie) {
    if (cookie != null && cookie.length > getInstantAppCookieMaxBytes()) {
      throw new IllegalArgumentException("instant cookie longer than " + getInstantAppCookieMaxBytes());
    }
    android.content.SharedPreferences.Editor e = ctx.getSharedPreferences("a2w.instant_cookie", 0).edit();
    if (cookie == null || cookie.length == 0) e.remove("cookie");
    else e.putString("cookie", android.util.Base64.encodeToString(cookie, android.util.Base64.NO_WRAP));
    e.apply();
  }
  /** the page's device features */
  static java.util.LinkedHashSet<String> features() {
    java.util.LinkedHashSet<String> f = new java.util.LinkedHashSet<>();
    f.add("android.hardware.touchscreen");
    f.add("android.hardware.touchscreen.multitouch");
    f.add("android.hardware.touchscreen.multitouch.distinct");
    f.add("android.hardware.faketouch");
    f.add(a2w.Screen.landscape() ? "android.hardware.screen.landscape" : "android.hardware.screen.portrait");
    f.add("android.hardware.audio.output");
    if (a2w.Audio.micAvailable()) f.add("android.hardware.microphone");
    f.add("android.hardware.sensor.accelerometer");
    f.add("android.hardware.ram.normal");
    f.add("android.software.webview");
    f.add("android.software.app_widgets");
    f.add("android.software.controls");
    f.add("android.software.companion_device_setup");
    f.add("android.software.midi");
    android.hardware.SensorManager sm = a2w.SensorManagerImpl.get();
    if (sm.getDefaultSensor(android.hardware.Sensor.TYPE_GYROSCOPE) != null) f.add("android.hardware.sensor.gyroscope");
    if (sm.getDefaultSensor(android.hardware.Sensor.TYPE_MAGNETIC_FIELD) != null) f.add("android.hardware.sensor.compass");
    if (!"unavailable".equals(a2w.Device.geoState())) {
      f.add("android.hardware.location");
      f.add("android.hardware.location.network");
    }
    return f;
  }
  public boolean hasSystemFeature(String featureName, int version) { return version <= 0 && hasSystemFeature(featureName); }
  public FeatureInfo[] getSystemAvailableFeatures() {
    ArrayList<FeatureInfo> l = new ArrayList<>();
    for (String n : features()) {
      FeatureInfo fi = new FeatureInfo();
      fi.name = n;
      l.add(fi);
    }
    FeatureInfo gl = new FeatureInfo();
    gl.reqGlEsVersion = 0x30000;   // OpenGL ES 3.0 (WebGL 2)
    l.add(gl);
    return l.toArray(new FeatureInfo[0]);
  }
  /** @hide whether to show the rationale for a permission: the page never denied one after asking */
  public boolean shouldShowRequestPermissionRationale(String permName) { return false; }
}
