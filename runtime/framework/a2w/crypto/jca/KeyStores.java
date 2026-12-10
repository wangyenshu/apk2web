package a2w.crypto.jca;

import a2w.crypto.Der;
import a2w.crypto.Macs;
import a2w.crypto.Pbe;
import a2w.jdk.MessageDigest;
import a2w.jdk.NoSuchAlgorithmException;
import a2w.jdk.crypto.SecretKey;
import a2w.jdk.crypto.spec.IvParameterSpec;
import a2w.jdk.crypto.spec.PBEParameterSpec;
import a2w.jdk.crypto.spec.SecretKeySpec;
import a2w.jdk.sec.Key;
import a2w.jdk.security.KeyStoreException;
import a2w.jdk.security.KeyStoreSpi;
import a2w.jdk.security.PrivateKey;
import a2w.jdk.security.PublicKey;
import a2w.jdk.security.UnrecoverableKeyException;
import a2w.jdk.security.cert.Certificate;
import a2w.jdk.security.cert.CertificateEncodingException;
import a2w.jdk.security.cert.CertificateException;
import a2w.jdk.security.cert.X509Certificate;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Bouncy Castle's file key stores on Android: PKCS12 and BKS (BcKeyStoreSpi's version 2 format; V1 files read too). */
public final class KeyStores {
  private KeyStores() {}

  /** an entry: a private (or secret) key with its chain, or a trusted certificate */
  static final class Entry {
    final String alias;
    Key key;
    byte[] sealed;   // BKS: a key encrypted with its password, or raw key bytes (SECRET)
    int type;        // BKS's entry type
    Certificate cert;
    Certificate[] chain;
    Date date = new Date();
    Entry(String alias) { this.alias = alias; }
    boolean isKey() { return key != null || sealed != null; }
  }

  /** what both stores keep: entries by alias (PKCS12 ignores the alias's case) */
  abstract static class Base extends KeyStoreSpi {
    final Map<String, Entry> entries = new LinkedHashMap<>();
    abstract String k(String alias);
    Entry get(String alias) { return alias == null ? null : entries.get(k(alias)); }
    public Enumeration<String> engineAliases() {
      List<String> l = new ArrayList<>();
      for (Entry e : entries.values()) l.add(e.alias);
      return Collections.enumeration(l);
    }
    public boolean engineContainsAlias(String alias) { return get(alias) != null; }
    public int engineSize() { return entries.size(); }
    public boolean engineIsKeyEntry(String alias) { Entry e = get(alias); return e != null && e.isKey(); }
    public boolean engineIsCertificateEntry(String alias) { Entry e = get(alias); return e != null && !e.isKey() && e.cert != null; }
    public void engineDeleteEntry(String alias) throws KeyStoreException { entries.remove(k(alias)); }
    public Date engineGetCreationDate(String alias) { Entry e = get(alias); return e == null ? null : new Date(e.date.getTime()); }
    public Certificate engineGetCertificate(String alias) {
      Entry e = get(alias);
      if (e == null) return null;
      if (e.cert != null) return e.cert;
      return e.chain != null && e.chain.length > 0 ? e.chain[0] : null;
    }
    public Certificate[] engineGetCertificateChain(String alias) {
      Entry e = get(alias);
      return e == null || !e.isKey() || e.chain == null ? null : e.chain.clone();
    }
    public String engineGetCertificateAlias(Certificate cert) {
      for (Entry e : entries.values()) if (!e.isKey() && cert.equals(e.cert)) return e.alias;
      for (Entry e : entries.values()) if (e.isKey() && e.chain != null && e.chain.length > 0 && cert.equals(e.chain[0])) return e.alias;
      return null;
    }
    public void engineSetCertificateEntry(String alias, Certificate cert) throws KeyStoreException {
      Entry old = get(alias);
      if (old != null && old.isKey()) throw new KeyStoreException("There is a key entry with the name " + alias + ".");
      Entry e = new Entry(alias);
      e.cert = cert;
      e.type = BKS_CERTIFICATE;
      entries.put(k(alias), e);
    }
  }

  // ------------------------------------------------------------------ PBE helpers

  /** decrypts with a password-based AlgorithmIdentifier (PKCS #12's schemes, PKCS #5's, PBES2) */
  static byte[] pbeDecrypt(Der.Value algId, char[] password, byte[] data) throws IOException {
    return pbe(algId, password, data, false);
  }

