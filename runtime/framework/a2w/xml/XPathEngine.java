package a2w.xml;

import a2w.xml.dom.Attr;
import a2w.xml.dom.Document;
import a2w.xml.dom.Element;
import a2w.xml.dom.NamedNodeMap;
import a2w.xml.dom.Node;
import a2w.xml.dom.NodeList;
import a2w.xml.dom.ProcessingInstruction;
import a2w.xml.namespace.NamespaceContext;
import a2w.xml.namespace.QName;
import a2w.xml.sax.InputSource;
import a2w.xml.xpath.XPath;
import a2w.xml.xpath.XPathConstants;
import a2w.xml.xpath.XPathExpression;
import a2w.xml.xpath.XPathExpressionException;
import a2w.xml.xpath.XPathFactory;
import a2w.xml.xpath.XPathFactoryConfigurationException;
import a2w.xml.xpath.XPathFunction;
import a2w.xml.xpath.XPathFunctionException;
import a2w.xml.xpath.XPathFunctionResolver;
import a2w.xml.xpath.XPathVariableResolver;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;

/**
 * The platform's XPathFactory (javax.xml.xpath's default object model): an XPath 1.0 engine over any org.w3c.dom tree.
 * The data model follows the spec and Android's Xalan on DOM: adjacent text and CDATA nodes are one text node, entity
 * references are transparent, namespace declarations are namespace nodes (the xmlns attributes in scope), and a name
 * test without a prefix matches no namespace, and strings are counted in UTF-16 units (as Xalan does). Extension functions and variables come from the resolvers set when the
 * expression was compiled.
 */
public final class XPathEngine {
  private XPathEngine() {}

  static final String XML_NS = "http://www.w3.org/XML/1998/namespace";

  /** XPathFactory.newInstance()'s platform default */
  public static final class Factory extends XPathFactory {
    boolean secure;
    XPathVariableResolver vars;
    XPathFunctionResolver funcs;
    public Factory() {}
    @Override public boolean isObjectModelSupported(String model) {
      if (model == null) throw new NullPointerException("objectModel == null");
      return model.equals(DEFAULT_OBJECT_MODEL_URI);
    }
    @Override public void setFeature(String name, boolean value) throws XPathFactoryConfigurationException {
      if (name == null) throw new NullPointerException("name == null");
      if (!name.equals(a2w.xml.XMLConstants.FEATURE_SECURE_PROCESSING)) throw new XPathFactoryConfigurationException("Feature " + name + " is not supported");
      secure = value;
    }
    @Override public boolean getFeature(String name) throws XPathFactoryConfigurationException {
      if (name == null) throw new NullPointerException("name == null");
      if (!name.equals(a2w.xml.XMLConstants.FEATURE_SECURE_PROCESSING)) throw new XPathFactoryConfigurationException("Feature " + name + " is not supported");
      return secure;
    }
    @Override public void setXPathVariableResolver(XPathVariableResolver r) {
      if (r == null) throw new NullPointerException("resolver == null");
      vars = r;
    }
    @Override public void setXPathFunctionResolver(XPathFunctionResolver r) {
      if (r == null) throw new NullPointerException("resolver == null");
      funcs = r;
    }
    @Override public XPath newXPath() { return new Impl(vars, funcs, secure); }
  }

  static final class Impl implements XPath {
    final XPathVariableResolver origVars;
    final XPathFunctionResolver origFuncs;
    final boolean secure;
    XPathVariableResolver vars;
    XPathFunctionResolver funcs;
    NamespaceContext ns;
    Impl(XPathVariableResolver v, XPathFunctionResolver f, boolean secure) { origVars = vars = v; origFuncs = funcs = f; this.secure = secure; }
    @Override public void reset() { vars = origVars; funcs = origFuncs; ns = null; }
    @Override public void setXPathVariableResolver(XPathVariableResolver r) { if (r == null) throw new NullPointerException("resolver == null"); vars = r; }
    @Override public XPathVariableResolver getXPathVariableResolver() { return vars; }
    @Override public void setXPathFunctionResolver(XPathFunctionResolver r) { if (r == null) throw new NullPointerException("resolver == null"); funcs = r; }
    @Override public XPathFunctionResolver getXPathFunctionResolver() { return funcs; }
    @Override public void setNamespaceContext(NamespaceContext c) { if (c == null) throw new NullPointerException("nsContext == null"); ns = c; }
    @Override public NamespaceContext getNamespaceContext() { return ns; }
    @Override public XPathExpression compile(String expression) throws XPathExpressionException {
      if (expression == null) throw new NullPointerException("expression == null");
      try {
        return new Compiled(new Parser(expression, ns).parse(), vars, funcs, secure);
      } catch (Fail f) {
        throw f.checked();
      }
    }
    @Override public Object evaluate(String expression, Object item, QName returnType) throws XPathExpressionException {
      if (expression == null) throw new NullPointerException("expression == null");
      checkType(returnType);
      return compile(expression).evaluate(item, returnType);
    }
    @Override public String evaluate(String expression, Object item) throws XPathExpressionException {
      return (String) evaluate(expression, item, XPathConstants.STRING);
    }
    @Override public Object evaluate(String expression, InputSource source, QName returnType) throws XPathExpressionException {
      if (source == null) throw new NullPointerException("source == null");
      if (expression == null) throw new NullPointerException("expression == null");
      checkType(returnType);
      return compile(expression).evaluate(source, returnType);
    }
    @Override public String evaluate(String expression, InputSource source) throws XPathExpressionException {
      return (String) evaluate(expression, source, XPathConstants.STRING);
    }
  }

  static void checkType(QName t) {
    if (t == null) throw new NullPointerException("returnType == null");
    if (!t.equals(XPathConstants.NUMBER) && !t.equals(XPathConstants.STRING) && !t.equals(XPathConstants.BOOLEAN)
        && !t.equals(XPathConstants.NODE) && !t.equals(XPathConstants.NODESET))
      throw new IllegalArgumentException("Unknown return type: " + t);
  }

  static final class Compiled implements XPathExpression {
    final Expr expr;
    final XPathVariableResolver vars;
    final XPathFunctionResolver funcs;
    final boolean secure;
    Compiled(Expr e, XPathVariableResolver v, XPathFunctionResolver f, boolean secure) { expr = e; vars = v; funcs = f; this.secure = secure; }
    @Override public Object evaluate(Object item, QName returnType) throws XPathExpressionException {
      checkType(returnType);
      Node n = item instanceof Node ? (Node) item : Dom.Impl.INSTANCE.createDocument(null, null, null);
      Env env = new Env(vars, funcs, secure);
      try {
        return result(expr.eval(n, 1, 1, env), returnType);
      } catch (Fail f) {
        throw f.checked();
      }
    }
    @Override public String evaluate(Object item) throws XPathExpressionException { return (String) evaluate(item, XPathConstants.STRING); }
    @Override public Object evaluate(InputSource source, QName returnType) throws XPathExpressionException {
      if (source == null) throw new NullPointerException("source == null");
      checkType(returnType);
      Document d;
      try {
        d = a2w.xml.parsers.DocumentBuilderFactory.newNSInstance().newDocumentBuilder().parse(source);
      } catch (Exception e) {
        throw new XPathExpressionException(e);
      }
      return evaluate(d, returnType);
    }
    @Override public String evaluate(InputSource source) throws XPathExpressionException { return (String) evaluate(source, XPathConstants.STRING); }
    @Override public String toString() { return expr.toString(); }
  }

