package a2w.pdf;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * (not API) What the PDF client library (pdfclient over pdfium) gives android.graphics.pdf, in Java: a loaded document,
 * its pages' sizes in points (rotation applied), rendering into a bitmap through a matrix, the page text (glyphs in
 * reading order, with the spaces and line breaks pdfium generates), search, selection, links (URI annotations and
 * the web addresses in the text, go-to destinations), images' alt texts, and AcroForm widgets: their information,
 * clicks, text and choices set, the changed values drawn, and saving.
 */
public final class Document {
  public final PdfFile file;
  public final List<PdfFile.Page> pages;
  private final HashMap<Integer, TextPage> texts = new HashMap<>();
  /** widgets whose values were set here (drawn from their values, not their old appearances) */
  private final java.util.HashSet<Obj.Dict> edited = new java.util.HashSet<>();

  public Document(byte[] data, String password) throws PdfFile.PdfException, PdfFile.PasswordException {
    file = new PdfFile(data, password);
    pages = file.pages();
  }

  // ---------------------------------------------------------------- page geometry
  /** the page's crop box (within its media box) */
  double[] box(PdfFile.Page p) {
    double[] media = Function.nums(file, p.attr("MediaBox"));
    if (media == null || media.length < 4) media = new double[] {0, 0, 612, 792};
    double[] m = norm(media);
    double[] crop = Function.nums(file, p.attr("CropBox"));
    if (crop == null || crop.length < 4) return m;
    double[] c = norm(crop);
    double[] r = {Math.max(m[0], c[0]), Math.max(m[1], c[1]), Math.min(m[2], c[2]), Math.min(m[3], c[3])};
    return r[2] > r[0] && r[3] > r[1] ? r : m;
  }
  private static double[] norm(double[] b) { return new double[] {Math.min(b[0], b[2]), Math.min(b[1], b[3]), Math.max(b[0], b[2]), Math.max(b[1], b[3])}; }
  int rotation(PdfFile.Page p) {
    int r = Obj.integer(file.resolve(p.attr("Rotate")), 0) % 360;
    if (r < 0) r += 360;
    return (r / 90) * 90;
  }
  public int width(int page) {
    PdfFile.Page p = pages.get(page);
    double[] b = box(p);
    return (int) (rotation(p) % 180 == 0 ? b[2] - b[0] : b[3] - b[1]);
  }
  public int height(int page) {
    PdfFile.Page p = pages.get(page);
    double[] b = box(p);
    return (int) (rotation(p) % 180 == 0 ? b[3] - b[1] : b[2] - b[0]);
  }
  /** user space to display coordinates (points, top left origin, rotated) */
  double[] display(PdfFile.Page p) {
    double[] b = box(p);
    switch (rotation(p)) {
      case 90: return new double[] {0, 1, 1, 0, -b[1], -b[0]};
      case 180: return new double[] {-1, 0, 0, 1, b[2], -b[1]};
      case 270: return new double[] {0, -1, -1, 0, b[3], b[2]};
      default: return new double[] {1, 0, 0, -1, -b[0], b[3]};
    }
  }