  static byte[] pbe(Der.Value algId, char[] password, byte[] data, boolean encrypt) throws IOException {
    String oid = algId.child(0).oid();
    try {
      PbeImpl.Scheme scheme;
      PBEParameterSpec spec;
      if (oid.equals("1.2.840.113549.1.5.13")) {
        Impls.Params p = new Impls.Params("PBES2");
        p.engineInit(algId.child(1).encoded());
        spec = p.engineGetParameterSpec(PBEParameterSpec.class);
        scheme = PbeImpl.scheme(p.engineToString());
      } else {
        scheme = PbeImpl.scheme(oid);
        if (scheme == null) throw new IOException("Unsupported encryption algorithm " + oid);
        List<Der.Value> c = algId.child(1).children();
        spec = new PBEParameterSpec(c.get(0).octets(), c.get(1).intValue());
      }
      PbeImpl.PbeCipher cipher = new PbeImpl.PbeCipher(scheme);
      cipher.engineInit(encrypt ? 1 : 2, new SecretKeySpec(scheme.passwordBytes(password), scheme.name), spec, null);
      return cipher.engineDoFinal(data, 0, data.length);
    } catch (IOException e) {
      throw e;
    } catch (Exception e) {
      throw new IOException("Unable to decrypt: " + e.getMessage(), e);
    }
  }

  // ------------------------------------------------------------------ PKCS12

  static final String DATA = "1.2.840.113549.1.7.1", ENCRYPTED_DATA = "1.2.840.113549.1.7.6";
  static final String KEY_BAG = "1.2.840.113549.1.12.10.1.1", SHROUDED_KEY_BAG = "1.2.840.113549.1.12.10.1.2", CERT_BAG = "1.2.840.113549.1.12.10.1.3";
  static final String X509_CERT = "1.2.840.113549.1.9.22.1", FRIENDLY_NAME = "1.2.840.113549.1.9.20", LOCAL_KEY_ID = "1.2.840.113549.1.9.21";
  static final String PBE_3DES = "1.2.840.113549.1.12.1.3", PBE_RC2_40 = "1.2.840.113549.1.12.1.6";
  static final String TRUSTED_KEY_USAGE = "2.16.840.1.113894.746875.1.1";

  public static final class Pkcs12 extends Base {
    private final SecureRandom random = new SecureRandom();
    String k(String alias) { return alias.toLowerCase(Locale.ENGLISH); }

    public Key engineGetKey(String alias, char[] password) throws NoSuchAlgorithmException, UnrecoverableKeyException {
      if (alias == null) throw new IllegalArgumentException("null alias passed to getKey.");
      Entry e = get(alias);
      return e == null ? null : e.key;
    }

    public void engineSetKeyEntry(String alias, Key key, char[] password, Certificate[] chain) throws KeyStoreException {
      if (!(key instanceof PrivateKey)) throw new KeyStoreException("PKCS12 does not support non-PrivateKeys");
      if (chain == null) throw new KeyStoreException("no certificate chain for private key");
      Entry e = new Entry(alias);
      e.key = key;
      e.chain = chain.clone();
      entries.put(k(alias), e);
    }
    public void engineSetKeyEntry(String alias, byte[] key, Certificate[] chain) throws KeyStoreException {
      throw new RuntimeException("operation not supported");
    }

    public boolean engineProbe(InputStream stream) throws IOException {
      if (stream == null) throw new NullPointerException("input stream must not be null");
      byte[] head = new byte[8];
      int n = stream.read(head);
      if (n < 5 || head[0] != 0x30) return false;
      int p = 1;
      int len = head[p++] & 0xff;
      if (len >= 0x80) p += len & 0x7f;
      return p + 2 < n && head[p] == 0x02 && head[p + 1] == 0x01 && head[p + 2] == 0x03;
    }

