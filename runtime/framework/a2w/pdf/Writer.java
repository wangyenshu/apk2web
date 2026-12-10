package a2w.pdf;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * (not API) Writes PDF: objects serialized (ISO 32000-1 7.3), a whole document rewritten without its encryption (its
 * objects as they decrypt, object and cross-reference streams written out as plain objects), or the changes appended
 * to an unencrypted document as an incremental update (7.5.6).
 */
final class Writer {
  private Writer() {}

  static void write(ByteArrayOutputStream o, String s) { byte[] b = s.getBytes(StandardCharsets.ISO_8859_1); o.write(b, 0, b.length); }

  static void object(ByteArrayOutputStream o, Object v) {
    if (v == null) { write(o, "null"); return; }
    if (v instanceof Boolean) { write(o, v.toString()); return; }
    if (v instanceof Integer || v instanceof Long) { write(o, v.toString()); return; }
    if (v instanceof Number) { write(o, number(((Number) v).doubleValue())); return; }
    if (v instanceof Obj.Name) { name(o, ((Obj.Name) v).name); return; }
    if (v instanceof Obj.Ref) { write(o, ((Obj.Ref) v).num + " " + ((Obj.Ref) v).gen + " R"); return; }
    if (v instanceof Obj.Str) { string(o, ((Obj.Str) v).bytes); return; }
    if (v instanceof List) {
      write(o, "[");
      boolean first = true;
      for (Object x : (List<?>) v) { if (!first) write(o, " "); first = false; object(o, x); }
      write(o, "]");
      return;
    }
    if (v instanceof Map) {
      write(o, "<<");
      for (Map.Entry<?, ?> e : ((Map<?, ?>) v).entrySet()) {
        if (String.valueOf(e.getKey()).startsWith("$")) continue;
        name(o, String.valueOf(e.getKey()));
        write(o, " ");
        object(o, e.getValue());
      }
      write(o, ">>");
      return;
    }
    write(o, "null");
  }
  static String number(double d) {
    if (d == Math.rint(d) && Math.abs(d) < 1e15) return Long.toString((long) d);
    String s = String.format(java.util.Locale.ROOT, "%.6f", d);
    while (s.endsWith("0")) s = s.substring(0, s.length() - 1);
    if (s.endsWith(".")) s = s.substring(0, s.length() - 1);
    return s;
  }
  static void name(ByteArrayOutputStream o, String n) {
    o.write('/');
    for (byte b : n.getBytes(StandardCharsets.UTF_8)) {
      int c = b & 0xff;
      if (c < 0x21 || c > 0x7e || c == '#' || Lexer.delim(c)) write(o, String.format("#%02X", c));
      else o.write(c);
    }
  }
  static void string(ByteArrayOutputStream o, byte[] b) {
    boolean binary = false;
    for (byte x : b) if ((x & 0xff) < 0x20 && x != 10 && x != 13 && x != 9 || (x & 0xff) > 0x7e) { binary = true; break; }
    if (binary) {
      o.write('<');
      for (byte x : b) write(o, String.format("%02X", x & 0xff));
      o.write('>');
      return;
    }
    o.write('(');
    for (byte x : b) {
      if (x == '(' || x == ')' || x == '\\') o.write('\\');
      if (x == 13) { write(o, "\\r"); continue; }
      o.write(x);
    }
    o.write(')');
  }
  private static void indirect(ByteArrayOutputStream o, int num, int gen, Object v, byte[] streamData) {
    write(o, num + " " + gen + " obj\n");
    if (v instanceof Obj.Stream) {
      Obj.Stream s = (Obj.Stream) v;
      Obj.Dict d = new Obj.Dict(s.dict);
      d.put("Length", streamData.length);
      object(o, d);
      write(o, "\nstream\n");
      o.write(streamData, 0, streamData.length);
      write(o, "\nendstream");
    } else {
      object(o, v);
    }
    write(o, "\nendobj\n");
  }

