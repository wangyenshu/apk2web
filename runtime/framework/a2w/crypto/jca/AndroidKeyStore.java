package a2w.crypto.jca;

import a2w.crypto.Der;
import a2w.crypto.Ec;
import a2w.crypto.Rsa;
import a2w.jdk.NoSuchAlgorithmException;
import a2w.jdk.crypto.BadPaddingException;
import a2w.jdk.crypto.CipherSpi;
import a2w.jdk.crypto.IllegalBlockSizeException;
import a2w.jdk.crypto.KeyAgreementSpi;
import a2w.jdk.crypto.KeyGeneratorSpi;
import a2w.jdk.crypto.MacSpi;
import a2w.jdk.crypto.NoSuchPaddingException;
import a2w.jdk.crypto.SecretKey;
import a2w.jdk.crypto.SecretKeyFactorySpi;
import a2w.jdk.crypto.ShortBufferException;
import a2w.jdk.crypto.spec.GCMParameterSpec;
import a2w.jdk.crypto.spec.IvParameterSpec;
import a2w.jdk.crypto.spec.OAEPParameterSpec;
import a2w.jdk.crypto.spec.SecretKeySpec;
import a2w.jdk.javax.security.auth.x500.X500Principal;
import a2w.jdk.sec.InvalidAlgorithmParameterException;
import a2w.jdk.sec.InvalidKeyException;
import a2w.jdk.sec.Key;
import a2w.jdk.sec.spec.AlgorithmParameterSpec;
import a2w.jdk.sec.spec.InvalidKeySpecException;
import a2w.jdk.sec.spec.KeySpec;
import a2w.jdk.security.AlgorithmParameters;
import a2w.jdk.security.KeyFactorySpi;
import a2w.jdk.security.KeyPair;
import a2w.jdk.security.KeyPairGeneratorSpi;
import a2w.jdk.security.KeyStore;
import a2w.jdk.security.KeyStoreException;
import a2w.jdk.security.KeyStoreSpi;
import a2w.jdk.security.PrivateKey;
import a2w.jdk.security.ProviderException;
import a2w.jdk.security.PublicKey;
import a2w.jdk.security.SignatureException;
import a2w.jdk.security.SignatureSpi;
import a2w.jdk.security.UnrecoverableKeyException;
import a2w.jdk.security.cert.Certificate;
import a2w.jdk.security.cert.CertificateException;
import a2w.jdk.security.cert.X509Certificate;
import a2w.jdk.security.interfaces.ECKey;
import a2w.jdk.security.interfaces.RSAKey;
import a2w.jdk.security.spec.ECGenParameterSpec;
import a2w.jdk.security.spec.ECParameterSpec;
import a2w.jdk.security.spec.PKCS8EncodedKeySpec;
import a2w.jdk.security.spec.RSAKeyGenParameterSpec;
import a2w.jdk.security.spec.X509EncodedKeySpec;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyInfo;
import android.security.keystore.KeyProperties;
import android.security.keystore.KeyProtection;
import android.security.keystore2.AndroidKeyStoreECPrivateKey;
import android.security.keystore2.AndroidKeyStoreECPublicKey;
import android.security.keystore2.AndroidKeyStoreKey;
import android.security.keystore2.AndroidKeyStorePrivateKey;
import android.security.keystore2.AndroidKeyStorePublicKey;
import android.security.keystore2.AndroidKeyStoreRSAPrivateKey;
import android.security.keystore2.AndroidKeyStoreRSAPublicKey;
import android.security.keystore2.AndroidKeyStoreSecretKey;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * The Android Keystore, kept in the page: keys an app generates or imports under an alias, with the authorizations
 * their KeyGenParameterSpec or KeyProtection set (purposes, block modes, paddings, digests, randomized encryption,
 * validity dates, usage counts). Key material never leaves this class: the keys apps get are handles (getEncoded()
 * is null) that only the AndroidKeyStoreBCWorkaround provider's ciphers, signatures, MACs and key agreement accept,
 * through the engines' delayed provider selection. Software-backed: KeyInfo reports SECURITY_LEVEL_SOFTWARE.
 */
public final class AndroidKeyStore {
  private AndroidKeyStore() {}

  static final int KIND_KEY_PAIR = 1, KIND_SECRET = 2, KIND_TRUSTED = 3;

  /** an entry and its authorizations */
  static final class Entry {
    String alias;
    long created;
    int kind;
    String algorithm;      // RSA, EC, AES, HmacSHA256, DESede
    int keySize;
    byte[] material;       // PKCS#8, or the raw secret key
    byte[][] chain = new byte[0][];
    int purposes, origin = KeyProperties.ORIGIN_GENERATED;
    String[] blockModes = {}, encryptionPaddings = {}, signaturePaddings = {}, digests = {}, mgf1Digests = {};
    boolean randomizedEncryptionRequired = true, userAuthenticationRequired, userAuthValidWhileOnBody, unlockedDeviceRequired;
    boolean userPresenceRequired, userConfirmationRequired, invalidatedByBiometricEnrollment;
    int userAuthValiditySeconds, userAuthType, maxUsageCount = KeyProperties.UNRESTRICTED_USAGE_COUNT, remainingUses = -1;
    long validityStart = -1, originationEnd = -1, consumptionEnd = -1;
    transient Key key;   // the decoded material
  }

  // ------------------------------------------------------------------ storage

  private static Map<String, Entry> sEntries;

  private static File file() {
    String pkg;
    try {
      pkg = android.content.pm.ApplicationInfo.app().packageName;
    } catch (Throwable t) {
      pkg = "app";
    }
    return new File(System.getProperty("a2w.keystore.root", "/data/misc/keystore") + "/user_0/" + pkg);
  }

  static synchronized Map<String, Entry> entries() {
    if (sEntries != null) return sEntries;
    sEntries = new LinkedHashMap<>();
    File f = file();
    if (!f.isFile()) return sEntries;
    try (DataInputStream in = new DataInputStream(new java.io.BufferedInputStream(new java.io.FileInputStream(f)))) {
      if (in.readInt() != 1) return sEntries;
      int n = in.readInt();
      for (int i = 0; i < n; i++) {
        Entry e = new Entry();
        e.alias = in.readUTF();
        e.created = in.readLong();
        e.kind = in.readInt();
        e.algorithm = in.readUTF();
        e.keySize = in.readInt();
        e.material = bytes(in);
        e.chain = new byte[in.readInt()][];
        for (int j = 0; j < e.chain.length; j++) e.chain[j] = bytes(in);
        e.purposes = in.readInt();
        e.origin = in.readInt();
        e.blockModes = strings(in);
        e.encryptionPaddings = strings(in);
        e.signaturePaddings = strings(in);
        e.digests = strings(in);
        e.mgf1Digests = strings(in);
        int flags = in.readInt();
        e.randomizedEncryptionRequired = (flags & 1) != 0;
        e.userAuthenticationRequired = (flags & 2) != 0;
        e.userAuthValidWhileOnBody = (flags & 4) != 0;
        e.unlockedDeviceRequired = (flags & 8) != 0;
        e.userPresenceRequired = (flags & 16) != 0;
        e.userConfirmationRequired = (flags & 32) != 0;
        e.invalidatedByBiometricEnrollment = (flags & 64) != 0;
        e.userAuthValiditySeconds = in.readInt();
        e.userAuthType = in.readInt();
        e.maxUsageCount = in.readInt();
        e.remainingUses = in.readInt();
        e.validityStart = in.readLong();
        e.originationEnd = in.readLong();
        e.consumptionEnd = in.readLong();
        sEntries.put(e.alias, e);
      }
    } catch (IOException e) {
      android.util.Log.w("AndroidKeyStore", "Unable to read the key store: " + e);
    }
    return sEntries;
  }

  private static byte[] bytes(DataInputStream in) throws IOException {
    int n = in.readInt();
    if (n < 0) return null;
    byte[] b = new byte[n];
    in.readFully(b);
    return b;
  }
  private static String[] strings(DataInputStream in) throws IOException {
    String[] s = new String[in.readInt()];
    for (int i = 0; i < s.length; i++) s[i] = in.readUTF();
    return s;
  }

  static synchronized void save() {
    try {
      ByteArrayOutputStream b = new ByteArrayOutputStream();
      DataOutputStream out = new DataOutputStream(b);
      out.writeInt(1);
      out.writeInt(sEntries.size());
      for (Entry e : sEntries.values()) {
        out.writeUTF(e.alias);
        out.writeLong(e.created);
        out.writeInt(e.kind);
        out.writeUTF(e.algorithm == null ? "" : e.algorithm);
        out.writeInt(e.keySize);
        writeBytes(out, e.material);
        out.writeInt(e.chain.length);
        for (byte[] c : e.chain) writeBytes(out, c);
        out.writeInt(e.purposes);
        out.writeInt(e.origin);
        for (String[] s : new String[][] {e.blockModes, e.encryptionPaddings, e.signaturePaddings, e.digests, e.mgf1Digests}) {
          out.writeInt(s.length);
          for (String x : s) out.writeUTF(x);
        }
        out.writeInt((e.randomizedEncryptionRequired ? 1 : 0) | (e.userAuthenticationRequired ? 2 : 0) | (e.userAuthValidWhileOnBody ? 4 : 0)
            | (e.unlockedDeviceRequired ? 8 : 0) | (e.userPresenceRequired ? 16 : 0) | (e.userConfirmationRequired ? 32 : 0)
            | (e.invalidatedByBiometricEnrollment ? 64 : 0));
        out.writeInt(e.userAuthValiditySeconds);
        out.writeInt(e.userAuthType);
        out.writeInt(e.maxUsageCount);
        out.writeInt(e.remainingUses);
        out.writeLong(e.validityStart);
        out.writeLong(e.originationEnd);
        out.writeLong(e.consumptionEnd);
      }
      out.flush();
      File f = file();
      f.getParentFile().mkdirs();
      try (java.io.FileOutputStream o = new java.io.FileOutputStream(f)) {
        o.write(b.toByteArray());
      }
    } catch (IOException e) {
      throw new ProviderException("Unable to write the key store", e);
    }
  }
  private static void writeBytes(DataOutputStream out, byte[] b) throws IOException {
    if (b == null) {
      out.writeInt(-1);
      return;
    }
    out.writeInt(b.length);
    out.write(b);
  }

  static synchronized Entry entry(String alias) { return alias == null ? null : entries().get(alias); }

  static synchronized void put(Entry e) {
    entries().put(e.alias, e);
    save();
  }

  // ------------------------------------------------------------------ key handles

  static Key handle(Entry e) {
    if (e.kind == KIND_SECRET) return new AndroidKeyStoreSecretKey(e.alias, e.algorithm);
    PublicKey pub = publicKey(e);
    if (e.algorithm.equals("RSA")) return new AndroidKeyStoreRSAPrivateKey(e.alias, ((a2w.jdk.security.interfaces.RSAPublicKey) pub).getModulus());
    return new AndroidKeyStoreECPrivateKey(e.alias, ((a2w.jdk.security.interfaces.ECPublicKey) pub).getParams());
  }