    public void engineLoad(InputStream stream, char[] password) throws IOException, NoSuchAlgorithmException, CertificateException {
      entries.clear();
      if (stream == null) return;
      byte[] der = X509.readDer(stream);
      List<Der.Value> pfx = Der.read(der).children();
      if (pfx.get(0).intValue() != 3) throw new IOException("Unsupported PKCS12 version " + pfx.get(0).integer());
      Der.Value authSafe = pfx.get(1);
      if (!authSafe.child(0).oid().equals(DATA)) throw new IOException("Unsupported authenticated safe type " + authSafe.child(0).oid());
      byte[] content = octets(authSafe.child(1).child(0));
      if (pfx.size() > 2) {
        if (password == null) throw new NullPointerException("no password supplied when one expected");
        checkMac(pfx.get(2), content, password);
      }
      List<byte[]> keyBags = new ArrayList<>();
      List<byte[]> certBags = new ArrayList<>();
      for (Der.Value ci : Der.read(content).children()) {
        String type = ci.child(0).oid();
        byte[] safeContents;
        if (type.equals(DATA)) {
          safeContents = octets(ci.child(1).child(0));
        } else if (type.equals(ENCRYPTED_DATA)) {
          Der.Value eci = ci.child(1).child(0).child(1);
          Der.Value enc = eci.child(2);
          byte[] encrypted = (enc.tag & 0x20) != 0 ? concat(enc) : enc.content();
          safeContents = pbeDecrypt(eci.child(1), password, encrypted);
        } else {
          continue;
        }
        for (Der.Value bag : Der.read(safeContents).children()) {
          String bagId = bag.child(0).oid();
          if (bagId.equals(CERT_BAG)) certBags.add(bag.encoded());
          else if (bagId.equals(KEY_BAG) || bagId.equals(SHROUDED_KEY_BAG)) keyBags.add(bag.encoded());
        }
      }
      // keys, by their local key IDs
      Map<String, Entry> byLocalId = new LinkedHashMap<>();
      List<Entry> unnamed = new ArrayList<>();
      for (byte[] b : keyBags) {
        Der.Value bag = Der.read(b);
        byte[] pkcs8 = bag.child(0).oid().equals(KEY_BAG) ? bag.child(1).child(0).encoded() : decryptKey(bag.child(1).child(0), password);
        PrivateKey key;
        try {
          key = Keys.decodePrivate(pkcs8);
        } catch (a2w.jdk.sec.spec.InvalidKeySpecException e) {
          throw new IOException("Unable to decode a private key: " + e.getMessage(), e);
        }
        String[] attrs = attributes(bag);
        String alias = attrs[0] != null ? attrs[0] : attrs[1];
        Entry e = new Entry(alias != null ? alias : "unmarked");
        e.key = key;
        if (attrs[1] != null) byLocalId.put(attrs[1], e);
        else unnamed.add(e);
        if (alias != null) entries.put(k(alias), e);
      }
      List<X509Certificate> all = new ArrayList<>();
      a2w.jdk.security.cert.CertificateFactory cf = a2w.jdk.security.cert.CertificateFactory.getInstance("X.509");
      for (byte[] b : certBags) {
        Der.Value bag = Der.read(b);
        Der.Value cb = bag.child(1).child(0);
        if (!cb.child(0).oid().equals(X509_CERT)) continue;
        X509Certificate cert = (X509Certificate) cf.generateCertificate(new ByteArrayInputStream(cb.child(1).child(0).octets()));
        all.add(cert);
        String[] attrs = attributes(bag);
        Entry keyEntry = attrs[1] != null ? byLocalId.get(attrs[1]) : null;
        if (keyEntry == null && attrs[1] == null && unnamed.size() == 1 && unnamed.get(0).chain == null && matches(unnamed.get(0).key, cert)) {
          keyEntry = unnamed.get(0);
        }
        if (keyEntry != null) {
          keyEntry.chain = new Certificate[] {cert};
          if (!entries.containsValue(keyEntry)) {
            String alias = attrs[0] != null ? attrs[0] : X509.hexOf(subjectKeyId(cert.getPublicKey()));
            Entry named = new Entry(alias);
            named.key = keyEntry.key;
            named.chain = keyEntry.chain;
            entries.put(k(alias), named);
            byLocalId.values().remove(keyEntry);
            unnamed.remove(keyEntry);
          }
        } else if (attrs[0] != null && get(attrs[0]) == null) {
          Entry e = new Entry(attrs[0]);
          e.cert = cert;
          entries.put(k(attrs[0]), e);
        }
      }
      // complete the chains from the other certificates
      for (Entry e : entries.values()) {
        if (e.key == null || e.chain == null) continue;
        List<Certificate> chain = new ArrayList<>();
        X509Certificate c = (X509Certificate) e.chain[0];
        while (c != null && chain.size() < 16) {
          chain.add(c);
          if (c.getIssuerX500Principal().equals(c.getSubjectX500Principal())) break;
          X509Certificate next = null;
          for (X509Certificate x : all) {
            if (!chain.contains(x) && x.getSubjectX500Principal().equals(c.getIssuerX500Principal())) {
              try {
                c.verify(x.getPublicKey());
                next = x;
                break;
              } catch (Exception ignored) {
                // not its issuer
              }
            }
          }
          c = next;
        }
        e.chain = chain.toArray(new Certificate[0]);
      }
    }

