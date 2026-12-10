// android.app.AppOpsManager for the app's own process: the platform's op table (codes, names, permissions, switch ops,
// default modes; generated from AOSP platform/frameworks/base@cc8bb19595c6 core/java/android/app/AppOpsManager.java and
// core/res/AndroidManifest.xml, Apache License 2.0) with AppOpsService's answers for the app's own uid and package.
package android.app;

import a2w.Res;
import android.os.Process;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executor;

/**
 * App ops of the app's own uid and package. A mode comes from the op's switch op: for a runtime permission the app
 * requests, ALLOWED once granted (FOREGROUND where the permission has a background permission the app does not hold:
 * location, camera, microphone, body sensors) and IGNORED while denied; otherwise the op's default mode. Checks and notes
 * resolve FOREGROUND to ALLOWED while the page is visible and to IGNORED while it is hidden; the raw checks do not.
 * Another uid or a package not the app's own does not exist here: checks answer the op's default mode, notes and starts
 * MODE_ERRORED (the throwing variants throw SecurityException), checkPackage throws. Notes and starts of ops guarded by a
 * runtime or app-op permission are collected for the app itself (OnOpNotedCallback.onSelfNoted); starts and finishes
 * make ops active for the active watchers. Modes do not change while the app runs (permissions are granted when
 * declared), so mode watchers are kept but not called.
 */
public class AppOpsManager {
  public static final int MODE_ALLOWED = 0;
  public static final int MODE_DEFAULT = 3;
  public static final int MODE_ERRORED = 2;
  public static final int MODE_FOREGROUND = 4;
  public static final int MODE_IGNORED = 1;
  public static final java.lang.String OPSTR_ADD_VOICEMAIL = "android:add_voicemail";
  public static final java.lang.String OPSTR_ANSWER_PHONE_CALLS = "android:answer_phone_calls";
  public static final java.lang.String OPSTR_BODY_SENSORS = "android:body_sensors";
  public static final java.lang.String OPSTR_CALL_PHONE = "android:call_phone";
  public static final java.lang.String OPSTR_CAMERA = "android:camera";
  public static final java.lang.String OPSTR_COARSE_LOCATION = "android:coarse_location";
  public static final java.lang.String OPSTR_FINE_LOCATION = "android:fine_location";
  public static final java.lang.String OPSTR_GET_USAGE_STATS = "android:get_usage_stats";
  public static final java.lang.String OPSTR_MOCK_LOCATION = "android:mock_location";
  public static final java.lang.String OPSTR_MONITOR_HIGH_POWER_LOCATION = "android:monitor_location_high_power";
  public static final java.lang.String OPSTR_MONITOR_LOCATION = "android:monitor_location";
  public static final java.lang.String OPSTR_PICTURE_IN_PICTURE = "android:picture_in_picture";
  public static final java.lang.String OPSTR_PROCESS_OUTGOING_CALLS = "android:process_outgoing_calls";
  public static final java.lang.String OPSTR_READ_CALENDAR = "android:read_calendar";
  public static final java.lang.String OPSTR_READ_CALL_LOG = "android:read_call_log";
  public static final java.lang.String OPSTR_READ_CELL_BROADCASTS = "android:read_cell_broadcasts";
  public static final java.lang.String OPSTR_READ_CONTACTS = "android:read_contacts";
  public static final java.lang.String OPSTR_READ_EXTERNAL_STORAGE = "android:read_external_storage";
  public static final java.lang.String OPSTR_READ_PHONE_NUMBERS = "android:read_phone_numbers";
  public static final java.lang.String OPSTR_READ_PHONE_STATE = "android:read_phone_state";
  public static final java.lang.String OPSTR_READ_SMS = "android:read_sms";
  public static final java.lang.String OPSTR_RECEIVE_MMS = "android:receive_mms";
  public static final java.lang.String OPSTR_RECEIVE_SMS = "android:receive_sms";
  public static final java.lang.String OPSTR_RECEIVE_WAP_PUSH = "android:receive_wap_push";
  public static final java.lang.String OPSTR_RECORD_AUDIO = "android:record_audio";
  public static final java.lang.String OPSTR_SEND_SMS = "android:send_sms";
  public static final java.lang.String OPSTR_SYSTEM_ALERT_WINDOW = "android:system_alert_window";
  public static final java.lang.String OPSTR_USE_FINGERPRINT = "android:use_fingerprint";
  public static final java.lang.String OPSTR_USE_SIP = "android:use_sip";
  public static final java.lang.String OPSTR_WRITE_CALENDAR = "android:write_calendar";
  public static final java.lang.String OPSTR_WRITE_CALL_LOG = "android:write_call_log";
  public static final java.lang.String OPSTR_WRITE_CONTACTS = "android:write_contacts";
  public static final java.lang.String OPSTR_WRITE_EXTERNAL_STORAGE = "android:write_external_storage";
  public static final java.lang.String OPSTR_WRITE_SETTINGS = "android:write_settings";
  public static final int WATCH_FOREGROUND_CHANGES = 1;

  /** @hide */ public static final int _NUM_OP = 149;
  /** @hide */ public static final int OP_NONE = -1;
  /** @hide */ public static final int ATTRIBUTION_FLAGS_NONE = 0;
  /** @hide */ public static final int ATTRIBUTION_CHAIN_ID_NONE = -1;