  /** the entry's public key, as Keystore gives it (carrying the alias) */
  static PublicKey keystorePublicKey(Entry e) {
    PublicKey pub = publicKey(e);
    if (pub instanceof a2w.jdk.security.interfaces.RSAPublicKey) {
      a2w.jdk.security.interfaces.RSAPublicKey r = (a2w.jdk.security.interfaces.RSAPublicKey) pub;
      return new AndroidKeyStoreRSAPublicKey(e.alias, pub.getEncoded(), r.getModulus(), r.getPublicExponent());
    }
    a2w.jdk.security.interfaces.ECPublicKey c = (a2w.jdk.security.interfaces.ECPublicKey) pub;
    return new AndroidKeyStoreECPublicKey(e.alias, pub.getEncoded(), c.getParams(), c.getW());
  }

  static PublicKey publicKey(Entry e) {
    try {
      return Keys.decodePublic(((X509Certificate) certificate(e.chain[0])).getPublicKey().getEncoded());
    } catch (InvalidKeySpecException x) {
      throw new ProviderException("Corrupted key: " + x.getMessage());
    }
  }

  static Certificate certificate(byte[] der) {
    try {
      return new X509.Cert(der);
    } catch (CertificateException e) {
      throw new ProviderException("Corrupted certificate", e);
    }
  }

  /** the key material behind a handle, once its authorizations allow the operation */
  static Entry resolve(Key key) throws InvalidKeyException {
    if (!(key instanceof AndroidKeyStoreKey)) throw new InvalidKeyException("Unsupported key: " + (key == null ? null : key.getClass().getName()));
    Entry e = entry(((AndroidKeyStoreKey) key).getAlias());
    if (e == null || e.kind == KIND_TRUSTED) throw new InvalidKeyException("Keystore operation failed", new android.security.KeyStoreException(7, "Key not found"));
    if (e.key == null) {
      try {
        e.key = e.kind == KIND_SECRET ? new SecretKeySpec(e.material, keyAlgorithm(e)) : Keys.decodePrivate(e.material);
      } catch (InvalidKeySpecException x) {
        throw new InvalidKeyException("Keystore operation failed: " + x.getMessage());
      }
    }
    return e;
  }

  private static String keyAlgorithm(Entry e) { return e.algorithm.startsWith("Hmac") ? e.algorithm : e.algorithm; }

  /**
   * The checks Keystore makes when an operation begins: the operation, with its handle, waiting for the user's
   * authentication when the key needs it for every operation (BiometricPrompt's CryptoObject gives it).
   */
  static Op authorize(Entry e, int purpose, String blockMode, String padding, String digest) throws InvalidKeyException {
    if ((e.purposes & purpose) == 0) throw failed(e, "Incompatible purpose", -3);
    long now = System.currentTimeMillis();
    if (e.validityStart >= 0 && now < e.validityStart) throw new android.security.keystore.KeyNotYetValidException("Key not yet valid");
    boolean originating = purpose == KeyProperties.PURPOSE_ENCRYPT || purpose == KeyProperties.PURPOSE_SIGN;
    long end = originating ? e.originationEnd : e.consumptionEnd;
    if (end >= 0 && now > end) throw new android.security.keystore.KeyExpiredException("Key expired");
    if (blockMode != null && !contains(e.blockModes, blockMode)) throw failed(e, "Incompatible block mode", -8);
    if (padding != null) {
      String[] allowed = purpose == KeyProperties.PURPOSE_SIGN || purpose == KeyProperties.PURPOSE_VERIFY ? e.signaturePaddings : e.encryptionPaddings;
      if (!contains(allowed, padding)) throw failed(e, "Incompatible padding mode", -11);
    }
    if (digest != null && !contains(e.digests, digest)) throw failed(e, "Incompatible digest", -13);
    boolean perOperation = false;
    if (e.userAuthenticationRequired) {
      // a key bound to the lock screen: authenticated within its timeout, or for this operation (validity 0 or -1)
      if (!a2w.AuthService.available()) throw new android.security.keystore.UserNotAuthenticatedException("User not authenticated");
      if (e.userAuthValiditySeconds > 0) {
        if (!a2w.AuthService.authenticatedWithin(e.userAuthType, e.userAuthValiditySeconds)) {
          throw new android.security.keystore.UserNotAuthenticatedException("User not authenticated");
        }
      } else {
        perOperation = true;
      }
    }
    if (e.remainingUses == 0) throw new android.security.keystore.KeyPermanentlyInvalidatedException("Key usage count exhausted");
    if (e.remainingUses > 0) {
      e.remainingUses--;
      save();
    }
    return new Op(perOperation);
  }

  /**
   * A Keystore operation: its handle (the challenge an authentication is bound to: CryptoObject.getOpId), and whether
   * it still waits for the user's authentication, which finishing it then fails without (Keystore's
   * KEY_USER_NOT_AUTHENTICATED). Finishing ends it: the next use of the object begins another, as Keystore does.
   */
  static final class Op {
    private static final HashMap<Long, Op> WAITING = new HashMap<>();
    private static long sNext = 0x5b3c_9a1e_2d47_0001L;
    final long handle;
    final boolean perOperation;
    boolean waiting;
    Op(boolean perOperation) {
      synchronized (WAITING) {
        sNext = sNext * 6364136223846793005L + 1442695040888963407L;
        handle = sNext == 0 ? 1 : sNext;
        this.perOperation = waiting = perOperation;
        if (perOperation) WAITING.put(handle, this);
      }
    }
    /** the operation may finish (or a Keystore exception, -26: the key's user not authenticated) */
    void check() throws android.security.KeyStoreException {
      synchronized (WAITING) {
        if (waiting) throw new android.security.KeyStoreException(-26, "Key user not authenticated");
      }
    }
    /** the operation that follows this one, once it finished */
    Op next() {
      if (!perOperation) return this;
      synchronized (WAITING) { WAITING.remove(handle); }
      return new Op(true);
    }
  }

  /** the user authenticated for the operation with the handle (BiometricPrompt with a CryptoObject) */
  public static void authorizeOperation(long handle) {
    synchronized (Op.WAITING) {
      Op op = Op.WAITING.remove(handle);
      if (op != null) op.waiting = false;
    }
  }

  /** AndroidKeyStoreProvider.getKeyStoreOperationHandle: the handle of the Keystore operation a crypto object began */
  public static long operationHandle(Object crypto) {
    if (crypto == null) throw new NullPointerException();
    Object spi;
    if (crypto instanceof a2w.jdk.security.Signature) spi = ((a2w.jdk.security.Signature) crypto).getCurrentSpi();
    else if (crypto instanceof a2w.jdk.crypto.Mac) spi = ((a2w.jdk.crypto.Mac) crypto).getCurrentSpi();
    else if (crypto instanceof a2w.jdk.crypto.Cipher) spi = ((a2w.jdk.crypto.Cipher) crypto).getCurrentSpi();
    else if (crypto instanceof a2w.jdk.crypto.KeyAgreement) spi = ((a2w.jdk.crypto.KeyAgreement) crypto).getCurrentSpi();
    else throw new IllegalArgumentException("Unsupported crypto primitive: " + crypto + ". Supported: Signature, Mac, Cipher");
    if (spi == null) throw new IllegalStateException("Crypto primitive not initialized");
    Op op;
    if (spi instanceof KsCipher) op = ((KsCipher) spi).op;
    else if (spi instanceof KsSig) op = ((KsSig) spi).op;
    else if (spi instanceof KsMac) op = ((KsMac) spi).op;
    else if (spi instanceof KsEcdh) op = ((KsEcdh) spi).op;
    else throw new IllegalArgumentException("Crypto primitive not backed by Android Keystore: " + crypto + ", spi: " + spi);
    if (op == null) throw new IllegalStateException("Crypto primitive not initialized");
    return op.handle;
  }
  private static InvalidKeyException failed(Entry e, String why, int code) {
    return new InvalidKeyException("Keystore operation failed", new android.security.KeyStoreException(code, why));
  }
  static boolean contains(String[] a, String s) {
    for (String x : a) if (x.equalsIgnoreCase(s)) return true;
    return false;
  }

  // ------------------------------------------------------------------ certificates

  /**
   * the certificate Keystore makes for a generated key pair: self-signed when the key may sign with a digest (and,
   * for RSA, PKCS #1 padding), otherwise with a fake (zero) signature
   */
  static byte[] selfSignedCertificate(Entry e, PublicKey pub, PrivateKey priv, X500Principal subject, BigInteger serial, Date notBefore, Date notAfter) {
    boolean rsa = e.algorithm.equals("RSA");
    String digest = null;
    if ((e.purposes & KeyProperties.PURPOSE_SIGN) != 0 && (!rsa || contains(e.signaturePaddings, KeyProperties.SIGNATURE_PADDING_RSA_PKCS1))) {
      for (String d : new String[] {"SHA-256", "SHA-512", "SHA-384", "SHA-224", "SHA-1"}) if (contains(e.digests, d)) { digest = d; break; }
    }
    String sigAlg = (digest == null ? "SHA256" : digest.replace("-", "")) + (rsa ? "withRSA" : "withECDSA");
    String oid = null;
    for (Map.Entry<String, String> x : X509.SIG_ALGS.entrySet()) if (x.getValue().equals(sigAlg)) oid = x.getKey();
    byte[] algId = rsa ? Der.seq(Der.oid(oid), Der.nul()) : Der.seq(Der.oid(oid));
    int ku = 0;
    if ((e.purposes & (KeyProperties.PURPOSE_SIGN | KeyProperties.PURPOSE_VERIFY)) != 0) ku |= 0x80;   // digitalSignature
    if ((e.purposes & (KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT | KeyProperties.PURPOSE_WRAP_KEY)) != 0) ku |= 0x20 | 0x10;
    if ((e.purposes & KeyProperties.PURPOSE_AGREE_KEY) != 0) ku |= 0x08;
    byte[] exts = new byte[0];
    if (ku != 0) {
      byte[] bits = Der.tlv(Der.BIT_STRING, new byte[] {(byte) Integer.numberOfTrailingZeros(ku), (byte) ku});
      exts = Der.ctx(3, true, Der.seq(Der.seq(Der.oid("2.5.29.15"), Der.bool(true), Der.octets(bits))));
    }
    byte[] tbs = Der.seq(Der.ctx(0, true, Der.integer(2)), Der.integer(serial), algId, subject.getEncoded(),
        Der.seq(time(notBefore), time(notAfter)), subject.getEncoded(), pub.getEncoded(), exts);
    byte[] sig;
    try {
      if (digest != null) {
        Impls.Sig s = new Impls.Sig(digest, rsa, false);
        s.engineInitSign(priv);
        s.engineUpdate(tbs, 0, tbs.length);
        sig = s.engineSign();
      } else {
        sig = new byte[rsa ? (((a2w.jdk.security.interfaces.RSAPublicKey) pub).getModulus().bitLength() + 7) / 8 : 8];
      }
    } catch (InvalidKeyException | SignatureException x) {
      throw new ProviderException("Unable to sign the certificate", x);
    }
    return Der.seq(tbs, algId, Der.bits(sig));
  }

