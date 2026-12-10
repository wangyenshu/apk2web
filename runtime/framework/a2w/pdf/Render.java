package a2w.pdf;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * (not API) Runs a page's content streams (ISO 32000-1 8-9): the graphics state, paths painted and clipped, text shown
 * glyph by glyph (a system typeface for the font, each glyph fitted to the font's width; Type3 glyphs by their
 * procedures), images, form XObjects, shadings (axial and radial as gradients, others as their average colour),
 * shading and tiling patterns, transparency constants and marked content. Drawing goes to a Canvas (or nowhere);
 * the text is reported to a sink with each glyph's box in the page's display coordinates.
 */
final class Render {
  final PdfFile f;
  final Canvas canvas;
  /** user space of the page (its default coordinate space) to the canvas */
  final double[] base;
  /** user space of the page to its display coordinates (points, top left origin, rotated) */
  final double[] display;
  final TextSink sink;
  /** the alt texts of the images drawn */
  final ArrayList<String> imageAlt = new ArrayList<>();
  Obj.Dict pageDict;
  private int depth;
  private final HashMap<Object, Font> fonts = new HashMap<>();
  private final ArrayList<Obj.Dict> marked = new ArrayList<>();
  private final ArrayList<String> actualText = new ArrayList<>();

  interface TextSink {
    /** a glyph's text and box (display coordinates; and in the page's user space, for finding lines whatever the
     *  page's rotation), its font size there, and the start of a new text object */
    void glyph(String text, RectF box, RectF userBox, float size, boolean newTextObject, int marked);
  }

  Render(PdfFile f, Canvas canvas, double[] base, double[] display, TextSink sink) {
    this.f = f;
    this.canvas = canvas;
    this.base = base;
    this.display = display;
    this.sink = sink;
  }

  // ---------------------------------------------------------------- matrices: [a b c d e f], x' = a x + c y + e
  static double[] mul(double[] m, double[] n) {   // m then n
    return new double[] {m[0] * n[0] + m[1] * n[2], m[0] * n[1] + m[1] * n[3], m[2] * n[0] + m[3] * n[2], m[2] * n[1] + m[3] * n[3],
        m[4] * n[0] + m[5] * n[2] + n[4], m[4] * n[1] + m[5] * n[3] + n[5]};
  }
  static double[] inv(double[] m) {
    double det = m[0] * m[3] - m[1] * m[2];
    if (Math.abs(det) < 1e-12) return new double[] {1, 0, 0, 1, 0, 0};
    double a = m[3] / det, b = -m[1] / det, c = -m[2] / det, d = m[0] / det;
    return new double[] {a, b, c, d, -(m[4] * a + m[5] * c), -(m[4] * b + m[5] * d)};
  }
  static double[] apply(double[] m, double x, double y) { return new double[] {m[0] * x + m[2] * y + m[4], m[1] * x + m[3] * y + m[5]}; }
  static Matrix android(double[] m) {
    Matrix a = new Matrix();
    a.setValues(new float[] {(float) m[0], (float) m[2], (float) m[4], (float) m[1], (float) m[3], (float) m[5], 0, 0, 1});
    return a;
  }
  static double[] fromList(PdfFile f, Object o, double[] dflt) {
    List<Object> a = f.array(o);
    if (a == null || a.size() < 6) return dflt;
    double[] m = new double[6];
    for (int i = 0; i < 6; i++) m[i] = Obj.num(f.resolve(a.get(i)), 0);
    return m;
  }

  // ---------------------------------------------------------------- graphics state
  static final class State implements Cloneable {
    double[] ctm = {1, 0, 0, 1, 0, 0};
    ColorSpace fillCs = ColorSpace.GRAY, strokeCs = ColorSpace.GRAY;
    double[] fillC = {0}, strokeC = {0};
    Object fillPattern, strokePattern;
    float lineWidth = 1, miter = 10, dashPhase;
    int cap, join;
    float[] dash;
    float fillAlpha = 1, strokeAlpha = 1;
    Font font;
    float fontSize, charSpace, wordSpace, hScale = 1, leading, rise;
    int render;
    Obj.Dict resources;
    double[] patternBase;   // the default coordinate space of the content (patterns' parent space)
    State copy() {
      try {
        State s = (State) clone();
        s.fillC = fillC.clone();
        s.strokeC = strokeC.clone();
        return s;
      } catch (CloneNotSupportedException e) {
        throw new IllegalStateException(e);
      }
    }
  }
  private State gs = new State();
  private final ArrayList<State> stack = new ArrayList<>();
  // text
  private double[] tm = {1, 0, 0, 1, 0, 0}, tlm = {1, 0, 0, 1, 0, 0};
  private boolean newText;
  // path
  private Path path = new Path();
  private double cx, cy, sx, sy;
  private int clipRule;   // 0 none, 1 nonzero, 2 even-odd
  private final RectF pathBox = new RectF();
  private boolean pathEmpty = true;

  private double[] device(double[] m) { return mul(m, base); }
  private void setMatrix(double[] m) { if (canvas != null) canvas.setMatrix(android(device(m))); }