  // ---- the op table (by op code)
  private static final String[] NAMES = {
      "android:coarse_location", "android:fine_location", "android:gps",
      "android:vibrate", "android:read_contacts", "android:write_contacts",
      "android:read_call_log", "android:write_call_log", "android:read_calendar",
      "android:write_calendar", "android:wifi_scan", "android:post_notification",
      "android:neighboring_cells", "android:call_phone", "android:read_sms",
      "android:write_sms", "android:receive_sms", "android:receive_emergency_broadcast",
      "android:receive_mms", "android:receive_wap_push", "android:send_sms",
      "android:read_icc_sms", "android:write_icc_sms", "android:write_settings",
      "android:system_alert_window", "android:access_notifications", "android:camera",
      "android:record_audio", "android:play_audio", "android:read_clipboard",
      "android:write_clipboard", "android:take_media_buttons", "android:take_audio_focus",
      "android:audio_master_volume", "android:audio_voice_volume", "android:audio_ring_volume",
      "android:audio_media_volume", "android:audio_alarm_volume", "android:audio_notification_volume",
      "android:audio_bluetooth_volume", "android:wake_lock", "android:monitor_location",
      "android:monitor_location_high_power", "android:get_usage_stats", "android:mute_microphone",
      "android:toast_window", "android:project_media", "android:activate_vpn",
      "android:write_wallpaper", "android:assist_structure", "android:assist_screenshot",
      "android:read_phone_state", "android:add_voicemail", "android:use_sip",
      "android:process_outgoing_calls", "android:use_fingerprint", "android:body_sensors",
      "android:read_cell_broadcasts", "android:mock_location", "android:read_external_storage",
      "android:write_external_storage", "android:turn_screen_on", "android:get_accounts",
      "android:run_in_background", "android:audio_accessibility_volume", "android:read_phone_numbers",
      "android:request_install_packages", "android:picture_in_picture", "android:instant_app_start_foreground",
      "android:answer_phone_calls", "android:run_any_in_background", "android:change_wifi_state",
      "android:request_delete_packages", "android:bind_accessibility_service", "android:accept_handover",
      "android:manage_ipsec_tunnels", "android:start_foreground", "android:bluetooth_scan",
      "android:use_biometric", "android:activity_recognition", "android:sms_financial_transactions",
      "android:read_media_audio", "android:write_media_audio", "android:read_media_video",
      "android:write_media_video", "android:read_media_images", "android:write_media_images",
      "android:legacy_storage", "android:access_accessibility", "android:read_device_identifiers",
      "android:access_media_location", "android:query_all_packages", "android:manage_external_storage",
      "android:interact_across_profiles", "android:activate_platform_vpn", "android:loader_usage_stats",
      "", "android:auto_revoke_permissions_if_unused", "android:auto_revoke_managed_by_installer",
      "android:no_isolated_storage", "android:phone_call_microphone", "android:phone_call_camera",
      "android:record_audio_hotword", "android:manage_ongoing_calls", "android:manage_credentials",
      "android:use_icc_auth_with_device_identifier", "android:record_audio_output", "android:schedule_exact_alarm",
      "android:fine_location_source", "android:coarse_location_source", "android:manage_media",
      "android:bluetooth_connect", "android:uwb_ranging", "android:activity_recognition_source",
      "android:bluetooth_advertise", "android:record_incoming_phone_audio", "android:nearby_wifi_devices",
      "android:establish_vpn_service", "android:establish_vpn_manager", "android:access_restricted_settings",
      "android:receive_ambient_trigger_audio", "android:receive_explicit_user_interaction_audio", "android:run_user_initiated_jobs",
      "android:read_media_visual_user_selected", "android:system_exempt_from_suspension", "android:system_exempt_from_dismissible_notifications",
      "android:read_write_health_data", "android:foreground_service_special_use", "android:system_exempt_from_power_restrictions",
      "android:system_exempt_from_hibernation", "android:system_exempt_from_activity_bg_start_restriction", "android:capture_consentless_bugreport_on_userdebug_build",
      "android:deprecated_2", "android:use_full_screen_intent", "android:camera_sandboxed",
      "android:record_audio_sandboxed", "android:receive_sandbox_trigger_audio", "android:deprecated_3",
      "android:create_accessibility_overlay", "android:media_routing_control", "android:enable_mobile_data_by_user",
      "android:reserved_for_testing", "android:rapid_clear_notifications_by_listener", "android:read_system_grammatical_gender",
      "android:deprecated_4", "android:archive_icon_overlay", "android:unarchival_support",
      "android:emergency_location", "android:receive_sensitive_notifications"
  };
  private static final String[] SIMPLE_NAMES = {
      "COARSE_LOCATION", "FINE_LOCATION", "GPS", "VIBRATE",
      "READ_CONTACTS", "WRITE_CONTACTS", "READ_CALL_LOG", "WRITE_CALL_LOG",
      "READ_CALENDAR", "WRITE_CALENDAR", "WIFI_SCAN", "POST_NOTIFICATION",
      "NEIGHBORING_CELLS", "CALL_PHONE", "READ_SMS", "WRITE_SMS",
      "RECEIVE_SMS", "RECEIVE_EMERGENCY_BROADCAST", "RECEIVE_MMS", "RECEIVE_WAP_PUSH",
      "SEND_SMS", "READ_ICC_SMS", "WRITE_ICC_SMS", "WRITE_SETTINGS",
      "SYSTEM_ALERT_WINDOW", "ACCESS_NOTIFICATIONS", "CAMERA", "RECORD_AUDIO",
      "PLAY_AUDIO", "READ_CLIPBOARD", "WRITE_CLIPBOARD", "TAKE_MEDIA_BUTTONS",
      "TAKE_AUDIO_FOCUS", "AUDIO_MASTER_VOLUME", "AUDIO_VOICE_VOLUME", "AUDIO_RING_VOLUME",
      "AUDIO_MEDIA_VOLUME", "AUDIO_ALARM_VOLUME", "AUDIO_NOTIFICATION_VOLUME", "AUDIO_BLUETOOTH_VOLUME",
      "WAKE_LOCK", "MONITOR_LOCATION", "MONITOR_HIGH_POWER_LOCATION", "GET_USAGE_STATS",
      "MUTE_MICROPHONE", "TOAST_WINDOW", "PROJECT_MEDIA", "ACTIVATE_VPN",
      "WRITE_WALLPAPER", "ASSIST_STRUCTURE", "ASSIST_SCREENSHOT", "READ_PHONE_STATE",
      "ADD_VOICEMAIL", "USE_SIP", "PROCESS_OUTGOING_CALLS", "USE_FINGERPRINT",
      "BODY_SENSORS", "READ_CELL_BROADCASTS", "MOCK_LOCATION", "READ_EXTERNAL_STORAGE",
      "WRITE_EXTERNAL_STORAGE", "TURN_SCREEN_ON", "GET_ACCOUNTS", "RUN_IN_BACKGROUND",
      "AUDIO_ACCESSIBILITY_VOLUME", "READ_PHONE_NUMBERS", "REQUEST_INSTALL_PACKAGES", "PICTURE_IN_PICTURE",
      "INSTANT_APP_START_FOREGROUND", "ANSWER_PHONE_CALLS", "RUN_ANY_IN_BACKGROUND", "CHANGE_WIFI_STATE",
      "REQUEST_DELETE_PACKAGES", "BIND_ACCESSIBILITY_SERVICE", "ACCEPT_HANDOVER", "MANAGE_IPSEC_TUNNELS",
      "START_FOREGROUND", "BLUETOOTH_SCAN", "USE_BIOMETRIC", "ACTIVITY_RECOGNITION",
      "SMS_FINANCIAL_TRANSACTIONS", "READ_MEDIA_AUDIO", "WRITE_MEDIA_AUDIO", "READ_MEDIA_VIDEO",
      "WRITE_MEDIA_VIDEO", "READ_MEDIA_IMAGES", "WRITE_MEDIA_IMAGES", "LEGACY_STORAGE",
      "ACCESS_ACCESSIBILITY", "READ_DEVICE_IDENTIFIERS", "ACCESS_MEDIA_LOCATION", "QUERY_ALL_PACKAGES",
      "MANAGE_EXTERNAL_STORAGE", "INTERACT_ACROSS_PROFILES", "ACTIVATE_PLATFORM_VPN", "LOADER_USAGE_STATS",
      "", "AUTO_REVOKE_PERMISSIONS_IF_UNUSED", "AUTO_REVOKE_MANAGED_BY_INSTALLER", "NO_ISOLATED_STORAGE",
      "PHONE_CALL_MICROPHONE", "PHONE_CALL_CAMERA", "RECORD_AUDIO_HOTWORD", "MANAGE_ONGOING_CALLS",
      "MANAGE_CREDENTIALS", "USE_ICC_AUTH_WITH_DEVICE_IDENTIFIER", "RECORD_AUDIO_OUTPUT", "SCHEDULE_EXACT_ALARM",
      "FINE_LOCATION_SOURCE", "COARSE_LOCATION_SOURCE", "MANAGE_MEDIA", "BLUETOOTH_CONNECT",
      "UWB_RANGING", "ACTIVITY_RECOGNITION_SOURCE", "BLUETOOTH_ADVERTISE", "RECORD_INCOMING_PHONE_AUDIO",
      "NEARBY_WIFI_DEVICES", "ESTABLISH_VPN_SERVICE", "ESTABLISH_VPN_MANAGER", "ACCESS_RESTRICTED_SETTINGS",
      "RECEIVE_SOUNDTRIGGER_AUDIO", "RECEIVE_EXPLICIT_USER_INTERACTION_AUDIO", "RUN_USER_INITIATED_JOBS", "READ_MEDIA_VISUAL_USER_SELECTED",
      "SYSTEM_EXEMPT_FROM_SUSPENSION", "SYSTEM_EXEMPT_FROM_DISMISSIBLE_NOTIFICATIONS", "READ_WRITE_HEALTH_DATA", "FOREGROUND_SERVICE_SPECIAL_USE",
      "SYSTEM_EXEMPT_FROM_POWER_RESTRICTIONS", "SYSTEM_EXEMPT_FROM_HIBERNATION", "SYSTEM_EXEMPT_FROM_ACTIVITY_BG_START_RESTRICTION", "CAPTURE_CONSENTLESS_BUGREPORT_ON_USERDEBUG_BUILD",
      "DEPRECATED_2", "USE_FULL_SCREEN_INTENT", "CAMERA_SANDBOXED", "RECORD_AUDIO_SANDBOXED",
      "RECEIVE_SANDBOX_TRIGGER_AUDIO", "DEPRECATED_3", "CREATE_ACCESSIBILITY_OVERLAY", "MEDIA_ROUTING_CONTROL",
      "ENABLE_MOBILE_DATA_BY_USER", "OP_RESERVED_FOR_TESTING", "RAPID_CLEAR_NOTIFICATIONS_BY_LISTENER", "READ_SYSTEM_GRAMMATICAL_GENDER",
      "DEPRECATED_4", "ARCHIVE_ICON_OVERLAY", "UNARCHIVAL_CONFIRMATION", "EMERGENCY_LOCATION",
      "RECEIVE_SENSITIVE_NOTIFICATIONS"
  };
  private static final String[] PERMISSIONS = {
      "android.permission.ACCESS_COARSE_LOCATION", "android.permission.ACCESS_FINE_LOCATION",
      null, "android.permission.VIBRATE",
      "android.permission.READ_CONTACTS", "android.permission.WRITE_CONTACTS",
      "android.permission.READ_CALL_LOG", "android.permission.WRITE_CALL_LOG",
      "android.permission.READ_CALENDAR", "android.permission.WRITE_CALENDAR",
      "android.permission.ACCESS_WIFI_STATE", "android.permission.POST_NOTIFICATIONS",
      null, "android.permission.CALL_PHONE",
      "android.permission.READ_SMS", null,
      "android.permission.RECEIVE_SMS", "android.permission.RECEIVE_EMERGENCY_BROADCAST",
      "android.permission.RECEIVE_MMS", "android.permission.RECEIVE_WAP_PUSH",
      "android.permission.SEND_SMS", "android.permission.READ_SMS",
      null, "android.permission.WRITE_SETTINGS",
      "android.permission.SYSTEM_ALERT_WINDOW", "android.permission.ACCESS_NOTIFICATIONS",
      "android.permission.CAMERA", "android.permission.RECORD_AUDIO",
      null, null,
      null, null,
      null, null,
      null, null,
      null, null,
      null, null,
      "android.permission.WAKE_LOCK", null,
      null, "android.permission.PACKAGE_USAGE_STATS",
      null, null,
      null, null,
      null, null,
      null, "android.permission.READ_PHONE_STATE",
      "com.android.voicemail.permission.ADD_VOICEMAIL", "android.permission.USE_SIP",
      "android.permission.PROCESS_OUTGOING_CALLS", "android.permission.USE_FINGERPRINT",
      "android.permission.BODY_SENSORS", "android.permission.READ_CELL_BROADCASTS",
      null, "android.permission.READ_EXTERNAL_STORAGE",
      "android.permission.WRITE_EXTERNAL_STORAGE", "android.permission.TURN_SCREEN_ON",
      "android.permission.GET_ACCOUNTS", null,
      null, "android.permission.READ_PHONE_NUMBERS",
      "android.permission.REQUEST_INSTALL_PACKAGES", null,
      "android.permission.INSTANT_APP_FOREGROUND_SERVICE", "android.permission.ANSWER_PHONE_CALLS",
      null, "android.permission.CHANGE_WIFI_STATE",
      "android.permission.REQUEST_DELETE_PACKAGES", "android.permission.BIND_ACCESSIBILITY_SERVICE",
      "android.permission.ACCEPT_HANDOVER", "android.permission.MANAGE_IPSEC_TUNNELS",
      "android.permission.FOREGROUND_SERVICE", "android.permission.BLUETOOTH_SCAN",
      "android.permission.USE_BIOMETRIC", "android.permission.ACTIVITY_RECOGNITION",
      "android.permission.SMS_FINANCIAL_TRANSACTIONS", "android.permission.READ_MEDIA_AUDIO",
      null, "android.permission.READ_MEDIA_VIDEO",
      null, "android.permission.READ_MEDIA_IMAGES",
      null, null,
      null, null,
      "android.permission.ACCESS_MEDIA_LOCATION", null,
      "android.permission.MANAGE_EXTERNAL_STORAGE", "android.permission.INTERACT_ACROSS_PROFILES",
      null, "android.permission.LOADER_USAGE_STATS",
      null, null,
      null, null,
      null, null,
      null, "android.permission.MANAGE_ONGOING_CALLS",
      null, "android.permission.USE_ICC_AUTH_WITH_DEVICE_IDENTIFIER",
      null, "android.permission.SCHEDULE_EXACT_ALARM",
      null, null,
      "android.permission.MANAGE_MEDIA", "android.permission.BLUETOOTH_CONNECT",
      "android.permission.UWB_RANGING", null,
      "android.permission.BLUETOOTH_ADVERTISE", null,
      "android.permission.NEARBY_WIFI_DEVICES", null,
      null, null,
      null, null,
      null, "android.permission.READ_MEDIA_VISUAL_USER_SELECTED",
      null, null,
      null, "android.permission.FOREGROUND_SERVICE_SPECIAL_USE",
      null, null,
      null, "android.permission.CAPTURE_CONSENTLESS_BUGREPORT_ON_USERDEBUG_BUILD",
      null, "android.permission.USE_FULL_SCREEN_INTENT",
      null, null,
      "android.permission.RECEIVE_SANDBOX_TRIGGER_AUDIO", null,
      null, "android.permission.MEDIA_ROUTING_CONTROL",
      null, null,
      null, "android.permission.READ_SYSTEM_GRAMMATICAL_GENDER",
      null, null,
      null, "android.permission.LOCATION_BYPASS",
      null
  };
  private static final int[] SWITCH = {
      0, 1, 0, 3, 4, 5, 6, 7, 8, 9, 0, 11, 0, 13, 14, 15,
      16, 16, 18, 19, 20, 14, 15, 23, 24, 25, 26, 27, 28, 29, 30, 31,
      32, 33, 34, 35, 36, 37, 38, 39, 40, 0, 0, 43, 44, 45, 46, 47,
      48, 49, 50, 51, 52, 53, 54, 55, 56, 57, 58, 59, 60, 61, 62, 63,
      64, 65, 66, 67, 68, 69, 70, 71, 72, 73, 74, 75, 76, 77, 78, 79,
      80, 81, 82, 83, 84, 85, 86, 87, 88, 89, 90, 91, 92, 93, 94, 95,
      96, 97, 98, 99, 100, 101, 102, 103, 104, 105, 106, 107, 1, 0, 110, 111,
      112, 79, 114, 115, 116, 117, 118, 119, 120, 121, 122, 123, 124, 125, 126, 127,
      128, 129, 130, 131, 132, 133, 134, 135, 136, 137, 138, 139, 140, 141, 142, 143,
      144, 145, 146, 147, 148
  };
  private static final int[] DEFAULT_MODES = {
      0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 3,
      3, 3, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 3, 0, 0, 1, 1,
      0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 2, 0, 0, 3, 0, 0, 0, 0, 3, 0, 3, 0, 0, 0,
      0, 0, 0, 2, 0, 0, 0, 0, 3, 0, 2, 0, 2, 0, 2, 3, 0, 2, 0, 3, 3, 3, 1, 3,
      1, 3, 0, 2, 0, 0, 0, 3, 3, 3, 0, 3, 0, 0, 3, 0, 0, 0, 0, 0, 0, 0, 0, 0,
      0, 0, 0, 0, 3, 3, 0, 3, 3, 3, 3, 3, 1, 3, 0, 0, 3, 1, 0, 3, 0, 0, 0, 3,
      1, 0, 0, 0, 1
  };
  private static final int[] FORCE_COLLECT_NOTES = {120};
  /** ops whose permission permissionToOp maps (runtime, app-op package and app-op uid permission ops) */
  private static final int[] PERMISSION_OPS = {
      4, 5, 62, 8, 9, 20, 16, 14, 19, 18, 57, 59, 60, 90, 0, 1,
      51, 65, 13, 6, 7, 52, 53, 54, 69, 74, 27, 26, 56, 79, 81, 83,
      85, 123, 77, 111, 114, 112, 116, 11, 25, 24, 23, 43, 66, 76, 80, 75,
      68, 95, 92, 93, 103, 105, 107, 110, 61, 122, 127, 131, 133, 136, 139, 143
  };
  /** the ops' permissions that are runtime ("dangerous") and app-op permissions, and the background permissions */
  private static final String[] RUNTIME_PERMISSIONS = {
      "android.permission.ACCEPT_HANDOVER", "android.permission.ACCESS_COARSE_LOCATION",
      "android.permission.ACCESS_FINE_LOCATION", "android.permission.ACCESS_MEDIA_LOCATION",
      "android.permission.ACTIVITY_RECOGNITION", "android.permission.ANSWER_PHONE_CALLS",
      "android.permission.BLUETOOTH_ADVERTISE", "android.permission.BLUETOOTH_CONNECT",
      "android.permission.BLUETOOTH_SCAN", "android.permission.BODY_SENSORS",
      "android.permission.CALL_PHONE", "android.permission.CAMERA",
      "android.permission.GET_ACCOUNTS", "android.permission.NEARBY_WIFI_DEVICES",
      "android.permission.POST_NOTIFICATIONS", "android.permission.PROCESS_OUTGOING_CALLS",
      "android.permission.READ_CALENDAR", "android.permission.READ_CALL_LOG",
      "android.permission.READ_CELL_BROADCASTS", "android.permission.READ_CONTACTS",
      "android.permission.READ_EXTERNAL_STORAGE", "android.permission.READ_MEDIA_AUDIO",
      "android.permission.READ_MEDIA_IMAGES", "android.permission.READ_MEDIA_VIDEO",
      "android.permission.READ_MEDIA_VISUAL_USER_SELECTED", "android.permission.READ_PHONE_NUMBERS",
      "android.permission.READ_PHONE_STATE", "android.permission.READ_SMS",
      "android.permission.RECEIVE_MMS", "android.permission.RECEIVE_SMS",
      "android.permission.RECEIVE_WAP_PUSH", "android.permission.RECORD_AUDIO",
      "android.permission.SEND_SMS", "android.permission.USE_SIP",
      "android.permission.UWB_RANGING", "android.permission.WRITE_CALENDAR",
      "android.permission.WRITE_CALL_LOG", "android.permission.WRITE_CONTACTS",
      "android.permission.WRITE_EXTERNAL_STORAGE", "com.android.voicemail.permission.ADD_VOICEMAIL"
  };
  private static final String[] APPOP_PERMISSIONS = {
      "android.permission.ACCESS_NOTIFICATIONS", "android.permission.CAPTURE_CONSENTLESS_BUGREPORT_ON_USERDEBUG_BUILD",
      "android.permission.FOREGROUND_SERVICE_SPECIAL_USE", "android.permission.INSTANT_APP_FOREGROUND_SERVICE",
      "android.permission.INTERACT_ACROSS_PROFILES", "android.permission.LOADER_USAGE_STATS",
      "android.permission.MANAGE_EXTERNAL_STORAGE", "android.permission.MANAGE_IPSEC_TUNNELS",
      "android.permission.MANAGE_MEDIA", "android.permission.MANAGE_ONGOING_CALLS",
      "android.permission.MEDIA_ROUTING_CONTROL", "android.permission.PACKAGE_USAGE_STATS",
      "android.permission.RECEIVE_SANDBOX_TRIGGER_AUDIO", "android.permission.REQUEST_INSTALL_PACKAGES",
      "android.permission.SCHEDULE_EXACT_ALARM", "android.permission.SMS_FINANCIAL_TRANSACTIONS",
      "android.permission.SYSTEM_ALERT_WINDOW", "android.permission.TURN_SCREEN_ON",
      "android.permission.USE_FULL_SCREEN_INTENT", "android.permission.USE_ICC_AUTH_WITH_DEVICE_IDENTIFIER",
      "android.permission.WRITE_SETTINGS"
  };
  private static final String[] BACKGROUND_PERMISSIONS = {
      "android.permission.ACCESS_COARSE_LOCATION", "android.permission.ACCESS_BACKGROUND_LOCATION",
      "android.permission.ACCESS_FINE_LOCATION", "android.permission.ACCESS_BACKGROUND_LOCATION",
      "android.permission.BODY_SENSORS", "android.permission.BODY_SENSORS_BACKGROUND",
      "android.permission.CAMERA", "android.permission.BACKGROUND_CAMERA",
      "android.permission.RECORD_AUDIO", "android.permission.RECORD_BACKGROUND_AUDIO"
  };
  private static final String[] RUNTIME_BACKGROUND_PERMISSIONS = {"android.permission.ACCESS_BACKGROUND_LOCATION", "android.permission.BODY_SENSORS_BACKGROUND"};