  /** the whole document rewritten, decrypted (no /Encrypt), with its changes */
  static byte[] rewrite(PdfFile f) {
    ByteArrayOutputStream o = new ByteArrayOutputStream(f.data.length + 1024);
    write(o, "%PDF-1.7\n%âãÏÓ\n");
    java.util.TreeMap<Integer, Integer> offsets = new java.util.TreeMap<>();
    int max = 0;
    for (int num : f.objectNumbers()) {
      if (f.encryptRef != null && f.encryptRef.num == num) continue;
      Object v = f.get(num);
      if (v instanceof Obj.Stream) {
        String type = Obj.name(((Obj.Stream) v).dict.get("Type"));
        if ("XRef".equals(type) || "ObjStm".equals(type)) continue;
      }
      if (v == null) continue;
      offsets.put(num, o.size());
      byte[] data = v instanceof Obj.Stream ? f.decrypt((Obj.Stream) v) : null;
      indirect(o, num, 0, v, data);
      max = Math.max(max, num);
    }
    int xref = o.size();
    write(o, "xref\n0 " + (max + 1) + "\n0000000000 65535 f \n");
    for (int i = 1; i <= max; i++) {
      Integer off = offsets.get(i);
      write(o, off == null ? "0000000000 65535 f \n" : String.format("%010d 00000 n \n", off));
    }
    Obj.Dict t = new Obj.Dict();
    t.put("Size", max + 1);
    t.put("Root", f.trailer.get("Root"));
    if (f.trailer.containsKey("Info")) t.put("Info", f.trailer.get("Info"));
    if (f.trailer.containsKey("ID")) t.put("ID", f.resolve(f.trailer.get("ID")));
    write(o, "trailer\n");
    object(o, t);
    write(o, "\nstartxref\n" + xref + "\n%%EOF\n");
    return o.toByteArray();
  }

  /** the document's bytes with its changes appended as an incremental update */
  static byte[] incremental(PdfFile f) {
    if (f.changed.isEmpty()) return f.data;
    ByteArrayOutputStream o = new ByteArrayOutputStream(f.data.length + 4096);
    o.write(f.data, 0, f.data.length);
    if (f.data.length > 0 && f.data[f.data.length - 1] != '\n') write(o, "\n");
    java.util.TreeMap<Integer, Integer> offsets = new java.util.TreeMap<>();
    for (Map.Entry<Integer, Object> e : new java.util.TreeMap<>(f.changed).entrySet()) {
      offsets.put(e.getKey(), o.size());
      Object v = e.getValue();
      byte[] data = v instanceof Obj.Stream ? f.decrypt((Obj.Stream) v) : null;
      indirect(o, e.getKey(), f.generation(e.getKey()), v, data);
    }
    int xref = o.size();
    write(o, "xref\n");
    for (Map.Entry<Integer, Integer> e : offsets.entrySet()) {
      write(o, e.getKey() + " 1\n" + String.format("%010d %05d n \n", e.getValue(), f.generation(e.getKey())));
    }
    Obj.Dict t = new Obj.Dict();
    int size = Math.max(f.maxObject, offsets.isEmpty() ? 0 : offsets.lastKey()) + 1;
    t.put("Size", size);
    t.put("Root", f.trailer.get("Root"));
    if (f.trailer.containsKey("Info")) t.put("Info", f.trailer.get("Info"));
    if (f.trailer.containsKey("ID")) t.put("ID", f.resolve(f.trailer.get("ID")));
    t.put("Prev", previousXref(f));
    write(o, "trailer\n");
    object(o, t);
    write(o, "\nstartxref\n" + xref + "\n%%EOF\n");
    return o.toByteArray();
  }
  private static int previousXref(PdfFile f) {
    int sx = PdfFile.lastIndexOf(f.data, "startxref".getBytes(), f.data.length - 9);
    if (sx < 0) return 0;
    Lexer l = new Lexer(f.data, sx + 9, f.data.length);
    return Obj.integer(l.next(), 0);
  }
}