    private static boolean matches(Key key, X509Certificate cert) { return key.getAlgorithm().equals(cert.getPublicKey().getAlgorithm()); }

    private static byte[] decryptKey(Der.Value epki, char[] password) throws IOException {
      List<Der.Value> c = epki.children();
      return pbeDecrypt(c.get(0), password, c.get(1).octets());
    }

    /** {friendlyName, localKeyId as hex} */
    private static String[] attributes(Der.Value bag) throws IOException {
      String[] r = new String[2];
      List<Der.Value> c = bag.children();
      if (c.size() < 3) return r;
      for (Der.Value attr : c.get(2).children()) {
        String id = attr.child(0).oid();
        Der.Value v = attr.child(1).child(0);
        if (id.equals(FRIENDLY_NAME)) r[0] = v.string();
        else if (id.equals(LOCAL_KEY_ID)) r[1] = X509.hexOf(v.octets());
      }
      return r;
    }

    private static byte[] octets(Der.Value v) throws IOException {
      if (v.tag == Der.OCTET_STRING) return v.content();
      if (v.tag == 0x24) return concat(v);
      throw new IOException("Expected an OCTET STRING");
    }
    private static byte[] concat(Der.Value constructed) throws IOException {
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      for (Der.Value part : constructed.children()) {
        byte[] b = (part.tag & 0x20) != 0 ? concat(part) : part.content();
        out.write(b, 0, b.length);
      }
      return out.toByteArray();
    }

    private static String digestOf(String oid) throws IOException {
      switch (oid) {
        case "1.3.14.3.2.26": return "SHA-1";
        case "2.16.840.1.101.3.4.2.4": return "SHA-224";
        case "2.16.840.1.101.3.4.2.1": return "SHA-256";
        case "2.16.840.1.101.3.4.2.2": return "SHA-384";
        case "2.16.840.1.101.3.4.2.3": return "SHA-512";
        case "1.2.840.113549.2.5": return "MD5";
        default: throw new IOException("Unsupported MAC digest " + oid);
      }
    }

    private static void checkMac(Der.Value macData, byte[] content, char[] password) throws IOException {
      List<Der.Value> m = macData.children();
      String digest = digestOf(m.get(0).child(0).child(0).oid());
      byte[] expected = m.get(0).child(1).octets();
      byte[] salt = m.get(1).octets();
      int iterations = m.size() > 2 ? m.get(2).intValue() : 1;
      if (Arrays2.equal(mac(digest, Pbe.pkcs12Password(password), salt, iterations, content), expected)) return;
      // an empty password, as the JDK and OpenSSL encode it
      if (password.length == 0 && Arrays2.equal(mac(digest, new byte[2], salt, iterations, content), expected)) return;
      throw new IOException("PKCS12 key store mac invalid - wrong password or corrupted file.");
    }

    static byte[] mac(String digest, byte[] password, byte[] salt, int iterations, byte[] content) {
      int n = MessageDigest.newDigest(digest).getDigestLength();
      Macs.Hmac h = new Macs.Hmac(digest, Pbe.pkcs12(digest, password, salt, iterations, Pbe.MAC, n));
      h.update(content, 0, content.length);
      return h.doFinal();
    }