  static Object result(Object v, QName t) {
    if (t.equals(XPathConstants.STRING)) return str(v);
    if (t.equals(XPathConstants.NUMBER)) return num(v);
    if (t.equals(XPathConstants.BOOLEAN)) return bool(v);
    if (!(v instanceof Nodes)) throw new Fail("Can not convert " + typeName(v) + " to a NodeList!");
    Nodes s = (Nodes) v;
    if (t.equals(XPathConstants.NODESET)) return new NL(s);
    return s.isEmpty() ? null : s.get(0);
  }

  static String typeName(Object v) {
    return v instanceof String ? "#STRING" : v instanceof Double ? "#NUMBER" : v instanceof Boolean ? "#BOOLEAN" : "#UNKNOWN";
  }

  /** an evaluation failure; XPathExpressionException at the API */
  static final class Fail extends RuntimeException {
    Fail(String m) { super(m); }
    Fail(Throwable cause) { super(cause); }
    XPathExpressionException checked() {
      return getCause() != null ? new XPathExpressionException(getCause()) : new XPathExpressionException(getMessage());
    }
  }

  /** a node-set: distinct nodes in document order */
  static final class Nodes extends ArrayList<Node> {
    Nodes() {}
    Nodes(int n) { super(n); }
  }

  static final class NL implements NodeList {
    final List<Node> list;
    NL(List<Node> l) { list = l; }
    @Override public Node item(int i) { return i >= 0 && i < list.size() ? list.get(i) : null; }
    @Override public int getLength() { return list.size(); }
  }

  /** one evaluation: the resolvers and document order */
  static final class Env {
    final XPathVariableResolver vars;
    final XPathFunctionResolver funcs;
    final boolean secure;
    IdentityHashMap<Node, Integer> order;
    int next;
    Env(XPathVariableResolver v, XPathFunctionResolver f, boolean s) { vars = v; funcs = f; secure = s; }
    int order(Node n) {
      if (order == null) order = new IdentityHashMap<>();
      Integer i = order.get(n);
      if (i == null) {
        number(root(n));
        i = order.get(n);
        if (i == null) order.put(n, i = next++);
      }
      return i;
    }
    void number(Node n) {
      if (order.containsKey(n)) return;
      order.put(n, next++);
      NamedNodeMap a = n.getNodeType() == Node.ELEMENT_NODE ? n.getAttributes() : null;
      if (a != null) for (int i = 0; i < a.getLength(); i++) order.put(a.item(i), next++);
      NodeList k = n.getChildNodes();
      if (k != null) for (int i = 0, c = k.getLength(); i < c; i++) number(k.item(i));
    }
    IdentityHashMap<Node, Node> xmlNs;
    /** the namespace node every element has for the xml prefix: one detached xmlns:xml attribute per document */
    Node xmlNs(Document d) {
      if (xmlNs == null) xmlNs = new IdentityHashMap<>();
      Node a = xmlNs.get(d);
      if (a == null) {
        Attr x = d.createAttributeNS("http://www.w3.org/2000/xmlns/", "xmlns:xml");
        x.setValue(XML_NS);
        xmlNs.put(d, a = x);
      }
      return a;
    }
    Nodes sortUnique(List<Node> in) {
      IdentityHashMap<Node, Boolean> seen = new IdentityHashMap<>();
      Nodes out = new Nodes(in.size());
      for (Node n : in) if (seen.put(n, Boolean.TRUE) == null) out.add(n);
      if (out.size() > 1) {
        final int[] keys = new int[out.size()];
        Integer[] idx = new Integer[out.size()];
        for (int i = 0; i < keys.length; i++) { keys[i] = order(out.get(i)); idx[i] = i; }
        java.util.Arrays.sort(idx, (x, y) -> Integer.compare(keys[x], keys[y]));
        Nodes sorted = new Nodes(out.size());
        for (Integer i : idx) sorted.add(out.get(i));
        out = sorted;
      }
      return out;
    }
  }

  // ---------------------------------------------------------------- data model

  static boolean isText(Node n) { short t = n.getNodeType(); return t == Node.TEXT_NODE || t == Node.CDATA_SECTION_NODE; }

  static boolean isNsDecl(Node n) {
    if (n.getNodeType() != Node.ATTRIBUTE_NODE) return false;
    String q = n.getNodeName();
    return q.equals("xmlns") || q.startsWith("xmlns:");
  }

  static Node parent(Node n) {
    if (n.getNodeType() == Node.ATTRIBUTE_NODE) return ((Attr) n).getOwnerElement();
    Node p = n.getParentNode();
    while (p != null && p.getNodeType() == Node.ENTITY_REFERENCE_NODE) p = p.getParentNode();
    return p;
  }

  static Node root(Node n) {
    for (Node p = parent(n); p != null; p = parent(p)) n = p;
    return n;
  }

  /** the XPath children: entity references flattened, document types left out, a run of text nodes as its first node */
  static ArrayList<Node> kids(Node n) {
    ArrayList<Node> out = new ArrayList<>();
    short t = n.getNodeType();
    if (t == Node.ELEMENT_NODE || t == Node.DOCUMENT_NODE || t == Node.DOCUMENT_FRAGMENT_NODE || t == Node.ENTITY_REFERENCE_NODE) addKids(n, out);
    return out;
  }

  private static void addKids(Node n, ArrayList<Node> out) {
    NodeList k = n.getChildNodes();
    for (int i = 0, c = k.getLength(); i < c; i++) {
      Node x = k.item(i);
      switch (x.getNodeType()) {
        case Node.ENTITY_REFERENCE_NODE: addKids(x, out); break;
        case Node.TEXT_NODE:
        case Node.CDATA_SECTION_NODE:
          if (out.isEmpty() || !isText(out.get(out.size() - 1))) out.add(x);
          break;
        case Node.ELEMENT_NODE:
        case Node.COMMENT_NODE:
        case Node.PROCESSING_INSTRUCTION_NODE:
          out.add(x);
          break;
        default:
          break;
      }
    }
  }

  static void descendants(Node n, List<Node> out) {
    for (Node k : kids(n)) {
      out.add(k);
      if (k.getNodeType() == Node.ELEMENT_NODE) descendants(k, out);
    }
  }

  static ArrayList<Node> siblingsOf(Node n) {
    if (n.getNodeType() == Node.ATTRIBUTE_NODE) return null;
    Node p = parent(n);
    return p == null ? null : kids(p);
  }

  static int indexIn(ArrayList<Node> l, Node n) {
    for (int i = 0; i < l.size(); i++) if (l.get(i) == n) return i;
    // a text node inside a run: the run's first node stands for it
    if (isText(n)) for (Node p = n.getPreviousSibling(); p != null && isText(p); p = p.getPreviousSibling()) for (int i = 0; i < l.size(); i++) if (l.get(i) == p) return i;
    return -1;
  }

