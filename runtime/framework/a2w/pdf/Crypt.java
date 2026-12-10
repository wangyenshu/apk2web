package a2w.pdf;

import java.nio.charset.StandardCharsets;

/**
 * (not API) The standard security handler (ISO 32000-1 7.6.3, ISO 32000-2 7.6.4): RC4 (revisions 2-4, 40 to 128 bit
 * keys), AES-128 (AESV2) and AES-256 (AESV3, revisions 5 and 6), authenticated with the user password (or the owner
 * password, which opens the document as well); strings and streams are decrypted with each object's key.
 */
final class Crypt {
  private final byte[] key;
  final int revision;
  /** the methods for streams and strings: "V2" (RC4), "AESV2", "AESV3", "Identity" */
  private final String streamMethod, stringMethod;
  final boolean encryptMetadata;

  private Crypt(byte[] key, int revision, String streamMethod, String stringMethod, boolean encryptMetadata) {
    this.key = key;
    this.revision = revision;
    this.streamMethod = streamMethod;
    this.stringMethod = stringMethod;
    this.encryptMetadata = encryptMetadata;
  }

  static final byte[] PAD = {
      (byte) 0x28, (byte) 0xBF, (byte) 0x4E, (byte) 0x5E, (byte) 0x4E, (byte) 0x75, (byte) 0x8A, (byte) 0x41, (byte) 0x64, (byte) 0x00,
      (byte) 0x4E, (byte) 0x56, (byte) 0xFF, (byte) 0xFA, (byte) 0x01, (byte) 0x08, (byte) 0x2E, (byte) 0x2E, (byte) 0x00, (byte) 0xB6,
      (byte) 0xD0, (byte) 0x68, (byte) 0x3E, (byte) 0x80, (byte) 0x2F, (byte) 0x0C, (byte) 0xA9, (byte) 0xFE, (byte) 0x64, (byte) 0x53,
      (byte) 0x69, (byte) 0x7A};

  /** the handler for the trailer's /Encrypt with the password, or null when the password does not open it */
  static Crypt open(PdfFile f, Obj.Dict enc, byte[] id0, String password) throws PdfFile.PdfException {
    if (!"Standard".equals(Obj.name(f.resolve(enc.get("Filter"))))) throw new PdfFile.PdfException("unsupported security handler");
    int v = Obj.integer(f.resolve(enc.get("V")), 0), r = Obj.integer(f.resolve(enc.get("R")), 2);
    int length = Obj.integer(f.resolve(enc.get("Length")), 40);
    byte[] o = bytes(f.resolve(enc.get("O"))), u = bytes(f.resolve(enc.get("U")));
    int p = Obj.integer(f.resolve(enc.get("P")), 0);
    boolean meta = !Boolean.FALSE.equals(f.resolve(enc.get("EncryptMetadata")));
    String stm = "V2", str = "V2";
    if (v >= 4) {
      Obj.Dict cf = f.resolve(enc.get("CF")) instanceof Obj.Dict ? (Obj.Dict) f.resolve(enc.get("CF")) : new Obj.Dict();
      stm = method(f, cf, Obj.name(f.resolve(enc.get("StmF"))));
      str = method(f, cf, Obj.name(f.resolve(enc.get("StrF"))));
      Object cfm = null;
      for (Object x : cf.values()) if (f.resolve(x) instanceof Obj.Dict) cfm = f.resolve(((Obj.Dict) f.resolve(x)).get("Length"));
      if (cfm instanceof Number && ((Number) cfm).intValue() <= 32 && v == 4) length = ((Number) cfm).intValue() * 8;
      if (v == 4 && length < 40) length = 128;
    }
    byte[] pw = password == null ? new byte[0] : password.getBytes(r >= 5 ? StandardCharsets.UTF_8 : StandardCharsets.ISO_8859_1);
    byte[] key;
    if (r >= 5) {
      byte[] oe = bytes(f.resolve(enc.get("OE"))), ue = bytes(f.resolve(enc.get("UE")));
      key = key56(pw, o, u, oe, ue, r);
      if (key == null) return null;
    } else {
      key = key24(pw, o, p, id0, length / 8, r, meta);
      if (!checkUser(key, u, id0, r)) {
        // the owner password: it gives the user password, which gives the key
        byte[] user = ownerToUser(pw, o, length / 8, r);
        key = key24(user, o, p, id0, length / 8, r, meta);
        if (!checkUser(key, u, id0, r)) return null;
      }
    }
    return new Crypt(key, r, stm, str, meta);
  }
  private static String method(PdfFile f, Obj.Dict cf, String filter) {
    if (filter == null || filter.equals("Identity")) return "Identity";
    Object c = f.resolve(cf.get(filter));
    String m = c instanceof Obj.Dict ? Obj.name(f.resolve(((Obj.Dict) c).get("CFM"))) : null;
    return m == null || m.equals("None") ? "Identity" : m;
  }
  static byte[] bytes(Object o) { return o instanceof Obj.Str ? ((Obj.Str) o).bytes : new byte[0]; }