  private static final HashMap<String, Integer> sOpStrToOp = new HashMap<>();
  private static final HashMap<String, Integer> sPermToOp = new HashMap<>();
  private static final HashMap<String, String> sBackground = new HashMap<>();
  static {
    for (int i = 0; i < _NUM_OP; i++) if (!NAMES[i].isEmpty()) sOpStrToOp.put(NAMES[i], i);
    for (int op : PERMISSION_OPS) if (PERMISSIONS[op] != null) sPermToOp.put(PERMISSIONS[op], op);
    for (int i = 0; i < BACKGROUND_PERMISSIONS.length; i += 2) sBackground.put(BACKGROUND_PERMISSIONS[i], BACKGROUND_PERMISSIONS[i + 1]);
  }

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public AppOpsManager(a2w.Hidden hidden) { }

  // ---- the table's hidden accessors (AppOpsManager's)
  /** @hide */
  public static int strOpToOp(String op) {
    Integer val = op == null ? null : sOpStrToOp.get(op);
    if (val == null) throw new IllegalArgumentException("Unknown operation string: " + op);
    return val;
  }
  /** @hide */
  public static String opToPublicName(int op) { return NAMES[op]; }
  /** (runtime) the shell's name of an op: its public name (android:camera), from itself, its debug name or its number */
  public static String a2w$opName(String s) {
    if (s == null) return null;
    if (sOpStrToOp.containsKey(s)) return s;
    for (int i = 0; i < SIMPLE_NAMES.length && i < NAMES.length; i++) if (SIMPLE_NAMES[i].equals(s)) return NAMES[i];
    try { int i = Integer.parseInt(s); return i >= 0 && i < NAMES.length ? NAMES[i] : null; } catch (NumberFormatException e) { return null; }
  }
  /** the modes set for the app's ops (appops set, setMode), by switch op */
  private static final java.util.HashMap<Integer, Integer> sSetModes = new java.util.HashMap<>();
  /** (runtime) a mode set for one of the app's ops (the shell's appops set) */
  public static void a2w$setMode(String op, int mode) {
    int code = strOpToOp(op);
    synchronized (sSetModes) { if (mode == MODE_DEFAULT) sSetModes.remove(SWITCH[code]); else sSetModes.put(SWITCH[code], mode); }
  }
  /** (runtime) the modes the shell set go (appops reset) */
  public static void a2w$resetModes() { synchronized (sSetModes) { sSetModes.clear(); } }
  /** @hide a mode for the op of the app (MANAGE_APP_OPS_MODES: the shell's identity) */
  public void setMode(String op, int uid, String packageName, int mode) {
    if (!android.app.UiAutomation.a2w$adopted("android.permission.MANAGE_APP_OPS_MODES")) {
      throw new SecurityException("uid " + Process.myUid() + " does not have android.permission.MANAGE_APP_OPS_MODES.");
    }
    if (isOwn(uid, packageName)) a2w$setMode(op, mode);
  }
  /** @hide */
  public void setUidMode(String appOp, int uid, int mode) { setMode(appOp, uid, myPackage(), mode); }
  /** @hide */
  public static String opToName(int op) { return op == OP_NONE ? "NONE" : op < SIMPLE_NAMES.length ? SIMPLE_NAMES[op] : "Unknown(" + op + ")"; }
  /** @hide */
  public static String opToPermission(int op) { return PERMISSIONS[op]; }
  /** @hide */
  public static String opToPermission(String op) { return PERMISSIONS[strOpToOp(op)]; }
  /** @hide */
  public static int opToSwitch(int op) { return SWITCH[op]; }
  /** @hide */
  public static int opToDefaultMode(int op) { return DEFAULT_MODES[op]; }
  /** @hide */
  public static int permissionToOpCode(String permission) {
    Integer op = sPermToOp.get(permission);
    return op == null ? OP_NONE : op;
  }
  /** @hide */
  public static boolean shouldForceCollectNoteForOp(int op) {
    for (int f : FORCE_COLLECT_NOTES) if (f == op) return true;
    return false;
  }
  /** @hide */
  public static String modeToName(int mode) {
    switch (mode) {
      case MODE_ALLOWED: return "allow";
      case MODE_IGNORED: return "ignore";
      case MODE_ERRORED: return "deny";
      case MODE_DEFAULT: return "default";
      case MODE_FOREGROUND: return "foreground";
      default: return "mode=" + mode;
    }
  }

