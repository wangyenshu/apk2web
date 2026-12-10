package com.a2w.jnitest;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.*;

/** java.net on the page: addresses, interfaces, IDN, cookies, proxies, and sockets on the loopback interface. */
final class NetChecks {
  private NetChecks() {}
  static void run(MainActivity t) {
    addresses(t);
    cookies(t);
    new Thread(() -> sockets(t), "net-sockets").start();
  }

  static void addresses(MainActivity t) {
    try {
      StringBuilder b = new StringBuilder();
      InetAddress v4 = InetAddress.getByName("192.168.1.10");
      InetAddress lo6 = InetAddress.getByName("::1");
      InetAddress scoped = InetAddress.getByName("[fe80::1%1]");
      InetAddress mapped = InetAddress.getByName("::ffff:1.2.3.4");
      InetAddress compat = InetAddress.getByAddress(new byte[] {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 2, 3, 4});
      String compressed = InetAddress.getByName("2001:0db8:0000:0000:0001:0000:0000:0001").getHostAddress();
      boolean parse = v4 instanceof Inet4Address && v4.isSiteLocalAddress() && "/192.168.1.10".equals(v4.toString())
          && lo6 instanceof Inet6Address && lo6.isLoopbackAddress() && "::1".equals(lo6.getHostAddress())
          && ((Inet6Address) scoped).getScopeId() == 1 && scoped.isLinkLocalAddress() && "fe80::1%1".equals(scoped.getHostAddress())
          && mapped instanceof Inet4Address && "1.2.3.4".equals(mapped.getHostAddress())
          && compat instanceof Inet6Address && "::1.2.3.4".equals(compat.getHostAddress()) && "2001:db8::1:0:0:1".equals(compressed)
          && InetAddress.getByName("239.255.0.1").isMCSiteLocal() && InetAddress.getByName("ff02::1").isMCLinkLocal();
      b.append(parse).append(' ');
      String unknown = "";
      try { InetAddress.getByName("example.invalid"); } catch (UnknownHostException e) { unknown = e.getMessage(); }
      InetAddress local = InetAddress.getByName("localhost");
      boolean names = unknown.startsWith("Unable to resolve host \"example.invalid\"") && "localhost/127.0.0.1".equals(local.toString())
          && InetAddress.getLoopbackAddress().equals(lo6) && "localhost".equals(InetAddress.getByAddress(new byte[] {127, 0, 0, 1}).getHostName())
          && android.net.InetAddresses.isNumericAddress("1.2.3.4") && !android.net.InetAddresses.isNumericAddress("01.2.3.4");
      b.append(names).append(' ');
      android.net.IpPrefix prefix = new android.net.IpPrefix(InetAddress.getByName("192.168.1.77"), 24);
      NetworkInterface lo = NetworkInterface.getByInetAddress(InetAddress.getByName("127.0.0.1"));
      boolean ifaces = "192.168.1.0/24".equals(prefix.toString()) && prefix.contains(InetAddress.getByName("192.168.1.5"))
          && lo != null && "lo".equals(lo.getName()) && lo.isLoopback() && java.util.Collections.list(NetworkInterface.getNetworkInterfaces()).contains(lo);
      b.append(ifaces).append(' ');
      InetSocketAddress isa = new InetSocketAddress("::1", 80), unresolved = InetSocketAddress.createUnresolved("host.test", 8080);
      boolean socketAddresses = "/[0:0:0:0:0:0:0:1]:80".equals(isa.toString()) || "/[::1]:80".equals(isa.toString());
      socketAddresses = socketAddresses && unresolved.isUnresolved() && "host.test/<unresolved>:8080".equals(unresolved.toString());
      b.append(socketAddresses).append(isa).append(' ');
      String ascii = IDN.toASCII("bücher.example");
      boolean idn = "xn--bcher-kva.example".equals(ascii) && "bücher.example".equals(IDN.toUnicode(ascii));
      boolean proxy = "DIRECT".equals(Proxy.NO_PROXY.toString()) && ProxySelector.getDefault().select(URI.create("http://a.test/")).get(0) == Proxy.NO_PROXY;
      b.append(idn).append(proxy).append(' ').append(ascii).append(' ');
      android.webkit.MimeTypeMap mime = android.webkit.MimeTypeMap.getSingleton();
      byte[] png = {(byte) 137, 80, 78, 71, 13, 10, 26, 10, 0, 0, 0, 13, 73, 72, 68, 82};
      boolean types = "image/png".equals(mime.getMimeTypeFromExtension("PNG")) && "jpg".equals(mime.getExtensionFromMimeType("image/jpeg"))
          && "JPG".equals(android.webkit.MimeTypeMap.getFileExtensionFromUrl("http://x.test/a/b.JPG?x=1#f"))
          && "text/html".equals(URLConnection.guessContentTypeFromName("index.html"))
          && "image/png".equals(URLConnection.guessContentTypeFromStream(new java.io.ByteArrayInputStream(png)));
      b.append(types);
      t.check("java.net: numeric addresses, names, interfaces, IpPrefix, socket addresses, IDN, proxies, MIME types",
          parse && names && ifaces && socketAddresses && idn && proxy && types, b.toString());
    } catch (Throwable e) { t.check("java.net addresses", false, String.valueOf(e)); android.util.Log.e("JNITEST", "net", e); }
  }

