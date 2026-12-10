package a2w.media;

import android.media.MediaFormat;

/** AMR-NB and AMR-WB files (RFC 4867, section 5): one 20 ms frame per sample. */
final class AmrDemux extends Demux {
  AmrDemux(byte[] d) { super(d); }

  static final int[] NB = {12, 13, 15, 17, 19, 20, 26, 31, 5, 6, 5, 5, 0, 0, 0, 0};
  static final int[] WB = {17, 23, 32, 36, 40, 46, 50, 58, 60, 5, 0, 0, 0, 0, 0, 0};

  @Override protected void parse() {
    boolean wide = startsWith(d, 0, "#!AMR-WB\n");
    int p = wide ? 9 : startsWith(d, 0, "#!AMR\n") ? 6 : -1;
    if (p < 0) return;
    Track t = new Track(wide ? MediaFormat.MIMETYPE_AUDIO_AMR_WB : MediaFormat.MIMETYPE_AUDIO_AMR_NB);
    t.format.setInteger(MediaFormat.KEY_SAMPLE_RATE, wide ? 16000 : 8000);
    t.format.setInteger(MediaFormat.KEY_CHANNEL_COUNT, 1);
    long n = 0;
    while (p < d.length) {
      int ft = (d[p] >> 3) & 15;
      int len = 1 + (wide ? WB : NB)[ft];
      if ((d[p] & 0x83) != 0 && (d[p] & 0x04) == 0 && len == 1 && ft != 15) break;
      t.add(p, Math.min(len, d.length - p), n * 20000L, SYNC);
      n++;
      p += len;
    }
    t.durationUs = n * 20000L;
    t.format.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 61);
    tracks.add(t);
    containerMime = wide ? "audio/amr-wb" : "audio/amr";
    finish();
  }
}