  public static String permissionToOp(String permission) {
    Integer op = sPermToOp.get(permission);
    return op == null ? null : NAMES[op];
  }

  // ---- AppOpsService's answers for the app's uid and package

  private static String myPackage() { return Res.pkg(); }

  /** the uid and package belong together here: the app's own (a null package stands for the uid's) */
  private static boolean isOwn(int uid, String packageName) {
    return uid == Process.myUid() && (packageName == null || packageName.equals(myPackage()));
  }

  private static boolean contains(String[] a, String s) {
    for (String x : a) if (x.equals(s)) return true;
    return false;
  }

  private static boolean declared(String permission) {
    String[] p = Res.permissions();
    return p != null && contains(p, permission);
  }

  private static boolean granted(String permission) {
    Application app = ActivityThread.currentApplication();
    return app == null || app.checkPermission(permission, Process.myPid(), Process.myUid()) == android.content.pm.PackageManager.PERMISSION_GRANTED;
  }

  /** the mode PermissionPolicyService keeps for the app's switch op */
  private static int rawMode(int op) {
    synchronized (sSetModes) { Integer set = sSetModes.get(SWITCH[op]); if (set != null) return set; }
    int sw = SWITCH[op];
    String perm = PERMISSIONS[sw];
    if (perm != null && contains(RUNTIME_PERMISSIONS, perm) && declared(perm)) {
      if (!granted(perm)) return MODE_IGNORED;
      String bg = sBackground.get(perm);
      if (bg == null) return MODE_ALLOWED;
      // a background permission apps can hold (location, body sensors; camera's and the microphone's are internal)
      return contains(RUNTIME_BACKGROUND_PERMISSIONS, bg) && declared(bg) && granted(bg) ? MODE_ALLOWED : MODE_FOREGROUND;
    }
    return DEFAULT_MODES[sw];
  }

