package android.telephony;

import java.util.stream.IntStream;

import java.util.stream.Collectors;

import android.text.TextUtils;

import android.os.Handler;
import android.os.OutcomeReceiver;
import android.telecom.PhoneAccountHandle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/**
 * Telephony on a device without telephony (a Wi-Fi-only tablet): no SIM, no radio, no calls. Device identifiers follow
 * the platform's access rules: apps targeting API 29+ cannot read them (SecurityException); older apps get the page's
 * stable device id from {@link #getDeviceId()} as before. Calls that need carrier privileges or system permissions
 * throw SecurityException, as for any app.
 */
public class TelephonyManager {
  public static final String ACTION_CARRIER_MESSAGING_CLIENT_SERVICE = "android.telephony.action.CARRIER_MESSAGING_CLIENT_SERVICE";
  public static final String ACTION_CARRIER_SIGNAL_DEFAULT_NETWORK_AVAILABLE = "android.telephony.action.CARRIER_SIGNAL_DEFAULT_NETWORK_AVAILABLE";
  public static final String ACTION_CARRIER_SIGNAL_PCO_VALUE = "android.telephony.action.CARRIER_SIGNAL_PCO_VALUE";
  public static final String ACTION_CARRIER_SIGNAL_REDIRECTED = "android.telephony.action.CARRIER_SIGNAL_REDIRECTED";
  public static final String ACTION_CARRIER_SIGNAL_REQUEST_NETWORK_FAILED = "android.telephony.action.CARRIER_SIGNAL_REQUEST_NETWORK_FAILED";
  public static final String ACTION_CARRIER_SIGNAL_RESET = "android.telephony.action.CARRIER_SIGNAL_RESET";
  public static final String ACTION_CONFIGURE_VOICEMAIL = "android.telephony.action.CONFIGURE_VOICEMAIL";
  public static final String ACTION_MULTI_SIM_CONFIG_CHANGED = "android.telephony.action.MULTI_SIM_CONFIG_CHANGED";
  public static final String ACTION_NETWORK_COUNTRY_CHANGED = "android.telephony.action.NETWORK_COUNTRY_CHANGED";
  public static final String ACTION_PHONE_STATE_CHANGED = "android.intent.action.PHONE_STATE";
  public static final String ACTION_RESET_MOBILE_NETWORK_SETTINGS = "android.telephony.action.RESET_MOBILE_NETWORK_SETTINGS";
  public static final String ACTION_RESPOND_VIA_MESSAGE = "android.intent.action.RESPOND_VIA_MESSAGE";
  public static final String ACTION_SECRET_CODE = "android.telephony.action.SECRET_CODE";
  public static final String ACTION_SHOW_VOICEMAIL_NOTIFICATION = "android.telephony.action.SHOW_VOICEMAIL_NOTIFICATION";
  public static final String ACTION_SUBSCRIPTION_CARRIER_IDENTITY_CHANGED = "android.telephony.action.SUBSCRIPTION_CARRIER_IDENTITY_CHANGED";
  public static final String ACTION_SUBSCRIPTION_SPECIFIC_CARRIER_IDENTITY_CHANGED = "android.telephony.action.SUBSCRIPTION_SPECIFIC_CARRIER_IDENTITY_CHANGED";
  public static final int ALLOWED_NETWORK_TYPES_REASON_CARRIER = 2;
  public static final int ALLOWED_NETWORK_TYPES_REASON_USER = 0;
  public static final int APPTYPE_CSIM = 4;
  public static final int APPTYPE_ISIM = 5;
  public static final int APPTYPE_RUIM = 3;
  public static final int APPTYPE_SIM = 1;
  public static final int APPTYPE_UNKNOWN = 0;
  public static final int APPTYPE_USIM = 2;
  public static final int AUTHTYPE_EAP_AKA = 129;
  public static final int AUTHTYPE_EAP_SIM = 128;
  public static final int AUTHTYPE_GBA_BOOTSTRAP = 132;
  public static final int AUTHTYPE_GBA_NAF_KEY_EXTERNAL = 133;
  public static final int CALL_COMPOSER_STATUS_BUSINESS_ONLY = 2;
  public static final int CALL_COMPOSER_STATUS_OFF = 0;
  public static final int CALL_COMPOSER_STATUS_ON = 1;
  public static final int CALL_STATE_IDLE = 0;
  public static final int CALL_STATE_OFFHOOK = 2;
  public static final int CALL_STATE_RINGING = 1;
  public static final String CAPABILITY_SLICING_CONFIG_SUPPORTED = "CAPABILITY_SLICING_CONFIG_SUPPORTED";
  public static final int CARRIER_RESTRICTION_STATUS_NOT_RESTRICTED = 1;
  public static final int CARRIER_RESTRICTION_STATUS_RESTRICTED = 2;
  public static final int CARRIER_RESTRICTION_STATUS_RESTRICTED_TO_CALLER = 3;
  public static final int CARRIER_RESTRICTION_STATUS_UNKNOWN = 0;
  public static final int CDMA_ROAMING_MODE_AFFILIATED = 1;
  public static final int CDMA_ROAMING_MODE_ANY = 2;
  public static final int CDMA_ROAMING_MODE_HOME = 0;
  public static final int CDMA_ROAMING_MODE_RADIO_DEFAULT = -1;
  public static final int DATA_ACTIVITY_DORMANT = 4;
  public static final int DATA_ACTIVITY_IN = 1;
  public static final int DATA_ACTIVITY_INOUT = 3;
  public static final int DATA_ACTIVITY_NONE = 0;
  public static final int DATA_ACTIVITY_OUT = 2;
  public static final int DATA_CONNECTED = 2;
  public static final int DATA_CONNECTING = 1;
  public static final int DATA_DISCONNECTED = 0;
  public static final int DATA_DISCONNECTING = 4;
  public static final int DATA_ENABLED_REASON_CARRIER = 2;
  public static final int DATA_ENABLED_REASON_OVERRIDE = 4;
  public static final int DATA_ENABLED_REASON_POLICY = 1;
  public static final int DATA_ENABLED_REASON_THERMAL = 3;
  public static final int DATA_ENABLED_REASON_UNKNOWN = -1;
  public static final int DATA_ENABLED_REASON_USER = 0;
  public static final int DATA_HANDOVER_IN_PROGRESS = 5;
  public static final int DATA_SUSPENDED = 3;
  public static final int DATA_UNKNOWN = -1;
  public static final int DEFAULT_PORT_INDEX = 0;
  public static final int ERI_FLASH = 2;
  public static final int ERI_OFF = 1;
  public static final int ERI_ON = 0;
  public static final String EVENT_DISPLAY_EMERGENCY_MESSAGE = "android.telephony.event.DISPLAY_EMERGENCY_MESSAGE";
  public static final String EXTRA_ACTIVE_SIM_SUPPORTED_COUNT = "android.telephony.extra.ACTIVE_SIM_SUPPORTED_COUNT";
  public static final String EXTRA_APN_PROTOCOL = "android.telephony.extra.APN_PROTOCOL";
  public static final String EXTRA_APN_TYPE = "android.telephony.extra.APN_TYPE";
  public static final String EXTRA_CALL_VOICEMAIL_INTENT = "android.telephony.extra.CALL_VOICEMAIL_INTENT";
  public static final String EXTRA_CARRIER_ID = "android.telephony.extra.CARRIER_ID";
  public static final String EXTRA_CARRIER_NAME = "android.telephony.extra.CARRIER_NAME";
  public static final String EXTRA_DATA_FAIL_CAUSE = "android.telephony.extra.DATA_FAIL_CAUSE";
  public static final String EXTRA_DEFAULT_NETWORK_AVAILABLE = "android.telephony.extra.DEFAULT_NETWORK_AVAILABLE";
  public static final String EXTRA_EMERGENCY_CALL_TO_SATELLITE_HANDOVER_TYPE = "android.telephony.extra.EMERGENCY_CALL_TO_SATELLITE_HANDOVER_TYPE";
  public static final String EXTRA_EMERGENCY_CALL_TO_SATELLITE_LAUNCH_INTENT = "android.telephony.extra.EMERGENCY_CALL_TO_SATELLITE_LAUNCH_INTENT";
  public static final String EXTRA_HIDE_PUBLIC_SETTINGS = "android.telephony.extra.HIDE_PUBLIC_SETTINGS";
  public static final String EXTRA_INCOMING_NUMBER = "incoming_number";
  public static final String EXTRA_IS_REFRESH = "android.telephony.extra.IS_REFRESH";
  public static final String EXTRA_LAST_KNOWN_NETWORK_COUNTRY = "android.telephony.extra.LAST_KNOWN_NETWORK_COUNTRY";
  public static final String EXTRA_LAUNCH_VOICEMAIL_SETTINGS_INTENT = "android.telephony.extra.LAUNCH_VOICEMAIL_SETTINGS_INTENT";
  public static final String EXTRA_NETWORK_COUNTRY = "android.telephony.extra.NETWORK_COUNTRY";
  public static final String EXTRA_NOTIFICATION_COUNT = "android.telephony.extra.NOTIFICATION_COUNT";
  public static final String EXTRA_PCO_ID = "android.telephony.extra.PCO_ID";
  public static final String EXTRA_PCO_VALUE = "android.telephony.extra.PCO_VALUE";
  public static final String EXTRA_PHONE_ACCOUNT_HANDLE = "android.telephony.extra.PHONE_ACCOUNT_HANDLE";
  public static final String EXTRA_REDIRECTION_URL = "android.telephony.extra.REDIRECTION_URL";
  public static final String EXTRA_SPECIFIC_CARRIER_ID = "android.telephony.extra.SPECIFIC_CARRIER_ID";
  public static final String EXTRA_SPECIFIC_CARRIER_NAME = "android.telephony.extra.SPECIFIC_CARRIER_NAME";
  public static final String EXTRA_STATE = "state";
  public static final String EXTRA_SUBSCRIPTION_ID = "android.telephony.extra.SUBSCRIPTION_ID";
  public static final String EXTRA_VOICEMAIL_NUMBER = "android.telephony.extra.VOICEMAIL_NUMBER";
  public static final int INCLUDE_LOCATION_DATA_COARSE = 1;
  public static final int INCLUDE_LOCATION_DATA_FINE = 2;
  public static final int INCLUDE_LOCATION_DATA_NONE = 0;
  public static final String METADATA_HIDE_VOICEMAIL_SETTINGS_MENU = "android.telephony.HIDE_VOICEMAIL_SETTINGS_MENU";
  public static final int MULTISIM_ALLOWED = 0;
  public static final int MULTISIM_NOT_SUPPORTED_BY_CARRIER = 2;
  public static final int MULTISIM_NOT_SUPPORTED_BY_HARDWARE = 1;
  public static final int NETWORK_SELECTION_MODE_AUTO = 1;
  public static final int NETWORK_SELECTION_MODE_MANUAL = 2;
  public static final int NETWORK_SELECTION_MODE_UNKNOWN = 0;
  public static final int NETWORK_TYPE_1xRTT = 7;
  public static final long NETWORK_TYPE_BITMASK_1xRTT = 64l;
  public static final long NETWORK_TYPE_BITMASK_CDMA = 8l;
  public static final long NETWORK_TYPE_BITMASK_EDGE = 2l;
  public static final long NETWORK_TYPE_BITMASK_EHRPD = 8192l;
  public static final long NETWORK_TYPE_BITMASK_EVDO_0 = 16l;
  public static final long NETWORK_TYPE_BITMASK_EVDO_A = 32l;
  public static final long NETWORK_TYPE_BITMASK_EVDO_B = 2048l;
  public static final long NETWORK_TYPE_BITMASK_GPRS = 1l;
  public static final long NETWORK_TYPE_BITMASK_GSM = 32768l;
  public static final long NETWORK_TYPE_BITMASK_HSDPA = 128l;
  public static final long NETWORK_TYPE_BITMASK_HSPA = 512l;
  public static final long NETWORK_TYPE_BITMASK_HSPAP = 16384l;
  public static final long NETWORK_TYPE_BITMASK_HSUPA = 256l;
  public static final long NETWORK_TYPE_BITMASK_IWLAN = 131072l;
  public static final long NETWORK_TYPE_BITMASK_LTE = 4096l;
  public static final long NETWORK_TYPE_BITMASK_LTE_CA = 262144l;
  public static final long NETWORK_TYPE_BITMASK_NR = 524288l;
  public static final long NETWORK_TYPE_BITMASK_TD_SCDMA = 65536l;
  public static final long NETWORK_TYPE_BITMASK_UMTS = 4l;
  public static final long NETWORK_TYPE_BITMASK_UNKNOWN = 0l;
  public static final int NETWORK_TYPE_CDMA = 4;
  public static final int NETWORK_TYPE_EDGE = 2;
  public static final int NETWORK_TYPE_EHRPD = 14;
  public static final int NETWORK_TYPE_EVDO_0 = 5;
  public static final int NETWORK_TYPE_EVDO_A = 6;
  public static final int NETWORK_TYPE_EVDO_B = 12;
  public static final int NETWORK_TYPE_GPRS = 1;
  public static final int NETWORK_TYPE_GSM = 16;
  public static final int NETWORK_TYPE_HSDPA = 8;
  public static final int NETWORK_TYPE_HSPA = 10;
  public static final int NETWORK_TYPE_HSPAP = 15;
  public static final int NETWORK_TYPE_HSUPA = 9;
  public static final int NETWORK_TYPE_IDEN = 11;
  public static final int NETWORK_TYPE_IWLAN = 18;
  public static final int NETWORK_TYPE_LTE = 13;
  public static final int NETWORK_TYPE_NR = 20;
  public static final int NETWORK_TYPE_TD_SCDMA = 17;
  public static final int NETWORK_TYPE_UMTS = 3;
  public static final int NETWORK_TYPE_UNKNOWN = 0;
  public static final int PHONE_TYPE_CDMA = 2;
  public static final int PHONE_TYPE_GSM = 1;
  public static final int PHONE_TYPE_NONE = 0;
  public static final int PHONE_TYPE_SIP = 3;
  public static final int PREMIUM_CAPABILITY_PRIORITIZE_LATENCY = 34;
  public static final int PURCHASE_PREMIUM_CAPABILITY_RESULT_ALREADY_IN_PROGRESS = 4;
  public static final int PURCHASE_PREMIUM_CAPABILITY_RESULT_ALREADY_PURCHASED = 3;
  public static final int PURCHASE_PREMIUM_CAPABILITY_RESULT_CARRIER_DISABLED = 7;
  public static final int PURCHASE_PREMIUM_CAPABILITY_RESULT_CARRIER_ERROR = 8;
  public static final int PURCHASE_PREMIUM_CAPABILITY_RESULT_ENTITLEMENT_CHECK_FAILED = 13;
  public static final int PURCHASE_PREMIUM_CAPABILITY_RESULT_FEATURE_NOT_SUPPORTED = 10;
  public static final int PURCHASE_PREMIUM_CAPABILITY_RESULT_NETWORK_NOT_AVAILABLE = 12;
  public static final int PURCHASE_PREMIUM_CAPABILITY_RESULT_NOT_DEFAULT_DATA_SUBSCRIPTION = 14;
  public static final int PURCHASE_PREMIUM_CAPABILITY_RESULT_NOT_FOREGROUND = 5;
  public static final int PURCHASE_PREMIUM_CAPABILITY_RESULT_PENDING_NETWORK_SETUP = 15;
  public static final int PURCHASE_PREMIUM_CAPABILITY_RESULT_REQUEST_FAILED = 11;
  public static final int PURCHASE_PREMIUM_CAPABILITY_RESULT_SUCCESS = 1;
  public static final int PURCHASE_PREMIUM_CAPABILITY_RESULT_THROTTLED = 2;
  public static final int PURCHASE_PREMIUM_CAPABILITY_RESULT_TIMEOUT = 9;
  public static final int PURCHASE_PREMIUM_CAPABILITY_RESULT_USER_CANCELED = 6;
  public static final int PURCHASE_PREMIUM_CAPABILITY_RESULT_USER_DISABLED = 16;
  public static final int SET_OPPORTUNISTIC_SUB_INACTIVE_SUBSCRIPTION = 2;
  public static final int SET_OPPORTUNISTIC_SUB_NO_OPPORTUNISTIC_SUB_AVAILABLE = 3;
  public static final int SET_OPPORTUNISTIC_SUB_REMOTE_SERVICE_EXCEPTION = 4;
  public static final int SET_OPPORTUNISTIC_SUB_SUCCESS = 0;
  public static final int SET_OPPORTUNISTIC_SUB_VALIDATION_FAILED = 1;
  public static final int SIM_STATE_ABSENT = 1;
  public static final int SIM_STATE_CARD_IO_ERROR = 8;
  public static final int SIM_STATE_CARD_RESTRICTED = 9;
  public static final int SIM_STATE_NETWORK_LOCKED = 4;
  public static final int SIM_STATE_NOT_READY = 6;
  public static final int SIM_STATE_PERM_DISABLED = 7;
  public static final int SIM_STATE_PIN_REQUIRED = 2;
  public static final int SIM_STATE_PUK_REQUIRED = 3;
  public static final int SIM_STATE_READY = 5;
  public static final int SIM_STATE_UNKNOWN = 0;
  public static final int UNINITIALIZED_CARD_ID = -2;
  public static final int UNKNOWN_CARRIER_ID = -1;
  public static final int UNSUPPORTED_CARD_ID = -1;
  public static final int UPDATE_AVAILABLE_NETWORKS_ABORTED = 2;
  public static final int UPDATE_AVAILABLE_NETWORKS_DISABLE_MODEM_FAIL = 5;
  public static final int UPDATE_AVAILABLE_NETWORKS_ENABLE_MODEM_FAIL = 6;
  public static final int UPDATE_AVAILABLE_NETWORKS_INVALID_ARGUMENTS = 3;
  public static final int UPDATE_AVAILABLE_NETWORKS_MULTIPLE_NETWORKS_NOT_SUPPORTED = 7;
  public static final int UPDATE_AVAILABLE_NETWORKS_NO_CARRIER_PRIVILEGE = 4;
  public static final int UPDATE_AVAILABLE_NETWORKS_NO_OPPORTUNISTIC_SUB_AVAILABLE = 8;
  public static final int UPDATE_AVAILABLE_NETWORKS_REMOTE_SERVICE_EXCEPTION = 9;
  public static final int UPDATE_AVAILABLE_NETWORKS_SERVICE_IS_DISABLED = 10;
  public static final int UPDATE_AVAILABLE_NETWORKS_SUCCESS = 0;
  public static final int UPDATE_AVAILABLE_NETWORKS_UNKNOWN_FAILURE = 1;
  public static final int USSD_ERROR_SERVICE_UNAVAIL = -2;
  public static final int USSD_RETURN_FAILURE = -1;
  public static final String VVM_TYPE_CVVM = "vvm_type_cvvm";
  public static final String VVM_TYPE_OMTP = "vvm_type_omtp";
  private final int mSubId;
  public TelephonyManager() { this(SubscriptionManager.INVALID_SUBSCRIPTION_ID); }
  private TelephonyManager(int subId) { mSubId = subId; }

