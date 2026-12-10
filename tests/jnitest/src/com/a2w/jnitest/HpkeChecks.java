package com.a2w.jnitest;

import android.crypto.hpke.HpkeSpi;
import android.crypto.hpke.XdhKeySpec;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Provider;
import java.security.Security;
import java.util.Arrays;
import javax.crypto.KeyAgreement;

/**
 * X25519 (Conscrypt's XDH key agreement, generator and factory, with XdhKeySpec) and HPKE through the "ConscryptHpke"
 * services' HpkeSpi (base mode; RFC 9180's first test vector).
 */
final class HpkeChecks {
  private HpkeChecks() {}

  static byte[] hex(String s) {
    byte[] b = new byte[s.length() / 2];
    for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(s.substring(2 * i, 2 * i + 2), 16);
    return b;
  }

  static void run(final MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean ok;
      try {
        KeyPairGenerator g = KeyPairGenerator.getInstance("XDH");
        KeyPair alice = g.generateKeyPair(), bob = g.generateKeyPair();
        KeyAgreement ka = KeyAgreement.getInstance("XDH");
        ka.init(alice.getPrivate());
        ka.doPhase(bob.getPublic(), true);
        byte[] s1 = ka.generateSecret();
        ka.init(bob.getPrivate());
        ka.doPhase(alice.getPublic(), true);
        boolean xdh = Arrays.equals(s1, ka.generateSecret()) && s1.length == 32 && ka.getProvider().getName().equals("AndroidOpenSSL");
        KeyFactory kf = KeyFactory.getInstance("XDH");
        XdhKeySpec raw = kf.getKeySpec(alice.getPublic(), XdhKeySpec.class);
        xdh &= kf.generatePublic(raw).equals(alice.getPublic()) && raw.getKey().length == 32;
        b.append(" xdh=").append(xdh);

        // RFC 9180 A.1: DHKEM(X25519, HKDF-SHA256), HKDF-SHA256, AES-128-GCM
        String suite = "DHKEM_X25519_HKDF_SHA256/HKDF_SHA256/AES_128_GCM";
        Provider p = null;
        for (Provider q : Security.getProviders()) if (q.getService("ConscryptHpke", suite) != null) { p = q; break; }
        HpkeSpi sender = (HpkeSpi) p.getService("ConscryptHpke", suite).newInstance(null);
        byte[] info = hex("4f6465206f6e2061204772656369616e2055726e");
        sender.engineInitSenderWithSeed(kf.generatePublic(new XdhKeySpec(hex("3948cfe0ad1ddb695d780e59077195da6c56506b027329794ab02bca80815c4d"))),
            info, null, null, null, hex("7268600d403fce431561aef583ee1613527cff655c1343f29812e66706df3234"));
        byte[] pt = hex("4265617574792069732074727574682c20747275746820626561757479"), aad = hex("436f756e742d30");
        byte[] ct = sender.engineSeal(pt, aad);
        boolean vector = Arrays.equals(sender.getEncapsulated(), hex("37fda3567bdbd628e88668c3c8d7e97d1d1253b6d4ea6d44c150f741f1bf4431"))
            && Arrays.equals(ct, hex("f938558b5d72f1a23810b4be2ab4f84331acc02fc97babc53a52ae8218a355a96d8770ac83d07bea87e13c512a"));
        HpkeSpi recipient = (HpkeSpi) p.getService("ConscryptHpke", suite).newInstance(null);
        recipient.engineInitRecipient(sender.getEncapsulated(), kf.generatePrivate(new XdhKeySpec(hex("4612c550263fc8ad58375df3f557aac531d26850903e55a9f23f21d8534e8ac8"))),
            info, null, null, null);
        vector &= Arrays.equals(recipient.engineOpen(ct, aad), pt)
            && Arrays.equals(recipient.engineExport(32, new byte[0]), hex("3853fe2b4035195a573ffc53856e77058e15d9ea064de3e59f4961d0095250ee"));
        b.append(" hpke=").append(vector);
        ok = xdh && vector;
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "hpke", e);
        b.append(" ").append(e);
        ok = false;
      }
      final boolean result = ok;
      new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> t.check(
          "X25519 and HPKE: XDH key agreement, generator and factory, the ConscryptHpke HpkeSpi (RFC 9180 vector)", result, b.toString()));
    }).start();
  }
}
