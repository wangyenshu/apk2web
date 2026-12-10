package a2w.pdf;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/**
 * (not API) A PDF file read into memory (ISO 32000-1 7.5): the cross-reference sections (tables and streams, with
 * their /Prev chain and hybrid /XRefStm), objects in object streams, the trailer and, with the standard security
 * handler, decryption. A file whose cross references are broken is read by scanning for its objects. Objects are
 * parsed when first asked for; changed objects (form edits) are kept apart for saving.
 */
public final class PdfFile {
  public static final class PdfException extends Exception {
    public PdfException(String m) { super(m); }
  }
  /** a password is needed (or the given one does not open the document) */
  public static final class PasswordException extends Exception {}

  public final byte[] data;
  /** object number -> file offset (positive) or -(object stream number) with its index in idx */
  private final HashMap<Integer, long[]> xref = new HashMap<>();
  private final HashMap<Integer, Object> cache = new HashMap<>();
  /** objects changed or added since loading */
  public final HashMap<Integer, Object> changed = new HashMap<>();
  public Obj.Dict trailer = new Obj.Dict();
  Crypt crypt;
  public Obj.Ref encryptRef;
  private final HashSet<Integer> resolving = new HashSet<>();
  public boolean linearized;
  public int maxObject;

  public PdfFile(byte[] data, String password) throws PdfException, PasswordException {
    this.data = data;
    int start = indexOf(data, "%PDF-".getBytes(), 0, Math.min(data.length, 1024));
    if (start < 0) throw new PdfException("not a PDF file");
    try {
      readXref();
    } catch (RuntimeException e) {
      xref.clear();
      trailer = new Obj.Dict();
    }
    if (xref.isEmpty() || !(resolve(trailer.get("Root")) instanceof Obj.Dict)) rebuild();
    if (!(resolve(trailer.get("Root")) instanceof Obj.Dict)) throw new PdfException("no document catalog");
    Object enc = trailer.get("Encrypt");
    if (enc != null) {
      if (enc instanceof Obj.Ref) encryptRef = (Obj.Ref) enc;
      Object e = resolve(enc);
      if (e instanceof Obj.Dict) {
        Object ids = resolve(trailer.get("ID"));
        byte[] id0 = ids instanceof List && !((List<?>) ids).isEmpty() ? Crypt.bytes(resolve(((List<?>) ids).get(0))) : new byte[0];
        Crypt c = Crypt.open(this, (Obj.Dict) e, id0, password);
        if (c == null) throw new PasswordException();
        crypt = c;
        cache.clear();   // strings parsed before the handler was known are read again
      }
    }
    for (int n : xref.keySet()) maxObject = Math.max(maxObject, n);
    Object first = firstObject();
    linearized = first instanceof Obj.Dict && ((Obj.Dict) first).containsKey("Linearized");
  }
  public boolean encrypted() { return crypt != null; }

  static int indexOf(byte[] b, byte[] what, int from, int to) {
    outer:
    for (int i = Math.max(0, from); i <= Math.min(to, b.length) - what.length; i++) {
      for (int k = 0; k < what.length; k++) if (b[i + k] != what[k]) continue outer;
      return i;
    }
    return -1;
  }
  static int lastIndexOf(byte[] b, byte[] what, int from) {
    outer:
    for (int i = Math.min(from, b.length - what.length); i >= 0; i--) {
      for (int k = 0; k < what.length; k++) if (b[i + k] != what[k]) continue outer;
      return i;
    }
    return -1;
  }

