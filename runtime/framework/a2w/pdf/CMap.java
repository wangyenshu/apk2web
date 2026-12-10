package a2w.pdf;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * (not API) A CMap (ISO 32000-1 9.7.5, 9.10.3): its code space ranges (how many bytes a code takes), code to CID
 * mappings (cidchar, cidrange) and, for a ToUnicode CMap, code to Unicode (bfchar, bfrange). The predefined
 * Identity-H/V CMaps are two-byte codes equal to their CIDs; the predefined Unicode CMaps (Uni*-UCS2/UTF16) are
 * two-byte codes that are Unicode.
 */
final class CMap {
  /** code space ranges: {bytes, low, high} */
  final List<long[]> spaces = new ArrayList<>();
  final HashMap<Long, Integer> cids = new HashMap<>();
  final List<long[]> cidRanges = new ArrayList<>();   // {bytes, low, high, firstCid}
  final HashMap<Long, String> unicode = new HashMap<>();
  final List<Object[]> uniRanges = new ArrayList<>();   // {long[]{bytes, low, high}, String start or List<String>}
  boolean identity, unicodeCodes, vertical;

  static CMap identity(boolean vertical) {
    CMap c = new CMap();
    c.identity = true;
    c.vertical = vertical;
    c.spaces.add(new long[] {2, 0, 0xffff});
    return c;
  }
  /** a predefined CMap by name: Identity, the Unicode ones; others are read as two-byte codes */
  static CMap predefined(String name) {
    CMap c = identity(name.endsWith("-V"));
    c.identity = name.startsWith("Identity");
    c.unicodeCodes = name.contains("UCS2") || name.contains("UTF16");
    return c;
  }

  static CMap parse(PdfFile f, byte[] data) {
    CMap c = new CMap();
    Lexer l = new Lexer(data);
    l.refs = false;
    ArrayList<Object> stack = new ArrayList<>();
    while (true) {
      Object o = l.next();
      if (o == null) break;
      if (!(o instanceof Obj.Op)) { stack.add(o); continue; }
      String op = ((Obj.Op) o).op;
      switch (op) {
        case "usecmap": {
          Object n = stack.isEmpty() ? null : stack.get(stack.size() - 1);
          if (n instanceof Obj.Name) c.merge(predefined(((Obj.Name) n).name));
          break;
        }
        case "begincodespacerange": case "begincidrange": case "begincidchar": case "beginbfchar": case "beginbfrange":
          stack.clear();
          break;
        case "endcodespacerange":
          for (int i = 0; i + 1 < stack.size(); i += 2) {
            byte[] lo = bytes(stack.get(i)), hi = bytes(stack.get(i + 1));
            if (lo != null && hi != null) c.spaces.add(new long[] {lo.length, value(lo), value(hi)});
          }
          stack.clear();
          break;
        case "endcidchar":
          for (int i = 0; i + 1 < stack.size(); i += 2) {
            byte[] code = bytes(stack.get(i));
            if (code != null) c.cids.put(key(code), Obj.integer(stack.get(i + 1), 0));
          }
          stack.clear();
          break;
        case "endcidrange":
          for (int i = 0; i + 2 < stack.size(); i += 3) {
            byte[] lo = bytes(stack.get(i)), hi = bytes(stack.get(i + 1));
            if (lo != null && hi != null) c.cidRanges.add(new long[] {lo.length, value(lo), value(hi), Obj.integer(stack.get(i + 2), 0)});
          }
          stack.clear();
          break;
        case "endbfchar":
          for (int i = 0; i + 1 < stack.size(); i += 2) {
            byte[] code = bytes(stack.get(i));
            Object dst = stack.get(i + 1);
            String u = dst instanceof Obj.Str ? utf16(((Obj.Str) dst).bytes) : dst instanceof Obj.Name ? Encodings.unicode(((Obj.Name) dst).name) : null;
            if (code != null && u != null) c.unicode.put(key(code), u);
          }
          stack.clear();
          break;
        case "endbfrange":
          for (int i = 0; i + 2 < stack.size(); i += 3) {
            byte[] lo = bytes(stack.get(i)), hi = bytes(stack.get(i + 1));
            Object dst = stack.get(i + 2);
            if (lo == null || hi == null) continue;
            long[] range = {lo.length, value(lo), value(hi)};
            if (dst instanceof Obj.Str) c.uniRanges.add(new Object[] {range, ((Obj.Str) dst).bytes});
            else if (dst instanceof List) {
              ArrayList<String> l2 = new ArrayList<>();
              for (Object x : (List<?>) dst) l2.add(x instanceof Obj.Str ? utf16(((Obj.Str) x).bytes) : "");
              c.uniRanges.add(new Object[] {range, l2});
            }
          }
          stack.clear();
          break;
        default:
          if (op.equals("WMode")) break;
          stack.clear();
          break;
      }
      if (op.equals("def") && stack.isEmpty()) continue;
    }
    // "/WMode 1 def"
    int w = PdfFile.indexOf(data, "/WMode".getBytes(), 0, data.length);
    if (w >= 0) {
      Lexer l2 = new Lexer(data, w + 6, data.length);
      c.vertical = Obj.integer(l2.next(), 0) == 1;
    }
    return c;
  }
  private void merge(CMap o) {
    if (spaces.isEmpty()) spaces.addAll(o.spaces);
    identity |= o.identity;
    unicodeCodes |= o.unicodeCodes;
    vertical |= o.vertical;
  }
  private static byte[] bytes(Object o) { return o instanceof Obj.Str ? ((Obj.Str) o).bytes : null; }
  private static long value(byte[] b) {
    long v = 0;
    for (byte x : b) v = (v << 8) | (x & 0xff);
    return v;
  }
  private static long key(byte[] b) { return ((long) b.length << 40) | value(b); }
  static String utf16(byte[] b) {
    if (b.length == 1) return String.valueOf((char) (b[0] & 0xff));
    return new String(b, 0, b.length - b.length % 2, java.nio.charset.StandardCharsets.UTF_16BE);
  }

