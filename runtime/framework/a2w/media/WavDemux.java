package a2w.media;

import android.media.MediaFormat;

/**
 * RIFF WAVE files: PCM (handed on as 16-bit samples, as an app's extractor gets them), IEEE float, G.711 and GSM 6.10,
 * in samples of up to 32 KB; the LIST INFO chunk as metadata.
 */
final class WavDemux extends Demux {
  WavDemux(byte[] d) { super(d); }

  static final int PCM = 1, FLOAT = 3, ALAW = 6, MULAW = 7, MSGSM = 0x31, EXTENSIBLE = 0xfffe;

  @Override protected void parse() {
    int p = 12, format = 0, channels = 0, rate = 0, bits = 0, mask = 0;
    int dataOff = -1, dataLen = 0;
    while (p + 8 <= d.length) {
      int id = tag(d, p), len = le32(d, p + 4);
      int b = p + 8;
      if (len < 0) break;
      if (id == fourcc("fmt ") && len >= 16) {
        format = le16(d, b); channels = le16(d, b + 2); rate = le32(d, b + 4); bits = le16(d, b + 14);
        if (format == EXTENSIBLE && len >= 40) { mask = le32(d, b + 20); format = le16(d, b + 24); }
      } else if (id == fourcc("data")) {
        dataOff = b; dataLen = Math.min(len, d.length - b);
        if (len == 0 || len == -1) dataLen = d.length - b;
      } else if (id == fourcc("LIST") && len >= 4 && tag(d, b) == fourcc("INFO")) info(b + 4, Math.min(d.length, b + len));
      p = b + len + (len & 1);
    }
    if (dataOff < 0 || channels <= 0 || rate <= 0) return;
    final int fmt = format, bps = bits, ch = channels;
    String mime;
    switch (format) {
      case PCM: case FLOAT: mime = MediaFormat.MIMETYPE_AUDIO_RAW; break;
      case ALAW: mime = MediaFormat.MIMETYPE_AUDIO_G711_ALAW; break;
      case MULAW: mime = MediaFormat.MIMETYPE_AUDIO_G711_MLAW; break;
      case MSGSM: mime = MediaFormat.MIMETYPE_AUDIO_MSGSM; break;
      default: return;
    }
    if (format == PCM && bits != 8 && bits != 16 && bits != 24 && bits != 32) return;
    if (format == FLOAT && bits != 32) return;
    Track t = new Track(mime) {
      @Override protected byte[] convert(byte[] b) {
        if (fmt == PCM && bps != 16) return Pcm.to16(b, bps, false, false);
        if (fmt == FLOAT) return Pcm.to16(b, 32, false, true);
        return b;
      }
    };
    t.format.setInteger(MediaFormat.KEY_CHANNEL_COUNT, channels);
    t.format.setInteger(MediaFormat.KEY_SAMPLE_RATE, rate);
    t.format.setInteger("bits-per-sample", bits);
    if (mask != 0) t.format.setInteger(MediaFormat.KEY_CHANNEL_MASK, mask);
    else t.format.setInteger(MediaFormat.KEY_CHANNEL_MASK, channels == 1 ? 1 : channels == 2 ? 3 : (1 << channels) - 1);
    if (format == PCM || format == FLOAT) t.format.setInteger(MediaFormat.KEY_PCM_ENCODING, android.media.AudioFormat.ENCODING_PCM_16BIT);
    // samples of whole frames: 32 KB read at a time (16 KB of 8-bit PCM, which doubles; GSM in 65-byte blocks)
    int frame = format == MSGSM ? 65 : Math.max(1, ch * bps / 8);
    int max = format == MSGSM ? 1024 / 65 * 65 : format == PCM && bps == 8 ? 16384 : 32768;
    max -= max % frame;
    if (max <= 0) max = frame;
    long durationUs = format == MSGSM ? (long) dataLen / 65 * 320 * 1000000L / rate : (long) dataLen / frame * 1000000L / rate;
    for (int o = 0; o < dataLen; o += max) {
      int n = Math.min(max, dataLen - o);
      n -= n % frame;
      if (n <= 0) break;
      long timeUs = format == MSGSM ? (long) o * 320 / 65 * 1000000L / rate : (long) o / frame * 1000000L / rate;
      t.add(dataOff + o, n, timeUs, SYNC);
    }
    t.durationUs = durationUs;
    t.format.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 32768);
    tracks.add(t);
    containerMime = "audio/x-wav";
    finish();
  }

  void info(int o, int end) {
    while (o + 8 <= end) {
      int id = tag(d, o), len = le32(d, o + 4);
      if (len < 0) break;
      String v = latin(d, o + 8, Math.min(len, end - o - 8));
      switch (fourccString(id)) {
        case "INAM": put(K_TITLE, v); break;
        case "IART": put(K_ARTIST, v); break;
        case "IPRD": put(K_ALBUM, v); break;
        case "IGNR": put(K_GENRE, v); break;
        case "ICRD": put(K_DATE, v); if (v.length() >= 4) put(K_YEAR, v.substring(0, 4)); break;
        case "ITRK": case "IPRT": put(K_TRACK, v); break;
        default:
      }
      o += 8 + len + (len & 1);
    }
  }
}