  // ---------------------------------------------------------------- rendering
  /** the page drawn into the bitmap's clip through the transform (display points to bitmap pixels) */
  public boolean render(int page, Bitmap bitmap, int l, int t, int r, int b, float[] transform, int mode, int annots, boolean forms) {
    if (page < 0 || page >= pages.size()) return false;
    PdfFile.Page p = pages.get(page);
    Canvas c = new Canvas(bitmap);
    c.save();
    c.clipRect(l, t, r, b);
    double[] tr = {transform[0], transform[3], transform[1], transform[4], transform[2], transform[5]};
    double[] base = Render.mul(display(p), tr);
    Render rd = new Render(file, c, base, display(p), null);
    rd.structAlt = structAlt(p);
    try {
      rd.runPage(p);
    } catch (RuntimeException e) {
      android.util.Log.w("PdfRenderer", "page " + page + " drew partly: " + e);
    }
    annotations(rd, p, annots, forms);
    c.restore();
    return true;
  }
  /** the annotations' appearances: widgets with form fields, text and highlight annotations as asked, other markup */
  private void annotations(Render rd, PdfFile.Page p, int flags, boolean forms) {
    List<Object> annots = file.array(p.dict.get("Annots"));
    if (annots == null) return;
    for (Object ao : annots) {
      Obj.Dict a = file.dict(ao);
      if (a == null) continue;
      int af = Obj.integer(file.resolve(a.get("F")), 0);
      if ((af & 2) != 0 || (af & 32) != 0) continue;   // hidden, no view
      String sub = Obj.name(file.resolve(a.get("Subtype")));
      if (sub == null || sub.equals("Popup") || sub.equals("Link")) continue;
      boolean widget = sub.equals("Widget");
      if (widget && !forms) continue;
      if (!widget) {
        boolean text = sub.equals("Text") || sub.equals("FreeText");
        boolean highlight = sub.equals("Highlight") || sub.equals("Underline") || sub.equals("StrikeOut") || sub.equals("Squiggly");
        if (text && (flags & 2) == 0) continue;
        if (highlight && (flags & 4) == 0) continue;
      }
      double[] rect = Function.nums(file, a.get("Rect"));
      if (rect == null || rect.length < 4) continue;
      try {
        if (widget && edited.contains(a)) {
          drawValue(rd, p, a, rect);
          continue;
        }
        Obj.Stream ap = appearanceStream(a);
        if (ap != null) rd.appearance(ap, rect);
      } catch (RuntimeException e) {
        // the annotation is left out
      }
    }
  }
  private Obj.Stream appearanceStream(Obj.Dict a) {
    Obj.Dict ap = file.dict(a.get("AP"));
    if (ap == null) return null;
    Object n = file.resolve(ap.get("N"));
    if (n instanceof Obj.Stream) return (Obj.Stream) n;
    if (n instanceof Obj.Dict) {
      String as = Obj.name(file.resolve(a.get("AS")));
      Object s = as == null ? null : file.resolve(((Obj.Dict) n).get(as));
      return s instanceof Obj.Stream ? (Obj.Stream) s : null;
    }
    return null;
  }
  /** an edited field's value drawn in its rectangle (its DA font size and colour) */
  private void drawValue(Render rd, PdfFile.Page p, Obj.Dict w, double[] rect) {
    Field fd = new Field(this, w);
    if (fd.type == 2 || fd.type == 3) {   // check boxes and radio buttons keep their state's appearance
      Obj.Stream ap = appearanceStream(w);
      if (ap != null) rd.appearance(ap, rect);
      return;
    }
    String text = fd.type == 6 ? fd.text() : fd.selectedLabels();
    if (text == null || text.isEmpty()) return;
    double x0 = Math.min(rect[0], rect[2]), y0 = Math.min(rect[1], rect[3]), x1 = Math.max(rect[0], rect[2]), y1 = Math.max(rect[1], rect[3]);
    float size = fd.fontSize();
    if (size <= 0) size = (float) Math.max(4, Math.min(12, (y1 - y0) * 0.7));
    Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    paint.setColor(fd.textColor());
    paint.setTextSize(size);
    double[] dev = Render.mul(new double[] {1, 0, 0, -1, 0, 0}, rd.base);   // text upright in user space
    rd.canvas.save();
    rd.canvas.setMatrix(Render.android(rd.base));
    rd.canvas.clipRect((float) x0, (float) y0, (float) x1, (float) y1);
    rd.canvas.setMatrix(Render.android(dev));
    if (fd.multiline()) {
      float y = (float) -(y1 - 2 - size * 0.8);
      for (String line : wrap(text, paint, (float) (x1 - x0 - 4))) {
        rd.canvas.drawText(line, (float) x0 + 2, y, paint);
        y += size * 1.15f;
      }
    } else {
      float base = (float) -((y0 + y1) / 2 - size * 0.35);
      rd.canvas.drawText(text, (float) x0 + 2, base, paint);
    }
    rd.canvas.restore();
  }
  private static List<String> wrap(String text, Paint p, float width) {
    ArrayList<String> out = new ArrayList<>();
    for (String para : text.split("\r\n|\r|\n", -1)) {
      StringBuilder line = new StringBuilder();
      for (String word : para.split(" ", -1)) {
        String tryLine = line.length() == 0 ? word : line + " " + word;
        if (p.measureText(tryLine) > width && line.length() > 0) { out.add(line.toString()); line = new StringBuilder(word); }
        else line = new StringBuilder(tryLine);
      }
      out.add(line.toString());
    }
    return out;
  }

  // ---------------------------------------------------------------- text
  /** a page's text: its characters (generated ones included) and their boxes in display coordinates */
  static final class TextPage {
    final StringBuilder text = new StringBuilder();
    final ArrayList<RectF> boxes = new ArrayList<>();   // one per char of text
    final ArrayList<RectF> user = new ArrayList<>();    // the same in user space (y down), for lines
    final ArrayList<Boolean> generated = new ArrayList<>();
  }
  TextPage text(int page) {
    TextPage tp = texts.get(page);
    if (tp != null) return tp;
    final TextPage out = new TextPage();
    PdfFile.Page p = pages.get(page);
    final RectF[] last = {null, null};   // the last glyph's user and display boxes
    final float[] lastSize = {0};
    Render rd = new Render(file, null, display(p), display(p), (s, box, user, size, newObj, marked) -> {
      RectF prev = last[0], prevBox = last[1];
      if (prev != null) {
        float h = Math.max(1, Math.min(user.height(), prev.height()));
        boolean sameLine = Math.abs(user.centerY() - prev.centerY()) < h * 0.5f;
        boolean backward = user.left < prev.left - h;
        if (!sameLine || backward) {
          add(out, "\r", corner(prevBox), corner(prev), true);
          add(out, "\n", corner(prevBox), corner(prev), true);
        } else {
          float gap = user.left - prev.right;
          boolean space = s.startsWith(" ") || out.text.length() > 0 && out.text.charAt(out.text.length() - 1) == ' ';
          if (!space && gap > Math.max(size, lastSize[0]) * 0.2f) {
            RectF g = new RectF(prevBox), gu = new RectF(prev);
            g.union(box);
            gu.union(user);
            add(out, " ", g, gu, true);
          }
        }
      }
      for (int i = 0; i < s.length(); i++) add(out, String.valueOf(s.charAt(i)), new RectF(box), new RectF(user), false);
      last[0] = user;
      last[1] = box;
      lastSize[0] = size;
    });
    try {
      rd.runPage(p);
    } catch (RuntimeException e) {
      // the text found
    }
    texts.put(page, out);
    return out;
  }
  private static RectF corner(RectF b) { return new RectF(b.right, b.top, b.right, b.bottom); }
  private static void add(TextPage tp, String s, RectF box, RectF user, boolean gen) {
    tp.text.append(s);
    tp.boxes.add(box);
    tp.user.add(user);
    tp.generated.add(gen);
  }
  public String pageText(int page) { return text(page).text.toString(); }