  static String strValue(Node n) {
    switch (n.getNodeType()) {
      case Node.DOCUMENT_NODE:
      case Node.ELEMENT_NODE:
      case Node.DOCUMENT_FRAGMENT_NODE:
      case Node.ENTITY_REFERENCE_NODE: {
        StringBuilder sb = new StringBuilder();
        text(n, sb);
        return sb.toString();
      }
      case Node.TEXT_NODE:
      case Node.CDATA_SECTION_NODE: {
        StringBuilder sb = new StringBuilder(n.getNodeValue());
        for (Node x = n.getNextSibling(); x != null && isText(x); x = x.getNextSibling()) sb.append(x.getNodeValue());
        return sb.toString();
      }
      default: {
        String v = n.getNodeValue();
        return v == null ? "" : v;
      }
    }
  }

  private static void text(Node n, StringBuilder sb) {
    NodeList k = n.getChildNodes();
    for (int i = 0, c = k.getLength(); i < c; i++) {
      Node x = k.item(i);
      short t = x.getNodeType();
      if (t == Node.TEXT_NODE || t == Node.CDATA_SECTION_NODE) sb.append(x.getNodeValue());
      else if (t == Node.ELEMENT_NODE || t == Node.ENTITY_REFERENCE_NODE) text(x, sb);
    }
  }

  /** the local part an XPath name test compares: Xalan uses the whole node name for DOM level 1 nodes */
  static String testName(Node n) {
    String l = n.getLocalName();
    return l != null ? l : n.getNodeName();
  }

  static String nsOf(Node n) {
    String u = n.getNamespaceURI();
    return u == null || u.isEmpty() ? null : u;
  }

  static String prefixOfDecl(Node n) {
    String q = n.getNodeName();
    return q.length() > 6 ? q.substring(6) : "";
  }

  static String localName(Node n) {
    short t = n.getNodeType();
    if (t == Node.ATTRIBUTE_NODE && isNsDecl(n)) return prefixOfDecl(n);
    if (t == Node.ELEMENT_NODE || t == Node.ATTRIBUTE_NODE) {
      String l = n.getLocalName();
      if (l != null) return l;
      String q = n.getNodeName();
      return q.substring(q.indexOf(':') + 1);
    }
    if (t == Node.PROCESSING_INSTRUCTION_NODE) return ((ProcessingInstruction) n).getTarget();
    return "";
  }

  static String qName(Node n) {
    short t = n.getNodeType();
    if (t == Node.ATTRIBUTE_NODE && isNsDecl(n)) return prefixOfDecl(n);
    if (t == Node.ELEMENT_NODE || t == Node.ATTRIBUTE_NODE) return n.getNodeName();
    if (t == Node.PROCESSING_INSTRUCTION_NODE) return ((ProcessingInstruction) n).getTarget();
    return "";
  }

  static String nsUri(Node n) {
    short t = n.getNodeType();
    if ((t == Node.ELEMENT_NODE || t == Node.ATTRIBUTE_NODE) && !isNsDecl(n)) { String u = n.getNamespaceURI(); return u == null ? "" : u; }
    return "";
  }

  // ---------------------------------------------------------------- conversions

  static String str(Object v) {
    if (v instanceof String) return (String) v;
    if (v instanceof Double) return str(((Double) v).doubleValue());
    if (v instanceof Boolean) return ((Boolean) v) ? "true" : "false";
    Nodes s = (Nodes) v;
    return s.isEmpty() ? "" : strValue(s.get(0));
  }

  static String str(double d) {
    if (Double.isNaN(d)) return "NaN";
    if (Double.isInfinite(d)) return d > 0 ? "Infinity" : "-Infinity";
    if (d == 0) return "0";
    if (d == Math.rint(d) && Math.abs(d) < 1e18) return Long.toString((long) d);
    return new java.math.BigDecimal(Double.toString(d)).stripTrailingZeros().toPlainString();
  }

  static double num(Object v) {
    if (v instanceof Double) return (Double) v;
    if (v instanceof Boolean) return ((Boolean) v) ? 1 : 0;
    return num(str(v));
  }

  static boolean ws(char c) { return c == ' ' || c == '\t' || c == '\n' || c == '\r'; }

  static double num(String s) {
    int a = 0, b = s.length();
    while (a < b && ws(s.charAt(a))) a++;
    while (b > a && ws(s.charAt(b - 1))) b--;
    int i = a;
    if (i < b && s.charAt(i) == '-') i++;
    int digits = 0;
    boolean dot = false;
    for (int k = i; k < b; k++) {
      char c = s.charAt(k);
      if (c >= '0' && c <= '9') digits++;
      else if (c == '.' && !dot) dot = true;
      else return Double.NaN;
    }
    if (digits == 0) return Double.NaN;
    return Double.parseDouble(s.substring(a, b));
  }

  static boolean bool(Object v) {
    if (v instanceof Boolean) return (Boolean) v;
    if (v instanceof Double) { double d = (Double) v; return d != 0 && !Double.isNaN(d); }
    if (v instanceof String) return !((String) v).isEmpty();
    return !((Nodes) v).isEmpty();
  }

  static Nodes nodes(Object v, String what) {
    if (v instanceof Nodes) return (Nodes) v;
    throw new Fail("Can not convert " + typeName(v) + " to a NodeList! (" + what + ")");
  }

  /** a value from Java code (a variable or an extension function) */
  static Object fromJava(Object o, Env env, String what) {
    if (o == null) throw new Fail(what + " returned null");
    if (o instanceof Node) { Nodes s = new Nodes(); s.add((Node) o); return s; }
    if (o instanceof NodeList) {
      NodeList l = (NodeList) o;
      ArrayList<Node> a = new ArrayList<>();
      for (int i = 0; i < l.getLength(); i++) a.add(l.item(i));
      return env.sortUnique(a);
    }
    if (o instanceof Boolean || o instanceof String) return o;
    if (o instanceof Number) return ((Number) o).doubleValue();
    return String.valueOf(o);
  }

  // ---------------------------------------------------------------- expressions

  abstract static class Expr {
    abstract Object eval(Node n, int pos, int size, Env env);
  }

  static final class Lit extends Expr {
    final Object v;
    Lit(Object v) { this.v = v; }
    @Override Object eval(Node n, int pos, int size, Env env) { return v; }
    @Override public String toString() { return v instanceof String ? "'" + v + "'" : str(v); }
  }

  static final class Var extends Expr {
    final QName q;
    Var(QName q) { this.q = q; }
    @Override Object eval(Node n, int pos, int size, Env env) {
      if (env.vars == null) throw new Fail("Variable $" + q + " cannot be resolved: no XPathVariableResolver");
      return fromJava(env.vars.resolveVariable(q), env, "variable $" + q);
    }
    @Override public String toString() { return "$" + q; }
  }