  /** runs a page: its content streams in its resources */
  void runPage(PdfFile.Page p) {
    pageDict = p.dict;
    gs.resources = f.dict(p.attr("Resources"));
    gs.patternBase = new double[] {1, 0, 0, 1, 0, 0};
    Object contents = f.resolve(p.dict.get("Contents"));
    java.io.ByteArrayOutputStream all = new java.io.ByteArrayOutputStream();
    if (contents instanceof Obj.Stream) {
      byte[] d = Filters.decode(f, (Obj.Stream) contents, null);
      all.write(d, 0, d.length);
    } else if (contents instanceof List) {
      for (Object c : (List<?>) contents) {
        Object s = f.resolve(c);
        if (s instanceof Obj.Stream) {
          byte[] d = Filters.decode(f, (Obj.Stream) s, null);
          all.write(d, 0, d.length);
          all.write('\n');
        }
      }
    }
    save();
    run(all.toByteArray(), gs.resources);
    restoreAll(0);
  }
  private void save() {
    stack.add(gs.copy());
    if (canvas != null) canvas.save();
  }
  private void restore() {
    if (stack.isEmpty()) return;
    gs = stack.remove(stack.size() - 1);
    if (canvas != null) canvas.restore();
  }
  private void restoreAll(int to) { while (stack.size() > to) restore(); }

  /** runs a content stream with its resources */
  void run(byte[] content, Obj.Dict resources) {
    if (++depth > 24) { depth--; return; }
    Obj.Dict saved = gs.resources;
    gs.resources = resources;
    int level = stack.size();
    Lexer l = new Lexer(content);
    l.refs = false;
    ArrayList<Object> ops = new ArrayList<>(8);
    try {
      while (true) {
        Object o = l.next();
        if (o == null) break;
        if (!(o instanceof Obj.Op)) { ops.add(o); continue; }
        String op = ((Obj.Op) o).op;
        if (op.equals("BI")) { inlineImage(l); ops.clear(); continue; }
        if (op.equals("null")) { ops.add(null); continue; }
        try {
          operator(op, ops);
        } catch (RuntimeException e) {
          // a bad operator: the content goes on
        }
        ops.clear();
      }
    } finally {
      restoreAll(level);
      gs.resources = saved;
      depth--;
    }
  }

  private static double n(List<Object> a, int i) { return i < a.size() ? Obj.num(a.get(i), 0) : 0; }
  private static float fl(List<Object> a, int i) { return (float) n(a, i); }

