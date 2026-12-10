// From the Android SDK's declaration (tools/genapi.sh), moved here to implement it.
package android.telephony;

public class PhoneStateListener {
  public static final int LISTEN_ACTIVE_DATA_SUBSCRIPTION_ID_CHANGE = 4194304;
  public static final int LISTEN_BARRING_INFO = -2147483648;
  public static final int LISTEN_CALL_DISCONNECT_CAUSES = 33554432;
  public static final int LISTEN_CALL_FORWARDING_INDICATOR = 8;
  public static final int LISTEN_CALL_STATE = 32;
  public static final int LISTEN_CELL_INFO = 1024;
  public static final int LISTEN_CELL_LOCATION = 16;
  public static final int LISTEN_DATA_ACTIVITY = 128;
  public static final int LISTEN_DATA_CONNECTION_STATE = 64;
  public static final int LISTEN_DISPLAY_INFO_CHANGED = 1048576;
  public static final int LISTEN_EMERGENCY_NUMBER_LIST = 16777216;
  public static final int LISTEN_IMS_CALL_DISCONNECT_CAUSES = 134217728;
  public static final int LISTEN_MESSAGE_WAITING_INDICATOR = 4;
  public static final int LISTEN_NONE = 0;
  public static final int LISTEN_PRECISE_DATA_CONNECTION_STATE = 4096;
  public static final int LISTEN_REGISTRATION_FAILURE = 1073741824;
  public static final int LISTEN_SERVICE_STATE = 1;
  public static final int LISTEN_SIGNAL_STRENGTH = 2;
  public static final int LISTEN_SIGNAL_STRENGTHS = 256;
  public static final int LISTEN_USER_MOBILE_DATA_STATE = 524288;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public PhoneStateListener(a2w.Hidden hidden) { }
  public PhoneStateListener() { this((a2w.Hidden) null); }
  /** @hide the executor the callbacks run on (the main thread's, by default) */
  protected java.util.concurrent.Executor mExecutor;
  /** a listener whose callbacks run on the executor (AOSP: it must not be null) */
  public PhoneStateListener(java.util.concurrent.Executor executor) {
    this((a2w.Hidden) null);
    if (executor == null) throw new IllegalArgumentException("PhoneStateListener Executor must be non-null");
    mExecutor = executor;
  }
  public void onActiveDataSubscriptionIdChanged(int subId) { }
  public void onBarringInfoChanged(android.telephony.BarringInfo barringInfo) { }
  public void onCallDisconnectCauseChanged(int disconnectCause, int preciseDisconnectCause) { }
  public void onCallForwardingIndicatorChanged(boolean cfi) { }
  public void onCallStateChanged(int state, java.lang.String phoneNumber) { }
  public void onCellInfoChanged(java.util.List<android.telephony.CellInfo> cellInfo) { }
  public void onCellLocationChanged(android.telephony.CellLocation location) { }
  public void onDataActivity(int direction) { }
  public void onDataConnectionStateChanged(int state) { }
  public void onDataConnectionStateChanged(int state, int networkType) { }
  public void onDisplayInfoChanged(android.telephony.TelephonyDisplayInfo telephonyDisplayInfo) { }
  public void onEmergencyNumberListChanged(java.util.Map<java.lang.Integer, java.util.List<android.telephony.emergency.EmergencyNumber>> emergencyNumberList) { }
  public void onImsCallDisconnectCauseChanged(android.telephony.ims.ImsReasonInfo imsReasonInfo) { }
  public void onMessageWaitingIndicatorChanged(boolean mwi) { }
  public void onPreciseDataConnectionStateChanged(android.telephony.PreciseDataConnectionState dataConnectionState) { }
  public void onRegistrationFailed(android.telephony.CellIdentity cellIdentity, java.lang.String chosenPlmn, int domain, int causeCode, int additionalCauseCode) { }
  public void onServiceStateChanged(android.telephony.ServiceState serviceState) { }
  public void onSignalStrengthChanged(int asu) { }
  public void onSignalStrengthsChanged(android.telephony.SignalStrength signalStrength) { }
  public void onUserMobileDataStateChanged(boolean enabled) { }
}
