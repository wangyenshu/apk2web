package com.a2w.jnitest;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.nio.ByteBuffer;
import java.security.KeyStore;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.Arrays;
import javax.net.ssl.HandshakeCompletedListener;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.SSLEngineResult;
import javax.net.ssl.SSLHandshakeException;
import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManagerFactory;

/**
 * TLS: an SSLServerSocket and an SSLSocket over the loopback (TLS 1.3, the client authenticated), two SSLEngines
 * (TLS 1.2), and a server the default trust manager doesn't trust.
 */
final class TlsChecks {
  private TlsChecks() {}

  static SSLContext context(MainActivity t) throws Exception {
    KeyStore keys = KeyStore.getInstance("PKCS12");
    keys.load(new ByteArrayInputStream(KeyStoreChecks.asset(t, "certs/leaf.p12.b64")), "secret".toCharArray());
    KeyManagerFactory kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
    kmf.init(keys, "secret".toCharArray());
    KeyStore trust = KeyStore.getInstance(KeyStore.getDefaultType());
    trust.load(null, null);
    trust.setCertificateEntry("ca", CertificateFactory.getInstance("X.509").generateCertificate(t.getAssets().open("certs/ca.pem")));
    TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
    tmf.init(trust);
    SSLContext c = SSLContext.getInstance("TLS");
    c.init(kmf.getKeyManagers(), tmf.getTrustManagers(), null);
    return c;
  }

  static void run(final MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean ok;
      try {
        final SSLContext ctx = context(t);
        // sockets
        final SSLServerSocket ss = (SSLServerSocket) ctx.getServerSocketFactory().createServerSocket(0);
        ss.setNeedClientAuth(true);
        final String[] seen = new String[1];
        Thread server = new Thread(() -> {
          try {
            SSLSocket s = (SSLSocket) ss.accept();
            DataInputStream in = new DataInputStream(s.getInputStream());
            String m = in.readUTF();
            DataOutputStream out = new DataOutputStream(s.getOutputStream());
            out.writeUTF(m.toUpperCase());
            out.flush();
            seen[0] = ((X509Certificate) s.getSession().getPeerCertificates()[0]).getSubjectX500Principal().getName().contains("CN=leaf.example.com") + "";
            s.close();
          } catch (Exception e) {
            seen[0] = e.toString();
          }
        });
        server.start();
        SSLSocket c = (SSLSocket) ctx.getSocketFactory().createSocket("127.0.0.1", ss.getLocalPort());
        final boolean[] completed = new boolean[1];
        HandshakeCompletedListener l = ev -> completed[0] = ev.getSession() == c.getSession();
        c.addHandshakeCompletedListener(l);
        DataOutputStream out = new DataOutputStream(c.getOutputStream());
        out.writeUTF("hello over tls");
        out.flush();
        String reply = new DataInputStream(c.getInputStream()).readUTF();
        int eof = c.getInputStream().read();
        server.join(20000);
        boolean sockets = reply.equals("HELLO OVER TLS") && eof == -1 && "true".equals(seen[0]) && completed[0]
            && c.getSession().getProtocol().equals("TLSv1.3") && c.getSession().getCipherSuite().startsWith("TLS_");
        b.append(" sockets=").append(sockets).append(sockets ? "" : "(" + reply + "," + seen[0] + "," + completed[0] + ")");
        c.close();
        ss.close();

        // engines
        SSLEngine ce = ctx.createSSLEngine("peer", 1), se = ctx.createSSLEngine();
        ce.setUseClientMode(true);
        se.setUseClientMode(false);
        ce.setEnabledProtocols(new String[] {"TLSv1.2"});
        ByteBuffer cOut = ByteBuffer.wrap("ping".getBytes("UTF-8")), sOut = ByteBuffer.wrap("pong".getBytes("UTF-8"));
        ByteBuffer cIn = ByteBuffer.allocate(ce.getSession().getApplicationBufferSize()), sIn = ByteBuffer.allocate(se.getSession().getApplicationBufferSize());
        ByteBuffer c2s = ByteBuffer.allocate(ce.getSession().getPacketBufferSize() * 4), s2c = ByteBuffer.allocate(se.getSession().getPacketBufferSize() * 4);
        boolean finished = false;
        for (int i = 0; i < 50 && (cIn.position() < 4 || sIn.position() < 4); i++) {
          SSLEngineResult r = ce.wrap(cOut, c2s);
          finished |= r.getHandshakeStatus() == SSLEngineResult.HandshakeStatus.FINISHED;
          r = se.wrap(sOut, s2c);
          finished |= r.getHandshakeStatus() == SSLEngineResult.HandshakeStatus.FINISHED;
          c2s.flip();
          while (c2s.hasRemaining() && se.unwrap(c2s, sIn).bytesConsumed() > 0) { }
          c2s.compact();
          s2c.flip();
          while (s2c.hasRemaining() && ce.unwrap(s2c, cIn).bytesConsumed() > 0) { }
          s2c.compact();
        }
        boolean engines = new String(Arrays.copyOf(cIn.array(), cIn.position()), "UTF-8").equals("pong")
            && new String(Arrays.copyOf(sIn.array(), sIn.position()), "UTF-8").equals("ping") && finished
            && ce.getSession().getProtocol().equals("TLSv1.2") && ce.getSession().getCipherSuite().startsWith("TLS_ECDHE_ECDSA_");
        b.append(" engines=").append(engines);

        // a server the system's trust store doesn't know
        final SSLServerSocket ss2 = (SSLServerSocket) ctx.getServerSocketFactory().createServerSocket(0);
        Thread server2 = new Thread(() -> {
          try {
            SSLSocket s = (SSLSocket) ss2.accept();
            s.startHandshake();
          } catch (Exception e) {
            // the client gives up
          }
        });
        server2.start();
        SSLSocket u = (SSLSocket) SSLContext.getDefault().getSocketFactory().createSocket("127.0.0.1", ss2.getLocalPort());
        boolean refused = false;
        try {
          u.startHandshake();
        } catch (SSLHandshakeException e) {
          refused = String.valueOf(e.getMessage()).contains("Trust anchor for certification path not found");
        }
        u.close();
        server2.join(20000);
        ss2.close();
        b.append(" untrusted=").append(refused);
        ok = sockets && engines && refused;
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "tls", e);
        b.append(" ").append(e);
        ok = false;
      }
      final boolean result = ok;
      new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> t.check(
          "TLS: SSLServerSocket and SSLSocket over the loopback (TLS 1.3, client auth), SSLEngines (TLS 1.2), an untrusted server", result, b.toString()));
    }).start();
  }
}
