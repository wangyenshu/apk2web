package com.a2w.jnitest;

import android.content.Context;
import android.net.MacAddress;
import android.net.wifi.ScanResult;
import android.net.wifi.SupplicantState;
import android.net.wifi.WifiAvailableChannel;
import android.net.wifi.WifiConfiguration;
import android.net.wifi.WifiEnterpriseConfig;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.net.wifi.WifiNetworkSpecifier;
import android.net.wifi.WifiNetworkSuggestion;
import android.net.wifi.WifiSsid;
import android.net.wifi.WpsInfo;
import android.net.wifi.hotspot2.PasspointConfiguration;
import android.net.wifi.hotspot2.pps.Credential;
import android.net.wifi.hotspot2.pps.HomeSp;
import android.net.wifi.p2p.WifiP2pConfig;
import android.os.Parcel;
import android.os.Parcelable;
import android.os.PatternMatcher;
import java.nio.charset.StandardCharsets;

/** The Wi-Fi module's data classes: suggestions, specifiers, SSIDs, scan results, enterprise and Passpoint configurations, P2P. */
final class WifiDataChecks {
  private WifiDataChecks() {}

  static <T extends Parcelable> T roundTrip(T in, Parcelable.Creator<T> creator) {
    Parcel p = Parcel.obtain();
    try {
      in.writeToParcel(p, 0);
      p.setDataPosition(0);
      return creator.createFromParcel(p);
    } finally {
      p.recycle();
    }
  }