    public void engineStore(OutputStream stream, char[] password) throws IOException, NoSuchAlgorithmException, CertificateException {
      if (password == null) throw new NullPointerException("no password supplied for PKCS#12 KeyStore");
      int iterations = 2048;
      List<byte[]> keyBags = new ArrayList<>();
      List<byte[]> certBags = new ArrayList<>();
      List<Certificate> written = new ArrayList<>();
      for (Entry e : entries.values()) {
        if (e.key == null) continue;
        byte[] localId = subjectKeyId(e.chain[0].getPublicKey());
        byte[] salt = new byte[20];
        random.nextBytes(salt);
        byte[] algId = Der.seq(Der.oid(PBE_3DES), Der.seq(Der.octets(salt), Der.integer(iterations)));
        byte[] encrypted = pbe(Der.read(algId), password, e.key.getEncoded(), true);
        byte[] attrs = Der.set(attr(FRIENDLY_NAME, bmp(e.alias)), attr(LOCAL_KEY_ID, Der.octets(localId)));
        keyBags.add(Der.seq(Der.oid(SHROUDED_KEY_BAG), Der.ctx(0, true, Der.seq(algId, Der.octets(encrypted))), attrs));
        for (int i = 0; i < e.chain.length; i++) {
          Certificate c = e.chain[i];
          if (written.contains(c)) continue;
          written.add(c);
          byte[] a = i == 0 ? Der.set(attr(FRIENDLY_NAME, bmp(e.alias)), attr(LOCAL_KEY_ID, Der.octets(localId))) : new byte[0];
          certBags.add(certBag(c, a));
        }
      }
      for (Entry e : entries.values()) {
        if (e.key != null || e.cert == null) continue;
        // the JDK's mark of a trusted certificate (any purpose), which other readers ignore
        certBags.add(certBag(e.cert, Der.set(attr(FRIENDLY_NAME, bmp(e.alias)), attr(TRUSTED_KEY_USAGE, Der.oid("2.5.29.37.0")))));
      }
      byte[] keysInfo = Der.seq(Der.oid(DATA), Der.ctx(0, true, Der.octets(Der.seq(keyBags.toArray(new byte[0][])))));
      byte[] certSalt = new byte[20];
      random.nextBytes(certSalt);
      byte[] certAlg = Der.seq(Der.oid(PBE_RC2_40), Der.seq(Der.octets(certSalt), Der.integer(iterations)));
      byte[] certsEncrypted = pbe(Der.read(certAlg), password, Der.seq(certBags.toArray(new byte[0][])), true);
      byte[] certsInfo = Der.seq(Der.oid(ENCRYPTED_DATA), Der.ctx(0, true,
          Der.seq(Der.integer(0), Der.seq(Der.oid(DATA), certAlg, Der.ctx(0, false, certsEncrypted)))));
      byte[] content = Der.seq(keysInfo, certsInfo);
      byte[] authSafe = Der.seq(Der.oid(DATA), Der.ctx(0, true, Der.octets(content)));
      byte[] macSalt = new byte[20];
      random.nextBytes(macSalt);
      byte[] mac = mac("SHA-1", Pbe.pkcs12Password(password), macSalt, iterations, content);
      byte[] macData = Der.seq(Der.seq(Der.seq(Der.oid("1.3.14.3.2.26"), Der.nul()), Der.octets(mac)), Der.octets(macSalt), Der.integer(iterations));
      stream.write(Der.seq(Der.integer(3), authSafe, macData));
      stream.flush();
    }

    private static byte[] certBag(Certificate c, byte[] attrs) throws CertificateEncodingException {
      return Der.seq(Der.oid(CERT_BAG), Der.ctx(0, true, Der.seq(Der.oid(X509_CERT), Der.ctx(0, true, Der.octets(c.getEncoded())))), attrs);
    }
    private static byte[] attr(String oid, byte[] value) { return Der.seq(Der.oid(oid), Der.set(value)); }
    private static byte[] bmp(String s) {
      byte[] b = new byte[s.length() * 2];
      for (int i = 0; i < s.length(); i++) {
        b[2 * i] = (byte) (s.charAt(i) >>> 8);
        b[2 * i + 1] = (byte) s.charAt(i);
      }
      return Der.tlv(Der.BMP_STRING, b);
    }
  }

  /** the SHA-1 of a public key's bits (its subject key identifier, as Bouncy Castle makes local key IDs) */
  static byte[] subjectKeyId(PublicKey key) {
    try {
      byte[] bits = Der.read(key.getEncoded()).child(1).bits();
      return MessageDigest.newDigest("SHA-1").digest(bits);
    } catch (IOException e) {
      return MessageDigest.newDigest("SHA-1").digest(key.getEncoded());
    }
  }

