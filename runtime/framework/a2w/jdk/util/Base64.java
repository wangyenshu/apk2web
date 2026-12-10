package a2w.jdk.util;

import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * java.util.Base64 for app code: the basic (RFC 4648), URL-safe and MIME (RFC 2045) codecs. TeaVM's class has no MIME
 * codec and Encoder/Decoder it cannot be given one, so app code links to this one.
 */
public class Base64 {
  private Base64() { }

  static final byte[] STD = alphabet('+', '/'), URL = alphabet('-', '_');
  /** a byte's value in the alphabet, -1 for a byte outside it, -2 for '=' */
  static final int[] STD_VALUES = values(STD), URL_VALUES = values(URL);
  static final byte[] CRLF = {'\r', '\n'};
  static final int MIME_LINE = 76;

  private static byte[] alphabet(char c62, char c63) {
    byte[] a = new byte[64];
    for (int i = 0; i < 26; i++) { a[i] = (byte) ('A' + i); a[26 + i] = (byte) ('a' + i); }
    for (int i = 0; i < 10; i++) a[52 + i] = (byte) ('0' + i);
    a[62] = (byte) c62;
    a[63] = (byte) c63;
    return a;
  }
  private static int[] values(byte[] alphabet) {
    int[] v = new int[256];
    java.util.Arrays.fill(v, -1);
    for (int i = 0; i < 64; i++) v[alphabet[i]] = i;
    v['='] = -2;
    return v;
  }

  private static final Encoder BASIC_ENCODER = new Encoder(STD, null, -1, true);
  private static final Encoder URL_ENCODER = new Encoder(URL, null, -1, true);
  private static final Encoder MIME_ENCODER = new Encoder(STD, CRLF, MIME_LINE, true);
  private static final Decoder BASIC_DECODER = new Decoder(STD_VALUES, false);
  private static final Decoder URL_DECODER = new Decoder(URL_VALUES, false);
  private static final Decoder MIME_DECODER = new Decoder(STD_VALUES, true);

  public static Encoder getEncoder() { return BASIC_ENCODER; }
  public static Encoder getUrlEncoder() { return URL_ENCODER; }
  public static Encoder getMimeEncoder() { return MIME_ENCODER; }

  /** lines of lineLength (rounded down to a multiple of 4) characters at most; none when that is 0 or less */
  public static Encoder getMimeEncoder(int lineLength, byte[] lineSeparator) {
    Objects.requireNonNull(lineSeparator);
    for (byte b : lineSeparator)
      if (STD_VALUES[b & 0xff] != -1) throw new IllegalArgumentException("Illegal base64 line separator character 0x" + Integer.toString(b, 16));
    lineLength &= ~3;
    if (lineLength <= 0) return BASIC_ENCODER;
    return new Encoder(STD, lineSeparator.clone(), lineLength, true);
  }

  public static Decoder getDecoder() { return BASIC_DECODER; }
  public static Decoder getUrlDecoder() { return URL_DECODER; }
  public static Decoder getMimeDecoder() { return MIME_DECODER; }

  /** java.util.Base64.Encoder */
  public static class Encoder {
    private final byte[] alphabet;
    private final byte[] newline;
    private final int lineMax;
    private final boolean padding;

    private Encoder(byte[] alphabet, byte[] newline, int lineMax, boolean padding) {
      this.alphabet = alphabet;
      this.newline = newline;
      this.lineMax = lineMax;
      this.padding = padding;
    }

    private int encodedLength(int n) {
      long len = 4L * (n / 3);
      int rest = n % 3;
      if (rest != 0) len += padding ? 4 : rest + 1;
      if (lineMax > 0 && len > 0) len += (len - 1) / lineMax * newline.length;
      if (len > Integer.MAX_VALUE - 8) throw new OutOfMemoryError("Encoded size is too large");
      return (int) len;
    }

    public byte[] encode(byte[] src) {
      byte[] dst = new byte[encodedLength(src.length)];
      int n = encode(src, 0, src.length, dst);
      return n == dst.length ? dst : java.util.Arrays.copyOf(dst, n);
    }

    public int encode(byte[] src, byte[] dst) {
      if (dst.length < encodedLength(src.length)) throw new IllegalArgumentException("Output byte array is too small for encoding all input bytes");
      return encode(src, 0, src.length, dst);
    }

    public String encodeToString(byte[] src) { return new String(encode(src), StandardCharsets.ISO_8859_1); }

    public ByteBuffer encode(ByteBuffer buffer) {
      byte[] src = new byte[buffer.remaining()];
      buffer.get(src);
      return ByteBuffer.wrap(encode(src));
    }

    public OutputStream wrap(OutputStream os) {
      Objects.requireNonNull(os);
      return new EncodingStream(os, this);
    }

    public Encoder withoutPadding() { return padding ? new Encoder(alphabet, newline, lineMax, false) : this; }

