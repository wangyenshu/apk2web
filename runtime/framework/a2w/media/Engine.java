package a2w.media;

import android.media.MediaFormat;
import java.util.ArrayDeque;

/**
 * What runs a MediaCodec's data: takes input buffers, gives outputs (CodecCore keeps the buffers and states). The
 * Java engines answer at once; BrowserEngine's outputs come from the page's codec as it produces them.
 */
public abstract class Engine {
  public static final int FLAG_KEY = 1, FLAG_CONFIG = 2, FLAG_EOS = 4, FLAG_PARTIAL = 8, FLAG_DECODE_ONLY = 32;

  /** an output: bytes (or a frame kept for a surface), its time and flags; a format change goes before it */
  public static final class Out {
    public byte[] data;
    public long ptsUs;
    public int flags;
    public MediaFormat format;
    public org.teavm.jso.JSObject frame;
    public String error;
    public int width, height;
  }

  protected final ArrayDeque<Out> outs = new ArrayDeque<>();
  public final boolean encoder;
  public final String mime;
  public MediaFormat input;
  /** the current output format (the last one handed on) */
  public MediaFormat output;
  public boolean surface;

  protected Engine(String mime, boolean encoder) { this.mime = mime; this.encoder = encoder; }

  /** checks and takes the format (IllegalArgumentException when it cannot) */
  public abstract void configure(MediaFormat format, boolean toSurface);
  public void start() {}
  /** room for an input buffer now */
  public boolean canQueue() { return true; }
  /** waits up to ms (forever when negative) for room for input */
  public boolean awaitInput(long ms) { return canQueue(); }
  public abstract void queue(byte[] data, long ptsUs, int flags);
  /** (an encoder's input surface) a frame drawn into a canvas */
  public void queueCanvas(org.teavm.jso.JSObject canvas, long ptsUs) {}
  public Out peek() { pull(); return outs.peek(); }
  public Out take() { pull(); return outs.poll(); }
  /** brings in outputs that are ready */
  protected void pull() {}
  /** waits up to ms (forever when negative) for an output */
  public boolean awaitOutput(long ms) { pull(); return !outs.isEmpty(); }
  public void flush() { outs.clear(); }
  public void stop() { flush(); }
  public void release() { outs.clear(); }
  public void requestSync() {}
  /** whether outputs come later, from the page's codec (else they come as input is queued) */
  public boolean waitsOnBrowser() { return false; }
  public void setBitrate(int bitrate) {}
  /** a kept frame as a canvas (and closed) */
  public org.teavm.jso.JSObject frameCanvas(Out o) { return null; }
  public void dropFrame(Out o) {}

  protected void emit(byte[] d, long pts, int flags) { Out o = new Out(); o.data = d; o.ptsUs = pts; o.flags = flags; outs.add(o); }
  protected void emitFormat(MediaFormat f) { Out o = new Out(); o.format = f; outs.add(o); }
  protected void emitEos(long pts) { Out o = new Out(); o.data = new byte[0]; o.ptsUs = pts; o.flags = FLAG_EOS; outs.add(o); }

  static int integer(MediaFormat f, String k, int def) {
    try { return f != null && f.containsKey(k) ? f.getInteger(k) : def; } catch (RuntimeException e) { return def; }
  }
  static byte[] buffer(MediaFormat f, String k) {
    java.nio.ByteBuffer b = f != null && f.containsKey(k) ? f.getByteBuffer(k) : null;
    if (b == null) return null;
    b = b.duplicate(); b.rewind();
    byte[] r = new byte[b.remaining()]; b.get(r);
    return r;
  }
  /** a raw audio output format */
  static MediaFormat pcmFormat(int rate, int channels, int encoding) {
    MediaFormat f = new MediaFormat();
    f.setString(MediaFormat.KEY_MIME, MediaFormat.MIMETYPE_AUDIO_RAW);
    f.setInteger(MediaFormat.KEY_SAMPLE_RATE, rate);
    f.setInteger(MediaFormat.KEY_CHANNEL_COUNT, channels);
    f.setInteger(MediaFormat.KEY_PCM_ENCODING, encoding);
    f.setInteger(MediaFormat.KEY_CHANNEL_MASK, channels == 1 ? 4 : channels == 2 ? 12 : 0);
    return f;
  }

  /** the engine for a codec list entry */
  public static Engine create(CodecList.Entry e) {
    switch (e.engine) {
      case "raw": return new JavaEngines.Raw();
      case "g711": return new JavaEngines.G711(e.mime.endsWith("alaw"));
      case "flac": return new JavaEngines.FlacDec();
      case "flac-encoder": return new JavaEngines.FlacEnc();
      default: return new BrowserEngine(e.mime, e.encoder, e.engine.startsWith("video"));
    }
  }
}