  static final class Arrays2 {
    static boolean equal(byte[] a, byte[] b) { return MessageDigest.isEqual(a, b); }
  }

  // ------------------------------------------------------------------ BKS

  static final int BKS_NULL = 0, BKS_CERTIFICATE = 1, BKS_KEY = 2, BKS_SECRET = 3, BKS_SEALED = 4;
  static final int KEY_PRIVATE = 0, KEY_PUBLIC = 1, KEY_SECRET = 2;
  static final String BKS_KEY_CIPHER = "PBEWITHSHAAND3-KEYTRIPLEDES-CBC";

  public static final class Bks extends Base {
    private final int writeVersion;
    private final SecureRandom random = new SecureRandom();
    public Bks(int writeVersion) { this.writeVersion = writeVersion; }
    String k(String alias) { return alias; }

    public Key engineGetKey(String alias, char[] password) throws NoSuchAlgorithmException, UnrecoverableKeyException {
      Entry e = get(alias);
      if (e == null || !e.isKey()) return null;
      if (e.key != null && (password == null || password.length == 0 || e.type == BKS_KEY)) return e.key;
      if (e.type == BKS_SECRET) return null;
      try {
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(e.sealed));
        byte[] salt = new byte[in.readInt()];
        in.readFully(salt);
        int iterations = in.readInt();
        byte[] rest = new byte[in.available()];
        in.readFully(rest);
        PbeImpl.PbeCipher c = new PbeImpl.PbeCipher(PbeImpl.scheme(BKS_KEY_CIPHER));
        c.engineInit(2, new SecretKeySpec(Pbe.pkcs12Password(password), BKS_KEY_CIPHER), new PBEParameterSpec(salt, iterations), null);
        return decodeKey(new DataInputStream(new ByteArrayInputStream(c.engineDoFinal(rest, 0, rest.length))));
      } catch (Exception x) {
        UnrecoverableKeyException u = new UnrecoverableKeyException("no match");
        u.initCause(x);
        throw u;
      }
    }

    public void engineSetKeyEntry(String alias, Key key, char[] password, Certificate[] chain) throws KeyStoreException {
      if (key instanceof PrivateKey && chain == null) throw new KeyStoreException("no certificate chain for private key");
      if (key instanceof SecretKey && chain != null) throw new KeyStoreException("BKS KeyStore does not support certificate chains with secret keys");
      Entry e = new Entry(alias);
      e.type = BKS_SEALED;
      e.key = key;
      e.chain = chain == null ? null : chain.clone();
      try {
        e.sealed = seal(key, password);
      } catch (Exception x) {
        throw new KeyStoreException(x.toString(), x);
      }
      entries.put(alias, e);
    }

    public void engineSetKeyEntry(String alias, byte[] key, Certificate[] chain) throws KeyStoreException {
      Entry e = new Entry(alias);
      e.type = BKS_SECRET;
      e.sealed = key.clone();
      e.chain = chain == null ? null : chain.clone();
      entries.put(alias, e);
    }

    private byte[] seal(Key key, char[] password) throws Exception {
      ByteArrayOutputStream b = new ByteArrayOutputStream();
      DataOutputStream out = new DataOutputStream(b);
      byte[] salt = new byte[20];
      random.nextBytes(salt);
      int iterations = 1024 + (random.nextInt() & 0x3ff);
      out.writeInt(salt.length);
      out.write(salt);
      out.writeInt(iterations);
      ByteArrayOutputStream k = new ByteArrayOutputStream();
      encodeKey(key, new DataOutputStream(k));
      PbeImpl.PbeCipher c = new PbeImpl.PbeCipher(PbeImpl.scheme(BKS_KEY_CIPHER));
      c.engineInit(1, new SecretKeySpec(Pbe.pkcs12Password(password), BKS_KEY_CIPHER), new PBEParameterSpec(salt, iterations), null);
      byte[] kb = k.toByteArray();
      out.write(c.engineDoFinal(kb, 0, kb.length));
      out.flush();
      return b.toByteArray();
    }

