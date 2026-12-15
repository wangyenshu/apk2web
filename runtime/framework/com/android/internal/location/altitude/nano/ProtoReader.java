// (not part of AOSP) the protobuf wire format, as far as the geoid map's messages need it
package com.android.internal.location.altitude.nano;

import java.io.IOException;

final class ProtoReader {
  private final byte[] b;
  private int p;
  ProtoReader(byte[] b) { this.b = b; }
  boolean more() { return p < b.length; }
  long varint() throws IOException {
    long r = 0;
    for (int s = 0; s < 64; s += 7) {
      if (p >= b.length) throw new IOException("truncated message");
      int x = b[p++] & 0xff;
      r |= (long) (x & 0x7f) << s;
      if (x < 0x80) return r;
    }
    throw new IOException("malformed varint");
  }
  int varint32() throws IOException { return (int) varint(); }
  double fixedDouble() throws IOException {
    if (p + 8 > b.length) throw new IOException("truncated message");
    long v = 0;
    for (int i = 7; i >= 0; i--) v = v << 8 | (b[p + i] & 0xff);
    p += 8;
    return Double.longBitsToDouble(v);
  }
  byte[] bytes() throws IOException {
    int n = varint32();
    if (n < 0 || p + n > b.length) throw new IOException("truncated message");
    byte[] r = java.util.Arrays.copyOfRange(b, p, p + n);
    p += n;
    return r;
  }
  void skip(int tag) throws IOException {
    switch (tag & 7) {
      case 0: varint(); break;
      case 1: p += 8; break;
      case 2: bytes(); break;
      case 5: p += 4; break;
      default: throw new IOException("unsupported wire type " + (tag & 7));
    }
  }
}
