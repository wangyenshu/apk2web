package a2w.pdf;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * (not API) PDF objects (ISO 32000-1 7.3) as the engine holds them: null, Boolean, Integer/Double numbers, {@link Name},
 * {@link Str}, {@link Arr} (a list), {@link Dict}, {@link Stream} and {@link Ref} (an indirect reference, resolved by
 * the {@link PdfFile}).
 */
public final class Obj {
  private Obj() {}

  /** a name (without its slash, #xx escapes undone) */
  public static final class Name {
    public final String name;
    public Name(String name) { this.name = name; }
    @Override public boolean equals(Object o) { return o instanceof Name && ((Name) o).name.equals(name); }
    @Override public int hashCode() { return name.hashCode(); }
    @Override public String toString() { return "/" + name; }
  }
  /** a string's bytes (literal or hexadecimal) */
  public static final class Str {
    public byte[] bytes;
    public final boolean hex;
    public Str(byte[] bytes, boolean hex) { this.bytes = bytes; this.hex = hex; }
    /** a text string (7.9.2.2): UTF-16BE with a byte order mark, UTF-8 with one, else PDFDocEncoding */
    public String text() { return Obj.text(bytes); }
    @Override public String toString() { return text(); }
  }
  /** an indirect reference */
  public static final class Ref {
    public final int num, gen;
    public Ref(int num, int gen) { this.num = num; this.gen = gen; }
    @Override public boolean equals(Object o) { return o instanceof Ref && ((Ref) o).num == num && ((Ref) o).gen == gen; }
    @Override public int hashCode() { return num * 31 + gen; }
    @Override public String toString() { return num + " " + gen + " R"; }
  }
  /** an array */
  public static final class Arr extends ArrayList<Object> {
    public Arr() {}
    public Arr(List<?> l) { super(l); }
  }
  /** a dictionary (keys without their slash, in the file's order) */
  public static class Dict extends LinkedHashMap<String, Object> {
    public Dict() {}
    public Dict(Map<String, Object> m) { super(m); }
  }
  /** a stream: its dictionary and its raw (still encoded, maybe encrypted) bytes */
  public static final class Stream {
    public final Dict dict;
    public byte[] raw;
    /** the object it is (for decryption), 0 for a stream not stored as an object */
    public int num, gen;
    /** set once decrypted */
    public boolean decrypted;
    public Stream(Dict dict, byte[] raw) { this.dict = dict; this.raw = raw; }
  }
  /** the end of a dictionary's or array's tokens, an operator in a content stream */
  public static final class Op {
    public final String op;
    public Op(String op) { this.op = op; }
    @Override public String toString() { return op; }
  }

  // ---------------------------------------------------------------- helpers
  public static boolean isName(Object o, String n) { return o instanceof Name && ((Name) o).name.equals(n); }
  public static String name(Object o) { return o instanceof Name ? ((Name) o).name : null; }
  public static double num(Object o, double dflt) { return o instanceof Number ? ((Number) o).doubleValue() : dflt; }
  public static int integer(Object o, int dflt) { return o instanceof Number ? ((Number) o).intValue() : dflt; }
  public static String text(byte[] b) {
    if (b.length >= 2 && (b[0] & 0xff) == 0xfe && (b[1] & 0xff) == 0xff) return new String(b, 2, b.length - 2, StandardCharsets.UTF_16BE);
    if (b.length >= 3 && (b[0] & 0xff) == 0xef && (b[1] & 0xff) == 0xbb && (b[2] & 0xff) == 0xbf) return new String(b, 3, b.length - 3, StandardCharsets.UTF_8);
    StringBuilder s = new StringBuilder(b.length);
    for (byte x : b) s.append(PDF_DOC[x & 0xff]);
    return s.toString();
  }
  /** a text string's bytes: PDFDocEncoding when it covers the text, else UTF-16BE with its byte order mark */
  public static byte[] textBytes(String s) {
    byte[] out = new byte[s.length()];
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      int code = -1;
      if (c < 0x80 && c >= 0x20 || c == '\n' || c == '\r' || c == '\t') code = c;
      else for (int k = 0; k < 256; k++) if (PDF_DOC[k] == c) { code = k; break; }
      if (code < 0) {
        byte[] u = s.getBytes(StandardCharsets.UTF_16BE);
        byte[] r = new byte[u.length + 2];
        r[0] = (byte) 0xfe;
        r[1] = (byte) 0xff;
        System.arraycopy(u, 0, r, 2, u.length);
        return r;
      }
      out[i] = (byte) code;
    }
    return out;
  }

  /** PDFDocEncoding (Annex D.2): Latin-1 with typographic marks in 0x18-0x1f and 0x80-0x9f */
  static final char[] PDF_DOC = new char[256];
  static {
    for (int i = 0; i < 256; i++) PDF_DOC[i] = (char) i;
    char[] low = {0x02d8, 0x02c7, 0x02c6, 0x02d9, 0x02dd, 0x02db, 0x02da, 0x02dc};
    for (int i = 0; i < 8; i++) PDF_DOC[0x18 + i] = low[i];
    char[] high = {0x2022, 0x2020, 0x2021, 0x2026, 0x2014, 0x2013, 0x0192, 0x2044, 0x2039, 0x203a, 0x2212, 0x2030, 0x201e, 0x201c,
        0x201d, 0x2018, 0x2019, 0x201a, 0x2122, 0xfb01, 0xfb02, 0x0141, 0x0152, 0x0160, 0x0178, 0x017d, 0x0131, 0x0142, 0x0153,
        0x0161, 0x017e, 0xfffd};
    for (int i = 0; i < 32; i++) PDF_DOC[0x80 + i] = high[i];
    PDF_DOC[0xa0] = 0x20ac;
    PDF_DOC[0xad] = 0xfffd;
  }
}