  private static boolean modernIds() { return a2w.Res.targetSdk() >= 29; }
  private static SecurityException noIdentifierAccess(String what) {
    return new SecurityException(what + ": The uid " + android.os.Process.myUid() + " does not meet the requirements to access device identifiers.");
  }
  private static SecurityException noCarrierPrivilege(String what) {
    return new SecurityException(what + ": Neither user " + android.os.Process.myUid() + " nor current process has android.permission.MODIFY_PHONE_STATE or carrier privileges.");
  }
  private static SecurityException noPrivilegedState(String what) {
    return new SecurityException(what + ": Neither user " + android.os.Process.myUid() + " nor current process has android.permission.READ_PRIVILEGED_PHONE_STATE.");
  }

  // ---------------------------------------------------------------- the device: no modem
  @a2w.Absent public int getPhoneCount() { return 0; }
  @a2w.Absent public int getActiveModemCount() { return 0; }
  @a2w.Absent public int getSupportedModemCount() { return 0; }
  @a2w.Absent public int getPhoneType() { return PHONE_TYPE_NONE; }
  public TelephonyManager createForSubscriptionId(int subId) { return new TelephonyManager(subId); }
  /** no phone account on a device without calls */
  @a2w.Absent public TelephonyManager createForPhoneAccountHandle(PhoneAccountHandle phoneAccountHandle) { return null; }
  public int getSubscriptionId() { return mSubId; }
  @a2w.Absent public int getSubscriptionId(PhoneAccountHandle phoneAccountHandle) { return SubscriptionManager.INVALID_SUBSCRIPTION_ID; }
  @a2w.Absent public PhoneAccountHandle getPhoneAccountHandle() { return null; }
  public static long getMaximumCallComposerPictureSize() { return 80000; }
  @a2w.Absent public boolean isVoiceCapable() { return false; }
  @a2w.Absent public boolean isDeviceVoiceCapable() { return false; }
  @a2w.Absent public boolean isSmsCapable() { return false; }
  @a2w.Absent public boolean isDeviceSmsCapable() { return false; }
  @a2w.Absent public boolean isDataCapable() { return false; }
  @a2w.Absent public boolean isWorldPhone() { return false; }
  @a2w.Absent public boolean isTtyModeSupported() { return false; }
  @a2w.Absent public boolean isRttSupported() { return false; }
  @a2w.Absent public boolean isHearingAidCompatibilitySupported() { return false; }
  @a2w.Absent public boolean canChangeDtmfToneLength() { return false; }
  @a2w.Absent public boolean isConcurrentVoiceAndDataSupported() { return false; }
  @a2w.Absent public int isMultiSimSupported() { return MULTISIM_NOT_SUPPORTED_BY_HARDWARE; }
  @a2w.Absent public boolean doesSwitchMultiSimConfigTriggerReboot() { return false; }
  public void switchMultiSimConfig(int numOfSims) { throw noCarrierPrivilege("switchMultiSimConfig"); }
  @a2w.Absent public boolean isModemEnabledForSlot(int slotIndex) { return false; }
  @a2w.Absent public boolean isRadioInterfaceCapabilitySupported(String capability) { return false; }
  @a2w.Absent public long getSupportedRadioAccessFamily() { return NETWORK_TYPE_BITMASK_UNKNOWN; }
  public void rebootModem() { throw noCarrierPrivilege("rebootModem"); }

