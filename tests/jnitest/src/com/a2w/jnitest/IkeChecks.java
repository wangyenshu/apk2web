package com.a2w.jnitest;

import android.net.LinkAddress;
import android.net.eap.EapSessionConfig;
import android.net.ipsec.ike.ChildSaProposal;
import android.net.ipsec.ike.ChildSessionCallback;
import android.net.ipsec.ike.ChildSessionConfiguration;
import android.net.ipsec.ike.IkeFqdnIdentification;
import android.net.ipsec.ike.IkeIpv4AddrIdentification;
import android.net.ipsec.ike.IkeSaProposal;
import android.net.ipsec.ike.IkeSession;
import android.net.ipsec.ike.IkeSessionCallback;
import android.net.ipsec.ike.IkeSessionConfiguration;
import android.net.ipsec.ike.IkeSessionParams;
import android.net.ipsec.ike.IkeTrafficSelector;
import android.net.ipsec.ike.IkeTunnelConnectionParams;
import android.net.ipsec.ike.SaProposal;
import android.net.ipsec.ike.TunnelModeChildSessionParams;
import android.net.ipsec.ike.exceptions.IkeException;
import android.net.ipsec.ike.exceptions.IkeIOException;
import android.net.IpSecTransform;
import android.system.OsConstants;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

/**
 * IKEv2 (the IPsec module): proposals, session parameters, identities, traffic selectors and EAP configurations;
 * sessions to an unresolvable server (an I/O error) and to one that never answers (retransmissions time out), and
 * a session killed. The page's network has no address of its own for an IKE socket, so sessions end at setup.
 */
final class IkeChecks {
  private IkeChecks() {}
  static final Executor DIRECT = Runnable::run;

  static final class Events implements IkeSessionCallback, ChildSessionCallback {
    final StringBuilder log = new StringBuilder();
    final CountDownLatch done = new CountDownLatch(1);
    IkeException error;
    @Override public void onOpened(IkeSessionConfiguration c) { log.append("opened "); }
    @Override public void onClosed() { log.append("closed "); done.countDown(); }
    @Override public void onClosedWithException(IkeException e) { error = e; log.append("error:").append(e.getClass().getSimpleName()).append(' '); done.countDown(); }
    @Override public void onOpened(ChildSessionConfiguration c) { log.append("child-opened "); }
    @Override public void onIpSecTransformCreated(IpSecTransform t, int direction) { log.append("transform "); }
    @Override public void onIpSecTransformDeleted(IpSecTransform t, int direction) { log.append("transform-deleted "); }
  }
  static final class ChildEvents implements ChildSessionCallback {
    final StringBuilder log = new StringBuilder();
    @Override public void onOpened(ChildSessionConfiguration c) { log.append("opened "); }
    @Override public void onClosed() { log.append("closed "); }
    @Override public void onClosedWithException(IkeException e) { log.append("error:").append(e.getClass().getSimpleName()).append(' '); }
    @Override public void onIpSecTransformCreated(IpSecTransform t, int direction) { log.append("transform "); }
    @Override public void onIpSecTransformDeleted(IpSecTransform t, int direction) { log.append("transform-deleted "); }
  }

  static IkeSessionParams params(String server) {
    IkeSaProposal ike = new IkeSaProposal.Builder()
        .addEncryptionAlgorithm(SaProposal.ENCRYPTION_ALGORITHM_AES_GCM_12, SaProposal.KEY_LEN_AES_128)
        .addPseudorandomFunction(SaProposal.PSEUDORANDOM_FUNCTION_SHA2_256)
        .addDhGroup(SaProposal.DH_GROUP_2048_BIT_MODP)
        .build();
    return new IkeSessionParams.Builder().setServerHostname(server).addIkeSaProposal(ike)
        .setLocalIdentification(new IkeFqdnIdentification("client.test")).setRemoteIdentification(new IkeFqdnIdentification("server.test"))
        .setAuthPsk("secret".getBytes(StandardCharsets.UTF_8)).setRetransmissionTimeoutsMillis(new int[] {500, 1000}).build();
  }
  static android.net.ipsec.ike.TransportModeChildSessionParams transport() {
    ChildSaProposal p = new ChildSaProposal.Builder().addEncryptionAlgorithm(SaProposal.ENCRYPTION_ALGORITHM_AES_GCM_16, SaProposal.KEY_LEN_AES_256).build();
    return new android.net.ipsec.ike.TransportModeChildSessionParams.Builder().addChildSaProposal(p).build();
  }
  static TunnelModeChildSessionParams child() {
    ChildSaProposal p = new ChildSaProposal.Builder().addEncryptionAlgorithm(SaProposal.ENCRYPTION_ALGORITHM_AES_GCM_16, SaProposal.KEY_LEN_AES_256).build();
    return new TunnelModeChildSessionParams.Builder().addChildSaProposal(p).addInternalAddressRequest(OsConstants.AF_INET).build();
  }