  /** UidState.evalMode: a foreground mode by the page's visibility */
  private static int evalMode(int mode) {
    if (mode == MODE_FOREGROUND) return a2w.Power.visible() ? MODE_ALLOWED : MODE_IGNORED;
    return mode;
  }

  private static int checkOperation(int op, int uid, String packageName, boolean raw) {
    if (!isOwn(uid, packageName)) return DEFAULT_MODES[op];
    int mode = rawMode(op);
    return raw ? mode : evalMode(mode);
  }

  private static int noteOperation(int op, int uid, String packageName) {
    if (!isOwn(uid, packageName)) return MODE_ERRORED;
    return evalMode(rawMode(op));
  }

  private static String buildSecurityExceptionMsg(int op, int uid, String packageName) {
    if (packageName == null) return "Unknown package from uid " + uid + " not allowed to perform " + SIMPLE_NAMES[op];
    return packageName + " from uid " + uid + " not allowed to perform " + SIMPLE_NAMES[op];
  }

  public int unsafeCheckOp(String op, int uid, String packageName) {
    int code = strOpToOp(op);
    int mode = checkOperation(code, uid, packageName, false);
    if (mode == MODE_ERRORED) throw new SecurityException(buildSecurityExceptionMsg(code, uid, packageName));
    return mode;
  }
  public int unsafeCheckOpNoThrow(String op, int uid, String packageName) {
    return checkOperation(strOpToOp(op), uid, packageName, false);
  }
  public int unsafeCheckOpRaw(String op, int uid, String packageName) {
    int code = strOpToOp(op);
    int mode = checkOperation(code, uid, packageName, true);
    if (mode == MODE_ERRORED) throw new SecurityException(buildSecurityExceptionMsg(code, uid, packageName));
    return mode;
  }
  public int unsafeCheckOpRawNoThrow(String op, int uid, String packageName) {
    return checkOperation(strOpToOp(op), uid, packageName, true);
  }
  @Deprecated
  public int checkOp(String op, int uid, String packageName) { return unsafeCheckOp(op, uid, packageName); }
  @Deprecated
  public int checkOpNoThrow(String op, int uid, String packageName) { return unsafeCheckOpNoThrow(op, uid, packageName); }