  // ---------------------------------------------------------------- identifiers
  public String getDeviceId() {
    if (modernIds()) throw noIdentifierAccess("getDeviceId");
    return a2w.Host.deviceId();
  }
  public String getDeviceId(int slotIndex) {
    if (modernIds()) throw noIdentifierAccess("getDeviceId");
    return slotIndex == 0 ? a2w.Host.deviceId() : null;
  }
  public String getImei() { return getImei(0); }
  public String getImei(int slotIndex) {
    if (modernIds()) throw noIdentifierAccess("getImeiForSlot");
    return null;   // no GSM radio
  }
  public String getPrimaryImei() {
    if (modernIds()) throw noIdentifierAccess("getPrimaryImei");
    throw new UnsupportedOperationException("Device does not support getPrimaryImei");
  }
  public String getMeid() { return getMeid(0); }
  public String getMeid(int slotIndex) {
    if (modernIds()) throw noIdentifierAccess("getMeidForSlot");
    return null;   // no CDMA radio
  }
  @a2w.Absent public String getTypeAllocationCode() { return null; }
  @a2w.Absent public String getTypeAllocationCode(int slotIndex) { return null; }
  @a2w.Absent public String getManufacturerCode() { return null; }
  @a2w.Absent public String getManufacturerCode(int slotIndex) { return null; }
  public String getNai() {
    if (modernIds()) throw noIdentifierAccess("getNai");
    return null;
  }
  public String getSubscriberId() {
    if (modernIds()) throw noIdentifierAccess("getSubscriberId");
    return null;
  }
  public String getSimSerialNumber() {
    if (modernIds()) throw noIdentifierAccess("getSimSerialNumber");
    return null;
  }
  @a2w.Absent public String getLine1Number() { return null; }
  @a2w.Absent public String getDeviceSoftwareVersion() { return null; }
  @a2w.Absent public String getGroupIdLevel1() { return null; }
  @a2w.Absent public String getVoiceMailNumber() { return null; }
  @a2w.Absent public String getVoiceMailAlphaTag() { return null; }
  @a2w.Absent public String getVisualVoicemailPackageName() { return null; }
  @a2w.Absent public String getMmsUserAgent() { return null; }
  @a2w.Absent public String getMmsUAProfUrl() { return null; }
  @a2w.Absent public String getIccAuthentication(int appType, int authType, String data) { return null; }
  @a2w.Absent public String[] getForbiddenPlmns() { return null; }
  @a2w.Absent public List<String> getEquivalentHomePlmns() { return new ArrayList<>(); }