  static void run(MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean pass;
      try {
        pass = checks(t, b);
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "ike", e);
        b.append(' ').append(e);
        pass = false;
      }
      final boolean ok = pass;
      t.runOnUiThread(() -> t.check("IKEv2 sessions, parameters and VCN", ok, b.toString()));
    }).start();
  }

  static boolean checks(MainActivity t, StringBuilder b) throws Exception {
    IkeSessionParams p = params("192.0.2.1");
    IkeSaProposal sa = p.getIkeSaProposals().get(0);
    boolean bad = false;
    try { new IkeSaProposal.Builder().addEncryptionAlgorithm(SaProposal.ENCRYPTION_ALGORITHM_AES_CBC, SaProposal.KEY_LEN_AES_128).build(); }
    catch (IllegalArgumentException e) { bad = true; }   // no PRF, no DH group
    TunnelModeChildSessionParams c = child();
    IkeTrafficSelector ts = new IkeTrafficSelector(0, 65535, InetAddress.getByName("10.0.0.0"), InetAddress.getByName("10.0.0.255"));
    EapSessionConfig eap = new EapSessionConfig.Builder().setEapMsChapV2Config("user", "pass").setEapIdentity("id".getBytes(StandardCharsets.UTF_8)).build();
    IkeTunnelConnectionParams tunnel = new IkeTunnelConnectionParams(p, c);
    boolean[] d = {"192.0.2.1".equals(p.getServerHostname()), p.getRetransmissionTimeoutsMillis().length == 2,
        sa.getDhGroups().contains(SaProposal.DH_GROUP_2048_BIT_MODP), sa.getPseudorandomFunctions().contains(SaProposal.PSEUDORANDOM_FUNCTION_SHA2_256),
        bad, c.getInboundTrafficSelectors().size() == 2, ts.endPort == 65535, "user".equals(eap.getEapMsChapV2Config().getUsername()),
        new IkeFqdnIdentification("client.test").equals(p.getLocalIdentification()),
        !new IkeIpv4AddrIdentification((Inet4Address) InetAddress.getByName("192.0.2.2")).equals(p.getLocalIdentification()),
        tunnel.getIkeSessionParams().equals(p), tunnel.getTunnelModeChildSessionParams().equals(c),
        p.equals(new IkeSessionParams.Builder(p).build())};
    android.net.Ikev2VpnProfile vpn = new android.net.Ikev2VpnProfile.Builder("vpn.example.com", "client@example.com")
        .setAuthPsk("psk".getBytes(StandardCharsets.UTF_8)).setMaxMtu(1350).build();
    android.net.Ikev2VpnProfile vpn2 = new android.net.Ikev2VpnProfile.Builder(tunnel).build();
    boolean[] v = {"vpn.example.com".equals(vpn.getServerAddr()), "client@example.com".equals(vpn.getUserIdentity()),
        java.util.Arrays.equals("psk".getBytes(StandardCharsets.UTF_8), vpn.getPresharedKey()), vpn.getMaxMtu() == 1350,
        !vpn.getAllowedAlgorithms().isEmpty(), vpn2.getIkeTunnelConnectionParams().equals(tunnel)};
    for (int i = 0; i < v.length; i++) if (!v[i]) b.append("v").append(i).append(' ');
    boolean data = v[0] && v[1] && v[2] && v[3] && v[4] && v[5];
    for (int i = 0; i < d.length; i++) if (!d[i]) { data = false; b.append("d").append(i).append(' '); }
    b.append("data:").append(data).append(' ');

    // a server name that doesn't resolve: an I/O error
    Events dns = new Events();
    new IkeSession(t, params("ike-server.invalid"), transport(), DIRECT, dns, new ChildEvents());
    boolean dnsDone = dns.done.await(20, TimeUnit.SECONDS);
    Throwable cause = dns.error == null ? null : dns.error.getCause();
    // (Android 13's IPsec shims report I/O errors as IkeIOException; before, as IkeInternalException)
    boolean atLeastT = android.os.Build.VERSION.SDK_INT >= 33;
    boolean dnsOk = dnsDone && (atLeastT ? dns.error instanceof IkeIOException && cause instanceof java.net.UnknownHostException
        : dns.error instanceof android.net.ipsec.ike.exceptions.IkeInternalException && cause instanceof java.io.IOException);
    b.append("dns:").append(dns.log).append(cause).append(' ');

    // a server address on a network with no address of its own to reach it from: the session can't start
    Events silent = new Events();
    ChildEvents silentChild = new ChildEvents();
    new IkeSession(t, p, transport(), DIRECT, silent, silentChild);
    boolean silentDone = silent.done.await(20, TimeUnit.SECONDS);
    boolean silentOk = silentDone && silent.error != null && silent.error.getCause() instanceof IllegalArgumentException;
    b.append("silent:").append(silent.log).append(silent.error == null ? null : silent.error.getCause()).append(" child:").append(silentChild.log).append(' ');

    // killed while connecting
    Events killed = new Events();
    boolean tunnels = false;
    try { new IkeSession(t, p, child(), DIRECT, new Events(), new ChildEvents()); } catch (IllegalStateException e) { tunnels = true; }   // no FEATURE_IPSEC_TUNNELS
    IkeSession k = new IkeSession(t, p, transport(), DIRECT, killed, new ChildEvents());
    k.kill();
    boolean killedDone = killed.done.await(10, TimeUnit.SECONDS);
    Thread.sleep(300);
    // (the session ends once: closed by the kill, or by the setup failure that came first)
    String kl = killed.log.toString().trim();
    boolean killOk = killedDone && !kl.contains(" ");
    b.append("kill:").append(killed.log);

    // VCN: configuring a subscription group takes carrier privileges, which an app here can't have
    android.net.vcn.VcnManager vm = t.getSystemService(android.net.vcn.VcnManager.class);
    android.os.ParcelUuid group = new android.os.ParcelUuid(java.util.UUID.randomUUID());
    boolean denied = false, configured = true;
    if (android.os.Build.VERSION.SDK_INT >= 31) {
      IkeSessionParams mobike = new IkeSessionParams.Builder(p).addIkeOption(IkeSessionParams.IKE_OPTION_MOBIKE).build();
      android.net.vcn.VcnGatewayConnectionConfig gw = new android.net.vcn.VcnGatewayConnectionConfig.Builder("gw", new IkeTunnelConnectionParams(mobike, c))
          .addExposedCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET).build();
      android.net.vcn.VcnConfig vc = new android.net.vcn.VcnConfig.Builder(t).addGatewayConnectionConfig(gw).build();
      configured = vc.getGatewayConnectionConfigs().contains(gw) && gw.getGatewayConnectionName().equals("gw");
      try { vm.setVcnConfig(group, vc); } catch (SecurityException e) { denied = true; }
    } else {
      // (MOBIKE, which a VCN gateway needs, came with Android 12)
      try { new IkeSessionParams.Builder(p).addIkeOption(IkeSessionParams.IKE_OPTION_MOBIKE); } catch (UnsupportedOperationException e) { denied = true; }
    }
    final int[] status = {-1};
    final CountDownLatch heard = new CountDownLatch(1);
    android.net.vcn.VcnManager.VcnStatusCallback cb = new android.net.vcn.VcnManager.VcnStatusCallback() {
      @Override public void onStatusChanged(int statusCode) { status[0] = statusCode; heard.countDown(); }
      @Override public void onGatewayConnectionError(String name, int errorCode, Throwable detail) { }
    };
    vm.registerVcnStatusCallback(group, DIRECT, cb);
    boolean vcnOk = denied && vm.getConfiguredSubscriptionGroups().isEmpty() && heard.await(5, TimeUnit.SECONDS)
        && status[0] == android.net.vcn.VcnManager.VCN_STATUS_CODE_NOT_CONFIGURED && configured;
    vm.unregisterVcnStatusCallback(cb);
    b.append(" vcn:").append(denied).append(status[0]);
    b.append(" tunnels:").append(tunnels);
    return data && dnsOk && silentOk && killOk && tunnels && vcnOk;
  }
}
