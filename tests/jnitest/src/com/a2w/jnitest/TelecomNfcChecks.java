package com.a2w.jnitest;

import android.content.ComponentName;
import android.net.Uri;
import android.nfc.Tag;
import android.nfc.cardemulation.PollingFrame;
import android.os.Bundle;
import android.os.Parcel;
import android.os.Parcelable;
import android.telecom.CallAudioState;
import android.telecom.DisconnectCause;
import android.telecom.GatewayInfo;
import android.telecom.PhoneAccount;
import android.telecom.PhoneAccountHandle;
import android.telecom.VideoProfile;
import android.util.Log;
import java.util.Arrays;

/** Telecom's data classes and NFC's Tag and PollingFrame: values, equality and parcels. */
final class TelecomNfcChecks {
  static final String TITLE = "Telecom and NFC data classes: call audio states, disconnect causes, phone accounts, tags, polling frames";

  static <T extends Parcelable> T roundTrip(T value, Parcelable.Creator<T> creator) {
    Parcel p = Parcel.obtain();
    try {
      value.writeToParcel(p, 0);
      p.setDataPosition(0);
      return creator.createFromParcel(p);
    } finally {
      p.recycle();
    }
  }

  static void run(MainActivity t) {
    StringBuilder b = new StringBuilder();
    try {
      CallAudioState as = new CallAudioState(true, CallAudioState.ROUTE_SPEAKER,
          CallAudioState.ROUTE_SPEAKER | CallAudioState.ROUTE_EARPIECE);
      CallAudioState as2 = roundTrip(as, CallAudioState.CREATOR);
      boolean audio = as.equals(as2) && as2.isMuted() && as2.getRoute() == CallAudioState.ROUTE_SPEAKER
          && as.toString().contains("route: SPEAKER") && as.toString().contains("EARPIECE, SPEAKER")
          && CallAudioState.audioRouteToString(CallAudioState.ROUTE_WIRED_OR_EARPIECE).equals("EARPIECE, WIRED_HEADSET");
      b.append(audio ? " audio" : " audio?" + as + "|" + CallAudioState.audioRouteToString(CallAudioState.ROUTE_WIRED_OR_EARPIECE));

      DisconnectCause dc = new DisconnectCause(DisconnectCause.LOCAL, "Ended", "You hung up", "user");
      DisconnectCause dc2 = roundTrip(dc, DisconnectCause.CREATOR);
      boolean cause = dc.equals(dc2) && dc2.getCode() == DisconnectCause.LOCAL && "Ended".equals(String.valueOf(dc2.getLabel()))
          && "user".equals(dc2.getReason()) && dc.toString().contains("Code: (LOCAL)")
          && !dc.equals(new DisconnectCause(DisconnectCause.REMOTE));
      b.append(cause ? " cause" : " cause?" + dc);

      PhoneAccountHandle h = new PhoneAccountHandle(new ComponentName("com.a2w.jnitest", "com.a2w.jnitest.Conn"), "acct1");
      PhoneAccountHandle h2 = roundTrip(h, PhoneAccountHandle.CREATOR);
      PhoneAccount pa = PhoneAccount.builder(h, "Line 1").setCapabilities(PhoneAccount.CAPABILITY_CALL_PROVIDER)
          .addSupportedUriScheme(PhoneAccount.SCHEME_TEL).setShortDescription("first").build();
      PhoneAccount pa2 = roundTrip(pa, PhoneAccount.CREATOR);
      boolean account = h.equals(h2) && h.hashCode() == h2.hashCode() && "acct1".equals(h2.getId())
          && pa.equals(pa2) && pa2.hasCapabilities(PhoneAccount.CAPABILITY_CALL_PROVIDER)
          && pa2.supportsUriScheme(PhoneAccount.SCHEME_TEL) && !pa2.supportsUriScheme(PhoneAccount.SCHEME_SIP)
          && "Line 1".equals(String.valueOf(pa2.getLabel())) && h.toString().contains("***");
      b.append(account ? " account" : " account?" + h + "|" + pa);

      GatewayInfo gi = new GatewayInfo("com.example", Uri.parse("tel:5551234"), Uri.parse("tel:5550000"));
      GatewayInfo gi2 = roundTrip(gi, GatewayInfo.CREATOR);
      boolean video = VideoProfile.isVideo(VideoProfile.STATE_BIDIRECTIONAL) && !VideoProfile.isVideo(VideoProfile.STATE_AUDIO_ONLY)
          && VideoProfile.isBidirectional(VideoProfile.STATE_BIDIRECTIONAL)
          && VideoProfile.videoStateToString(VideoProfile.STATE_TX_ENABLED).contains("Tx")
          && "com.example".equals(gi2.getGatewayProviderPackageName()) && "tel:5550000".equals(String.valueOf(gi2.getOriginalAddress()));
      b.append(video ? " video" : " video?" + VideoProfile.videoStateToString(VideoProfile.STATE_TX_ENABLED));

      Parcel p = Parcel.obtain();
      byte[] id = {0x04, 0x11, 0x22, 0x33};
      p.writeInt(id.length);
      p.writeByteArray(id);
      p.writeInt(2);
      p.writeIntArray(new int[] {1, 6});   // NfcA, Ndef
      p.writeTypedArray(new Bundle[] {new Bundle(), new Bundle()}, 0);
      p.writeInt(7);
      p.writeLong(0);
      p.writeInt(1);   // a mock tag (no NFC service)
      p.setDataPosition(0);
      Tag tag = Tag.CREATOR.createFromParcel(p);
      p.recycle();
      Tag tag2 = roundTrip(tag, Tag.CREATOR);
      boolean tags = Arrays.equals(tag2.getId(), id)
          && Arrays.equals(tag2.getTechList(), new String[] {"android.nfc.tech.NfcA", "android.nfc.tech.Ndef"})
          && tag.toString().equals("TAG: Tech [android.nfc.tech.NfcA, android.nfc.tech.Ndef]");
      b.append(tags ? " tag" : " tag?" + tag + "|" + Arrays.toString(tag2.getTechList()));

      Bundle fb = new Bundle();
      fb.putInt("android.nfc.cardemulation.TYPE", PollingFrame.POLLING_LOOP_TYPE_A);
      fb.putByteArray("android.nfc.cardemulation.DATA", new byte[] {0x26});
      fb.putInt("android.nfc.cardemulation.GAIN", 12);
      fb.putLong("android.nfc.cardemulation.TIMESTAMP", 123456L);
      Parcel fp = Parcel.obtain();
      fp.writeBundle(fb);
      fp.setDataPosition(0);
      PollingFrame frame = PollingFrame.CREATOR.createFromParcel(fp);
      fp.recycle();
      PollingFrame frame2 = roundTrip(frame, PollingFrame.CREATOR);
      boolean frames = frame2.getType() == PollingFrame.POLLING_LOOP_TYPE_A && Arrays.equals(frame2.getData(), new byte[] {0x26})
          && frame2.getVendorSpecificGain() == 12 && frame2.getTimestamp() == 123456L && !frame2.getTriggeredAutoTransact()
          && frame.toString().contains("data: [26]");
      b.append(frames ? " frame" : " frame?" + frame);
      t.check(TITLE, audio && cause && account && video && tags && frames, b.toString());
    } catch (Throwable e) {
      Log.e("JNITEST", "telecom", e);
      t.check(TITLE, false, b + " " + e);
    }
  }
}