  // ---------------------------------------------------------------- SIM: absent
  @a2w.Absent public int getSimState() { return SIM_STATE_ABSENT; }
  @a2w.Absent public int getSimState(int slotIndex) { return SIM_STATE_ABSENT; }
  @a2w.Absent public boolean hasIccCard() { return false; }
  @a2w.Absent public String getSimOperator() { return ""; }
  @a2w.Absent public String getSimOperatorName() { return ""; }
  @a2w.Absent public String getSimCountryIso() { return ""; }
  @a2w.Absent public int getSimCarrierId() { return UNKNOWN_CARRIER_ID; }
  @a2w.Absent public CharSequence getSimCarrierIdName() { return null; }
  @a2w.Absent public int getSimSpecificCarrierId() { return UNKNOWN_CARRIER_ID; }
  @a2w.Absent public CharSequence getSimSpecificCarrierIdName() { return null; }
  @a2w.Absent public int getCarrierIdFromSimMccMnc() { return UNKNOWN_CARRIER_ID; }
  @a2w.Absent public int getCardIdForDefaultEuicc() { return UNSUPPORTED_CARD_ID; }
  @a2w.Absent public List<UiccCardInfo> getUiccCardsInfo() { return new ArrayList<>(); }
  public void getCarrierRestrictionStatus(Executor executor, Consumer<Integer> resultListener) {
    executor.execute(() -> resultListener.accept(CARRIER_RESTRICTION_STATUS_UNKNOWN));
  }
  /** no carrier configuration service without telephony */
  @a2w.Absent public android.os.PersistableBundle getCarrierConfig() { return null; }
  @a2w.Absent public boolean hasCarrierPrivileges() { return false; }
  public IccOpenLogicalChannelResponse iccOpenLogicalChannel(String AID) { throw noCarrierPrivilege("iccOpenLogicalChannel"); }
  public IccOpenLogicalChannelResponse iccOpenLogicalChannel(String AID, int p2) { throw noCarrierPrivilege("iccOpenLogicalChannel"); }
  public boolean iccCloseLogicalChannel(int channel) { throw noCarrierPrivilege("iccCloseLogicalChannel"); }
  public String iccTransmitApduLogicalChannel(int channel, int cla, int instruction, int p1, int p2, int p3, String data) {
    throw noCarrierPrivilege("iccTransmitApduLogicalChannel");
  }
  public String iccTransmitApduBasicChannel(int cla, int instruction, int p1, int p2, int p3, String data) { throw noCarrierPrivilege("iccTransmitApduBasicChannel"); }
  public byte[] iccExchangeSimIO(int fileID, int command, int p1, int p2, int p3, String filePath) { throw noCarrierPrivilege("iccExchangeSimIO"); }
  public String sendEnvelopeWithStatus(String content) { throw noCarrierPrivilege("sendEnvelopeWithStatus"); }
  public boolean setLine1NumberForDisplay(String alphaTag, String number) { throw noCarrierPrivilege("setLine1NumberForDisplay"); }
  public boolean setVoiceMailNumber(String alphaTag, String number) { throw noCarrierPrivilege("setVoiceMailNumber"); }
  public boolean setOperatorBrandOverride(String brand) { throw noCarrierPrivilege("setOperatorBrandOverride"); }
  public boolean setPreferredNetworkTypeToGlobal() { throw noCarrierPrivilege("setPreferredNetworkTypeToGlobal"); }
  public int setForbiddenPlmns(List<String> fplmns) { throw noCarrierPrivilege("setForbiddenPlmns"); }
  public void setVisualVoicemailSmsFilterSettings(VisualVoicemailSmsFilterSettings settings) { throw noCarrierPrivilege("setVisualVoicemailSmsFilterSettings"); }
  public void sendVisualVoicemailSms(String number, int port, String text, android.app.PendingIntent sentIntent) {
    throw noCarrierPrivilege("sendVisualVoicemailSms");
  }