  private void operator(String op, List<Object> a) {
    switch (op) {
      // ---- state
      case "q": save(); break;
      case "Q": restore(); break;
      case "cm": gs.ctm = mul(new double[] {n(a, 0), n(a, 1), n(a, 2), n(a, 3), n(a, 4), n(a, 5)}, gs.ctm); break;
      case "w": gs.lineWidth = fl(a, 0); break;
      case "J": gs.cap = (int) n(a, 0); break;
      case "j": gs.join = (int) n(a, 0); break;
      case "M": gs.miter = fl(a, 0); break;
      case "d": {
        List<Object> arr = a.isEmpty() ? null : f.array(a.get(0));
        gs.dash = null;
        if (arr != null && !arr.isEmpty()) {
          float[] d = new float[arr.size() % 2 == 0 ? arr.size() : arr.size() * 2];
          boolean any = false;
          for (int i = 0; i < d.length; i++) { d[i] = (float) Obj.num(f.resolve(arr.get(i % arr.size())), 0); any |= d[i] > 0; }
          if (any) gs.dash = d;
        }
        gs.dashPhase = fl(a, 1);
        break;
      }
      case "ri": case "i": break;
      case "gs": extGState(Obj.name(a.isEmpty() ? null : a.get(0))); break;
      // ---- paths
      case "m": move(n(a, 0), n(a, 1)); break;
      case "l": line(n(a, 0), n(a, 1)); break;
      case "c": curve(n(a, 0), n(a, 1), n(a, 2), n(a, 3), n(a, 4), n(a, 5)); break;
      case "v": curve(cx, cy, n(a, 0), n(a, 1), n(a, 2), n(a, 3)); break;
      case "y": curve(n(a, 0), n(a, 1), n(a, 2), n(a, 3), n(a, 2), n(a, 3)); break;
      case "h": path.close(); cx = sx; cy = sy; break;
      case "re": {
        double x = n(a, 0), y = n(a, 1), w = n(a, 2), h = n(a, 3);
        move(x, y);
        line(x + w, y);
        line(x + w, y + h);
        line(x, y + h);
        path.close();
        cx = sx = x;
        cy = sy = y;
        break;
      }
      case "S": paint(false, true, false); break;
      case "s": path.close(); paint(false, true, false); break;
      case "f": case "F": paint(true, false, false); break;
      case "f*": paint(true, false, true); break;
      case "B": paint(true, true, false); break;
      case "B*": paint(true, true, true); break;
      case "b": path.close(); paint(true, true, false); break;
      case "b*": path.close(); paint(true, true, true); break;
      case "n": paint(false, false, false); break;
      case "W": clipRule = 1; break;
      case "W*": clipRule = 2; break;
      // ---- colour
      case "CS": gs.strokeCs = ColorSpace.make(f, a.isEmpty() ? null : a.get(0), gs.resources); gs.strokeC = gs.strokeCs.initial(); gs.strokePattern = null; break;
      case "cs": gs.fillCs = ColorSpace.make(f, a.isEmpty() ? null : a.get(0), gs.resources); gs.fillC = gs.fillCs.initial(); gs.fillPattern = null; break;
      case "SC": case "SCN": gs.strokeC = comps(a); gs.strokePattern = pattern(a); break;
      case "sc": case "scn": gs.fillC = comps(a); gs.fillPattern = pattern(a); break;
      case "G": gs.strokeCs = ColorSpace.GRAY; gs.strokeC = comps(a); gs.strokePattern = null; break;
      case "g": gs.fillCs = ColorSpace.GRAY; gs.fillC = comps(a); gs.fillPattern = null; break;
      case "RG": gs.strokeCs = ColorSpace.RGB; gs.strokeC = comps(a); gs.strokePattern = null; break;
      case "rg": gs.fillCs = ColorSpace.RGB; gs.fillC = comps(a); gs.fillPattern = null; break;
      case "K": gs.strokeCs = ColorSpace.CMYK; gs.strokeC = comps(a); gs.strokePattern = null; break;
      case "k": gs.fillCs = ColorSpace.CMYK; gs.fillC = comps(a); gs.fillPattern = null; break;
      case "sh": shadingOp(Obj.name(a.isEmpty() ? null : a.get(0))); break;
      // ---- text
      case "BT": tm = new double[] {1, 0, 0, 1, 0, 0}; tlm = tm.clone(); newText = true; break;
      case "ET": break;
      case "Tc": gs.charSpace = fl(a, 0); break;
      case "Tw": gs.wordSpace = fl(a, 0); break;
      case "Tz": gs.hScale = fl(a, 0) / 100; break;
      case "TL": gs.leading = fl(a, 0); break;
      case "Tf": gs.font = font(Obj.name(a.isEmpty() ? null : a.get(0))); gs.fontSize = fl(a, 1); break;
      case "Tr": gs.render = (int) n(a, 0); break;
      case "Ts": gs.rise = fl(a, 0); break;
      case "Td": tlm = mul(new double[] {1, 0, 0, 1, n(a, 0), n(a, 1)}, tlm); tm = tlm.clone(); break;
      case "TD": gs.leading = -fl(a, 1); tlm = mul(new double[] {1, 0, 0, 1, n(a, 0), n(a, 1)}, tlm); tm = tlm.clone(); break;
      case "Tm": tlm = new double[] {n(a, 0), n(a, 1), n(a, 2), n(a, 3), n(a, 4), n(a, 5)}; tm = tlm.clone(); break;
      case "T*": nextLine(); break;
      case "Tj": if (!a.isEmpty()) show(a.get(0)); break;
      case "'": nextLine(); if (!a.isEmpty()) show(a.get(0)); break;
      case "\"": gs.wordSpace = fl(a, 0); gs.charSpace = fl(a, 1); nextLine(); if (a.size() > 2) show(a.get(2)); break;
      case "TJ": {
        List<Object> arr = a.isEmpty() ? null : f.array(a.get(0));
        if (arr == null) break;
        for (Object o : arr) {
          if (o instanceof Number) {
            double adj = -((Number) o).doubleValue() / 1000 * gs.fontSize * gs.hScale;
            tm = mul(new double[] {1, 0, 0, 1, adj, 0}, tm);
          } else show(o);
        }
        break;
      }
      case "d0": case "d1": break;
      // ---- objects
      case "Do": xobject(Obj.name(a.isEmpty() ? null : a.get(0))); break;
      // ---- marked content
      case "BMC": marked.add(new Obj.Dict()); actualText.add(null); break;
      case "BDC": {
        Object p = a.size() > 1 ? a.get(1) : null;
        Obj.Dict props = p instanceof Obj.Dict ? (Obj.Dict) p : null;
        if (p instanceof Obj.Name && gs.resources != null) {
          Obj.Dict pr = f.dict(gs.resources.get("Properties"));
          props = pr == null ? null : f.dict(pr.get(((Obj.Name) p).name));
        }
        if (props == null) props = new Obj.Dict();
        props.put("$tag", a.isEmpty() ? null : a.get(0));
        marked.add(props);
        Object at = f.resolve(props.get("ActualText"));
        actualText.add(at instanceof Obj.Str ? ((Obj.Str) at).text() : null);
        break;
      }
      case "EMC": {
        if (marked.isEmpty()) break;
        marked.remove(marked.size() - 1);
        String at = actualText.remove(actualText.size() - 1);
        if (at != null && sink != null && actualBox != null) sink.glyph(at, actualBox, actualUser, actualSize, false, -1);
        actualBox = null;
        actualUser = null;
        break;
      }
      default: break;
    }
  }
  private RectF actualBox, actualUser;
  private float actualSize;