    static void encodeKey(Key key, DataOutputStream out) throws IOException {
      byte[] enc = key.getEncoded();
      out.write(key instanceof PrivateKey ? KEY_PRIVATE : key instanceof PublicKey ? KEY_PUBLIC : KEY_SECRET);
      out.writeUTF(key.getFormat());
      out.writeUTF(key.getAlgorithm());
      out.writeInt(enc.length);
      out.write(enc);
    }

    static Key decodeKey(DataInputStream in) throws Exception {
      int type = in.read();
      String format = in.readUTF();
      String algorithm = in.readUTF();
      byte[] enc = new byte[in.readInt()];
      in.readFully(enc);
      if (format.equals("RAW")) return new SecretKeySpec(enc, algorithm);
      switch (type) {
        case KEY_PRIVATE:
          if (!format.equals("PKCS#8") && !format.equals("PKCS8")) throw new IOException("Key format " + format + " not recognised!");
          return a2w.jdk.security.KeyFactory.getInstance(algorithm).generatePrivate(new a2w.jdk.security.spec.PKCS8EncodedKeySpec(enc));
        case KEY_PUBLIC:
          if (!format.equals("X.509") && !format.equals("X509")) throw new IOException("Key format " + format + " not recognised!");
          return a2w.jdk.security.KeyFactory.getInstance(algorithm).generatePublic(new a2w.jdk.security.spec.X509EncodedKeySpec(enc));
        case KEY_SECRET:
          return new SecretKeySpec(enc, algorithm);
        default:
          throw new IOException("Key type " + type + " not recognised!");
      }
    }

    private static void encodeCertificate(Certificate c, DataOutputStream out) throws IOException {
      try {
        byte[] enc = c.getEncoded();
        out.writeUTF(c.getType());
        out.writeInt(enc.length);
        out.write(enc);
      } catch (CertificateEncodingException e) {
        throw new IOException(e.toString());
      }
    }

    private static Certificate decodeCertificate(DataInputStream in) throws IOException {
      String type = in.readUTF();
      byte[] enc = new byte[in.readInt()];
      in.readFully(enc);
      try {
        return a2w.jdk.security.cert.CertificateFactory.getInstance(type).generateCertificate(new ByteArrayInputStream(enc));
      } catch (CertificateException e) {
        throw new IOException(e.toString());
      }
    }

    public boolean engineProbe(InputStream stream) throws IOException {
      if (stream == null) throw new NullPointerException("input stream must not be null");
      DataInputStream in = new DataInputStream(stream);
      try {
        int version = in.readInt();
        if (version != 0 && version != 1 && version != 2) return false;
        int saltLength = in.readInt();
        return saltLength > 0 && saltLength <= 64;
      } catch (IOException e) {
        return false;
      }
    }

    public void engineLoad(InputStream stream, char[] password) throws IOException, NoSuchAlgorithmException, CertificateException {
      entries.clear();
      if (stream == null) return;
      DataInputStream in = new DataInputStream(stream);
      int version = in.readInt();
      if (version != 2 && version != 0 && version != 1) throw new IOException("Wrong version of key store.");
      int saltLength = in.readInt();
      if (saltLength <= 0) throw new IOException("Invalid salt detected");
      byte[] salt = new byte[saltLength];
      in.readFully(salt);
      int iterations = in.readInt();
      if (password != null && password.length != 0) {
        byte[] pw = Pbe.pkcs12Password(password);
        // version 1 derived a MAC key one eighth of the right size
        byte[] key = Pbe.pkcs12("SHA-1", pw, salt, iterations, Pbe.MAC, version != 2 ? 2 : 20);
        Macs.Hmac mac = new Macs.Hmac("SHA-1", key);
        MacInputStream min = new MacInputStream(in, mac);
        loadStore(new DataInputStream(min));
        byte[] computed = mac.doFinal();
        byte[] stored = new byte[20];
        in.readFully(stored);
        if (!MessageDigest.isEqual(computed, stored)) {
          entries.clear();
          throw new IOException("KeyStore integrity check failed.");
        }
      } else {
        loadStore(in);
        byte[] stored = new byte[20];
        in.readFully(stored);
      }
    }

