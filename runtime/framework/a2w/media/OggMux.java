package a2w.media;

import android.media.MediaFormat;

/** Ogg Opus output (RFC 7845): the OpusHead and OpusTags pages, then the packets in pages of up to 255 segments. */
final class OggMux extends Mux {
  OggMux() { super(OGG); }

  @Override public boolean accepts(String m) { return m.equals(MediaFormat.MIMETYPE_AUDIO_OPUS) && tracks.isEmpty(); }

  int serial = 0x41323457, seq;

  @Override public byte[] finish() {
    Out f = new Out();
    if (tracks.isEmpty()) return f.toByteArray();
    T t = tracks.get(0);
    byte[] head = t.csd(0);
    if (head == null || !Demux.startsWith(head, 0, "OpusHead")) {
      int ch = t.integer(MediaFormat.KEY_CHANNEL_COUNT, 2);
      Out h = new Out();
      h.ascii("OpusHead"); h.u8(1); h.u8(ch); h.le16(312); h.le32(t.integer(MediaFormat.KEY_SAMPLE_RATE, 48000)); h.le16(0); h.u8(0);
      head = h.toByteArray();
    }
    page(f, new byte[][] {head}, 0, 2);
    Out tags = new Out();
    tags.ascii("OpusTags"); tags.le32(7); tags.ascii("Android"); tags.le32(0);
    page(f, new byte[][] {tags.toByteArray()}, 0, 0);
    long granule = 0;
    java.util.ArrayList<byte[]> pending = new java.util.ArrayList<>();
    int segs = 0;
    for (int i = 0; i < t.samples.size(); i++) {
      byte[] p = t.samples.get(i).data;
      int need = p.length / 255 + 1;
      if (segs + need > 255 && !pending.isEmpty()) {
        page(f, pending.toArray(new byte[0][]), granule, 0);
        pending.clear(); segs = 0;
      }
      pending.add(p); segs += need;
      granule += Demux.opusSamples(p, 0, p.length);
    }
    page(f, pending.toArray(new byte[0][]), granule, 4);
    return f.toByteArray();
  }

  void page(Out f, byte[][] packets, long granule, int type) {
    Out lacing = new Out(); int size = 0;
    for (byte[] p : packets) { int n = p.length; while (n >= 255) { lacing.u8(255); n -= 255; } lacing.u8(n); size += p.length; }
    Out o = new Out();
    o.ascii("OggS"); o.u8(0); o.u8(type); o.le64(granule); o.le32(serial); o.le32(seq++); o.le32(0);
    byte[] lace = lacing.toByteArray();
    o.u8(lace.length); o.bytes(lace);
    for (byte[] p : packets) o.bytes(p);
    byte[] page = o.toByteArray();
    int crc = crc(page);
    page[22] = (byte) crc; page[23] = (byte) (crc >> 8); page[24] = (byte) (crc >> 16); page[25] = (byte) (crc >>> 24);
    f.bytes(page);
  }

  static final int[] CRC = new int[256];
  static {
    for (int i = 0; i < 256; i++) { int r = i << 24; for (int k = 0; k < 8; k++) r = (r & 0x80000000) != 0 ? (r << 1) ^ 0x04c11db7 : r << 1; CRC[i] = r; }
  }
  static int crc(byte[] b) {
    int c = 0;
    for (byte x : b) c = (c << 8) ^ CRC[((c >>> 24) ^ x) & 0xff];
    return c;
  }
}