  private double[] comps(List<Object> a) {
    int n = 0;
    for (Object o : a) if (o instanceof Number) n++;
    double[] c = new double[n];
    int i = 0;
    for (Object o : a) if (o instanceof Number) c[i++] = ((Number) o).doubleValue();
    return c;
  }
  private Object pattern(List<Object> a) {
    for (Object o : a) {
      if (o instanceof Obj.Name && gs.resources != null) {
        Obj.Dict pats = f.dict(gs.resources.get("Pattern"));
        return pats == null ? null : f.resolve(pats.get(((Obj.Name) o).name));
      }
    }
    return null;
  }
  private int color(ColorSpace cs, double[] c, float alpha) {
    double[] full = c;
    if (c.length < cs.components()) { full = cs.initial(); System.arraycopy(c, 0, full, 0, c.length); }
    int argb = cs.argb(full);
    int a = Math.round(((argb >>> 24) * alpha));
    return (a << 24) | (argb & 0xffffff);
  }

  private void extGState(String name) {
    if (name == null || gs.resources == null) return;
    Obj.Dict all = f.dict(gs.resources.get("ExtGState"));
    Obj.Dict d = all == null ? null : f.dict(all.get(name));
    if (d == null) return;
    for (java.util.Map.Entry<String, Object> e : d.entrySet()) {
      Object v = f.resolve(e.getValue());
      switch (e.getKey()) {
        case "LW": gs.lineWidth = (float) Obj.num(v, gs.lineWidth); break;
        case "LC": gs.cap = Obj.integer(v, gs.cap); break;
        case "LJ": gs.join = Obj.integer(v, gs.join); break;
        case "ML": gs.miter = (float) Obj.num(v, gs.miter); break;
        case "CA": gs.strokeAlpha = (float) Obj.num(v, 1); break;
        case "ca": gs.fillAlpha = (float) Obj.num(v, 1); break;
        case "Font": {
          List<Object> fa = f.array(v);
          if (fa != null && fa.size() >= 2) {
            Object fd = fa.get(0);
            Font font = fonts.get(fd);
            Obj.Dict dd = f.dict(fd);
            if (font == null && dd != null) { font = new Font(f, dd); fonts.put(fd, font); }
            gs.font = font;
            gs.fontSize = (float) Obj.num(f.resolve(fa.get(1)), gs.fontSize);
          }
          break;
        }
        case "D": {
          List<Object> da = f.array(v);
          if (da != null && da.size() >= 2) {
            ArrayList<Object> args = new ArrayList<>();
            args.add(da.get(0));
            args.add(f.resolve(da.get(1)));
            operator("d", args);
          }
          break;
        }
        default: break;
      }
    }
  }

  // ---------------------------------------------------------------- paths
  private void move(double x, double y) {
    path.moveTo((float) x, (float) y);
    cx = sx = x;
    cy = sy = y;
    grow(x, y);
  }
  private void line(double x, double y) {
    if (pathEmpty) move(cx, cy);
    path.lineTo((float) x, (float) y);
    cx = x;
    cy = y;
    grow(x, y);
  }
  private void curve(double x1, double y1, double x2, double y2, double x3, double y3) {
    if (pathEmpty) move(cx, cy);
    path.cubicTo((float) x1, (float) y1, (float) x2, (float) y2, (float) x3, (float) y3);
    cx = x3;
    cy = y3;
    grow(x1, y1);
    grow(x2, y2);
    grow(x3, y3);
  }
  private void grow(double x, double y) {
    if (pathEmpty) { pathBox.set((float) x, (float) y, (float) x, (float) y); pathEmpty = false; }
    else pathBox.union((float) x, (float) y);
  }
  private void paint(boolean fill, boolean stroke, boolean evenOdd) {
    if (canvas != null && !pathEmpty) {
      setMatrix(gs.ctm);
      if (fill) {
        path.setFillType(evenOdd ? Path.FillType.EVEN_ODD : Path.FillType.WINDING);
        Paint p = fillPaint();
        if (p != null) canvas.drawPath(path, p);
      }
      if (stroke) {
        Paint p = strokePaint();
        if (p != null) canvas.drawPath(path, p);
      }
      if (clipRule != 0) {
        path.setFillType(clipRule == 2 ? Path.FillType.EVEN_ODD : Path.FillType.WINDING);
        canvas.clipPath(path);
      }
    }
    clipRule = 0;
    path = new Path();
    pathEmpty = true;
  }
  private Paint fillPaint() {
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    p.setStyle(Paint.Style.FILL);
    if (gs.fillCs == ColorSpace.PATTERN || gs.fillPattern != null) {
      if (!patternPaint(p, gs.fillPattern, gs.fillC, gs.fillAlpha)) return null;
      return p;
    }
    p.setColor(color(gs.fillCs, gs.fillC, gs.fillAlpha));
    return p;
  }
  private Paint strokePaint() {
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(gs.lineWidth);
    p.setStrokeCap(gs.cap == 1 ? Paint.Cap.ROUND : gs.cap == 2 ? Paint.Cap.SQUARE : Paint.Cap.BUTT);
    p.setStrokeJoin(gs.join == 1 ? Paint.Join.ROUND : gs.join == 2 ? Paint.Join.BEVEL : Paint.Join.MITER);
    p.setStrokeMiter(gs.miter);
    if (gs.dash != null) p.setPathEffect(new android.graphics.DashPathEffect(gs.dash, gs.dashPhase));
    if (gs.strokeCs == ColorSpace.PATTERN || gs.strokePattern != null) {
      if (!patternPaint(p, gs.strokePattern, gs.strokeC, gs.strokeAlpha)) return null;
      return p;
    }
    p.setColor(color(gs.strokeCs, gs.strokeC, gs.strokeAlpha));
    return p;
  }

