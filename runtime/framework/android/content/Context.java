package android.content;

import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.res.AssetManager;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import java.io.File;
import a2w.jdk.FileInputStream;
import java.io.FileOutputStream;

public abstract class Context {
  // service names and other constants
  public static final String ACCESSIBILITY_SERVICE = "accessibility";
  public static final String APPWIDGET_SERVICE = "appwidget";
  public static final String APP_OPS_SERVICE = "appops";
  /** @hide the country detector (android.location.CountryDetector) */
  public static final String COUNTRY_DETECTOR = "country_detector";
  public static final String APP_SEARCH_SERVICE = "app_search";
  public static final String BATTERY_SERVICE = "batterymanager";
  public static final int BIND_ABOVE_CLIENT = 8;
  public static final int BIND_ADJUST_WITH_ACTIVITY = 128;
  public static final int BIND_ALLOW_ACTIVITY_STARTS = 512;
  public static final int BIND_ALLOW_OOM_MANAGEMENT = 16;
  public static final int BIND_EXTERNAL_SERVICE = -2147483648;
  public static final long BIND_EXTERNAL_SERVICE_LONG = 4611686018427387904l;
  public static final int BIND_IMPORTANT = 64;
  public static final int BIND_INCLUDE_CAPABILITIES = 4096;
  public static final int BIND_NOT_PERCEPTIBLE = 256;
  public static final int BIND_PACKAGE_ISOLATED_PROCESS = 16384;
  public static final int BIND_SHARED_ISOLATED_PROCESS = 8192;
  public static final int BIND_WAIVE_PRIORITY = 32;
  public static final String BIOMETRIC_SERVICE = "biometric";
  public static final String BLOB_STORE_SERVICE = "blob_store";
  public static final String BLUETOOTH_SERVICE = "bluetooth";
  public static final String BUGREPORT_SERVICE = "bugreport";
  public static final String CAMERA_SERVICE = "camera";
  public static final String CAPTIONING_SERVICE = "captioning";
  public static final String CARRIER_CONFIG_SERVICE = "carrier_config";
  public static final String COMPANION_DEVICE_SERVICE = "companiondevice";
  public static final String CONNECTIVITY_DIAGNOSTICS_SERVICE = "connectivity_diagnostics";
  public static final String CONSUMER_IR_SERVICE = "consumer_ir";
  public static final String CONTACT_KEYS_SERVICE = "contact_keys";
  public static final String CREDENTIAL_SERVICE = "credential";
  public static final String CROSS_PROFILE_APPS_SERVICE = "crossprofileapps";
  public static final int DEVICE_ID_DEFAULT = 0;
  public static final int DEVICE_ID_INVALID = -1;
  public static final String DEVICE_LOCK_SERVICE = "device_lock";
  public static final String DEVICE_POLICY_SERVICE = "device_policy";
  public static final String DISPLAY_HASH_SERVICE = "display_hash";
  public static final String DISPLAY_SERVICE = "display";
  public static final String DOMAIN_VERIFICATION_SERVICE = "domain_verification";
  public static final String DROPBOX_SERVICE = "dropbox";
  public static final String EUICC_SERVICE = "euicc";
  public static final String FILE_INTEGRITY_SERVICE = "file_integrity";
  public static final String FINGERPRINT_SERVICE = "fingerprint";
  public static final String GAME_SERVICE = "game";
  public static final String GRAMMATICAL_INFLECTION_SERVICE = "grammatical_inflection";
  public static final String HARDWARE_PROPERTIES_SERVICE = "hardware_properties";
  public static final String HEALTHCONNECT_SERVICE = "healthconnect";
  /** @hide */
  public static final String SLICE_SERVICE = "slice";
  /** (hidden) the speech recognition manager (RecognitionServiceManager) */
  public static final String SPEECH_RECOGNITION_SERVICE = "speech_recognition";
  public static final String INPUT_SERVICE = "input";
  public static final String IPSEC_SERVICE = "ipsec";
  public static final String JOB_SCHEDULER_SERVICE = "jobscheduler";
  public static final String LAUNCHER_APPS_SERVICE = "launcherapps";
  public static final String LOCALE_SERVICE = "locale";
  public static final String MEDIA_COMMUNICATION_SERVICE = "media_communication";
  public static final String MEDIA_METRICS_SERVICE = "media_metrics";
  public static final String MEDIA_PROJECTION_SERVICE = "media_projection";
  public static final String MEDIA_ROUTER_SERVICE = "media_router";
  public static final String MEDIA_SESSION_SERVICE = "media_session";
  public static final String MIDI_SERVICE = "midi";
  public static final int MODE_ENABLE_WRITE_AHEAD_LOGGING = 8;
  public static final int MODE_NO_LOCALIZED_COLLATORS = 16;
  public static final String NETWORK_STATS_SERVICE = "netstats";
  public static final String NFC_SERVICE = "nfc";
  public static final String NSD_SERVICE = "servicediscovery";
  public static final String OVERLAY_SERVICE = "overlay";
  public static final String PEOPLE_SERVICE = "people";
  public static final String PERFORMANCE_HINT_SERVICE = "performance_hint";
  public static final String PERSISTENT_DATA_BLOCK_SERVICE = "persistent_data_block";
  public static final String PRINT_SERVICE = "print";
  public static final String PROFILING_SERVICE = "profiling";
  public static final int RECEIVER_EXPORTED = 2;
  public static final int RECEIVER_NOT_EXPORTED = 4;
  public static final int RECEIVER_VISIBLE_TO_INSTANT_APPS = 1;
  public static final String RESTRICTIONS_SERVICE = "restrictions";
  public static final String ROLE_SERVICE = "role";
  public static final String SECURITY_STATE_SERVICE = "security_state";
  public static final String SHORTCUT_SERVICE = "shortcut";
  public static final String STATUS_BAR_SERVICE = "statusbar";
  public static final String STORAGE_STATS_SERVICE = "storagestats";
  public static final String SYSTEM_HEALTH_SERVICE = "systemhealth";
  public static final String TELECOM_SERVICE = "telecom";
  public static final String TELEPHONY_IMS_SERVICE = "telephony_ims";
  public static final String TELEPHONY_SUBSCRIPTION_SERVICE = "telephony_subscription_service";
  public static final String TEXT_CLASSIFICATION_SERVICE = "textclassification";
  public static final String TEXT_SERVICES_MANAGER_SERVICE = "textservices";
  public static final String TV_INPUT_SERVICE = "tv_input";
  public static final String TV_INTERACTIVE_APP_SERVICE = "tv_interactive_app";
  public static final String USAGE_STATS_SERVICE = "usagestats";
  public static final String USB_SERVICE = "usb";
  public static final String USER_SERVICE = "user";
  public static final String VIBRATOR_MANAGER_SERVICE = "vibrator_manager";
  public static final String VIRTUAL_DEVICE_SERVICE = "virtualdevice";
  public static final String VPN_MANAGEMENT_SERVICE = "vpn_management";
  public static final String WIFI_AWARE_SERVICE = "wifiaware";
  public static final String WIFI_P2P_SERVICE = "wifip2p";
  public static final String WIFI_RTT_RANGING_SERVICE = "wifirtt";

