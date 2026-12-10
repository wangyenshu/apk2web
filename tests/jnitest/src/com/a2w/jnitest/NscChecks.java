package com.a2w.jnitest;

import android.net.http.SslCertificate;
import android.net.http.X509TrustManagerExtensions;
import android.security.KeyChain;
import android.security.NetworkSecurityPolicy;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.security.KeyStore;
import java.security.Security;
import java.security.cert.X509Certificate;
import java.util.List;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;

/**
 * The network security config (res/xml/network_security_config: cleartext refused for secure.example.com, the test
 * CA trusted for localhost and example.com): NetworkSecurityPolicy, the AndroidNSSP trust manager behind the
 * default SSLContext, X509TrustManagerExtensions; SslCertificate; KeyChain without credentials.
 */
final class NscChecks {
  private NscChecks() {}

  static void run(final MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean ok;
      try {
        NetworkSecurityPolicy policy = NetworkSecurityPolicy.getInstance();
        // (no host: false, as a domain refuses cleartext)
        boolean cleartext = !policy.isCleartextTrafficPermitted() && !policy.isCleartextTrafficPermitted("secure.example.com")
            && !policy.isCleartextTrafficPermitted("www.secure.example.com") && policy.isCleartextTrafficPermitted("example.org");
        b.append(" cleartext=").append(cleartext);

        TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        tmf.init((KeyStore) null);
        X509TrustManager tm = null;
        for (TrustManager x : tmf.getTrustManagers()) if (x instanceof X509TrustManager) tm = (X509TrustManager) x;
        boolean provider = Security.getProviders()[0].getName().equals("AndroidNSSP") && tmf.getProvider().getName().equals("AndroidNSSP");
        b.append(" provider=").append(provider);

        // the default SSLContext trusts the test CA for localhost (the config's), not elsewhere
        final SSLServerSocket ss = (SSLServerSocket) TlsChecks.context(t).getServerSocketFactory().createServerSocket(0);
        final String[] reply = new String[1];
        Thread server = new Thread(() -> {
          try {
            SSLSocket s = (SSLSocket) ss.accept();
            new DataOutputStream(s.getOutputStream()).writeUTF("hi " + new DataInputStream(s.getInputStream()).readUTF());
            s.close();
          } catch (Exception e) {
            reply[0] = e.toString();
          }
        });
        server.start();
        SSLSocket c = (SSLSocket) SSLContext.getDefault().getSocketFactory().createSocket("localhost", ss.getLocalPort());
        new DataOutputStream(c.getOutputStream()).writeUTF("config");
        String got = new DataInputStream(c.getInputStream()).readUTF();
        X509Certificate[] chain = (X509Certificate[]) c.getSession().getPeerCertificates();
        c.close();
        server.join(20000);
        ss.close();
        boolean trusted = got.equals("hi config");
        b.append(" trusted=").append(trusted);

        X509TrustManagerExtensions ext = new X509TrustManagerExtensions(tm);
        List<X509Certificate> path = ext.checkServerTrusted(chain, "GENERIC", "www.example.com");
        boolean extensions = path.size() >= 2 && ext.isSameTrustConfiguration("localhost", "www.example.com")
            && !ext.isSameTrustConfiguration("localhost", "example.org") && !ext.isUserAddedCertificate(chain[0]);
        try {
          ext.checkServerTrusted(chain, "GENERIC", "example.org");
          extensions = false;
        } catch (java.security.cert.CertificateException e) {
          // no anchors for example.org
        }
        b.append(" extensions=").append(extensions);

        SslCertificate sc = new SslCertificate(chain[0]);
        boolean cert = "leaf.example.com".equals(sc.getIssuedTo().getCName()) && sc.getIssuedBy().getCName() != null
            && sc.getValidNotAfterDate().equals(chain[0].getNotAfter());
        b.append(" sslCertificate=").append(cert);

        final String[] alias = {"unset"};
        final Object lock = new Object();
        KeyChain.choosePrivateKeyAlias(t, a -> { synchronized (lock) { alias[0] = a; lock.notifyAll(); } }, new String[] {"RSA", "EC"}, null, null, -1, null);
        synchronized (lock) {
          long end = System.currentTimeMillis() + 5000;
          while ("unset".equals(alias[0]) && System.currentTimeMillis() < end) lock.wait(500);
        }
        boolean keyChain = alias[0] == null && KeyChain.getPrivateKey(t, "nope") == null && KeyChain.getCertificateChain(t, "nope") == null
            && KeyChain.isKeyAlgorithmSupported("EC");
        b.append(" keyChain=").append(keyChain);
        ok = cleartext && provider && trusted && extensions && cert && keyChain;
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "nsc", e);
        b.append(" ").append(e);
        ok = false;
      }
      final boolean result = ok;
      new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> t.check(
          "network security config: cleartext policy, the AndroidNSSP trust manager (default SSLContext), X509TrustManagerExtensions, SslCertificate, KeyChain",
          result, b.toString()));
    }).start();
  }
}
