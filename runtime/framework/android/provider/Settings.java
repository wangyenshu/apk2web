package android.provider;

import android.content.ContentResolver;
import android.content.Context;
import android.content.res.Configuration;
import android.net.Uri;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Settings, written for the runtime: the system, secure and global tables of a device's SettingsProvider, with a
 * device's defaults (and the page's: the ANDROID_ID, location mode, input method). Reading works for every app.
 * Writing secure and global settings needs WRITE_SECURE_SETTINGS (SecurityException); system settings need
 * WRITE_SETTINGS, which an app targeting Marshmallow or later gets only from the "modify system settings" screen
 * (absent here, so {@link System#canWrite} is false), and one targeting Oreo or later may change only the public
 * ones. Keys moved between tables are read from their new table, as SettingsProvider does. Changes made by the app
 * are kept with its preferences and reach content observers of their URIs.
 */
public final class Settings {
  public static final String ACTION_ACCESSIBILITY_SETTINGS = "android.settings.ACCESSIBILITY_SETTINGS";
  public static final String ACTION_ADD_ACCOUNT = "android.settings.ADD_ACCOUNT_SETTINGS";
  public static final String ACTION_ADVANCED_MEMORY_PROTECTION_SETTINGS = "android.settings.ADVANCED_MEMORY_PROTECTION_SETTINGS";
  public static final String ACTION_AIRPLANE_MODE_SETTINGS = "android.settings.AIRPLANE_MODE_SETTINGS";
  public static final String ACTION_ALL_APPS_NOTIFICATION_SETTINGS = "android.settings.ALL_APPS_NOTIFICATION_SETTINGS";
  public static final String ACTION_APN_SETTINGS = "android.settings.APN_SETTINGS";
  public static final String ACTION_APPLICATION_DETAILS_SETTINGS = "android.settings.APPLICATION_DETAILS_SETTINGS";
  public static final String ACTION_APPLICATION_DEVELOPMENT_SETTINGS = "android.settings.APPLICATION_DEVELOPMENT_SETTINGS";
  public static final String ACTION_APPLICATION_SETTINGS = "android.settings.APPLICATION_SETTINGS";
  public static final String ACTION_APP_LOCALE_SETTINGS = "android.settings.APP_LOCALE_SETTINGS";
  public static final String ACTION_APP_NOTIFICATION_BUBBLE_SETTINGS = "android.settings.APP_NOTIFICATION_BUBBLE_SETTINGS";
  public static final String ACTION_APP_NOTIFICATION_SETTINGS = "android.settings.APP_NOTIFICATION_SETTINGS";
  public static final String ACTION_APP_OPEN_BY_DEFAULT_SETTINGS = "android.settings.APP_OPEN_BY_DEFAULT_SETTINGS";
  public static final String ACTION_APP_SEARCH_SETTINGS = "android.settings.APP_SEARCH_SETTINGS";
  public static final String ACTION_APP_USAGE_SETTINGS = "android.settings.action.APP_USAGE_SETTINGS";
  public static final String ACTION_AUTOMATIC_ZEN_RULE_SETTINGS = "android.settings.AUTOMATIC_ZEN_RULE_SETTINGS";
  public static final String ACTION_AUTO_ROTATE_SETTINGS = "android.settings.AUTO_ROTATE_SETTINGS";
  public static final String ACTION_BATTERY_SAVER_SETTINGS = "android.settings.BATTERY_SAVER_SETTINGS";
  public static final String ACTION_BIOMETRIC_ENROLL = "android.settings.BIOMETRIC_ENROLL";
  public static final String ACTION_BLUETOOTH_SETTINGS = "android.settings.BLUETOOTH_SETTINGS";
  public static final String ACTION_CAPTIONING_SETTINGS = "android.settings.CAPTIONING_SETTINGS";
  public static final String ACTION_CAST_SETTINGS = "android.settings.CAST_SETTINGS";
  public static final String ACTION_CHANNEL_NOTIFICATION_SETTINGS = "android.settings.CHANNEL_NOTIFICATION_SETTINGS";
  public static final String ACTION_CONDITION_PROVIDER_SETTINGS = "android.settings.ACTION_CONDITION_PROVIDER_SETTINGS";
  public static final String ACTION_CREDENTIAL_PROVIDER = "android.settings.CREDENTIAL_PROVIDER";
  public static final String ACTION_DATA_ROAMING_SETTINGS = "android.settings.DATA_ROAMING_SETTINGS";
  public static final String ACTION_DATA_USAGE_SETTINGS = "android.settings.DATA_USAGE_SETTINGS";
  public static final String ACTION_DATE_SETTINGS = "android.settings.DATE_SETTINGS";
  public static final String ACTION_DEVICE_INFO_SETTINGS = "android.settings.DEVICE_INFO_SETTINGS";
  public static final String ACTION_DISPLAY_SETTINGS = "android.settings.DISPLAY_SETTINGS";
  public static final String ACTION_DREAM_SETTINGS = "android.settings.DREAM_SETTINGS";
  public static final String ACTION_FINGERPRINT_ENROLL = "android.settings.FINGERPRINT_ENROLL";
  public static final String ACTION_HARD_KEYBOARD_SETTINGS = "android.settings.HARD_KEYBOARD_SETTINGS";
  public static final String ACTION_HOME_SETTINGS = "android.settings.HOME_SETTINGS";
  public static final String ACTION_IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS = "android.settings.IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS";
  public static final String ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS = "android.settings.IGNORE_BATTERY_OPTIMIZATION_SETTINGS";
  public static final String ACTION_INPUT_METHOD_SETTINGS = "android.settings.INPUT_METHOD_SETTINGS";
  public static final String ACTION_INPUT_METHOD_SUBTYPE_SETTINGS = "android.settings.INPUT_METHOD_SUBTYPE_SETTINGS";
  public static final String ACTION_INTERNAL_STORAGE_SETTINGS = "android.settings.INTERNAL_STORAGE_SETTINGS";
  public static final String ACTION_LOCALE_SETTINGS = "android.settings.LOCALE_SETTINGS";
  public static final String ACTION_LOCATION_SOURCE_SETTINGS = "android.settings.LOCATION_SOURCE_SETTINGS";
  public static final String ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS = "android.settings.MANAGE_ALL_APPLICATIONS_SETTINGS";
  public static final String ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION = "android.settings.MANAGE_ALL_FILES_ACCESS_PERMISSION";
  public static final String ACTION_MANAGE_ALL_SIM_PROFILES_SETTINGS = "android.settings.MANAGE_ALL_SIM_PROFILES_SETTINGS";
  public static final String ACTION_MANAGE_APPLICATIONS_SETTINGS = "android.settings.MANAGE_APPLICATIONS_SETTINGS";
  public static final String ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION = "android.settings.MANAGE_APP_ALL_FILES_ACCESS_PERMISSION";
  public static final String ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT = "android.settings.MANAGE_APP_USE_FULL_SCREEN_INTENT";
  public static final String ACTION_MANAGE_DEFAULT_APPS_SETTINGS = "android.settings.MANAGE_DEFAULT_APPS_SETTINGS";
  public static final String ACTION_MANAGE_OVERLAY_PERMISSION = "android.settings.action.MANAGE_OVERLAY_PERMISSION";
  public static final String ACTION_MANAGE_SUPERVISOR_RESTRICTED_SETTING = "android.settings.MANAGE_SUPERVISOR_RESTRICTED_SETTING";
  public static final String ACTION_MANAGE_UNKNOWN_APP_SOURCES = "android.settings.MANAGE_UNKNOWN_APP_SOURCES";
  public static final String ACTION_MANAGE_WRITE_SETTINGS = "android.settings.action.MANAGE_WRITE_SETTINGS";
  public static final String ACTION_MEMORY_CARD_SETTINGS = "android.settings.MEMORY_CARD_SETTINGS";
  public static final String ACTION_NETWORK_OPERATOR_SETTINGS = "android.settings.NETWORK_OPERATOR_SETTINGS";
  public static final String ACTION_NFCSHARING_SETTINGS = "android.settings.NFCSHARING_SETTINGS";
  public static final String ACTION_NFC_PAYMENT_SETTINGS = "android.settings.NFC_PAYMENT_SETTINGS";
  public static final String ACTION_NFC_SETTINGS = "android.settings.NFC_SETTINGS";
  public static final String ACTION_NIGHT_DISPLAY_SETTINGS = "android.settings.NIGHT_DISPLAY_SETTINGS";
  public static final String ACTION_NOTIFICATION_ASSISTANT_SETTINGS = "android.settings.NOTIFICATION_ASSISTANT_SETTINGS";
  public static final String ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS = "android.settings.NOTIFICATION_LISTENER_DETAIL_SETTINGS";
  public static final String ACTION_NOTIFICATION_LISTENER_SETTINGS = "android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS";
  public static final String ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS = "android.settings.NOTIFICATION_POLICY_ACCESS_SETTINGS";
  public static final String ACTION_PRINT_SETTINGS = "android.settings.ACTION_PRINT_SETTINGS";
  public static final String ACTION_PRIVACY_SETTINGS = "android.settings.PRIVACY_SETTINGS";
  public static final String ACTION_PROCESS_WIFI_EASY_CONNECT_URI = "android.settings.PROCESS_WIFI_EASY_CONNECT_URI";
  public static final String ACTION_QUICK_ACCESS_WALLET_SETTINGS = "android.settings.QUICK_ACCESS_WALLET_SETTINGS";
  public static final String ACTION_QUICK_LAUNCH_SETTINGS = "android.settings.QUICK_LAUNCH_SETTINGS";
  public static final String ACTION_REGIONAL_PREFERENCES_SETTINGS = "android.settings.REGIONAL_PREFERENCES_SETTINGS";
  public static final String ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS = "android.settings.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS";
  public static final String ACTION_REQUEST_MANAGE_MEDIA = "android.settings.REQUEST_MANAGE_MEDIA";
  public static final String ACTION_REQUEST_MEDIA_ROUTING_CONTROL = "android.settings.REQUEST_MEDIA_ROUTING_CONTROL";
  public static final String ACTION_REQUEST_SCHEDULE_EXACT_ALARM = "android.settings.REQUEST_SCHEDULE_EXACT_ALARM";
  public static final String ACTION_REQUEST_SET_AUTOFILL_SERVICE = "android.settings.REQUEST_SET_AUTOFILL_SERVICE";
  public static final String ACTION_SATELLITE_SETTING = "android.settings.SATELLITE_SETTING";
  public static final String ACTION_SEARCH_SETTINGS = "android.search.action.SEARCH_SETTINGS";
  public static final String ACTION_SECURITY_SETTINGS = "android.settings.SECURITY_SETTINGS";
  public static final String ACTION_SETTINGS = "android.settings.SETTINGS";
  public static final String ACTION_SETTINGS_EMBED_DEEP_LINK_ACTIVITY = "android.settings.SETTINGS_EMBED_DEEP_LINK_ACTIVITY";
  public static final String ACTION_SHOW_REGULATORY_INFO = "android.settings.SHOW_REGULATORY_INFO";
  public static final String ACTION_SHOW_WORK_POLICY_INFO = "android.settings.SHOW_WORK_POLICY_INFO";
  public static final String ACTION_SOUND_SETTINGS = "android.settings.SOUND_SETTINGS";
  public static final String ACTION_STORAGE_VOLUME_ACCESS_SETTINGS = "android.settings.STORAGE_VOLUME_ACCESS_SETTINGS";
  public static final String ACTION_SYNC_SETTINGS = "android.settings.SYNC_SETTINGS";
  public static final String ACTION_USAGE_ACCESS_SETTINGS = "android.settings.USAGE_ACCESS_SETTINGS";
  public static final String ACTION_USER_DICTIONARY_SETTINGS = "android.settings.USER_DICTIONARY_SETTINGS";
  public static final String ACTION_VOICE_CONTROL_AIRPLANE_MODE = "android.settings.VOICE_CONTROL_AIRPLANE_MODE";
  public static final String ACTION_VOICE_CONTROL_BATTERY_SAVER_MODE = "android.settings.VOICE_CONTROL_BATTERY_SAVER_MODE";
  public static final String ACTION_VOICE_CONTROL_DO_NOT_DISTURB_MODE = "android.settings.VOICE_CONTROL_DO_NOT_DISTURB_MODE";
  public static final String ACTION_VOICE_INPUT_SETTINGS = "android.settings.VOICE_INPUT_SETTINGS";
  public static final String ACTION_VPN_SETTINGS = "android.settings.VPN_SETTINGS";
  public static final String ACTION_VR_LISTENER_SETTINGS = "android.settings.VR_LISTENER_SETTINGS";
  public static final String ACTION_WEBVIEW_SETTINGS = "android.settings.WEBVIEW_SETTINGS";
  public static final String ACTION_WIFI_ADD_NETWORKS = "android.settings.WIFI_ADD_NETWORKS";
  public static final String ACTION_WIFI_IP_SETTINGS = "android.settings.WIFI_IP_SETTINGS";
  public static final String ACTION_WIFI_SETTINGS = "android.settings.WIFI_SETTINGS";
  public static final String ACTION_WIRELESS_SETTINGS = "android.settings.WIRELESS_SETTINGS";
  public static final String ACTION_ZEN_MODE_PRIORITY_SETTINGS = "android.settings.ZEN_MODE_PRIORITY_SETTINGS";
  public static final int ADD_WIFI_RESULT_ADD_OR_UPDATE_FAILED = 1;
  public static final int ADD_WIFI_RESULT_ALREADY_EXISTS = 2;
  public static final int ADD_WIFI_RESULT_SUCCESS = 0;
  public static final String AUTHORITY = "settings";
  public static final String EXTRA_ACCOUNT_TYPES = "account_types";
  public static final String EXTRA_AIRPLANE_MODE_ENABLED = "airplane_mode_enabled";
  public static final String EXTRA_APP_PACKAGE = "android.provider.extra.APP_PACKAGE";
  public static final String EXTRA_AUTHORITIES = "authorities";
  public static final String EXTRA_AUTOMATIC_ZEN_RULE_ID = "android.provider.extra.AUTOMATIC_ZEN_RULE_ID";
  public static final String EXTRA_BATTERY_SAVER_MODE_ENABLED = "android.settings.extra.battery_saver_mode_enabled";
  public static final String EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED = "android.provider.extra.BIOMETRIC_AUTHENTICATORS_ALLOWED";
  public static final String EXTRA_CHANNEL_FILTER_LIST = "android.provider.extra.CHANNEL_FILTER_LIST";
  public static final String EXTRA_CHANNEL_ID = "android.provider.extra.CHANNEL_ID";
  public static final String EXTRA_CONVERSATION_ID = "android.provider.extra.CONVERSATION_ID";
  public static final String EXTRA_DO_NOT_DISTURB_MODE_ENABLED = "android.settings.extra.do_not_disturb_mode_enabled";
  public static final String EXTRA_DO_NOT_DISTURB_MODE_MINUTES = "android.settings.extra.do_not_disturb_mode_minutes";
  public static final String EXTRA_EASY_CONNECT_ATTEMPTED_SSID = "android.provider.extra.EASY_CONNECT_ATTEMPTED_SSID";
  public static final String EXTRA_EASY_CONNECT_BAND_LIST = "android.provider.extra.EASY_CONNECT_BAND_LIST";
  public static final String EXTRA_EASY_CONNECT_CHANNEL_LIST = "android.provider.extra.EASY_CONNECT_CHANNEL_LIST";
  public static final String EXTRA_EASY_CONNECT_ERROR_CODE = "android.provider.extra.EASY_CONNECT_ERROR_CODE";
  public static final String EXTRA_INPUT_METHOD_ID = "input_method_id";
  public static final String EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME = "android.provider.extra.NOTIFICATION_LISTENER_COMPONENT_NAME";
  public static final String EXTRA_SETTINGS_EMBEDDED_DEEP_LINK_HIGHLIGHT_MENU_KEY = "android.provider.extra.SETTINGS_EMBEDDED_DEEP_LINK_HIGHLIGHT_MENU_KEY";
  public static final String EXTRA_SETTINGS_EMBEDDED_DEEP_LINK_INTENT_URI = "android.provider.extra.SETTINGS_EMBEDDED_DEEP_LINK_INTENT_URI";
  public static final String EXTRA_SUB_ID = "android.provider.extra.SUB_ID";
  public static final String EXTRA_SUPERVISOR_RESTRICTED_SETTING_KEY = "android.provider.extra.SUPERVISOR_RESTRICTED_SETTING_KEY";
  public static final String EXTRA_WIFI_NETWORK_LIST = "android.provider.extra.WIFI_NETWORK_LIST";
  public static final String EXTRA_WIFI_NETWORK_RESULT_LIST = "android.provider.extra.WIFI_NETWORK_RESULT_LIST";
  public static final String INTENT_CATEGORY_USAGE_ACCESS_CONFIG = "android.intent.category.USAGE_ACCESS_CONFIG";
  public static final String METADATA_USAGE_ACCESS_REASON = "android.settings.metadata.USAGE_ACCESS_REASON";
  public static final int SUPERVISOR_VERIFICATION_SETTING_BIOMETRICS = 1;
  public static final int SUPERVISOR_VERIFICATION_SETTING_UNKNOWN = 0;

  public Settings() {}

  /** whether the app may draw over other apps: granted only to apps targeting before Marshmallow that declare it */
  public static boolean canDrawOverlays(Context context) {
    return targetSdk(context) < 23 && declares(context, "android.permission.SYSTEM_ALERT_WINDOW");
  }

  private static int targetSdk(Context context) {
    try {
      return context.getApplicationInfo().targetSdkVersion;
    } catch (RuntimeException e) {
      return android.os.Build.VERSION.SDK_INT;
    }
  }

  private static boolean declares(Context context, String permission) {
    try {
      String[] p = context.getPackageManager().getPackageInfo(context.getPackageName(), android.content.pm.PackageManager.GET_PERMISSIONS).requestedPermissions;
      if (p != null) for (String s : p) if (permission.equals(s)) return true;
    } catch (Exception e) {
      // not declared
    }
    return false;
  }

  /** one of SettingsProvider's tables: defaults and the app's own changes */
  private static final class Table {
    final String name;
    final Uri uri;
    final Map<String, String> defaults = new HashMap<>();
    private Map<String, String> changes;

    Table(String name, String... kv) {
      this.name = name;
      uri = Uri.parse("content://settings/" + name);
      for (int i = 0; i < kv.length; i += 2) defaults.put(kv[i], kv[i + 1]);
    }

    private synchronized Map<String, String> changes() {
      if (changes == null) {
        changes = new HashMap<>();
        String json = a2w.Host.prefsLoad("a2w.settings." + name);
        if (json != null && !json.isEmpty()) {
          try {
            org.json.JSONObject o = new org.json.JSONObject(json);
            for (java.util.Iterator<String> it = o.keys(); it.hasNext(); ) {
              String k = it.next();
              changes.put(k, o.isNull(k) ? null : o.getString(k));
            }
          } catch (Exception e) {
            // keep the defaults
          }
        }
      }
      return changes;
    }

    synchronized String get(String key) {
      Map<String, String> c = changes();
      if (c.containsKey(key)) return c.get(key);
      return defaults.get(key);
    }

    synchronized boolean has(String key) {
      return changes().containsKey(key) || defaults.containsKey(key);
    }

    synchronized Map<String, String> all() {
      Map<String, String> m = new java.util.TreeMap<>(defaults);
      m.putAll(changes());
      return m;
    }

    void put(ContentResolver cr, String key, String value) {
      synchronized (this) {
        Map<String, String> c = changes();
        c.put(key, value);
        try {
          org.json.JSONObject o = new org.json.JSONObject();
          for (Map.Entry<String, String> e : c.entrySet()) o.put(e.getKey(), e.getValue() == null ? org.json.JSONObject.NULL : e.getValue());
          a2w.Host.prefsSave("a2w.settings." + name, o.toString());
        } catch (Exception e) {
          // not kept
        }
      }
      if (cr != null) cr.notifyChange(Uri.withAppendedPath(uri, key), null);
    }
  }

  private static final Table SYSTEM = new Table("system",
      "screen_brightness", "102", "screen_brightness_mode", "0", "screen_off_timeout", "60000", "font_scale", "1.0",
      "haptic_feedback_enabled", "1", "sound_effects_enabled", "1", "accelerometer_rotation", "1", "user_rotation", "0",
      "dtmf_tone", "1", "dtmf_tone_type", "0", "vibrate_when_ringing", "0", "mode_ringer_streams_affected", "422",
      "mute_streams_affected", "111", "text_auto_caps", "1", "text_auto_replace", "1", "text_auto_punctuate", "1",
      "text_show_password", "1", "show_password", "1", "end_button_behavior", "2", "setup_wizard_has_run", "1",
      "lockscreen_sounds_enabled", "1", "bluetooth_discoverability", "2", "bluetooth_discoverability_timeout", "120",
      "pointer_speed", "0", "notification_light_pulse", "1", "volume_ring", "5", "volume_music", "11",
      "volume_alarm", "6", "volume_notification", "5", "volume_voice", "4", "volume_system", "7");
  private static final Table SECURE = new Table("secure",
      "accessibility_enabled", "0", "enabled_accessibility_services", "", "touch_exploration_enabled", "0",
      "accessibility_display_inversion_enabled", "0", "accessibility_captioning_enabled", "0",
      "default_input_method", "com.android.inputmethod.latin/.LatinIME",
      "enabled_input_methods", "com.android.inputmethod.latin/.LatinIME", "selected_input_method_subtype", "-1",
      "install_non_market_apps", "1", "location_mode", "3", "location_providers_allowed", "gps,network",
      "skip_first_use_hints", "0", "rtt_calling_mode", "0", "tts_default_rate", "100", "tts_default_pitch", "100",
      "user_setup_complete", "1", "bluetooth_name", "Web Browser", "input_method_selector_visibility", "0");
  private static final Table GLOBAL = new Table("global",
      "adb_enabled", "0", "airplane_mode_on", "0", "airplane_mode_radios", "cell,bluetooth,uwb,wifi,wimax",
      "always_finish_activities", "0", "animator_duration_scale", "1.0", "transition_animation_scale", "1.0",
      "window_animation_scale", "1.0", "auto_time", "1", "auto_time_zone", "1", "bluetooth_on", "0", "boot_count", "1",
      "data_roaming", "0", "development_settings_enabled", "0", "device_name", android.os.Build.MODEL,
      "device_provisioned", "1", "mode_ringer", "2", "network_preference", "1", "stay_on_while_plugged_in", "0",
      "usb_mass_storage_enabled", "1", "wait_for_debugger", "0", "wifi_on", "1", "wifi_sleep_policy", "2",
      "mobile_data", "1", "wifi_networks_available_notification_on", "1", "contact_metadata_sync_enabled", "0");
  private static final Set<String> SYSTEM_MOVED_TO_SECURE = set("adb_enabled", "android_id", "bluetooth_on", "data_roaming", "device_provisioned", "http_proxy", "install_non_market_apps", "location_providers_allowed", "lock_pattern_autolock", "lock_pattern_tactile_feedback_enabled", "lock_pattern_visible_pattern", "logging_id", "network_preference", "parental_control_enabled", "parental_control_last_update", "parental_control_redirect_url", "settings_classname", "usb_mass_storage_enabled", "use_google_mail", "wifi_max_dhcp_retry_count", "wifi_mobile_data_transition_wakelock_timeout_ms", "wifi_networks_available_notification_on", "wifi_networks_available_repeat_delay", "wifi_num_open_networks_kept", "wifi_on", "wifi_watchdog_acceptable_packet_loss_percentage", "wifi_watchdog_ap_count", "wifi_watchdog_background_check_delay_ms", "wifi_watchdog_background_check_enabled", "wifi_watchdog_background_check_timeout_ms", "wifi_watchdog_initial_ignored_ping_count", "wifi_watchdog_max_ap_checks", "wifi_watchdog_on", "wifi_watchdog_ping_count", "wifi_watchdog_ping_delay_ms", "wifi_watchdog_ping_timeout_ms");
  private static final Set<String> SYSTEM_MOVED_TO_GLOBAL = set("adb_enabled", "airplane_mode_on", "airplane_mode_radios", "always_finish_activities", "animator_duration_scale", "auto_time", "auto_time_zone", "bluetooth", "bluetooth_on", "cell", "data_roaming", "debug_app", "device_provisioned", "http_proxy", "install_non_market_apps", "mode_ringer", "network_preference", "nfc", "show_processes", "stay_on_while_plugged_in", "transition_animation_scale", "usb_mass_storage_enabled", "use_google_mail", "wait_for_debugger", "wifi", "wifi_max_dhcp_retry_count", "wifi_mobile_data_transition_wakelock_timeout_ms", "wifi_networks_available_notification_on", "wifi_networks_available_repeat_delay", "wifi_num_open_networks_kept", "wifi_on", "wifi_sleep_policy", "wifi_watchdog_on", "window_animation_scale");
  private static final Set<String> SECURE_MOVED_TO_GLOBAL = set("adb_enabled", "bluetooth_on", "data_roaming", "development_settings_enabled", "device_provisioned", "http_proxy", "install_non_market_apps", "network_preference", "secure_frp_mode", "usb_mass_storage_enabled", "use_google_mail", "wifi_max_dhcp_retry_count", "wifi_mobile_data_transition_wakelock_timeout_ms", "wifi_networks_available_notification_on", "wifi_networks_available_repeat_delay", "wifi_num_open_networks_kept", "wifi_on", "wifi_watchdog_on");
  private static Set<String> systemPublic;

  private static Set<String> set(String... keys) {
    Set<String> s = new HashSet<>();
    for (String k : keys) s.add(k);
    return s;
  }

  private static String read(Table t, String name) {
    if (name == null) return null;
    if (t == SECURE && Secure.ANDROID_ID.equals(name)) return a2w.Host.deviceId();
    if (t == SYSTEM && SYSTEM_MOVED_TO_SECURE.contains(name)) return read(SECURE, name);
    if (t == SYSTEM && SYSTEM_MOVED_TO_GLOBAL.contains(name)) return read(GLOBAL, name);
    // the default sounds are set the first time the media store has them (a device sets them at its first boot)
    if (t == SYSTEM && (name.equals("ringtone") || name.equals("notification_sound") || name.equals("alarm_alert")) && !t.has(name)) {
      a2w.MediaProvider.ensureDefaults();
    }
    if (t == SECURE && SECURE_MOVED_TO_GLOBAL.contains(name)) return read(GLOBAL, name);
    return t.get(name);
  }

  private static Context context() {
    return android.app.ActivityThread.currentApplication();
  }

  /** @hide a table's settings, for the settings provider ("system", "secure" or "global"); null for another name */
  public static Map<String, String> tableSnapshot(String table) {
    switch (table) {
      case "system": return SYSTEM.all();
      case "secure": return SECURE.all();
      case "global": return GLOBAL.all();
      default: return null;
    }
  }

  /** writes the platform itself makes (the media store's default sounds): no app permission applies */
  private static int sSystemWrites;
  /** @hide */
  public static void runAsSystem(Runnable r) {
    sSystemWrites++;
    try { r.run(); } finally { sSystemWrites--; }
  }

  private static boolean write(ContentResolver cr, Table t, String name, String value) {
    Context c = context();
    if (sSystemWrites > 0) {
      if (t == SYSTEM && SYSTEM_MOVED_TO_SECURE.contains(name)) t = SECURE;
      else if (t == SYSTEM && SYSTEM_MOVED_TO_GLOBAL.contains(name)) t = GLOBAL;
      t.put(cr, name, value);
      return true;
    }
    if (t == SYSTEM && SYSTEM_MOVED_TO_SECURE.contains(name)) t = SECURE;
    else if (t == SYSTEM && SYSTEM_MOVED_TO_GLOBAL.contains(name)) t = GLOBAL;
    else if (t == SECURE && SECURE_MOVED_TO_GLOBAL.contains(name)) t = GLOBAL;
    if (t != SYSTEM) {
      throw new SecurityException("Permission denial: writing to settings requires:android.permission.WRITE_SECURE_SETTINGS");
    }
    if (c != null && !System.canWrite(c)) {
      throw new SecurityException(c.getPackageName() + " was not granted  this permission: android.permission.WRITE_SETTINGS.");
    }
    if (c != null && targetSdk(c) >= 26 && !systemPublic().contains(name)) {
      throw new IllegalArgumentException("You cannot change private secure settings.");
    }
    t.put(cr, name, value);
    return true;
  }

  private static synchronized Set<String> systemPublic() {
    if (systemPublic == null) systemPublic = set(System.SYSTEM_PUBLIC_KEYS);
    return systemPublic;
  }

  private static int toInt(String name, String v) throws SettingNotFoundException {
    if (v == null) throw new SettingNotFoundException(name);
    try {
      return Integer.parseInt(v);
    } catch (NumberFormatException e) {
      throw new SettingNotFoundException(name);
    }
  }

  private static long toLong(String name, String v) throws SettingNotFoundException {
    if (v == null) throw new SettingNotFoundException(name);
    try {
      return Long.parseLong(v);
    } catch (NumberFormatException e) {
      throw new SettingNotFoundException(name);
    }
  }

  private static float toFloat(String name, String v) throws SettingNotFoundException {
    if (v == null) throw new SettingNotFoundException(name);
    try {
      return Float.parseFloat(v);
    } catch (NumberFormatException e) {
      throw new SettingNotFoundException(name);
    }
  }

  private static int intOr(String v, int def) {
    try {
      return v != null ? Integer.parseInt(v) : def;
    } catch (NumberFormatException e) {
      return def;
    }
  }

  private static long longOr(String v, long def) {
    try {
      return v != null ? Long.parseLong(v) : def;
    } catch (NumberFormatException e) {
      return def;
    }
  }

  private static float floatOr(String v, float def) {
    try {
      return v != null ? Float.parseFloat(v) : def;
    } catch (NumberFormatException e) {
      return def;
    }
  }

  public static class NameValueTable implements BaseColumns {
    public static final String NAME = "name";
    public static final String VALUE = "value";

    public NameValueTable() {}

    protected static boolean putString(ContentResolver resolver, Uri uri, String name, String value) {
      Table t = uri == null ? null : "content://settings/system".equals(uri.toString()) ? SYSTEM
          : "content://settings/secure".equals(uri.toString()) ? SECURE : "content://settings/global".equals(uri.toString()) ? GLOBAL : null;
      if (t == null) return false;
      return write(resolver, t, name, value);
    }

    public static Uri getUriFor(Uri uri, String name) {
      return Uri.withAppendedPath(uri, name);
    }
  }

  public static final class Global extends NameValueTable {
    public static final Uri CONTENT_URI = Uri.parse("content://settings/global");
    /** @hide DownloadManager's limits over mobile networks (unset: none) */
    public static final String DOWNLOAD_MAX_BYTES_OVER_MOBILE = "download_manager_max_bytes_over_mobile";
    /** @hide */
    public static final String DOWNLOAD_RECOMMENDED_MAX_BYTES_OVER_MOBILE = "download_manager_recommended_max_bytes_over_mobile";
    public static final String ADB_ENABLED = "adb_enabled";
    public static final String AIRPLANE_MODE_ON = "airplane_mode_on";
    public static final String AIRPLANE_MODE_RADIOS = "airplane_mode_radios";
    public static final String ALWAYS_FINISH_ACTIVITIES = "always_finish_activities";
    public static final String ANIMATOR_DURATION_SCALE = "animator_duration_scale";
    public static final String APPLY_RAMPING_RINGER = "apply_ramping_ringer";
    public static final String AUTO_TIME = "auto_time";
    public static final String AUTO_TIME_ZONE = "auto_time_zone";
    public static final String BLUETOOTH_ON = "bluetooth_on";
    public static final String BOOT_COUNT = "boot_count";
    public static final String CONTACT_METADATA_SYNC_ENABLED = "contact_metadata_sync_enabled";
    public static final String DATA_ROAMING = "data_roaming";
    public static final String DEBUG_APP = "debug_app";
    public static final String DEVELOPMENT_SETTINGS_ENABLED = "development_settings_enabled";
    public static final String DEVICE_NAME = "device_name";
    public static final String DEVICE_PROVISIONED = "device_provisioned";
    public static final String HTTP_PROXY = "http_proxy";
    public static final String INSTALL_NON_MARKET_APPS = "install_non_market_apps";
    public static final String MODE_RINGER = "mode_ringer";
    public static final String NETWORK_PREFERENCE = "network_preference";
    public static final String RADIO_BLUETOOTH = "bluetooth";
    public static final String RADIO_CELL = "cell";
    public static final String RADIO_NFC = "nfc";
    public static final String RADIO_WIFI = "wifi";
    public static final String SECURE_FRP_MODE = "secure_frp_mode";
    public static final String SHOW_PROCESSES = "show_processes";
    public static final String STAY_ON_WHILE_PLUGGED_IN = "stay_on_while_plugged_in";
    public static final String TRANSITION_ANIMATION_SCALE = "transition_animation_scale";
    public static final String USB_MASS_STORAGE_ENABLED = "usb_mass_storage_enabled";
    public static final String USE_GOOGLE_MAIL = "use_google_mail";
    public static final String WAIT_FOR_DEBUGGER = "wait_for_debugger";
    public static final String WIFI_DEVICE_OWNER_CONFIGS_LOCKDOWN = "wifi_device_owner_configs_lockdown";
    public static final String WIFI_MAX_DHCP_RETRY_COUNT = "wifi_max_dhcp_retry_count";
    public static final String WIFI_MOBILE_DATA_TRANSITION_WAKELOCK_TIMEOUT_MS = "wifi_mobile_data_transition_wakelock_timeout_ms";
    public static final String WIFI_NETWORKS_AVAILABLE_NOTIFICATION_ON = "wifi_networks_available_notification_on";
    public static final String WIFI_NETWORKS_AVAILABLE_REPEAT_DELAY = "wifi_networks_available_repeat_delay";
    public static final String WIFI_NUM_OPEN_NETWORKS_KEPT = "wifi_num_open_networks_kept";
    public static final String WIFI_ON = "wifi_on";
    public static final String WIFI_SLEEP_POLICY = "wifi_sleep_policy";
    public static final int WIFI_SLEEP_POLICY_DEFAULT = 0;
    public static final int WIFI_SLEEP_POLICY_NEVER = 2;
    public static final int WIFI_SLEEP_POLICY_NEVER_WHILE_PLUGGED = 1;
    public static final String WIFI_WATCHDOG_ON = "wifi_watchdog_on";
    public static final String WINDOW_ANIMATION_SCALE = "window_animation_scale";

    public Global() {}

    public static String getString(ContentResolver resolver, String name) { return read(GLOBAL, name); }
    public static boolean putString(ContentResolver resolver, String name, String value) { return write(resolver, GLOBAL, name, value); }
    public static Uri getUriFor(String name) { return getUriFor(CONTENT_URI, name); }
    public static int getInt(ContentResolver cr, String name, int def) { return intOr(getString(cr, name), def); }
    public static int getInt(ContentResolver cr, String name) throws SettingNotFoundException { return toInt(name, getString(cr, name)); }
    public static boolean putInt(ContentResolver cr, String name, int value) { return putString(cr, name, Integer.toString(value)); }
    public static long getLong(ContentResolver cr, String name, long def) { return longOr(getString(cr, name), def); }
    public static long getLong(ContentResolver cr, String name) throws SettingNotFoundException { return toLong(name, getString(cr, name)); }
    public static boolean putLong(ContentResolver cr, String name, long value) { return putString(cr, name, Long.toString(value)); }
    public static float getFloat(ContentResolver cr, String name, float def) { return floatOr(getString(cr, name), def); }
    public static float getFloat(ContentResolver cr, String name) throws SettingNotFoundException { return toFloat(name, getString(cr, name)); }
    public static boolean putFloat(ContentResolver cr, String name, float value) { return putString(cr, name, Float.toString(value)); }
  }

  public static final class Secure extends NameValueTable {
    /** (hidden) the autofill limits on user data */
    public static final String AUTOFILL_USER_DATA_MAX_USER_DATA_SIZE = "autofill_user_data_max_user_data_size";
    public static final String AUTOFILL_USER_DATA_MAX_FIELD_CLASSIFICATION_IDS_SIZE = "autofill_user_data_max_field_classification_size";
    public static final String AUTOFILL_USER_DATA_MAX_CATEGORY_COUNT = "autofill_user_data_max_category_count";
    public static final String AUTOFILL_USER_DATA_MAX_VALUE_LENGTH = "autofill_user_data_max_value_length";
    public static final String AUTOFILL_USER_DATA_MIN_VALUE_LENGTH = "autofill_user_data_min_value_length";
    /** (hidden) the digital assistant's voice interaction service and recognizer */
    public static final String VOICE_INTERACTION_SERVICE = "voice_interaction_service";
    public static final String VOICE_RECOGNITION_SERVICE = "voice_recognition_service";
    /** (hidden) the autofill service the user picked */
    public static final String AUTOFILL_SERVICE = "autofill_service";
    public static final String AUTOFILL_FEATURE_FIELD_CLASSIFICATION = "autofill_field_classification";
    public static final Uri CONTENT_URI = Uri.parse("content://settings/secure");
    public static final String ACCESSIBILITY_DISPLAY_INVERSION_ENABLED = "accessibility_display_inversion_enabled";
    public static final String ACCESSIBILITY_ENABLED = "accessibility_enabled";
    public static final String ACCESSIBILITY_SPEAK_PASSWORD = "speak_password";
    public static final String ADB_ENABLED = "adb_enabled";
    public static final String ALLOWED_GEOLOCATION_ORIGINS = "allowed_geolocation_origins";
    public static final String ALLOW_MOCK_LOCATION = "mock_location";
    public static final String ANDROID_ID = "android_id";
    public static final String BACKGROUND_DATA = "background_data";
    public static final String BLUETOOTH_ON = "bluetooth_on";
    public static final String DATA_ROAMING = "data_roaming";
    public static final String DEFAULT_INPUT_METHOD = "default_input_method";
    public static final String DEVELOPMENT_SETTINGS_ENABLED = "development_settings_enabled";
    public static final String DEVICE_PROVISIONED = "device_provisioned";
    public static final String ENABLED_ACCESSIBILITY_SERVICES = "enabled_accessibility_services";
    public static final String ENABLED_INPUT_METHODS = "enabled_input_methods";
    public static final String HTTP_PROXY = "http_proxy";
    public static final String INPUT_METHOD_SELECTOR_VISIBILITY = "input_method_selector_visibility";
    public static final String INSTALL_NON_MARKET_APPS = "install_non_market_apps";
    public static final String LOCATION_MODE = "location_mode";
    public static final int LOCATION_MODE_BATTERY_SAVING = 2;
    public static final int LOCATION_MODE_HIGH_ACCURACY = 3;
    public static final int LOCATION_MODE_OFF = 0;
    public static final int LOCATION_MODE_SENSORS_ONLY = 1;
    public static final String LOCATION_PROVIDERS_ALLOWED = "location_providers_allowed";
    public static final String LOCK_PATTERN_ENABLED = "lock_pattern_autolock";
    public static final String LOCK_PATTERN_TACTILE_FEEDBACK_ENABLED = "lock_pattern_tactile_feedback_enabled";
    public static final String LOCK_PATTERN_VISIBLE = "lock_pattern_visible_pattern";
    public static final String LOGGING_ID = "logging_id";
    public static final String NETWORK_PREFERENCE = "network_preference";
    public static final String PARENTAL_CONTROL_ENABLED = "parental_control_enabled";
    public static final String PARENTAL_CONTROL_LAST_UPDATE = "parental_control_last_update";
    public static final String PARENTAL_CONTROL_REDIRECT_URL = "parental_control_redirect_url";
    public static final String RTT_CALLING_MODE = "rtt_calling_mode";
    public static final String SECURE_FRP_MODE = "secure_frp_mode";
    public static final String SELECTED_INPUT_METHOD_SUBTYPE = "selected_input_method_subtype";
    public static final String SETTINGS_CLASSNAME = "settings_classname";
    public static final String SKIP_FIRST_USE_HINTS = "skip_first_use_hints";
    public static final String TOUCH_EXPLORATION_ENABLED = "touch_exploration_enabled";
    public static final String TTS_DEFAULT_COUNTRY = "tts_default_country";
    public static final String TTS_DEFAULT_LANG = "tts_default_lang";
    public static final String TTS_DEFAULT_PITCH = "tts_default_pitch";
    public static final String TTS_DEFAULT_RATE = "tts_default_rate";
    public static final String TTS_DEFAULT_SYNTH = "tts_default_synth";
    public static final String TTS_DEFAULT_VARIANT = "tts_default_variant";
    public static final String TTS_ENABLED_PLUGINS = "tts_enabled_plugins";
    /** @hide the per-engine default locales ("engine:locale,...") */
    public static final String TTS_DEFAULT_LOCALE = "tts_default_locale";
    public static final String TTS_USE_DEFAULTS = "tts_use_defaults";
    public static final String USB_MASS_STORAGE_ENABLED = "usb_mass_storage_enabled";
    public static final String USE_GOOGLE_MAIL = "use_google_mail";
    public static final String WIFI_MAX_DHCP_RETRY_COUNT = "wifi_max_dhcp_retry_count";
    public static final String WIFI_MOBILE_DATA_TRANSITION_WAKELOCK_TIMEOUT_MS = "wifi_mobile_data_transition_wakelock_timeout_ms";
    public static final String WIFI_NETWORKS_AVAILABLE_NOTIFICATION_ON = "wifi_networks_available_notification_on";
    public static final String WIFI_NETWORKS_AVAILABLE_REPEAT_DELAY = "wifi_networks_available_repeat_delay";
    public static final String WIFI_NUM_OPEN_NETWORKS_KEPT = "wifi_num_open_networks_kept";
    public static final String WIFI_ON = "wifi_on";
    public static final String WIFI_WATCHDOG_ACCEPTABLE_PACKET_LOSS_PERCENTAGE = "wifi_watchdog_acceptable_packet_loss_percentage";
    public static final String WIFI_WATCHDOG_AP_COUNT = "wifi_watchdog_ap_count";
    public static final String WIFI_WATCHDOG_BACKGROUND_CHECK_DELAY_MS = "wifi_watchdog_background_check_delay_ms";
    public static final String WIFI_WATCHDOG_BACKGROUND_CHECK_ENABLED = "wifi_watchdog_background_check_enabled";
    public static final String WIFI_WATCHDOG_BACKGROUND_CHECK_TIMEOUT_MS = "wifi_watchdog_background_check_timeout_ms";
    public static final String WIFI_WATCHDOG_INITIAL_IGNORED_PING_COUNT = "wifi_watchdog_initial_ignored_ping_count";
    public static final String WIFI_WATCHDOG_MAX_AP_CHECKS = "wifi_watchdog_max_ap_checks";
    public static final String WIFI_WATCHDOG_ON = "wifi_watchdog_on";
    public static final String WIFI_WATCHDOG_PING_COUNT = "wifi_watchdog_ping_count";
    public static final String WIFI_WATCHDOG_PING_DELAY_MS = "wifi_watchdog_ping_delay_ms";
    public static final String WIFI_WATCHDOG_PING_TIMEOUT_MS = "wifi_watchdog_ping_timeout_ms";
    public static final String WIFI_WATCHDOG_WATCH_LIST = "wifi_watchdog_watch_list";

    public Secure() {}

    public static String getString(ContentResolver resolver, String name) { return read(SECURE, name); }
    public static boolean putString(ContentResolver resolver, String name, String value) { return write(resolver, SECURE, name, value); }
    public static Uri getUriFor(String name) { return getUriFor(CONTENT_URI, name); }
    public static int getInt(ContentResolver cr, String name, int def) { return intOr(getString(cr, name), def); }
    public static int getInt(ContentResolver cr, String name) throws SettingNotFoundException { return toInt(name, getString(cr, name)); }
    public static boolean putInt(ContentResolver cr, String name, int value) { return putString(cr, name, Integer.toString(value)); }
    public static long getLong(ContentResolver cr, String name, long def) { return longOr(getString(cr, name), def); }
    public static long getLong(ContentResolver cr, String name) throws SettingNotFoundException { return toLong(name, getString(cr, name)); }
    public static boolean putLong(ContentResolver cr, String name, long value) { return putString(cr, name, Long.toString(value)); }
    public static float getFloat(ContentResolver cr, String name, float def) { return floatOr(getString(cr, name), def); }
    public static float getFloat(ContentResolver cr, String name) throws SettingNotFoundException { return toFloat(name, getString(cr, name)); }
    public static boolean putFloat(ContentResolver cr, String name, float value) { return putString(cr, name, Float.toString(value)); }

    /** (deprecated) whether a location provider is allowed: LocationManager's answer */
    @Deprecated
    public static boolean isLocationProviderEnabled(ContentResolver cr, String provider) {
      Context c = context();
      if (c == null) return false;
      android.location.LocationManager lm = (android.location.LocationManager) c.getSystemService(Context.LOCATION_SERVICE);
      return lm != null && lm.isProviderEnabled(provider);
    }

    /** (deprecated) has no effect for apps since KitKat */
    @Deprecated
    public static void setLocationProviderEnabled(ContentResolver cr, String provider, boolean enabled) {}
  }

  public static final class System extends NameValueTable {
    public static final Uri CONTENT_URI = Uri.parse("content://settings/system");
    public static final Uri DEFAULT_RINGTONE_URI = getUriFor(CONTENT_URI, "ringtone");
    public static final Uri DEFAULT_NOTIFICATION_URI = getUriFor(CONTENT_URI, "notification_sound");
    public static final Uri DEFAULT_ALARM_ALERT_URI = getUriFor(CONTENT_URI, "alarm_alert");
    public static final String ACCELEROMETER_ROTATION = "accelerometer_rotation";
    public static final String ADB_ENABLED = "adb_enabled";
    public static final String AIRPLANE_MODE_ON = "airplane_mode_on";
    public static final String AIRPLANE_MODE_RADIOS = "airplane_mode_radios";
    public static final String ALARM_ALERT = "alarm_alert";
    public static final String ALWAYS_FINISH_ACTIVITIES = "always_finish_activities";
    public static final String ANDROID_ID = "android_id";
    public static final String ANIMATOR_DURATION_SCALE = "animator_duration_scale";
    public static final String AUTO_TIME = "auto_time";
    public static final String AUTO_TIME_ZONE = "auto_time_zone";
    public static final String BLUETOOTH_DISCOVERABILITY = "bluetooth_discoverability";
    public static final String BLUETOOTH_DISCOVERABILITY_TIMEOUT = "bluetooth_discoverability_timeout";
    public static final String BLUETOOTH_ON = "bluetooth_on";
    public static final String DATA_ROAMING = "data_roaming";
    public static final String DATE_FORMAT = "date_format";
    public static final String DEBUG_APP = "debug_app";
    public static final String DEVICE_PROVISIONED = "device_provisioned";
    public static final String DIM_SCREEN = "dim_screen";
    public static final String DTMF_TONE_TYPE_WHEN_DIALING = "dtmf_tone_type";
    public static final String DTMF_TONE_WHEN_DIALING = "dtmf_tone";
    public static final String END_BUTTON_BEHAVIOR = "end_button_behavior";
    public static final String FONT_SCALE = "font_scale";
    public static final String HAPTIC_FEEDBACK_ENABLED = "haptic_feedback_enabled";
    public static final String HTTP_PROXY = "http_proxy";
    public static final String INSTALL_NON_MARKET_APPS = "install_non_market_apps";
    public static final String LOCATION_PROVIDERS_ALLOWED = "location_providers_allowed";
    public static final String LOCK_PATTERN_ENABLED = "lock_pattern_autolock";
    public static final String LOCK_PATTERN_TACTILE_FEEDBACK_ENABLED = "lock_pattern_tactile_feedback_enabled";
    public static final String LOCK_PATTERN_VISIBLE = "lock_pattern_visible_pattern";
    public static final String LOGGING_ID = "logging_id";
    public static final String MODE_RINGER = "mode_ringer";
    public static final String MODE_RINGER_STREAMS_AFFECTED = "mode_ringer_streams_affected";
    public static final String MUTE_STREAMS_AFFECTED = "mute_streams_affected";
    public static final String NETWORK_PREFERENCE = "network_preference";
    public static final String NEXT_ALARM_FORMATTED = "next_alarm_formatted";
    public static final String NOTIFICATION_SOUND = "notification_sound";
    public static final String PARENTAL_CONTROL_ENABLED = "parental_control_enabled";
    public static final String PARENTAL_CONTROL_LAST_UPDATE = "parental_control_last_update";
    public static final String PARENTAL_CONTROL_REDIRECT_URL = "parental_control_redirect_url";
    public static final String RADIO_BLUETOOTH = "bluetooth";
    public static final String RADIO_CELL = "cell";
    public static final String RADIO_NFC = "nfc";
    public static final String RADIO_WIFI = "wifi";
    public static final String RINGTONE = "ringtone";
    public static final String SCREEN_BRIGHTNESS = "screen_brightness";
    public static final String SCREEN_BRIGHTNESS_MODE = "screen_brightness_mode";
    public static final int SCREEN_BRIGHTNESS_MODE_AUTOMATIC = 1;
    public static final int SCREEN_BRIGHTNESS_MODE_MANUAL = 0;
    public static final String SCREEN_OFF_TIMEOUT = "screen_off_timeout";
    public static final String SETTINGS_CLASSNAME = "settings_classname";
    public static final String SETUP_WIZARD_HAS_RUN = "setup_wizard_has_run";
    public static final String SHOW_GTALK_SERVICE_STATUS = "SHOW_GTALK_SERVICE_STATUS";
    public static final String SHOW_PROCESSES = "show_processes";
    public static final String SHOW_WEB_SUGGESTIONS = "show_web_suggestions";
    public static final String SOUND_EFFECTS_ENABLED = "sound_effects_enabled";
    public static final String STAY_ON_WHILE_PLUGGED_IN = "stay_on_while_plugged_in";
    public static final String TEXT_AUTO_CAPS = "auto_caps";
    public static final String TEXT_AUTO_PUNCTUATE = "auto_punctuate";
    public static final String TEXT_AUTO_REPLACE = "auto_replace";
    public static final String TEXT_SHOW_PASSWORD = "show_password";
    public static final String TIME_12_24 = "time_12_24";
    public static final String TRANSITION_ANIMATION_SCALE = "transition_animation_scale";
    public static final String USB_MASS_STORAGE_ENABLED = "usb_mass_storage_enabled";
    public static final String USER_ROTATION = "user_rotation";
    public static final String USE_GOOGLE_MAIL = "use_google_mail";
    public static final String VIBRATE_ON = "vibrate_on";
    public static final String VIBRATE_WHEN_RINGING = "vibrate_when_ringing";
    public static final String WAIT_FOR_DEBUGGER = "wait_for_debugger";
    public static final String WALLPAPER_ACTIVITY = "wallpaper_activity";
    public static final String WIFI_MAX_DHCP_RETRY_COUNT = "wifi_max_dhcp_retry_count";
    public static final String WIFI_MOBILE_DATA_TRANSITION_WAKELOCK_TIMEOUT_MS = "wifi_mobile_data_transition_wakelock_timeout_ms";
    public static final String WIFI_NETWORKS_AVAILABLE_NOTIFICATION_ON = "wifi_networks_available_notification_on";
    public static final String WIFI_NETWORKS_AVAILABLE_REPEAT_DELAY = "wifi_networks_available_repeat_delay";
    public static final String WIFI_NUM_OPEN_NETWORKS_KEPT = "wifi_num_open_networks_kept";
    public static final String WIFI_ON = "wifi_on";
    public static final String WIFI_SLEEP_POLICY = "wifi_sleep_policy";
    public static final int WIFI_SLEEP_POLICY_DEFAULT = 0;
    public static final int WIFI_SLEEP_POLICY_NEVER = 2;
    public static final int WIFI_SLEEP_POLICY_NEVER_WHILE_PLUGGED = 1;
    public static final String WIFI_STATIC_DNS1 = "wifi_static_dns1";
    public static final String WIFI_STATIC_DNS2 = "wifi_static_dns2";
    public static final String WIFI_STATIC_GATEWAY = "wifi_static_gateway";
    public static final String WIFI_STATIC_IP = "wifi_static_ip";
    public static final String WIFI_STATIC_NETMASK = "wifi_static_netmask";
    public static final String WIFI_USE_STATIC_IP = "wifi_use_static_ip";
    public static final String WIFI_WATCHDOG_ACCEPTABLE_PACKET_LOSS_PERCENTAGE = "wifi_watchdog_acceptable_packet_loss_percentage";
    public static final String WIFI_WATCHDOG_AP_COUNT = "wifi_watchdog_ap_count";
    public static final String WIFI_WATCHDOG_BACKGROUND_CHECK_DELAY_MS = "wifi_watchdog_background_check_delay_ms";
    public static final String WIFI_WATCHDOG_BACKGROUND_CHECK_ENABLED = "wifi_watchdog_background_check_enabled";
    public static final String WIFI_WATCHDOG_BACKGROUND_CHECK_TIMEOUT_MS = "wifi_watchdog_background_check_timeout_ms";
    public static final String WIFI_WATCHDOG_INITIAL_IGNORED_PING_COUNT = "wifi_watchdog_initial_ignored_ping_count";
    public static final String WIFI_WATCHDOG_MAX_AP_CHECKS = "wifi_watchdog_max_ap_checks";
    public static final String WIFI_WATCHDOG_ON = "wifi_watchdog_on";
    public static final String WIFI_WATCHDOG_PING_COUNT = "wifi_watchdog_ping_count";
    public static final String WIFI_WATCHDOG_PING_DELAY_MS = "wifi_watchdog_ping_delay_ms";
    public static final String WIFI_WATCHDOG_PING_TIMEOUT_MS = "wifi_watchdog_ping_timeout_ms";
    public static final String WINDOW_ANIMATION_SCALE = "window_animation_scale";
    /** the system settings apps targeting Oreo or later may write (Settings.System.PUBLIC_SETTINGS) */
    static final String[] SYSTEM_PUBLIC_KEYS = {
        "end_button_behavior", "wifi_use_static_ip", "wifi_static_ip", "wifi_static_gateway", "wifi_static_netmask",
        "wifi_static_dns1", "wifi_static_dns2", "bluetooth_discoverability", "bluetooth_discoverability_timeout",
        "next_alarm_formatted", "font_scale", "system_locales", "dim_screen", "screen_off_timeout",
        "screen_brightness", "screen_brightness_float", "screen_brightness_mode", "adaptive_sleep",
        "mode_ringer_streams_affected", "mute_streams_affected", "vibrate_on", "volume_ring", "volume_system",
        "volume_voice", "volume_music", "volume_alarm", "volume_notification", "volume_bluetooth_sco",
        "volume_assistant", "ringtone", "notification_sound", "alarm_alert", "text_auto_replace", "text_auto_caps",
        "text_auto_punctuate", "show_password", "show_gtalk_service_status", "wallpaper_activity", "time_12_24",
        "date_format", "setup_wizard_has_run", "accelerometer_rotation", "user_rotation", "dtmf_tone",
        "sound_effects_enabled", "haptic_feedback_enabled", "show_web_suggestions", "vibrate_when_ringing",
        "apply_ramping_ringer"};

    public System() {}

    public static String getString(ContentResolver resolver, String name) { return read(SYSTEM, name); }
    public static boolean putString(ContentResolver resolver, String name, String value) { return write(resolver, SYSTEM, name, value); }
    /** @hide the device's one user */
    public static String getStringForUser(ContentResolver resolver, String name, int userHandle) { return getString(resolver, name); }
    /** @hide */
    public static boolean putStringForUser(ContentResolver resolver, String name, String value, int userHandle) { return putString(resolver, name, value); }
    /** @hide */
    public static int getIntForUser(ContentResolver cr, String name, int def, int userHandle) { return getInt(cr, name, def); }
    /** @hide */
    public static boolean putIntForUser(ContentResolver cr, String name, int value, int userHandle) { return putInt(cr, name, value); }
    /** @hide the settings provider's copies of the default sounds (here: the sounds themselves) */
    public static final String RINGTONE_CACHE = "ringtone_cache";
    /** @hide */
    public static final Uri RINGTONE_CACHE_URI = getUriFor(CONTENT_URI, RINGTONE_CACHE);
    /** @hide */
    public static final String NOTIFICATION_SOUND_CACHE = "notification_sound_cache";
    /** @hide */
    public static final Uri NOTIFICATION_SOUND_CACHE_URI = getUriFor(CONTENT_URI, NOTIFICATION_SOUND_CACHE);
    /** @hide */
    public static final String ALARM_ALERT_CACHE = "alarm_alert_cache";
    /** @hide */
    public static final Uri ALARM_ALERT_CACHE_URI = getUriFor(CONTENT_URI, ALARM_ALERT_CACHE);
    public static Uri getUriFor(String name) { return getUriFor(CONTENT_URI, name); }
    public static int getInt(ContentResolver cr, String name, int def) { return intOr(getString(cr, name), def); }
    public static int getInt(ContentResolver cr, String name) throws SettingNotFoundException { return toInt(name, getString(cr, name)); }
    public static boolean putInt(ContentResolver cr, String name, int value) { return putString(cr, name, Integer.toString(value)); }
    public static long getLong(ContentResolver cr, String name, long def) { return longOr(getString(cr, name), def); }
    public static long getLong(ContentResolver cr, String name) throws SettingNotFoundException { return toLong(name, getString(cr, name)); }
    public static boolean putLong(ContentResolver cr, String name, long value) { return putString(cr, name, Long.toString(value)); }
    public static float getFloat(ContentResolver cr, String name, float def) { return floatOr(getString(cr, name), def); }
    public static float getFloat(ContentResolver cr, String name) throws SettingNotFoundException { return toFloat(name, getString(cr, name)); }
    public static boolean putFloat(ContentResolver cr, String name, float value) { return putString(cr, name, Float.toString(value)); }

    public static void getConfiguration(ContentResolver cr, Configuration outConfig) {
      outConfig.fontScale = getFloat(cr, FONT_SCALE, outConfig.fontScale == 0 ? 1.0f : outConfig.fontScale);
      if (outConfig.fontScale < 0) outConfig.fontScale = 1.0f;
    }

    public static boolean putConfiguration(ContentResolver cr, Configuration config) {
      return putFloat(cr, FONT_SCALE, config.fontScale);
    }

    @Deprecated
    public static boolean getShowGTalkServiceStatus(ContentResolver cr) {
      return getInt(cr, SHOW_GTALK_SERVICE_STATUS, 0) != 0;
    }

    @Deprecated
    public static void setShowGTalkServiceStatus(ContentResolver cr, boolean flag) {}

    /** whether the app may write system settings: before Marshmallow, by declaring WRITE_SETTINGS */
    public static boolean canWrite(Context context) {
      return targetSdk(context) < 23 && declares(context, "android.permission.WRITE_SETTINGS");
    }
  }

  public static class SettingNotFoundException extends android.util.AndroidException {
    public SettingNotFoundException(String msg) { super(msg); }
  }
}
