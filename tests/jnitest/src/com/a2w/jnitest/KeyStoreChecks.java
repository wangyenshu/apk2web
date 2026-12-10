package com.a2w.jnitest;

import android.util.Base64;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.security.Key;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.util.Arrays;
import java.util.Collections;
import javax.crypto.Cipher;
import javax.crypto.EncryptedPrivateKeyInfo;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.PBEParameterSpec;

/**
 * Key stores: PKCS12 files from OpenSSL (its current and legacy encryption), a BKS file from Bouncy Castle, both
 * written back and read again (a file through KeyStore.Builder), AndroidCAStore; PBE ciphers and EncryptedPrivateKeyInfo.
 */
final class KeyStoreChecks {
  private KeyStoreChecks() {}

  /** a base64 asset (its # lines are comments) */
  static byte[] asset(MainActivity t, String name) throws Exception {
    StringBuilder sb = new StringBuilder();
    try (BufferedReader r = new BufferedReader(new InputStreamReader(t.getAssets().open(name)))) {
      for (String line; (line = r.readLine()) != null; ) if (!line.startsWith("#")) sb.append(line);
    }
    return Base64.decode(sb.toString(), Base64.DEFAULT);
  }

  /** the key signs what the chain's first certificate verifies */
  static boolean signs(PrivateKey key, Certificate cert) throws Exception {
    Signature s = Signature.getInstance("SHA256withECDSA");
    s.initSign(key);
    s.update(new byte[] {1, 2, 3});
    byte[] sig = s.sign();
    s.initVerify(cert.getPublicKey());
    s.update(new byte[] {1, 2, 3});
    return s.verify(sig);
  }

