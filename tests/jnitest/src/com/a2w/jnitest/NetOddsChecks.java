package com.a2w.jnitest;

import android.net.CaptivePortal;
import android.net.Credentials;
import android.net.DnsResolver;
import android.net.LocalServerSocket;
import android.net.LocalSocket;
import android.net.LocalSocketAddress;
import android.net.Proxy;
import android.net.SSLCertificateSocketFactory;
import android.net.SSLSessionCache;
import android.os.CancellationSignal;
import android.os.Parcel;
import android.os.ParcelFileDescriptor;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileDescriptor;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.net.InetAddress;
import java.security.KeyStore;
import java.security.cert.CertificateFactory;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLPeerUnverifiedException;
import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManagerFactory;

/** Local (Unix domain) sockets, SSLCertificateSocketFactory, DnsResolver, Proxy, SSLSessionCache, CaptivePortal. */
final class NetOddsChecks {
  private NetOddsChecks() {}

  static final String TITLE = "net odds: LocalSocket and LocalServerSocket (stream, packets, file descriptors), SSLCertificateSocketFactory, DnsResolver, Proxy, SSLSessionCache, CaptivePortal";

  static void run(final MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean ok = true;
      try { ok &= stream(t, b); } catch (Throwable e) { android.util.Log.e("JNITEST", "net odds", e); b.append(" stream=").append(e); ok = false; }
      try { ok &= packets(t, b); } catch (Throwable e) { android.util.Log.e("JNITEST", "net odds", e); b.append(" packets=").append(e); ok = false; }
      try { ok &= tls(t, b); } catch (Throwable e) { android.util.Log.e("JNITEST", "net odds", e); b.append(" tls=").append(e); ok = false; }
      try { ok &= dns(b); } catch (Throwable e) { android.util.Log.e("JNITEST", "net odds", e); b.append(" dns=").append(e); ok = false; }
      try { ok &= odds(t, b); } catch (Throwable e) { android.util.Log.e("JNITEST", "net odds", e); b.append(" odds=").append(e); ok = false; }
      final boolean pass = ok;
      new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> t.check(TITLE, pass, b.toString()));
    }).start();
  }

  private static String message(Throwable e) { return e == null ? null : e.getMessage(); }

  /** a stream server in the abstract namespace: echo, a descriptor passed along, credentials, timeouts, refusals */
  static boolean stream(MainActivity t, StringBuilder b) throws Exception {
    final LocalServerSocket server = new LocalServerSocket("a2w.jnitest.echo");
    String inUse = null;
    try {
      new LocalServerSocket("a2w.jnitest.echo").close();
    } catch (IOException e) {
      inUse = e.getMessage();
    }
    LocalSocketAddress la = server.getLocalSocketAddress();
    boolean addr = "a2w.jnitest.echo".equals(la.getName()) && la.getNamespace() == LocalSocketAddress.Namespace.ABSTRACT
        && "Address already in use".equals(inUse);

    File f = new File(t.getCacheDir(), "passed.txt");
    FileOutputStream fo = new FileOutputStream(f);
    fo.write("fd!".getBytes("UTF-8"));
    fo.close();
    final ParcelFileDescriptor pfd = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);

    final String[] got = new String[4];
    Thread srv = new Thread(() -> {
      try {
        LocalSocket s = server.accept();
        Credentials c = s.getPeerCredentials();
        got[1] = (c.getPid() == android.os.Process.myPid() && c.getUid() == android.os.Process.myUid()) + "";
        DataInputStream in = new DataInputStream(s.getInputStream());
        String m = in.readUTF();
        FileDescriptor[] fds = s.getAncillaryFileDescriptors();
        if (fds == null || fds.length != 1) {
          got[2] = "fds=" + (fds == null ? null : fds.length);
        } else {
          byte[] buf = new byte[8];
          int n = new FileInputStream(fds[0]).read(buf);
          got[2] = new String(buf, 0, Math.max(n, 0), "UTF-8");
        }
        DataOutputStream out = new DataOutputStream(s.getOutputStream());
        out.writeUTF(m.toUpperCase());
        out.flush();
        s.shutdownOutput();
        got[3] = String.valueOf(s.getInputStream().read());   // the client's end
        s.close();
        got[0] = m;
      } catch (IOException e) {
        got[0] = "server " + e;
      }
    });
    srv.start();

    LocalSocket c = new LocalSocket();
    c.connect(new LocalSocketAddress("a2w.jnitest.echo"));
    boolean state = c.isConnected() && c.isBound() && c.getFileDescriptor() != null
        && c.getLocalSocketAddress() == null;
    c.setFileDescriptorsForSend(new FileDescriptor[] {pfd.getFileDescriptor()});
    DataOutputStream out = new DataOutputStream(c.getOutputStream());
    out.writeUTF("hello");
    out.flush();
    DataInputStream in = new DataInputStream(c.getInputStream());
    String reply = in.readUTF();
    int end = in.read();
    c.close();
    srv.join(10000);
    pfd.close();
    boolean echo = state && "HELLO".equals(reply) && end == -1 && "hello".equals(got[0]) && "true".equals(got[1]) && "fd!".equals(got[2])
        && "-1".equals(got[3]);

    // a read timeout, buffer sizes (doubled, as the kernel does), and the pending connection taken by accept
    LocalSocket c2 = new LocalSocket();
    c2.connect(new LocalSocketAddress("a2w.jnitest.echo", LocalSocketAddress.Namespace.ABSTRACT));
    LocalSocket s2 = server.accept();
    c2.setSoTimeout(150);
    c2.setReceiveBufferSize(4096);
    boolean timedOut = false;
    try {
      c2.getInputStream().read();
    } catch (InterruptedIOException e) {
      timedOut = true;
    }
    boolean options = timedOut && c2.getSoTimeout() == 150 && c2.getReceiveBufferSize() == 8192;
    s2.getOutputStream().write(7);
    options &= c2.getInputStream().available() == 1 && c2.getInputStream().read() == 7;
    s2.close();
    c2.close();

    // accept wakes when the server closes; nobody there refuses
    final String[] woke = new String[1];
    Thread waiter = new Thread(() -> {
      try {
        server.accept();
        woke[0] = "accepted";
      } catch (IOException e) {
        woke[0] = "closed";
      }
    });
    waiter.start();
    Thread.sleep(100);
    server.close();
    waiter.join(5000);
    String refused = null;
    try {
      new LocalSocket().connect(new LocalSocketAddress("a2w.jnitest.echo"));
    } catch (IOException e) {
      refused = e.getMessage();
    }
    boolean closing = "closed".equals(woke[0]) && "Connection refused".equals(refused);

    b.append(addr && echo && options && closing ? " stream" : " stream?" + addr + echo + options + closing + " " + reply + end
        + java.util.Arrays.toString(got) + " " + woke[0] + "/" + refused);
    return addr && echo && options && closing;
  }

  /** a sequenced-packet server on a file name (made listening from a bound socket's descriptor), datagrams */
  static boolean packets(MainActivity t, StringBuilder b) throws Exception {
    File path = new File(t.getCacheDir(), "packets.sock");
    path.delete();
    LocalSocket bound = new LocalSocket(LocalSocket.SOCKET_SEQPACKET);
    LocalSocketAddress fa = new LocalSocketAddress(path.getPath(), LocalSocketAddress.Namespace.FILESYSTEM);
    bound.bind(fa);
    LocalServerSocket server = new LocalServerSocket(bound.getFileDescriptor());
    boolean file = path.exists() && server.getLocalSocketAddress() != null
        && path.getPath().equals(server.getLocalSocketAddress().getName());

    LocalSocket c = new LocalSocket(LocalSocket.SOCKET_SEQPACKET);
    c.connect(fa);
    LocalSocket s = server.accept();
    c.getOutputStream().write("ab".getBytes("UTF-8"));
    c.getOutputStream().write("cde".getBytes("UTF-8"));
    byte[] buf = new byte[16];
    InputStream in = s.getInputStream();
    int n1 = in.read(buf), n2 = in.read(buf);
    boolean messages = n1 == 2 && n2 == 3 && "cde".equals(new String(buf, 0, 3, "UTF-8"));
    String wrongType = null;
    try {
      new LocalSocket(LocalSocket.SOCKET_STREAM).connect(fa);
    } catch (IOException e) {
      wrongType = e.getMessage();
    }
    s.close();
    c.close();
    server.close();
    String stale = null, gone = null;
    try {
      new LocalSocket(LocalSocket.SOCKET_SEQPACKET).connect(fa);
    } catch (IOException e) {
      stale = e.getMessage();
    }
    path.delete();
    try {
      new LocalSocket(LocalSocket.SOCKET_SEQPACKET).connect(fa);
    } catch (IOException e) {
      gone = e.getMessage();
    }
    boolean errors = "Protocol wrong type for socket".equals(wrongType) && "Connection refused".equals(stale)
        && "No such file or directory".equals(gone);

    // datagrams: two senders to one bound socket
    LocalSocket rx = new LocalSocket(LocalSocket.SOCKET_DGRAM);
    rx.bind(new LocalSocketAddress("a2w.jnitest.dgram"));
    LocalSocket tx1 = new LocalSocket(LocalSocket.SOCKET_DGRAM), tx2 = new LocalSocket(LocalSocket.SOCKET_DGRAM);
    tx1.connect(new LocalSocketAddress("a2w.jnitest.dgram"));
    tx2.connect(new LocalSocketAddress("a2w.jnitest.dgram"));
    tx1.getOutputStream().write(new byte[] {1, 2, 3});
    tx2.getOutputStream().write(new byte[] {4});
    tx1.close();
    int d1 = rx.getInputStream().read(buf), d2 = rx.getInputStream().read(buf);
    boolean dgram = d1 == 3 && d2 == 1 && buf[0] == 4;
    tx2.close();
    rx.close();

    b.append(file && messages && errors && dgram ? " packets" : " packets?" + file + messages + errors + dgram + " " + n1 + "/" + n2
        + " " + wrongType + "/" + stale + "/" + gone + " " + d1 + "/" + d2);
    return file && messages && errors && dgram;
  }

  static TrustManagerFactory trust(MainActivity t) throws Exception {
    KeyStore trust = KeyStore.getInstance(KeyStore.getDefaultType());
    trust.load(null, null);
    trust.setCertificateEntry("ca", CertificateFactory.getInstance("X.509").generateCertificate(t.getAssets().open("certs/ca.pem")));
    TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
    tmf.init(trust);
    return tmf;
  }

  private static String echo(SSLSocket s, String m) throws IOException {
    DataOutputStream out = new DataOutputStream(s.getOutputStream());
    out.writeUTF(m);
    out.flush();
    return new DataInputStream(s.getInputStream()).readUTF();
  }

  /** an insecure factory, a secure one whose host name check fails (localhost) and one where it passes (::1) */
  static boolean tls(MainActivity t, StringBuilder b) throws Exception {
    KeyStore keys = KeyStore.getInstance("PKCS12");
    keys.load(new java.io.ByteArrayInputStream(KeyStoreChecks.asset(t, "certs/leaf.p12.b64")), "secret".toCharArray());
    KeyManagerFactory kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
    kmf.init(keys, "secret".toCharArray());
    SSLContext ctx = SSLContext.getInstance("TLS");
    ctx.init(kmf.getKeyManagers(), null, null);
    final SSLServerSocket ss = (SSLServerSocket) ctx.getServerSocketFactory().createServerSocket(0);
    Thread server = new Thread(() -> {
      for (int i = 0; i < 3; i++) {
        try {
          SSLSocket s = (SSLSocket) ss.accept();
          s.setSoTimeout(2000);
          try {
            DataInputStream in = new DataInputStream(s.getInputStream());
            String m = in.readUTF();
            DataOutputStream out = new DataOutputStream(s.getOutputStream());
            out.writeUTF(m.toUpperCase());
            out.flush();
          } catch (IOException e) {
            // the client gave up
          }
          s.close();
        } catch (IOException e) {
          break;
        }
      }
    });
    server.start();
    int port = ss.getLocalPort();

    SSLCertificateSocketFactory insecure = (SSLCertificateSocketFactory) SSLCertificateSocketFactory.getInsecure(5000, new SSLSessionCache(t));
    insecure.setNpnProtocols(new byte[][] {"http/1.1".getBytes("US-ASCII")});
    SSLSocket s1 = (SSLSocket) insecure.createSocket(InetAddress.getByName("127.0.0.1"), port);
    insecure.setHostname(s1, "leaf.example.com");
    insecure.setUseSessionTickets(s1, false);
    String r1 = echo(s1, "plain");
    boolean names = HttpsURLConnection.getDefaultHostnameVerifier().verify("leaf.example.com", s1.getSession())
        && HttpsURLConnection.getDefaultHostnameVerifier().verify("example.com", s1.getSession())
        && !HttpsURLConnection.getDefaultHostnameVerifier().verify("other.test", s1.getSession());
    boolean insecureOk = "PLAIN".equals(r1) && insecure.getNpnSelectedProtocol(s1) == null && names
        && insecure.getDefaultCipherSuites().length > 0 && insecure.getSupportedCipherSuites().length >= insecure.getDefaultCipherSuites().length;
    s1.close();
    String notOurs = null;
    try {
      insecure.setHostname(new java.net.Socket(), "x");
    } catch (IllegalArgumentException e) {
      notOurs = e.getMessage();
    }

    SSLCertificateSocketFactory secure = (SSLCertificateSocketFactory) SSLCertificateSocketFactory.getDefault(5000, null);
    secure.setTrustManagers(trust(t).getTrustManagers());
    String mismatch = null;
    try {
      secure.createSocket("localhost", port).close();
    } catch (SSLPeerUnverifiedException e) {
      mismatch = e.getMessage();
    }
    SSLSocket s3 = (SSLSocket) secure.createSocket("::1", port);
    String r3 = echo(s3, "checked");
    s3.close();
    server.join(10000);
    ss.close();
    boolean secureOk = "Cannot verify hostname: localhost".equals(mismatch) && "CHECKED".equals(r3);
    boolean http = SSLCertificateSocketFactory.getDefault(1000) instanceof SSLCertificateSocketFactory;
    boolean ok = insecureOk && notOurs != null && secureOk && http;
    b.append(ok ? " tls" : " tls?" + insecureOk + (notOurs != null) + secureOk + http + " " + r1 + names + "/" + mismatch + "/" + r3);
    return ok;
  }

  /** the page's resolver: localhost names, NXDOMAIN for the rest, raw messages, cancellation */
  static boolean dns(StringBuilder b) throws Exception {
    DnsResolver r = DnsResolver.getInstance();
    final CountDownLatch done = new CountDownLatch(3);
    final Object[] res = new Object[5];
    Executor direct = Runnable::run;
    r.query(null, "localhost", DnsResolver.FLAG_EMPTY, direct, null, new DnsResolver.Callback<List<InetAddress>>() {
      @Override public void onAnswer(List<InetAddress> answer, int rcode) { res[0] = answer + "/" + rcode; done.countDown(); }
      @Override public void onError(DnsResolver.DnsException error) { res[0] = error; done.countDown(); }
    });
    r.query(null, "nothing.invalid", DnsResolver.TYPE_A, DnsResolver.FLAG_NO_CACHE_LOOKUP, direct, null, new DnsResolver.Callback<List<InetAddress>>() {
      @Override public void onAnswer(List<InetAddress> answer, int rcode) { res[1] = answer.size() + "/" + rcode; done.countDown(); }
      @Override public void onError(DnsResolver.DnsException error) { res[1] = error; done.countDown(); }
    });
    r.rawQuery(null, "LocalHost", DnsResolver.CLASS_IN, DnsResolver.TYPE_A, 0, direct, null, new DnsResolver.Callback<byte[]>() {
      @Override public void onAnswer(byte[] a, int rcode) { res[2] = a; res[3] = rcode; done.countDown(); }
      @Override public void onError(DnsResolver.DnsException error) { res[2] = error; done.countDown(); }
    });
    CancellationSignal cancel = new CancellationSignal();
    cancel.cancel();
    r.query(null, "localhost", 0, direct, cancel, new DnsResolver.Callback<List<InetAddress>>() {
      @Override public void onAnswer(List<InetAddress> answer, int rcode) { res[4] = "answered"; }
      @Override public void onError(DnsResolver.DnsException error) { res[4] = "failed"; }
    });
    boolean all = done.await(5, TimeUnit.SECONDS);
    byte[] a = res[2] instanceof byte[] ? (byte[]) res[2] : new byte[0];
    boolean raw = a.length > 16 && (a[2] & 0x80) != 0 && Integer.valueOf(0).equals(res[3]) && a[7] == 1
        && a[a.length - 4] == 127 && a[a.length - 1] == 1;
    DnsResolver.DnsException e = new DnsResolver.DnsException(DnsResolver.ERROR_PARSE, null);
    boolean ok = all && "[/::1, /127.0.0.1]/0".equals(res[0]) && "0/3".equals(res[1]) && raw && res[4] == null
        && e.code == DnsResolver.ERROR_PARSE;
    b.append(ok ? " dns" : " dns?" + all + " " + res[0] + " " + res[1] + " " + raw + " " + res[4]);
    return ok;
  }

  static boolean odds(MainActivity t, StringBuilder b) throws Exception {
    boolean proxy = Proxy.getHost(t) == null && Proxy.getPort(t) == -1 && Proxy.getDefaultHost() == null && Proxy.getDefaultPort() == -1;
    File dir = new File(t.getCacheDir(), "sslcache-test");
    new SSLSessionCache(dir);
    File plain = new File(t.getCacheDir(), "passed.txt");
    String notDir = null;
    try {
      new SSLSessionCache(plain);
    } catch (IOException e) {
      notDir = e.getMessage();
    }
    new SSLSessionCache(t);
    boolean cache = dir.isDirectory() && notDir != null;
    Parcel p = Parcel.obtain();
    p.writeStrongBinder(new android.os.Binder());
    p.setDataPosition(0);
    CaptivePortal portal = CaptivePortal.CREATOR.createFromParcel(p);
    p.recycle();
    portal.reportCaptivePortalDismissed();
    portal.ignoreNetwork();
    Parcel q = Parcel.obtain();
    portal.writeToParcel(q, 0);
    boolean captive = portal.describeContents() == 0 && q.dataSize() > 0 && CaptivePortal.CREATOR.newArray(2).length == 2;
    q.recycle();
    boolean ok = proxy && cache && captive;
    b.append(ok ? " odds" : " odds?" + proxy + cache + captive);
    return ok;
  }
}