  static void run(MainActivity t) {
    StringBuilder b = new StringBuilder();
    try {
      WifiNetworkSuggestion s = new WifiNetworkSuggestion.Builder().setSsid("Home").setWpa2Passphrase("password123").setIsMetered(true)
          .setPriority(3).build();
      WifiNetworkSuggestion s2 = roundTrip(s, WifiNetworkSuggestion.CREATOR);
      boolean suggestion = "Home".equals(s.getSsid()) && "password123".equals(s.getPassphrase()) && s.isMetered() && s.getPriority() == 3
          && s.equals(s2) && s2.getWifiSsid().equals(WifiSsid.fromBytes("Home".getBytes(StandardCharsets.UTF_8)));
      boolean badSuggestion = false;
      try { new WifiNetworkSuggestion.Builder().setSsid("x").setWpa2Passphrase("p\u00e4ssword"); } catch (IllegalArgumentException e) { badSuggestion = true; }
      b.append("suggestion:").append(suggestion).append(badSuggestion).append(' ');

      WifiNetworkSpecifier spec = new WifiNetworkSpecifier.Builder().setSsidPattern(new PatternMatcher("test", PatternMatcher.PATTERN_PREFIX))
          .setWpa2Passphrase("passphrase").build();
      boolean noSsid = false;
      try { new WifiNetworkSpecifier.Builder().setWpa2Passphrase("passphrase").build(); } catch (IllegalStateException e) { noSsid = true; }
      boolean specifier = spec.equals(roundTrip(spec, WifiNetworkSpecifier.CREATOR)) && noSsid;
      b.append("specifier:").append(specifier).append(' ');

      WifiSsid ssid = WifiSsid.fromBytes("abc".getBytes(StandardCharsets.UTF_8));
      ScanResult sr = new ScanResult();
      sr.SSID = "net"; sr.BSSID = "00:11:22:33:44:55"; sr.frequency = 5180; sr.level = -60;
      ScanResult copy = new ScanResult(sr);
      ScanResult.InformationElement ie = new ScanResult.InformationElement(221, 0, new byte[] {1, 2});
      boolean scan = "\"abc\"".equals(ssid.toString()) && ScanResult.convertFrequencyMhzToChannelIfSupported(2412) == 1
          && ScanResult.convertChannelToFrequencyMhzIfSupported(36, ScanResult.WIFI_BAND_5_GHZ) == 5180 && "net".equals(copy.SSID) && copy.frequency == 5180
          && ie.getId() == 221 && ie.getBytes().get(1) == 2;
      b.append("scan:").append(scan).append(' ');

      WifiEnterpriseConfig ent = new WifiEnterpriseConfig();
      ent.setEapMethod(WifiEnterpriseConfig.Eap.PEAP);
      ent.setPhase2Method(WifiEnterpriseConfig.Phase2.MSCHAPV2);
      ent.setIdentity("alice");
      ent.setPassword("secret");
      ent.setDomainSuffixMatch("example.com");
      WifiEnterpriseConfig ent2 = roundTrip(ent, WifiEnterpriseConfig.CREATOR);
      boolean enterprise = ent2.getEapMethod() == WifiEnterpriseConfig.Eap.PEAP && ent2.getPhase2Method() == WifiEnterpriseConfig.Phase2.MSCHAPV2
          && "alice".equals(ent2.getIdentity()) && "example.com".equals(ent2.getDomainSuffixMatch());
      b.append("enterprise:").append(enterprise).append(' ');

      PasspointConfiguration pc = new PasspointConfiguration();
      HomeSp home = new HomeSp();
      home.setFqdn("example.com");
      home.setFriendlyName("Example");
      pc.setHomeSp(home);
      Credential cred = new Credential();
      cred.setRealm("example.com");
      Credential.UserCredential user = new Credential.UserCredential();
      user.setUsername("bob");
      user.setPassword("cGFzcw==");
      user.setEapType(21);
      user.setNonEapInnerMethod("MS-CHAP-V2");
      cred.setUserCredential(user);
      pc.setCredential(cred);
      PasspointConfiguration pc2 = roundTrip(pc, PasspointConfiguration.CREATOR);
      boolean passpoint = pc.equals(pc2) && "Example".equals(pc2.getHomeSp().getFriendlyName()) && "bob".equals(pc2.getCredential().getUserCredential().getUsername())
          && new PasspointConfiguration(pc).equals(pc);
      b.append("passpoint:").append(passpoint).append(' ');

      WifiP2pConfig p2p = new WifiP2pConfig.Builder().setNetworkName("DIRECT-ab-test").setPassphrase("12345678")
          .setDeviceAddress(MacAddress.fromString("02:00:00:00:00:01")).build();
      boolean badP2p = false;
      try { new WifiP2pConfig.Builder().setNetworkName("wrong").setPassphrase("12345678").build(); } catch (IllegalArgumentException e) { badP2p = true; }
      WpsInfo wps = new WpsInfo();
      wps.setup = WpsInfo.PBC;
      wps.BSSID = "00:11:22:33:44:55";
      WpsInfo wps2 = roundTrip(wps, WpsInfo.CREATOR);
      WifiAvailableChannel ch = new WifiAvailableChannel(2437, WifiAvailableChannel.OP_MODE_STA);
      boolean misc = "DIRECT-ab-test".equals(p2p.getNetworkName()) && "12345678".equals(p2p.getPassphrase()) && badP2p
          && wps2.setup == WpsInfo.PBC && "00:11:22:33:44:55".equals(wps2.BSSID) && ch.equals(roundTrip(ch, WifiAvailableChannel.CREATOR));
      b.append("misc:").append(misc).append(' ');

      WifiConfiguration wc = new WifiConfiguration();
      wc.SSID = "\"legacy\"";
      wc.preSharedKey = "\"password123\"";
      wc.allowedKeyManagement.set(WifiConfiguration.KeyMgmt.WPA_PSK);
      boolean legacy = wc.allowedKeyManagement.get(WifiConfiguration.KeyMgmt.WPA_PSK) && wc.toString().contains("legacy") && wc.getHttpProxy() != null && wc.getHttpProxy().getHost() == null
          && wc.getMacRandomizationSetting() == WifiConfiguration.RANDOMIZATION_AUTO;
      b.append("legacy:").append(legacy).append(' ');

      WifiManager wm = (WifiManager) t.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
      WifiInfo info = wm.getConnectionInfo();
      boolean connection = info != null && (info.getSupplicantState() == SupplicantState.COMPLETED || info.getSupplicantState() == SupplicantState.DISCONNECTED)
          && "<unknown ssid>".equals(info.getSSID())
          && t.getSystemService(Context.WIFI_AWARE_SERVICE) == null && t.getSystemService(Context.WIFI_RTT_RANGING_SERVICE) == null;
      WifiInfo built = new WifiInfo.Builder().setSsid("lab".getBytes(StandardCharsets.UTF_8)).setBssid("00:11:22:33:44:66").setRssi(-50).setNetworkId(7).build();
      connection &= "\"lab\"".equals(built.getSSID()) && "00:11:22:33:44:66".equals(built.getBSSID()) && built.getRssi() == -50 && built.getNetworkId() == 7;
      b.append("connection:").append(connection).append(' ').append(info);
      t.check("Wi-Fi data classes", suggestion && badSuggestion && specifier && scan && enterprise && passpoint && misc && legacy && connection, b.toString());
    } catch (Throwable e) {
      android.util.Log.e("JNITEST", "wifi", e);
      t.check("Wi-Fi data classes", false, b + " " + e);
    }
  }
}
