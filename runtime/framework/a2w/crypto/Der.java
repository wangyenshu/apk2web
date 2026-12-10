package a2w.crypto;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

/** ASN.1 DER: the encodings of keys, signatures, algorithm parameters and certificates. */
public final class Der {
  public static final int BOOLEAN = 0x01, INTEGER = 0x02, BIT_STRING = 0x03, OCTET_STRING = 0x04, NULL = 0x05, OID = 0x06,
      UTF8_STRING = 0x0c, PRINTABLE_STRING = 0x13, T61_STRING = 0x14, IA5_STRING = 0x16, UTC_TIME = 0x17,
      GENERALIZED_TIME = 0x18, BMP_STRING = 0x1e, UNIVERSAL_STRING = 0x1c, SEQUENCE = 0x30, SET = 0x31;

  /** one decoded element: its tag, its contents, and where it sat in the input */
  public static final class Value {
    public final int tag;       // the identifier's first byte
    public final int number;    // the tag number (the high-tag-number form's too)
    public final byte[] data;   // the whole input
    public final int start, contentStart, end;   // [start, end) is the encoding, [contentStart, end) the contents

    Value(int tag, int number, byte[] data, int start, int contentStart, int end) {
      this.tag = tag; this.number = number; this.data = data; this.start = start; this.contentStart = contentStart; this.end = end;
    }

    public boolean isConstructed() { return (tag & 0x20) != 0; }
    public boolean isContext(int n) { return (tag & 0xc0) == 0x80 && number == n; }
    public int length() { return end - contentStart; }
    public byte[] content() { byte[] r = new byte[end - contentStart]; System.arraycopy(data, contentStart, r, 0, r.length); return r; }
    public byte[] encoded() { byte[] r = new byte[end - start]; System.arraycopy(data, start, r, 0, r.length); return r; }

    /** the elements of a constructed value */
    public List<Value> children() throws IOException {
      List<Value> l = new ArrayList<>();
      int p = contentStart;
      while (p < end) { Value v = read(data, p, end); l.add(v); p = v.end; }
      return l;
    }
    public Value child(int i) throws IOException {
      List<Value> c = children();
      if (i >= c.size()) throw new IOException("Missing element " + i);
      return c.get(i);
    }

    public BigInteger integer() throws IOException {
      expect(INTEGER);
      if (length() == 0) throw new IOException("Empty INTEGER");
      return new BigInteger(content());
    }
    public int intValue() throws IOException { return integer().intValueExact(); }
    public byte[] octets() throws IOException { expect(OCTET_STRING); return content(); }
    /** a BIT STRING's bytes (whole bytes: the unused bit count must be 0) */
    public byte[] bits() throws IOException {
      expect(BIT_STRING);
      if (length() < 1) throw new IOException("Empty BIT STRING");
      byte[] r = new byte[length() - 1];
      System.arraycopy(data, contentStart + 1, r, 0, r.length);
      return r;
    }
    public int unusedBits() { return data[contentStart] & 0xff; }
    public String oid() throws IOException {
      expect(OID);
      StringBuilder sb = new StringBuilder();
      long v = 0;
      boolean first = true;
      for (int i = contentStart; i < end; i++) {
        v = (v << 7) | (data[i] & 0x7f);
        if ((data[i] & 0x80) == 0) {
          if (first) {
            int a = v < 40 ? 0 : v < 80 ? 1 : 2;
            sb.append(a).append('.').append(v - 40L * a);
            first = false;
          } else {
            sb.append('.').append(v);
          }
          v = 0;
        }
      }
      return sb.toString();
    }
    public boolean bool() throws IOException { expect(BOOLEAN); return length() == 1 && data[contentStart] != 0; }
    public String string() throws IOException {
      byte[] c = content();
      switch (tag) {
        case BMP_STRING: {
          StringBuilder sb = new StringBuilder();
          for (int i = 0; i + 1 < c.length; i += 2) sb.append((char) (((c[i] & 0xff) << 8) | (c[i + 1] & 0xff)));
          return sb.toString();
        }
        case UNIVERSAL_STRING: {
          StringBuilder sb = new StringBuilder();
          for (int i = 0; i + 3 < c.length; i += 4) sb.appendCodePoint(((c[i] & 0xff) << 24) | ((c[i + 1] & 0xff) << 16) | ((c[i + 2] & 0xff) << 8) | (c[i + 3] & 0xff));
          return sb.toString();
        }
        case PRINTABLE_STRING: case IA5_STRING: case T61_STRING: case UTC_TIME: case GENERALIZED_TIME: {
          StringBuilder sb = new StringBuilder();
          for (byte b : c) sb.append((char) (b & 0xff));
          return sb.toString();
        }
        default:
          return new String(c, java.nio.charset.StandardCharsets.UTF_8);
      }
    }
    public void expect(int t) throws IOException {
      if (tag != t) throw new IOException("Expected tag 0x" + Integer.toHexString(t) + ", found 0x" + Integer.toHexString(tag));
    }
  }