  // ---------------------------------------------------------------- revisions 2-4
  private static byte[] padded(byte[] pw) {
    byte[] r = new byte[32];
    int n = Math.min(32, pw.length);
    System.arraycopy(pw, 0, r, 0, n);
    System.arraycopy(PAD, 0, r, n, 32 - n);
    return r;
  }
  private static byte[] key24(byte[] pw, byte[] o, int p, byte[] id0, int len, int r, boolean meta) {
    a2w.jdk.MessageDigest md = md5();
    md.update(padded(pw));
    md.update(o, 0, Math.min(32, o.length));
    md.update(new byte[] {(byte) p, (byte) (p >> 8), (byte) (p >> 16), (byte) (p >> 24)});
    md.update(id0);
    if (r >= 4 && !meta) md.update(new byte[] {(byte) 0xff, (byte) 0xff, (byte) 0xff, (byte) 0xff});
    byte[] h = md.digest();
    int n = r == 2 ? 5 : Math.max(5, Math.min(16, len));
    if (r >= 3) for (int i = 0; i < 50; i++) { md.reset(); md.update(h, 0, n); h = md.digest(); }
    return java.util.Arrays.copyOf(h, n);
  }
  private static boolean checkUser(byte[] key, byte[] u, byte[] id0, int r) {
    if (r == 2) {
      byte[] c = rc4(key, PAD);
      return java.util.Arrays.equals(c, java.util.Arrays.copyOf(u, 32));
    }
    a2w.jdk.MessageDigest md = md5();
    md.update(PAD);
    md.update(id0);
    byte[] h = rc4(key, md.digest());
    for (int i = 1; i <= 19; i++) {
      byte[] k = new byte[key.length];
      for (int j = 0; j < key.length; j++) k[j] = (byte) (key[j] ^ i);
      h = rc4(k, h);
    }
    return u.length >= 16 && java.util.Arrays.equals(h, java.util.Arrays.copyOf(u, 16));
  }
  private static byte[] ownerToUser(byte[] pw, byte[] o, int len, int r) {
    a2w.jdk.MessageDigest md = md5();
    byte[] h = md.digest(padded(pw));
    int n = r == 2 ? 5 : Math.max(5, Math.min(16, len));
    if (r >= 3) for (int i = 0; i < 50; i++) { md.reset(); h = md.digest(java.util.Arrays.copyOf(h, n)); }
    byte[] k = java.util.Arrays.copyOf(h, n);
    byte[] user = java.util.Arrays.copyOf(o, 32);
    if (r == 2) return rc4(k, user);
    for (int i = 19; i >= 0; i--) {
      byte[] ki = new byte[n];
      for (int j = 0; j < n; j++) ki[j] = (byte) (k[j] ^ i);
      user = rc4(ki, user);
    }
    return user;
  }

  // ---------------------------------------------------------------- revisions 5 and 6 (AES-256)
  private static byte[] key56(byte[] pw, byte[] o, byte[] u, byte[] oe, byte[] ue, int r) {
    if (pw.length > 127) pw = java.util.Arrays.copyOf(pw, 127);
    if (u.length >= 48 && java.util.Arrays.equals(hash(pw, java.util.Arrays.copyOfRange(u, 32, 40), null, r), java.util.Arrays.copyOf(u, 32))) {
      byte[] k = hash(pw, java.util.Arrays.copyOfRange(u, 40, 48), null, r);
      return aesNoIv(k, ue);
    }
    if (o.length >= 48 && u.length >= 48
        && java.util.Arrays.equals(hash(pw, java.util.Arrays.copyOfRange(o, 32, 40), java.util.Arrays.copyOf(u, 48), r), java.util.Arrays.copyOf(o, 32))) {
      byte[] k = hash(pw, java.util.Arrays.copyOfRange(o, 40, 48), java.util.Arrays.copyOf(u, 48), r);
      return aesNoIv(k, oe);
    }
    return null;
  }
  /** revision 5: SHA-256; revision 6: the iterated hash of ISO 32000-2 7.6.4.3.4 */
  private static byte[] hash(byte[] pw, byte[] salt, byte[] udata, int r) {
    try {
      a2w.jdk.MessageDigest sha = a2w.jdk.MessageDigest.getInstance("SHA-256");
      sha.update(pw);
      sha.update(salt);
      if (udata != null) sha.update(udata);
      byte[] k = sha.digest();
      if (r == 5) return k;
      for (int round = 0; ; round++) {
        int unit = pw.length + k.length + (udata != null ? 48 : 0);
        byte[] k1 = new byte[unit * 64];
        for (int i = 0; i < 64; i++) {
          int at = i * unit;
          System.arraycopy(pw, 0, k1, at, pw.length);
          System.arraycopy(k, 0, k1, at + pw.length, k.length);
          if (udata != null) System.arraycopy(udata, 0, k1, at + pw.length + k.length, 48);
        }
        byte[] e = aesCbc(java.util.Arrays.copyOf(k, 16), java.util.Arrays.copyOfRange(k, 16, 32), k1, true);
        int mod = 0;
        for (int i = 0; i < 16; i++) mod += e[i] & 0xff;
        String alg = mod % 3 == 0 ? "SHA-256" : mod % 3 == 1 ? "SHA-384" : "SHA-512";
        k = a2w.jdk.MessageDigest.getInstance(alg).digest(e);
        if (round >= 63 && (e[e.length - 1] & 0xff) <= round - 32) break;
      }
      return java.util.Arrays.copyOf(k, 32);
    } catch (Exception e) {
      return new byte[32];
    }
  }
  private static byte[] aesNoIv(byte[] key, byte[] data) {
    return aesCbc(key, new byte[16], java.util.Arrays.copyOf(data, 32), false);
  }

