package a2w.pdf;

import java.io.ByteArrayOutputStream;

/**
 * (not API) Reads PDF objects from bytes (ISO 32000-1 7.2, 7.3): numbers, names, literal and hexadecimal strings,
 * arrays, dictionaries, references ("n g R", when a resolver is given) and, in content streams, operators. Lenient
 * as readers are: stray tokens are skipped, a missing end closes what is open.
 */
public final class Lexer {
  public final byte[] b;
  public int pos;
  public final int end;
  /** whether "n g R" is read as a reference (not in content streams) */
  public boolean refs = true;

  public Lexer(byte[] b) { this(b, 0, b.length); }
  public Lexer(byte[] b, int start, int end) { this.b = b; this.pos = start; this.end = Math.min(end, b.length); }

  public static boolean white(int c) { return c == 0 || c == 9 || c == 10 || c == 12 || c == 13 || c == 32; }
  public static boolean delim(int c) { return c == '(' || c == ')' || c == '<' || c == '>' || c == '[' || c == ']' || c == '{' || c == '}' || c == '/' || c == '%'; }

  public void skipWhite() {
    while (pos < end) {
      int c = b[pos] & 0xff;
      if (white(c)) { pos++; continue; }
      if (c == '%') { while (pos < end && b[pos] != 10 && b[pos] != 13) pos++; continue; }
      break;
    }
  }
  public boolean atEnd() { skipWhite(); return pos >= end; }
  public int peek() { return pos < end ? b[pos] & 0xff : -1; }

  /** a keyword or bare token at pos (no object syntax), or null */
  public String word() {
    skipWhite();
    int s = pos;
    while (pos < end && !white(b[pos] & 0xff) && !delim(b[pos] & 0xff)) pos++;
    return pos > s ? new String(b, s, pos - s, java.nio.charset.StandardCharsets.ISO_8859_1) : null;
  }