  // ---------------------------------------------------------------- network: none
  @a2w.Absent public String getNetworkOperator() { return ""; }
  @a2w.Absent public String getNetworkOperatorName() { return ""; }
  @a2w.Absent public String getNetworkCountryIso() { return ""; }
  @a2w.Absent public String getNetworkCountryIso(int slotIndex) {
    if (slotIndex != Integer.MAX_VALUE /* the default slot */ && (slotIndex < 0 || slotIndex >= Math.max(1, getActiveModemCount()))) {
      throw new IllegalArgumentException("invalid slot index " + slotIndex);
    }
    return "";
  }
  @a2w.Absent public String getNetworkSpecifier() { return String.valueOf(mSubId); }
  @a2w.Absent public int getNetworkType() { return NETWORK_TYPE_UNKNOWN; }
  @a2w.Absent public int getDataNetworkType() { return NETWORK_TYPE_UNKNOWN; }
  @a2w.Absent public int getVoiceNetworkType() { return NETWORK_TYPE_UNKNOWN; }
  @a2w.Absent public boolean isNetworkRoaming() { return false; }
  @a2w.Absent public int getNetworkSelectionMode() { return NETWORK_SELECTION_MODE_UNKNOWN; }
  @a2w.Absent public String getManualNetworkSelectionPlmn() { return ""; }
  @a2w.Absent public boolean isManualNetworkSelectionAllowed() { return false; }
  public void setNetworkSelectionModeAutomatic() { throw noCarrierPrivilege("setNetworkSelectionModeAutomatic"); }
  public boolean setNetworkSelectionModeManual(String operatorNumeric, boolean persistSelection) { throw noCarrierPrivilege("setNetworkSelectionModeManual"); }
  public boolean setNetworkSelectionModeManual(String operatorNumeric, boolean persistSelection, int ran) { throw noCarrierPrivilege("setNetworkSelectionModeManual"); }
  public NetworkScan requestNetworkScan(NetworkScanRequest request, Executor executor, TelephonyScanManager.NetworkScanCallback callback) {
    throw noCarrierPrivilege("requestNetworkScan");
  }
  public NetworkScan requestNetworkScan(int includeLocationData, NetworkScanRequest request, Executor executor, TelephonyScanManager.NetworkScanCallback callback) {
    throw noCarrierPrivilege("requestNetworkScan");
  }
  public void setAllowedNetworkTypesForReason(int reason, long allowedNetworkTypes) { throw noCarrierPrivilege("setAllowedNetworkTypesForReason"); }
  public long getAllowedNetworkTypesForReason(int reason) { throw noPrivilegedState("getAllowedNetworkTypesForReason"); }
  @a2w.Absent public ServiceState getServiceState() { return null; }
  @a2w.Absent public ServiceState getServiceState(int includeLocationData) { return null; }
  @a2w.Absent public SignalStrength getSignalStrength() { return null; }
  @a2w.Absent public CellLocation getCellLocation() { return null; }
  @a2w.Absent public List<CellInfo> getAllCellInfo() { return new ArrayList<>(); }
  /** (API 3-28) the neighboring cells: there is no radio, so there are none */
  @Deprecated public List<NeighboringCellInfo> getNeighboringCellInfo() { return new ArrayList<>(); }
  public void requestCellInfoUpdate(Executor executor, CellInfoCallback callback) {
    executor.execute(() -> callback.onCellInfo(new ArrayList<>()));
  }
  public void setSignalStrengthUpdateRequest(SignalStrengthUpdateRequest request) { if (request == null) throw new NullPointerException("request"); }
  public void clearSignalStrengthUpdateRequest(SignalStrengthUpdateRequest request) { if (request == null) throw new NullPointerException("request"); }
  public void getNetworkSlicingConfiguration(Executor executor, OutcomeReceiver<android.telephony.data.NetworkSlicingConfig, NetworkSlicingException> callback) {
    throw new UnsupportedOperationException("getNetworkSlicingConfiguration: no telephony data on this device");
  }
  @a2w.Absent public boolean isPremiumCapabilityAvailableForPurchase(int capability) { return false; }
  public void purchasePremiumCapability(int capability, Executor executor, Consumer<Integer> callback) {
    executor.execute(() -> callback.accept(PURCHASE_PREMIUM_CAPABILITY_RESULT_FEATURE_NOT_SUPPORTED));
  }
  public void setPreferredOpportunisticDataSubscription(int subId, boolean needValidation, Executor executor, Consumer<Integer> callback) {
    if (executor != null && callback != null) executor.execute(() -> callback.accept(SET_OPPORTUNISTIC_SUB_INACTIVE_SUBSCRIPTION));
  }
  @a2w.Absent public int getPreferredOpportunisticDataSubscription() { return SubscriptionManager.DEFAULT_SUBSCRIPTION_ID; }
  public void updateAvailableNetworks(List<AvailableNetworkInfo> availableNetworks, Executor executor, Consumer<Integer> callback) {
    if (executor != null && callback != null) executor.execute(() -> callback.accept(UPDATE_AVAILABLE_NETWORKS_REMOTE_SERVICE_EXCEPTION));
  }

