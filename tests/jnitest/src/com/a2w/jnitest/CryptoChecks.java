package com.a2w.jnitest;

import android.os.Handler;
import android.os.Looper;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.AccessController;
import java.security.DigestInputStream;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.PrivilegedActionException;
import java.security.PrivilegedExceptionAction;
import java.security.Provider;
import java.security.SecureRandom;
import java.security.SecureRandomSpi;
import java.security.Security;
import java.security.Signature;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.CipherInputStream;
import javax.crypto.CipherOutputStream;
import javax.crypto.KeyAgreement;
import javax.crypto.KeyGenerator;
import javax.crypto.Mac;
import javax.crypto.NullCipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * The JCA: the providers (AndroidOpenSSL, BC), digests, AES (GCM known answer, CBC through the cipher streams), HMAC
 * and PBKDF2 known answers, RSA and EC key generation with signatures, OAEP and ECDH, SecureRandom from the providers
 * and from an app's own SecureRandomSpi, BC by name for an app targeting API 19, AccessController.
 */
final class CryptoChecks {
  private CryptoChecks() {}

  static String hex(byte[] b) {
    StringBuilder s = new StringBuilder();
    for (byte x : b) s.append(String.format("%02x", x & 0xff));
    return s.toString();
  }
  static byte[] unhex(String s) {
    byte[] b = new byte[s.length() / 2];
    for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(s.substring(2 * i, 2 * i + 2), 16);
    return b;
  }

  /** a SecureRandomSpi of the app's own: counts up */
  static final class CountingSpi extends SecureRandomSpi {
    int n;
    @Override protected void engineSetSeed(byte[] seed) { n = seed.length; }
    @Override protected void engineNextBytes(byte[] bytes) { for (int i = 0; i < bytes.length; i++) bytes[i] = (byte) n++; }
    @Override protected byte[] engineGenerateSeed(int numBytes) { return new byte[numBytes]; }
  }
  static final class CountingRandom extends SecureRandom {
    CountingRandom() { super(new CountingSpi(), null); }
  }

