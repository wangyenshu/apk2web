package com.a2w.jnitest;

import android.net.Uri;
import android.os.Bundle;
import android.os.Parcel;
import android.os.Parcelable;
import android.telephony.NeighboringCellInfo;
import android.telephony.NetworkScanRequest;
import android.telephony.PhoneStateListener;
import android.telephony.RadioAccessSpecifier;
import android.telephony.ServiceState;
import android.telephony.SubscriptionPlan;
import android.telephony.TelephonyManager;
import android.telephony.VisualVoicemailSmsFilterSettings;
import android.telephony.AccessNetworkConstants;
import android.telephony.cdma.CdmaCellLocation;
import android.telephony.data.ApnSetting;
import android.telephony.gsm.GsmCellLocation;
import android.telephony.mbms.DownloadRequest;
import android.util.Log;
import java.time.Period;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Arrays;

/** The telephony data classes (AOSP's): parcel round trips, copies, builders and bundles. */
final class TelephonyDataChecks {
  private TelephonyDataChecks() {}
  static final String TITLE = "telephony data classes: service state, scans, APNs, plans, cell locations, MBMS requests";

  static <T extends Parcelable> T copy(T p, Parcelable.Creator<T> c) {
    Parcel parcel = Parcel.obtain();
    p.writeToParcel(parcel, 0);
    parcel.setDataPosition(0);
    T t = c.createFromParcel(parcel);
    parcel.recycle();
    return t;
  }