  static byte[] time(Date d) {
    java.util.Calendar c = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"));
    c.setTime(d);
    int y = c.get(java.util.Calendar.YEAR);
    String s = pad(c.get(java.util.Calendar.MONTH) + 1, 2) + pad(c.get(java.util.Calendar.DAY_OF_MONTH), 2) + pad(c.get(java.util.Calendar.HOUR_OF_DAY), 2)
        + pad(c.get(java.util.Calendar.MINUTE), 2) + pad(c.get(java.util.Calendar.SECOND), 2) + "Z";
    if (y >= 1950 && y < 2050) return Der.tlv(Der.UTC_TIME, ascii(pad(y % 100, 2) + s));
    return Der.tlv(Der.GENERALIZED_TIME, ascii(pad(y, 4) + s));
  }
  private static String pad(int v, int width) {
    String s = Integer.toString(v);
    while (s.length() < width) s = "0" + s;
    return s;
  }
  private static byte[] ascii(String s) {
    byte[] b = new byte[s.length()];
    for (int i = 0; i < b.length; i++) b[i] = (byte) s.charAt(i);
    return b;
  }

  // ------------------------------------------------------------------ the authorizations a spec sets

  static void applySpec(Entry e, KeyGenParameterSpec s) throws InvalidAlgorithmParameterException {
    e.purposes = s.getPurposes();
    e.blockModes = s.getBlockModes();
    e.encryptionPaddings = s.getEncryptionPaddings();
    e.signaturePaddings = s.getSignaturePaddings();
    e.digests = s.isDigestsSpecified() ? s.getDigests() : new String[0];
    e.mgf1Digests = s.isMgf1DigestsSpecified() ? s.getMgf1Digests().toArray(new String[0]) : new String[0];
    e.randomizedEncryptionRequired = s.isRandomizedEncryptionRequired();
    e.userAuthenticationRequired = s.isUserAuthenticationRequired();
    e.userAuthValiditySeconds = s.getUserAuthenticationValidityDurationSeconds();
    e.userAuthType = s.getUserAuthenticationType();
    e.userAuthValidWhileOnBody = s.isUserAuthenticationValidWhileOnBody();
    e.unlockedDeviceRequired = s.isUnlockedDeviceRequired();
    e.userPresenceRequired = s.isUserPresenceRequired();
    e.userConfirmationRequired = s.isUserConfirmationRequired();
    e.invalidatedByBiometricEnrollment = s.isInvalidatedByBiometricEnrollment();
    e.maxUsageCount = s.getMaxUsageCount();
    e.remainingUses = e.maxUsageCount == KeyProperties.UNRESTRICTED_USAGE_COUNT ? -1 : e.maxUsageCount;
    e.validityStart = s.getKeyValidityStart() == null ? -1 : s.getKeyValidityStart().getTime();
    e.originationEnd = s.getKeyValidityForOriginationEnd() == null ? -1 : s.getKeyValidityForOriginationEnd().getTime();
    e.consumptionEnd = s.getKeyValidityForConsumptionEnd() == null ? -1 : s.getKeyValidityForConsumptionEnd().getTime();
    checkUserAuth(e);
  }

  static void applyProtection(Entry e, KeyProtection p) throws KeyStoreException {
    e.purposes = p.getPurposes();
    e.blockModes = p.getBlockModes();
    e.encryptionPaddings = p.getEncryptionPaddings();
    e.signaturePaddings = p.getSignaturePaddings();
    e.digests = p.isDigestsSpecified() ? p.getDigests() : new String[0];
    e.mgf1Digests = p.isMgf1DigestsSpecified() ? p.getMgf1Digests().toArray(new String[0]) : new String[0];
    e.randomizedEncryptionRequired = p.isRandomizedEncryptionRequired();
    e.userAuthenticationRequired = p.isUserAuthenticationRequired();
    e.userAuthValiditySeconds = p.getUserAuthenticationValidityDurationSeconds();
    e.userAuthType = p.getUserAuthenticationType();
    e.userAuthValidWhileOnBody = p.isUserAuthenticationValidWhileOnBody();
    e.unlockedDeviceRequired = p.isUnlockedDeviceRequired();
    e.userPresenceRequired = p.isUserPresenceRequired();
    e.userConfirmationRequired = p.isUserConfirmationRequired();
    e.invalidatedByBiometricEnrollment = p.isInvalidatedByBiometricEnrollment();
    e.maxUsageCount = p.getMaxUsageCount();
    e.remainingUses = e.maxUsageCount == KeyProperties.UNRESTRICTED_USAGE_COUNT ? -1 : e.maxUsageCount;
    e.validityStart = p.getKeyValidityStart() == null ? -1 : p.getKeyValidityStart().getTime();
    e.originationEnd = p.getKeyValidityForOriginationEnd() == null ? -1 : p.getKeyValidityForOriginationEnd().getTime();
    e.consumptionEnd = p.getKeyValidityForConsumptionEnd() == null ? -1 : p.getKeyValidityForConsumptionEnd().getTime();
    e.origin = KeyProperties.ORIGIN_IMPORTED;
    try {
      checkUserAuth(e);
    } catch (InvalidAlgorithmParameterException x) {
      throw new KeyStoreException(x.getMessage(), x.getCause());
    }
  }

  /** without a secure lock screen (android.security.GateKeeper), keys that require user authentication can't be made */
  private static void checkUserAuth(Entry e) throws InvalidAlgorithmParameterException { checkUserAuth(e.userAuthenticationRequired); }
  private static void checkUserAuth(boolean required) throws InvalidAlgorithmParameterException {
    if (required && android.security.GateKeeper.getSecureUserId() == android.security.GateKeeper.INVALID_SECURE_USER_ID) {
      throw new InvalidAlgorithmParameterException(
          new IllegalStateException("Secure lock screen must be enabled to create keys requiring user authentication"));
    }
  }

  static KeyInfo keyInfo(Entry e) {
    return new KeyInfo(e.alias, false, e.origin, e.keySize, date(e.validityStart), date(e.originationEnd), date(e.consumptionEnd), e.purposes,
        e.encryptionPaddings, e.signaturePaddings, e.digests, e.blockModes, e.userAuthenticationRequired, e.userAuthValiditySeconds,
        e.userAuthType, false, e.userAuthValidWhileOnBody, e.unlockedDeviceRequired, e.userPresenceRequired, e.invalidatedByBiometricEnrollment,
        e.userConfirmationRequired, KeyProperties.SECURITY_LEVEL_SOFTWARE, e.remainingUses < 0 ? KeyProperties.UNRESTRICTED_USAGE_COUNT : e.remainingUses);
  }
  private static Date date(long t) { return t < 0 ? null : new Date(t); }

  // ------------------------------------------------------------------ the KeyStore

  public static final class Spi extends KeyStoreSpi {
    public Key engineGetKey(String alias, char[] password) throws NoSuchAlgorithmException, UnrecoverableKeyException {
      Entry e = entry(alias);
      return e == null || e.kind == KIND_TRUSTED ? null : handle(e);
    }
    public Certificate[] engineGetCertificateChain(String alias) {
      Entry e = entry(alias);
      if (e == null || e.kind != KIND_KEY_PAIR) return null;
      Certificate[] r = new Certificate[e.chain.length];
      for (int i = 0; i < r.length; i++) r[i] = certificate(e.chain[i]);
      return r;
    }
    public Certificate engineGetCertificate(String alias) {
      Entry e = entry(alias);
      if (e == null || e.chain.length == 0) return null;
      return certificate(e.chain[0]);
    }
    public Date engineGetCreationDate(String alias) {
      Entry e = entry(alias);
      return e == null ? null : new Date(e.created);
    }
    public void engineSetKeyEntry(String alias, Key key, char[] password, Certificate[] chain) throws KeyStoreException {
      if (password != null && password.length > 0) throw new KeyStoreException("entries cannot be protected with passwords");
      if (key instanceof PrivateKey) setPrivateKeyEntry(alias, (PrivateKey) key, chain, null);
      else if (key instanceof SecretKey) setSecretKeyEntry(alias, (SecretKey) key, null);
      else throw new KeyStoreException("Only PrivateKey and SecretKey are supported");
    }
    public void engineSetKeyEntry(String alias, byte[] key, Certificate[] chain) throws KeyStoreException {
      throw new KeyStoreException("Operation not supported because key encoding is unknown");
    }
    public void engineSetCertificateEntry(String alias, Certificate cert) throws KeyStoreException {
      if (cert == null) throw new NullPointerException("cert == null");
      Entry old = entry(alias);
      if (old != null && old.kind != KIND_TRUSTED) {
        if (old.kind == KIND_KEY_PAIR) {
          // replaces the key's certificate
          try {
            old.chain = new byte[][] {cert.getEncoded()};
          } catch (CertificateException e) {
            throw new KeyStoreException(e);
          }
          put(old);
          return;
        }
        throw new KeyStoreException("Entry exists and is not a trusted certificate");
      }
      Entry e = new Entry();
      e.alias = alias;
      e.created = System.currentTimeMillis();
      e.kind = KIND_TRUSTED;
      e.algorithm = "";
      try {
        e.chain = new byte[][] {cert.getEncoded()};
      } catch (CertificateException x) {
        throw new KeyStoreException(x);
      }
      put(e);
    }
    public void engineDeleteEntry(String alias) throws KeyStoreException {
      synchronized (AndroidKeyStore.class) {
        if (entries().remove(alias) != null) save();
      }
    }
    public Enumeration<String> engineAliases() {
      synchronized (AndroidKeyStore.class) {
        return Collections.enumeration(new ArrayList<>(entries().keySet()));
      }
    }
    public boolean engineContainsAlias(String alias) { return entry(alias) != null; }
    public int engineSize() { synchronized (AndroidKeyStore.class) { return entries().size(); } }
    public boolean engineIsKeyEntry(String alias) { Entry e = entry(alias); return e != null && e.kind != KIND_TRUSTED; }
    public boolean engineIsCertificateEntry(String alias) { Entry e = entry(alias); return e != null && e.kind == KIND_TRUSTED; }
    public String engineGetCertificateAlias(Certificate cert) {
      if (cert == null) return null;
      byte[] enc;
      try {
        enc = cert.getEncoded();
      } catch (CertificateException e) {
        return null;
      }
      synchronized (AndroidKeyStore.class) {
        for (Entry e : entries().values()) if (e.kind == KIND_KEY_PAIR && e.chain.length > 0 && Arrays.equals(e.chain[0], enc)) return e.alias;
        for (Entry e : entries().values()) if (e.kind == KIND_TRUSTED && Arrays.equals(e.chain[0], enc)) return e.alias;
      }
      return null;
    }
    public void engineStore(OutputStream stream, char[] password) { throw new UnsupportedOperationException("Can not serialize AndroidKeyStore to OutputStream"); }
    public void engineLoad(InputStream stream, char[] password) throws IOException {
      if (stream != null) throw new IllegalArgumentException("InputStream not supported");
      if (password != null) throw new IllegalArgumentException("password not supported");
    }
    public void engineLoad(KeyStore.LoadStoreParameter param) throws IOException {
      if (param != null && !(param.getClass().getName().equals("android.security.keystore2.AndroidKeyStoreLoadStoreParameter"))) {
        throw new IllegalArgumentException("Unsupported param type: " + param.getClass());
      }
    }

