package com.a2w.jnitest;

import android.security.KeyPairGeneratorSpec;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyInfo;
import android.security.keystore.KeyProperties;
import android.security.keystore.KeyProtection;
import java.math.BigInteger;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.Signature;
import java.security.cert.X509Certificate;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import javax.security.auth.x500.X500Principal;

/**
 * The Android Keystore: keys generated and imported under an alias, used through delayed provider selection (Cipher,
 * Signature, Mac pick AndroidKeyStoreBCWorkaround for them), their authorizations enforced, KeyInfo, the self-signed
 * certificate, and the legacy KeyPairGeneratorSpec.
 */
final class AndroidKeyStoreChecks {
  private AndroidKeyStoreChecks() {}

  static void run(final MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean ok;
      try {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        for (String a : Collections.list(ks.aliases())) ks.deleteEntry(a);
        byte[] data = "sign me".getBytes("UTF-8");

        // EC: generated, a handle without its material, signs through the workaround provider
        KeyPairGenerator kpg = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, "AndroidKeyStore");
        kpg.initialize(new KeyGenParameterSpec.Builder("ec", KeyProperties.PURPOSE_SIGN | KeyProperties.PURPOSE_VERIFY)
            .setDigests(KeyProperties.DIGEST_SHA256).build());
        KeyPair kp = kpg.generateKeyPair();
        Signature s = Signature.getInstance("SHA256withECDSA");
        s.initSign(kp.getPrivate());
        String signer = s.getProvider().getName();
        s.update(data);
        byte[] sig = s.sign();
        X509Certificate cert = (X509Certificate) ks.getCertificate("ec");
        s.initVerify(cert);
        s.update(data);
        boolean ec = s.verify(sig) && signer.equals("AndroidKeyStoreBCWorkaround") && kp.getPrivate().getEncoded() == null
            && cert.getSubjectX500Principal().getName().equals("CN=Fake") && Arrays.equals(cert.getPublicKey().getEncoded(), kp.getPublic().getEncoded());
        cert.verify(cert.getPublicKey());
        boolean refused;
        try {
          Signature.getInstance("SHA512withECDSA").initSign(kp.getPrivate());
          refused = false;
        } catch (java.security.InvalidKeyException e) {
          refused = true;
        }
        KeyInfo info = KeyFactory.getInstance("EC", "AndroidKeyStore").getKeySpec(kp.getPrivate(), KeyInfo.class);
        ec &= refused && info.getKeySize() == 256 && !info.isInsideSecureHardware() && info.getOrigin() == KeyProperties.ORIGIN_GENERATED;
        b.append(" ec=").append(ec);

        // AES-GCM: Keystore makes the IV and refuses the caller's
        KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        kg.init(new KeyGenParameterSpec.Builder("aes", KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        SecretKey aes = kg.generateKey();
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, aes);
        byte[] iv = c.getIV();
        byte[] ct = c.doFinal(data);
        c.init(Cipher.DECRYPT_MODE, aes, new GCMParameterSpec(128, iv));
        boolean gcm = Arrays.equals(c.doFinal(ct), data) && iv.length == 12 && c.getProvider().getName().equals("AndroidKeyStoreBCWorkaround");
        try {
          Cipher.getInstance("AES/GCM/NoPadding").init(Cipher.ENCRYPT_MODE, aes, new GCMParameterSpec(128, iv));
          gcm = false;
        } catch (java.security.InvalidAlgorithmParameterException e) {
          // caller-provided IV not permitted
        }
        KeyInfo ai = (KeyInfo) SecretKeyFactory.getInstance("AES", "AndroidKeyStore").getKeySpec(aes, KeyInfo.class);
        gcm &= ai.getKeySize() == 128 && ai.getBlockModes()[0].equals("GCM");
        b.append(" aes=").append(gcm);

        // RSA from the legacy spec; HMAC; an imported AES key
        KeyPairGenerator rkpg = KeyPairGenerator.getInstance("RSA", "AndroidKeyStore");
        rkpg.initialize(new KeyPairGeneratorSpec.Builder(t).setAlias("legacy").setKeySize(1024).setSubject(new X500Principal("CN=legacy"))
            .setSerialNumber(BigInteger.TEN).setStartDate(new Date(0)).setEndDate(new Date(4102444800000L)).build());
        KeyPair rsa = rkpg.generateKeyPair();
        Cipher rc = Cipher.getInstance("RSA/ECB/PKCS1Padding");
        rc.init(Cipher.ENCRYPT_MODE, rsa.getPublic());
        byte[] rct = rc.doFinal(data);
        rc.init(Cipher.DECRYPT_MODE, rsa.getPrivate());
        boolean legacy = Arrays.equals(rc.doFinal(rct), data) && ((X509Certificate) ks.getCertificate("legacy")).getSerialNumber().equals(BigInteger.TEN);
        kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, "AndroidKeyStore");
        kg.init(new KeyGenParameterSpec.Builder("mac", KeyProperties.PURPOSE_SIGN).build());
        Mac m = Mac.getInstance("HmacSHA256");
        m.init(kg.generateKey());
        legacy &= m.doFinal(data).length == 32;
        byte[] raw = new byte[16];
        ks.setEntry("imported", new KeyStore.SecretKeyEntry(new SecretKeySpec(raw, "AES")), new KeyProtection.Builder(KeyProperties.PURPOSE_ENCRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_ECB).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setRandomizedEncryptionRequired(false).build());
        Cipher ecb = Cipher.getInstance("AES/ECB/NoPadding");
        ecb.init(Cipher.ENCRYPT_MODE, ks.getKey("imported", null));
        Cipher plain = Cipher.getInstance("AES/ECB/NoPadding");
        plain.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(raw, "AES"));
        legacy &= Arrays.equals(ecb.doFinal(new byte[16]), plain.doFinal(new byte[16])) && plain.getProvider().getName().equals("AndroidOpenSSL");
        b.append(" rsa/hmac/import=").append(legacy);

        // the entries, read again by another KeyStore object
        KeyStore again = KeyStore.getInstance("AndroidKeyStore");
        again.load(null);
        again.deleteEntry("mac");
        boolean store = again.size() == 4 && again.isKeyEntry("aes") && !again.containsAlias("mac") && ks.getEntry("ec", null) instanceof KeyStore.PrivateKeyEntry;
        try {
          ks.store(null, null);
          store = false;
        } catch (UnsupportedOperationException e) {
          // can't be serialized
        }
        b.append(" store=").append(store);
        ok = ec && gcm && legacy && store;
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "androidkeystore", e);
        b.append(" ").append(e);
        ok = false;
      }
      final boolean result = ok;
      new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> t.check(
          "AndroidKeyStore: generated and imported keys, delayed provider selection, authorizations, KeyInfo, KeyPairGeneratorSpec",
          result, b.toString()));
    }).start();
  }
}