  // ---------------------------------------------------------------- data: off
  @a2w.Absent public int getDataState() { return DATA_DISCONNECTED; }
  @a2w.Absent public int getDataActivity() { return DATA_ACTIVITY_NONE; }
  @a2w.Absent public boolean isDataEnabled() { return false; }
  @a2w.Absent public boolean isDataRoamingEnabled() { return false; }
  @a2w.Absent public boolean isDataConnectionAllowed() { return false; }
  @a2w.Absent public boolean isDataEnabledForReason(int reason) { return false; }
  public void setDataEnabled(boolean enable) { throw noCarrierPrivilege("setDataEnabled"); }
  public void setDataEnabledForReason(int reason, boolean enabled) { throw noCarrierPrivilege("setDataEnabledForReason"); }

  // ---------------------------------------------------------------- calls: none
  @a2w.Absent public int getCallState() { return CALL_STATE_IDLE; }
  @a2w.Absent public int getCallStateForSubscription() { return CALL_STATE_IDLE; }
  public void sendDialerSpecialCode(String inputCode) { throw new SecurityException("sendDialerSpecialCode: caller is not the default dialer"); }
  public void setCallComposerStatus(int status) {
    if (status != CALL_COMPOSER_STATUS_OFF && status != CALL_COMPOSER_STATUS_ON && status != CALL_COMPOSER_STATUS_BUSINESS_ONLY) {
      throw new IllegalArgumentException("requested status is invalid");
    }
    throw noCarrierPrivilege("setCallComposerStatus");
  }
  @a2w.Absent public int getCallComposerStatus() { return CALL_COMPOSER_STATUS_OFF; }
  public void uploadCallComposerPicture(java.nio.file.Path pictureToUpload, String contentType, Executor executor,
      OutcomeReceiver<android.os.ParcelUuid, CallComposerException> callback) {
    executor.execute(() -> callback.onError(new CallComposerException(CallComposerException.ERROR_UNKNOWN, null)));
  }
  public void uploadCallComposerPicture(java.io.InputStream pictureToUpload, String contentType, Executor executor,
      OutcomeReceiver<android.os.ParcelUuid, CallComposerException> callback) {
    executor.execute(() -> callback.onError(new CallComposerException(CallComposerException.ERROR_UNKNOWN, null)));
  }
  /** no USSD without a radio: the request fails */
  public void sendUssdRequest(String ussdRequest, UssdResponseCallback callback, Handler handler) {
    Handler h = handler != null ? handler : new Handler(android.os.Looper.getMainLooper());
    h.post(() -> callback.onReceiveUssdResponseFailed(this, ussdRequest, USSD_RETURN_FAILURE));
  }
  @a2w.Absent public android.net.Uri getVoicemailRingtoneUri(PhoneAccountHandle accountHandle) { return null; }
  public void setVoicemailRingtoneUri(PhoneAccountHandle phoneAccountHandle, android.net.Uri uri) { throw noCarrierPrivilege("setVoicemailRingtoneUri"); }
  @a2w.Absent public boolean isVoicemailVibrationEnabled(PhoneAccountHandle accountHandle) { return false; }
  public void setVoicemailVibrationEnabled(PhoneAccountHandle phoneAccountHandle, boolean enabled) { throw noCarrierPrivilege("setVoicemailVibrationEnabled"); }