  static final int OR = 0, AND = 1, EQ = 2, NE = 3, LT = 4, LE = 5, GT = 6, GE = 7, ADD = 8, SUB = 9, MUL = 10, DIV = 11, MOD = 12;
  static final String[] OPS = {"or", "and", "=", "!=", "<", "<=", ">", ">=", "+", "-", "*", "div", "mod"};

  static final class Bin extends Expr {
    final int op;
    final Expr l, r;
    Bin(int op, Expr l, Expr r) { this.op = op; this.l = l; this.r = r; }
    @Override Object eval(Node n, int pos, int size, Env env) {
      switch (op) {
        case OR: return bool(l.eval(n, pos, size, env)) || bool(r.eval(n, pos, size, env));
        case AND: return bool(l.eval(n, pos, size, env)) && bool(r.eval(n, pos, size, env));
        case EQ: case NE: case LT: case LE: case GT: case GE: return compare(l.eval(n, pos, size, env), r.eval(n, pos, size, env), op);
        default: break;
      }
      double a = num(l.eval(n, pos, size, env)), b = num(r.eval(n, pos, size, env));
      switch (op) {
        case ADD: return a + b;
        case SUB: return a - b;
        case MUL: return a * b;
        case DIV: return a / b;
        default: return a % b;
      }
    }
    @Override public String toString() { return "(" + l + " " + OPS[op] + " " + r + ")"; }
  }

  static int flip(int op) { return op == LT ? GT : op == GT ? LT : op == LE ? GE : op == GE ? LE : op; }

  static boolean compare(Object a, Object b, int op) {
    if (a instanceof Nodes && b instanceof Nodes) {
      Nodes x = (Nodes) a, y = (Nodes) b;
      if (x.isEmpty() || y.isEmpty()) return false;
      String[] ys = new String[y.size()];
      for (int i = 0; i < ys.length; i++) ys[i] = strValue(y.get(i));
      for (Node m : x) {
        String s = strValue(m);
        for (String t : ys) if (atoms(s, t, op)) return true;
      }
      return false;
    }
    if (a instanceof Nodes) return set((Nodes) a, b, op);
    if (b instanceof Nodes) return set((Nodes) b, a, flip(op));
    return atoms(a, b, op);
  }

  static boolean set(Nodes s, Object o, int op) {
    if (o instanceof Boolean) return atoms(!s.isEmpty(), o, op);
    for (Node m : s) {
      Object v = o instanceof Double ? (Object) num(strValue(m)) : strValue(m);
      if (atoms(v, o, op)) return true;
    }
    return false;
  }

  static boolean atoms(Object a, Object b, int op) {
    if (op == EQ || op == NE) {
      boolean eq;
      if (a instanceof Boolean || b instanceof Boolean) eq = bool(a) == bool(b);
      else if (a instanceof Double || b instanceof Double) eq = num(a) == num(b);
      else eq = str(a).equals(str(b));
      return op == EQ ? eq : !eq;
    }
    double x = num(a), y = num(b);
    switch (op) {
      case LT: return x < y;
      case LE: return x <= y;
      case GT: return x > y;
      default: return x >= y;
    }
  }

  static final class Neg extends Expr {
    final Expr e;
    Neg(Expr e) { this.e = e; }
    @Override Object eval(Node n, int pos, int size, Env env) { return -num(e.eval(n, pos, size, env)); }
    @Override public String toString() { return "-" + e; }
  }

  static final class Union extends Expr {
    final Expr l, r;
    Union(Expr l, Expr r) { this.l = l; this.r = r; }
    @Override Object eval(Node n, int pos, int size, Env env) {
      Nodes a = nodes(l.eval(n, pos, size, env), "|"), b = nodes(r.eval(n, pos, size, env), "|");
      if (a.isEmpty()) return b;
      if (b.isEmpty()) return a;
      ArrayList<Node> all = new ArrayList<>(a);
      all.addAll(b);
      return env.sortUnique(all);
    }
    @Override public String toString() { return l + " | " + r; }
  }

  static Nodes predicates(List<Node> in, Expr[] preds, Env env) {
    Nodes cur = in instanceof Nodes ? (Nodes) in : copy(in);
    for (Expr p : preds) {
      int size = cur.size();
      Nodes out = new Nodes();
      if (p instanceof Lit && ((Lit) p).v instanceof Double) {
        double d = (Double) ((Lit) p).v;
        if (d == Math.rint(d) && d >= 1 && d <= size) out.add(cur.get((int) d - 1));
      } else {
        for (int i = 0; i < size; i++) {
          Node x = cur.get(i);
          Object v = p.eval(x, i + 1, size, env);
          if (v instanceof Double ? ((Double) v) == i + 1 : bool(v)) out.add(x);
        }
      }
      cur = out;
    }
    return cur;
  }

  static Nodes copy(List<Node> l) { Nodes s = new Nodes(l.size()); s.addAll(l); return s; }

  static final class Filter extends Expr {
    final Expr e;
    final Expr[] preds;
    Filter(Expr e, Expr[] preds) { this.e = e; this.preds = preds; }
    @Override Object eval(Node n, int pos, int size, Env env) {
      return predicates(nodes(e.eval(n, pos, size, env), "predicate"), preds, env);
    }
    @Override public String toString() {
      StringBuilder sb = new StringBuilder("(").append(e).append(')');
      for (Expr p : preds) sb.append('[').append(p).append(']');
      return sb.toString();
    }
  }

  static final class Path extends Expr {
    final Expr start;
    final boolean absolute;
    final Step[] steps;
    Path(Expr start, boolean absolute, Step[] steps) { this.start = start; this.absolute = absolute; this.steps = steps; }
    @Override Object eval(Node n, int pos, int size, Env env) {
      Nodes cur;
      if (start != null) cur = nodes(start.eval(n, pos, size, env), "/");
      else { cur = new Nodes(); cur.add(absolute ? root(n) : n); }
      for (Step s : steps) {
        if (cur.isEmpty()) break;
        cur = s.apply(cur, env);
      }
      return cur;
    }
    @Override public String toString() {
      StringBuilder sb = new StringBuilder();
      if (start != null) sb.append(start);
      for (int i = 0; i < steps.length; i++) {
        if (i > 0 || start != null || absolute) sb.append('/');
        sb.append(steps[i]);
      }
      if (steps.length == 0 && absolute) sb.append('/');
      return sb.toString();
    }
  }

  static final int CHILD = 0, DESC = 1, PARENT = 2, ANC = 3, FSIB = 4, PSIB = 5, FOLL = 6, PREC = 7, ATTR = 8, NS = 9, SELF = 10, DESC_SELF = 11, ANC_SELF = 12;
  static final String[] AXES = {"child", "descendant", "parent", "ancestor", "following-sibling", "preceding-sibling", "following",
      "preceding", "attribute", "namespace", "self", "descendant-or-self", "ancestor-or-self"};
  static final int T_NAME = 0, T_NODE = 1, T_TEXT = 2, T_COMMENT = 3, T_PI = 4;

