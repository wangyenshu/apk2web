package com.a2w.jnitest;

import android.content.Intent;
import android.net.VpnService;
import android.os.ParcelFileDescriptor;
import java.io.FileOutputStream;
import java.net.DatagramSocket;

/** The VPN the net checks establish: an interface, its addresses, and what the builder refuses. */
public class TestVpnService extends VpnService {
  static volatile String result;

  @Override public int onStartCommand(Intent intent, int flags, int startId) {
    StringBuilder b = new StringBuilder();
    try {
      String bad = null;
      try { new Builder().addAddress("127.0.0.1", 32); } catch (IllegalArgumentException e) { bad = e.getMessage(); }
      String route = null;
      try { new Builder().addRoute("10.0.0.1", 24); } catch (IllegalArgumentException e) { route = e.getMessage(); }
      String app = null;
      try { new Builder().addAllowedApplication("com.example.not.installed"); } catch (android.content.pm.PackageManager.NameNotFoundException e) { app = "missing"; }
      String none = null;
      try { new Builder().setSession("empty").establish(); } catch (IllegalArgumentException e) { none = e.getMessage(); }
      ParcelFileDescriptor tun = new Builder().setSession("jnitest").setMtu(1400).addAddress("10.0.0.2", 32).addRoute("0.0.0.0", 0)
          .addDnsServer("8.8.8.8").addSearchDomain("example.com").allowFamily(android.system.OsConstants.AF_INET).setBlocking(true).establish();
      boolean established = tun != null;
      if (tun != null) {
        // an IPv4 header and a UDP datagram: taken by the interface
        byte[] packet = new byte[28];
        packet[0] = 0x45;
        packet[3] = 28;
        packet[9] = 17;
        FileOutputStream out = new FileOutputStream(tun.getFileDescriptor());
        out.write(packet);
        out.flush();
      }
      boolean address = true;
      boolean under = setUnderlyingNetworks(null);
      DatagramSocket ds = new DatagramSocket();
      boolean prot = protect(ds) && protect(0);
      ds.close();
      boolean ok = "Bad address".equals(bad) && "Bad address".equals(route) && "missing".equals(app)
          && "At least one address must be specified".equals(none) && established && address && under && prot && !isAlwaysOn() && !isLockdownEnabled();
      b.append(ok ? "ok" : "vpn?" + bad + "/" + route + "/" + app + "/" + none + "/" + established + address + under + prot);
      if (tun != null) tun.close();
    } catch (Throwable e) {
      android.util.Log.e("JNITEST", "vpn service", e);
      b.append(e);
    }
    result = b.toString();
    stopSelf();
    return START_NOT_STICKY;
  }
}