  // ---------------------------------------------------------------- emergency numbers: the defaults without a SIM
  private static final String[] EMERGENCY = {"112", "911", "000", "08", "110", "118", "119", "999"};
  public Map<Integer, List<android.telephony.emergency.EmergencyNumber>> getEmergencyNumberList() { return new HashMap<>(); }
  public Map<Integer, List<android.telephony.emergency.EmergencyNumber>> getEmergencyNumberList(int categories) { return new HashMap<>(); }
  public boolean isEmergencyNumber(String number) {
    if (number == null) throw new IllegalStateException("number is null");
    String n = PhoneNumberUtils.stripSeparators(number);
    for (String e : EMERGENCY) if (e.equals(n)) return true;
    return false;
  }

  // ---------------------------------------------------------------- listeners: nothing ever changes
  public void listen(PhoneStateListener listener, int events) {}
  public void listen(Object l, int events) {}
  public void registerTelephonyCallback(Executor executor, TelephonyCallback callback) {
    if (executor == null) throw new IllegalArgumentException("TelephonyCallback Executor must be non-null");
    if (callback == null) throw new IllegalArgumentException("TelephonyCallback must be non-null");
  }
  public void registerTelephonyCallback(int includeLocationData, Executor executor, TelephonyCallback callback) { registerTelephonyCallback(executor, callback); }
  public void unregisterTelephonyCallback(TelephonyCallback callback) {}

  // ---------------------------------------------------------------- nested types
  /** results of {@link #requestCellInfoUpdate} */
  public abstract static class CellInfoCallback {
    public static final int ERROR_TIMEOUT = 1, ERROR_MODEM_ERROR = 2;
    public CellInfoCallback() {}
    public abstract void onCellInfo(List<CellInfo> cellInfo);
    public void onError(int errorCode, Throwable detail) { onCellInfo(new ArrayList<>()); }
  }
  /** results of {@link #sendUssdRequest} */
  public abstract static class UssdResponseCallback {
    public UssdResponseCallback() {}
    public void onReceiveUssdResponse(TelephonyManager telephonyManager, String request, CharSequence response) {}
    public void onReceiveUssdResponseFailed(TelephonyManager telephonyManager, String request, int failureCode) {}
  }
  /** a failed call composer upload */
  public static class CallComposerException extends Exception {
    public static final int ERROR_UNKNOWN = 0, ERROR_REMOTE_END_CLOSED = 1, ERROR_FILE_TOO_LARGE = 2, ERROR_AUTHENTICATION_FAILED = 3,
        ERROR_INPUT_CLOSED = 4, ERROR_IO_EXCEPTION = 5, ERROR_NETWORK_UNAVAILABLE = 6;
    private final int mErrorCode;
    private final java.io.IOException mIOException;
    public CallComposerException(int errorCode, java.io.IOException ioException) {
      mErrorCode = errorCode;
      mIOException = ioException;
    }
    public int getErrorCode() { return mErrorCode; }
    public java.io.IOException getIOException() { return mIOException; }
  }
  /** a failed network slicing request */
  public static class NetworkSlicingException extends Exception {
    private final int mErrorCode;
    NetworkSlicingException(int errorCode) { mErrorCode = errorCode; }
    @Override public String toString() {
      switch (mErrorCode) {
        case 1: return "ERROR_TIMEOUT";
        case 2: return "ERROR_MODEM_ERROR";
        default: return "UNDEFINED";
      }
    }
  }
  public static class TimeoutException extends NetworkSlicingException { TimeoutException(int errorCode) { super(errorCode); } }
  public static class ModemErrorException extends NetworkSlicingException { ModemErrorException(int errorCode) { super(errorCode); } }

  // ---- (from AOSP telephony/java/android/telephony/TelephonyManager.java, Apache License 2.0) hidden helpers and
  // constants the telephony data classes use
  /** Broadcast intent action's call state extras: idle, ringing, off the hook (PhoneConstants.State's names) */
  public static final String EXTRA_STATE_IDLE = "IDLE";
  public static final String EXTRA_STATE_RINGING = "RINGING";
  public static final String EXTRA_STATE_OFFHOOK = "OFFHOOK";
  /** @hide */
  public static final int NETWORK_TYPE_LTE_CA = 19;
  /** @hide */
  public static final long NETWORK_TYPE_BITMASK_IDEN = 1L << (NETWORK_TYPE_IDEN - 1);
  /** @hide the phone type of the device's current phone (getPhoneType) */
  public int getCurrentPhoneType() { return getPhoneType(); }
  /** @hide */
  public static final int INVALID_PORT_INDEX = -1;
  /** @hide */
  public static final int CARRIER_PRIVILEGE_STATUS_HAS_ACCESS = 1;
  /** @hide */
  public static final int CARRIER_PRIVILEGE_STATUS_NO_ACCESS = 0;
  /** @hide */
  public static final int CARRIER_PRIVILEGE_STATUS_RULES_NOT_LOADED = -1;
  /** @hide */
  public static final int CARRIER_PRIVILEGE_STATUS_ERROR_LOADING_RULES = -2;
  /** @hide */
  public static final int MOBILE_DATA_POLICY_DATA_ON_NON_DEFAULT_DURING_VOICE_CALL = 1;
  /** @hide */
  public static final int MOBILE_DATA_POLICY_MMS_ALWAYS_ALLOWED = 2;
  /** @hide */
  public static final int MOBILE_DATA_POLICY_AUTO_DATA_SWITCH = 3;
  private static final int[] NETWORK_TYPES = {
      NETWORK_TYPE_GPRS, NETWORK_TYPE_EDGE, NETWORK_TYPE_UMTS, NETWORK_TYPE_CDMA, NETWORK_TYPE_EVDO_0, NETWORK_TYPE_EVDO_A,
      NETWORK_TYPE_1xRTT, NETWORK_TYPE_HSDPA, NETWORK_TYPE_HSUPA, NETWORK_TYPE_HSPA, NETWORK_TYPE_IDEN, NETWORK_TYPE_EVDO_B,
      NETWORK_TYPE_LTE, NETWORK_TYPE_EHRPD, NETWORK_TYPE_HSPAP, NETWORK_TYPE_GSM, NETWORK_TYPE_TD_SCDMA, NETWORK_TYPE_IWLAN,
      NETWORK_TYPE_LTE_CA, NETWORK_TYPE_NR
  };
  private static TelephonyManager sDefault;
  /** @hide the process's default instance (the default subscription) */
  public static synchronized TelephonyManager getDefault() {
    if (sDefault == null) sDefault = new TelephonyManager();
    return sDefault;
  }