  public static Value read(byte[] in) throws IOException {
    Value v = read(in, 0, in.length);
    if (v.end != in.length) throw new IOException("Extra data after the DER value");
    return v;
  }

  public static Value read(byte[] in, int p, int limit) throws IOException {
    if (p + 2 > limit) throw new IOException("Truncated DER value");
    int start = p;
    int tag = in[p++] & 0xff;
    int number = tag & 0x1f;
    if (number == 0x1f) {
      // the high-tag-number form (the AuthorizationList of Keystore's key descriptions)
      number = 0;
      for (int i = 0; ; i++) {
        if (p >= limit || i == 4) throw new IOException("Truncated DER tag");
        int b = in[p++] & 0xff;
        number = (number << 7) | (b & 0x7f);
        if ((b & 0x80) == 0) break;
      }
      if (p >= limit) throw new IOException("Truncated DER value");
    }
    int len = in[p++] & 0xff;
    if (len >= 0x80) {
      int n = len & 0x7f;
      if (n == 0 || n > 4) throw new IOException("Unsupported DER length");
      len = 0;
      for (int i = 0; i < n; i++) {
        if (p >= limit) throw new IOException("Truncated DER length");
        len = (len << 8) | (in[p++] & 0xff);
      }
      if (len < 0) throw new IOException("DER length too large");
    }
    if (p + len > limit || p + len < p) throw new IOException("Truncated DER value");
    return new Value(tag, number, in, start, p, p + len);
  }

  // ------------------------------------------------------------------ encoding

  public static byte[] tlv(int tag, byte[] content) {
    ByteArrayOutputStream o = new ByteArrayOutputStream(content.length + 6);
    o.write(tag);
    int n = content.length;
    if (n < 0x80) o.write(n);
    else if (n < 0x100) { o.write(0x81); o.write(n); }
    else if (n < 0x10000) { o.write(0x82); o.write(n >>> 8); o.write(n); }
    else if (n < 0x1000000) { o.write(0x83); o.write(n >>> 16); o.write(n >>> 8); o.write(n); }
    else { o.write(0x84); o.write(n >>> 24); o.write(n >>> 16); o.write(n >>> 8); o.write(n); }
    o.write(content, 0, n);
    return o.toByteArray();
  }

  public static byte[] seq(byte[]... parts) { return tlv(SEQUENCE, cat(parts)); }
  public static byte[] set(byte[]... parts) { return tlv(SET, cat(parts)); }
  /** context-specific [n]: constructed (explicit) or primitive (implicit) */
  public static byte[] ctx(int n, boolean constructed, byte[] content) { return tlv(0x80 | (constructed ? 0x20 : 0) | n, content); }
  public static byte[] integer(BigInteger v) { return tlv(INTEGER, v.toByteArray()); }
  public static byte[] integer(long v) { return integer(BigInteger.valueOf(v)); }
  public static byte[] octets(byte[] v) { return tlv(OCTET_STRING, v); }
  public static byte[] bits(byte[] v) { byte[] c = new byte[v.length + 1]; System.arraycopy(v, 0, c, 1, v.length); return tlv(BIT_STRING, c); }
  public static byte[] nul() { return new byte[] {NULL, 0}; }
  public static byte[] bool(boolean b) { return new byte[] {BOOLEAN, 1, (byte) (b ? 0xff : 0)}; }
  public static byte[] utf8(String s) { return tlv(UTF8_STRING, s.getBytes(java.nio.charset.StandardCharsets.UTF_8)); }

  public static byte[] oid(String dotted) {
    String[] p = dotted.split("\\.");
    ByteArrayOutputStream o = new ByteArrayOutputStream();
    long first = Long.parseLong(p[0]) * 40 + Long.parseLong(p[1]);
    base128(o, first);
    for (int i = 2; i < p.length; i++) base128(o, Long.parseLong(p[i]));
    return tlv(OID, o.toByteArray());
  }

  private static void base128(ByteArrayOutputStream o, long v) {
    int n = 1;
    for (long t = v >>> 7; t != 0; t >>>= 7) n++;
    for (int i = n - 1; i >= 0; i--) o.write((int) ((v >>> (7 * i)) & 0x7f) | (i > 0 ? 0x80 : 0));
  }

  public static byte[] cat(byte[]... parts) {
    int n = 0;
    for (byte[] b : parts) if (b != null) n += b.length;
    byte[] r = new byte[n];
    int o = 0;
    for (byte[] b : parts) if (b != null) { System.arraycopy(b, 0, r, o, b.length); o += b.length; }
    return r;
  }

  /** an unsigned big-endian integer of exactly len bytes */
  public static byte[] unsigned(BigInteger v, int len) {
    byte[] b = v.toByteArray();
    if (b.length == len) return b;
    byte[] r = new byte[len];
    if (b.length > len) System.arraycopy(b, b.length - len, r, 0, len);
    else System.arraycopy(b, 0, r, len - b.length, b.length);
    return r;
  }
}
