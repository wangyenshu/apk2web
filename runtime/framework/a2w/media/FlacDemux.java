package a2w.media;

import android.media.MediaFormat;

/**
 * Native FLAC files: as the platform's extractor, which decodes them, one sample per frame of 16-bit PCM
 * (audio/raw); the Vorbis comments and picture as metadata.
 */
final class FlacDemux extends Demux {
  final int start;
  FlacDemux(byte[] d, int id3) { super(d); start = id3; }

  @Override protected void parse() {
    readId3(0);
    int o = start + 4;
    FlacDecoder dec = null;
    while (o + 4 <= d.length) {
      int type = d[o] & 0x7f, len = u24(d, o + 1);
      boolean last = (d[o] & 0x80) != 0;
      int b = o + 4;
      if (type == 0 && len >= 34) dec = new FlacDecoder(d, b);
      else if (type == 4) readVorbisComments(slice(d, b, len), 0);
      else if (type == 6) flacPicture(d, b);
      o = b + len;
      if (last) break;
    }
    if (dec == null) return;
    final FlacDecoder fd = dec;
    Track t = new Track(MediaFormat.MIMETYPE_AUDIO_RAW) {
      @Override public byte[] sample(byte[] src, int i) { return fd.decode(src, (int) rawOffset(i), (int) rawOffset(i) + rawSize(i)); }
      @Override public int sampleSize(byte[] src, int i) {
        int[] h = fd.header(src, (int) rawOffset(i), (int) rawOffset(i) + rawSize(i));
        return h == null ? 0 : h[1] * (h[3] < 8 ? h[3] + 1 : 2) * 2;
      }
    };
    t.format.setInteger(MediaFormat.KEY_SAMPLE_RATE, dec.sampleRate);
    t.format.setInteger(MediaFormat.KEY_CHANNEL_COUNT, dec.channels);
    t.format.setInteger("bits-per-sample", 16);
    t.format.setInteger(MediaFormat.KEY_PCM_ENCODING, android.media.AudioFormat.ENCODING_PCM_16BIT);
    t.format.setInteger(MediaFormat.KEY_CHANNEL_MASK, dec.channels == 1 ? 1 : dec.channels == 2 ? 3 : (1 << dec.channels) - 1);
    // frames: from one valid header to the next
    int prev = -1;
    long prevTime = 0;
    long samples = 0;
    int[] prevH = null;
    for (int p = o; p + 6 <= d.length; p++) {
      if ((d[p] & 0xff) != 0xff || (d[p + 1] & 0xfe) != 0xf8) continue;
      int[] h = dec.header(d, p, d.length);
      if (h == null) continue;
      if (prev >= 0 && crc16(d, prev, p) != 0) continue;   // a sync code inside the frame: not the next one
      if (prev >= 0) { t.add(prev, p - prev, prevTime, SYNC); samples += prevH[1]; }
      long num = (long) h[5] << 32 | (h[6] & 0xffffffffL);
      boolean variable = (d[p + 1] & 1) != 0;
      long first = variable ? num : num * (dec.minBlock == dec.maxBlock ? dec.minBlock : h[1]);
      prevTime = first * 1000000L / dec.sampleRate;
      prev = p; prevH = h;
      p += h[0] - 1;
    }
    if (prev >= 0) { t.add(prev, d.length - prev, prevTime, SYNC); samples += prevH[1]; }
    long total = dec.totalSamples > 0 ? dec.totalSamples : samples;
    t.durationUs = total * 1000000L / dec.sampleRate;
    t.format.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, Math.max(dec.maxBlock, 4096) * dec.channels * 2);
    tracks.add(t);
    containerMime = "audio/flac";
    finish();
  }

  static final int[] CRC16 = new int[256];
  static {
    for (int i = 0; i < 256; i++) { int c = i << 8; for (int k = 0; k < 8; k++) c = (c & 0x8000) != 0 ? (c << 1) ^ 0x8005 : c << 1; CRC16[i] = c & 0xffff; }
  }
  /** a frame's CRC-16 taken over its bytes and its own CRC (0 when it is whole) */
  static int crc16(byte[] d, int from, int to) {
    int c = 0;
    for (int i = from; i < to; i++) c = ((c << 8) ^ CRC16[((c >> 8) ^ d[i]) & 0xff]) & 0xffff;
    return c;
  }
}