  /** the boxes of the characters [from, to): one rectangle per line */
  List<Rect> lineRects(TextPage tp, int from, int to) {
    ArrayList<Rect> out = new ArrayList<>();
    RectF cur = null, curUser = null;
    for (int i = Math.max(0, from); i < Math.min(to, tp.boxes.size()); i++) {
      char c = tp.text.charAt(i);
      if (c == '\r' || c == '\n') {
        if (cur != null) { out.add(round(cur)); cur = null; }
        continue;
      }
      RectF b = tp.boxes.get(i), u = tp.user.get(i);
      if (cur != null && Math.abs(u.centerY() - curUser.centerY()) > Math.max(1, curUser.height()) * 0.5f) { out.add(round(cur)); cur = null; }
      if (cur == null) { cur = new RectF(b); curUser = new RectF(u); }
      else { cur.union(b); curUser.union(u); }
    }
    if (cur != null) out.add(round(cur));
    return out;
  }
  private static Rect round(RectF r) { return new Rect((int) Math.floor(r.left), (int) Math.floor(r.top), (int) Math.ceil(r.right), (int) Math.ceil(r.bottom)); }

  /** case-insensitive matches: {rects, matchToRect, charIndexes} */
  public Object[] search(int page, String query) {
    ArrayList<Rect> rects = new ArrayList<>();
    ArrayList<Integer> matchToRect = new ArrayList<>(), charIndexes = new ArrayList<>();
    if (query == null || query.isEmpty()) return new Object[] {rects, matchToRect, charIndexes};
    TextPage tp = text(page);
    String hay = fold(tp.text.toString()), needle = fold(query);
    for (int i = hay.indexOf(needle); i >= 0; i = hay.indexOf(needle, i + Math.max(1, needle.length()))) {
      matchToRect.add(rects.size());
      charIndexes.add(i);
      rects.addAll(lineRects(tp, i, i + needle.length()));
    }
    return new Object[] {rects, matchToRect, charIndexes};
  }
  /** lower case, with \r\n as one space each (so a query across a line break matches) */
  private static String fold(String s) {
    return s.toLowerCase(java.util.Locale.ROOT).replace('\r', ' ').replace('\n', ' ');
  }
  /** the character at or nearest a point (display coordinates), or -1 */
  int charAt(TextPage tp, float x, float y) {
    int best = -1;
    double bestD = Double.MAX_VALUE;
    for (int i = 0; i < tp.boxes.size(); i++) {
      char c = tp.text.charAt(i);
      if (c == '\r' || c == '\n') continue;
      RectF b = tp.boxes.get(i);
      double dx = x < b.left ? b.left - x : x > b.right ? x - b.right : 0;
      double dy = y < b.top ? b.top - y : y > b.bottom ? y - b.bottom : 0;
      double d = dx * dx + dy * dy * 4;   // lines weigh more than columns
      if (d < bestD) { bestD = d; best = i; if (d == 0) break; }
    }
    return best;
  }
  /** a selection between boundaries (index, or point when the index is negative): {start, end, startPoint, endPoint, text, rects} */
  public Object[] select(int page, int i0, int x0, int y0, int i1, int x1, int y1) {
    TextPage tp = text(page);
    if (tp.text.length() == 0) return null;
    int a = i0 >= 0 ? Math.min(i0, tp.text.length() - 1) : charAt(tp, x0, y0);
    int b = i1 >= 0 ? Math.min(i1, tp.text.length() - 1) : charAt(tp, x1, y1);
    if (a < 0 || b < 0) return null;
    if (i0 < 0 && i1 < 0 && x0 == x1 && y0 == y1) {   // one point: the word there
      int s0 = a, e0 = a;
      while (s0 > 0 && Character.isLetterOrDigit(tp.text.charAt(s0 - 1))) s0--;
      while (e0 < tp.text.length() && Character.isLetterOrDigit(tp.text.charAt(e0))) e0++;
      if (e0 == s0) e0 = s0 + 1;
      RectF sb = tp.boxes.get(s0), eb = tp.boxes.get(e0 - 1);
      return new Object[] {s0, e0, new int[] {(int) sb.left, (int) sb.bottom}, new int[] {(int) eb.right, (int) eb.bottom},
          tp.text.substring(s0, e0), lineRects(tp, s0, e0)};
    }
    if (i0 < 0) {   // a point past a character's middle starts after it
      RectF bx = tp.boxes.get(a);
      if (x0 > bx.centerX() && a + 1 < tp.text.length()) a++;
    }
    if (i1 < 0) {
      RectF bx = tp.boxes.get(b);
      if (x1 > bx.centerX()) b++;
    }
    int start = Math.min(a, b), end = Math.max(a, b);
    end = Math.min(end, tp.text.length());
    if (start == end) return null;
    RectF sb = tp.boxes.get(start), eb = tp.boxes.get(Math.max(start, end - 1));
    return new Object[] {start, end, new int[] {(int) sb.left, (int) sb.bottom}, new int[] {(int) eb.right, (int) eb.bottom},
        tp.text.substring(start, end), lineRects(tp, start, end)};
  }