    public KeyStore.Entry engineGetEntry(String alias, KeyStore.ProtectionParameter protParam) throws KeyStoreException {
      Entry e = entry(alias);
      if (e == null) return null;
      if (e.kind == KIND_TRUSTED) return new KeyStore.TrustedCertificateEntry(certificate(e.chain[0]));
      if (e.kind == KIND_SECRET) return new KeyStore.SecretKeyEntry((SecretKey) handle(e));
      return new KeyStore.PrivateKeyEntry((PrivateKey) handle(e), engineGetCertificateChain(alias));
    }

    public void engineSetEntry(String alias, KeyStore.Entry entry, KeyStore.ProtectionParameter param) throws KeyStoreException {
      if (entry == null) throw new KeyStoreException("entry == null");
      if (entry instanceof KeyStore.TrustedCertificateEntry) {
        engineSetCertificateEntry(alias, ((KeyStore.TrustedCertificateEntry) entry).getTrustedCertificate());
        return;
      }
      if (entry instanceof android.security.keystore.WrappedKeyEntry) {
        if (param != null) throw new KeyStoreException("Protection parameters are specified inside wrapped keys");
        importWrapped(alias, (android.security.keystore.WrappedKeyEntry) entry);
        return;
      }
      if (param != null && !(param instanceof KeyProtection)) {
        throw new KeyStoreException("Unsupported protection parameter class:" + param.getClass().getName() + ". Supported: " + KeyProtection.class.getName());
      }
      if (entry instanceof KeyStore.PrivateKeyEntry) {
        KeyStore.PrivateKeyEntry p = (KeyStore.PrivateKeyEntry) entry;
        setPrivateKeyEntry(alias, p.getPrivateKey(), p.getCertificateChain(), (KeyProtection) param);
      } else if (entry instanceof KeyStore.SecretKeyEntry) {
        setSecretKeyEntry(alias, ((KeyStore.SecretKeyEntry) entry).getSecretKey(), (KeyProtection) param);
      } else {
        throw new KeyStoreException("Entry must be a PrivateKeyEntry, SecretKeyEntry or TrustedCertificateEntry; was " + entry);
      }
    }

    private void setPrivateKeyEntry(String alias, PrivateKey key, Certificate[] chain, KeyProtection param) throws KeyStoreException {
      if (chain == null || chain.length == 0) throw new KeyStoreException("Must provide at least one certificate");
      byte[][] encodedChain = new byte[chain.length][];
      for (int i = 0; i < chain.length; i++) {
        if (!"X.509".equals(chain[i].getType())) throw new KeyStoreException("Certificates must be in X.509 format: invalid cert #" + i);
        try {
          encodedChain[i] = chain[i].getEncoded();
        } catch (CertificateException e) {
          throw new KeyStoreException("Failed to encode certificate #" + i, e);
        }
      }
      if (key instanceof AndroidKeyStorePrivateKey) {
        // an existing keystore key: only its certificate chain changes
        Entry e = entry(((AndroidKeyStoreKey) key).getAlias());
        if (e == null) throw new KeyStoreException("Key not found");
        if (!e.alias.equals(alias)) throw new KeyStoreException("Can only replace keys with same alias: " + alias + " != " + e.alias);
        if (param != null) throw new KeyStoreException("Modifying KeyStore-backed key using protection parameters not supported");
        e.chain = encodedChain;
        put(e);
        return;
      }
      String format = key.getFormat();
      byte[] pkcs8 = key.getEncoded();
      if (format == null || !format.equals("PKCS#8") || pkcs8 == null) {
        throw new KeyStoreException("Unsupported private key export format: " + format + ". Only private keys which export their key material in PKCS#8 format are supported.");
      }
      String alg = key.getAlgorithm();
      if (!alg.equalsIgnoreCase("RSA") && !alg.equalsIgnoreCase("EC")) throw new KeyStoreException("Unsupported key algorithm: " + alg);
      Entry e = new Entry();
      e.alias = alias;
      e.created = System.currentTimeMillis();
      e.kind = KIND_KEY_PAIR;
      e.algorithm = alg.toUpperCase(Locale.ENGLISH);
      e.material = pkcs8;
      e.chain = encodedChain;
      try {
        PrivateKey decoded = Keys.decodePrivate(pkcs8);
        e.keySize = decoded instanceof a2w.jdk.security.interfaces.RSAKey ? ((a2w.jdk.security.interfaces.RSAKey) decoded).getModulus().bitLength()
            : ((a2w.jdk.security.interfaces.ECKey) decoded).getParams().getCurve().getField().getFieldSize();
      } catch (InvalidKeySpecException x) {
        throw new KeyStoreException("Failed to import private key", x);
      }
      if (param == null) {
        // as Keystore imports a key without protection parameters: every purpose, digest and padding
        e.purposes = KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT | KeyProperties.PURPOSE_SIGN | KeyProperties.PURPOSE_VERIFY;
        e.digests = new String[] {KeyProperties.DIGEST_NONE, KeyProperties.DIGEST_MD5, KeyProperties.DIGEST_SHA1, KeyProperties.DIGEST_SHA224,
            KeyProperties.DIGEST_SHA256, KeyProperties.DIGEST_SHA384, KeyProperties.DIGEST_SHA512};
        e.encryptionPaddings = new String[] {KeyProperties.ENCRYPTION_PADDING_NONE, KeyProperties.ENCRYPTION_PADDING_RSA_PKCS1,
            KeyProperties.ENCRYPTION_PADDING_RSA_OAEP};
        e.signaturePaddings = new String[] {KeyProperties.SIGNATURE_PADDING_RSA_PKCS1, KeyProperties.SIGNATURE_PADDING_RSA_PSS};
        e.randomizedEncryptionRequired = false;
        e.origin = KeyProperties.ORIGIN_IMPORTED;
      } else {
        applyProtection(e, param);
      }
      put(e);
    }

    private void setSecretKeyEntry(String alias, SecretKey key, KeyProtection param) throws KeyStoreException {
      if (key instanceof AndroidKeyStoreSecretKey) {
        Entry e = entry(((AndroidKeyStoreKey) key).getAlias());
        if (e == null || !e.alias.equals(alias)) throw new KeyStoreException("Can only replace keys with same alias: " + alias);
        if (param != null) throw new KeyStoreException("Modifying KeyStore-backed key using protection parameters not supported");
        return;
      }
      if (param == null) throw new KeyStoreException("Protection parameters must be specified when importing a symmetric key");
      String format = key.getFormat();
      byte[] raw = key.getEncoded();
      if (format == null || !format.equals("RAW") || raw == null) {
        throw new KeyStoreException("Cannot import a secret key which does not export its key material in RAW format");
      }
      String alg = canonicalSecret(key.getAlgorithm());
      if (alg == null) throw new KeyStoreException("Unsupported secret key algorithm: " + key.getAlgorithm());
      Entry e = new Entry();
      e.alias = alias;
      e.created = System.currentTimeMillis();
      e.kind = KIND_SECRET;
      e.algorithm = alg;
      e.material = raw.clone();
      e.keySize = raw.length * 8;
      applyProtection(e, param);
      if (alg.startsWith("Hmac")) {
        String digest = hmacDigest(alg);
        if (e.digests.length == 0) e.digests = new String[] {digest};
        else if (e.digests.length != 1 || !e.digests[0].equalsIgnoreCase(digest)) {
          throw new KeyStoreException("Unsupported digests specification: " + Arrays.toString(e.digests) + ". Only " + digest + " supported for HMAC key algorithm " + alg);
        }
      }
      put(e);
    }
  }

  // ------------------------------------------------------------------ secure key import