  static void run(MainActivity t) {
    StringBuilder b = new StringBuilder();
    try {
      // ---- service state: set, copied, parcelled
      ServiceState ss = new ServiceState();
      ss.setState(ServiceState.STATE_OUT_OF_SERVICE);
      ss.setOperatorName("Long Name", "Short", "00101");
      ss.setRoaming(true);
      ServiceState copy = new ServiceState(ss), parcelled = copy(ss, ServiceState.CREATOR);
      boolean service = copy.equals(ss) && parcelled.equals(ss) && parcelled.getState() == ServiceState.STATE_OUT_OF_SERVICE
          && "00101".equals(parcelled.getOperatorNumeric()) && parcelled.getRoaming() && ss.toString().contains("Long Name");
      b.append(service ? " service" : " service?" + parcelled);

      // ---- network scans
      RadioAccessSpecifier ras = new RadioAccessSpecifier(AccessNetworkConstants.AccessNetworkType.EUTRAN, new int[] {3, 7}, new int[] {1300});
      NetworkScanRequest req = new NetworkScanRequest(NetworkScanRequest.SCAN_TYPE_ONE_SHOT, new RadioAccessSpecifier[] {ras}, 5, 60, true, 3,
          new ArrayList<>(Arrays.asList("310260")));
      NetworkScanRequest req2 = copy(req, NetworkScanRequest.CREATOR);
      boolean scans = copy(ras, RadioAccessSpecifier.CREATOR).equals(ras) && req2.equals(req) && req2.getSpecifiers()[0].getBands()[1] == 7
          && req2.getPlmns().contains("310260") && req2.getMaxSearchTime() == 60;
      b.append(scans ? " scans" : " scans?" + req2.getSpecifiers()[0]);

      // ---- an APN
      ApnSetting apn = new ApnSetting.Builder().setEntryName("Test APN").setApnName("internet.test").setApnTypeBitmask(ApnSetting.TYPE_DEFAULT | ApnSetting.TYPE_SUPL)
          .setProtocol(ApnSetting.PROTOCOL_IPV4V6).setCarrierEnabled(true).build();
      ApnSetting apn2 = copy(apn, ApnSetting.CREATOR);
      boolean apns = apn != null && apn2.equals(apn) && "internet.test".equals(apn2.getApnName()) && apn2.getApnTypeBitmask() == (ApnSetting.TYPE_DEFAULT | ApnSetting.TYPE_SUPL)
          && apn2.getProtocol() == ApnSetting.PROTOCOL_IPV4V6;
      b.append(apns ? " apn" : " apn?" + apn2);

      // ---- a subscription plan (a monthly cycle)
      SubscriptionPlan plan = SubscriptionPlan.Builder.createRecurring(ZonedDateTime.parse("2024-01-15T00:00:00Z[UTC]"), Period.ofMonths(1))
          .setTitle("Plan").setDataLimit(2_000_000_000L, SubscriptionPlan.LIMIT_BEHAVIOR_THROTTLED).setDataUsage(500_000_000L, 1000L).build();
      SubscriptionPlan plan2 = copy(plan, SubscriptionPlan.CREATOR);
      boolean plans = plan2.equals(plan) && plan2.getDataLimitBytes() == 2_000_000_000L && "Plan".contentEquals(plan2.getTitle())
          && plan2.cycleIterator().hasNext();
      b.append(plans ? " plan" : " plan?" + plan2);

      // ---- visual voicemail filter settings, neighboring cells, cell locations
      VisualVoicemailSmsFilterSettings vvm = new VisualVoicemailSmsFilterSettings.Builder().setClientPrefix("//VVM").setDestinationPort(5499)
          .setOriginatingNumbers(Arrays.asList("+15551234")).build();
      VisualVoicemailSmsFilterSettings vvm2 = copy(vvm, VisualVoicemailSmsFilterSettings.CREATOR);
      NeighboringCellInfo n = new NeighboringCellInfo(-80, "0001abcd", TelephonyManager.NETWORK_TYPE_GPRS);
      NeighboringCellInfo n2 = copy(n, NeighboringCellInfo.CREATOR);
      GsmCellLocation gsm = new GsmCellLocation();
      gsm.setLacAndCid(17, 4242);
      Bundle bundle = new Bundle();
      gsm.fillInNotifierBundle(bundle);
      CdmaCellLocation cdma = new CdmaCellLocation();
      cdma.setCellLocationData(1, 2, 3, 4, 5);
      Bundle cb = new Bundle();
      cdma.fillInNotifierBundle(cb);
      boolean small = "//VVM".equals(vvm2.clientPrefix) && vvm2.destinationPort == 5499 && vvm2.originatingNumbers.contains("+15551234")
          && n2.getRssi() == -80 && n2.getLac() == 1 && n2.getCid() == 0xabcd
          && new GsmCellLocation(bundle).equals(gsm) && new GsmCellLocation(bundle).getCid() == 4242
          && new CdmaCellLocation(cb).equals(cdma) && new CdmaCellLocation(cb).getSystemId() == 4;
      b.append(small ? " small" : " small?" + vvm2 + n2 + new GsmCellLocation(bundle));

      // ---- an MBMS download request
      DownloadRequest dl = new DownloadRequest.Builder(Uri.parse("http://example.com/file"), Uri.parse("file:///sdcard/Download")).setSubscriptionId(1).build();
      DownloadRequest dl2 = copy(dl, DownloadRequest.CREATOR);
      boolean imsMbms = dl2.equals(dl) && "http://example.com/file".equals(dl2.getSourceUri().toString()) && dl2.getSubscriptionId() == 1;
      b.append(imsMbms ? " mbms" : " mbms?" + dl2);

      // ---- the rest: listener executors, the call state extras
      String nullExecutor = null;
      try { new PhoneStateListener(null); } catch (IllegalArgumentException e) { nullExecutor = e.getMessage(); }
      new PhoneStateListener(t.getMainExecutor());
      boolean rest = "PhoneStateListener Executor must be non-null".equals(nullExecutor) && "IDLE".equals(TelephonyManager.EXTRA_STATE_IDLE)
          && "RINGING".equals(TelephonyManager.EXTRA_STATE_RINGING) && "OFFHOOK".equals(TelephonyManager.EXTRA_STATE_OFFHOOK);
      b.append(rest ? " rest" : " rest?" + nullExecutor);
      t.check(TITLE, service && scans && apns && plans && small && imsMbms && rest, b.toString());
    } catch (Throwable e) {
      Log.e("JNITEST", "telephony data", e);
      t.check(TITLE, false, b + " " + e);
    }
  }
}