  // ---------------------------------------------------------------- cross references
  private void readXref() {
    int sx = lastIndexOf(data, "startxref".getBytes(), data.length - 9);
    if (sx < 0) return;
    Lexer l = new Lexer(data, sx + 9, data.length);
    Object off = l.next();
    if (!(off instanceof Number)) return;
    long pos = ((Number) off).longValue();
    HashSet<Long> seen = new HashSet<>();
    boolean first = true;
    while (pos > 0 && pos < data.length && seen.add(pos)) {
      Obj.Dict t = readSection((int) pos);
      if (t == null) break;
      if (first) { trailer = t; first = false; }
      else for (Map.Entry<String, Object> e : t.entrySet()) trailer.putIfAbsent(e.getKey(), e.getValue());
      Object stm = t.get("XRefStm");
      if (stm instanceof Number && seen.add(((Number) stm).longValue())) readSection(((Number) stm).intValue());
      Object prev = t.get("Prev");
      pos = prev instanceof Number ? ((Number) prev).longValue() : -1;
    }
  }
  /** one section (a table and its trailer, or a cross-reference stream); entries already known stay (newer wins) */
  private Obj.Dict readSection(int pos) {
    Lexer l = new Lexer(data, pos, data.length);
    l.refs = false;
    l.skipWhite();
    int save = l.pos;
    String w = l.word();
    if ("xref".equals(w)) {
      while (true) {
        l.skipWhite();
        int at = l.pos;
        Object a = l.next();
        if (!(a instanceof Integer)) {
          l.pos = at;
          break;
        }
        Object b = l.next();
        if (!(b instanceof Integer)) break;
        int startNum = (Integer) a, count = (Integer) b;
        for (int i = 0; i < count; i++) {
          Object o = l.next(), g = l.next(), t = l.next();
          if (!(o instanceof Number) || !(t instanceof Obj.Op)) break;
          int num = startNum + i;
          if (xref.containsKey(num)) continue;
          if (((Obj.Op) t).op.equals("n")) xref.put(num, new long[] {((Number) o).longValue(), ((Number) g).intValue()});
          else xref.put(num, null);   // free
        }
      }
      String tr = l.word();
      if (!"trailer".equals(tr)) return new Obj.Dict();
      l.refs = true;
      Object d = l.object();
      return d instanceof Obj.Dict ? (Obj.Dict) d : new Obj.Dict();
    }
    // a cross-reference stream: "n g obj << ... >> stream"
    l.pos = save;
    l.refs = true;
    Object o = parseIndirect(pos, -1);
    if (!(o instanceof Obj.Stream)) return null;
    Obj.Stream s = (Obj.Stream) o;
    if (!"XRef".equals(Obj.name(s.dict.get("Type")))) return null;
    byte[] d = Filters.decode(this, s, null);
    List<?> w2 = (List<?>) s.dict.get("W");
    int[] widths = {Obj.integer(w2.get(0), 1), Obj.integer(w2.get(1), 2), Obj.integer(w2.get(2), 1)};
    Object idx = s.dict.get("Index");
    List<?> index = idx instanceof List ? (List<?>) idx : java.util.Arrays.asList(0, Obj.integer(s.dict.get("Size"), 0));
    int p = 0, rowLen = widths[0] + widths[1] + widths[2];
    for (int k = 0; k + 1 < index.size(); k += 2) {
      int startNum = Obj.integer(index.get(k), 0), count = Obj.integer(index.get(k + 1), 0);
      for (int i = 0; i < count && p + rowLen <= d.length; i++, p += rowLen) {
        long type = widths[0] == 0 ? 1 : field(d, p, widths[0]);
        long f2 = field(d, p + widths[0], widths[1]), f3 = field(d, p + widths[0] + widths[1], widths[2]);
        int num = startNum + i;
        if (xref.containsKey(num)) continue;
        if (type == 1) xref.put(num, new long[] {f2, f3});
        else if (type == 2) xref.put(num, new long[] {-f2, f3});
        else xref.put(num, null);
      }
    }
    return s.dict;
  }
  private static long field(byte[] d, int p, int n) {
    long v = 0;
    for (int i = 0; i < n; i++) v = (v << 8) | (d[p + i] & 0xff);
    return v;
  }
  /** a damaged file: every "n g obj" found, the last trailer (or the catalog found) */
  private void rebuild() {
    xref.clear();
    cache.clear();
    byte[] obj = " obj".getBytes();
    for (int i = indexOf(data, obj, 0, data.length); i >= 0; i = indexOf(data, obj, i + 4, data.length)) {
      int p = i - 1;
      while (p >= 0 && data[p] == ' ') p--;
      int ge = p;
      while (p >= 0 && data[p] >= '0' && data[p] <= '9') p--;
      if (p == ge) continue;
      int gs = p + 1;
      while (p >= 0 && data[p] == ' ') p--;
      int ne = p;
      while (p >= 0 && data[p] >= '0' && data[p] <= '9') p--;
      if (p == ne) continue;
      try {
        int num = Integer.parseInt(new String(data, p + 1, ne - p));
        int gen = Integer.parseInt(new String(data, gs, ge - gs + 1));
        xref.put(num, new long[] {p + 1, gen});
      } catch (NumberFormatException e) {
        // not an object
      }
    }
    // the trailer: the last one in the file, else the catalog among the objects
    int t = lastIndexOf(data, "trailer".getBytes(), data.length - 7);
    if (t >= 0) {
      Lexer l = new Lexer(data, t + 7, data.length);
      Object d = l.object();
      if (d instanceof Obj.Dict) trailer = (Obj.Dict) d;
    }
    if (!(resolve(trailer.get("Root")) instanceof Obj.Dict)) {
      for (int num : new ArrayList<>(xref.keySet())) {
        Object o = get(num);
        if (o instanceof Obj.Dict && "Catalog".equals(Obj.name(((Obj.Dict) o).get("Type")))) { trailer.put("Root", new Obj.Ref(num, 0)); break; }
        if (o instanceof Obj.Stream && "XRef".equals(Obj.name(((Obj.Stream) o).dict.get("Type")))) {
          for (Map.Entry<String, Object> e : ((Obj.Stream) o).dict.entrySet()) if (!trailer.containsKey(e.getKey())) trailer.put(e.getKey(), e.getValue());
        }
      }
      // objects in object streams
      for (int num : new ArrayList<>(xref.keySet())) {
        Object o = get(num);
        if (o instanceof Obj.Stream && "ObjStm".equals(Obj.name(((Obj.Stream) o).dict.get("Type")))) indexObjStm(num, (Obj.Stream) o);
      }
      if (!(resolve(trailer.get("Root")) instanceof Obj.Dict)) {
        for (int num : new ArrayList<>(xref.keySet())) {
          Object o = get(num);
          if (o instanceof Obj.Dict && "Catalog".equals(Obj.name(((Obj.Dict) o).get("Type")))) { trailer.put("Root", new Obj.Ref(num, 0)); break; }
        }
      }
    }
  }
  private void indexObjStm(int stmNum, Obj.Stream s) {
    int n = Obj.integer(s.dict.get("N"), 0);
    for (int i = 0; i < n; i++) {
      // the numbers are read when an object is asked for
      int num = objStmNumber(s, i);
      if (num >= 0 && !xref.containsKey(num)) xref.put(num, new long[] {-stmNum, i});
    }
  }
  private final HashMap<Integer, int[]> objStmHeaders = new HashMap<>();
  private final HashMap<Integer, byte[]> objStmData = new HashMap<>();
  private int objStmNumber(Obj.Stream s, int index) {
    int[] h = header(s);
    return index * 2 < h.length ? h[index * 2] : -1;
  }
  private int[] header(Obj.Stream s) {
    int key = System.identityHashCode(s);
    int[] h = objStmHeaders.get(key);
    if (h != null) return h;
    byte[] d = Filters.decode(this, s, null);
    objStmData.put(key, d);
    int n = Obj.integer(resolve(s.dict.get("N")), 0);
    h = new int[n * 2];
    Lexer l = new Lexer(d);
    l.refs = false;
    for (int i = 0; i < n * 2; i++) h[i] = Obj.integer(l.next(), 0);
    objStmHeaders.put(key, h);
    return h;
  }

