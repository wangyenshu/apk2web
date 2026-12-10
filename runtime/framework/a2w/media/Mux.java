package a2w.media;

import android.media.MediaFormat;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;

/** A muxer's tracks and samples, kept until it stops and writes the whole file (MediaMuxer's output formats). */
public abstract class Mux {
  public static final int MPEG_4 = 0, WEBM = 1, THREE_GPP = 2, HEIF = 3, OGG = 4;

  public static final class Sample {
    public final byte[] data; public final long timeUs; public final int flags;
    Sample(byte[] data, long timeUs, int flags) { this.data = data; this.timeUs = timeUs; this.flags = flags; }
    public boolean key() { return (flags & 1) != 0; }
  }
  public static final class T {
    public final MediaFormat format; public final String mime;
    public final ArrayList<Sample> samples = new ArrayList<>();
    public byte[] config;   // codec config buffers written as samples
    public long endUs = -1;   // an empty end-of-stream sample's time: the last sample's end
    T(MediaFormat f) { format = f; mime = f.getString(MediaFormat.KEY_MIME); }
    public boolean video() { return mime.startsWith("video/") || mime.startsWith("image/"); }
    public int integer(String k, int def) { try { return format.containsKey(k) ? format.getInteger(k) : def; } catch (RuntimeException e) { return def; } }
    public byte[] csd(int i) {
      java.nio.ByteBuffer b = format.containsKey("csd-" + i) ? format.getByteBuffer("csd-" + i) : null;
      if (b == null) return i == 0 ? config : null;
      b = b.duplicate(); b.rewind();
      byte[] r = new byte[b.remaining()]; b.get(r);
      return r;
    }
  }

  public final ArrayList<T> tracks = new ArrayList<>();
  public int orientation;
  public float latitude, longitude;
  public boolean hasLocation;
  public final int format;

  protected Mux(int format) { this.format = format; }

  public static Mux create(int format) {
    switch (format) {
      case MPEG_4: case THREE_GPP: case HEIF: return new Mp4Mux(format);
      case WEBM: return new WebmMux();
      case OGG: return new OggMux();
      default: return null;
    }
  }

  /** whether the container takes this track (MediaMuxer's supported codecs) */
  public abstract boolean accepts(String mime);
  public int add(MediaFormat f) { tracks.add(new T(f)); return tracks.size() - 1; }
  public void write(int track, byte[] data, long timeUs, int flags) {
    T t = tracks.get(track);
    if ((flags & 2) != 0) { t.config = t.config == null ? data : Demux.concat(t.config, data); return; }   // BUFFER_FLAG_CODEC_CONFIG
    t.samples.add(new Sample(data, timeUs, flags));
  }
  /** an empty end-of-stream sample: where the track's last sample ends */
  public void end(int track, long timeUs) { tracks.get(track).endUs = timeUs; }
  /** the file */
  public abstract byte[] finish();

  // ------------------------------------------------------------------ writing
  static final class Out extends ByteArrayOutputStream {
    Out() { super(4096); }
    void u8(int v) { write(v); }
    void u16(int v) { write(v >> 8); write(v); }
    void u24(int v) { write(v >> 16); write(v >> 8); write(v); }
    void u32(long v) { write((int) (v >> 24)); write((int) (v >> 16)); write((int) (v >> 8)); write((int) v); }
    void u64(long v) { u32(v >>> 32); u32(v); }
    void le16(int v) { write(v); write(v >> 8); }
    void le32(long v) { write((int) v); write((int) (v >> 8)); write((int) (v >> 16)); write((int) (v >> 24)); }
    void le64(long v) { le32(v); le32(v >>> 32); }
    void bytes(byte[] b) { write(b, 0, b.length); }
    void ascii(String s) { for (int i = 0; i < s.length(); i++) write(s.charAt(i)); }
    void zeros(int n) { for (int i = 0; i < n; i++) write(0); }
    int pos() { return count; }
    void set32(int at, long v) { buf[at] = (byte) (v >> 24); buf[at + 1] = (byte) (v >> 16); buf[at + 2] = (byte) (v >> 8); buf[at + 3] = (byte) v; }
  }

  /** the NAL units of an Annex B stream (each without its start code) */
  public static ArrayList<byte[]> nals(byte[] b) {
    ArrayList<byte[]> r = new ArrayList<>();
    int n = b.length, i = 0, start = -1;
    while (i + 3 <= n) {
      if (b[i] == 0 && b[i + 1] == 0 && (b[i + 2] == 1 || i + 3 < n && b[i + 2] == 0 && b[i + 3] == 1)) {
        int sc = b[i + 2] == 1 ? 3 : 4;
        if (start >= 0) { int e = i; r.add(Demux.slice(b, start, e - start)); }
        i += sc; start = i;
        continue;
      }
      i++;
    }
    if (start >= 0) r.add(Demux.slice(b, start, n - start));
    else if (n > 0) r.add(b);
    return r;
  }
  public static boolean annexB(byte[] b) {
    return b.length >= 4 && b[0] == 0 && b[1] == 0 && (b[2] == 1 || b[2] == 0 && b[3] == 1);
  }
  /** an RBSP without emulation prevention bytes */
  public static byte[] rbsp(byte[] nal, int from) {
    ByteArrayOutputStream o = new ByteArrayOutputStream(nal.length);
    int zeros = 0;
    for (int i = from; i < nal.length; i++) {
      int v = nal[i] & 0xff;
      if (zeros >= 2 && v == 3) { zeros = 0; continue; }
      o.write(v);
      zeros = v == 0 ? zeros + 1 : 0;
    }
    return o.toByteArray();
  }
}