  static void run(final MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean ok;
      try {
        KeyStore modern = KeyStore.getInstance("PKCS12");
        modern.load(new ByteArrayInputStream(asset(t, "certs/leaf.p12.b64")), "secret".toCharArray());
        KeyStore legacy = KeyStore.getInstance("PKCS12");
        legacy.load(new ByteArrayInputStream(asset(t, "certs/legacy.p12.b64")), "secret".toCharArray());
        PrivateKey key = (PrivateKey) modern.getKey("leaf key", "secret".toCharArray());
        Certificate[] chain = modern.getCertificateChain("leaf key");
        boolean wrong = false;
        try {
          KeyStore.getInstance("PKCS12").load(new ByteArrayInputStream(asset(t, "certs/leaf.p12.b64")), "wrong".toCharArray());
        } catch (java.io.IOException e) {
          wrong = true;
        }
        boolean p12 = modern.getProvider().getName().equals("BC") && Collections.list(modern.aliases()).equals(Collections.singletonList("leaf key"))
            && chain.length == 2 && ((X509Certificate) chain[0]).getSubjectX500Principal().getName().startsWith("C=BR")
            && signs(key, chain[0]) && Arrays.equals(legacy.getKey("leaf legacy", null).getEncoded(), key.getEncoded()) && wrong;
        b.append("pkcs12=").append(p12);

        KeyStore bks = KeyStore.getInstance(KeyStore.getDefaultType());
        bks.load(new ByteArrayInputStream(asset(t, "certs/test.bks.b64")), "storepass".toCharArray());
        Key aes = bks.getKey("aes", "aespass".toCharArray());
        boolean unrecoverable = false;
        try { bks.getKey("leaf", "nope".toCharArray()); } catch (java.security.UnrecoverableKeyException e) { unrecoverable = true; }
        boolean bksOk = bks.getType().equals("BKS") && bks.size() == 3 && bks.isCertificateEntry("root") && bks.isKeyEntry("leaf")
            && Arrays.equals(bks.getKey("leaf", "keypass".toCharArray()).getEncoded(), key.getEncoded()) && unrecoverable
            && new String(aes.getEncoded(), "UTF-8").equals("0123456789abcdef") && bks.getCertificateChain("leaf").length == 2
            && bks.entryInstanceOf("root", KeyStore.TrustedCertificateEntry.class);
        b.append(" bks=").append(bksOk);

        // written back, and read again; a file's type found by probing it
        KeyStore mine = KeyStore.getInstance("PKCS12");
        mine.load(null, null);
        mine.setEntry("signer", new KeyStore.PrivateKeyEntry(key, chain), new KeyStore.PasswordProtection("pw".toCharArray()));
        mine.setCertificateEntry("ca", chain[1]);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        mine.store(out, "storepw".toCharArray());
        File f = new File(t.getCacheDir(), "mine.p12");
        try (FileOutputStream fo = new FileOutputStream(f)) { fo.write(out.toByteArray()); }
        KeyStore probed = KeyStore.Builder.newInstance("PKCS12", null, f, new KeyStore.PasswordProtection("storepw".toCharArray())).getKeyStore();
        KeyStore.PrivateKeyEntry entry = (KeyStore.PrivateKeyEntry) probed.getEntry("SIGNER", new KeyStore.PasswordProtection("pw".toCharArray()));
        ByteArrayOutputStream bout = new ByteArrayOutputStream();
        bks.setKeyEntry("added", new javax.crypto.spec.SecretKeySpec(new byte[24], "DESede"), "p".toCharArray(), null);
        bks.store(bout, "other".toCharArray());
        KeyStore bks2 = KeyStore.getInstance("BKS");
        bks2.load(new ByteArrayInputStream(bout.toByteArray()), "other".toCharArray());
        boolean written = probed.getType().equals("PKCS12") && entry.getCertificateChain().length == 2 && signs(entry.getPrivateKey(), entry.getCertificate())
            && probed.isCertificateEntry("ca") && bks2.size() == 4 && bks2.getKey("added", "p".toCharArray()).getEncoded().length == 24;
        b.append(" written=").append(written);

        KeyStore ca = KeyStore.getInstance("AndroidCAStore");
        ca.load(null, null);
        boolean caStore = ca.getProvider().getName().equals("HarmonyJSSE") && ca.size() == 0;
        b.append(" AndroidCAStore=").append(caStore);

        // PBE, and a private key encrypted with it
        byte[] salt = {1, 2, 3, 4, 5, 6, 7, 8};
        SecretKey pbeKey = SecretKeyFactory.getInstance("PBEWithHmacSHA256AndAES_256").generateSecret(new PBEKeySpec("hunter2".toCharArray()));
        Cipher c = Cipher.getInstance("PBEWithHmacSHA256AndAES_256");
        c.init(Cipher.ENCRYPT_MODE, pbeKey, new PBEParameterSpec(salt, 2048, new IvParameterSpec(new byte[16])));
        EncryptedPrivateKeyInfo epki = new EncryptedPrivateKeyInfo(c.getParameters(), c.doFinal(key.getEncoded()));
        EncryptedPrivateKeyInfo parsed = new EncryptedPrivateKeyInfo(epki.getEncoded());
        boolean pbe = parsed.getAlgName().equals("PBEWithHmacSHA256AndAES_256") && Arrays.equals(parsed.getKeySpec(pbeKey).getEncoded(), key.getEncoded());
        Cipher des = Cipher.getInstance("PBEWithSHA1AndDESede");
        SecretKey dk = SecretKeyFactory.getInstance("PBEWithSHA1AndDESede").generateSecret(new PBEKeySpec("smeg".toCharArray()));
        des.init(Cipher.ENCRYPT_MODE, dk, new PBEParameterSpec(new byte[] {0x0a, 0x58, (byte) 0xcf, 0x64, 0x53, 0x0d, (byte) 0x82, 0x3f}, 1));
        byte[] ct = des.doFinal("PKCS12".getBytes("UTF-8"));
        des.init(Cipher.DECRYPT_MODE, dk, des.getParameters());
        pbe &= new String(des.doFinal(ct), "UTF-8").equals("PKCS12") && des.getProvider().getName().equals("BC");
        b.append(" pbe=").append(pbe);
        ok = p12 && bksOk && written && caStore && pbe;
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "keystores", e);
        b.append(" ").append(e);
        ok = false;
      }
      final boolean result = ok;
      new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> t.check(
          "key stores: PKCS12 (OpenSSL's current and legacy files), BKS, written and read back, AndroidCAStore, PBE and EncryptedPrivateKeyInfo",
          result, b.toString()));
    }).start();
  }
}