  // ---------------------------------------------------------------- patterns and shadings
  /** the shader of a pattern (shading or tiling) for the current user space */
  private boolean patternPaint(Paint p, Object pat, double[] comps, float alpha) {
    Obj.Dict d = pat instanceof Obj.Stream ? ((Obj.Stream) pat).dict : pat instanceof Obj.Dict ? (Obj.Dict) pat : null;
    if (d == null) { p.setColor(0x00000000); return false; }
    double[] pm = fromList(f, d.get("Matrix"), new double[] {1, 0, 0, 1, 0, 0});
    // pattern space -> the parent content's default space -> current user space
    double[] toUser = mul(mul(pm, gs.patternBase), inv(gs.ctm));
    int type = Obj.integer(f.resolve(d.get("PatternType")), 0);
    if (type == 2) {
      Object sh = f.resolve(d.get("Shading"));
      Shader s = shader(sh, toUser);
      if (s == null) { p.setColor(average(sh)); }
      else p.setShader(s);
      p.setAlpha(Math.round(alpha * 255));
      return true;
    }
    if (type == 1 && pat instanceof Obj.Stream) {
      Shader s = tiling((Obj.Stream) pat, toUser, comps);
      if (s == null) return false;
      p.setShader(s);
      p.setAlpha(Math.round(alpha * 255));
      return true;
    }
    return false;
  }
  private Shader shader(Object shObj, double[] toUser) {
    Obj.Dict sd = shObj instanceof Obj.Stream ? ((Obj.Stream) shObj).dict : shObj instanceof Obj.Dict ? (Obj.Dict) shObj : null;
    if (sd == null) return null;
    int type = Obj.integer(f.resolve(sd.get("ShadingType")), 0);
    if (type != 2 && type != 3) return null;
    ColorSpace cs = ColorSpace.make(f, sd.get("ColorSpace"), gs.resources);
    Function fn = Function.make(f, sd.get("Function"));
    double[] coords = Function.nums(f, sd.get("Coords"));
    double[] dom = Function.nums(f, sd.get("Domain"));
    if (coords == null || fn == null) return null;
    double t0 = dom != null && dom.length >= 2 ? dom[0] : 0, t1 = dom != null && dom.length >= 2 ? dom[1] : 1;
    int n = 32;
    int[] colors = new int[n];
    float[] stops = new float[n];
    for (int i = 0; i < n; i++) {
      double t = t0 + (t1 - t0) * i / (n - 1);
      double[] c;
      try { c = fn.eval(t); } catch (RuntimeException e) { c = cs.initial(); }
      colors[i] = color(cs, c, 1);
      stops[i] = (float) i / (n - 1);
    }
    Shader s;
    if (type == 2 && coords.length >= 4) {
      s = new LinearGradient((float) coords[0], (float) coords[1], (float) coords[2], (float) coords[3], colors, stops, Shader.TileMode.CLAMP);
    } else if (coords.length >= 6) {
      double r0 = coords[2], r1 = coords[5];
      if (r1 <= 0) return null;
      if (r0 > 0 && r0 < r1) for (int i = 0; i < n; i++) stops[i] = (float) ((r0 + (r1 - r0) * i / (n - 1)) / r1);
      s = new RadialGradient((float) coords[3], (float) coords[4], (float) r1, colors, stops, Shader.TileMode.CLAMP);
    } else return null;
    s.setLocalMatrix(android(toUser));
    return s;
  }
  private int average(Object shObj) {
    Obj.Dict sd = shObj instanceof Obj.Stream ? ((Obj.Stream) shObj).dict : shObj instanceof Obj.Dict ? (Obj.Dict) shObj : null;
    if (sd == null) return 0;
    ColorSpace cs = ColorSpace.make(f, sd.get("ColorSpace"), gs.resources);
    Function fn = Function.make(f, sd.get("Function"));
    double[] bg = Function.nums(f, sd.get("Background"));
    try {
      if (fn != null) return color(cs, fn.eval(0.5), 1);
    } catch (RuntimeException e) {
      // the background or grey
    }
    return bg != null ? color(cs, bg, 1) : 0xff808080;
  }
  /** "sh": the shading over the current clip */
  private void shadingOp(String name) {
    if (canvas == null || name == null || gs.resources == null) return;
    Obj.Dict all = f.dict(gs.resources.get("Shading"));
    Object sh = all == null ? null : f.resolve(all.get(name));
    if (sh == null) return;
    setMatrix(gs.ctm);
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    Shader s = shader(sh, new double[] {1, 0, 0, 1, 0, 0});
    if (s != null) p.setShader(s);
    else p.setColor(average(sh));
    p.setAlpha(Math.round(gs.fillAlpha * 255));
    canvas.drawPaint(p);
  }
  /** a tiling pattern's cell drawn into a bitmap, repeated */
  private Shader tiling(Obj.Stream pat, double[] toUser, double[] comps) {
    Obj.Dict d = pat.dict;
    double[] bbox = Function.nums(f, d.get("BBox"));
    if (bbox == null || bbox.length < 4) return null;
    double xs = Math.abs(Obj.num(f.resolve(d.get("XStep")), bbox[2] - bbox[0])), ys = Math.abs(Obj.num(f.resolve(d.get("YStep")), bbox[3] - bbox[1]));
    if (xs < 1e-3 || ys < 1e-3) return null;
    // the cell's size on the device
    double[] dev = mul(mul(toUser, gs.ctm), base);
    double scale = Math.max(Math.sqrt(dev[0] * dev[0] + dev[1] * dev[1]), Math.sqrt(dev[2] * dev[2] + dev[3] * dev[3]));
    int w = (int) Math.max(1, Math.min(512, Math.ceil(xs * scale))), h = (int) Math.max(1, Math.min(512, Math.ceil(ys * scale)));
    Bitmap cell = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(cell);
    double[] cellBase = {w / xs, 0, 0, -h / ys, -bbox[0] * w / xs, (bbox[1] + ys) * h / ys};
    Render r = new Render(f, c, cellBase, display, null);
    r.fonts.putAll(fonts);
    r.gs.patternBase = new double[] {1, 0, 0, 1, 0, 0};
    boolean uncolored = Obj.integer(f.resolve(d.get("PaintType")), 1) == 2;
    r.depth = depth;
    Obj.Dict res = f.dict(d.get("Resources"));
    r.run(Filters.decode(f, pat, null), res != null ? res : gs.resources);
    if (uncolored) {
      ColorSpace under = gs.fillCs instanceof ColorSpace ? ColorSpace.RGB : ColorSpace.RGB;
      int col = comps != null && comps.length >= 3 ? ColorSpace.pack(comps[0], comps[1], comps[2]) : comps != null && comps.length == 1 ? ColorSpace.pack(comps[0], comps[0], comps[0]) : 0xff000000;
      int[] px = new int[w * h];
      cell.getPixels(px, 0, w, 0, 0, w, h);
      for (int i = 0; i < px.length; i++) px[i] = (px[i] & 0xff000000) | (col & 0xffffff);
      cell.setPixels(px, 0, w, 0, 0, w, h);
    }
    BitmapShader s = new BitmapShader(cell, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
    // cell pixels -> pattern space (y up from the bbox's corner) -> user space
    double[] pix = {xs / w, 0, 0, -ys / h, bbox[0], bbox[1] + ys};
    s.setLocalMatrix(android(mul(pix, toUser)));
    return s;
  }

  // ---------------------------------------------------------------- text
  private void nextLine() {
    tlm = mul(new double[] {1, 0, 0, 1, 0, -gs.leading}, tlm);
    tm = tlm.clone();
  }
  private Font font(String name) {
    if (name == null || gs.resources == null) return null;
    Obj.Dict fd = f.dict(gs.resources.get("Font"));
    Object ref = fd == null ? null : fd.get(name);
    if (ref == null) return null;
    Object key = ref instanceof Obj.Ref ? ref : f.resolve(ref);
    Font font = fonts.get(key);
    if (font == null) {
      Obj.Dict d = f.dict(ref);
      if (d == null) return null;
      font = new Font(f, d);
      fonts.put(key, font);
    }
    return font;
  }
  private void show(Object s) {
    if (!(s instanceof Obj.Str) || gs.font == null) {
      if (s instanceof Obj.Str && gs.font == null) gs.font = fallbackFont();
      else return;
    }
    Font font = gs.font;
    byte[] bytes = ((Obj.Str) s).bytes;
    boolean type3 = "Type3".equals(font.subtype);
    float fs = gs.fontSize, th = gs.hScale;
    Paint fill = null, stroke = null;
    int mode = gs.render;
    boolean draw = canvas != null && mode != 3 && mode != 7;
    if (draw && !type3) {
      if (mode == 0 || mode == 2 || mode == 4 || mode == 6) fill = fillPaint();
      if (mode == 1 || mode == 2 || mode == 5 || mode == 6) {
        stroke = strokePaint();
        if (stroke != null) stroke.setStrokeWidth(gs.lineWidth / Math.max(1e-3f, Math.abs(fs)));
      }
      for (Paint p : new Paint[] {fill, stroke}) {
        if (p == null) continue;
        p.setTypeface(font.typeface);
        p.setTextSize(1);
        if (p == stroke) p.setStrokeWidth(gs.lineWidth / Math.max(1e-3f, Math.abs(fs)));
      }
    }
    String at = actualText.isEmpty() ? null : actualText.get(actualText.size() - 1);
    for (Font.Glyph g : font.glyphs(bytes)) {
      double w0;
      if (type3) w0 = g.width * font.fontMatrix[0];
      else w0 = g.width / 1000.0;
      // the text rendering matrix: font size, horizontal scale and rise over the text and current matrices
      double[] trm = mul(new double[] {fs * th, 0, 0, fs, 0, gs.rise}, mul(tm, gs.ctm));
      if (type3) {
        if (canvas != null && mode != 3 && mode != 7) type3Glyph(font, g, trm);
      } else if (draw && g.unicode != null && (fill != null || stroke != null)) {
        drawGlyph(g, w0, trm, fill, stroke);
      }
      if (sink != null) {
        double[] t = mul(trm, display);
        double gw = Math.max(w0, 0.05);
        double[] p0 = apply(t, 0, -0.22), p1 = apply(t, gw, -0.22), p2 = apply(t, gw, 0.88), p3 = apply(t, 0, 0.88);
        RectF box = new RectF((float) min4(p0[0], p1[0], p2[0], p3[0]), (float) min4(p0[1], p1[1], p2[1], p3[1]),
            (float) max4(p0[0], p1[0], p2[0], p3[0]), (float) max4(p0[1], p1[1], p2[1], p3[1]));
        float size = (float) Math.sqrt(Math.abs(t[0] * t[3] - t[1] * t[2]));
        // the box in user space, y down (so lines compare as on an unrotated page)
        double[] u0 = apply(trm, 0, -0.22), u1 = apply(trm, gw, -0.22), u2 = apply(trm, gw, 0.88), u3 = apply(trm, 0, 0.88);
        RectF user = new RectF((float) min4(u0[0], u1[0], u2[0], u3[0]), (float) -max4(u0[1], u1[1], u2[1], u3[1]),
            (float) max4(u0[0], u1[0], u2[0], u3[0]), (float) -min4(u0[1], u1[1], u2[1], u3[1]));
        if (at != null) {
          if (actualBox == null) { actualBox = new RectF(box); actualUser = new RectF(user); actualSize = size; }
          else { actualBox.union(box); actualUser.union(user); }
        } else if (g.unicode != null) {
          sink.glyph(g.unicode, box, user, size, newText, marked.size());
          newText = false;
        }
      }
      double tx = (w0 * fs + gs.charSpace + (g.space ? gs.wordSpace : 0)) * th;
      tm = mul(new double[] {1, 0, 0, 1, tx, 0}, tm);
    }
  }
  private Font fallbackFont() {
    Obj.Dict d = new Obj.Dict();
    d.put("Subtype", new Obj.Name("Type1"));
    d.put("BaseFont", new Obj.Name("Helvetica"));
    return new Font(f, d);
  }
  private static double min4(double a, double b, double c, double d) { return Math.min(Math.min(a, b), Math.min(c, d)); }
  private static double max4(double a, double b, double c, double d) { return Math.max(Math.max(a, b), Math.max(c, d)); }
  /** a glyph in the system typeface, scaled to its width in the font */
  private void drawGlyph(Font.Glyph g, double w0, double[] trm, Paint fill, Paint stroke) {
    String u = g.unicode;
    if (u.isEmpty() || u.equals(" ") || u.equals(" ")) return;
    Paint m = fill != null ? fill : stroke;
    float measured = m.measureText(u);
    double sx = 1;
    if (measured > 0.01 && w0 > 0.01) sx = Math.max(0.4, Math.min(2.5, w0 / measured));
    // glyph space: y down for the canvas text, scaled to the width
    double[] gm = mul(new double[] {sx, 0, 0, -1, 0, 0}, trm);
    canvas.setMatrix(android(mul(gm, base)));
    if (fill != null) canvas.drawText(u, 0, 0, fill);
    if (stroke != null) canvas.drawText(u, 0, 0, stroke);
  }
  private void type3Glyph(Font font, Font.Glyph g, double[] trm) {
    if (font.charProcs == null) return;
    String name = font.differences[g.code & 0xff];
    if (name == null) {
      String u = g.unicode;
      if (u != null && u.length() == 1) {
        for (java.util.Map.Entry<String, Integer> e : Encodings.NAMES.entrySet()) if (e.getValue() == u.charAt(0)) { name = e.getKey(); break; }
      }
    }
    Object proc = name == null ? null : f.resolve(font.charProcs.get(name));
    if (!(proc instanceof Obj.Stream)) return;
    save();
    gs.ctm = mul(font.fontMatrix, trm);
    Obj.Dict res = font.resources != null ? font.resources : gs.resources;
    run(Filters.decode(f, (Obj.Stream) proc, null), res);
    restore();
  }

  // ---------------------------------------------------------------- XObjects and images
  private void xobject(String name) {
    if (name == null || gs.resources == null) return;
    Obj.Dict all = f.dict(gs.resources.get("XObject"));
    Object x = all == null ? null : f.resolve(all.get(name));
    if (!(x instanceof Obj.Stream)) return;
    Obj.Stream s = (Obj.Stream) x;
    String sub = Obj.name(f.resolve(s.dict.get("Subtype")));
    if ("Image".equals(sub)) {
      noteAlt(s.dict);
      if (canvas != null) image(s.dict, null, s);
    } else if ("Form".equals(sub)) {
      form(s, null);
    }
  }
  /** a form XObject: its matrix, its bounding box as a clip, its resources (or the parent's) */
  void form(Obj.Stream s, double[] extra) {
    save();
    double[] m = fromList(f, s.dict.get("Matrix"), new double[] {1, 0, 0, 1, 0, 0});
    if (extra != null) m = mul(m, extra);
    gs.ctm = mul(m, gs.ctm);
    gs.patternBase = gs.ctm.clone();
    double[] bbox = Function.nums(f, s.dict.get("BBox"));
    if (canvas != null && bbox != null && bbox.length >= 4) {
      setMatrix(gs.ctm);
      canvas.clipRect((float) Math.min(bbox[0], bbox[2]), (float) Math.min(bbox[1], bbox[3]), (float) Math.max(bbox[0], bbox[2]), (float) Math.max(bbox[1], bbox[3]));
    }
    Obj.Dict res = f.dict(s.dict.get("Resources"));
    // a transparency group's constant alpha applies to what it draws (approximated per object)
    run(Filters.decode(f, s, null), res != null ? res : gs.resources);
    restore();
  }
  private void image(Obj.Dict d, byte[] inline, Obj.Stream s) {
    int fill = color(gs.fillCs, gs.fillC, 1);
    Bitmap b;
    try {
      b = Images.decode(f, d, inline, s, gs.resources, fill);
    } catch (RuntimeException e) {
      b = null;
    }
    if (b == null) return;
    // the unit square, image rows top down
    double[] m = mul(new double[] {1.0 / b.getWidth(), 0, 0, -1.0 / b.getHeight(), 0, 1}, gs.ctm);
    canvas.setMatrix(android(device(m)));
    Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
    p.setAlpha(Math.round(gs.fillAlpha * 255));
    canvas.drawBitmap(b, 0, 0, p);
  }
  private void inlineImage(Lexer l) {
    Obj.Dict d = new Obj.Dict();
    while (true) {
      Object k = l.next();
      if (k == null) return;
      if (k instanceof Obj.Op && ((Obj.Op) k).op.equals("ID")) break;
      if (k instanceof Obj.Name) d.put(((Obj.Name) k).name, l.next());
    }
    // the data: after one white space, up to EI followed by white space
    int start = l.pos + 1;
    int end = start;
    byte[] b = l.b;
    while (end + 2 < l.end) {
      if (b[end] == 'E' && b[end + 1] == 'I' && Lexer.white(b[end + 2] & 0xff) && end > start && Lexer.white(b[end - 1] & 0xff)) break;
      end++;
    }
    byte[] data = java.util.Arrays.copyOfRange(b, start, Math.max(start, end - 1));
    l.pos = Math.min(l.end, end + 2);
    noteAlt(d);
    if (canvas != null) image(d, data, null);
  }
  /** the alt text of an image: the marked content around it (Alt, or its structure element's by MCID) */
  private void noteAlt(Obj.Dict imageDict) {
    for (int i = marked.size() - 1; i >= 0; i--) {
      Obj.Dict m = marked.get(i);
      Object alt = f.resolve(m.get("Alt"));
      if (alt instanceof Obj.Str) { imageAlt.add(((Obj.Str) alt).text()); return; }
      Object mcid = m.get("MCID");
      if (mcid instanceof Number && structAlt != null) {
        String a = structAlt.get(((Number) mcid).intValue());
        if (a != null) { imageAlt.add(a); return; }
      }
    }
  }
  /** MCID -> the alt text of its structure element, for the page */
  HashMap<Integer, String> structAlt;

  // ---------------------------------------------------------------- annotations
  /** an annotation's appearance (12.5.5): its form fitted to its rectangle */
  void appearance(Obj.Stream ap, double[] rect) {
    double[] bbox = Function.nums(f, ap.dict.get("BBox"));
    if (bbox == null || bbox.length < 4 || rect == null) return;
    double[] m = fromList(f, ap.dict.get("Matrix"), new double[] {1, 0, 0, 1, 0, 0});
    double[] c0 = apply(m, bbox[0], bbox[1]), c1 = apply(m, bbox[2], bbox[1]), c2 = apply(m, bbox[2], bbox[3]), c3 = apply(m, bbox[0], bbox[3]);
    double x0 = min4(c0[0], c1[0], c2[0], c3[0]), y0 = min4(c0[1], c1[1], c2[1], c3[1]);
    double x1 = max4(c0[0], c1[0], c2[0], c3[0]), y1 = max4(c0[1], c1[1], c2[1], c3[1]);
    double rx0 = Math.min(rect[0], rect[2]), ry0 = Math.min(rect[1], rect[3]), rx1 = Math.max(rect[0], rect[2]), ry1 = Math.max(rect[1], rect[3]);
    double sxx = x1 - x0 < 1e-6 ? 1 : (rx1 - rx0) / (x1 - x0), syy = y1 - y0 < 1e-6 ? 1 : (ry1 - ry0) / (y1 - y0);
    double[] a = {sxx, 0, 0, syy, rx0 - x0 * sxx, ry0 - y0 * syy};
    form(ap, a);
  }
}