  public void checkPackage(int uid, String packageName) {
    if (packageName == null || !isOwn(uid, packageName)) {
      throw new SecurityException("Package " + packageName + " does not belong to " + uid);
    }
  }

  // ---- noting

  /** getNotedOpCollectionMode: ops guarded by runtime or app-op permissions are collected for the app's own notes */
  private static boolean collects(int op, int uid, String packageName) {
    if (!isOwn(uid, packageName == null ? myPackage() : packageName)) return false;
    if (shouldForceCollectNoteForOp(op)) return true;
    String perm = PERMISSIONS[op];
    return perm != null && (contains(RUNTIME_PERMISSIONS, perm) || contains(APPOP_PERMISSIONS, perm));
  }

  private static void collectNotedOpForSelf(SyncNotedAppOp syncOp) {
    OnOpNotedCallback cb;
    synchronized (sLock) { cb = sOnOpNotedCallback; }
    if (cb != null) cb.onSelfNoted(syncOp);
  }

  public int noteOp(String op, int uid, String packageName) { return noteOp(op, uid, packageName, null, null); }
  public int noteOp(String op, int uid, String packageName, String attributionTag, String message) {
    int code = strOpToOp(op);
    int mode = noteOpNoThrow(code, uid, packageName, attributionTag);
    if (mode == MODE_ERRORED) throw new SecurityException(buildSecurityExceptionMsg(code, uid, packageName));
    return mode;
  }
  @Deprecated
  public int noteOpNoThrow(String op, int uid, String packageName) { return noteOpNoThrow(op, uid, packageName, null, null); }
  public int noteOpNoThrow(String op, int uid, String packageName, String attributionTag, String message) {
    return noteOpNoThrow(strOpToOp(op), uid, packageName, attributionTag);
  }
  private int noteOpNoThrow(int op, int uid, String packageName, String attributionTag) {
    int mode = noteOperation(op, uid, packageName);
    if (mode == MODE_ALLOWED && collects(op, uid, packageName)) {
      collectNotedOpForSelf(new SyncNotedAppOp(mode, op, attributionTag, packageName));
    }
    return mode;
  }