  static void cookies(MainActivity t) {
    try {
      CookieManager cm = new CookieManager();
      java.util.Map<String, java.util.List<String>> response = new java.util.HashMap<>();
      response.put("Set-Cookie", java.util.Arrays.asList("sid=abc; Path=/app", "theme=dark"));
      cm.put(URI.create("http://www.example.com/app/login"), response);
      java.util.Map<String, java.util.List<String>> sent = cm.get(URI.create("http://www.example.com/app/home"), new java.util.HashMap<>());
      java.util.Map<String, java.util.List<String>> other = cm.get(URI.create("http://other.example.org/"), new java.util.HashMap<>());
      HttpCookie parsed = HttpCookie.parse("Set-Cookie: a=b; Max-Age=60; Path=/; Secure; HttpOnly").get(0);
      boolean ok = sent.get("Cookie") != null && sent.get("Cookie").contains("sid=abc") && sent.get("Cookie").contains("theme=dark")
          && other.isEmpty() && cm.getCookieStore().getCookies().size() == 2 && parsed.getMaxAge() == 60 && parsed.getSecure()
          && parsed.isHttpOnly() && parsed.getVersion() == 0 && !parsed.hasExpired()
          && HttpCookie.domainMatches(".example.com", "www.example.com") && !HttpCookie.domainMatches(".example.com", "a.b.example.com");
      t.check("java.net: cookies (CookieManager, HttpCookie parsing and domain matching)", ok, sent + " " + other);
    } catch (Throwable e) { t.check("java.net cookies", false, String.valueOf(e)); android.util.Log.e("JNITEST", "cookies", e); }
  }

  /** a server and a client on the loopback interface, timeouts, unreachable hosts, datagrams */
  static void sockets(MainActivity t) {
    StringBuilder b = new StringBuilder();
    try (ServerSocket server = new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))) {
      int port = server.getLocalPort();
      Thread client = new Thread(() -> {
        try (Socket s = new Socket("localhost", port)) {
          s.getOutputStream().write("ping\n".getBytes());
          byte[] buf = new byte[16];
          int n = s.getInputStream().read(buf);
          synchronized (b) { b.append("client:").append(new String(buf, 0, n).trim()).append(' '); }
        } catch (Exception e) { synchronized (b) { b.append("client:").append(e).append(' '); } }
      });
      client.start();
      Socket peer = server.accept();
      byte[] buf = new byte[16];
      int n = peer.getInputStream().read(buf);
      peer.getOutputStream().write("pong".getBytes());
      peer.shutdownOutput();
      int eof = peer.getInputStream().read();
      client.join();
      boolean stream = n == 5 && "ping".equals(new String(buf, 0, 4)) && eof == -1 && peer.getInetAddress().isLoopbackAddress()
          && peer.getLocalPort() == port;
      peer.close();
      synchronized (b) { b.append(stream).append(' '); }
      server.setSoTimeout(50);
      boolean timedOut = false;
      try { server.accept(); } catch (SocketTimeoutException e) { timedOut = true; }
      String refused = "", unreachable = "";
      try (Socket s = new Socket("127.0.0.1", port == 65000 ? 65001 : 65000)) { /* nothing listens */ } catch (ConnectException e) { refused = e.getMessage(); }
      try (Socket s = new Socket()) { s.connect(new InetSocketAddress("10.1.2.3", 80), 100); } catch (ConnectException e) { unreachable = e.getMessage(); }
      boolean errors = timedOut && refused.contains("ECONNREFUSED") && unreachable.contains("ENETUNREACH");
      synchronized (b) { b.append(errors).append(' '); }
      // datagrams
      DatagramSocket a = new DatagramSocket(0, InetAddress.getByName("127.0.0.1")), c = new DatagramSocket();
      byte[] msg = "hello".getBytes();
      c.send(new DatagramPacket(msg, msg.length, InetAddress.getByName("127.0.0.1"), a.getLocalPort()));
      DatagramPacket p = new DatagramPacket(new byte[32], 32);
      a.setSoTimeout(1000);
      a.receive(p);
      boolean dgram = "hello".equals(new String(p.getData(), p.getOffset(), p.getLength())) && p.getPort() == c.getLocalPort();
      a.setSoTimeout(30);
      boolean dgramTimeout = false;
      try { a.receive(p); } catch (SocketTimeoutException e) { dgramTimeout = true; }
      boolean dgramUnreachable = false;
      try { c.send(new DatagramPacket(msg, msg.length, InetAddress.getByName("8.8.8.8"), 53)); } catch (java.io.IOException e) { dgramUnreachable = e.getMessage().contains("ENETUNREACH"); }
      a.close();
      c.close();
      synchronized (b) { b.append(dgram).append(dgramTimeout).append(dgramUnreachable); }
      boolean ok = b.toString().startsWith("client:pong ") || b.toString().contains("client:pong");
      t.check("java.net: sockets on the loopback interface (stream, accept timeout, refused, unreachable, datagrams)",
          ok && stream && errors && dgram && dgramTimeout && dgramUnreachable, b.toString());
    } catch (Throwable e) { t.check("java.net sockets", false, b + " " + e); android.util.Log.e("JNITEST", "sockets", e); }
  }
}