  // ---------------------------------------------------------------- per object
  private byte[] objectKey(int num, int gen, boolean aes) {
    if (revision >= 5) return key;
    a2w.jdk.MessageDigest md = md5();
    md.update(key);
    md.update(new byte[] {(byte) num, (byte) (num >> 8), (byte) (num >> 16), (byte) gen, (byte) (gen >> 8)});
    if (aes) md.update(new byte[] {0x73, 0x41, 0x6c, 0x54});   // "sAlT"
    byte[] h = md.digest();
    return java.util.Arrays.copyOf(h, Math.min(16, key.length + 5));
  }
  byte[] decryptString(byte[] data, int num, int gen) { return decrypt(stringMethod, data, num, gen); }
  byte[] decryptStream(byte[] data, int num, int gen) { return decrypt(streamMethod, data, num, gen); }
  private byte[] decrypt(String method, byte[] data, int num, int gen) {
    switch (method) {
      case "Identity": return data;
      case "AESV2": case "AESV3": {
        if (data.length < 16) return new byte[0];
        byte[] k = objectKey(num, gen, true);
        byte[] out = aesCbc(k, java.util.Arrays.copyOf(data, 16), java.util.Arrays.copyOfRange(data, 16, data.length - (data.length - 16) % 16), false);
        int pad = out.length > 0 ? out[out.length - 1] & 0xff : 0;
        return pad >= 1 && pad <= 16 && pad <= out.length ? java.util.Arrays.copyOf(out, out.length - pad) : out;
      }
      default: return rc4(objectKey(num, gen, false), data);
    }
  }

  // ---------------------------------------------------------------- primitives
  static a2w.jdk.MessageDigest md5() {
    try {
      return a2w.jdk.MessageDigest.getInstance("MD5");
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }
  static byte[] rc4(byte[] key, byte[] data) {
    int[] s = new int[256];
    for (int i = 0; i < 256; i++) s[i] = i;
    for (int i = 0, j = 0; i < 256; i++) {
      j = (j + s[i] + (key[i % key.length] & 0xff)) & 0xff;
      int t = s[i]; s[i] = s[j]; s[j] = t;
    }
    byte[] out = new byte[data.length];
    for (int k = 0, i = 0, j = 0; k < data.length; k++) {
      i = (i + 1) & 0xff;
      j = (j + s[i]) & 0xff;
      int t = s[i]; s[i] = s[j]; s[j] = t;
      out[k] = (byte) (data[k] ^ s[(s[i] + s[j]) & 0xff]);
    }
    return out;
  }
  /** AES in CBC mode without padding (the caller strips it): a2w.crypto.Aes's blocks */
  static byte[] aesCbc(byte[] key, byte[] iv, byte[] data, boolean encrypt) {
    int n = data.length - data.length % 16;
    byte[] out = new byte[n];
    if (n == 0) return out;
    a2w.crypto.Aes aes = new a2w.crypto.Aes();
    aes.init(encrypt, key);
    byte[] chain = iv.clone(), block = new byte[16], res = new byte[16];
    for (int p = 0; p < n; p += 16) {
      if (encrypt) {
        for (int i = 0; i < 16; i++) block[i] = (byte) (data[p + i] ^ chain[i]);
        aes.processBlock(block, 0, out, p);
        System.arraycopy(out, p, chain, 0, 16);
      } else {
        aes.processBlock(data, p, res, 0);
        for (int i = 0; i < 16; i++) out[p + i] = (byte) (res[i] ^ chain[i]);
        System.arraycopy(data, p, chain, 0, 16);
      }
    }
    return out;
  }
}