  // ---------------------------------------------------------------- objects
  /** the object a reference names (others as they are) */
  public Object resolve(Object o) {
    int depth = 0;
    while (o instanceof Obj.Ref && depth++ < 32) o = get(((Obj.Ref) o).num);
    return o;
  }
  public Obj.Dict dict(Object o) {
    Object r = resolve(o);
    if (r instanceof Obj.Stream) return ((Obj.Stream) r).dict;
    return r instanceof Obj.Dict ? (Obj.Dict) r : null;
  }
  public List<Object> array(Object o) {
    Object r = resolve(o);
    return r instanceof List ? (List<Object>) r : null;
  }
  public Object get(int num) {
    if (changed.containsKey(num)) return changed.get(num);
    if (cache.containsKey(num)) return cache.get(num);
    long[] e = xref.get(num);
    if (e == null) return null;
    if (!resolving.add(num)) return null;   // a loop
    Object o;
    try {
      if (e[0] >= 0) o = parseIndirect((int) e[0], num);
      else o = fromObjStm((int) -e[0], (int) e[1], num);
    } catch (RuntimeException ex) {
      o = null;
    } finally {
      resolving.remove(num);
    }
    cache.put(num, o);
    return o;
  }
  public boolean exists(int num) { return changed.containsKey(num) || xref.get(num) != null; }
  public java.util.Set<Integer> objectNumbers() {
    java.util.TreeSet<Integer> s = new java.util.TreeSet<>();
    for (Map.Entry<Integer, long[]> e : xref.entrySet()) if (e.getValue() != null) s.add(e.getKey());
    s.addAll(changed.keySet());
    return s;
  }
  public int generation(int num) {
    long[] e = xref.get(num);
    return e == null || e[0] < 0 ? 0 : (int) e[1];
  }
  private Object fromObjStm(int stmNum, int index, int num) {
    Object s = get(stmNum);
    if (!(s instanceof Obj.Stream)) return null;
    Obj.Stream st = (Obj.Stream) s;
    int[] h = header(st);
    byte[] d = objStmData.get(System.identityHashCode(st));
    int first = Obj.integer(resolve(st.dict.get("First")), 0);
    if (index * 2 + 1 >= h.length || h[index * 2] != num) {
      // the index is stale: look the number up
      index = -1;
      for (int i = 0; i * 2 < h.length; i++) if (h[i * 2] == num) { index = i; break; }
      if (index < 0) return null;
    }
    Lexer l = new Lexer(d, first + h[index * 2 + 1], d.length);
    return l.object();   // strings in object streams are not encrypted on their own
  }
  /** "num gen obj ... endobj" at pos; a stream's data follows its dictionary */
  Object parseIndirect(int pos, int expect) {
    Lexer l = new Lexer(data, pos, data.length);
    l.refs = false;
    Object n = l.next(), g = l.next();
    String kw = l.word();
    if (!(n instanceof Integer) || !(g instanceof Integer) || !"obj".equals(kw)) {
      if (expect >= 0) return scanFor(expect);
      return null;
    }
    int num = (Integer) n, gen = (Integer) g;
    l.refs = true;
    Object o = l.object();
    if (o instanceof Obj.Dict) {
      int save = l.pos;
      l.skipWhite();
      int at = l.pos;
      if (at + 6 <= data.length && new String(data, at, 6, java.nio.charset.StandardCharsets.ISO_8859_1).equals("stream")) {
        int p = at + 6;
        if (p < data.length && data[p] == 13) p++;
        if (p < data.length && data[p] == 10) p++;
        Obj.Dict d = (Obj.Dict) o;
        Object lenObj = d.get("Length");
        int len = -1;
        if (lenObj instanceof Number) len = ((Number) lenObj).intValue();
        else if (lenObj instanceof Obj.Ref && ((Obj.Ref) lenObj).num != num) len = Obj.integer(resolve(lenObj), -1);
        if (len < 0 || p + len > data.length || !endsStream(p + len)) {
          int e = indexOf(data, "endstream".getBytes(), p, data.length);
          len = e < 0 ? data.length - p : e - p;
          while (len > 0 && (data[p + len - 1] == 10 || data[p + len - 1] == 13)) len--;
        }
        Obj.Stream s = new Obj.Stream(d, java.util.Arrays.copyOfRange(data, p, p + len));
        s.num = num;
        s.gen = gen;
        if (crypt != null) decryptStrings(d, num, gen);
        return s;
      }
      l.pos = save;
    }
    if (crypt != null) o = decryptStrings(o, num, gen);
    return o;
  }
  private boolean endsStream(int p) {
    int i = p;
    while (i < data.length && (data[i] == 10 || data[i] == 13 || data[i] == 32)) i++;
    return i + 9 <= data.length && new String(data, i, 9, java.nio.charset.StandardCharsets.ISO_8859_1).equals("endstream");
  }
  private Object scanFor(int num) {
    byte[] pat = (" " + num + " 0 obj").getBytes();
    int i = indexOf(data, (num + " 0 obj").getBytes(), 0, data.length);
    while (i > 0 && data[i - 1] >= '0' && data[i - 1] <= '9') i = indexOf(data, (num + " 0 obj").getBytes(), i + 1, data.length);
    if (i < 0) return null;
    Lexer l = new Lexer(data, i, data.length);
    return pat.length > 0 ? parseIndirectAt(i) : null;
  }
  private Object parseIndirectAt(int i) {
    Lexer l = new Lexer(data, i, data.length);
    l.refs = false;
    Object n = l.next(), g = l.next();
    String kw = l.word();
    if (!"obj".equals(kw)) return null;
    return parseIndirect(i, -1);
  }
  /** the strings of an object read from the file, decrypted with its key (not the /Encrypt dictionary's) */
  private Object decryptStrings(Object o, int num, int gen) {
    if (encryptRef != null && encryptRef.num == num) return o;
    if (o instanceof Obj.Str) { ((Obj.Str) o).bytes = crypt.decryptString(((Obj.Str) o).bytes, num, gen); return o; }
    if (o instanceof Obj.Dict) { for (Object v : ((Obj.Dict) o).values()) decryptStrings(v, num, gen); return o; }
    if (o instanceof List) { for (Object v : (List<?>) o) decryptStrings(v, num, gen); return o; }
    return o;
  }
  /** a stream's bytes as stored, decrypted (not decoded) */
  public byte[] decrypt(Obj.Stream s) {
    if (crypt == null || s.decrypted || s.num == 0) return s.raw;
    if (encryptRef != null && encryptRef.num == s.num) return s.raw;
    String type = Obj.name(s.dict.get("Type"));
    if ("XRef".equals(type)) return s.raw;
    if ("Metadata".equals(type) && !crypt.encryptMetadata) return s.raw;
    s.raw = crypt.decryptStream(s.raw, s.num, s.gen);
    s.decrypted = true;
    return s.raw;
  }
  private Object firstObject() {
    int i = indexOf(data, " obj".getBytes(), 0, Math.min(data.length, 2048));
    if (i < 0) return null;
    int p = i - 1;
    while (p > 0 && (data[p] == ' ' || (data[p] >= '0' && data[p] <= '9'))) p--;
    try {
      return parseIndirect(p + 1, -1);
    } catch (RuntimeException e) {
      return null;
    }
  }

