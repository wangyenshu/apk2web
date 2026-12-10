package com.a2w.jnitest;

import android.app.Instrumentation;
import android.app.UiAutomation;
import android.content.Intent;
import android.net.ConnectivityDiagnosticsManager;
import android.net.ConnectivityManager;
import android.net.EthernetNetworkSpecifier;
import android.net.IpSecAlgorithm;
import android.net.IpSecManager;
import android.net.IpSecTransform;
import android.net.IpSecTransformState;
import android.net.NetworkRequest;
import android.net.SocketKeepalive;
import android.net.StaticIpConfiguration;
import android.net.VpnManager;
import android.net.VpnService;
import android.os.OutcomeReceiver;
import android.os.Parcel;
import android.view.accessibility.AccessibilityNodeInfo;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.util.Arrays;
import java.util.List;

/** IPsec (algorithms, SPIs, encapsulation sockets, transforms), NAT-T keepalives, static IP configurations, VPN consent and VpnService. */
final class VpnChecks {
  private VpnChecks() {}

  static final String TITLE = "IPsec and VPN: IpSecAlgorithm, SPIs, UDP encapsulation, transport transforms, keepalives, StaticIpConfiguration, VpnService consent and establish, VpnManager";

  static void run(final MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean ok = true;
      try { ok &= ipsec(t, b); } catch (Throwable e) { android.util.Log.e("JNITEST", "vpn", e); b.append(" ipsec=").append(e); ok = false; }
      try { ok &= odds(t, b); } catch (Throwable e) { android.util.Log.e("JNITEST", "vpn", e); b.append(" odds=").append(e); ok = false; }
      try { ok &= vpn(t, b); } catch (Throwable e) { android.util.Log.e("JNITEST", "vpn", e); b.append(" vpn=").append(e); ok = false; }
      final boolean pass = ok;
      new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> t.check(TITLE, pass, b.toString()));
    }).start();
  }

  static boolean ipsec(MainActivity t, StringBuilder b) throws Exception {
    byte[] k128 = new byte[16], k256 = new byte[32], k160 = new byte[20];
    String badKey = null;
    try { new IpSecAlgorithm(IpSecAlgorithm.CRYPT_AES_CBC, new byte[10]); } catch (IllegalArgumentException e) { badKey = e.getMessage(); }
    String badTrunc = null;
    try { new IpSecAlgorithm(IpSecAlgorithm.AUTH_HMAC_SHA256, k256, 64); } catch (IllegalArgumentException e) { badTrunc = e.getMessage(); }
    IpSecAlgorithm crypt = new IpSecAlgorithm(IpSecAlgorithm.CRYPT_AES_CBC, k128);
    IpSecAlgorithm auth = new IpSecAlgorithm(IpSecAlgorithm.AUTH_HMAC_SHA256, k256, 128);
    IpSecAlgorithm gcm = new IpSecAlgorithm(IpSecAlgorithm.AUTH_CRYPT_AES_GCM, k160, 128);
    Parcel p = Parcel.obtain();
    auth.writeToParcel(p, 0);
    p.setDataPosition(0);
    IpSecAlgorithm back = IpSecAlgorithm.CREATOR.createFromParcel(p);
    p.recycle();
    boolean algos = "Invalid key material keyLength: 80".equals(badKey) && "Invalid truncation keyLength: 64".equals(badTrunc)
        && IpSecAlgorithm.getSupportedAlgorithms().contains(IpSecAlgorithm.AUTH_CRYPT_CHACHA20_POLY1305)
        && back.getTruncationLengthBits() == 128 && Arrays.equals(back.getKey(), k256) && auth.toString().contains("hmac(sha256)");

    IpSecManager ipsec = t.getSystemService(IpSecManager.class);
    InetAddress local = InetAddress.getByName("127.0.0.1");
    IpSecManager.SecurityParameterIndex random = ipsec.allocateSecurityParameterIndex(local);
    IpSecManager.SecurityParameterIndex chosen = ipsec.allocateSecurityParameterIndex(local, 1000);
    int taken = 0;
    try { ipsec.allocateSecurityParameterIndex(local, 1000); } catch (IpSecManager.SpiUnavailableException e) { taken = e.getSpi(); }
    boolean spis = random.getSpi() >= 256 && chosen.getSpi() == 1000 && taken == 1000;
    chosen.close();
    IpSecManager.SecurityParameterIndex again = ipsec.allocateSecurityParameterIndex(local, 1000);
    spis &= again.getSpi() == 1000 && chosen.getSpi() == 0;

    IpSecManager.UdpEncapsulationSocket encap = ipsec.openUdpEncapsulationSocket();
    String reserved = null;
    try { ipsec.openUdpEncapsulationSocket(80); } catch (IllegalArgumentException e) { reserved = e.getMessage(); }
    boolean encapOk = encap.getPort() > 0 && encap.getFileDescriptor() != null && encap.getFileDescriptor().valid() && reserved != null;

    IpSecTransform transform = new IpSecTransform.Builder(t).setEncryption(crypt).setAuthentication(auth).buildTransportModeTransform(local, again);
    IpSecTransform encapsulated = new IpSecTransform.Builder(t).setAuthenticatedEncryption(gcm).setIpv4Encapsulation(encap, 4500)
        .buildTransportModeTransform(local, random);
    String exclusive = null;
    try { new IpSecTransform.Builder(t).setAuthenticatedEncryption(gcm).setEncryption(crypt).buildTransportModeTransform(local, random); }
    catch (IllegalArgumentException e) { exclusive = e.getMessage(); }
    // applied at both ends of a loopback exchange: the datagrams still arrive
    DatagramSocket rx = new DatagramSocket(0, local), tx = new DatagramSocket();
    ipsec.applyTransportModeTransform(tx, IpSecManager.DIRECTION_OUT, transform);
    ipsec.applyTransportModeTransform(rx, IpSecManager.DIRECTION_IN, transform);
    ipsec.applyTransportModeTransform(encap.getFileDescriptor(), IpSecManager.DIRECTION_OUT, encapsulated);
    tx.send(new DatagramPacket(new byte[] {1, 2, 3}, 3, local, rx.getLocalPort()));
    DatagramPacket in = new DatagramPacket(new byte[16], 16);
    rx.setSoTimeout(2000);
    rx.receive(in);
    boolean flows = in.getLength() == 3 && in.getData()[2] == 3;
    String dir = null;
    try { ipsec.applyTransportModeTransform(tx, 7, transform); } catch (IllegalArgumentException e) { dir = e.getMessage(); }
    ipsec.removeTransportModeTransforms(tx);
    ipsec.removeTransportModeTransforms(rx);
    ipsec.removeTransportModeTransforms(encap.getFileDescriptor());
    final IpSecTransformState[] state = new IpSecTransformState[1];
    transform.requestIpSecTransformState(Runnable::run, new OutcomeReceiver<IpSecTransformState, RuntimeException>() {
      @Override public void onResult(IpSecTransformState s) { state[0] = s; }
      @Override public void onError(RuntimeException e) { }
    });
    boolean transforms = flows && "Invalid Direction: 7".equals(dir) && exclusive != null && state[0] != null && state[0].getPacketCount() == 0
        && !transform.equals(encapsulated) && transform.equals(transform);
    transform.close();
    String closed = null;
    try { ipsec.applyTransportModeTransform(tx, IpSecManager.DIRECTION_OUT, transform); } catch (IllegalStateException e) { closed = e.getMessage(); }
    transforms &= closed != null;
    tx.close();
    rx.close();

    // a NAT-T keepalive: checked, then refused (no offload)
    ConnectivityManager cm = t.getSystemService(ConnectivityManager.class);
    final StringBuffer errors = new StringBuffer();
    SocketKeepalive.Callback cb = new SocketKeepalive.Callback() {
      @Override public void onError(int error) { errors.append(error).append(','); }
      @Override public void onStarted() { errors.append("started,"); }
    };
    SocketKeepalive ka = cm.createSocketKeepalive(cm.getActiveNetwork(), encap, local, local, Runnable::run, cb);
    ka.start(5);
    ka.start(20);
    ka.close();
    boolean keepalive = (SocketKeepalive.ERROR_INVALID_INTERVAL + "," + SocketKeepalive.ERROR_UNSUPPORTED + ",").contentEquals(errors);
    encapsulated.close();
    encap.close();
    random.close();
    again.close();

    boolean ok = algos && spis && encapOk && transforms && keepalive;
    b.append(ok ? " ipsec" : " ipsec?" + algos + spis + encapOk + transforms + keepalive + " " + badKey + "/" + badTrunc + "/" + taken + "/" + dir + "/" + errors);
    return ok;
  }

  static boolean odds(MainActivity t, StringBuilder b) throws Exception {
    StaticIpConfiguration s = new StaticIpConfiguration.Builder()
        .setGateway(InetAddress.getByName("192.168.1.1"))
        .setDnsServers(Arrays.asList(InetAddress.getByName("192.168.1.1"), InetAddress.getByName("8.8.8.8")))
        .setDomains("example.com").build();
    Parcel p = Parcel.obtain();
    s.writeToParcel(p, 0);
    p.setDataPosition(0);
    StaticIpConfiguration back = StaticIpConfiguration.CREATOR.createFromParcel(p);
    p.recycle();
    boolean staticIp = back.equals(s) && back.hashCode() == s.hashCode() && back.getDnsServers().size() == 2
        && s.toString().contains("DNS servers: [ 192.168.1.1 8.8.8.8 ]");
    boolean ethernet = new EthernetNetworkSpecifier("eth0").canBeSatisfiedBy(new EthernetNetworkSpecifier("eth0"))
        && !new EthernetNetworkSpecifier("eth0").canBeSatisfiedBy(new EthernetNetworkSpecifier("eth1"));
    ConnectivityDiagnosticsManager cdm = t.getSystemService(ConnectivityDiagnosticsManager.class);
    ConnectivityDiagnosticsManager.ConnectivityDiagnosticsCallback dc = new ConnectivityDiagnosticsManager.ConnectivityDiagnosticsCallback() { };
    NetworkRequest req = new NetworkRequest.Builder().build();
    cdm.registerConnectivityDiagnosticsCallback(req, Runnable::run, dc);
    boolean twice = false;
    try { cdm.registerConnectivityDiagnosticsCallback(req, Runnable::run, dc); } catch (IllegalArgumentException e) { twice = true; }
    cdm.unregisterConnectivityDiagnosticsCallback(dc);
    cdm.unregisterConnectivityDiagnosticsCallback(dc);
    boolean ok = staticIp && ethernet && twice;
    b.append(ok ? " odds" : " odds?" + staticIp + ethernet + twice + " " + s);
    return ok;
  }

  static boolean vpn(MainActivity t, StringBuilder b) throws Exception {
    Intent consent = VpnService.prepare(t);
    boolean asks = consent != null && consent.getComponent() != null && "com.android.vpndialogs".equals(consent.getComponent().getPackageName());
    final Object[] result = new Object[1];
    if (consent != null) DisplayChecks.main(() -> { t.startForResult(consent, (code, data) -> result[0] = code); return null; });
    UiAutomation ui = new Instrumentation().getUiAutomation();
    boolean clicked = false;
    for (int i = 0; i < 150 && consent != null && !clicked; i++) {
      Thread.sleep(30);
      AccessibilityNodeInfo root = ui.getRootInActiveWindow();
      if (root == null || root.findAccessibilityNodeInfosByText("wants to set up a VPN connection").isEmpty()) continue;
      List<AccessibilityNodeInfo> l = root.findAccessibilityNodeInfosByText("OK");
      if (!l.isEmpty()) clicked = l.get(0).performAction(AccessibilityNodeInfo.ACTION_CLICK);
    }
    boolean granted = RoutingChecks.waitFor(() -> result[0] != null, 3000) && Integer.valueOf(android.app.Activity.RESULT_OK).equals(result[0])
        && VpnService.prepare(t) == null;
    TestVpnService.result = null;
    t.startService(new Intent(t, TestVpnService.class));
    boolean service = RoutingChecks.waitFor(() -> TestVpnService.result != null, 5000) && "ok".equals(TestVpnService.result);
    VpnManager vm = t.getSystemService(VpnManager.class);
    boolean manager = vm.getProvisionedVpnProfileState() == null;
    boolean ok = asks && clicked && granted && service && manager;
    b.append(ok ? " vpn" : " vpn?" + asks + clicked + granted + service + manager + " " + TestVpnService.result);
    return ok;
  }
}