  // proxy notes: the app (the proxy) on behalf of the proxied uid and package; both must be allowed
  private int proxyMode(int op, int proxiedUid, String proxiedPackageName) {
    int proxy = noteOperation(op, Process.myUid(), myPackage());
    if (proxy != MODE_ALLOWED) return proxy;
    return noteOperation(op, proxiedUid, proxiedPackageName);
  }
  private String proxyMessage(int op, int proxiedUid, String proxiedPackageName) {
    return "Proxy package " + myPackage() + " from uid " + Process.myUid() + " or calling package " + proxiedPackageName
        + " from uid " + proxiedUid + " not allowed to perform " + SIMPLE_NAMES[op];
  }
  @Deprecated
  public int noteProxyOp(String op, String proxiedPackageName) {
    return noteProxyOp(op, proxiedPackageName, android.os.Binder.getCallingUid(), null, null);
  }
  public int noteProxyOp(String op, String proxiedPackageName, int proxiedUid, String proxiedAttributionTag, String message) {
    int code = strOpToOp(op);
    int mode = noteProxyOpNoThrow(op, proxiedPackageName, proxiedUid, proxiedAttributionTag, message);
    if (mode == MODE_ERRORED) throw new SecurityException(proxyMessage(code, proxiedUid, proxiedPackageName));
    return mode;
  }
  @Deprecated
  public int noteProxyOpNoThrow(String op, String proxiedPackageName) {
    return noteProxyOpNoThrow(op, proxiedPackageName, android.os.Binder.getCallingUid(), null, null);
  }
  @Deprecated
  public int noteProxyOpNoThrow(String op, String proxiedPackageName, int proxiedUid) {
    return noteProxyOpNoThrow(op, proxiedPackageName, proxiedUid, null, null);
  }
  public int noteProxyOpNoThrow(String op, String proxiedPackageName, int proxiedUid, String proxiedAttributionTag, String message) {
    int code = strOpToOp(op);
    int mode = proxyMode(code, proxiedUid, proxiedPackageName);
    if (mode == MODE_ALLOWED && collects(code, proxiedUid, proxiedPackageName)) {
      collectNotedOpForSelf(new SyncNotedAppOp(mode, code, proxiedAttributionTag, proxiedPackageName));
    }
    return mode;
  }

  // ---- active ops

  private static final Object sLock = new Object();
  /** started ops: op/uid/package/tag -> nesting count */
  private static final HashMap<String, Integer> sStarted = new HashMap<>();
  private static final HashMap<OnOpActiveChangedListener, Object[]> sActiveWatchers = new HashMap<>();
  private static final HashMap<OnOpChangedListener, Object[]> sModeWatchers = new HashMap<>();
  private static OnOpNotedCallback sOnOpNotedCallback;

  private static String activeKey(int op, int uid, String packageName, String tag) {
    return op + "/" + uid + "/" + packageName + "/" + tag;
  }

  private int startOperation(int op, int uid, String packageName, String attributionTag) {
    int mode = noteOperation(op, uid, packageName);
    if (mode != MODE_ALLOWED) return mode;
    String pkg = packageName == null ? myPackage() : packageName;
    boolean becameActive;
    synchronized (sLock) {
      String k = activeKey(op, uid, pkg, attributionTag);
      Integer n = sStarted.get(k);
      sStarted.put(k, n == null ? 1 : n + 1);
      becameActive = n == null;
    }
    if (becameActive) activeChanged(op, uid, pkg, attributionTag, true);
    if (collects(op, uid, pkg)) collectNotedOpForSelf(new SyncNotedAppOp(mode, op, attributionTag, pkg));
    return mode;
  }

  private void finishOperation(int op, int uid, String packageName, String attributionTag) {
    if (!isOwn(uid, packageName)) return;
    String pkg = packageName == null ? myPackage() : packageName;
    boolean becameInactive = false;
    synchronized (sLock) {
      String k = activeKey(op, uid, pkg, attributionTag);
      Integer n = sStarted.get(k);
      if (n == null) return;   // not started: AppOpsService logs it and does nothing
      if (n == 1) { sStarted.remove(k); becameInactive = true; } else sStarted.put(k, n - 1);
    }
    if (becameInactive) activeChanged(op, uid, pkg, attributionTag, false);
  }

  private static void activeChanged(int op, int uid, String packageName, String tag, boolean active) {
    ArrayList<Map.Entry<OnOpActiveChangedListener, Object[]>> watchers;
    synchronized (sLock) { watchers = new ArrayList<>(sActiveWatchers.entrySet()); }
    for (Map.Entry<OnOpActiveChangedListener, Object[]> w : watchers) {
      int[] ops = (int[]) w.getValue()[0];
      Executor executor = (Executor) w.getValue()[1];
      boolean watched = false;
      for (int o : ops) if (o == op) watched = true;
      if (!watched) continue;
      OnOpActiveChangedListener l = w.getKey();
      executor.execute(() -> l.onOpActiveChanged(NAMES[op], uid, packageName, tag, 0 /* Context.DEVICE_ID_DEFAULT */, active,
          ATTRIBUTION_FLAGS_NONE, ATTRIBUTION_CHAIN_ID_NONE));
    }
  }