  public static final int MODE_PRIVATE = 0, MODE_WORLD_READABLE = 1, MODE_WORLD_WRITEABLE = 2, MODE_APPEND = 0x8000, MODE_MULTI_PROCESS = 4;
  public static final int BIND_AUTO_CREATE = 1, BIND_DEBUG_UNBIND = 2, BIND_NOT_FOREGROUND = 4, CONTEXT_INCLUDE_CODE = 1, CONTEXT_IGNORE_SECURITY = 2, CONTEXT_RESTRICTED = 4;
  public static final String ACTIVITY_SERVICE = "activity", ALARM_SERVICE = "alarm", AUDIO_SERVICE = "audio", CLIPBOARD_SERVICE = "clipboard",
      CONNECTIVITY_SERVICE = "connectivity", DOWNLOAD_SERVICE = "download", INPUT_METHOD_SERVICE = "input_method", KEYGUARD_SERVICE = "keyguard",
      LAYOUT_INFLATER_SERVICE = "layout_inflater", LOCATION_SERVICE = "location", NOTIFICATION_SERVICE = "notification", POWER_SERVICE = "power",
      SEARCH_SERVICE = "search", SENSOR_SERVICE = "sensor", TELEPHONY_SERVICE = "phone", VIBRATOR_SERVICE = "vibrator", WALLPAPER_SERVICE = "wallpaper",
      WIFI_SERVICE = "wifi", WINDOW_SERVICE = "window", ACCOUNT_SERVICE = "account", STORAGE_SERVICE = "storage", UI_MODE_SERVICE = "uimode";