  static void run(final MainActivity t) {
    new Thread(() -> {
      final StringBuilder b = new StringBuilder();
      boolean ok;
      try {
        Provider[] ps = Security.getProviders();
        java.util.List<String> names = new java.util.ArrayList<>();
        for (Provider p : ps) names.add(p.getName());
        // the network security config's provider first, then Conscrypt's, as on a device
        boolean providers = names.get(0).equals("AndroidNSSP") && names.get(1).equals("AndroidOpenSSL") && names.contains("BC") && names.contains("CertPathProvider");
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        boolean digest = hex(md.digest("abc".getBytes("UTF-8"))).equals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad")
            && md.getProvider().getName().equals("AndroidOpenSSL") && md.getDigestLength() == 32;
        DigestInputStream dis = new DigestInputStream(new ByteArrayInputStream("abc".getBytes("UTF-8")), MessageDigest.getInstance("MD5"));
        while (dis.read() != -1) { }
        digest &= hex(dis.getMessageDigest().digest()).equals("900150983cd24fb0d6963f7d28e17f72");
        b.append("providers=").append(providers).append(" digest=").append(digest);

        // AES-GCM, the GCM spec's test case 2
        Cipher gcm = Cipher.getInstance("AES/GCM/NoPadding");
        gcm.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(new byte[16], "AES"), new GCMParameterSpec(128, new byte[12]));
        boolean aesGcm = hex(gcm.doFinal(new byte[16])).equals("0388dace60b6a392f328c2b971b2fe78ab6e47d42cec13bdf53a67b21257bddf");
        // AES-CBC through the streams, with a generated key
        KeyGenerator kg = KeyGenerator.getInstance("AES");
        kg.init(256);
        SecretKey k = kg.generateKey();
        byte[] iv = new byte[16];
        new SecureRandom().nextBytes(iv);
        Cipher enc = Cipher.getInstance("AES/CBC/PKCS5Padding");
        enc.init(Cipher.ENCRYPT_MODE, k, new IvParameterSpec(iv));
        byte[] text = "The JCA in a browser: AES-256-CBC with PKCS#5 padding.".getBytes("UTF-8");
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        CipherOutputStream cos = new CipherOutputStream(bo, enc);
        cos.write(text, 0, 10);
        cos.write(text, 10, text.length - 10);
        cos.close();
        Cipher dec = Cipher.getInstance("AES/CBC/PKCS5Padding");
        dec.init(Cipher.DECRYPT_MODE, k, new IvParameterSpec(iv));
        CipherInputStream cis = new CipherInputStream(new ByteArrayInputStream(bo.toByteArray()), dec);
        ByteArrayOutputStream back = new ByteArrayOutputStream();
        byte[] buf = new byte[7];
        for (int n; (n = cis.read(buf)) != -1; ) back.write(buf, 0, n);
        cis.close();
        boolean aesCbc = k.getEncoded().length == 32 && bo.size() == 64 && Arrays.equals(back.toByteArray(), text);
        boolean nullCipher = Arrays.equals(new NullCipher().doFinal(text), text);
        b.append(" gcm=").append(aesGcm).append(" cbc=").append(aesCbc).append(" null=").append(nullCipher);

        // HMAC (RFC 4231 case 2), PBKDF2 (RFC 6070 case 2)
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec("Jefe".getBytes("UTF-8"), "HmacSHA256"));
        boolean hmac = hex(mac.doFinal("what do ya want for nothing?".getBytes("UTF-8")))
            .equals("5bdcc146bf60754e6a042426089575c75a003f089d2739839dec58b964ec3843");
        SecretKeyFactory f = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1");
        boolean pbkdf2 = hex(f.generateSecret(new PBEKeySpec("password".toCharArray(), "salt".getBytes("UTF-8"), 2, 160)).getEncoded())
            .equals("ea6c014dc72d6f8ccd1ed92ace1d41f0d8de8957");
        b.append(" hmac=").append(hmac).append(" pbkdf2=").append(pbkdf2);

        // RSA
        KeyPairGenerator rg = KeyPairGenerator.getInstance("RSA");
        rg.initialize(1024);
        KeyPair rk = rg.generateKeyPair();
        Signature s = Signature.getInstance("SHA256withRSA");
        s.initSign(rk.getPrivate());
        s.update(text);
        byte[] sig = s.sign();
        java.security.PublicKey pub = KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(rk.getPublic().getEncoded()));
        s.initVerify(pub);
        s.update(text);
        boolean rsaSig = sig.length == 128 && s.verify(sig);
        s.initVerify(pub);
        s.update(text, 1, text.length - 1);
        rsaSig &= !s.verify(sig);
        Cipher oaep = Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding");
        oaep.init(Cipher.ENCRYPT_MODE, pub);
        byte[] ct = oaep.doFinal(k.getEncoded());
        oaep.init(Cipher.DECRYPT_MODE, rk.getPrivate());
        boolean rsaOaep = Arrays.equals(oaep.doFinal(ct), k.getEncoded());
        b.append(" rsa=").append(rsaSig).append(" oaep=").append(rsaOaep);

        // EC
        KeyPairGenerator eg = KeyPairGenerator.getInstance("EC");
        eg.initialize(new ECGenParameterSpec("secp256r1"));
        KeyPair a = eg.generateKeyPair(), c = eg.generateKeyPair();
        Signature es = Signature.getInstance("SHA256withECDSA");
        es.initSign(a.getPrivate());
        es.update(text);
        byte[] esig = es.sign();
        es.initVerify(a.getPublic());
        es.update(text);
        boolean ecdsa = es.verify(esig);
        KeyAgreement ka = KeyAgreement.getInstance("ECDH");
        ka.init(a.getPrivate());
        ka.doPhase(c.getPublic(), true);
        byte[] s1 = ka.generateSecret();
        ka.init(c.getPrivate());
        ka.doPhase(a.getPublic(), true);
        boolean ecdh = s1.length == 32 && Arrays.equals(s1, ka.generateSecret());
        b.append(" ecdsa=").append(ecdsa).append(" ecdh=").append(ecdh);

        // SecureRandom: the provider's, an app Spi's (the linker rebases CountingRandom onto a Spi-backed SecureRandom)
        SecureRandom sr = SecureRandom.getInstance("SHA1PRNG");
        boolean random = sr.getProvider().getName().equals("AndroidOpenSSL") && sr.getAlgorithm().equals("SHA1PRNG");
        boolean noSuch = false;
        try { SecureRandom.getInstance("NoSuchPRNG"); } catch (NoSuchAlgorithmException e) { noSuch = true; }
        CountingRandom cr = new CountingRandom();
        byte[] four = new byte[4];
        cr.nextBytes(four);
        boolean spi = Arrays.equals(four, new byte[] {0, 1, 2, 3}) && cr.nextInt() == 0x04050607;
        b.append(" random=").append(random).append(" noSuch=").append(noSuch).append(" spi=").append(spi);

        // BC by name: allowed (with a warning) for an app targeting API 19
        Cipher bc = Cipher.getInstance("AES/CBC/PKCS5Padding", "BC");
        boolean bcOk = bc.getProvider().getName().equals("BC");
        boolean privileged = false;
        try {
          AccessController.doPrivileged((PrivilegedExceptionAction<Object>) () -> { throw new IOException("checked"); });
        } catch (PrivilegedActionException e) {
          privileged = e.getException() instanceof IOException && "checked".equals(e.getException().getMessage());
        }
        b.append(" bc=").append(bcOk).append(" privileged=").append(privileged);
        ok = providers && digest && aesGcm && aesCbc && nullCipher && hmac && pbkdf2 && rsaSig && rsaOaep && ecdsa && ecdh && random && noSuch
            && spi && bcOk && privileged;
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "crypto", e);
        b.append(" ").append(e);
        ok = false;
      }
      final boolean result = ok;
      new Handler(Looper.getMainLooper()).post(() -> t.check(
          "JCA crypto: providers, digests, AES-GCM/CBC and the cipher streams, HMAC, PBKDF2, RSA and EC signatures, OAEP, ECDH, "
              + "SecureRandom (an app's Spi), BC by name, AccessController", result, b.toString()));
    }).start();
  }
}
