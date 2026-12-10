package a2w.pdf;

import android.graphics.Typeface;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * (not API) A PDF font (ISO 32000-1 9.6-9.10): how a string's bytes split into codes, each code's width (Widths,
 * a standard 14 font's metrics, or W and DW for a CIDFont) and Unicode text (ToUnicode, else the encoding and its
 * Differences' glyph names, else the code), and the system typeface that stands for it by its name and descriptor
 * (serif, sans serif or monospace; bold, italic). Type3 fonts keep their glyph procedures.
 */
final class Font {
  final String subtype, baseFont;
  final boolean composite;
  CMap encoding;     // composite: code -> CID
  CMap toUnicode;
  char[] codeToUnicode = new char[256];   // simple fonts
  String[] differences = new String[256];
  float[] widths = new float[256];
  boolean[] hasWidth = new boolean[256];
  float missingWidth;
  float defaultWidth = 1000;
  final HashMap<Integer, Float> cidWidths = new HashMap<>();
  boolean symbolic, serif, mono, bold, italic, standardSymbol;
  Typeface typeface;
  // Type3
  Obj.Dict charProcs, resources;
  double[] fontMatrix = {0.001, 0, 0, 0.001, 0, 0};
  final Obj.Dict dict;

  Font(PdfFile f, Obj.Dict d) {
    dict = d;
    subtype = Obj.name(f.resolve(d.get("Subtype")));
    String bf = Obj.name(f.resolve(d.get("BaseFont")));
    if (bf != null && bf.length() > 7 && bf.charAt(6) == '+') bf = bf.substring(7);   // a subset's tag
    baseFont = bf == null ? "" : bf;
    composite = "Type0".equals(subtype);
    Obj.Dict desc;
    if (composite) {
      Object enc = f.resolve(d.get("Encoding"));
      if (enc instanceof Obj.Name) encoding = CMap.predefined(((Obj.Name) enc).name);
      else if (enc instanceof Obj.Stream) encoding = CMap.parse(f, Filters.decode(f, (Obj.Stream) enc, null));
      else encoding = CMap.identity(false);
      List<Object> desc0 = f.array(d.get("DescendantFonts"));
      Obj.Dict cidFont = desc0 != null && !desc0.isEmpty() ? f.dict(desc0.get(0)) : new Obj.Dict();
      defaultWidth = (float) Obj.num(f.resolve(cidFont.get("DW")), 1000);
      List<Object> w = f.array(cidFont.get("W"));
      if (w != null) {
        for (int i = 0; i < w.size(); ) {
          int first = Obj.integer(f.resolve(w.get(i)), 0);
          Object next = i + 1 < w.size() ? f.resolve(w.get(i + 1)) : null;
          if (next instanceof List) {
            List<?> ws = (List<?>) next;
            for (int k = 0; k < ws.size(); k++) cidWidths.put(first + k, (float) Obj.num(f.resolve(ws.get(k)), defaultWidth));
            i += 2;
          } else {
            int last = Obj.integer(next, first);
            float wv = (float) Obj.num(i + 2 < w.size() ? f.resolve(w.get(i + 2)) : null, defaultWidth);
            for (int c = first; c <= last && c - first < 65536; c++) cidWidths.put(c, wv);
            i += 3;
          }
        }
      }
      desc = f.dict(cidFont.get("FontDescriptor"));
      String cbf = Obj.name(f.resolve(cidFont.get("BaseFont")));
      if (baseFont.isEmpty() && cbf != null) style(cbf);
    } else {
      Object fc = f.resolve(d.get("FirstChar"));
      List<Object> w = f.array(d.get("Widths"));
      int first = Obj.integer(fc, 0);
      if (w != null) {
        for (int i = 0; i < w.size() && first + i < 256; i++) {
          if (first + i < 0) continue;
          widths[first + i] = (float) Obj.num(f.resolve(w.get(i)), 0);
          hasWidth[first + i] = true;
        }
      }
      desc = f.dict(d.get("FontDescriptor"));
      if ("Type3".equals(subtype)) {
        charProcs = f.dict(d.get("CharProcs"));
        resources = f.dict(d.get("Resources"));
        List<Object> fm = f.array(d.get("FontMatrix"));
        if (fm != null && fm.size() == 6) for (int i = 0; i < 6; i++) fontMatrix[i] = Obj.num(f.resolve(fm.get(i)), fontMatrix[i]);
      }
    }
    if (desc != null) {
      int flags = Obj.integer(f.resolve(desc.get("Flags")), 0);
      symbolic = (flags & 4) != 0;
      serif = (flags & 2) != 0;
      mono = (flags & 1) != 0;
      italic = (flags & 64) != 0 || Obj.num(f.resolve(desc.get("ItalicAngle")), 0) != 0;
      bold = (flags & (1 << 18)) != 0 || Obj.num(f.resolve(desc.get("FontWeight")), 400) >= 600 || Obj.num(f.resolve(desc.get("StemV")), 0) > 120;
      missingWidth = (float) Obj.num(f.resolve(desc.get("MissingWidth")), 0);
    }
    style(baseFont);
    Object tu = f.resolve(d.get("ToUnicode"));
    if (tu instanceof Obj.Stream) toUnicode = CMap.parse(f, Filters.decode(f, (Obj.Stream) tu, null));
    else if (tu instanceof Obj.Name && composite) toUnicode = CMap.predefined(((Obj.Name) tu).name);
    if (!composite) simpleEncoding(f, d);
    if (!composite && !"Type3".equals(subtype)) standardWidths();
    typeface = Typeface.create(mono ? Typeface.MONOSPACE : serif ? Typeface.SERIF : Typeface.SANS_SERIF,
        (bold ? Typeface.BOLD : 0) | (italic ? Typeface.ITALIC : 0));
  }
  /** the style a font's name tells */
  private void style(String n) {
    String s = n.toLowerCase(java.util.Locale.ROOT);
    if (s.contains("courier") || s.contains("mono") || s.contains("consol") || s.contains("typewriter")) mono = true;
    if (s.contains("times") || s.contains("serif") && !s.contains("sans") || s.contains("roman") || s.contains("georgia")
        || s.contains("garamond") || s.contains("palatino") || s.contains("minion") || s.contains("cambria") || s.contains("book")) serif = true;
    if (s.contains("sans") || s.contains("helvetica") || s.contains("arial") || s.contains("verdana") || s.contains("calibri")) serif = false;
    if (s.contains("bold") || s.contains("black") || s.contains("heavy") || s.contains("semibold") || s.contains(",bold")) bold = true;
    if (s.contains("italic") || s.contains("oblique")) italic = true;
    if (s.equals("symbol") || s.startsWith("symbol,") || s.startsWith("symbolmt")) standardSymbol = true;
  }
  private void simpleEncoding(PdfFile f, Obj.Dict d) {
    char[] base;
    String bn = baseFont.toLowerCase(java.util.Locale.ROOT);
    if (standardSymbol || bn.startsWith("symbol")) base = Encodings.SYMBOL;
    else if (bn.startsWith("zapfdingbats") || bn.startsWith("dingbats")) base = Encodings.ZAPF;
    else if (symbolic && !(f.resolve(d.get("Encoding")) != null)) base = Encodings.STANDARD;
    else base = Encodings.STANDARD;
    Object enc = f.resolve(d.get("Encoding"));
    if (enc instanceof Obj.Name) {
      char[] t = Encodings.table(((Obj.Name) enc).name);
      if (t != null) base = t;
    } else if (enc instanceof Obj.Dict) {
      char[] t = Encodings.table(Obj.name(f.resolve(((Obj.Dict) enc).get("BaseEncoding"))));
      if (t != null) base = t;
      else if (!symbolic && !"Type3".equals(subtype)) base = Encodings.STANDARD;
    } else if (!symbolic && enc == null && "TrueType".equals(subtype)) {
      base = Encodings.WIN_ANSI;
    }
    System.arraycopy(base, 0, codeToUnicode, 0, 256);
    if (enc instanceof Obj.Dict) {
      List<Object> diffs = f.array(((Obj.Dict) enc).get("Differences"));
      if (diffs != null) {
        int code = 0;
        for (Object o : diffs) {
          o = f.resolve(o);
          if (o instanceof Number) code = ((Number) o).intValue();
          else if (o instanceof Obj.Name && code >= 0 && code < 256) {
            String n = ((Obj.Name) o).name;
            differences[code] = n;
            String u = Encodings.unicode(n);
            codeToUnicode[code] = u != null && u.length() == 1 ? u.charAt(0) : u != null ? '￿' : codeToUnicode[code];
            code++;
          }
        }
      }
    }
  }
  /** a standard 14 font without Widths: its metrics' widths for the common characters (approximated by class) */
  private void standardWidths() {
    boolean any = false;
    for (boolean h : hasWidth) any |= h;
    if (any) return;
    for (int c = 0; c < 256; c++) {
      char u = codeToUnicode[c];
      if (u == 0) continue;
      widths[c] = mono ? 600 : approxWidth(u);
      hasWidth[c] = true;
    }
  }
  private float approxWidth(char u) {
    if (u == ' ') return 250 + (serif ? 0 : 28);
    if ("ijl.,:;'|!".indexOf(u) >= 0) return serif ? 278 : 222;
    if ("ft()[]-r".indexOf(u) >= 0) return 333;
    if ("mwMW".indexOf(u) >= 0) return 833;
    if (Character.isUpperCase(u)) return 667;
    if (Character.isDigit(u)) return 500;
    return serif ? 444 : 556;
  }

  /** a shown glyph: its code (and length), CID, width in text space units (thousandths), Unicode text */
  static final class Glyph {
    int code, len, cid;
    float width;
    String unicode;
    boolean space;
  }
  /** the string's glyphs */
  List<Glyph> glyphs(byte[] s) {
    ArrayList<Glyph> out = new ArrayList<>(s.length);
    int p = 0;
    while (p < s.length) {
      Glyph g = new Glyph();
      if (composite) {
        int n = encoding.codeLength(s, p);
        long code = 0;
        for (int i = 0; i < n && p + i < s.length; i++) code = (code << 8) | (s[p + i] & 0xff);
        g.code = (int) code;
        g.len = n;
        g.cid = encoding.cid(n, code);
        Float w = cidWidths.get(g.cid);
        g.width = w != null ? w : defaultWidth;
        g.unicode = toUnicode != null ? toUnicode.toUnicode(n, code) : null;
        if (g.unicode == null && encoding.unicodeCodes) g.unicode = String.valueOf((char) code);
        g.space = n == 1 && code == 32;
        p += n;
      } else {
        int c = s[p] & 0xff;
        g.code = c;
        g.len = 1;
        g.cid = c;
        g.width = hasWidth[c] ? widths[c] : missingWidth;
        if (toUnicode != null) g.unicode = toUnicode.toUnicode(1, c);
        if (g.unicode == null) {
          char u = codeToUnicode[c];
          if (u == '￿') g.unicode = Encodings.unicode(differences[c]);
          else if (u != 0) g.unicode = String.valueOf(u);
          else if (differences[c] != null) g.unicode = Encodings.unicode(differences[c]);
          else if (c >= 32) g.unicode = String.valueOf((char) c);
        }
        g.space = c == 32;
        p++;
      }
      out.add(g);
    }
    return out;
  }
}