  /** the next object (an {@link Obj.Op} for an operator or a closing ] or >>), or null at the end */
  public Object next() {
    skipWhite();
    if (pos >= end) return null;
    int c = b[pos] & 0xff;
    switch (c) {
      case '/': return name();
      case '(': return literal();
      case '[': {
        pos++;
        Obj.Arr a = new Obj.Arr();
        while (true) {
          Object o = next();
          if (o == null) return a;
          if (o instanceof Obj.Op) {
            String op = ((Obj.Op) o).op;
            if (op.equals("]")) return a;
            if (op.equals("R") && refs) { ref(a); continue; }
            if (op.equals("null")) { a.add(null); continue; }
            continue;   // stray token
          }
          a.add(o);
        }
      }
      case ']': pos++; return new Obj.Op("]");
      case '<':
        if (pos + 1 < end && b[pos + 1] == '<') {
          pos += 2;
          return dict();
        }
        return hex();
      case '>':
        pos++;
        if (pos < end && b[pos] == '>') pos++;
        return new Obj.Op(">>");
      case '{': pos++; return new Obj.Op("{");
      case '}': pos++; return new Obj.Op("}");
      case ')': pos++; return next();
      default: break;
    }
    if (c == '+' || c == '-' || c == '.' || (c >= '0' && c <= '9')) {
      Object n = number();
      if (n != null) return n;
    }
    String w = word();
    if (w == null) { pos++; return next(); }
    switch (w) {
      case "true": return Boolean.TRUE;
      case "false": return Boolean.FALSE;
      default: return new Obj.Op(w);
    }
  }
  /** turns the last two integers of the array and an R into a reference */
  private static void ref(Obj.Arr a) {
    int n = a.size();
    if (n >= 2 && a.get(n - 1) instanceof Integer && a.get(n - 2) instanceof Integer) {
      int gen = (Integer) a.remove(n - 1), num = (Integer) a.remove(n - 2);
      a.add(new Obj.Ref(num, gen));
    }
  }
  private Obj.Dict dict() {
    Obj.Dict d = new Obj.Dict();
    String key = null;
    java.util.ArrayList<Object> vals = new java.util.ArrayList<>();
    while (true) {
      Object o = next();
      if (o == null) break;
      if (o instanceof Obj.Op) {
        String op = ((Obj.Op) o).op;
        if (op.equals(">>")) break;
        if (op.equals("R") && refs && vals.size() >= 2 && vals.get(vals.size() - 1) instanceof Integer && vals.get(vals.size() - 2) instanceof Integer) {
          int gen = (Integer) vals.remove(vals.size() - 1), num = (Integer) vals.remove(vals.size() - 1);
          vals.add(new Obj.Ref(num, gen));
          continue;
        }
        if (op.equals("null")) { vals.add(null); continue; }
        continue;
      }
      if (o instanceof Obj.Name && (key == null || !vals.isEmpty())) {
        if (key != null) d.put(key, vals.get(0));
        key = ((Obj.Name) o).name;
        vals.clear();
        continue;
      }
      vals.add(o);
    }
    if (key != null && !vals.isEmpty()) d.put(key, vals.get(0));
    else if (key != null) d.put(key, null);
    return d;
  }
  private Obj.Name name() {
    pos++;
    ByteArrayOutputStream o = new ByteArrayOutputStream();
    while (pos < end) {
      int c = b[pos] & 0xff;
      if (white(c) || delim(c)) break;
      if (c == '#' && pos + 2 < end && hexv(b[pos + 1]) >= 0 && hexv(b[pos + 2]) >= 0) {
        o.write(hexv(b[pos + 1]) * 16 + hexv(b[pos + 2]));
        pos += 3;
        continue;
      }
      o.write(c);
      pos++;
    }
    byte[] r = o.toByteArray();
    String s = new String(r, java.nio.charset.StandardCharsets.UTF_8);
    if (s.indexOf('\ufffd') >= 0) s = new String(r, java.nio.charset.StandardCharsets.ISO_8859_1);   // not UTF-8: bytes as Latin-1
    return new Obj.Name(s);
  }
  static int hexv(int c) {
    if (c >= '0' && c <= '9') return c - '0';
    if (c >= 'a' && c <= 'f') return c - 'a' + 10;
    if (c >= 'A' && c <= 'F') return c - 'A' + 10;
    return -1;
  }
  private Obj.Str hex() {
    pos++;
    ByteArrayOutputStream o = new ByteArrayOutputStream();
    int hi = -1;
    while (pos < end) {
      int c = b[pos++] & 0xff;
      if (c == '>') break;
      int v = hexv(c);
      if (v < 0) continue;
      if (hi < 0) hi = v;
      else { o.write(hi * 16 + v); hi = -1; }
    }
    if (hi >= 0) o.write(hi * 16);
    return new Obj.Str(o.toByteArray(), true);
  }
  private Obj.Str literal() {
    pos++;
    ByteArrayOutputStream o = new ByteArrayOutputStream();
    int depth = 1;
    while (pos < end) {
      int c = b[pos++] & 0xff;
      if (c == '(') depth++;
      else if (c == ')') { if (--depth == 0) break; }
      else if (c == '\\') {
        if (pos >= end) break;
        int e = b[pos++] & 0xff;
        switch (e) {
          case 'n': o.write(10); continue;
          case 'r': o.write(13); continue;
          case 't': o.write(9); continue;
          case 'b': o.write(8); continue;
          case 'f': o.write(12); continue;
          case 13: if (pos < end && b[pos] == 10) pos++; continue;
          case 10: continue;
          default:
            if (e >= '0' && e <= '7') {
              int v = e - '0';
              for (int k = 0; k < 2 && pos < end && b[pos] >= '0' && b[pos] <= '7'; k++) v = v * 8 + (b[pos++] - '0');
              o.write(v & 0xff);
            } else {
              o.write(e);
            }
            continue;
        }
      } else if (c == 13) {   // an end of line is a newline
        if (pos < end && b[pos] == 10) pos++;
        o.write(10);
        continue;
      }
      o.write(c);
    }
    return new Obj.Str(o.toByteArray(), false);
  }
  private Object number() {
    int s = pos;
    boolean dot = false, digits = false;
    if (b[pos] == '+' || b[pos] == '-') pos++;
    while (pos < end) {
      int c = b[pos] & 0xff;
      if (c >= '0' && c <= '9') { digits = true; pos++; }
      else if (c == '.' && !dot) { dot = true; pos++; }
      else if (c == '-' && digits) { pos++; }   // a stray minus sign inside a number ("0.-5")
      else break;
    }
    if (!digits) { pos = s; return null; }
    String t = new String(b, s, pos - s, java.nio.charset.StandardCharsets.ISO_8859_1).replaceAll("(?<=.)-", "");
    try {
      if (!dot) {
        long v = Long.parseLong(t.startsWith("+") ? t.substring(1) : t);
        if (v >= Integer.MIN_VALUE && v <= Integer.MAX_VALUE) return (int) v;
        return (double) v;
      }
      return Double.parseDouble(t);
    } catch (NumberFormatException e) {
      return 0;
    }
  }

  /** reads a whole object at pos, references included ("n g R" after two integers) */
  public Object object() {
    Object o = next();
    if (o instanceof Integer && refs) {
      int save = pos;
      Object g = next();
      if (g instanceof Integer) {
        int save2 = pos;
        Object r = next();
        if (r instanceof Obj.Op && ((Obj.Op) r).op.equals("R")) return new Obj.Ref((Integer) o, (Integer) g);
        pos = save2;
      }
      pos = save;
    }
    if (o instanceof Obj.Op && ((Obj.Op) o).op.equals("null")) return null;
    return o;
  }
}