  /**
   * a key wrapped for this device (KeyMint's SecureKeyWrapper): its transport key encrypted with the wrapping key (RSA
   * OAEP; the masking key is zero), the key material encrypted with the transport key (AES-256-GCM, the key description
   * as additional data), imported with the description's AuthorizationList
   */
  static void importWrapped(String alias, android.security.keystore.WrappedKeyEntry w) throws KeyStoreException {
    Entry wrapping = entry(w.getWrappingKeyAlias());
    if (wrapping == null || wrapping.kind != KIND_KEY_PAIR || !wrapping.algorithm.equals("RSA")) {
      throw new KeyStoreException("Failed to import wrapped key. Keystore error code: " + android.system.keystore2.ResponseCode.KEY_NOT_FOUND);
    }
    byte[] material;
    Der.Value description;
    try {
      Der.Value wrapper = Der.read(w.getWrappedKeyBytes());
      List<Der.Value> f = wrapper.children();
      if (f.size() != 6 || f.get(0).intValue() != 0) throw new IOException("Unsupported wrapper");
      byte[] encryptedTransportKey = f.get(1).octets(), iv = f.get(2).octets(), encryptedKey = f.get(4).octets(), tag = f.get(5).octets();
      description = f.get(3);
      // the transport key, with the wrapping key (which must be authorized to wrap)
      if ((wrapping.purposes & KeyProperties.PURPOSE_WRAP_KEY) == 0) throw failed(wrapping, "Incompatible purpose", -3);
      AlgorithmParameterSpec spec = w.getAlgorithmParameterSpec();
      String transformation = w.getTransformation() == null ? "RSA/ECB/OAEPPadding" : w.getTransformation();
      String[] t = transformation.split("/");
      if (!t[0].equalsIgnoreCase("RSA") || t.length != 3 || !t[2].toUpperCase(Locale.ENGLISH).startsWith("OAEP")) {
        throw new KeyStoreException("Unsupported wrapping transformation: " + transformation);
      }
      String digest = spec instanceof OAEPParameterSpec ? Impls.digestName(((OAEPParameterSpec) spec).getDigestAlgorithm()) : "SHA-1";
      if (!contains(wrapping.encryptionPaddings, KeyProperties.ENCRYPTION_PADDING_RSA_OAEP)) throw failed(wrapping, "Incompatible padding mode", -11);
      if (!contains(wrapping.digests, digest)) throw failed(wrapping, "Incompatible digest", -13);
      resolve(new AndroidKeyStoreRSAPrivateKey(wrapping.alias, null));
      CipherImpl rsa = new CipherImpl("RSA", "ECB", "OAEPPadding");
      rsa.engineInit(a2w.jdk.crypto.Cipher.DECRYPT_MODE, wrapping.key, new OAEPParameterSpec(digest, "MGF1",
          new a2w.jdk.security.spec.MGF1ParameterSpec("SHA-1"), a2w.jdk.crypto.spec.PSource.PSpecified.DEFAULT), null);
      byte[] transportKey = rsa.engineDoFinal(encryptedTransportKey, 0, encryptedTransportKey.length);
      if (transportKey.length != 32) throw new IOException("The transport key must be an AES-256 key");
      // XOR the masking key (zero)
      CipherImpl gcm = new CipherImpl("AES", "GCM", "NoPadding");
      gcm.engineInit(a2w.jdk.crypto.Cipher.DECRYPT_MODE, new SecretKeySpec(transportKey, "AES"), new GCMParameterSpec(tag.length * 8, iv), null);
      byte[] aad = description.encoded();
      gcm.engineUpdateAAD(aad, 0, aad.length);
      byte[] in = new byte[encryptedKey.length + tag.length];
      System.arraycopy(encryptedKey, 0, in, 0, encryptedKey.length);
      System.arraycopy(tag, 0, in, encryptedKey.length, tag.length);
      material = gcm.engineDoFinal(in, 0, in.length);
    } catch (KeyStoreException e) {
      throw e;
    } catch (InvalidKeyException e) {
      throw new KeyStoreException("Failed to import wrapped key", e);
    } catch (Exception e) {
      throw new KeyStoreException("Failed to import wrapped key. Keystore error code: " + android.hardware.security.keymint.ErrorCode.VERIFICATION_FAILED, e);
    }
    Entry e = new Entry();
    e.alias = alias;
    e.created = System.currentTimeMillis();
    e.origin = KeyProperties.ORIGIN_SECURELY_IMPORTED;
    try {
      int format = description.child(0).intValue();
      authorizations(e, description.child(1));
      if (e.kind == KIND_SECRET) {
        if (format != android.hardware.security.keymint.KeyFormat.RAW) throw new IOException("Secret keys are imported RAW");
        e.material = material;
        e.keySize = material.length * 8;
        if (e.algorithm.equals("DESede")) e.keySize = 168;
      } else {
        if (format != android.hardware.security.keymint.KeyFormat.PKCS8) throw new IOException("Private keys are imported as PKCS#8");
        PrivateKey k = Keys.decodePrivate(material);
        e.material = k.getEncoded();
        PublicKey pub;
        if (k instanceof a2w.jdk.security.interfaces.RSAPrivateCrtKey) {
          a2w.jdk.security.interfaces.RSAPrivateCrtKey r = (a2w.jdk.security.interfaces.RSAPrivateCrtKey) k;
          pub = new Keys.RsaPublic(r.getModulus(), r.getPublicExponent());
          e.keySize = r.getModulus().bitLength();
        } else if (k instanceof Keys.EcPrivate) {
          pub = ((Keys.EcPrivate) k).publicKey();
          e.keySize = ((a2w.jdk.security.interfaces.ECKey) k).getParams().getCurve().getField().getFieldSize();
        } else {
          throw new IOException("Unsupported private key");
        }
        if (!e.algorithm.equals(k.getAlgorithm())) throw new IOException("The key is not the description's algorithm");
        e.chain = new byte[][] {selfSignedCertificate(e, pub, k, new X500Principal("CN=Fake"), BigInteger.ONE, new Date(0), new Date(2461449600000L))};
      }
    } catch (IOException | InvalidKeySpecException | RuntimeException x) {
      throw new KeyStoreException("Failed to import wrapped key. Keystore error code: " + android.hardware.security.keymint.ErrorCode.INVALID_ARGUMENT, x);
    }
    put(e);
  }

  /** a KeyMint AuthorizationList: the algorithm, purposes, modes and limits a key description sets */
  private static void authorizations(Entry e, Der.Value list) throws IOException {
    List<String> blockModes = new ArrayList<>(), encPaddings = new ArrayList<>(), sigPaddings = new ArrayList<>(), digests = new ArrayList<>(), mgf = new ArrayList<>();
    int algorithm = -1;
    boolean noAuthRequired = false;
    e.randomizedEncryptionRequired = true;
    for (Der.Value v : list.children()) {
      if ((v.tag & 0xc0) != 0x80) continue;
      Der.Value x = v.child(0);
      switch (v.number) {
        case 1: for (Der.Value i : x.children()) e.purposes |= KeyProperties.Purpose.fromKeymaster(i.intValue()); break;
        case 2: algorithm = x.intValue(); break;
        case 3: e.keySize = x.intValue(); break;
        case 4: for (Der.Value i : x.children()) blockModes.add(KeyProperties.BlockMode.fromKeymaster(i.intValue())); break;
        case 5: for (Der.Value i : x.children()) digests.add(KeyProperties.Digest.fromKeymaster(i.intValue())); break;
        case 6:
          for (Der.Value i : x.children()) {
            int pad = i.intValue();
            if (pad == android.hardware.security.keymint.PaddingMode.RSA_PSS || pad == android.hardware.security.keymint.PaddingMode.RSA_PKCS1_1_5_SIGN) {
              sigPaddings.add(KeyProperties.SignaturePadding.fromKeymaster(pad));
            } else {
              encPaddings.add(KeyProperties.EncryptionPadding.fromKeymaster(pad));
            }
          }
          break;
        case 7: e.randomizedEncryptionRequired = false; break;   // CALLER_NONCE
        case 203: for (Der.Value i : x.children()) mgf.add(KeyProperties.Digest.fromKeymaster(i.intValue())); break;
        case 400: e.validityStart = x.integer().longValue(); break;
        case 401: e.originationEnd = x.integer().longValue(); break;
        case 402: e.consumptionEnd = x.integer().longValue(); break;
        case 405: e.maxUsageCount = x.intValue(); e.remainingUses = e.maxUsageCount; break;
        case 503: noAuthRequired = true; break;
        case 504: e.userAuthType = x.intValue(); break;
        case 505: e.userAuthValiditySeconds = x.intValue(); break;
        case 506: e.userAuthValidWhileOnBody = true; break;
        case 507: e.userPresenceRequired = true; break;
        case 508: e.userConfirmationRequired = true; break;
        case 509: e.unlockedDeviceRequired = true; break;
        default: break;
      }
    }
    if (algorithm == android.hardware.security.keymint.Algorithm.RSA || algorithm == android.hardware.security.keymint.Algorithm.EC) {
      e.kind = KIND_KEY_PAIR;
      e.algorithm = KeyProperties.KeyAlgorithm.fromKeymasterAsymmetricKeyAlgorithm(algorithm);
    } else if (algorithm == android.hardware.security.keymint.Algorithm.HMAC) {
      e.kind = KIND_SECRET;
      if (digests.size() != 1) throw new IOException("An HMAC key needs one digest");
      e.algorithm = "Hmac" + digests.get(0).replace("-", "");
    } else if (algorithm == android.hardware.security.keymint.Algorithm.AES || algorithm == android.hardware.security.keymint.Algorithm.TRIPLE_DES) {
      e.kind = KIND_SECRET;
      e.algorithm = algorithm == android.hardware.security.keymint.Algorithm.AES ? "AES" : "DESede";
    } else {
      throw new IOException("Unsupported algorithm: " + algorithm);
    }
    e.blockModes = blockModes.toArray(new String[0]);
    e.encryptionPaddings = encPaddings.toArray(new String[0]);
    e.signaturePaddings = sigPaddings.toArray(new String[0]);
    e.digests = digests.toArray(new String[0]);
    e.mgf1Digests = mgf.toArray(new String[0]);
    e.userAuthenticationRequired = !noAuthRequired;
    if (e.userAuthenticationRequired && android.security.GateKeeper.getSecureUserId() == android.security.GateKeeper.INVALID_SECURE_USER_ID) {
      throw new IOException("Secure lock screen must be enabled to import keys requiring user authentication");
    }
  }

  static String canonicalSecret(String algorithm) {
    String u = algorithm.toUpperCase(Locale.ENGLISH);
    switch (u) {
      case "AES": return "AES";
      case "DESEDE": case "TRIPLEDES": case "3DES": return "DESede";
      case "HMACSHA1": return "HmacSHA1";
      case "HMACSHA224": return "HmacSHA224";
      case "HMACSHA256": return "HmacSHA256";
      case "HMACSHA384": return "HmacSHA384";
      case "HMACSHA512": return "HmacSHA512";
      default: return null;
    }
  }
  static String hmacDigest(String alg) {
    String d = alg.substring(4).toUpperCase(Locale.ENGLISH);
    return d.equals("SHA1") ? "SHA-1" : "SHA-" + d.substring(3);
  }

  // ------------------------------------------------------------------ generators

  public static final class KeyPairGen extends KeyPairGeneratorSpi {
    private final String algorithm;
    private KeyGenParameterSpec spec;
    private SecureRandom random;
    KeyPairGen(String algorithm) { this.algorithm = algorithm; }

    public void initialize(int keysize, SecureRandom r) {
      throw new IllegalArgumentException(KeyGenParameterSpec.class.getName() + " or " + android.security.KeyPairGeneratorSpec.class.getName()
          + " required to initialize this KeyPairGenerator");
    }
    public void initialize(AlgorithmParameterSpec params, SecureRandom r) throws InvalidAlgorithmParameterException {
      if (params instanceof android.security.KeyPairGeneratorSpec) params = fromLegacy((android.security.KeyPairGeneratorSpec) params);
      if (!(params instanceof KeyGenParameterSpec)) {
        throw new InvalidAlgorithmParameterException("Unsupported params class: " + (params == null ? null : params.getClass().getName())
            + ". Supported: " + KeyGenParameterSpec.class.getName() + ", " + android.security.KeyPairGeneratorSpec.class.getName());
      }
      KeyGenParameterSpec s = (KeyGenParameterSpec) params;
      if (s.getKeystoreAlias() == null) throw new InvalidAlgorithmParameterException("KeyStore entry alias not provided");
      if (s.getPurposes() == 0) throw new InvalidAlgorithmParameterException("No purposes specified");
      checkUserAuth(s.isUserAuthenticationRequired());
      spec = s;
      random = r;
    }