    /** encodes src[from, to) into dst from 0; the characters written */
    private int encode(byte[] src, int from, int to, byte[] dst) {
      int dp = 0, line = 0, sp = from;
      while (to - sp >= 3) {
        if (lineMax > 0 && line == lineMax) { dp = separate(dst, dp); line = 0; }
        int v = (src[sp] & 0xff) << 16 | (src[sp + 1] & 0xff) << 8 | src[sp + 2] & 0xff;
        sp += 3;
        dst[dp++] = alphabet[v >>> 18];
        dst[dp++] = alphabet[v >>> 12 & 63];
        dst[dp++] = alphabet[v >>> 6 & 63];
        dst[dp++] = alphabet[v & 63];
        line += 4;
      }
      int rest = to - sp;
      if (rest > 0) {
        if (lineMax > 0 && line == lineMax) dp = separate(dst, dp);
        dp = tail(src, sp, rest, dst, dp);
      }
      return dp;
    }

    private int separate(byte[] dst, int dp) {
      System.arraycopy(newline, 0, dst, dp, newline.length);
      return dp + newline.length;
    }

    /** the last 1 or 2 bytes, padded if this encoder pads */
    int tail(byte[] src, int sp, int rest, byte[] dst, int dp) {
      int b0 = src[sp] & 0xff;
      dst[dp++] = alphabet[b0 >> 2];
      if (rest == 1) {
        dst[dp++] = alphabet[(b0 << 4) & 63];
        if (padding) { dst[dp++] = '='; dst[dp++] = '='; }
      } else {
        int b1 = src[sp + 1] & 0xff;
        dst[dp++] = alphabet[(b0 << 4) & 63 | b1 >> 4];
        dst[dp++] = alphabet[(b1 << 2) & 63];
        if (padding) dst[dp++] = '=';
      }
      return dp;
    }
  }

  /** what Encoder.wrap returns: whole groups of 3 bytes as they come, the rest when closed */
  private static final class EncodingStream extends FilterOutputStream {
    private final Encoder enc;
    private final byte[] pending = new byte[3];
    private int npending, line;
    private boolean closed;

    EncodingStream(OutputStream out, Encoder enc) {
      super(out);
      this.enc = enc;
    }

    @Override public void write(int b) throws IOException { write(new byte[] {(byte) b}, 0, 1); }

    @Override public void write(byte[] b, int off, int len) throws IOException {
      if (closed) throw new IOException("Stream is closed");
      if (off < 0 || len < 0 || len > b.length - off) throw new ArrayIndexOutOfBoundsException();
      while (len > 0) {
        pending[npending++] = b[off++];
        len--;
        if (npending == 3) {
          group(pending, 0);
          npending = 0;
        }
      }
    }

    private void group(byte[] src, int sp) throws IOException {
      if (enc.lineMax > 0 && line == enc.lineMax) { out.write(enc.newline); line = 0; }
      int v = (src[sp] & 0xff) << 16 | (src[sp + 1] & 0xff) << 8 | src[sp + 2] & 0xff;
      out.write(new byte[] {enc.alphabet[v >>> 18], enc.alphabet[v >>> 12 & 63], enc.alphabet[v >>> 6 & 63], enc.alphabet[v & 63]});
      line += 4;
    }

    @Override public void flush() throws IOException {
      if (closed) throw new IOException("Stream is closed");
      out.flush();
    }

    @Override public void close() throws IOException {
      if (closed) return;
      closed = true;
      if (npending > 0) {
        if (enc.lineMax > 0 && line == enc.lineMax) out.write(enc.newline);
        byte[] t = new byte[4];
        out.write(t, 0, enc.tail(pending, 0, npending, t, 0));
      }
      out.close();
    }
  }

  /** java.util.Base64.Decoder */
  public static class Decoder {
    private final int[] values;
    private final boolean mime;

    private Decoder(int[] values, boolean mime) {
      this.values = values;
      this.mime = mime;
    }

    public byte[] decode(byte[] src) {
      byte[] dst = new byte[decodedLength(src, 0, src.length)];
      int n = decode(src, 0, src.length, dst);
      return n == dst.length ? dst : java.util.Arrays.copyOf(dst, n);
    }

    public byte[] decode(String src) { return decode(src.getBytes(StandardCharsets.ISO_8859_1)); }

    public int decode(byte[] src, byte[] dst) {
      if (dst.length < decodedLength(src, 0, src.length)) throw new IllegalArgumentException("Output byte array is too small for decoding all input bytes");
      return decode(src, 0, src.length, dst);
    }

    public ByteBuffer decode(ByteBuffer buffer) {
      int start = buffer.position();
      byte[] src = new byte[buffer.remaining()];
      buffer.get(src);
      try {
        return ByteBuffer.wrap(decode(src));
      } catch (IllegalArgumentException e) {
        buffer.position(start);
        throw e;
      }
    }

    public InputStream wrap(InputStream is) {
      Objects.requireNonNull(is);
      return new DecodingStream(is, values, mime);
    }