  public static String getNetworkTypeName(int type) {
      switch (type) {
      case NETWORK_TYPE_GPRS:
          return "GPRS";
      case NETWORK_TYPE_EDGE:
          return "EDGE";
      case NETWORK_TYPE_UMTS:
          return "UMTS";
      case NETWORK_TYPE_HSDPA:
          return "HSDPA";
      case NETWORK_TYPE_HSUPA:
          return "HSUPA";
      case NETWORK_TYPE_HSPA:
          return "HSPA";
      case NETWORK_TYPE_CDMA:
          return "CDMA";
      case NETWORK_TYPE_EVDO_0:
          return "CDMA - EvDo rev. 0";
      case NETWORK_TYPE_EVDO_A:
          return "CDMA - EvDo rev. A";
      case NETWORK_TYPE_EVDO_B:
          return "CDMA - EvDo rev. B";
      case NETWORK_TYPE_1xRTT:
          return "CDMA - 1xRTT";
      case NETWORK_TYPE_LTE:
          return "LTE";
      case NETWORK_TYPE_EHRPD:
          return "CDMA - eHRPD";
      case NETWORK_TYPE_IDEN:
          return "iDEN";
      case NETWORK_TYPE_HSPAP:
          return "HSPA+";
      case NETWORK_TYPE_GSM:
          return "GSM";
      case NETWORK_TYPE_TD_SCDMA:
          return "TD_SCDMA";
      case NETWORK_TYPE_IWLAN:
          return "IWLAN";
      case NETWORK_TYPE_LTE_CA:
          return "LTE_CA";
      case NETWORK_TYPE_NR:
          return "NR";
      case NETWORK_TYPE_UNKNOWN:
          return "UNKNOWN";
      default:
          return "UNKNOWN(" + type + ")";
      }
  }

  public static String convertNetworkTypeBitmaskToString(
      long networkTypeBitmask) {
      String networkTypeName = IntStream.rangeClosed(NETWORK_TYPE_GPRS, NETWORK_TYPE_NR)
          .filter(x -> {
              return (networkTypeBitmask & getBitMaskForNetworkType(x))
                      == getBitMaskForNetworkType(x);
          })
          .mapToObj(x -> getNetworkTypeName(x))
          .collect(Collectors.joining("|"));
      return TextUtils.isEmpty(networkTypeName) ? "UNKNOWN" : networkTypeName;
  }

  public static boolean isNetworkTypeValid(int networkType) {
      return networkType >= TelephonyManager.NETWORK_TYPE_UNKNOWN &&
          networkType <= TelephonyManager.NETWORK_TYPE_NR;
  }

  public static int[] getAllNetworkTypes() {
      return NETWORK_TYPES.clone();
  }

  public static long getBitMaskForNetworkType(int networkType) {
      switch(networkType) {
      case NETWORK_TYPE_GSM:
          return NETWORK_TYPE_BITMASK_GSM;
      case NETWORK_TYPE_GPRS:
          return NETWORK_TYPE_BITMASK_GPRS;
      case NETWORK_TYPE_EDGE:
          return NETWORK_TYPE_BITMASK_EDGE;
      case NETWORK_TYPE_CDMA:
          return NETWORK_TYPE_BITMASK_CDMA;
      case NETWORK_TYPE_1xRTT:
          return NETWORK_TYPE_BITMASK_1xRTT;
      case NETWORK_TYPE_EVDO_0:
          return NETWORK_TYPE_BITMASK_EVDO_0;
      case NETWORK_TYPE_EVDO_A:
          return NETWORK_TYPE_BITMASK_EVDO_A;
      case NETWORK_TYPE_EVDO_B:
          return NETWORK_TYPE_BITMASK_EVDO_B;
      case NETWORK_TYPE_EHRPD:
          return NETWORK_TYPE_BITMASK_EHRPD;
      case NETWORK_TYPE_HSUPA:
          return NETWORK_TYPE_BITMASK_HSUPA;
      case NETWORK_TYPE_HSDPA:
          return NETWORK_TYPE_BITMASK_HSDPA;
      case NETWORK_TYPE_HSPA:
          return NETWORK_TYPE_BITMASK_HSPA;
      case NETWORK_TYPE_HSPAP:
          return NETWORK_TYPE_BITMASK_HSPAP;
      case NETWORK_TYPE_UMTS:
          return NETWORK_TYPE_BITMASK_UMTS;
      case NETWORK_TYPE_TD_SCDMA:
          return NETWORK_TYPE_BITMASK_TD_SCDMA;
      case NETWORK_TYPE_LTE:
      case NETWORK_TYPE_LTE_CA:
          return NETWORK_TYPE_BITMASK_LTE;
      case NETWORK_TYPE_NR:
          return NETWORK_TYPE_BITMASK_NR;
      case NETWORK_TYPE_IWLAN:
          return NETWORK_TYPE_BITMASK_IWLAN;
      case NETWORK_TYPE_IDEN:
          return NETWORK_TYPE_BITMASK_IDEN;
      default:
          return NETWORK_TYPE_BITMASK_UNKNOWN;
      }
  }

  /** @hide the context's TelephonyManager */
  public static TelephonyManager from(android.content.Context context) {
    return (TelephonyManager) context.getSystemService(android.content.Context.TELEPHONY_SERVICE);
  }
  /** @hide a subscription's voice mail number: there is no SIM */
  public String getVoiceMailNumber(int subId) { return null; }
  /** @hide a subscription's phone number: there is no SIM */
  public String getLine1Number(int subId) { return null; }
}