    @SuppressWarnings("deprecation")
    private static KeyGenParameterSpec fromLegacy(android.security.KeyPairGeneratorSpec l) {
      KeyGenParameterSpec.Builder b = new KeyGenParameterSpec.Builder(l.getKeystoreAlias(),
          KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT | KeyProperties.PURPOSE_SIGN | KeyProperties.PURPOSE_VERIFY);
      if (l.getKeySize() != -1) b.setKeySize(l.getKeySize());
      if (l.getAlgorithmParameterSpec() != null) b.setAlgorithmParameterSpec(l.getAlgorithmParameterSpec());
      b.setCertificateSubject(l.getSubjectDN());
      b.setCertificateSerialNumber(l.getSerialNumber());
      b.setCertificateNotBefore(l.getStartDate());
      b.setCertificateNotAfter(l.getEndDate());
      b.setDigests(KeyProperties.DIGEST_NONE, KeyProperties.DIGEST_MD5, KeyProperties.DIGEST_SHA1, KeyProperties.DIGEST_SHA224,
          KeyProperties.DIGEST_SHA256, KeyProperties.DIGEST_SHA384, KeyProperties.DIGEST_SHA512);
      b.setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE, KeyProperties.ENCRYPTION_PADDING_RSA_PKCS1, KeyProperties.ENCRYPTION_PADDING_RSA_OAEP);
      b.setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1, KeyProperties.SIGNATURE_PADDING_RSA_PSS);
      b.setRandomizedEncryptionRequired(false);
      return b.build();
    }

    public KeyPair generateKeyPair() {
      if (spec == null) throw new IllegalStateException("Not initialized");
      SecureRandom r = random != null ? random : new SecureRandom();
      Entry e = new Entry();
      e.alias = spec.getKeystoreAlias();
      e.created = System.currentTimeMillis();
      e.kind = KIND_KEY_PAIR;
      e.algorithm = algorithm;
      PublicKey pub;
      PrivateKey priv;
      try {
        applySpec(e, spec);
        if (algorithm.equals("RSA")) {
          int bits = spec.getKeySize() != -1 ? spec.getKeySize() : 2048;
          BigInteger exp = RSAKeyGenParameterSpec.F4;
          if (spec.getAlgorithmParameterSpec() instanceof RSAKeyGenParameterSpec) {
            RSAKeyGenParameterSpec rs = (RSAKeyGenParameterSpec) spec.getAlgorithmParameterSpec();
            if (spec.getKeySize() != -1 && rs.getKeysize() != spec.getKeySize()) {
              throw new InvalidAlgorithmParameterException("RSA key size must match between KeyGenParameterSpec and AlgorithmParameterSpec");
            }
            bits = rs.getKeysize();
            exp = rs.getPublicExponent();
          }
          if (bits < 512 || bits > 8192) throw new InvalidAlgorithmParameterException("RSA key size must be >= 512 and <= 8192");
          Rsa.Key k = Rsa.generate(bits, exp, r);
          pub = new Keys.RsaPublic(k.n, k.e);
          priv = new Keys.RsaPrivateCrt(k);
          e.keySize = bits;
        } else {
          Ec.Curve curve = null;
          if (spec.getAlgorithmParameterSpec() instanceof ECGenParameterSpec) {
            curve = Ec.byName(((ECGenParameterSpec) spec.getAlgorithmParameterSpec()).getName());
            if (curve == null) throw new InvalidAlgorithmParameterException("Unsupported EC curve name: " + ((ECGenParameterSpec) spec.getAlgorithmParameterSpec()).getName());
            if (spec.getKeySize() != -1 && curve.p.bitLength() != spec.getKeySize()) {
              throw new InvalidAlgorithmParameterException("EC key size must match between KeyGenParameterSpec and AlgorithmParameterSpec");
            }
          } else if (spec.getAlgorithmParameterSpec() != null) {
            throw new InvalidAlgorithmParameterException("EC may only use ECGenParameterSpec");
          } else {
            int bits = spec.getKeySize() != -1 ? spec.getKeySize() : 256;
            curve = Ec.bySize(bits);
            if (curve == null) throw new InvalidAlgorithmParameterException("Unsupported EC key size: " + bits + " bits. Supported: 224, 256, 384, 521");
          }
          BigInteger[] k = Ec.generate(curve, r);
          pub = new Keys.EcPublic(curve, k[1], k[2]);
          priv = new Keys.EcPrivate(curve, k[0], new BigInteger[] {k[1], k[2]});
          e.keySize = curve.p.bitLength();
        }
      } catch (InvalidAlgorithmParameterException x) {
        throw new ProviderException("Failed to generate key pair", x);
      }
      e.material = priv.getEncoded();
      e.chain = new byte[][] {selfSignedCertificate(e, pub, priv, spec.getCertificateSubject(), spec.getCertificateSerialNumber(),
          spec.getCertificateNotBefore(), spec.getCertificateNotAfter())};
      put(e);
      return new KeyPair(keystorePublicKey(e), (PrivateKey) handle(e));
    }
  }

  public static final class KeyGen extends KeyGeneratorSpi {
    private final String algorithm;
    private KeyGenParameterSpec spec;
    private SecureRandom random;
    KeyGen(String algorithm) { this.algorithm = algorithm; }
    protected void engineInit(SecureRandom r) {
      throw new UnsupportedOperationException("Cannot initialize without a " + KeyGenParameterSpec.class.getName() + " parameter");
    }
    protected void engineInit(int keySize, SecureRandom r) {
      throw new UnsupportedOperationException("Cannot initialize without a " + KeyGenParameterSpec.class.getName() + " parameter");
    }
    protected void engineInit(AlgorithmParameterSpec params, SecureRandom r) throws InvalidAlgorithmParameterException {
      if (!(params instanceof KeyGenParameterSpec)) {
        throw new InvalidAlgorithmParameterException("Cannot initialize without a " + KeyGenParameterSpec.class.getName() + " parameter");
      }
      KeyGenParameterSpec s = (KeyGenParameterSpec) params;
      if (s.getKeystoreAlias() == null) throw new InvalidAlgorithmParameterException("KeyStore entry alias not provided");
      int size = s.getKeySize();
      if (algorithm.equals("AES")) {
        if (size != -1 && size != 128 && size != 256) throw new InvalidAlgorithmParameterException("Unsupported key size: " + size + ". Supported: 128, 256.");
      } else if (algorithm.equals("DESede")) {
        if (size != -1 && size != 168) throw new InvalidAlgorithmParameterException("3DES key size must be 168 bits.");
      } else {
        if (size != -1 && (size < 64 || size > 512 || size % 8 != 0)) throw new InvalidAlgorithmParameterException("HMAC key size must be at least 64 bits and at most 512 bits, a multiple of 8");
        String digest = hmacDigest(algorithm);
        if (s.isDigestsSpecified() && (s.getDigests().length != 1 || !s.getDigests()[0].equalsIgnoreCase(digest))) {
          throw new InvalidAlgorithmParameterException("Unsupported digests specification: " + Arrays.toString(s.getDigests()) + ". Only " + digest
              + " supported for this HMAC key algorithm");
        }
      }
      if ((s.getPurposes() & KeyProperties.PURPOSE_ENCRYPT) != 0 && s.isRandomizedEncryptionRequired()) {
        for (String m : s.getBlockModes()) {
          if (m.equalsIgnoreCase(KeyProperties.BLOCK_MODE_ECB)) {
            throw new InvalidAlgorithmParameterException("Randomized encryption (IND-CPA) required but may be violated by block mode: " + m
                + ". See " + KeyGenParameterSpec.class.getName() + " documentation.");
          }
        }
      }
      checkUserAuth(s.isUserAuthenticationRequired());
      spec = s;
      random = r;
    }
    protected SecretKey engineGenerateKey() {
      if (spec == null) throw new IllegalStateException("Not initialized");
      Entry e = new Entry();
      e.alias = spec.getKeystoreAlias();
      e.created = System.currentTimeMillis();
      e.kind = KIND_SECRET;
      e.algorithm = algorithm;
      try {
        applySpec(e, spec);
      } catch (InvalidAlgorithmParameterException x) {
        throw new ProviderException("Keystore key generation failed", x);
      }
      int bits = spec.getKeySize();
      if (bits == -1) {
        bits = algorithm.equals("AES") ? 128 : algorithm.equals("DESede") ? 168
            : 8 * a2w.jdk.MessageDigest.newDigest(hmacDigest(algorithm)).getDigestLength();
      }
      if (algorithm.startsWith("Hmac") && e.digests.length == 0) e.digests = new String[] {hmacDigest(algorithm)};
      byte[] k = new byte[algorithm.equals("DESede") ? 24 : bits / 8];
      (random != null ? random : new SecureRandom()).nextBytes(k);
      if (algorithm.equals("DESede")) a2w.crypto.Des.setParity(k);
      e.material = k;
      e.keySize = bits;
      put(e);
      return (SecretKey) handle(e);
    }
  }

  // ------------------------------------------------------------------ factories: KeyInfo

  public static final class KeyFact extends KeyFactorySpi {
    protected PublicKey engineGeneratePublic(KeySpec spec) throws InvalidKeySpecException {
      if (spec instanceof X509EncodedKeySpec) return Keys.decodePublic(((X509EncodedKeySpec) spec).getEncoded());
      throw new InvalidKeySpecException("Unsupported key spec: " + (spec == null ? null : spec.getClass().getName()));
    }
    protected PrivateKey engineGeneratePrivate(KeySpec spec) throws InvalidKeySpecException {
      throw new InvalidKeySpecException("To generate a key pair in Android Keystore, use KeyPairGenerator initialized with " + KeyGenParameterSpec.class.getName());
    }
    @SuppressWarnings("unchecked")
    protected <T extends KeySpec> T engineGetKeySpec(Key key, Class<T> spec) throws InvalidKeySpecException {
      if (key == null) throw new InvalidKeySpecException("key == null");
      if (!(key instanceof AndroidKeyStorePrivateKey) && !(key instanceof AndroidKeyStorePublicKey)) {
        throw new InvalidKeySpecException("Unsupported key type: " + key.getClass().getName() + ". This KeyFactory supports only Android Keystore asymmetric keys");
      }
      if (spec == null) throw new InvalidKeySpecException("keySpecClass == null");
      if (KeyInfo.class.equals(spec)) {
        if (!(key instanceof AndroidKeyStorePrivateKey)) {
          throw new InvalidKeySpecException("Unsupported key type: " + key.getClass().getName() + ". KeyInfo can be obtained only for Android Keystore private keys");
        }
        Entry e = entry(((AndroidKeyStoreKey) key).getAlias());
        if (e == null) throw new InvalidKeySpecException("Key not found");
        return (T) keyInfo(e);
      }
      if (X509EncodedKeySpec.class.equals(spec) && key instanceof PublicKey) return (T) new X509EncodedKeySpec(key.getEncoded());
      if (PKCS8EncodedKeySpec.class.equals(spec)) throw new InvalidKeySpecException("Key material export of Android Keystore private keys is not supported");
      throw new InvalidKeySpecException("Unsupported key spec: " + spec.getName());
    }
    protected Key engineTranslateKey(Key key) throws InvalidKeyException {
      if (key == null) throw new InvalidKeyException("key == null");
      if (!(key instanceof AndroidKeyStorePrivateKey) && !(key instanceof AndroidKeyStorePublicKey)) {
        throw new InvalidKeyException("To import a key into Android Keystore, use KeyStore.setEntry");
      }
      return key;
    }
  }

  public static final class SecretFact extends SecretKeyFactorySpi {
    protected SecretKey engineGenerateSecret(KeySpec spec) throws InvalidKeySpecException {
      throw new InvalidKeySpecException("To generate secret key in Android Keystore, use KeyGenerator initialized with " + KeyGenParameterSpec.class.getName());
    }
    protected KeySpec engineGetKeySpec(SecretKey key, Class<?> spec) throws InvalidKeySpecException {
      if (spec == null) throw new InvalidKeySpecException("keySpecClass == null");
      if (!(key instanceof AndroidKeyStoreSecretKey)) {
        throw new InvalidKeySpecException("Only Android KeyStore secret keys supported: " + (key == null ? "null" : key.getClass().getName()));
      }
      if (SecretKeySpec.class.isAssignableFrom(spec)) throw new InvalidKeySpecException("Key material export of Android KeyStore keys is not supported");
      if (!KeyInfo.class.equals(spec)) throw new InvalidKeySpecException("Unsupported key spec: " + spec.getName());
      Entry e = entry(((AndroidKeyStoreKey) key).getAlias());
      if (e == null) throw new InvalidKeySpecException("Key not found");
      return keyInfo(e);
    }
    protected SecretKey engineTranslateKey(SecretKey key) throws InvalidKeyException {
      if (key == null) throw new InvalidKeyException("key == null");
      if (!(key instanceof AndroidKeyStoreSecretKey)) throw new InvalidKeyException("To import a secret key into Android Keystore, use KeyStore.setEntry");
      return key;
    }
  }

  // ------------------------------------------------------------------ operations on keystore keys

  /** AES and DESede: the authorizations, then the provider's cipher keyed with the material */
  public static final class KsCipher extends CipherSpi {
    private final String algorithm, mode, padding;
    private CipherImpl inner;
    Op op;
    KsCipher(String algorithm, String mode, String padding) { this.algorithm = algorithm; this.mode = mode; this.padding = padding; }

    protected void engineSetMode(String m) throws NoSuchAlgorithmException {
      if (!m.equalsIgnoreCase(mode)) throw new NoSuchAlgorithmException("Unsupported mode: " + m);
    }
    protected void engineSetPadding(String p) throws NoSuchPaddingException {
      String a = p.equalsIgnoreCase("PKCS5Padding") ? "PKCS7Padding" : p;
      if (!a.equalsIgnoreCase(padding)) throw new NoSuchPaddingException("Unsupported padding: " + p);
    }
    protected int engineGetBlockSize() { return algorithm.equals("RSA") ? 0 : algorithm.equals("AES") ? 16 : 8; }
    protected int engineGetOutputSize(int len) { return inner().engineGetOutputSize(len); }
    protected byte[] engineGetIV() { return inner == null ? null : inner.engineGetIV(); }
    protected AlgorithmParameters engineGetParameters() { return inner == null ? null : inner.engineGetParameters(); }
    protected int engineGetKeySize(Key key) throws InvalidKeyException { return resolve(key).keySize; }
    private CipherImpl inner() {
      if (inner == null) throw new IllegalStateException("Not initialized");
      return inner;
    }

    protected void engineInit(int opmode, Key key, SecureRandom random) throws InvalidKeyException {
      try {
        engineInit(opmode, key, (AlgorithmParameterSpec) null, random);
      } catch (InvalidAlgorithmParameterException e) {
        throw new InvalidKeyException(e.getMessage(), e);
      }
    }
    protected void engineInit(int opmode, Key key, AlgorithmParameters params, SecureRandom random) throws InvalidKeyException, InvalidAlgorithmParameterException {
      AlgorithmParameterSpec spec = null;
      if (params != null) {
        try {
          spec = mode.equals("GCM") ? params.getParameterSpec(GCMParameterSpec.class)
              : algorithm.equals("RSA") ? params.getParameterSpec(OAEPParameterSpec.class) : params.getParameterSpec(IvParameterSpec.class);
        } catch (a2w.jdk.security.spec.InvalidParameterSpecException e) {
          throw new InvalidAlgorithmParameterException(e.getMessage());
        }
      }
      engineInit(opmode, key, spec, random);
    }
    protected void engineInit(int opmode, Key key, AlgorithmParameterSpec params, SecureRandom random) throws InvalidKeyException, InvalidAlgorithmParameterException {
      if (algorithm.equals("RSA") ? !(key instanceof AndroidKeyStoreKey) || key instanceof AndroidKeyStoreSecretKey : !(key instanceof AndroidKeyStoreSecretKey)) {
        throw new InvalidKeyException("Unsupported key: " + (key == null ? null : key.getClass().getName()));
      }
      Entry e = resolve(key);
      if (!e.algorithm.equalsIgnoreCase(algorithm)) throw new InvalidKeyException("Unsupported key algorithm: " + e.algorithm + ". Only " + algorithm + " supported");
      boolean encrypt = opmode == a2w.jdk.crypto.Cipher.ENCRYPT_MODE || opmode == a2w.jdk.crypto.Cipher.WRAP_MODE;
      if (key instanceof AndroidKeyStorePublicKey) {
        // the public key has left the keystore: encryption with it is done in software, as Keystore does
        if (!encrypt) throw new InvalidKeyException("RSA private keys cannot be used with " + opmodeName(opmode) + " and padding " + padding + ". Only RSA public keys supported for this mode");
        inner = new CipherImpl(algorithm, mode, padding);
        inner.engineInit(opmode, key, params, random);
        op = new Op(false);
        return;
      }
      String pad = padding.equalsIgnoreCase("NoPadding") ? KeyProperties.ENCRYPTION_PADDING_NONE
          : padding.toUpperCase(Locale.ENGLISH).startsWith("OAEP") ? KeyProperties.ENCRYPTION_PADDING_RSA_OAEP
          : padding.equalsIgnoreCase("PKCS1Padding") ? KeyProperties.ENCRYPTION_PADDING_RSA_PKCS1 : KeyProperties.ENCRYPTION_PADDING_PKCS7;
      Op began = authorize(e, encrypt ? KeyProperties.PURPOSE_ENCRYPT : KeyProperties.PURPOSE_DECRYPT, algorithm.equals("RSA") ? null : mode, pad, null);
      if (algorithm.equals("RSA") && pad.equals(KeyProperties.ENCRYPTION_PADDING_RSA_OAEP)) {
        String d = oaepDigest(padding, params);
        if (!contains(e.digests, d)) throw new InvalidKeyException("Keystore operation failed", new android.security.KeyStoreException(-13, "Incompatible digest"));
        // Keystore's MGF1 digest is SHA-1 unless the parameters name another one that was authorized
        String mgf = "SHA-1";
        if (params instanceof OAEPParameterSpec && ((OAEPParameterSpec) params).getMGFParameters() instanceof a2w.jdk.security.spec.MGF1ParameterSpec) {
          mgf = Impls.digestName(((a2w.jdk.security.spec.MGF1ParameterSpec) ((OAEPParameterSpec) params).getMGFParameters()).getDigestAlgorithm());
          if (!mgf.equals("SHA-1") && !contains(e.mgf1Digests, mgf)) {
            throw new InvalidAlgorithmParameterException("Unsupported MGF1 digest: " + mgf + ". Only SHA-1 and the key's MGF1 digests supported");
          }
        }
        params = new OAEPParameterSpec(d, "MGF1", new a2w.jdk.security.spec.MGF1ParameterSpec(mgf), a2w.jdk.crypto.spec.PSource.PSpecified.DEFAULT);
      }
      if (!algorithm.equals("RSA") && encrypt && params != null && e.randomizedEncryptionRequired && !mode.equals("ECB")) {
        throw new InvalidAlgorithmParameterException("Caller-provided IV not permitted");
      }
      if (mode.equals("GCM") && params instanceof GCMParameterSpec && ((GCMParameterSpec) params).getTLen() < 96) {
        throw new InvalidAlgorithmParameterException("Unsupported MAC length: " + ((GCMParameterSpec) params).getTLen() + " bits. Supported lengths: 96..128");
      }
      inner = new CipherImpl(algorithm, mode, padding.equalsIgnoreCase("PKCS7Padding") ? "PKCS5Padding" : padding);
      inner.engineInit(opmode, e.key, params, random);
      op = began;
    }
    /** finishing needs the user's authentication when the key wants it for every operation */
    private void finishing() throws IllegalBlockSizeException {
      inner();
      try {
        op.check();
      } catch (android.security.KeyStoreException x) {
        throw (IllegalBlockSizeException) new IllegalBlockSizeException().initCause(x);
      }
    }
    private <T> T finished(T result) { op = op.next(); return result; }
    private static String opmodeName(int opmode) {
      switch (opmode) {
        case 1: return "ENCRYPT_MODE";
        case 2: return "DECRYPT_MODE";
        case 3: return "WRAP_MODE";
        default: return "UNWRAP_MODE";
      }
    }
    private static String oaepDigest(String padding, AlgorithmParameterSpec params) {
      if (params instanceof OAEPParameterSpec) return Impls.digestName(((OAEPParameterSpec) params).getDigestAlgorithm());
      String u = padding.toUpperCase(Locale.ENGLISH);
      if (u.startsWith("OAEPWITH")) return Impls.digestName(u.substring(8, u.indexOf("AND")));
      return "SHA-1";
    }

    protected byte[] engineUpdate(byte[] input, int off, int len) { return inner().engineUpdate(input, off, len); }
    protected int engineUpdate(byte[] input, int off, int len, byte[] output, int outOff) throws ShortBufferException {
      return inner().engineUpdate(input, off, len, output, outOff);
    }
    protected void engineUpdateAAD(byte[] src, int off, int len) { inner().engineUpdateAAD(src, off, len); }
    protected void engineUpdateAAD(ByteBuffer src) {
      byte[] b = new byte[src.remaining()];
      src.get(b);
      inner().engineUpdateAAD(b, 0, b.length);
    }
    protected byte[] engineDoFinal(byte[] input, int off, int len) throws IllegalBlockSizeException, BadPaddingException {
      finishing();
      return finished(inner.engineDoFinal(input, off, len));
    }
    protected int engineDoFinal(byte[] input, int off, int len, byte[] output, int outOff) throws ShortBufferException, IllegalBlockSizeException, BadPaddingException {
      finishing();
      return finished(inner.engineDoFinal(input, off, len, output, outOff));
    }
    protected byte[] engineWrap(Key key) throws IllegalBlockSizeException, InvalidKeyException {
      finishing();
      return finished(inner.engineWrap(key));
    }
    protected Key engineUnwrap(byte[] wrapped, String alg, int type) throws InvalidKeyException, NoSuchAlgorithmException {
      try {
        finishing();
      } catch (IllegalBlockSizeException x) {
        throw new InvalidKeyException("Failed to unwrap key", x.getCause());
      }
      return finished(inner.engineUnwrap(wrapped, alg, type));
    }
  }

  public static final class KsSig extends SignatureSpi {
    private final String digest;   // null: NONE
    private final boolean rsa, pss;
    private Impls.Sig inner;
    Op op;
    KsSig(String digest, boolean rsa, boolean pss) { this.digest = digest; this.rsa = rsa; this.pss = pss; }
    protected void engineInitVerify(PublicKey k) throws InvalidKeyException {
      // verification with the public key, which leaves the keystore: any provider (this one too)
      inner = new Impls.Sig(digest, rsa, pss);
      inner.engineInitVerify(k);
      op = new Op(false);
    }
    protected void engineInitSign(PrivateKey k) throws InvalidKeyException {
      if (!(k instanceof AndroidKeyStorePrivateKey)) throw new InvalidKeyException("Unsupported private key type: " + (k == null ? null : k.getClass().getName()));
      Entry e = resolve(k);
      if (!e.algorithm.equals(rsa ? "RSA" : "EC")) throw new InvalidKeyException("Unsupported key algorithm: " + e.algorithm);
      Op began = authorize(e, KeyProperties.PURPOSE_SIGN, null, rsa ? (pss ? KeyProperties.SIGNATURE_PADDING_RSA_PSS : KeyProperties.SIGNATURE_PADDING_RSA_PKCS1) : null,
          digest == null ? KeyProperties.DIGEST_NONE : digest);
      inner = new Impls.Sig(digest, rsa, pss);
      inner.engineInitSign((PrivateKey) e.key);
      op = began;
    }
    private Impls.Sig inner() {
      if (inner == null) throw new IllegalStateException("Not initialized");
      return inner;
    }
    protected void engineUpdate(byte b) throws SignatureException { inner().engineUpdate(b); }
    protected void engineUpdate(byte[] b, int off, int len) throws SignatureException { inner().engineUpdate(b, off, len); }
    protected byte[] engineSign() throws SignatureException {
      inner();
      try {
        op.check();
      } catch (android.security.KeyStoreException x) {
        throw new SignatureException(x);
      }
      byte[] s = inner.engineSign();
      op = op.next();
      return s;
    }
    protected boolean engineVerify(byte[] sig) throws SignatureException { return inner().engineVerify(sig); }
    @Deprecated protected void engineSetParameter(String param, Object value) { throw new a2w.jdk.security.InvalidParameterException(); }
    @Deprecated protected Object engineGetParameter(String param) { return null; }
  }

  public static final class KsMac extends MacSpi {
    private final String algorithm;
    private Impls.Mac inner;
    Op op;
    KsMac(String algorithm) { this.algorithm = algorithm; }
    protected int engineGetMacLength() { return a2w.jdk.MessageDigest.newDigest(hmacDigest(algorithm)).getDigestLength(); }
    protected void engineInit(Key key, AlgorithmParameterSpec params) throws InvalidKeyException, InvalidAlgorithmParameterException {
      if (!(key instanceof AndroidKeyStoreSecretKey)) throw new InvalidKeyException("Only Android KeyStore secret keys supported. Key: " + key);
      Entry e = resolve(key);
      if (!e.algorithm.equalsIgnoreCase(algorithm)) throw new InvalidKeyException("Unsupported key algorithm: " + e.algorithm + ". Only " + algorithm + " supported");
      if (params != null) throw new InvalidAlgorithmParameterException("Unsupported algorithm parameters: " + params);
      Op began = authorize(e, KeyProperties.PURPOSE_SIGN, null, null, hmacDigest(algorithm));
      inner = new Impls.Mac(hmacDigest(algorithm));
      inner.engineInit(e.key, null);
      op = began;
    }
    private Impls.Mac inner() {
      if (inner == null) throw new IllegalStateException("Not initialized");
      return inner;
    }
    protected void engineUpdate(byte b) { inner().engineUpdate(b); }
    protected void engineUpdate(byte[] b, int off, int len) { inner().engineUpdate(b, off, len); }
    protected byte[] engineDoFinal() {
      inner();
      try {
        op.check();
      } catch (android.security.KeyStoreException x) {
        throw new ProviderException("Keystore operation failed", x);
      }
      byte[] m = inner.engineDoFinal();
      op = op.next();
      return m;
    }
    protected void engineReset() { if (inner != null) inner.engineReset(); }
  }

  public static final class KsEcdh extends KeyAgreementSpi {
    private Impls.Ecdh inner;
    Op op;
    protected void engineInit(Key key, SecureRandom random) throws InvalidKeyException {
      if (!(key instanceof AndroidKeyStoreECPrivateKey)) throw new InvalidKeyException("Only Android KeyStore EC private keys supported");
      Entry e = resolve(key);
      Op began = authorize(e, KeyProperties.PURPOSE_AGREE_KEY, null, null, null);
      inner = new Impls.Ecdh();
      inner.engineInit(e.key, random);
      op = began;
    }
    protected void engineInit(Key key, AlgorithmParameterSpec params, SecureRandom random) throws InvalidKeyException, InvalidAlgorithmParameterException {
      if (params != null) throw new InvalidAlgorithmParameterException("ECDH does not support parameters");
      engineInit(key, random);
    }
    private Impls.Ecdh inner() {
      if (inner == null) throw new IllegalStateException("Not initialized");
      return inner;
    }
    protected Key engineDoPhase(Key key, boolean lastPhase) throws InvalidKeyException {
      inner();
      try {
        op.check();
      } catch (android.security.KeyStoreException x) {
        throw new ProviderException("Keystore operation failed", x);
      }
      Key k = inner.engineDoPhase(key, lastPhase);
      op = op.next();
      return k;
    }
    protected byte[] engineGenerateSecret() { return inner().engineGenerateSecret(); }
    protected int engineGenerateSecret(byte[] out, int off) throws ShortBufferException { return inner().engineGenerateSecret(out, off); }
    protected SecretKey engineGenerateSecret(String alg) throws InvalidKeyException, NoSuchAlgorithmException { return inner().engineGenerateSecret(alg); }
  }

  // ------------------------------------------------------------------ the providers

  static a2w.jdk.security.Provider provider() {
    Providers.Builtin p = new Providers.Builtin("AndroidKeyStore", 1.0, "Android KeyStore security provider");
    p.add("KeyStore", "AndroidKeyStore", () -> new Spi());
    p.add("KeyPairGenerator", "RSA", () -> new KeyPairGen("RSA"));
    p.add("KeyPairGenerator", "EC", () -> new KeyPairGen("EC"));
    p.add("KeyFactory", "RSA", () -> new KeyFact());
    p.add("KeyFactory", "EC", () -> new KeyFact());
    for (String a : new String[] {"AES", "DESede", "HmacSHA1", "HmacSHA224", "HmacSHA256", "HmacSHA384", "HmacSHA512"}) {
      final String alg = a;
      p.add("KeyGenerator", a, () -> new KeyGen(alg));
      p.add("SecretKeyFactory", a, () -> new SecretFact());
    }
    return p;
  }

  /** the operations on keystore keys, which engines reach by delayed provider selection */
  static a2w.jdk.security.Provider workaround() {
    Providers.Builtin p = new Providers.Builtin("AndroidKeyStoreBCWorkaround", 1.0, "Android KeyStore security provider to work around Bouncy Castle");
    String k = "android.security.keystore2.";
    p.keyConstraints = (type, alg) -> new String[] {
        type.equals("Mac") || type.equals("Cipher") && !alg.startsWith("RSA") ? k + "AndroidKeyStoreSecretKey"
            : k + "AndroidKeyStorePrivateKey|" + k + "AndroidKeyStorePublicKey", null};
    for (String mode : new String[] {"ECB", "CBC"}) {
      for (String pad : new String[] {"NoPadding", "PKCS7Padding"}) {
        final String m = mode, pd = pad;
        p.add("Cipher", "AES/" + mode + "/" + pad, () -> new KsCipher("AES", m, pd), pad.equals("PKCS7Padding") ? "AES/" + mode + "/PKCS5Padding" : "AES/" + mode + "/NONE");
        p.add("Cipher", "DESede/" + mode + "/" + pad, () -> new KsCipher("DESede", m, pd), pad.equals("PKCS7Padding") ? "DESede/" + mode + "/PKCS5Padding" : "DESede/" + mode + "/NONE");
      }
    }
    p.add("Cipher", "AES/CTR/NoPadding", () -> new KsCipher("AES", "CTR", "NoPadding"));
    p.add("Cipher", "AES/GCM/NoPadding", () -> new KsCipher("AES", "GCM", "NoPadding"));
    p.add("Cipher", "RSA/ECB/NoPadding", () -> new KsCipher("RSA", "ECB", "NoPadding"), "RSA/NONE/NoPadding");
    p.add("Cipher", "RSA/ECB/PKCS1Padding", () -> new KsCipher("RSA", "ECB", "PKCS1Padding"), "RSA/NONE/PKCS1Padding");
    p.add("Cipher", "RSA/ECB/OAEPPadding", () -> new KsCipher("RSA", "ECB", "OAEPPadding"), "RSA/NONE/OAEPPadding");
    for (String d : new String[] {"SHA-1", "SHA-224", "SHA-256", "SHA-384", "SHA-512"}) {
      final String pad = "OAEPWith" + d + "AndMGF1Padding";
      p.add("Cipher", "RSA/ECB/" + pad, () -> new KsCipher("RSA", "ECB", pad), "RSA/NONE/" + pad);
    }
    p.add("Signature", "NONEwithRSA", () -> new KsSig(null, true, false));
    p.add("Signature", "NONEwithECDSA", () -> new KsSig(null, false, false));
    for (String d : new String[] {"MD5", "SHA1", "SHA224", "SHA256", "SHA384", "SHA512"}) {
      final String digest = Impls.digestName(d);
      p.add("Signature", d + "withRSA", () -> new KsSig(digest, true, false));
      if (!d.equals("MD5")) {
        p.add("Signature", d + "withRSA/PSS", () -> new KsSig(digest, true, true));
        p.add("Signature", d + "withECDSA", () -> new KsSig(digest, false, false), d.equals("SHA1") ? "ECDSA" : d + "/ECDSA");
        final String mac = "Hmac" + d;
        p.add("Mac", mac, () -> new KsMac(mac));
      }
    }
    p.add("KeyAgreement", "ECDH", () -> new KsEcdh());
    return p;
  }
}
