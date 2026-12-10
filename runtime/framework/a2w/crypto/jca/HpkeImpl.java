package a2w.crypto.jca;

import a2w.crypto.Hkdf;
import a2w.crypto.X25519;
import a2w.jdk.crypto.spec.GCMParameterSpec;
import a2w.jdk.crypto.spec.IvParameterSpec;
import a2w.jdk.crypto.spec.SecretKeySpec;
import a2w.jdk.sec.InvalidKeyException;
import a2w.jdk.security.PrivateKey;
import a2w.jdk.security.PublicKey;
import android.crypto.hpke.HpkeSpi;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;

/**
 * Conscrypt's HPKE (RFC 9180) for the "ConscryptHpke" services: DHKEM(X25519, HKDF-SHA256), HKDF-SHA256 and AES-128-GCM,
 * AES-256-GCM or ChaCha20-Poly1305. As on Android, only the base mode (no PSK, no sender key) is supported.
 */
public final class HpkeImpl implements HpkeSpi {
  private static final int KEM_ID = 0x0020, KDF_ID = 0x0001;
  private static final int MODE_BASE = 0;
  private static final String DIGEST = "SHA-256";
  private static final int NH = 32, N_SECRET = 32;

  private final String aead;
  private final int aeadId, nk, nn = 12;
  private byte[] key, baseNonce, exporterSecret, encapsulated;
  private long seq;
  private boolean sender, initialized;

  public HpkeImpl(String aead) {
    this.aead = aead;
    switch (aead) {
      case "AES_128_GCM": aeadId = 1; nk = 16; break;
      case "AES_256_GCM": aeadId = 2; nk = 32; break;
      default: aeadId = 3; nk = 32; break;
    }
  }

  // ------------------------------------------------------------------ RFC 9180's labeled KDF

  private static byte[] cat(byte[]... parts) {
    ByteArrayOutputStream o = new ByteArrayOutputStream();
    for (byte[] p : parts) if (p != null) o.write(p, 0, p.length);
    return o.toByteArray();
  }
  private static byte[] i2osp(int v, int n) {
    byte[] r = new byte[n];
    for (int i = n - 1; i >= 0; i--, v >>>= 8) r[i] = (byte) v;
    return r;
  }
  private static byte[] ascii(String s) { return s.getBytes(StandardCharsets.US_ASCII); }
  private static final byte[] V1 = ascii("HPKE-v1");

  private static byte[] labeledExtract(byte[] suite, byte[] salt, String label, byte[] ikm) {
    return Hkdf.extract(DIGEST, salt, cat(V1, suite, ascii(label), ikm));
  }
  private static byte[] labeledExpand(byte[] suite, byte[] prk, String label, byte[] info, int length) {
    return Hkdf.expand(DIGEST, prk, cat(i2osp(length, 2), V1, suite, ascii(label), info), length);
  }

  private static final byte[] KEM_SUITE = cat(ascii("KEM"), i2osp(KEM_ID, 2));

  private static byte[] extractAndExpand(byte[] dh, byte[] kemContext) {
    byte[] prk = labeledExtract(KEM_SUITE, new byte[0], "eae_prk", dh);
    return labeledExpand(KEM_SUITE, prk, "shared_secret", kemContext, N_SECRET);
  }

  /** DeriveKeyPair for X25519: the private key from a seed */
  static byte[] deriveKey(byte[] ikm) {
    byte[] prk = labeledExtract(KEM_SUITE, new byte[0], "dkp_prk", ikm);
    return labeledExpand(KEM_SUITE, prk, "sk", new byte[0], 32);
  }

  private void keySchedule(byte[] sharedSecret, byte[] info) {
    byte[] suite = cat(ascii("HPKE"), i2osp(KEM_ID, 2), i2osp(KDF_ID, 2), i2osp(aeadId, 2));
    byte[] pskIdHash = labeledExtract(suite, new byte[0], "psk_id_hash", new byte[0]);
    byte[] infoHash = labeledExtract(suite, new byte[0], "info_hash", info == null ? new byte[0] : info);
    byte[] context = cat(new byte[] {MODE_BASE}, pskIdHash, infoHash);
    byte[] secret = labeledExtract(suite, sharedSecret, "secret", new byte[0]);
    key = labeledExpand(suite, secret, "key", context, nk);
    baseNonce = labeledExpand(suite, secret, "base_nonce", context, nn);
    exporterSecret = labeledExpand(suite, secret, "exp", context, NH);
    seq = 0;
    initialized = true;
  }

  // ------------------------------------------------------------------ HpkeSpi

  private void checkMode(Object senderKey, byte[] psk, byte[] pskId) {
    if (initialized) throw new IllegalStateException("Already initialised");
    if (senderKey != null) throw new UnsupportedOperationException("Sender key not supported in Conscrypt");
    if (psk != null || pskId != null) throw new UnsupportedOperationException("PSK not supported in Conscrypt");
  }

