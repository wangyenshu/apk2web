package a2w.jdk.util;

/** java.util.UUID (TeaVM's lacks constructors and accessors apps use): the JDK's formats and fields. */
public final class UUID implements java.io.Serializable, Comparable<UUID> {
  private final long msb, lsb;
  public UUID(long mostSigBits, long leastSigBits) { msb = mostSigBits; lsb = leastSigBits; }
  public static UUID randomUUID() {
    java.util.Random r = new java.util.Random();
    long m = (r.nextLong() & ~0xF000L) | 0x4000L, l = (r.nextLong() & 0x3FFFFFFFFFFFFFFFL) | 0x8000000000000000L;
    return new UUID(m, l);
  }
  public static UUID nameUUIDFromBytes(byte[] name) {
    byte[] md5;
    try { md5 = a2w.jdk.MessageDigest.getInstance("MD5").digest(name); } catch (Exception e) { throw new InternalError("MD5 not supported"); }
    md5[6] &= 0x0f; md5[6] |= 0x30; md5[8] &= 0x3f; md5[8] |= (byte) 0x80;
    long m = 0, l = 0;
    for (int i = 0; i < 8; i++) m = (m << 8) | (md5[i] & 0xff);
    for (int i = 8; i < 16; i++) l = (l << 8) | (md5[i] & 0xff);
    return new UUID(m, l);
  }
  public static UUID fromString(String name) {
    int len = name.length();
    if (len > 36) throw new IllegalArgumentException("UUID string too large");
    int dash1 = name.indexOf('-', 0);
    int dash2 = name.indexOf('-', dash1 + 1);
    int dash3 = name.indexOf('-', dash2 + 1);
    int dash4 = name.indexOf('-', dash3 + 1);
    int dash5 = name.indexOf('-', dash4 + 1);
    if (dash4 < 0 || dash5 >= 0) throw new IllegalArgumentException("Invalid UUID string: " + name);
    long m = Long.parseLong(name.substring(0, dash1), 16) & 0xffffffffL;
    m <<= 16;
    m |= Long.parseLong(name.substring(dash1 + 1, dash2), 16) & 0xffffL;
    m <<= 16;
    m |= Long.parseLong(name.substring(dash2 + 1, dash3), 16) & 0xffffL;
    long l = Long.parseLong(name.substring(dash3 + 1, dash4), 16) & 0xffffL;
    l <<= 48;
    l |= Long.parseLong(name.substring(dash4 + 1, len), 16) & 0xffffffffffffL;
    return new UUID(m, l);
  }
  public long getMostSignificantBits() { return msb; }
  public long getLeastSignificantBits() { return lsb; }
  public int version() { return (int) ((msb >> 12) & 0x0f); }
  public int variant() { return (int) ((lsb >>> (64 - (lsb >>> 62))) & (lsb >> 63)); }
  public long timestamp() {
    if (version() != 1) throw new UnsupportedOperationException("Not a time-based UUID");
    return (msb & 0x0FFFL) << 48 | ((msb >> 16) & 0x0FFFFL) << 32 | msb >>> 32;
  }
  public int clockSequence() {
    if (version() != 1) throw new UnsupportedOperationException("Not a time-based UUID");
    return (int) ((lsb & 0x3FFF000000000000L) >>> 48);
  }
  public long node() {
    if (version() != 1) throw new UnsupportedOperationException("Not a time-based UUID");
    return lsb & 0x0000FFFFFFFFFFFFL;
  }
  /** the low digits of v, zero-padded (UUID.digits) */
  private static String hex(long v, int digits) { long hi = 1L << (digits * 4); return Long.toHexString(hi | (v & (hi - 1))).substring(1); }
  @Override public String toString() {
    return hex(msb >> 32, 8) + "-" + hex(msb >> 16, 4) + "-" + hex(msb, 4) + "-" + hex(lsb >> 48, 4) + "-" + hex(lsb, 12);
  }
  @Override public int hashCode() { long h = msb ^ lsb; return (int) (h >> 32) ^ (int) h; }
  @Override public boolean equals(Object o) { return o instanceof UUID && ((UUID) o).msb == msb && ((UUID) o).lsb == lsb; }
  @Override public int compareTo(UUID o) { int c = Long.compare(msb, o.msb); return c != 0 ? c : Long.compare(lsb, o.lsb); }
}