  public int startOp(String op, int uid, String packageName) { return startOp(op, uid, packageName, null, null); }
  public int startOp(String op, int uid, String packageName, String attributionTag, String message) {
    int code = strOpToOp(op);
    int mode = startOperation(code, uid, packageName, attributionTag);
    if (mode == MODE_ERRORED) throw new SecurityException(buildSecurityExceptionMsg(code, uid, packageName));
    return mode;
  }
  @Deprecated
  public int startOpNoThrow(String op, int uid, String packageName) { return startOpNoThrow(op, uid, packageName, null, null); }
  public int startOpNoThrow(String op, int uid, String packageName, String attributionTag, String message) {
    return startOperation(strOpToOp(op), uid, packageName, attributionTag);
  }
  public int startProxyOp(String op, int proxiedUid, String proxiedPackageName, String proxiedAttributionTag, String message) {
    int code = strOpToOp(op);
    int mode = startProxyOpNoThrow(op, proxiedUid, proxiedPackageName, proxiedAttributionTag, message);
    if (mode == MODE_ERRORED) throw new SecurityException(proxyMessage(code, proxiedUid, proxiedPackageName));
    return mode;
  }
  public int startProxyOpNoThrow(String op, int proxiedUid, String proxiedPackageName, String proxiedAttributionTag, String message) {
    int code = strOpToOp(op);
    int proxy = noteOperation(code, Process.myUid(), myPackage());
    if (proxy != MODE_ALLOWED) return proxy;
    return startOperation(code, proxiedUid, proxiedPackageName, proxiedAttributionTag);
  }
  public void finishOp(String op, int uid, String packageName) { finishOp(op, uid, packageName, null); }
  public void finishOp(String op, int uid, String packageName, String attributionTag) {
    finishOperation(strOpToOp(op), uid, packageName, attributionTag);
  }
  public void finishProxyOp(String op, int proxiedUid, String proxiedPackageName, String proxiedAttributionTag) {
    finishOperation(strOpToOp(op), proxiedUid, proxiedPackageName, proxiedAttributionTag);
  }

  public boolean isOpActive(String op, int uid, String packageName) {
    int code = strOpToOp(op);
    if (!isOwn(uid, packageName)) return false;   // others' ops: WATCH_APPOPS
    String prefix = code + "/" + uid + "/" + (packageName == null ? myPackage() : packageName) + "/";
    synchronized (sLock) {
      for (String k : sStarted.keySet()) if (k.startsWith(prefix)) return true;
    }
    return false;
  }

  // ---- watchers

  public void startWatchingActive(String[] ops, Executor executor, OnOpActiveChangedListener callback) {
    java.util.Objects.requireNonNull(ops, "ops cannot be null");
    java.util.Objects.requireNonNull(executor, "executor cannot be null");
    java.util.Objects.requireNonNull(callback, "callback cannot be null");
    int[] codes = new int[ops.length];
    for (int i = 0; i < ops.length; i++) codes[i] = strOpToOp(ops[i]);
    synchronized (sLock) {
      if (sActiveWatchers.containsKey(callback)) return;
      sActiveWatchers.put(callback, new Object[] {codes, executor});
    }
  }
  public void stopWatchingActive(OnOpActiveChangedListener callback) {
    synchronized (sLock) { sActiveWatchers.remove(callback); }
  }

  public void startWatchingMode(String op, String packageName, OnOpChangedListener callback) {
    startWatchingMode(op, packageName, 0, callback);
  }
  public void startWatchingMode(String op, String packageName, int flags, OnOpChangedListener callback) {
    int code = strOpToOp(op);
    synchronized (sLock) {
      if (sModeWatchers.containsKey(callback)) return;
      sModeWatchers.put(callback, new Object[] {code, packageName, flags});
    }
  }
  public void stopWatchingMode(OnOpChangedListener callback) {
    synchronized (sLock) { sModeWatchers.remove(callback); }
  }

  public void setOnOpNotedCallback(Executor asyncExecutor, OnOpNotedCallback callback) {
    if ((callback == null) != (asyncExecutor == null)) throw new IllegalStateException();
    synchronized (sLock) {
      if (callback == null) {
        if (sOnOpNotedCallback == null) throw new IllegalStateException("No callback is currently registered");
        sOnOpNotedCallback = null;
      } else {
        if (sOnOpNotedCallback != null) throw new IllegalStateException("Another callback is already registered");
        callback.mAsyncExecutor = asyncExecutor;
        sOnOpNotedCallback = callback;
      }
    }
  }

  /**
   * @hide An op the platform notes for the app outside a call of the app's (a delivery, a sensor event): handed to the
   * noted callback's executor as an AsyncNotedAppOp, as AppOpsService does for asynchronous notes.
   */
  public static void noteAsync(String op, String attributionTag, String message) {
    OnOpNotedCallback cb;
    synchronized (sLock) { cb = sOnOpNotedCallback; }
    if (cb == null) return;
    int code = strOpToOp(op);
    if (!collects(code, Process.myUid(), myPackage()) || evalMode(rawMode(code)) != MODE_ALLOWED) return;
    AsyncNotedAppOp a = new AsyncNotedAppOp(code, Process.myUid(), attributionTag, message, System.currentTimeMillis());
    cb.mAsyncExecutor.execute(() -> cb.onAsyncNoted(a));
  }

  public interface OnOpActiveChangedListener {
    void onOpActiveChanged(String op, int uid, String packageName, boolean active);
    /** @hide */
    default void onOpActiveChanged(String op, int uid, String packageName, String attributionTag, boolean active,
        int attributionFlags, int attributionChainId) {
      onOpActiveChanged(op, uid, packageName, active);
    }
    default void onOpActiveChanged(String op, int uid, String packageName, String attributionTag, int virtualDeviceId,
        boolean active, int attributionFlags, int attributionChainId) {
      onOpActiveChanged(op, uid, packageName, attributionTag, active, attributionFlags, attributionChainId);
    }
  }

  public interface OnOpChangedListener {
    void onOpChanged(String op, String packageName);
    default void onOpChanged(String op, String packageName, int userId, String persistentDeviceId) {
      if ("default:0".equals(persistentDeviceId)) onOpChanged(op, packageName);   // VirtualDeviceManager.PERSISTENT_DEVICE_ID_DEFAULT
    }
  }

  public static abstract class OnOpNotedCallback {
    Executor mAsyncExecutor;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public OnOpNotedCallback(a2w.Hidden hidden) { }
    public OnOpNotedCallback() { this((a2w.Hidden) null); }
    /** @hide */
    public Executor getAsyncNotedExecutor() { return mAsyncExecutor; }
    public abstract void onNoted(SyncNotedAppOp op);
    public abstract void onSelfNoted(SyncNotedAppOp op);
    public abstract void onAsyncNoted(AsyncNotedAppOp asyncOp);
  }
}