  // ---------------------------------------------------------------- the document
  public Obj.Dict catalog() { return dict(trailer.get("Root")); }

  /** a page: its dictionary and reference, with the inherited attributes (Resources, MediaBox, CropBox, Rotate) */
  public static final class Page {
    public final Obj.Dict dict;
    public final Obj.Ref ref;
    public final Obj.Dict inherited = new Obj.Dict();
    Page(Obj.Dict dict, Obj.Ref ref) { this.dict = dict; this.ref = ref; }
    public Object attr(String k) { return dict.containsKey(k) ? dict.get(k) : inherited.get(k); }
  }
  private List<Page> pages;
  public List<Page> pages() {
    if (pages != null) return pages;
    pages = new ArrayList<>();
    Obj.Dict cat = catalog();
    walk(cat == null ? null : cat.get("Pages"), new Obj.Dict(), new HashSet<>(), 0);
    return pages;
  }
  private void walk(Object node, Obj.Dict inherited, HashSet<Integer> seen, int depth) {
    if (depth > 64) return;
    if (node instanceof Obj.Ref && !seen.add(((Obj.Ref) node).num)) return;
    Obj.Dict d = dict(node);
    if (d == null) return;
    String type = Obj.name(resolve(d.get("Type")));
    List<Object> kids = array(d.get("Kids"));
    if ("Pages".equals(type) || (type == null && kids != null)) {
      Obj.Dict inh = new Obj.Dict(inherited);
      for (String k : new String[] {"Resources", "MediaBox", "CropBox", "Rotate"}) if (d.containsKey(k)) inh.put(k, d.get(k));
      if (kids != null) for (Object k : kids) walk(k, inh, seen, depth + 1);
      return;
    }
    Page p = new Page(d, node instanceof Obj.Ref ? (Obj.Ref) node : null);
    p.inherited.putAll(inherited);
    pages.add(p);
  }

  /** a reference to a new object holding o */
  public Obj.Ref add(Object o) {
    int num = ++maxObject;
    changed.put(num, o);
    return new Obj.Ref(num, 0);
  }
  /** marks an object as changed (its new value kept for saving) */
  public void put(Obj.Ref r, Object o) {
    changed.put(r.num, o);
  }
  /** the reference by which an object is stored, when it is one of the file's (identity lookup over the cache) */
  public Obj.Ref refOf(Object o) {
    for (Map.Entry<Integer, Object> e : changed.entrySet()) if (e.getValue() == o) return new Obj.Ref(e.getKey(), 0);
    for (Map.Entry<Integer, Object> e : cache.entrySet()) if (e.getValue() == o) return new Obj.Ref(e.getKey(), generation(e.getKey()));
    return null;
  }
}