  @Override public void engineInitSender(PublicKey recipientKey, byte[] info, PrivateKey senderKey, byte[] psk, byte[] pskId) throws InvalidKeyException {
    byte[] seed = new byte[32];
    new SecureRandom().nextBytes(seed);
    initSender(recipientKey, info, senderKey, psk, pskId, seed, false);
  }

  @Override public void engineInitSenderWithSeed(PublicKey recipientKey, byte[] info, PrivateKey senderKey, byte[] psk, byte[] pskId, byte[] seed)
      throws InvalidKeyException {
    if (seed == null) throw new NullPointerException("seed == null");
    initSender(recipientKey, info, senderKey, psk, pskId, seed, true);
  }

  private void initSender(PublicKey recipientKey, byte[] info, PrivateKey senderKey, byte[] psk, byte[] pskId, byte[] seed, boolean derive)
      throws InvalidKeyException {
    checkMode(senderKey, psk, pskId);
    if (recipientKey == null) throw new InvalidKeyException("null recipient key");
    byte[] pkR = Keys.xdhPublic(recipientKey).u;
    byte[] skE = derive ? deriveKey(seed) : seed;
    byte[] enc = X25519.publicKey(skE);
    byte[] dh = X25519.scalarMult(skE, pkR);
    if (X25519.isZero(dh)) throw new InvalidKeyException("Invalid recipient key");
    keySchedule(extractAndExpand(dh, cat(enc, pkR)), info);
    encapsulated = enc;
    sender = true;
  }

  @Override public void engineInitRecipient(byte[] encapsulated, PrivateKey recipientKey, byte[] info, PublicKey senderKey, byte[] psk, byte[] pskId)
      throws InvalidKeyException {
    checkMode(senderKey, psk, pskId);
    if (recipientKey == null) throw new InvalidKeyException("null recipient key");
    if (encapsulated == null || encapsulated.length != 32) throw new InvalidKeyException("Invalid encapsulated key");
    Keys.XdhPrivate skR = Keys.xdhPrivate(recipientKey);
    byte[] dh = X25519.scalarMult(skR.k, encapsulated);
    if (X25519.isZero(dh)) throw new InvalidKeyException("Invalid encapsulated key");
    keySchedule(extractAndExpand(dh, cat(encapsulated, skR.publicKey().u)), info);
    sender = false;
  }

  private byte[] nonce() {
    byte[] n = baseNonce.clone();
    for (int i = 0; i < 8; i++) n[nn - 1 - i] ^= (byte) (seq >>> (8 * i));
    return n;
  }

  private CipherImpl cipher(int mode) throws GeneralSecurityException {
    CipherImpl c;
    if (aeadId == 3) {
      c = new CipherImpl("CHACHA20", "POLY1305", "NoPadding");
      c.engineInit(mode, new SecretKeySpec(key, "ChaCha20"), new IvParameterSpec(nonce()), null);
    } else {
      c = new CipherImpl("AES", "GCM", "NoPadding");
      c.engineInit(mode, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce()), null);
    }
    return c;
  }

  @Override public byte[] engineSeal(byte[] plaintext, byte[] aad) {
    if (!initialized || !sender) throw new IllegalStateException("Internal error");
    if (plaintext == null) throw new NullPointerException("plaintext == null");
    try {
      CipherImpl c = cipher(1);
      if (aad != null) c.engineUpdateAAD(aad, 0, aad.length);
      byte[] ct = c.engineDoFinal(plaintext, 0, plaintext.length);
      seq++;
      return ct;
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException("Error while sealing", e);
    }
  }

  @Override public byte[] engineOpen(byte[] ciphertext, byte[] aad) throws GeneralSecurityException {
    if (!initialized || sender) throw new IllegalStateException("Internal error");
    if (ciphertext == null) throw new NullPointerException("ciphertext == null");
    CipherImpl c = cipher(2);
    if (aad != null) c.engineUpdateAAD(aad, 0, aad.length);
    byte[] pt;
    try {
      pt = c.engineDoFinal(ciphertext, 0, ciphertext.length);
    } catch (a2w.jdk.crypto.BadPaddingException | a2w.jdk.crypto.IllegalBlockSizeException e) {
      throw new a2w.jdk.crypto.AEADBadTagException("Error while opening");
    }
    seq++;
    return pt;
  }

  @Override public byte[] engineExport(int length, byte[] context) {
    if (!initialized) throw new IllegalStateException("Internal error");
    if (length < 0 || length > 255 * NH) throw new IllegalArgumentException("Export length (L) is out of range: " + length);
    byte[] suite = cat(ascii("HPKE"), i2osp(KEM_ID, 2), i2osp(KDF_ID, 2), i2osp(aeadId, 2));
    return labeledExpand(suite, exporterSecret, "sec", context == null ? new byte[0] : context, length);
  }

  @Override public byte[] getEncapsulated() {
    if (!initialized || !sender) throw new IllegalStateException("Internal error");
    return encapsulated.clone();
  }
}