  /** how many bytes the code at p takes (the code space ranges; 1 when there are none) */
  int codeLength(byte[] s, int p) {
    if (spaces.isEmpty()) return 1;
    long v = 0;
    for (int n = 1; n <= 4 && p + n <= s.length; n++) {
      v = (v << 8) | (s[p + n - 1] & 0xff);
      for (long[] r : spaces) if (r[0] == n && v >= r[1] && v <= r[2]) return n;
    }
    // no range matches: the shortest range's length
    int min = 4;
    for (long[] r : spaces) min = (int) Math.min(min, r[0]);
    return Math.max(1, Math.min(min, s.length - p));
  }
  /** a code's CID */
  int cid(int len, long code) {
    if (identity || unicodeCodes) return (int) code;
    Integer c = cids.get(((long) len << 40) | code);
    if (c != null) return c;
    for (long[] r : cidRanges) if (r[0] == len && code >= r[1] && code <= r[2]) return (int) (r[3] + code - r[1]);
    return (int) code;
  }
  /** a code's Unicode text, or null */
  String toUnicode(int len, long code) {
    if (unicodeCodes) return String.valueOf((char) code);
    String u = unicode.get(((long) len << 40) | code);
    if (u != null) return u;
    for (Object[] r : uniRanges) {
      long[] range = (long[]) r[0];
      if (code < range[1] || code > range[2]) continue;
      if (range[0] != len && !(range[0] == 1 && len == 2) && !(range[0] == 2 && len == 1)) continue;
      int off = (int) (code - range[1]);
      if (r[1] instanceof byte[]) {
        byte[] start = ((byte[]) r[1]).clone();
        // the last byte counts up (with carry into the previous ones)
        int carry = off;
        for (int i = start.length - 1; i >= 0 && carry > 0; i--) {
          int v = (start[i] & 0xff) + carry;
          start[i] = (byte) v;
          carry = v >> 8;
        }
        return utf16(start);
      }
      List<String> l = (List<String>) r[1];
      return off < l.size() ? l.get(off) : null;
    }
    return null;
  }
  boolean hasUnicode() { return !unicode.isEmpty() || !uniRanges.isEmpty() || unicodeCodes; }
}