  public abstract AssetManager getAssets();
  public abstract Resources getResources();
  public abstract PackageManager getPackageManager();
  public abstract ContentResolver getContentResolver();
  public abstract Looper getMainLooper();
  public abstract Context getApplicationContext();
  public abstract void setTheme(int resid);
  public abstract Resources.Theme getTheme();
  public abstract ClassLoader getClassLoader();
  public abstract String getPackageName();
  public abstract ApplicationInfo getApplicationInfo();
  public abstract String getPackageResourcePath();
  public abstract String getPackageCodePath();
  public abstract SharedPreferences getSharedPreferences(String name, int mode);
  public abstract FileInputStream openFileInput(String name) throws java.io.FileNotFoundException;
  public abstract FileOutputStream openFileOutput(String name, int mode) throws java.io.FileNotFoundException;
  public abstract boolean deleteFile(String name);
  public abstract File getFileStreamPath(String name);
  public abstract File getFilesDir();
  public abstract File getExternalFilesDir(String type);
  public abstract File getCacheDir();
  public abstract File getExternalCacheDir();
  public File getObbDir() { return null; }
  public File[] getObbDirs() { File f = getObbDir(); return f == null ? new File[0] : new File[] {f}; }
  public File[] getExternalFilesDirs(String type) { File f = getExternalFilesDir(type); return f == null ? new File[0] : new File[] {f}; }
  public File[] getExternalCacheDirs() { File f = getExternalCacheDir(); return f == null ? new File[0] : new File[] {f}; }
  public abstract String[] fileList();
  public abstract File getDir(String name, int mode);
  public abstract File getDatabasePath(String name);
  public abstract android.database.sqlite.SQLiteDatabase openOrCreateDatabase(String name, int mode, android.database.sqlite.SQLiteDatabase.CursorFactory f);
  public abstract boolean deleteDatabase(String name);
  public android.database.sqlite.SQLiteDatabase openOrCreateDatabase(String name, int mode, android.database.sqlite.SQLiteDatabase.CursorFactory f, android.database.DatabaseErrorHandler eh) { return openOrCreateDatabase(name, mode, f); }
  public String[] databaseList() { return new String[0]; }
  public boolean moveDatabaseFrom(Context source, String name) { return false; }
  public abstract void startActivity(Intent intent);
  public void startActivity(Intent intent, Bundle options) { startActivity(intent); }
  /** @hide the device's one user */
  public void startActivityAsUser(Intent intent, android.os.UserHandle user) { startActivity(intent); }
  /** @hide */
  public void startActivityAsUser(Intent intent, Bundle options, android.os.UserHandle userId) { startActivity(intent, options); }
  public void startActivities(Intent[] intents) { for (Intent i : intents) startActivity(i); }
  public abstract void sendBroadcast(Intent intent);
  // ---- broadcasts (a2w.Broadcasts; permissions are always held, users are the one user)
  public void sendBroadcast(Intent intent, String perm) { sendBroadcast(intent); }
  public void sendBroadcast(Intent intent, String receiverPermission, Bundle options) { sendBroadcast(intent); }
  public void sendBroadcastWithMultiplePermissions(Intent intent, String[] receiverPermissions) { sendBroadcast(intent); }
  public void sendBroadcastAsUser(Intent intent, android.os.UserHandle user) { sendBroadcast(intent); }
  public void sendBroadcastAsUser(Intent intent, android.os.UserHandle user, String receiverPermission) { sendBroadcast(intent); }
  public void sendOrderedBroadcast(Intent intent, String perm) { a2w.Broadcasts.sendOrdered(this, intent, null, null, 0, null, null, false); }
  public void sendOrderedBroadcast(Intent intent, String receiverPermission, Bundle options) { sendOrderedBroadcast(intent, receiverPermission); }
  public void sendOrderedBroadcast(Intent intent, String receiverPermission, BroadcastReceiver resultReceiver, Handler scheduler, int initialCode, String initialData, Bundle initialExtras) {
    a2w.Broadcasts.sendOrdered(this, intent, resultReceiver, scheduler, initialCode, initialData, initialExtras, false);
  }
  public void sendOrderedBroadcast(Intent intent, String receiverPermission, Bundle options, BroadcastReceiver resultReceiver, Handler scheduler, int initialCode, String initialData, Bundle initialExtras) {
    sendOrderedBroadcast(intent, receiverPermission, resultReceiver, scheduler, initialCode, initialData, initialExtras);
  }
  public void sendOrderedBroadcast(Intent intent, String receiverPermission, String receiverAppOp, BroadcastReceiver resultReceiver, Handler scheduler, int initialCode, String initialData, Bundle initialExtras) {
    sendOrderedBroadcast(intent, receiverPermission, resultReceiver, scheduler, initialCode, initialData, initialExtras);
  }
  public void sendOrderedBroadcast(Intent intent, int initialCode, String receiverPermission, String receiverAppOp, BroadcastReceiver resultReceiver, Handler scheduler, String initialData, Bundle initialExtras, Bundle options) {
    sendOrderedBroadcast(intent, receiverPermission, resultReceiver, scheduler, initialCode, initialData, initialExtras);
  }
  public void sendOrderedBroadcastAsUser(Intent intent, android.os.UserHandle user, String receiverPermission, BroadcastReceiver resultReceiver, Handler scheduler, int initialCode, String initialData, Bundle initialExtras) {
    sendOrderedBroadcast(intent, receiverPermission, resultReceiver, scheduler, initialCode, initialData, initialExtras);
  }
  public void sendStickyBroadcast(Intent intent) { a2w.Broadcasts.sendSticky(this, intent); }
  public void sendStickyBroadcast(Intent intent, Bundle options) { sendStickyBroadcast(intent); }
  public void sendStickyBroadcastAsUser(Intent intent, android.os.UserHandle user) { sendStickyBroadcast(intent); }
  public void sendStickyOrderedBroadcast(Intent intent, BroadcastReceiver resultReceiver, Handler scheduler, int initialCode, String initialData, Bundle initialExtras) {
    a2w.Broadcasts.sendOrdered(this, intent, resultReceiver, scheduler, initialCode, initialData, initialExtras, true);
  }
  public void sendStickyOrderedBroadcastAsUser(Intent intent, android.os.UserHandle user, BroadcastReceiver resultReceiver, Handler scheduler, int initialCode, String initialData, Bundle initialExtras) {
    sendStickyOrderedBroadcast(intent, resultReceiver, scheduler, initialCode, initialData, initialExtras);
  }
  public void removeStickyBroadcast(Intent intent) { a2w.Broadcasts.removeSticky(intent); }
  public void removeStickyBroadcastAsUser(Intent intent, android.os.UserHandle user) { removeStickyBroadcast(intent); }
  public abstract Intent registerReceiver(BroadcastReceiver r, IntentFilter f);
  public Intent registerReceiver(BroadcastReceiver r, IntentFilter f, String perm, Handler h) { return a2w.Broadcasts.register(this, r, f, h); }
  public abstract void unregisterReceiver(BroadcastReceiver r);
  public abstract ComponentName startService(Intent service);
  public abstract boolean stopService(Intent service);
  public abstract boolean bindService(Intent service, ServiceConnection conn, int flags);
  public abstract void unbindService(ServiceConnection conn);
  public abstract Object getSystemService(String name);
  // ---- API 21+ conveniences, from the methods every Context has
  public final int getColor(int id) { return getResources().getColor(id, getTheme()); }
  public final android.graphics.drawable.Drawable getDrawable(int id) { return getResources().getDrawable(id, getTheme()); }
  public final android.content.res.ColorStateList getColorStateList(int id) { return getResources().getColorStateList(id, getTheme()); }
  public int checkSelfPermission(String permission) { return checkPermission(permission, android.os.Process.myPid(), android.os.Process.myUid()); }
  public File getDataDir() { File f = getFilesDir().getParentFile(); return f != null ? f : getFilesDir(); }
  public File getCodeCacheDir() { File f = new File(getDataDir(), "code_cache"); f.mkdirs(); return f; }
  public File getNoBackupFilesDir() { File f = new File(getDataDir(), "no_backup"); f.mkdirs(); return f; }
  public File[] getExternalMediaDirs() { return new File[] {new File("/sdcard/Android/media/" + getPackageName())}; }
  public boolean deleteSharedPreferences(String name) {
    SharedPreferences p = getSharedPreferences(name, 0);
    p.edit().clear().commit();
    return true;
  }
  public boolean moveSharedPreferencesFrom(Context source, String name) { return true; }
  public boolean isDeviceProtectedStorage() { return false; }
  public Context createAttributionContext(String tag) { return this; }
  public Context createContext(ContextParams contextParams) { return this; }
  public ContextParams getParams() { return null; }
  public Context createContextForSplit(String splitName) throws PackageManager.NameNotFoundException { return this; }
  public Context createDeviceContext(int deviceId) { return this; }
  public Context createWindowContext(android.view.Display display, int type, Bundle options) {
    if (display == null) throw new IllegalArgumentException("Display must not be null");
    return new a2w.DisplayContext(this, display, type);
  }
  /** the app's own attribution source (its uid, pid and package; its attribution tag, if any) */
  public AttributionSource getAttributionSource() {
    return new AttributionSource.Builder(android.os.Process.myUid()).setPid(android.os.Process.myPid()).setPackageName(getPackageName())
        .setAttributionTag(getAttributionTag()).setDeviceId(getDeviceId()).build();
  }
  public void registerDeviceIdChangeListener(java.util.concurrent.Executor executor, java.util.function.IntConsumer listener) {
    java.util.Objects.requireNonNull(executor); java.util.Objects.requireNonNull(listener);   // (the device never changes)
  }
  public void unregisterDeviceIdChangeListener(java.util.function.IntConsumer listener) { java.util.Objects.requireNonNull(listener); }
  public Context createWindowContext(int type, android.os.Bundle options) { return this; }
  public String getOpPackageName() { return getPackageName(); }
  /** @hide whether resources of other packages may be loaded (always for the app's own context) */
  public boolean canLoadUnsafeResources() { return true; }
  public String getAttributionTag() { return null; }
  public int getDeviceId() { return 0; }
  public boolean isUiContext() { return this instanceof android.app.Activity; }
  public android.view.Display getDisplay() { return ((android.view.WindowManager) getSystemService(WINDOW_SERVICE)).getDefaultDisplay(); }
  public java.util.concurrent.Executor getMainExecutor() { android.os.Handler h = new android.os.Handler(getMainLooper()); return h::post; }
  public Intent registerReceiver(BroadcastReceiver r, IntentFilter f, int flags) { return registerReceiver(r, f); }
  public Intent registerReceiver(BroadcastReceiver r, IntentFilter f, String perm, Handler h, int flags) { return registerReceiver(r, f, perm, h); }
  public ComponentName startForegroundService(Intent service) { return startService(service); }
  public final <T> T getSystemService(Class<T> serviceClass) {
    String n = getSystemServiceName(serviceClass);
    return n == null ? null : serviceClass.cast(getSystemService(n));
  }
  public String getSystemServiceName(Class<?> c) {
    if (c == null) return null;
    String n = c.getName();
    switch (n) {
      case "android.view.WindowManager": return WINDOW_SERVICE;
      case "android.view.LayoutInflater": return LAYOUT_INFLATER_SERVICE;
      case "android.app.ActivityManager": return ACTIVITY_SERVICE;
      case "android.app.AlarmManager": return ALARM_SERVICE;
      case "android.app.NotificationManager": return NOTIFICATION_SERVICE;
      case "android.media.AudioManager": return AUDIO_SERVICE;
      case "android.net.ConnectivityManager": return CONNECTIVITY_SERVICE;
      case "android.os.Vibrator": return VIBRATOR_SERVICE;
      case "android.os.PowerManager": return POWER_SERVICE;
      case "android.view.inputmethod.InputMethodManager": return INPUT_METHOD_SERVICE;
      case "android.location.LocationManager": return LOCATION_SERVICE;
      case "android.telephony.TelephonyManager": return TELEPHONY_SERVICE;
      case "android.net.wifi.WifiManager": return WIFI_SERVICE;
      case "android.text.ClipboardManager": case "android.content.ClipboardManager": return CLIPBOARD_SERVICE;
      case "android.hardware.SensorManager": return SENSOR_SERVICE;
      case "android.app.KeyguardManager": return KEYGUARD_SERVICE;
      case "android.app.DownloadManager": return DOWNLOAD_SERVICE;
      case "android.app.UiModeManager": return UI_MODE_SERVICE;
      case "android.view.accessibility.AccessibilityManager": return "accessibility";
      case "android.os.storage.StorageManager": return "storage";
      case "android.os.BatteryManager": return "batterymanager";
      case "android.app.job.JobScheduler": return "jobscheduler";
      case "android.hardware.display.DisplayManager": return "display";
      case "android.accounts.AccountManager": return "account";
      case "android.os.UserManager": return "user";
      case "android.content.pm.ShortcutManager": return "shortcut";
      case "android.app.AppOpsManager": return "appops";
      case "android.hardware.camera2.CameraManager": return "camera";
      case "android.bluetooth.BluetoothManager": return "bluetooth";
      case "android.hardware.usb.UsbManager": return "usb";
      case "android.media.session.MediaSessionManager": return "media_session";
      case "android.media.MediaRouter": return "media_router";
      case "android.view.textservice.TextServicesManager": return "textservices";
      case "android.view.accessibility.CaptioningManager": return "captioning";
      case "android.hardware.ConsumerIrManager": return "consumer_ir";
      case "android.hardware.biometrics.BiometricManager": return "biometric";
      case "android.app.WallpaperManager": return "wallpaper";
      case "android.app.admin.DevicePolicyManager": return "device_policy";
      case "android.app.usage.UsageStatsManager": return "usagestats";
      case "android.print.PrintManager": return "print";
      case "android.net.nsd.NsdManager": return "servicediscovery";
      case "android.nfc.NfcManager": return "nfc";
      case "android.app.role.RoleManager": return "role";
      case "android.app.LocaleManager": return "locale";
      case "android.content.RestrictionsManager": return "restrictions";
      case "android.content.pm.LauncherApps": return "launcherapps";
      case "android.telecom.TelecomManager": return "telecom";
      case "android.telephony.SubscriptionManager": return "telephony_subscription_service";
      case "android.app.StatusBarManager": return "statusbar";
      case "android.media.midi.MidiManager": return "midi";
      case "android.app.sdksandbox.SdkSandboxManager": return "sdk_sandbox";
      case "android.adservices.adid.AdIdManager": return "adid_service";
      case "android.adservices.appsetid.AppSetIdManager": return "appsetid_service";
      case "android.adservices.topics.TopicsManager": return "topics_service";
      case "android.adservices.measurement.MeasurementManager": return "measurement_service";
      case "android.adservices.customaudience.CustomAudienceManager": return "custom_audience_service";
      case "android.adservices.adselection.AdSelectionManager": return "ad_selection_service";
      case "android.adservices.signals.ProtectedSignalsManager": return "protected_signals_service";
      case "android.adservices.ondevicepersonalization.OnDevicePersonalizationManager": return "on_device_personalization_service";
      case "android.os.HardwarePropertiesManager": return "hardware_properties";
      case "android.app.GameManager": return "game";
      case "android.os.health.SystemHealthManager": return "systemhealth";
      case "android.app.usage.StorageStatsManager": return "storagestats";
      case "android.os.DropBoxManager": return "dropbox";
      case "android.media.projection.MediaProjectionManager": return "media_projection";
      case "android.net.ConnectivityDiagnosticsManager": return "connectivity_diagnostics";
      case "android.credentials.CredentialManager": return "credential";
      case "android.view.autofill.AutofillManager": return "autofill";
      case "android.view.translation.TranslationManager": return "translation";
      case "android.view.translation.UiTranslationManager": return "ui_translation";
      case "android.appwidget.AppWidgetManager": return "appwidget";
      case "android.app.usage.NetworkStatsManager": return "netstats";
      case "android.view.textclassifier.TextClassificationManager": return "textclassification";
      case "android.app.people.PeopleManager": return "people";
      case "android.companion.CompanionDeviceManager": return "companiondevice";
      case "android.app.blob.BlobStoreManager": return "blob_store";
      case "android.content.pm.CrossProfileApps": return "crossprofileapps";
      case "android.telephony.CarrierConfigManager": return "carrier_config";
      case "android.telephony.euicc.EuiccManager": return "euicc";
      case "android.media.tv.TvInputManager": return "tv_input";
      case "android.content.om.OverlayManager": return "overlay";
      case "android.os.PerformanceHintManager": return "performance_hint";
      case "android.content.pm.verify.domain.DomainVerificationManager": return "domain_verification";
      case "android.security.FileIntegrityManager": return "file_integrity";
      case "android.net.IpSecManager": return "ipsec";
      case "android.net.VpnManager": return "vpn_management";
      case "android.net.vcn.VcnManager": return "vcn_management";
      case "android.app.appsearch.AppSearchManager": return "app_search";
      case "android.media.MediaCommunicationManager": return "media_communication";
      case "android.media.metrics.MediaMetricsManager": return "media_metrics";
      case "android.app.GrammaticalInflectionManager": return "grammatical_inflection";
      case "android.view.displayhash.DisplayHashManager": return "display_hash";
      case "android.os.BugreportManager": return "bugreport";
      case "android.os.SecurityStateManager": return "security_state";
      case "android.os.ProfilingManager": return "profiling";
      case "android.service.persistentdata.PersistentDataBlockManager": return "persistent_data_block";
      case "android.provider.E2eeContactKeysManager": return "contact_keys";
      case "android.devicelock.DeviceLockManager": return "device_lock";
      case "android.media.tv.interactive.TvInteractiveAppManager": return "tv_interactive_app";
      case "android.companion.virtual.VirtualDeviceManager": return "virtualdevice";
      case "android.health.connect.HealthConnectManager": return "healthconnect";
      case "android.app.slice.SliceManager": return SLICE_SERVICE;
      case "android.app.SearchManager": return "search";
      case "android.os.VibratorManager": return "vibrator_manager";
      case "android.hardware.fingerprint.FingerprintManager": return "fingerprint";
      case "android.net.wifi.p2p.WifiP2pManager": return "wifip2p";
      case "android.hardware.lights.LightsManager": return "lights";
      default: return null;
    }
  }
  public abstract int checkPermission(String permission, int pid, int uid);
  public abstract int checkCallingOrSelfPermission(String permission);
  public int checkCallingPermission(String p) { return checkCallingOrSelfPermission(p); }
  public void enforcePermission(String permission, int pid, int uid, String message) {
    if (checkPermission(permission, pid, uid) != PackageManager.PERMISSION_GRANTED) throw new SecurityException((message != null ? message + ": " : "") + "Neither user " + uid + " nor current process has " + permission + ".");
  }
  public void enforceCallingPermission(String permission, String message) { enforcePermission(permission, android.os.Binder.getCallingPid(), android.os.Binder.getCallingUid(), message); }
  public void enforceCallingOrSelfPermission(String permission, String message) { enforcePermission(permission, android.os.Process.myPid(), android.os.Process.myUid(), message); }
  // ---- URI permissions: one app, which holds every grant
  public int checkUriPermission(android.net.Uri uri, int pid, int uid, int modeFlags) { return PackageManager.PERMISSION_GRANTED; }
  public int checkUriPermission(android.net.Uri uri, String readPermission, String writePermission, int pid, int uid, int modeFlags) {
    if ((modeFlags & Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0 && readPermission != null && checkPermission(readPermission, pid, uid) != PackageManager.PERMISSION_GRANTED) return PackageManager.PERMISSION_DENIED;
    if ((modeFlags & Intent.FLAG_GRANT_WRITE_URI_PERMISSION) != 0 && writePermission != null && checkPermission(writePermission, pid, uid) != PackageManager.PERMISSION_GRANTED) return PackageManager.PERMISSION_DENIED;
    return uri == null ? PackageManager.PERMISSION_DENIED : checkUriPermission(uri, pid, uid, modeFlags);
  }
  public int checkCallingUriPermission(android.net.Uri uri, int modeFlags) { return checkUriPermission(uri, android.os.Binder.getCallingPid(), android.os.Binder.getCallingUid(), modeFlags); }
  public int checkCallingOrSelfUriPermission(android.net.Uri uri, int modeFlags) { return checkUriPermission(uri, android.os.Process.myPid(), android.os.Process.myUid(), modeFlags); }
  public int checkContentUriPermissionFull(android.net.Uri uri, int pid, int uid, int modeFlags) { return checkUriPermission(uri, pid, uid, modeFlags); }
  public int[] checkUriPermissions(java.util.List<android.net.Uri> uris, int pid, int uid, int modeFlags) {
    int[] r = new int[uris.size()];
    for (int i = 0; i < r.length; i++) r[i] = checkUriPermission(uris.get(i), pid, uid, modeFlags);
    return r;
  }
  public int[] checkCallingUriPermissions(java.util.List<android.net.Uri> uris, int modeFlags) { return checkUriPermissions(uris, android.os.Binder.getCallingPid(), android.os.Binder.getCallingUid(), modeFlags); }
  public int[] checkCallingOrSelfUriPermissions(java.util.List<android.net.Uri> uris, int modeFlags) { return checkUriPermissions(uris, android.os.Process.myPid(), android.os.Process.myUid(), modeFlags); }
  public void enforceUriPermission(android.net.Uri uri, int pid, int uid, int modeFlags, String message) {
    if (checkUriPermission(uri, pid, uid, modeFlags) != PackageManager.PERMISSION_GRANTED) throw new SecurityException((message != null ? message + ": " : "") + "No permission to " + uri);
  }
  public void enforceUriPermission(android.net.Uri uri, String readPermission, String writePermission, int pid, int uid, int modeFlags, String message) {
    if (checkUriPermission(uri, readPermission, writePermission, pid, uid, modeFlags) != PackageManager.PERMISSION_GRANTED) throw new SecurityException((message != null ? message + ": " : "") + "No permission to " + uri);
  }
  public void enforceCallingUriPermission(android.net.Uri uri, int modeFlags, String message) { enforceUriPermission(uri, android.os.Binder.getCallingPid(), android.os.Binder.getCallingUid(), modeFlags, message); }
  public void enforceCallingOrSelfUriPermission(android.net.Uri uri, int modeFlags, String message) { enforceUriPermission(uri, android.os.Process.myPid(), android.os.Process.myUid(), modeFlags, message); }
  public void grantUriPermission(String toPackage, android.net.Uri uri, int modeFlags) { java.util.Objects.requireNonNull(uri); }
  public void revokeUriPermission(android.net.Uri uri, int modeFlags) { java.util.Objects.requireNonNull(uri); }
  public void revokeUriPermission(String toPackage, android.net.Uri uri, int modeFlags) { java.util.Objects.requireNonNull(uri); }
  public void revokeSelfPermissionOnKill(String permName) { revokeSelfPermissionsOnKill(java.util.Collections.singletonList(permName)); }
  public void revokeSelfPermissionsOnKill(java.util.Collection<String> permissions) { java.util.Objects.requireNonNull(permissions); }

  // ---- services with executors and flag objects
  /** android.content.Context.BindServiceFlags: binding flags as a long */
  public static final class BindServiceFlags {
    private final long mValue;
    private BindServiceFlags(long value) { mValue = value; }
    public static BindServiceFlags of(long value) { return new BindServiceFlags(value); }
    long getValue() { return mValue; }
  }
  private static ServiceConnection onExecutor(java.util.concurrent.Executor executor, ServiceConnection conn) {
    java.util.Objects.requireNonNull(executor); java.util.Objects.requireNonNull(conn);
    return a2w.ServiceConnections.onExecutor(executor, conn);
  }
  public boolean bindService(Intent service, int flags, java.util.concurrent.Executor executor, ServiceConnection conn) { return bindService(service, onExecutor(executor, conn), flags); }
  public boolean bindService(Intent service, BindServiceFlags flags, java.util.concurrent.Executor executor, ServiceConnection conn) { return bindService(service, onExecutor(executor, conn), (int) flags.getValue()); }
  public boolean bindService(Intent service, ServiceConnection conn, BindServiceFlags flags) { return bindService(service, conn, (int) flags.getValue()); }
  public boolean bindIsolatedService(Intent service, int flags, String instanceName, java.util.concurrent.Executor executor, ServiceConnection conn) {
    if (instanceName == null) throw new NullPointerException("null instanceName");
    return bindService(service, flags, executor, conn);
  }
  public boolean bindIsolatedService(Intent service, BindServiceFlags flags, String instanceName, java.util.concurrent.Executor executor, ServiceConnection conn) {
    return bindIsolatedService(service, (int) flags.getValue(), instanceName, executor, conn);
  }
  public boolean bindServiceAsUser(Intent service, ServiceConnection conn, int flags, android.os.UserHandle user) { return bindService(service, conn, flags); }
  public boolean bindServiceAsUser(Intent service, ServiceConnection conn, BindServiceFlags flags, android.os.UserHandle user) { return bindService(service, conn, flags); }
  public void updateServiceGroup(ServiceConnection conn, int group, int importance) { java.util.Objects.requireNonNull(conn); }

  // ---- other activities and senders
  public void startActivities(Intent[] intents, Bundle options) { startActivities(intents); }
  public void startIntentSender(IntentSender intent, Intent fillInIntent, int flagsMask, int flagsValues, int extraFlags) throws IntentSender.SendIntentException {
    startIntentSender(intent, fillInIntent, flagsMask, flagsValues, extraFlags, null);
  }
  public void startIntentSender(IntentSender intent, Intent fillInIntent, int flagsMask, int flagsValues, int extraFlags, Bundle options) throws IntentSender.SendIntentException {
    intent.sendIntent(this, 0, fillInIntent, null, null);
  }
  public boolean startInstrumentation(ComponentName className, String profileFile, Bundle arguments) { return false; }

  // ---- wallpaper (deprecated in API 15): one in-memory wallpaper
  public android.graphics.drawable.Drawable getWallpaper() { android.graphics.drawable.Drawable d = peekWallpaper(); return d != null ? d : new android.graphics.drawable.ColorDrawable(0xff000000); }
  public android.graphics.drawable.Drawable peekWallpaper() { return a2w.Wallpaper.bitmap == null ? null : new android.graphics.drawable.BitmapDrawable(getResources(), a2w.Wallpaper.bitmap); }
  public int getWallpaperDesiredMinimumWidth() { return getResources().getDisplayMetrics().widthPixels; }
  public int getWallpaperDesiredMinimumHeight() { return getResources().getDisplayMetrics().heightPixels; }
  public void setWallpaper(android.graphics.Bitmap bitmap) throws java.io.IOException { a2w.Wallpaper.bitmap = bitmap; }
  public void setWallpaper(java.io.InputStream data) throws java.io.IOException {
    android.graphics.Bitmap b = android.graphics.BitmapFactory.decodeStream(data);
    if (b == null) throw new java.io.IOException("not an image");
    a2w.Wallpaper.bitmap = b;
  }
  public void clearWallpaper() throws java.io.IOException { a2w.Wallpaper.bitmap = null; }
  public abstract Context createPackageContext(String pkg, int flags) throws PackageManager.NameNotFoundException;
  /** the configuration never changes on the page: the context itself (ContextWrapper asks its base) */
  public Context createConfigurationContext(android.content.res.Configuration c) { return this; }
  /** a context whose windows go on the display (a virtual display's are drawn into its surface) */
  public Context createDisplayContext(android.view.Display d) {
    if (d == null) throw new IllegalArgumentException("display must not be null");
    return d.getDisplayId() == android.view.Display.DEFAULT_DISPLAY ? this : new a2w.DisplayContext(this, d, -1);
  }
  public Context createDeviceProtectedStorageContext() { return this; }
  /** (hidden) the credential protected storage is the app's storage */
  public Context createCredentialProtectedStorageContext() { return this; }
  /** (hidden) the file of the named preferences (shared_prefs/NAME.xml) */
  public java.io.File getSharedPreferencesPath(String name) { return new java.io.File(new java.io.File(getDataDir(), "shared_prefs"), name + ".xml"); }
  /** (hidden) */
  public java.io.File getSharedPrefsFile(String name) { return getSharedPreferencesPath(name); }
  /** (hidden) reads the preferences again from their files */
  public void reloadSharedPreferences() {}
  /** (hidden) the backup manager */
  public static final String BACKUP_SERVICE = "backup";
  /** (hidden) the theme resource of a themed context (ContextThemeWrapper); 0 for others */
  public int getThemeResId() { return 0; }
  /** (hidden) a context for the user: this one (a single user) */
  public Context createContextAsUser(android.os.UserHandle user, int flags) { return this; }
  public boolean isRestricted() { return false; }

  public final CharSequence getText(int id) { return getResources().getText(id); }
  public final String getString(int id) { return getResources().getString(id); }
  public final String getString(int id, Object... args) { return getResources().getString(id, args); }
  public final TypedArray obtainStyledAttributes(int[] attrs) { return getTheme().obtainStyledAttributes(attrs); }
  public final TypedArray obtainStyledAttributes(int resid, int[] attrs) { return getTheme().obtainStyledAttributes(resid, attrs); }
  public final TypedArray obtainStyledAttributes(AttributeSet set, int[] attrs) { return getTheme().obtainStyledAttributes(set, attrs, 0, 0); }
  public final TypedArray obtainStyledAttributes(AttributeSet set, int[] attrs, int defStyleAttr, int defStyleRes) { return getTheme().obtainStyledAttributes(set, attrs, defStyleAttr, defStyleRes); }
  public void registerComponentCallbacks(ComponentCallbacks cb) {}
  public void unregisterComponentCallbacks(ComponentCallbacks cb) {}
  /** @hide the user the context runs as (the device's one user) */
  public android.os.UserHandle getUser() { return android.os.Process.myUserHandle(); }
  /** @hide */
  public int getUserId() { return android.os.UserHandle.myUserId(); }
  /** @hide another package's context for a user: the device has the one */
  public Context createPackageContextAsUser(String packageName, int flags, android.os.UserHandle user) throws PackageManager.NameNotFoundException {
    if (user != null && user.getIdentifier() != 0 && user.getIdentifier() != android.os.UserHandle.USER_CURRENT) {
      throw new PackageManager.NameNotFoundException("No user " + user.getIdentifier());
    }
    return createPackageContext(packageName, flags);
  }
}
