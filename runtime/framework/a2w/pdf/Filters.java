package a2w.pdf;

import java.io.ByteArrayOutputStream;
import java.util.List;

/**
 * (not API) The standard stream filters (ISO 32000-1 7.4): FlateDecode and LZWDecode (with PNG and TIFF predictors),
 * ASCIIHexDecode, ASCII85Decode and RunLengthDecode; the image filters (DCTDecode, JPXDecode, CCITTFaxDecode,
 * JBIG2Decode) are left to the image code, which gets the bytes before them.
 */
public final class Filters {
  private Filters() {}

  public static final java.util.Set<String> IMAGE_FILTERS = new java.util.HashSet<>(java.util.Arrays.asList(
      "DCTDecode", "DCT", "JPXDecode", "CCITTFaxDecode", "CCF", "JBIG2Decode"));

  /** the stream's data with its filters undone, stopping before an image filter (its name in last[0]) */
  public static byte[] decode(PdfFile f, Obj.Stream s, String[] last) {
    byte[] data = f.decrypt(s);
    Object filter = f.resolve(s.dict.get("Filter"));
    Object parms = f.resolve(s.dict.get("DecodeParms"));
    if (parms == null) parms = f.resolve(s.dict.get("DP"));
    if (filter == null) return data;
    List<Object> filters = filter instanceof List ? (List<Object>) filter : java.util.Collections.singletonList(filter);
    for (int i = 0; i < filters.size(); i++) {
      String name = Obj.name(f.resolve(filters.get(i)));
      Object p = parms instanceof List ? (i < ((List<?>) parms).size() ? f.resolve(((List<?>) parms).get(i)) : null) : parms;
      Obj.Dict dp = p instanceof Obj.Dict ? (Obj.Dict) p : null;
      if (name == null) continue;
      if (IMAGE_FILTERS.contains(name)) {
        if (last != null) last[0] = name;
        return data;
      }
      data = apply(f, name, data, dp);
    }
    return data;
  }

  public static byte[] apply(PdfFile f, String name, byte[] data, Obj.Dict dp) {
    switch (name) {
      case "FlateDecode": case "Fl": return predict(f, inflate(data), dp);
      case "LZWDecode": case "LZW": {
        int early = dp == null ? 1 : Obj.integer(f == null ? dp.get("EarlyChange") : f.resolve(dp.get("EarlyChange")), 1);
        return predict(f, lzw(data, early), dp);
      }
      case "ASCIIHexDecode": case "AHx": return asciiHex(data);
      case "ASCII85Decode": case "A85": return ascii85(data);
      case "RunLengthDecode": case "RL": return runLength(data);
      case "Crypt": return data;
      default: return data;
    }
  }

  /** zlib data, as much as can be read (a truncated or damaged stream gives what came before the damage) */
  public static byte[] inflate(byte[] data) {
    ByteArrayOutputStream out = new ByteArrayOutputStream(Math.max(64, data.length * 3));
    boolean raw = data.length < 2 || ((data[0] & 0x0f) != 8) || (((data[0] & 0xff) << 8 | (data[1] & 0xff)) % 31 != 0);
    java.util.zip.Inflater inf = new java.util.zip.Inflater(raw);
    inf.setInput(data);
    byte[] buf = new byte[16384];
    try {
      while (!inf.finished()) {
        int n = inf.inflate(buf);
        if (n == 0) {
          if (inf.needsInput() || inf.needsDictionary()) break;
        }
        out.write(buf, 0, n);
      }
    } catch (java.util.zip.DataFormatException e) {
      // what was inflated
    } finally {
      inf.end();
    }
    return out.toByteArray();
  }