  // ---------------------------------------------------------------- links
  /** the page's links to addresses: link annotations' URIs, then the web addresses in its text; {rects, linkToRect, urls} */
  public Object[] links(int page) {
    ArrayList<Rect> rects = new ArrayList<>();
    ArrayList<Integer> linkToRect = new ArrayList<>();
    ArrayList<String> urls = new ArrayList<>();
    PdfFile.Page p = pages.get(page);
    double[] disp = display(p);
    List<Object> annots = file.array(p.dict.get("Annots"));
    if (annots != null) {
      for (Object ao : annots) {
        Obj.Dict a = file.dict(ao);
        if (a == null || !"Link".equals(Obj.name(file.resolve(a.get("Subtype"))))) continue;
        Obj.Dict act = file.dict(a.get("A"));
        if (act == null || !"URI".equals(Obj.name(file.resolve(act.get("S"))))) continue;
        Object uri = file.resolve(act.get("URI"));
        if (!(uri instanceof Obj.Str)) continue;
        Rect r = annotRect(a, disp);
        if (r == null) continue;
        linkToRect.add(rects.size());
        rects.add(r);
        urls.add(new String(((Obj.Str) uri).bytes, java.nio.charset.StandardCharsets.ISO_8859_1));
      }
    }
    TextPage tp = text(page);
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?i)\\b((?:https?://|www\\.)[^\\s<>\"]+[^\\s<>\".,;:!?)\\]])").matcher(tp.text);
    while (m.find()) {
      String u = m.group(1);
      if (urls.contains(u) || urls.contains("http://" + u)) continue;
      linkToRect.add(rects.size());
      rects.addAll(lineRects(tp, m.start(1), m.end(1)));
      urls.add(u.toLowerCase(java.util.Locale.ROOT).startsWith("www.") ? "http://" + u : u);
    }
    return new Object[] {rects, linkToRect, urls};
  }
  Rect annotRect(Obj.Dict a, double[] disp) {
    double[] r = Function.nums(file, a.get("Rect"));
    if (r == null || r.length < 4) return null;
    double[] p0 = Render.apply(disp, r[0], r[1]), p1 = Render.apply(disp, r[2], r[3]);
    return new Rect((int) Math.floor(Math.min(p0[0], p1[0])), (int) Math.floor(Math.min(p0[1], p1[1])),
        (int) Math.ceil(Math.max(p0[0], p1[0])), (int) Math.ceil(Math.max(p0[1], p1[1])));
  }
  /** go-to links: {bounds (display), destination page, x, y, zoom} each */
  public List<Object[]> gotoLinks(int page) {
    ArrayList<Object[]> out = new ArrayList<>();
    PdfFile.Page p = pages.get(page);
    double[] disp = display(p);
    List<Object> annots = file.array(p.dict.get("Annots"));
    if (annots == null) return out;
    for (Object ao : annots) {
      Obj.Dict a = file.dict(ao);
      if (a == null || !"Link".equals(Obj.name(file.resolve(a.get("Subtype"))))) continue;
      Object dest = file.resolve(a.get("Dest"));
      if (dest == null) {
        Obj.Dict act = file.dict(a.get("A"));
        if (act != null && "GoTo".equals(Obj.name(file.resolve(act.get("S"))))) dest = file.resolve(act.get("D"));
      }
      if (dest == null) continue;
      List<Object> d = destination(dest);
      if (d == null || d.isEmpty()) continue;
      int target = pageIndex(d.get(0));
      if (target < 0) continue;
      PdfFile.Page tp = pages.get(target);
      double[] tdisp = display(tp);
      String kind = d.size() > 1 ? Obj.name(file.resolve(d.get(1))) : "Fit";
      double x = 0, y = 0, zoom = 0;
      if ("XYZ".equals(kind)) {
        double left = d.size() > 2 ? Obj.num(file.resolve(d.get(2)), 0) : 0, top = d.size() > 3 ? Obj.num(file.resolve(d.get(3)), box(tp)[3]) : box(tp)[3];
        double[] pt = Render.apply(tdisp, left, top);
        x = pt[0];
        y = pt[1];
        zoom = d.size() > 4 ? Obj.num(file.resolve(d.get(4)), 0) : 0;
      } else if ("FitH".equals(kind) || "FitBH".equals(kind)) {
        double top = d.size() > 2 ? Obj.num(file.resolve(d.get(2)), box(tp)[3]) : box(tp)[3];
        y = Render.apply(tdisp, box(tp)[0], top)[1];
      } else if ("FitR".equals(kind) && d.size() > 5) {
        double[] pt = Render.apply(tdisp, Obj.num(file.resolve(d.get(2)), 0), Obj.num(file.resolve(d.get(5)), 0));
        x = pt[0];
        y = pt[1];
      }
      Rect r = annotRect(a, disp);
      if (r == null) continue;
      out.add(new Object[] {new RectF(r), target, (float) Math.max(0, x), (float) Math.max(0, y), (float) Math.max(0, zoom)});
    }
    return out;
  }
  /** a destination: an array, or a name (or string) looked up in the catalog's Dests or the Dests name tree */
  private List<Object> destination(Object dest) {
    if (dest instanceof List) return (List<Object>) dest;
    String key = dest instanceof Obj.Name ? ((Obj.Name) dest).name : dest instanceof Obj.Str ? new String(((Obj.Str) dest).bytes, java.nio.charset.StandardCharsets.ISO_8859_1) : null;
    if (key == null) return null;
    Obj.Dict cat = file.catalog();
    Obj.Dict dests = file.dict(cat.get("Dests"));
    Object v = dests != null ? file.resolve(dests.get(key)) : null;
    if (v == null) {
      Obj.Dict names = file.dict(cat.get("Names"));
      Obj.Dict tree = names == null ? null : file.dict(names.get("Dests"));
      v = tree == null ? null : nameTree(tree, key, 0);
    }
    v = file.resolve(v);
    if (v instanceof Obj.Dict) v = file.resolve(((Obj.Dict) v).get("D"));
    return v instanceof List ? (List<Object>) v : null;
  }
  private Object nameTree(Obj.Dict node, String key, int depth) {
    if (depth > 32) return null;
    List<Object> names = file.array(node.get("Names"));
    if (names != null) {
      for (int i = 0; i + 1 < names.size(); i += 2) {
        Object k = file.resolve(names.get(i));
        if (k instanceof Obj.Str && key.equals(new String(((Obj.Str) k).bytes, java.nio.charset.StandardCharsets.ISO_8859_1))) return names.get(i + 1);
      }
    }
    List<Object> kids = file.array(node.get("Kids"));
    if (kids != null) for (Object k : kids) {
      Obj.Dict kd = file.dict(k);
      if (kd == null) continue;
      Object r = nameTree(kd, key, depth + 1);
      if (r != null) return r;
    }
    return null;
  }
  int pageIndex(Object ref) {
    if (ref instanceof Number) return ((Number) ref).intValue();
    if (!(ref instanceof Obj.Ref)) return -1;
    for (int i = 0; i < pages.size(); i++) if (ref.equals(pages.get(i).ref)) return i;
    return -1;
  }

  // ---------------------------------------------------------------- alt text
  /** the alt texts of the page's images */
  public List<String> altTexts(int page) {
    PdfFile.Page p = pages.get(page);
    Render rd = new Render(file, null, display(p), display(p), null);
    rd.structAlt = structAlt(p);
    try {
      rd.runPage(p);
    } catch (RuntimeException e) {
      // what was found
    }
    return rd.imageAlt;
  }
  /** MCID -> the Alt of its structure element (the parent tree's entry for the page) */
  private HashMap<Integer, String> structAlt(PdfFile.Page p) {
    HashMap<Integer, String> out = new HashMap<>();
    Object sp = file.resolve(p.dict.get("StructParents"));
    Obj.Dict root = file.dict(file.catalog().get("StructTreeRoot"));
    if (!(sp instanceof Number) || root == null) return out;
    Obj.Dict tree = file.dict(root.get("ParentTree"));
    if (tree == null) return out;
    Object arr = numberTree(tree, ((Number) sp).intValue(), 0);
    List<Object> elems = file.array(arr);
    if (elems == null) return out;
    for (int mcid = 0; mcid < elems.size(); mcid++) {
      Obj.Dict e = file.dict(elems.get(mcid));
      for (int d = 0; e != null && d < 8; d++) {
        Object alt = file.resolve(e.get("Alt"));
        if (alt instanceof Obj.Str) { out.put(mcid, ((Obj.Str) alt).text()); break; }
        e = file.dict(e.get("P"));
      }
    }
    return out;
  }
  private Object numberTree(Obj.Dict node, int key, int depth) {
    if (depth > 32) return null;
    List<Object> nums = file.array(node.get("Nums"));
    if (nums != null) for (int i = 0; i + 1 < nums.size(); i += 2) if (Obj.integer(file.resolve(nums.get(i)), -1) == key) return nums.get(i + 1);
    List<Object> kids = file.array(node.get("Kids"));
    if (kids != null) for (Object k : kids) {
      Obj.Dict kd = file.dict(k);
      if (kd == null) continue;
      List<Object> limits = file.array(kd.get("Limits"));
      if (limits != null && limits.size() == 2 && (key < Obj.integer(file.resolve(limits.get(0)), 0) || key > Obj.integer(file.resolve(limits.get(1)), 0))) continue;
      Object r = numberTree(kd, key, depth + 1);
      if (r != null) return r;
    }
    return null;
  }

  // ---------------------------------------------------------------- forms
  /** FORMTYPE_NONE 0, ACRO_FORM 1, XFA_FULL 2, XFA_FOREGROUND 3 */
  public int formType() {
    Obj.Dict af = file.dict(file.catalog().get("AcroForm"));
    if (af == null) return 0;
    Object xfa = file.resolve(af.get("XFA"));
    List<Object> fields = file.array(af.get("Fields"));
    if (xfa != null) return fields == null || fields.isEmpty() ? 2 : 3;
    return fields == null || fields.isEmpty() ? 0 : 1;
  }
  /** the page's widget annotations: {annotation index, dictionary, reference} */
  public List<Object[]> widgets(int page) {
    ArrayList<Object[]> out = new ArrayList<>();
    List<Object> annots = file.array(pages.get(page).dict.get("Annots"));
    if (annots == null) return out;
    for (int i = 0; i < annots.size(); i++) {
      Obj.Dict a = file.dict(annots.get(i));
      if (a != null && "Widget".equals(Obj.name(file.resolve(a.get("Subtype"))))) {
        out.add(new Object[] {i, a, annots.get(i) instanceof Obj.Ref ? annots.get(i) : null});
      }
    }
    return out;
  }
  /** a widget's form field (the widget, or its field ancestors for inherited entries) */
  static final class Field {
    final Document doc;
    final Obj.Dict widget;
    final int type, flags;
    Field(Document doc, Obj.Dict widget) {
      this.doc = doc;
      this.widget = widget;
      String ft = Obj.name(inherited("FT"));
      flags = Obj.integer(inherited("Ff"), 0);
      if ("Btn".equals(ft)) type = (flags & (1 << 16)) != 0 ? 1 : (flags & (1 << 15)) != 0 ? 3 : 2;
      else if ("Ch".equals(ft)) type = (flags & (1 << 17)) != 0 ? 4 : 5;
      else if ("Tx".equals(ft)) type = 6;
      else if ("Sig".equals(ft)) type = 7;
      else type = 0;
    }
    Object inherited(String key) {
      Obj.Dict d = widget;
      for (int i = 0; d != null && i < 16; i++) {
        if (d.containsKey(key)) return doc.file.resolve(d.get(key));
        d = doc.file.dict(d.get("Parent"));
      }
      if (key.equals("DA")) {
        Obj.Dict af = doc.file.dict(doc.file.catalog().get("AcroForm"));
        return af == null ? null : doc.file.resolve(af.get("DA"));
      }
      return null;
    }
    /** the dictionary holding the field's value (the terminal field: the widget, or its parent when it has no T) */
    Obj.Dict valueHolder() {
      Obj.Dict d = widget;
      for (int i = 0; d != null && i < 16; i++) {
        if (d.containsKey("T") || d.containsKey("V") && !d.containsKey("Parent")) return d;
        Obj.Dict p = doc.file.dict(d.get("Parent"));
        if (p == null) return d;
        if (!d.containsKey("T")) { d = p; continue; }
        return d;
      }
      return widget;
    }
    boolean readOnly() { return (flags & 1) != 0; }
    boolean multiline() { return type == 6 && (flags & (1 << 12)) != 0; }
    String text() {
      Object v = inherited("V");
      if (v instanceof Obj.Str) return ((Obj.Str) v).text();
      if (v instanceof Obj.Name) return ((Obj.Name) v).name;
      if (v instanceof Obj.Stream) return new String(Filters.decode(doc.file, (Obj.Stream) v, null), java.nio.charset.StandardCharsets.UTF_8);
      return "";
    }
    /** the on state of a check box or radio button widget: its appearance names other than Off */
    String onState() {
      Obj.Dict ap = doc.file.dict(widget.get("AP"));
      Obj.Dict n = ap == null ? null : doc.file.dict(ap.get("N"));
      if (n != null) for (String k : n.keySet()) if (!k.equals("Off")) return k;
      return "Yes";
    }
    boolean checked() {
      String as = Obj.name(doc.file.resolve(widget.get("AS")));
      if (as != null) return !as.equals("Off");
      Object v = inherited("V");
      return v instanceof Obj.Name && !((Obj.Name) v).name.equals("Off");
    }
    /** the options: {export value, label} */
    List<String[]> options() {
      ArrayList<String[]> out = new ArrayList<>();
      List<Object> opt = doc.file.array(inherited("Opt"));
      if (opt == null) return out;
      for (Object o : opt) {
        o = doc.file.resolve(o);
        if (o instanceof List && ((List<?>) o).size() >= 2) {
          Object e = doc.file.resolve(((List<?>) o).get(0)), l = doc.file.resolve(((List<?>) o).get(1));
          out.add(new String[] {str(e), str(l)});
        } else {
          out.add(new String[] {str(o), str(o)});
        }
      }
      return out;
    }
    static String str(Object o) { return o instanceof Obj.Str ? ((Obj.Str) o).text() : o instanceof Obj.Name ? ((Obj.Name) o).name : ""; }
    java.util.Set<Integer> selected() {
      java.util.TreeSet<Integer> s = new java.util.TreeSet<>();
      List<String[]> opts = options();
      List<Object> idx = doc.file.array(inherited("I"));
      if (idx != null) for (Object o : idx) s.add(Obj.integer(doc.file.resolve(o), -1));
      if (s.isEmpty()) {
        Object v = inherited("V");
        ArrayList<String> vals = new ArrayList<>();
        if (v instanceof List) for (Object x : (List<?>) v) vals.add(str(doc.file.resolve(x)));
        else if (v != null) vals.add(str(v));
        for (int i = 0; i < opts.size(); i++) if (vals.contains(opts.get(i)[0])) s.add(i);
      }
      s.remove(-1);
      return s;
    }
    String selectedLabels() {
      List<String[]> opts = options();
      StringBuilder b = new StringBuilder();
      for (int i : selected()) if (i < opts.size()) { if (b.length() > 0) b.append(", "); b.append(opts.get(i)[1]); }
      if (b.length() == 0 && type == 4) return text();
      return b.toString();
    }
    float fontSize() {
      Object da = inherited("DA");
      if (!(da instanceof Obj.Str)) return 0;
      String s = ((Obj.Str) da).text();
      java.util.regex.Matcher m = java.util.regex.Pattern.compile("([0-9.]+)\\s+Tf").matcher(s);
      return m.find() ? Float.parseFloat(m.group(1)) : 0;
    }
    int textColor() {
      Object da = inherited("DA");
      if (!(da instanceof Obj.Str)) return 0xff000000;
      String s = ((Obj.Str) da).text();
      java.util.regex.Matcher rgb = java.util.regex.Pattern.compile("([0-9.]+)\\s+([0-9.]+)\\s+([0-9.]+)\\s+rg").matcher(s);
      if (rgb.find()) return ColorSpace.pack(Double.parseDouble(rgb.group(1)), Double.parseDouble(rgb.group(2)), Double.parseDouble(rgb.group(3)));
      java.util.regex.Matcher g = java.util.regex.Pattern.compile("([0-9.]+)\\s+g\\b").matcher(s);
      if (g.find()) { double v = Double.parseDouble(g.group(1)); return ColorSpace.pack(v, v, v); }
      return 0xff000000;
    }
    String label() {
      Object tu = inherited("TU");
      if (tu instanceof Obj.Str) return ((Obj.Str) tu).text();
      Object t = widget.containsKey("T") ? doc.file.resolve(widget.get("T")) : inherited("T");
      return t instanceof Obj.Str ? ((Obj.Str) t).text() : "";
    }
  }

  /** a widget's information: {type, index, rect, readOnly, text, label, editable, multiSelect, multiLine, maxLength, fontSize, items} */
  public Object[] widgetInfo(int page, Object[] w) {
    Obj.Dict a = (Obj.Dict) w[1];
    Field fd = new Field(this, a);
    Rect r = annotRect(a, display(pages.get(page)));
    String text;
    if (fd.type == 2 || fd.type == 3) text = fd.checked() ? "true" : "false";
    else if (fd.type == 4 || fd.type == 5) text = fd.selectedLabels();
    else if (fd.type == 1) text = "";
    else text = fd.text();
    ArrayList<String[]> items = new ArrayList<>();
    java.util.Set<Integer> sel = fd.type == 4 || fd.type == 5 ? fd.selected() : java.util.Collections.emptySet();
    if (fd.type == 4 || fd.type == 5) {
      List<String[]> opts = fd.options();
      for (int i = 0; i < opts.size(); i++) items.add(new String[] {opts.get(i)[1], sel.contains(i) ? "1" : "0"});
    }
    boolean editable = fd.type == 6 || fd.type == 4 && (fd.flags & (1 << 18)) != 0;
    boolean multiSelect = fd.type == 5 && (fd.flags & (1 << 21)) != 0;
    int maxLen = fd.type == 6 ? Obj.integer(fd.inherited("MaxLen"), -1) : -1;
    float size = fd.type == 6 || fd.type == 4 ? fd.fontSize() : 0;
    return new Object[] {fd.type, w[0], r == null ? new Rect() : r, fd.readOnly(), text, fd.label(), editable && !fd.readOnly(), multiSelect,
        fd.multiline(), maxLen, size, items};
  }
  /** the widget at a point (display coordinates), or null */
  public Object[] widgetAt(int page, int x, int y) {
    double[] disp = display(pages.get(page));
    List<Object[]> ws = widgets(page);
    for (int i = ws.size() - 1; i >= 0; i--) {
      Rect r = annotRect((Obj.Dict) ws.get(i)[1], disp);
      if (r != null && r.contains(x, y)) return ws.get(i);
    }
    return null;
  }
  public Object[] widgetByIndex(int page, int index) {
    for (Object[] w : widgets(page)) if ((Integer) w[0] == index) return w;
    return null;
  }

  private void changed(Obj.Dict d) {
    Obj.Ref r = file.refOf(d);
    if (r != null) file.put(r, d);
  }
  /** a click: check boxes toggle, radio buttons turn on (their siblings off); the rectangles to draw again */
  public List<Rect> click(int page, int x, int y) {
    ArrayList<Rect> out = new ArrayList<>();
    Object[] w = widgetAt(page, x, y);
    if (w == null) return out;
    Obj.Dict a = (Obj.Dict) w[1];
    Field fd = new Field(this, a);
    if (fd.readOnly()) return out;
    double[] disp = display(pages.get(page));
    if (fd.type == 2) {
      boolean on = !fd.checked();
      String state = on ? fd.onState() : "Off";
      a.put("AS", new Obj.Name(state));
      Obj.Dict holder = fd.valueHolder();
      holder.put("V", new Obj.Name(state));
      changed(a);
      changed(holder);
      edited.add(a);
      out.add(annotRect(a, disp));
    } else if (fd.type == 3) {
      String state = fd.onState();
      Obj.Dict holder = fd.valueHolder();
      holder.put("V", new Obj.Name(state));
      changed(holder);
      // the radio group's widgets: on for this one, off for the others
      List<Object> kids = file.array(holder.get("Kids"));
      if (kids == null) kids = java.util.Collections.singletonList((Object) a);
      for (Object k : kids) {
        Obj.Dict kd = file.dict(k);
        if (kd == null) continue;
        Field kf = new Field(this, kd);
        boolean on = kd == a || kf.onState().equals(state) && (fd.flags & (1 << 25)) != 0;
        kd.put("AS", new Obj.Name(on ? kf.onState() : "Off"));
        changed(kd);
        edited.add(kd);
        for (int pi = 0; pi < pages.size(); pi++) {
          for (Object[] pw : widgets(pi)) if (pw[1] == kd && pi == page) out.add(annotRect(kd, disp));
        }
      }
    }
    texts.remove(page);
    out.removeIf(java.util.Objects::isNull);
    return out;
  }
  public List<Rect> setText(int page, int index, String text) {
    ArrayList<Rect> out = new ArrayList<>();
    Object[] w = widgetByIndex(page, index);
    if (w == null) return out;
    Obj.Dict a = (Obj.Dict) w[1];
    Field fd = new Field(this, a);
    if (fd.readOnly() || !(fd.type == 6 || fd.type == 4)) return out;
    int max = Obj.integer(fd.inherited("MaxLen"), -1);
    if (max >= 0 && text.length() > max) text = text.substring(0, max);
    Obj.Dict holder = fd.valueHolder();
    holder.put("V", new Obj.Str(Obj.textBytes(text), false));
    if (fd.type == 4) holder.remove("I");
    changed(holder);
    markEdited(holder, a);
    out.add(annotRect(a, display(pages.get(page))));
    return out;
  }
  public List<Rect> setSelection(int page, int index, int[] indices) {
    ArrayList<Rect> out = new ArrayList<>();
    Object[] w = widgetByIndex(page, index);
    if (w == null) return out;
    Obj.Dict a = (Obj.Dict) w[1];
    Field fd = new Field(this, a);
    if (fd.readOnly() || !(fd.type == 4 || fd.type == 5)) return out;
    List<String[]> opts = fd.options();
    Obj.Dict holder = fd.valueHolder();
    Obj.Arr idx = new Obj.Arr();
    Obj.Arr vals = new Obj.Arr();
    for (int i : indices) {
      if (i < 0 || i >= opts.size()) continue;
      idx.add(i);
      vals.add(new Obj.Str(Obj.textBytes(opts.get(i)[0]), false));
    }
    if (vals.isEmpty()) holder.remove("V");
    else holder.put("V", vals.size() == 1 ? vals.get(0) : vals);
    holder.put("I", idx);
    changed(holder);
    markEdited(holder, a);
    out.add(annotRect(a, display(pages.get(page))));
    return out;
  }
  /** the field's widgets draw from its value now */
  private void markEdited(Obj.Dict holder, Obj.Dict widget) {
    edited.add(widget);
    List<Object> kids = file.array(holder.get("Kids"));
    if (kids != null) for (Object k : kids) { Obj.Dict kd = file.dict(k); if (kd != null) edited.add(kd); }
    // other readers make their appearance from the value
    Obj.Dict af = file.dict(file.catalog().get("AcroForm"));
    if (af != null && !Boolean.TRUE.equals(file.resolve(af.get("NeedAppearances")))) {
      af.put("NeedAppearances", Boolean.TRUE);
      changed(af);
      if (file.refOf(af) == null) {   // an AcroForm held directly in the catalog
        Obj.Dict cat = file.catalog();
        changed(cat);
      }
    }
    texts.clear();
  }

  // ---------------------------------------------------------------- saving
  /** the document with its changes: appended to an unencrypted file, rewritten (without encryption) otherwise */
  public byte[] save() { return file.encrypted() ? Writer.rewrite(file) : Writer.incremental(file); }
  /** the document without its security */
  public byte[] cloneWithoutSecurity() { return Writer.rewrite(file); }
}
