package a2w.media;

import android.media.MediaFormat;

/** The codecs that run here in Java: raw PCM, G.711, FLAC decoding and encoding. */
final class JavaEngines {
  private JavaEngines() {}

  /** c2.android.raw.decoder: PCM in, the same PCM out */
  static final class Raw extends Engine {
    Raw() { super(MediaFormat.MIMETYPE_AUDIO_RAW, false); }
    @Override public void configure(MediaFormat f, boolean toSurface) {
      input = f;
      output = pcmFormat(integer(f, MediaFormat.KEY_SAMPLE_RATE, 44100), integer(f, MediaFormat.KEY_CHANNEL_COUNT, 2),
          integer(f, MediaFormat.KEY_PCM_ENCODING, android.media.AudioFormat.ENCODING_PCM_16BIT));
    }
    boolean announced;
    @Override public void queue(byte[] d, long pts, int flags) {
      if (!announced) { emitFormat(output); announced = true; }
      if ((flags & FLAG_CONFIG) != 0) return;
      if (d.length > 0) emit(d, pts, flags & ~FLAG_EOS);
      if ((flags & FLAG_EOS) != 0) emitEos(pts);
    }
    @Override public void flush() { super.flush(); }
  }

  /** c2.android.g711.*.decoder: A-law or mu-law in, 16-bit PCM out */
  static final class G711 extends Engine {
    final boolean aLaw;
    boolean announced;
    G711(boolean aLaw) { super(aLaw ? MediaFormat.MIMETYPE_AUDIO_G711_ALAW : MediaFormat.MIMETYPE_AUDIO_G711_MLAW, false); this.aLaw = aLaw; }
    @Override public void configure(MediaFormat f, boolean toSurface) {
      input = f;
      output = pcmFormat(integer(f, MediaFormat.KEY_SAMPLE_RATE, 8000), integer(f, MediaFormat.KEY_CHANNEL_COUNT, 1), android.media.AudioFormat.ENCODING_PCM_16BIT);
    }
    @Override public void queue(byte[] d, long pts, int flags) {
      if (!announced) { emitFormat(output); announced = true; }
      if ((flags & FLAG_CONFIG) != 0) return;
      if (d.length > 0) emit(Pcm.g711(d, aLaw), pts, 0);
      if ((flags & FLAG_EOS) != 0) emitEos(pts);
    }
  }

  /** c2.android.flac.decoder: FLAC frames (after "fLaC" and the metadata as csd-0) in, 16-bit PCM out */
  static final class FlacDec extends Engine {
    FlacDecoder dec;
    boolean announced;
    FlacDec() { super(MediaFormat.MIMETYPE_AUDIO_FLAC, false); }
    @Override public void configure(MediaFormat f, boolean toSurface) {
      input = f;
      byte[] csd = buffer(f, "csd-0");
      if (csd != null) header(csd);
      output = pcmFormat(dec != null ? dec.sampleRate : integer(f, MediaFormat.KEY_SAMPLE_RATE, 44100),
          dec != null ? dec.channels : integer(f, MediaFormat.KEY_CHANNEL_COUNT, 2), android.media.AudioFormat.ENCODING_PCM_16BIT);
    }
    void header(byte[] csd) {
      int si = FlacDecoder.streamInfo(csd);
      if (si >= 0) dec = new FlacDecoder(csd, si);
    }
    @Override public void queue(byte[] d, long pts, int flags) {
      if ((flags & FLAG_CONFIG) != 0) { header(d); if (dec != null) output = pcmFormat(dec.sampleRate, dec.channels, android.media.AudioFormat.ENCODING_PCM_16BIT); return; }
      if (d.length >= 4 && Demux.startsWith(d, 0, "fLaC")) { header(d); return; }
      if (dec == null && d.length >= 6) {   // no header: what the first frame says, at 16 bits
        dec = new FlacDecoder(new byte[34], 0);
        dec.bitsPerSample = 16;
      }
      if (!announced) { emitFormat(output); announced = true; }
      if (d.length > 0 && dec != null) {
        byte[] pcm = dec.decode(d, 0, d.length);
        if (pcm.length > 0) emit(pcm, pts, 0);
      }
      if ((flags & FLAG_EOS) != 0) emitEos(pts);
    }
  }

  /** c2.android.flac.encoder: 16-bit PCM in, a "fLaC" + STREAMINFO config buffer, then FLAC frames */
  static final class FlacEnc extends Engine {
    FlacEncoder enc;
    long firstPts = -1, samplesOut;
    java.io.ByteArrayOutputStream pending = new java.io.ByteArrayOutputStream();
    FlacEnc() { super(MediaFormat.MIMETYPE_AUDIO_FLAC, true); }
    @Override public void configure(MediaFormat f, boolean toSurface) {
      input = f;
      int rate = integer(f, MediaFormat.KEY_SAMPLE_RATE, -1), ch = integer(f, MediaFormat.KEY_CHANNEL_COUNT, -1);
      if (rate <= 0 || ch <= 0 || ch > 2) throw new IllegalArgumentException("sample rate and channel count are required");
      enc = new FlacEncoder(rate, ch, integer(f, MediaFormat.KEY_FLAC_COMPRESSION_LEVEL, 5));
      output = new MediaFormat();
      output.setString(MediaFormat.KEY_MIME, MediaFormat.MIMETYPE_AUDIO_FLAC);
      output.setInteger(MediaFormat.KEY_SAMPLE_RATE, rate);
      output.setInteger(MediaFormat.KEY_CHANNEL_COUNT, ch);
      output.setByteBuffer("csd-0", java.nio.ByteBuffer.wrap(enc.header()));
    }
    boolean started;
    @Override public void queue(byte[] d, long pts, int flags) {
      if (!started) {
        started = true;
        emitFormat(output);
        emit(enc.header(), 0, FLAG_CONFIG);
      }
      if (firstPts < 0) firstPts = pts;
      pending.write(d, 0, d.length);
      byte[] all = pending.toByteArray();
      int frame = enc.blockSize * enc.channels * 2, at = 0;
      while (all.length - at >= frame) {
        emitBlock(all, at, enc.blockSize);
        at += frame;
      }
      boolean eos = (flags & FLAG_EOS) != 0;
      if (eos && all.length - at >= enc.channels * 2) {
        int n = (all.length - at) / (enc.channels * 2);
        emitBlock(all, at, n);
        at += n * enc.channels * 2;
      }
      pending.reset();
      pending.write(all, at, all.length - at);
      if (eos) emitEos(firstPts + samplesOut * 1000000L / enc.sampleRate);
    }
    void emitBlock(byte[] pcm, int off, int n) {
      long pts = firstPts + samplesOut * 1000000L / enc.sampleRate;
      emit(enc.frame(pcm, off, n), pts, FLAG_KEY);
      samplesOut += n;
    }
    @Override public void flush() { super.flush(); pending.reset(); firstPts = -1; samplesOut = 0; }
  }
}