  static final class Step {
    final int axis, test;
    final String uri, local, prefix;   // T_NAME: uri null = no namespace; local "*" = any; prefix null and local "*" = any name
    final boolean anyNs;
    final Expr[] preds;
    Step(int axis, int test, String prefix, String uri, String local, boolean anyNs, Expr[] preds) {
      this.axis = axis; this.test = test; this.prefix = prefix; this.uri = uri; this.local = local; this.anyNs = anyNs; this.preds = preds;
    }
    boolean reverse() { return axis == ANC || axis == ANC_SELF || axis == PREC || axis == PSIB; }

    Nodes apply(Nodes in, Env env) {
      if (in.size() == 1) return one(in.get(0), env);
      ArrayList<Node> all = new ArrayList<>();
      for (Node c : in) all.addAll(one(c, env));
      return env.sortUnique(all);
    }

    Nodes one(Node c, Env env) {
      Nodes cand = new Nodes();
      axis(c, cand, env);
      Nodes r = preds.length == 0 ? cand : predicates(cand, preds, env);
      if (reverse()) Collections.reverse(r);
      return r;
    }

    void add(Node n, Nodes out) { if (matches(n)) out.add(n); }

    void axis(Node c, Nodes out, Env env) {
      switch (axis) {
        case SELF: add(c, out); break;
        case CHILD: for (Node k : kids(c)) add(k, out); break;
        case DESC_SELF: add(c, out); // fall through
        case DESC: {
          ArrayList<Node> d = new ArrayList<>();
          descendants(c, d);
          for (Node k : d) add(k, out);
          break;
        }
        case PARENT: { Node p = parent(c); if (p != null) add(p, out); break; }
        case ANC_SELF: add(c, out); // fall through
        case ANC: for (Node p = parent(c); p != null; p = parent(p)) add(p, out); break;
        case ATTR: {
          if (c.getNodeType() != Node.ELEMENT_NODE) break;
          NamedNodeMap a = c.getAttributes();
          for (int i = 0; i < a.getLength(); i++) if (!isNsDecl(a.item(i))) add(a.item(i), out);
          break;
        }
        case NS: {
          if (c.getNodeType() != Node.ELEMENT_NODE) break;
          HashMap<String, Node> seen = new HashMap<>();
          for (Node e = c; e != null && e.getNodeType() == Node.ELEMENT_NODE; e = parent(e)) {
            NamedNodeMap a = e.getAttributes();
            for (int i = 0; i < a.getLength(); i++) {
              Node x = a.item(i);
              if (isNsDecl(x) && !seen.containsKey(prefixOfDecl(x))) seen.put(prefixOfDecl(x), x);
            }
          }
          for (Node x : seen.values()) if (!x.getNodeValue().isEmpty()) add(x, out);
          if (!seen.containsKey("xml") && c.getOwnerDocument() != null) add(env.xmlNs(c.getOwnerDocument()), out);
          break;
        }
        case FSIB: case PSIB: {
          ArrayList<Node> s = siblingsOf(c);
          if (s == null) break;
          int i = indexIn(s, c);
          if (i < 0) break;
          if (axis == FSIB) for (int k = i + 1; k < s.size(); k++) add(s.get(k), out);
          else for (int k = i - 1; k >= 0; k--) add(s.get(k), out);
          break;
        }
        case FOLL: {
          Node x = c;
          if (c.getNodeType() == Node.ATTRIBUTE_NODE) {
            x = parent(c);
            if (x == null) break;
            ArrayList<Node> d = new ArrayList<>();
            descendants(x, d);
            for (Node k : d) add(k, out);
          }
          for (; x != null; x = parent(x)) {
            ArrayList<Node> s = siblingsOf(x);
            if (s == null) continue;
            int i = indexIn(s, x);
            for (int k = i + 1; k > 0 && k < s.size(); k++) {
              Node y = s.get(k);
              add(y, out);
              ArrayList<Node> d = new ArrayList<>();
              descendants(y, d);
              for (Node z : d) add(z, out);
            }
          }
          break;
        }
        case PREC: {
          Node x = c.getNodeType() == Node.ATTRIBUTE_NODE ? parent(c) : c;
          for (; x != null; x = parent(x)) {
            ArrayList<Node> s = siblingsOf(x);
            if (s == null) continue;
            int i = indexIn(s, x);
            for (int k = i - 1; k >= 0; k--) {
              Node y = s.get(k);
              ArrayList<Node> d = new ArrayList<>();
              descendants(y, d);
              for (int j = d.size() - 1; j >= 0; j--) add(d.get(j), out);
              add(y, out);
            }
          }
          break;
        }
        default: break;
      }
    }

    boolean matches(Node n) {
      short t = n.getNodeType();
      switch (test) {
        case T_NODE: return true;
        case T_TEXT: return t == Node.TEXT_NODE || t == Node.CDATA_SECTION_NODE;
        case T_COMMENT: return t == Node.COMMENT_NODE;
        case T_PI: return t == Node.PROCESSING_INSTRUCTION_NODE && (local == null || local.equals(((ProcessingInstruction) n).getTarget()));
        default: break;
      }
      if (axis == NS) {
        if (!isNsDecl(n)) return false;
        return anyNs || (uri == null && (local.equals("*") || local.equals(prefixOfDecl(n))));
      }
      if (axis == ATTR) { if (t != Node.ATTRIBUTE_NODE || isNsDecl(n)) return false; }
      else if (t != Node.ELEMENT_NODE) return false;
      if (anyNs) return true;
      if (!local.equals("*") && !local.equals(testName(n))) return false;
      String u = nsOf(n);
      return uri == null ? u == null : uri.equals(u);
    }

    @Override public String toString() {
      StringBuilder sb = new StringBuilder(AXES[axis]).append("::");
      switch (test) {
        case T_NODE: sb.append("node()"); break;
        case T_TEXT: sb.append("text()"); break;
        case T_COMMENT: sb.append("comment()"); break;
        case T_PI: sb.append("processing-instruction(").append(local == null ? "" : "'" + local + "'").append(')'); break;
        default: sb.append(anyNs ? "*" : prefix != null ? prefix + ":" + local : local); break;
      }
      for (Expr p : preds) sb.append('[').append(p).append(']');
      return sb.toString();
    }
  }

  // ---------------------------------------------------------------- functions

  static final String[] FUNCS = {"last", "position", "count", "id", "local-name", "namespace-uri", "name", "string", "concat",
      "starts-with", "contains", "substring-before", "substring-after", "substring", "string-length", "normalize-space",
      "translate", "boolean", "not", "true", "false", "lang", "number", "sum", "floor", "ceiling", "round"};
  static final int[] MIN_ARGS = {0, 0, 1, 1, 0, 0, 0, 0, 2, 2, 2, 2, 2, 2, 0, 0, 3, 1, 1, 0, 0, 1, 0, 1, 1, 1, 1};
  static final int[] MAX_ARGS = {0, 0, 1, 1, 1, 1, 1, 1, Integer.MAX_VALUE, 2, 2, 2, 2, 3, 1, 1, 3, 1, 1, 0, 0, 1, 1, 1, 1, 1, 1};