    private void loadStore(DataInputStream in) throws IOException {
      int type = in.read();
      while (type > BKS_NULL) {
        String alias = in.readUTF();
        Date date = new Date(in.readLong());
        int chainLength = in.readInt();
        Certificate[] chain = null;
        if (chainLength != 0) {
          chain = new Certificate[chainLength];
          for (int i = 0; i < chainLength; i++) chain[i] = decodeCertificate(in);
        }
        Entry e = new Entry(alias);
        e.type = type;
        e.date = date;
        e.chain = chain;
        switch (type) {
          case BKS_CERTIFICATE:
            e.cert = decodeCertificate(in);
            break;
          case BKS_KEY:
            try {
              e.key = decodeKey(in);
            } catch (IOException x) {
              throw x;
            } catch (Exception x) {
              throw new IOException("Unable to decode a key: " + x, x);
            }
            break;
          case BKS_SECRET:
          case BKS_SEALED: {
            byte[] b = new byte[in.readInt()];
            in.readFully(b);
            e.sealed = b;
            break;
          }
          default:
            throw new IOException("Unknown object type in store.");
        }
        entries.put(alias, e);
        type = in.read();
      }
    }

    public void engineStore(OutputStream stream, char[] password) throws IOException, NoSuchAlgorithmException, CertificateException {
      DataOutputStream out = new DataOutputStream(stream);
      byte[] salt = new byte[20];
      random.nextBytes(salt);
      int iterations = 1024 + (random.nextInt() & 0x3ff);
      out.writeInt(writeVersion);
      out.writeInt(salt.length);
      out.write(salt);
      out.writeInt(iterations);
      byte[] key = Pbe.pkcs12("SHA-1", Pbe.pkcs12Password(password), salt, iterations, Pbe.MAC, writeVersion != 2 ? 2 : 20);
      Macs.Hmac mac = new Macs.Hmac("SHA-1", key);
      ByteArrayOutputStream body = new ByteArrayOutputStream();
      DataOutputStream d = new DataOutputStream(body);
      for (Entry e : entries.values()) {
        d.write(e.isKey() ? (e.type == BKS_KEY || e.type == BKS_SECRET ? e.type : BKS_SEALED) : BKS_CERTIFICATE);
        d.writeUTF(e.alias);
        d.writeLong(e.date.getTime());
        Certificate[] chain = e.chain;
        if (chain == null) {
          d.writeInt(0);
        } else {
          d.writeInt(chain.length);
          for (Certificate c : chain) encodeCertificate(c, d);
        }
        if (!e.isKey()) {
          encodeCertificate(e.cert, d);
        } else if (e.type == BKS_KEY) {
          encodeKey(e.key, d);
        } else {
          d.writeInt(e.sealed.length);
          d.write(e.sealed);
        }
      }
      d.write(BKS_NULL);
      d.flush();
      byte[] b = body.toByteArray();
      mac.update(b, 0, b.length);
      out.write(b);
      out.write(mac.doFinal());
      out.flush();
    }
  }

  /** a stream that passes what it reads through a MAC */
  static final class MacInputStream extends java.io.FilterInputStream {
    private final Macs.Hmac mac;
    MacInputStream(InputStream in, Macs.Hmac mac) { super(in); this.mac = mac; }
    public int read() throws IOException {
      int b = in.read();
      if (b >= 0) mac.update(new byte[] {(byte) b}, 0, 1);
      return b;
    }
    public int read(byte[] b, int off, int len) throws IOException {
      int n = in.read(b, off, len);
      if (n > 0) mac.update(b, off, n);
      return n;
    }
  }

  // ------------------------------------------------------------------ AndroidCAStore

  /** the system's CA certificates (none are installed in the page) and the user's added ones: an empty, read-only store */
  public static final class CaStore extends Base {
    String k(String alias) { return alias; }
    public Key engineGetKey(String alias, char[] password) { return null; }
    public void engineSetKeyEntry(String alias, Key key, char[] password, Certificate[] chain) { throw new UnsupportedOperationException(); }
    public void engineSetKeyEntry(String alias, byte[] key, Certificate[] chain) { throw new UnsupportedOperationException(); }
    public void engineSetCertificateEntry(String alias, Certificate cert) { throw new UnsupportedOperationException(); }
    public void engineDeleteEntry(String alias) { throw new UnsupportedOperationException(); }
    public void engineStore(OutputStream stream, char[] password) { throw new UnsupportedOperationException(); }
    public void engineLoad(InputStream stream, char[] password) {
      if (stream != null) throw new IllegalArgumentException("stream != null");
    }
  }
}
