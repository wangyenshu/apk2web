package a2w;

import org.teavm.jso.JSObject;
import java.util.ArrayList;

/** A compiled XML element (layouts, drawables, animations, color lists). */
public final class XmlNode {
  public final String tag;
  /** ns, name, value triples; ns is "a" (android), "x" (app), "" (none) */
  public final String[] attrs;
  private final JSObject js;
  private ArrayList<XmlNode> children;

  public XmlNode(JSObject n) {
    js = n;
    tag = Res.nTag(n);
    attrs = Res.split(Res.nAttrs(n));
  }
  public static XmlNode of(JSObject n) { return n == null ? null : new XmlNode(n); }

  // an element read from a pull parser rather than the compiled resources
  private String text, tail;
  private XmlNode(String tag, String[] attrs) { js = null; this.tag = tag; this.attrs = attrs; children = new ArrayList<>(); }

  /**
   * The element the parser is at (or the document's first element), read to its end tag: namespaces map to the
   * compiled form's ("a" for android, "x" for the app's res-auto, "" otherwise). The parser is left at the end tag.
   */
  public static XmlNode read(org.xmlpull.v1.XmlPullParser p) throws org.xmlpull.v1.XmlPullParserException, java.io.IOException {
    int t = p.getEventType();
    while (t != org.xmlpull.v1.XmlPullParser.START_TAG && t != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) t = p.next();
    if (t != org.xmlpull.v1.XmlPullParser.START_TAG) throw new org.xmlpull.v1.XmlPullParserException(p.getPositionDescription() + ": No start tag found");
    return element(p);
  }
  private static XmlNode element(org.xmlpull.v1.XmlPullParser p) throws org.xmlpull.v1.XmlPullParserException, java.io.IOException {
    int n = p.getAttributeCount();
    String[] a = new String[n * 3];
    for (int i = 0; i < n; i++) {
      String ns = p.getAttributeNamespace(i);
      a[i * 3] = XmlResParser.ANDROID.equals(ns) ? "a" : ns != null && (XmlResParser.AUTO.equals(ns) || ns.startsWith("http://schemas.android.com/apk/res/")) ? "x" : "";
      a[i * 3 + 1] = p.getAttributeName(i);
      a[i * 3 + 2] = p.getAttributeValue(i);
    }
    XmlNode e = new XmlNode(p.getName(), a);
    StringBuilder chars = new StringBuilder();
    XmlNode last = null;
    for (int t = p.next(); t != org.xmlpull.v1.XmlPullParser.END_TAG; t = p.next()) {
      if (t == org.xmlpull.v1.XmlPullParser.END_DOCUMENT) throw new org.xmlpull.v1.XmlPullParserException("Unexpected end of document");
      if (t == org.xmlpull.v1.XmlPullParser.TEXT) chars.append(p.getText());
      else if (t == org.xmlpull.v1.XmlPullParser.START_TAG) {
        if (last == null) e.text = blank(chars); else last.tail = blank(chars);
        chars.setLength(0);
        last = element(p);
        e.children.add(last);
      }
    }
    if (last == null) e.text = blank(chars); else last.tail = blank(chars);
    return e;
  }
  private static String blank(StringBuilder b) { return b.toString().trim().isEmpty() ? null : b.toString(); }

  public ArrayList<XmlNode> children() {
    if (children == null && js != null) {
      int c = Res.nCount(js);
      children = new ArrayList<>(c);
      for (int i = 0; i < c; i++) children.add(new XmlNode(Res.nChild(js, i)));
    }
    return children;
  }
  public String get(String ns, String name) {
    for (int i = 0; i + 2 < attrs.length; i += 3) if (attrs[i + 1].equals(name) && attrs[i].equals(ns)) return attrs[i + 2];
    return null;
  }
  public String a(String name) { return get("a", name); }
  /** character data before the first child / after this element (null when only whitespace) */
  public String text() { return js == null ? text : Res.nText(js); }
  public String tail() { return js == null ? tail : Res.nTail(js); }
  public String toString() { return "<" + tag + ">"; }
}