  static final class Fn extends Expr {
    final int f;
    final Expr[] a;
    Fn(int f, Expr[] a) { this.f = f; this.a = a; }
    Object arg(int i, Node n, int pos, int size, Env env) { return a[i].eval(n, pos, size, env); }
    String sarg(int i, Node n, int pos, int size, Env env) { return i < a.length ? str(arg(i, n, pos, size, env)) : strValue(n); }
    Node narg(Node n, int pos, int size, Env env) {
      if (a.length == 0) return n;
      Nodes s = nodes(arg(0, n, pos, size, env), FUNCS[f]);
      return s.isEmpty() ? null : s.get(0);
    }
    @Override Object eval(Node n, int pos, int size, Env env) {
      switch (f) {
        case 0: return (double) size;
        case 1: return (double) pos;
        case 2: return (double) nodes(arg(0, n, pos, size, env), "count").size();
        case 3: {
          Object v = arg(0, n, pos, size, env);
          ArrayList<String> ids = new ArrayList<>();
          if (v instanceof Nodes) for (Node x : (Nodes) v) tokens(strValue(x), ids);
          else tokens(str(v), ids);
          Document d = n.getNodeType() == Node.DOCUMENT_NODE ? (Document) n : n.getOwnerDocument();
          ArrayList<Node> out = new ArrayList<>();
          if (d != null) for (String id : ids) { Element e = d.getElementById(id); if (e != null) out.add(e); }
          return env.sortUnique(out);
        }
        case 4: { Node x = narg(n, pos, size, env); return x == null ? "" : localName(x); }
        case 5: { Node x = narg(n, pos, size, env); return x == null ? "" : nsUri(x); }
        case 6: { Node x = narg(n, pos, size, env); return x == null ? "" : qName(x); }
        case 7: return a.length == 0 ? strValue(n) : str(arg(0, n, pos, size, env));
        case 8: {
          StringBuilder sb = new StringBuilder();
          for (int i = 0; i < a.length; i++) sb.append(str(arg(i, n, pos, size, env)));
          return sb.toString();
        }
        case 9: return sarg(0, n, pos, size, env).startsWith(sarg(1, n, pos, size, env));
        case 10: return sarg(0, n, pos, size, env).contains(sarg(1, n, pos, size, env));
        case 11: { String s = sarg(0, n, pos, size, env), t = sarg(1, n, pos, size, env); int i = s.indexOf(t); return i < 0 ? "" : s.substring(0, i); }
        case 12: { String s = sarg(0, n, pos, size, env), t = sarg(1, n, pos, size, env); int i = s.indexOf(t); return i < 0 ? "" : s.substring(i + t.length()); }
        case 13: {
          String s = sarg(0, n, pos, size, env);
          double start = round(num(arg(1, n, pos, size, env)));
          double len = a.length > 2 ? round(num(arg(2, n, pos, size, env))) : Double.POSITIVE_INFINITY;
          double end = start + len;
          StringBuilder sb = new StringBuilder();
          for (int i = 0; i < s.length(); i++) if (i + 1 >= start && i + 1 < end) sb.append(s.charAt(i));
          return sb.toString();
        }
        case 14: return (double) sarg(0, n, pos, size, env).length();
        case 15: {
          String s = sarg(0, n, pos, size, env);
          StringBuilder sb = new StringBuilder();
          boolean space = false;
          for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (ws(c)) space = sb.length() > 0;
            else { if (space) sb.append(' '); space = false; sb.append(c); }
          }
          return sb.toString();
        }
        case 16: {
          String s = sarg(0, n, pos, size, env), from = sarg(1, n, pos, size, env), to = sarg(2, n, pos, size, env);
          StringBuilder sb = new StringBuilder();
          for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            int k = from.indexOf(c);
            if (k < 0) sb.append(c);
            else if (k < to.length()) sb.append(to.charAt(k));
          }
          return sb.toString();
        }
        case 17: return bool(arg(0, n, pos, size, env));
        case 18: return !bool(arg(0, n, pos, size, env));
        case 19: return Boolean.TRUE;
        case 20: return Boolean.FALSE;
        case 21: {
          String want = str(arg(0, n, pos, size, env));
          for (Node x = n; x != null; x = parent(x)) {
            if (x.getNodeType() != Node.ELEMENT_NODE) continue;
            Element e = (Element) x;
            Attr at = e.getAttributeNodeNS(XML_NS, "lang");   // as Xalan: a DOM level 1 xml:lang has no namespace and is not seen
            if (at == null) continue;
            String l = at.getValue();
            return l.equalsIgnoreCase(want) || (l.length() > want.length() && l.charAt(want.length()) == '-' && l.substring(0, want.length()).equalsIgnoreCase(want));
          }
          return Boolean.FALSE;
        }
        case 22: return a.length == 0 ? num(strValue(n)) : num(arg(0, n, pos, size, env));
        case 23: {
          double s = 0;
          for (Node x : nodes(arg(0, n, pos, size, env), "sum")) s += num(strValue(x));
          return s;
        }
        case 24: return Math.floor(num(arg(0, n, pos, size, env)));
        case 25: return Math.ceil(num(arg(0, n, pos, size, env)));
        default: return round(num(arg(0, n, pos, size, env)));
      }
    }
    @Override public String toString() {
      StringBuilder sb = new StringBuilder(FUNCS[f]).append('(');
      for (int i = 0; i < a.length; i++) sb.append(i > 0 ? ", " : "").append(a[i]);
      return sb.append(')').toString();
    }
  }

  static void tokens(String s, List<String> out) {
    int i = 0;
    while (i < s.length()) {
      while (i < s.length() && ws(s.charAt(i))) i++;
      int j = i;
      while (j < s.length() && !ws(s.charAt(j))) j++;
      if (j > i) out.add(s.substring(i, j));
      i = j;
    }
  }

  static double round(double d) {
    if (Double.isNaN(d) || Double.isInfinite(d) || d == 0) return d;
    if (d < 0 && d >= -0.5) return -0.0;
    return Math.floor(d + 0.5);
  }

  static final class ExtFn extends Expr {
    final QName q;
    final Expr[] a;
    ExtFn(QName q, Expr[] a) { this.q = q; this.a = a; }
    @Override Object eval(Node n, int pos, int size, Env env) {
      if (env.secure) throw new Fail("Extension function " + q + " cannot be called: FEATURE_SECURE_PROCESSING is set");
      XPathFunction f = env.funcs == null ? null : env.funcs.resolveFunction(q, a.length);
      if (f == null) throw new Fail("Could not find function: " + q);
      ArrayList<Object> args = new ArrayList<>();
      for (Expr e : a) {
        Object v = e.eval(n, pos, size, env);
        args.add(v instanceof Nodes ? new NL((Nodes) v) : v);
      }
      Object r;
      try {
        r = f.evaluate(args);
      } catch (XPathFunctionException e) {
        throw new Fail(e);
      }
      return fromJava(r, env, "function " + q);
    }
    @Override public String toString() {
      StringBuilder sb = new StringBuilder(q.toString()).append('(');
      for (int i = 0; i < a.length; i++) sb.append(i > 0 ? ", " : "").append(a[i]);
      return sb.append(')').toString();
    }
  }

  // ---------------------------------------------------------------- parsing

  static final int K_EOF = 0, K_OP = 1, K_NAME = 2, K_NODETYPE = 3, K_FUNC = 4, K_AXIS = 5, K_LIT = 6, K_NUM = 7, K_VAR = 8, K_PUNCT = 9;

  static final class Tok {
    final int kind;
    final String s, prefix;
    Tok(int kind, String s, String prefix) { this.kind = kind; this.s = s; this.prefix = prefix; }
  }

  static final class Parser {
    final String src;
    final NamespaceContext nsc;
    final ArrayList<Tok> toks = new ArrayList<>();
    int p;
    Parser(String src, NamespaceContext nsc) { this.src = src; this.nsc = nsc; lex(); }

    Fail err(String m) { return new Fail(m + " in XPath expression \"" + src + "\""); }

    static boolean nameStart(char c) { return c == '_' || Character.isLetter(c); }
    static boolean nameChar(char c) { return nameStart(c) || Character.isDigit(c) || c == '.' || c == '-' || c == '·' || Character.getType(c) == Character.NON_SPACING_MARK || Character.getType(c) == Character.COMBINING_SPACING_MARK || Character.getType(c) == Character.MODIFIER_LETTER; }

    int name(int i) {
      while (i < src.length() && nameChar(src.charAt(i))) i++;
      return i;
    }

    int skip(int i) {
      while (i < src.length() && ws(src.charAt(i))) i++;
      return i;
    }

    boolean opContext() {
      if (toks.isEmpty()) return false;
      Tok t = toks.get(toks.size() - 1);
      if (t.kind == K_NAME || t.kind == K_NUM || t.kind == K_LIT || t.kind == K_VAR) return true;
      return t.kind == K_PUNCT && (t.s.equals(")") || t.s.equals("]") || t.s.equals(".") || t.s.equals(".."));
    }

    void lex() {
      int i = 0, n = src.length();
      while (true) {
        i = skip(i);
        if (i >= n) { toks.add(new Tok(K_EOF, "", null)); return; }
        char c = src.charAt(i);
        char d = i + 1 < n ? src.charAt(i + 1) : 0;
        switch (c) {
          case '(': case ')': case '[': case ']': case ',': case '@':
            toks.add(new Tok(K_PUNCT, String.valueOf(c), null)); i++; continue;
          case '.':
            if (d >= '0' && d <= '9') break;
            if (d == '.') { toks.add(new Tok(K_PUNCT, "..", null)); i += 2; } else { toks.add(new Tok(K_PUNCT, ".", null)); i++; }
            continue;
          case '/':
            if (d == '/') { toks.add(new Tok(K_OP, "//", null)); i += 2; } else { toks.add(new Tok(K_OP, "/", null)); i++; }
            continue;
          case '|': case '+': case '-': case '=':
            toks.add(new Tok(K_OP, String.valueOf(c), null)); i++; continue;
          case '!':
            if (d != '=') throw err("Unexpected '!'");
            toks.add(new Tok(K_OP, "!=", null)); i += 2; continue;
          case '<': case '>':
            if (d == '=') { toks.add(new Tok(K_OP, c + "=", null)); i += 2; } else { toks.add(new Tok(K_OP, String.valueOf(c), null)); i++; }
            continue;
          case '*':
            if (opContext()) toks.add(new Tok(K_OP, "*", null)); else toks.add(new Tok(K_NAME, "*", null));
            i++;
            continue;
          case '"': case '\'': {
            int e = src.indexOf(c, i + 1);
            if (e < 0) throw err("Unterminated string literal");
            toks.add(new Tok(K_LIT, src.substring(i + 1, e), null));
            i = e + 1;
            continue;
          }
          case '$': {
            int a = i + 1, b = name(a);
            if (b == a || !nameStart(src.charAt(a))) throw err("Expected a variable name after '$'");
            String prefix = null, local = src.substring(a, b);
            if (b + 1 < n && src.charAt(b) == ':' && nameStart(src.charAt(b + 1))) {
              int e = name(b + 1);
              prefix = local; local = src.substring(b + 1, e); b = e;
            }
            toks.add(new Tok(K_VAR, local, prefix));
            i = b;
            continue;
          }
          default: break;
        }
        if ((c >= '0' && c <= '9') || c == '.') {
          int j = i;
          while (j < n && src.charAt(j) >= '0' && src.charAt(j) <= '9') j++;
          if (j < n && src.charAt(j) == '.') { j++; while (j < n && src.charAt(j) >= '0' && src.charAt(j) <= '9') j++; }
          toks.add(new Tok(K_NUM, src.substring(i, j), null));
          i = j;
          continue;
        }
        if (c == ':' && d == ':') { throw err("Unexpected '::'"); }
        if (!nameStart(c)) throw err("Unexpected character '" + c + "'");
        int e = name(i);
        String nm = src.substring(i, e);
        if (opContext()) {
          if (!nm.equals("and") && !nm.equals("or") && !nm.equals("mod") && !nm.equals("div")) throw err("Expected an operator, found '" + nm + "'");
          toks.add(new Tok(K_OP, nm, null));
          i = e;
          continue;
        }
        int f = skip(e);
        if (f + 1 < n && src.charAt(f) == ':' && src.charAt(f + 1) == ':') {
          toks.add(new Tok(K_AXIS, nm, null));
          i = f + 2;
          continue;
        }
        String prefix = null, local = nm;
        if (e + 1 < n && src.charAt(e) == ':' && src.charAt(e + 1) != ':') {
          if (src.charAt(e + 1) == '*') {
            toks.add(new Tok(K_NAME, "*", nm));
            i = e + 2;
            continue;
          }
          if (!nameStart(src.charAt(e + 1))) throw err("Expected a local name after '" + nm + ":'");
          int g = name(e + 1);
          prefix = nm; local = src.substring(e + 1, g); e = g;
        }
        f = skip(e);
        if (f < n && src.charAt(f) == '(') {
          if (prefix == null && (local.equals("node") || local.equals("text") || local.equals("comment") || local.equals("processing-instruction")))
            toks.add(new Tok(K_NODETYPE, local, null));
          else toks.add(new Tok(K_FUNC, local, prefix));
        } else {
          toks.add(new Tok(K_NAME, local, prefix));
        }
        i = e;
      }
    }

    Tok peek() { return toks.get(p); }
    boolean op(String s) { Tok t = peek(); return t.kind == K_OP && t.s.equals(s); }
    boolean punct(String s) { Tok t = peek(); return t.kind == K_PUNCT && t.s.equals(s); }
    void expect(String s) {
      if (!punct(s)) throw err("Expected '" + s + "'" + (peek().kind == K_EOF ? " at the end" : ", found '" + peek().s + "'"));
      p++;
    }

    Expr parse() {
      Expr e = or();
      if (peek().kind != K_EOF) throw err("Unexpected '" + peek().s + "'");
      return e;
    }

    Expr or() { Expr l = and(); while (op("or")) { p++; l = new Bin(OR, l, and()); } return l; }
    Expr and() { Expr l = eq(); while (op("and")) { p++; l = new Bin(AND, l, eq()); } return l; }
    Expr eq() {
      Expr l = rel();
      while (op("=") || op("!=")) { int o = op("=") ? EQ : NE; p++; l = new Bin(o, l, rel()); }
      return l;
    }
    Expr rel() {
      Expr l = add();
      while (op("<") || op("<=") || op(">") || op(">=")) {
        int o = op("<") ? LT : op("<=") ? LE : op(">") ? GT : GE;
        p++;
        l = new Bin(o, l, add());
      }
      return l;
    }
    Expr add() {
      Expr l = mul();
      while (op("+") || op("-")) { int o = op("+") ? ADD : SUB; p++; l = new Bin(o, l, mul()); }
      return l;
    }
    Expr mul() {
      Expr l = unary();
      while (op("*") || op("div") || op("mod")) { int o = op("*") ? MUL : op("div") ? DIV : MOD; p++; l = new Bin(o, l, unary()); }
      return l;
    }
    Expr unary() {
      if (op("-")) { p++; return new Neg(unary()); }
      Expr l = path();
      while (op("|")) { p++; l = new Union(l, path()); }
      return l;
    }

    boolean stepStart() {
      Tok t = peek();
      return t.kind == K_NAME || t.kind == K_AXIS || t.kind == K_NODETYPE || (t.kind == K_PUNCT && (t.s.equals("@") || t.s.equals(".") || t.s.equals("..")));
    }

    Expr path() {
      if (op("/") || op("//")) {
        ArrayList<Step> steps = new ArrayList<>();
        if (op("/")) {
          p++;
          if (stepStart()) relative(steps);
        } else {
          p++;
          steps.add(descSelf());
          relative(steps);
        }
        return new Path(null, true, optimize(steps));
      }
      if (stepStart()) {
        ArrayList<Step> steps = new ArrayList<>();
        relative(steps);
        return new Path(null, false, optimize(steps));
      }
      Expr e = primary();
      ArrayList<Expr> preds = predicates();
      if (!preds.isEmpty()) e = new Filter(e, preds.toArray(new Expr[0]));
      if (op("/") || op("//")) {
        ArrayList<Step> steps = new ArrayList<>();
        if (op("//")) steps.add(descSelf());
        p++;
        relative(steps);
        return new Path(e, false, optimize(steps));
      }
      return e;
    }

    static Step descSelf() { return new Step(DESC_SELF, T_NODE, null, null, null, false, new Expr[0]); }

    /** descendant-or-self::node()/child::x with no predicate on x is descendant::x */
    static Step[] optimize(ArrayList<Step> steps) {
      ArrayList<Step> out = new ArrayList<>();
      for (int i = 0; i < steps.size(); i++) {
        Step s = steps.get(i);
        if (s.axis == DESC_SELF && s.test == T_NODE && s.preds.length == 0 && i + 1 < steps.size()) {
          Step t = steps.get(i + 1);
          if (t.axis == CHILD && t.preds.length == 0) {
            out.add(new Step(DESC, t.test, t.prefix, t.uri, t.local, t.anyNs, t.preds));
            i++;
            continue;
          }
        }
        out.add(s);
      }
      return out.toArray(new Step[0]);
    }

    void relative(ArrayList<Step> steps) {
      steps.add(step());
      while (op("/") || op("//")) {
        if (op("//")) steps.add(descSelf());
        p++;
        steps.add(step());
      }
    }

    Step step() {
      if (punct(".")) { p++; return new Step(SELF, T_NODE, null, null, null, false, new Expr[0]); }
      if (punct("..")) { p++; return new Step(PARENT, T_NODE, null, null, null, false, new Expr[0]); }
      int axis = CHILD;
      if (punct("@")) { axis = ATTR; p++; }
      else if (peek().kind == K_AXIS) {
        String a = peek().s;
        axis = -1;
        for (int i = 0; i < AXES.length; i++) if (AXES[i].equals(a)) axis = i;
        if (axis < 0) throw err("Unknown axis '" + a + "'");
        p++;
      }
      Tok t = peek();
      Step s;
      if (t.kind == K_NAME) {
        p++;
        if (t.prefix == null && t.s.equals("*")) s = new Step(axis, T_NAME, null, null, "*", true, null);
        else s = new Step(axis, T_NAME, t.prefix, t.prefix == null ? null : uri(t.prefix), t.s, false, null);
      } else if (t.kind == K_NODETYPE) {
        p++;
        expect("(");
        String target = null;
        if (t.s.equals("processing-instruction") && peek().kind == K_LIT) { target = peek().s; p++; }
        expect(")");
        int test = t.s.equals("node") ? T_NODE : t.s.equals("text") ? T_TEXT : t.s.equals("comment") ? T_COMMENT : T_PI;
        s = new Step(axis, test, null, null, target, false, null);
      } else {
        throw err("Expected a node test" + (t.kind == K_EOF ? " at the end" : ", found '" + t.s + "'"));
      }
      ArrayList<Expr> preds = predicates();
      return new Step(s.axis, s.test, s.prefix, s.uri, s.local, s.anyNs, preds.toArray(new Expr[0]));
    }

    ArrayList<Expr> predicates() {
      ArrayList<Expr> l = new ArrayList<>();
      while (punct("[")) { p++; l.add(or()); expect("]"); }
      return l;
    }

    String uri(String prefix) {
      String u = nsc == null ? null : nsc.getNamespaceURI(prefix);
      if ((u == null || u.isEmpty()) && prefix.equals("xml")) u = XML_NS;
      if (u == null || u.isEmpty()) throw err("Prefix must resolve to a namespace: " + prefix);
      return u;
    }

    QName qname(Tok t) {
      return t.prefix == null ? new QName(t.s) : new QName(uri(t.prefix), t.s, t.prefix);
    }

    Expr primary() {
      Tok t = peek();
      switch (t.kind) {
        case K_VAR: p++; return new Var(qname(t));
        case K_LIT: p++; return new Lit(t.s);
        case K_NUM: p++; return new Lit(Double.parseDouble(t.s));
        case K_PUNCT:
          if (t.s.equals("(")) { p++; Expr e = or(); expect(")"); return e; }
          break;
        case K_FUNC: {
          p++;
          expect("(");
          ArrayList<Expr> args = new ArrayList<>();
          if (!punct(")")) {
            args.add(or());
            while (punct(",")) { p++; args.add(or()); }
          }
          expect(")");
          Expr[] a = args.toArray(new Expr[0]);
          if (t.prefix != null) return new ExtFn(qname(t), a);
          for (int i = 0; i < FUNCS.length; i++) {
            if (!FUNCS[i].equals(t.s)) continue;
            if (a.length < MIN_ARGS[i] || a.length > MAX_ARGS[i]) throw err("Wrong number of arguments to " + t.s + "()");
            return new Fn(i, a);
          }
          throw err("Could not find function: " + t.s);
        }
        default: break;
      }
      throw err(t.kind == K_EOF ? "Unexpected end of expression" : "Unexpected '" + t.s + "'");
    }
  }
}