    /** the bytes src[from, to) decodes to (when it is well formed) */
    private int decodedLength(byte[] src, int from, int to) {
      int len = to - from;
      if (len == 0) return 0;
      if (len < 2) {
        if (!mime) throw new IllegalArgumentException("Input byte[] should at least have 2 bytes for base64 bytes");
        if (values[src[from] & 0xff] == -1) return 0;
      }
      int pads = 0;
      if (mime) {
        // only the alphabet counts, up to the first '='
        int chars = 0;
        for (int i = from; i < to; i++) {
          int v = values[src[i] & 0xff];
          if (v == -2) break;
          if (v >= 0) chars++;
        }
        len = chars;
      } else if (src[to - 1] == '=') {
        pads++;
        if (src[to - 2] == '=') pads++;
      }
      if (pads == 0 && (len & 3) != 0) pads = 4 - (len & 3);
      return 3 * (int) ((len + 3L) / 4) - pads;
    }

    private int decode(byte[] src, int sp, int sl, byte[] dst) {
      int dp = 0, bits = 0, shift = 18;
      while (sp < sl) {
        int v = values[src[sp++] & 0xff];
        if (v < 0) {
          if (v == -2) {
            // "xx==" or "xxx=" only
            if (shift == 6 && (sp == sl || src[sp++] != '=') || shift == 18)
              throw new IllegalArgumentException("Input byte array has wrong 4-byte ending unit");
            break;
          }
          if (mime) continue;
          throw new IllegalArgumentException("Illegal base64 character " + Integer.toString(src[sp - 1], 16));
        }
        bits |= v << shift;
        shift -= 6;
        if (shift < 0) {
          dst[dp++] = (byte) (bits >> 16);
          dst[dp++] = (byte) (bits >> 8);
          dst[dp++] = (byte) bits;
          bits = 0;
          shift = 18;
        }
      }
      if (shift == 6) dst[dp++] = (byte) (bits >> 16);
      else if (shift == 0) { dst[dp++] = (byte) (bits >> 16); dst[dp++] = (byte) (bits >> 8); }
      else if (shift == 12) throw new IllegalArgumentException("Last unit does not have enough valid bits");
      // after the padding: nothing (MIME: nothing from the alphabet)
      while (sp < sl) {
        if (mime && values[src[sp++] & 0xff] < 0) continue;
        throw new IllegalArgumentException("Input byte array has incorrect ending byte at " + sp);
      }
      return dp;
    }
  }

  /** what Decoder.wrap returns: decodes as it reads */
  private static final class DecodingStream extends InputStream {
    private final InputStream in;
    private final int[] values;
    private final boolean mime;
    private final byte[] out = new byte[3];
    private int outPos, outLen, bits, nchars;
    private boolean eof, closed;

    DecodingStream(InputStream in, int[] values, boolean mime) {
      this.in = in;
      this.values = values;
      this.mime = mime;
    }

    @Override public int read() throws IOException {
      byte[] b = new byte[1];
      return read(b, 0, 1) == -1 ? -1 : b[0] & 0xff;
    }

    @Override public int read(byte[] b, int off, int len) throws IOException {
      if (closed) throw new IOException("Stream is closed");
      if (off < 0 || len < 0 || len > b.length - off) throw new IndexOutOfBoundsException();
      if (len == 0) return 0;
      int n = 0;
      while (n < len) {
        if (outPos == outLen && !fill()) break;
        b[off + n++] = out[outPos++];
      }
      return n == 0 ? -1 : n;
    }

    /** decodes the next group into out; false at the end */
    private boolean fill() throws IOException {
      outPos = outLen = 0;
      while (!eof) {
        int c = in.read();
        if (c == -1) {
          eof = true;
          return finish();
        }
        int v = values[c];
        if (v == -2) {
          // padding: "xx==" or "xxx=", then the end
          // (the message counts the bits the group still lacks)
          if (nchars < 2) throw new IOException("Illegal base64 ending sequence:" + (24 - 6 * nchars));
          if (nchars == 2) {
            int c2 = in.read();
            if (c2 != '=') throw new IOException("Illegal base64 ending sequence:" + (24 - 6 * nchars));
          }
          eof = true;
          return finish();
        }
        if (v == -1) {
          if (mime) continue;
          throw new IOException("Illegal base64 character 0x" + Integer.toString(c, 16));
        }
        bits = bits << 6 | v;
        if (++nchars == 4) {
          out[0] = (byte) (bits >> 16);
          out[1] = (byte) (bits >> 8);
          out[2] = (byte) bits;
          outLen = 3;
          bits = nchars = 0;
          return true;
        }
      }
      return false;
    }

    private boolean finish() throws IOException {
      if (nchars == 1) throw new IOException("Base64 stream has one un-decoded dangling byte.");
      if (nchars == 2) { out[0] = (byte) (bits >> 4); outLen = 1; }
      else if (nchars == 3) { out[0] = (byte) (bits >> 10); out[1] = (byte) (bits >> 2); outLen = 2; }
      nchars = bits = 0;
      return outLen > 0;
    }

    @Override public int available() throws IOException {
      if (closed) throw new IOException("Stream is closed");
      return in.available();
    }

    @Override public void close() throws IOException {
      if (!closed) {
        closed = true;
        in.close();
      }
    }
  }
}