  /** PNG predictors (10-15) per row, TIFF predictor 2 */
  static byte[] predict(PdfFile f, byte[] data, Obj.Dict dp) {
    if (dp == null) return data;
    java.util.function.Function<String, Object> get = k -> f == null ? dp.get(k) : f.resolve(dp.get(k));
    int predictor = Obj.integer(get.apply("Predictor"), 1);
    if (predictor <= 1) return data;
    int colors = Math.max(1, Obj.integer(get.apply("Colors"), 1));
    int bpc = Math.max(1, Obj.integer(get.apply("BitsPerComponent"), 8));
    int columns = Math.max(1, Obj.integer(get.apply("Columns"), 1));
    int bpp = Math.max(1, (colors * bpc + 7) / 8);
    int rowBytes = (colors * bpc * columns + 7) / 8;
    ByteArrayOutputStream out = new ByteArrayOutputStream(data.length);
    if (predictor == 2) {   // TIFF: each component minus its left neighbour (8-bit components)
      for (int r = 0; r + rowBytes <= data.length; r += rowBytes) {
        byte[] row = java.util.Arrays.copyOfRange(data, r, r + rowBytes);
        if (bpc == 8) for (int i = colors; i < rowBytes; i++) row[i] = (byte) (row[i] + row[i - colors]);
        out.write(row, 0, rowBytes);
      }
      return out.toByteArray();
    }
    byte[] prev = new byte[rowBytes];
    int p = 0;
    while (p < data.length) {
      int type = data[p++] & 0xff;
      byte[] row = new byte[rowBytes];
      int n = Math.min(rowBytes, data.length - p);
      System.arraycopy(data, p, row, 0, n);
      p += n;
      for (int i = 0; i < rowBytes; i++) {
        int a = i >= bpp ? row[i - bpp] & 0xff : 0, up = prev[i] & 0xff, c = i >= bpp ? prev[i - bpp] & 0xff : 0;
        int x = row[i] & 0xff;
        switch (type) {
          case 1: x += a; break;
          case 2: x += up; break;
          case 3: x += (a + up) >> 1; break;
          case 4: {
            int pa = Math.abs(up - c), pb = Math.abs(a - c), pc = Math.abs(a + up - 2 * c);
            x += pa <= pb && pa <= pc ? a : pb <= pc ? up : c;
            break;
          }
          default: break;
        }
        row[i] = (byte) x;
      }
      out.write(row, 0, rowBytes);
      prev = row;
    }
    return out.toByteArray();
  }

  static byte[] lzw(byte[] data, int early) {
    ByteArrayOutputStream out = new ByteArrayOutputStream(data.length * 2);
    byte[][] table = new byte[4096][];
    for (int i = 0; i < 256; i++) table[i] = new byte[] {(byte) i};
    int next = 258, width = 9;
    long bits = 0;
    int nbits = 0, p = 0;
    byte[] prev = null;
    while (true) {
      while (nbits < width && p < data.length) { bits = (bits << 8) | (data[p++] & 0xff); nbits += 8; }
      if (nbits < width) break;
      int code = (int) ((bits >> (nbits - width)) & ((1 << width) - 1));
      nbits -= width;
      if (code == 256) { next = 258; width = 9; prev = null; continue; }
      if (code == 257) break;
      byte[] entry;
      if (code < next && table[code] != null) entry = table[code];
      else if (prev != null) { entry = java.util.Arrays.copyOf(prev, prev.length + 1); entry[prev.length] = prev[0]; }
      else break;
      out.write(entry, 0, entry.length);
      if (prev != null && next < 4096) {
        byte[] add = java.util.Arrays.copyOf(prev, prev.length + 1);
        add[prev.length] = entry[0];
        table[next++] = add;
      }
      prev = entry;
      if (next + early >= (1 << width) && width < 12) width++;
    }
    return out.toByteArray();
  }

  static byte[] asciiHex(byte[] data) {
    ByteArrayOutputStream out = new ByteArrayOutputStream(data.length / 2);
    int hi = -1;
    for (byte x : data) {
      if (x == '>') break;
      int v = Lexer.hexv(x);
      if (v < 0) continue;
      if (hi < 0) hi = v;
      else { out.write(hi * 16 + v); hi = -1; }
    }
    if (hi >= 0) out.write(hi * 16);
    return out.toByteArray();
  }

  static byte[] ascii85(byte[] data) {
    ByteArrayOutputStream out = new ByteArrayOutputStream(data.length);
    int i = 0;
    if (data.length >= 2 && data[0] == '<' && data[1] == '~') i = 2;
    long acc = 0;
    int n = 0;
    for (; i < data.length; i++) {
      int c = data[i] & 0xff;
      if (c == '~') break;
      if (Lexer.white(c)) continue;
      if (c == 'z' && n == 0) { out.write(0); out.write(0); out.write(0); out.write(0); continue; }
      if (c < '!' || c > 'u') continue;
      acc = acc * 85 + (c - '!');
      if (++n == 5) {
        for (int k = 3; k >= 0; k--) out.write((int) (acc >> (8 * k)) & 0xff);
        acc = 0;
        n = 0;
      }
    }
    if (n > 1) {
      for (int k = n; k < 5; k++) acc = acc * 85 + 84;
      for (int k = 3; k >= 5 - n; k--) out.write((int) (acc >> (8 * k)) & 0xff);
    }
    return out.toByteArray();
  }

  static byte[] runLength(byte[] data) {
    ByteArrayOutputStream out = new ByteArrayOutputStream(data.length * 2);
    int i = 0;
    while (i < data.length) {
      int len = data[i++] & 0xff;
      if (len == 128) break;
      if (len < 128) {
        int n = Math.min(len + 1, data.length - i);
        out.write(data, i, n);
        i += n;
      } else if (i < data.length) {
        int b = data[i++] & 0xff;
        for (int k = 0; k < 257 - len; k++) out.write(b);
      }
    }
    return out.toByteArray();
  }
}
