package a2w;

import android.app.appsearch.EmbeddingVector;
import android.app.appsearch.SearchSpec;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * (not API) AppSearch's query language, as Icing parses it: terms (a text is split into words, which must all
 * match; a trailing * matches a prefix), quoted strings (one term), implicit AND, AND, OR, NOT and -, parentheses,
 * property restricts (path:term), numeric comparisons (path < 5, with NUMERIC_SEARCH), and the list filter
 * functions search(), createList(), propertyDefined(), hasProperty() and semanticSearch(). Also the advanced
 * ranking expressions. Evaluated on a document's index; the hits are its matched terms (for snippets and relevance).
 */
final class AppSearchQuery {
  static final class QueryException extends Exception {
    QueryException(String m) { super(m); }
  }

  // ---------------------------------------------------------------- the syntax tree
  abstract static class Node {}
  static final class All extends Node {}
  static final class And extends Node { final List<Node> c; And(List<Node> c) { this.c = c; } }
  static final class Or extends Node { final List<Node> c; Or(List<Node> c) { this.c = c; } }
  static final class Not extends Node { final Node c; Not(Node c) { this.c = c; } }
  static final class Term extends Node {
    final String term; final boolean prefix;
    Term(String term, boolean prefix) { this.term = term; this.prefix = prefix; }
  }
  static final class Restrict extends Node { final String path; final Node c; Restrict(String path, Node c) { this.path = path; this.c = c; } }
  static final class Compare extends Node {
    final String path, op; final long value;
    Compare(String path, String op, long value) { this.path = path; this.op = op; this.value = value; }
  }
  static final class Defined extends Node { final String path; final boolean has; Defined(String path, boolean has) { this.path = path; this.has = has; } }
  static final class Semantic extends Node {
    final int vector; final double low, high; final int metric;
    Semantic(int vector, double low, double high, int metric) { this.vector = vector; this.low = low; this.high = high; this.metric = metric; }
  }

  /** what the spec enables */
  static final class Features {
    boolean numeric, verbatim, listFilter, hasProperty, embedding;
    int termMatch = SearchSpec.TERM_MATCH_PREFIX, defaultMetric = SearchSpec.EMBEDDING_SEARCH_METRIC_TYPE_COSINE;
    List<EmbeddingVector> embeddings = Collections.emptyList();
    static Features of(SearchSpec spec) {
      Features f = new Features();
      f.numeric = spec.isNumericSearchEnabled();
      f.verbatim = spec.isVerbatimSearchEnabled();
      f.listFilter = spec.isListFilterQueryLanguageEnabled();
      f.hasProperty = spec.isListFilterHasPropertyFunctionEnabled();
      f.embedding = spec.isEmbeddingSearchEnabled();
      f.termMatch = spec.getTermMatch();
      f.embeddings = spec.getSearchEmbeddings();
      f.defaultMetric = spec.getDefaultEmbeddingSearchMetricType();
      return f;
    }
  }

  // ---------------------------------------------------------------- the lexer
  private static final int TEXT = 1, STRING = 2, LPAREN = 3, RPAREN = 4, COMMA = 5, COMP = 6, MINUS = 7, EOF = 8;
  private static final class Tok {
    final int type; final String text; final boolean wsBefore;
    Tok(int type, String text, boolean wsBefore) { this.type = type; this.text = text; this.wsBefore = wsBefore; }
  }
  private static List<Tok> lex(String q) throws QueryException {
    ArrayList<Tok> out = new ArrayList<>();
    int i = 0, n = q.length();
    boolean ws = true;
    while (i < n) {
      char c = q.charAt(i);
      if (Character.isWhitespace(c)) { ws = true; i++; continue; }
      if (c == '"') {
        StringBuilder sb = new StringBuilder();
        int j = i + 1;
        boolean closed = false;
        while (j < n) {
          char d = q.charAt(j);
          if (d == '\\' && j + 1 < n) { sb.append(q.charAt(j + 1)); j += 2; continue; }
          if (d == '"') { closed = true; break; }
          sb.append(d); j++;
        }
        if (!closed) throw new QueryException("Unterminated string in query: " + q);
        out.add(new Tok(STRING, sb.toString(), ws));
        i = j + 1;
      } else if (c == '(') { out.add(new Tok(LPAREN, "(", ws)); i++; }
      else if (c == ')') { out.add(new Tok(RPAREN, ")", ws)); i++; }
      else if (c == ',') { out.add(new Tok(COMMA, ",", ws)); i++; }
      else if (c == ':') { out.add(new Tok(COMP, ":", ws)); i++; }
      else if (c == '<' || c == '>' || c == '=' || c == '!' && i + 1 < n && q.charAt(i + 1) == '=') {
        String op = i + 1 < n && q.charAt(i + 1) == '=' ? q.substring(i, i + 2) : String.valueOf(c);
        out.add(new Tok(COMP, op.equals("=") ? "==" : op, ws));
        i += op.length();
      } else if (c == '-' && (ws || !out.isEmpty() && out.get(out.size() - 1).type == LPAREN) && i + 1 < n && !Character.isWhitespace(q.charAt(i + 1))
          && !(out.size() > 0 && out.get(out.size() - 1).type == COMP && !ws)) {
        out.add(new Tok(MINUS, "-", ws)); i++;
      } else {
        int j = i;
        while (j < n) {
          char d = q.charAt(j);
          if (Character.isWhitespace(d) || d == '(' || d == ')' || d == '"' || d == ',' || d == ':' || d == '<' || d == '>' || d == '='
              || d == '!' && j + 1 < n && q.charAt(j + 1) == '=') break;
          j++;
        }
        out.add(new Tok(TEXT, q.substring(i, j), ws));
        i = j;
      }
      ws = false;
    }
    out.add(new Tok(EOF, "", ws));
    return out;
  }

  // ---------------------------------------------------------------- the parser
  private final List<Tok> toks;
  private final Features features;
  private int pos;
  private AppSearchQuery(List<Tok> toks, Features features) { this.toks = toks; this.features = features; }

  static Node parse(String query, Features features) throws QueryException {
    AppSearchQuery p = new AppSearchQuery(lex(query == null ? "" : query), features);
    if (p.peek().type == EOF) return new All();
    Node n = p.or();
    if (p.peek().type != EOF) throw new QueryException("Unexpected '" + p.peek().text + "' in query: " + query);
    return n;
  }
  private Tok peek() { return toks.get(pos); }
  private Tok next() { return toks.get(pos++); }
  private boolean word(String w) { Tok t = peek(); return t.type == TEXT && t.text.equals(w); }

  private Node or() throws QueryException {
    ArrayList<Node> c = new ArrayList<>();
    c.add(and());
    while (word("OR")) { next(); c.add(and()); }
    return c.size() == 1 ? c.get(0) : new Or(c);
  }
  private Node and() throws QueryException {
    ArrayList<Node> c = new ArrayList<>();
    c.add(negation());
    while (true) {
      Tok t = peek();
      if (t.type == EOF || t.type == RPAREN || t.type == COMMA || word("OR")) break;
      if (word("AND")) { next(); }
      c.add(negation());
    }
    return c.size() == 1 ? c.get(0) : new And(c);
  }
  private Node negation() throws QueryException {
    if (word("NOT")) { next(); return new Not(negation()); }
    if (peek().type == MINUS) { next(); return new Not(negation()); }
    return simple();
  }
  private Node simple() throws QueryException {
    Tok t = next();
    switch (t.type) {
      case LPAREN: {
        Node n = or();
        if (next().type != RPAREN) throw new QueryException("Missing ')' in query");
        return n;
      }
      case STRING:
        return stringTerm(t.text);
      case TEXT: {
        Tok after = peek();
        if (after.type == LPAREN && !after.wsBefore) return function(t.text);
        if (after.type == COMP && (!after.wsBefore || !after.text.equals(":"))) {
          next();
          if (after.text.equals(":")) return new Restrict(t.text, simple());
          if (!features.numeric) throw new QueryException("Attempted use of unenabled feature " + android.app.appsearch.FeatureConstants.NUMERIC_SEARCH);
          Tok v = next();
          if (v.type == MINUS) v = new Tok(TEXT, "-" + next().text, false);
          try {
            return new Compare(t.text, after.text, Long.parseLong(v.text));
          } catch (NumberFormatException e) {
            throw new QueryException("Expected an integer after " + t.text + " " + after.text);
          }
        }
        return textTerms(t.text);
      }
      default:
        throw new QueryException("Unexpected '" + t.text + "' in query");
    }
  }
  private Node stringTerm(String s) {
    String norm = AppSearchIndex.normalize(s);
    return new Term(norm, false);
  }
  /** a text's words (all must match); a trailing * makes the last a prefix */
  private Node textTerms(String text) {
    boolean prefix = text.endsWith("*");
    if (prefix) text = text.substring(0, text.length() - 1);
    List<int[]> ws = AppSearchIndex.words(text);
    ArrayList<Node> c = new ArrayList<>();
    for (int k = 0; k < ws.size(); k++) {
      int[] w = ws.get(k);
      c.add(new Term(AppSearchIndex.normalize(text.substring(w[0], w[1])), prefix && k == ws.size() - 1));
    }
    if (c.isEmpty()) return new All();
    return c.size() == 1 ? c.get(0) : new And(c);
  }
  /** createList's strings and getEmbeddingParameter's index, as function values */
  private static final class StringList { final List<String> items; StringList(List<String> items) { this.items = items; } }
  private static final class EmbeddingParam { final int index; EmbeddingParam(int index) { this.index = index; } }

  private Node function(String name) throws QueryException {
    Object o = call(name);
    if (!(o instanceof Node)) throw new QueryException("Function " + name + " doesn't return a query");
    return (Node) o;
  }

  private Object call(String name) throws QueryException {
    switch (name) {
      case "search": {
        need(features.listFilter, android.app.appsearch.FeatureConstants.LIST_FILTER_QUERY_LANGUAGE);
        List<Object> a = rawArgs();
        if (a.isEmpty() || a.size() > 2 || !(a.get(0) instanceof String)) throw new QueryException("search() takes a query string and an optional createList()");
        Node inner = parse((String) a.get(0), features);
        if (a.size() == 1) return inner;
        if (!(a.get(1) instanceof StringList)) throw new QueryException("search()'s second argument must be createList()");
        ArrayList<Node> c = new ArrayList<>();
        for (String path : ((StringList) a.get(1)).items) c.add(new Restrict(path, inner));
        return c.size() == 1 ? c.get(0) : new Or(c);
      }
      case "createList": {
        need(features.listFilter, android.app.appsearch.FeatureConstants.LIST_FILTER_QUERY_LANGUAGE);
        ArrayList<String> items = new ArrayList<>();
        for (Object o : rawArgs()) {
          if (!(o instanceof String)) throw new QueryException("createList() takes strings");
          items.add((String) o);
        }
        return new StringList(items);
      }
      case "propertyDefined": {
        need(features.listFilter, android.app.appsearch.FeatureConstants.LIST_FILTER_QUERY_LANGUAGE);
        List<Object> a = rawArgs();
        if (a.size() != 1 || !(a.get(0) instanceof String)) throw new QueryException("propertyDefined() takes a property path string");
        return new Defined((String) a.get(0), false);
      }
      case "hasProperty": {
        need(features.hasProperty, android.app.appsearch.FeatureConstants.LIST_FILTER_HAS_PROPERTY_FUNCTION);
        List<Object> a = rawArgs();
        if (a.size() != 1 || !(a.get(0) instanceof String)) throw new QueryException("hasProperty() takes a property path string");
        return new Defined((String) a.get(0), true);
      }
      case "getEmbeddingParameter": {
        need(features.embedding, android.app.appsearch.FeatureConstants.EMBEDDING_SEARCH);
        List<Object> a = rawArgs();
        int i = a.size() == 1 ? parseInt(a.get(0)) : -1;
        if (i < 0 || i >= features.embeddings.size()) throw new QueryException("getEmbeddingParameter() index out of range");
        return new EmbeddingParam(i);
      }
      case "semanticSearch": {
        need(features.embedding, android.app.appsearch.FeatureConstants.EMBEDDING_SEARCH);
        List<Object> a = rawArgs();
        if (a.isEmpty() || !(a.get(0) instanceof EmbeddingParam)) throw new QueryException("semanticSearch() takes getEmbeddingParameter() first");
        double low = a.size() > 1 ? parseDouble(a.get(1)) : Double.NEGATIVE_INFINITY;
        double high = a.size() > 2 ? parseDouble(a.get(2)) : Double.POSITIVE_INFINITY;
        int metric = features.defaultMetric;
        if (a.size() > 3) {
          String m = String.valueOf(a.get(3)).toUpperCase(Locale.ROOT);
          metric = m.equals("COSINE") ? SearchSpec.EMBEDDING_SEARCH_METRIC_TYPE_COSINE : m.equals("DOT_PRODUCT") ? SearchSpec.EMBEDDING_SEARCH_METRIC_TYPE_DOT_PRODUCT
              : m.equals("EUCLIDEAN") ? SearchSpec.EMBEDDING_SEARCH_METRIC_TYPE_EUCLIDEAN : -1;
          if (metric < 0) throw new QueryException("Unknown metric " + a.get(3));
        }
        if (low > high) throw new QueryException("semanticSearch()'s low bound is above its high bound");
        return new Semantic(((EmbeddingParam) a.get(0)).index, low, high, metric);
      }
      default:
        throw new QueryException("Unknown function: " + name);
    }
  }
  private ArrayList<Object> rawArgs() throws QueryException {
    ArrayList<Object> a = new ArrayList<>();
    if (next().type != LPAREN) throw new QueryException("Expected '('");
    if (peek().type == RPAREN) { next(); return a; }
    while (true) {
      Tok t = next();
      if (t.type == STRING) a.add(t.text);
      else if (t.type == TEXT && peek().type == LPAREN && !peek().wsBefore) a.add(call(t.text));
      else if (t.type == TEXT) a.add(new Bare(t.text));
      else if (t.type == MINUS && peek().type == TEXT) a.add(new Bare("-" + next().text));
      else throw new QueryException("Unexpected '" + t.text + "' in function arguments");
      Tok s = next();
      if (s.type == RPAREN) return a;
      if (s.type != COMMA) throw new QueryException("Expected ',' or ')' in function arguments");
    }
  }
  /** an unquoted argument (a number) */
  private static final class Bare {
    final String text; Bare(String text) { this.text = text; }
    @Override public String toString() { return text; }
  }
  private static int parseInt(Object o) throws QueryException {
    try { return Integer.parseInt(String.valueOf(o)); } catch (NumberFormatException e) { throw new QueryException("Expected an integer: " + o); }
  }
  private static double parseDouble(Object o) throws QueryException {
    try { return Double.parseDouble(String.valueOf(o)); } catch (NumberFormatException e) { throw new QueryException("Expected a number: " + o); }
  }
  private static void need(boolean enabled, String feature) throws QueryException {
    if (!enabled) throw new QueryException("Attempted use of unenabled feature " + feature);
  }

  // ---------------------------------------------------------------- evaluation

  /** a document as the query sees it */
  interface Target {
    AppSearchIndex index();
    /** whether a section (property path) may match terms (the spec's property filters) */
    boolean searchable(String path);
  }
  static final class Match {
    final boolean ok;
    final List<AppSearchIndex.Hit> hits;
    final List<Double> semantic;
    Match(boolean ok, List<AppSearchIndex.Hit> hits, List<Double> semantic) { this.ok = ok; this.hits = hits; this.semantic = semantic; }
  }
  private static final Match YES = new Match(true, Collections.emptyList(), Collections.emptyList());
  private static final Match NO = new Match(false, Collections.emptyList(), Collections.emptyList());

  static Match eval(Node n, Target d, Features f) { return eval(n, d, f, null); }

  private static boolean under(String path, String restrict) {
    return restrict == null || path.equals(restrict) || path.startsWith(restrict + ".");
  }

  private static Match eval(Node n, Target d, Features f, String restrict) {
    if (n instanceof All) return YES;
    if (n instanceof Term) {
      Term t = (Term) n;
      boolean prefix = t.prefix || f.termMatch == SearchSpec.TERM_MATCH_PREFIX;
      ArrayList<AppSearchIndex.Hit> hits = null;
      for (AppSearchIndex.Hit h : d.index().hits) {
        if (!under(h.path, restrict) || !d.searchable(h.path)) continue;
        if (h.term.equals(t.term) || prefix && h.prefixes && h.term.startsWith(t.term)) {
          if (hits == null) hits = new ArrayList<>();
          hits.add(h);
        }
      }
      return hits == null ? NO : new Match(true, hits, Collections.emptyList());
    }
    if (n instanceof And) {
      ArrayList<AppSearchIndex.Hit> hits = new ArrayList<>();
      ArrayList<Double> sem = new ArrayList<>();
      for (Node c : ((And) n).c) {
        Match m = eval(c, d, f, restrict);
        if (!m.ok) return NO;
        hits.addAll(m.hits);
        sem.addAll(m.semantic);
      }
      return new Match(true, hits, sem);
    }
    if (n instanceof Or) {
      ArrayList<AppSearchIndex.Hit> hits = new ArrayList<>();
      ArrayList<Double> sem = new ArrayList<>();
      boolean ok = false;
      for (Node c : ((Or) n).c) {
        Match m = eval(c, d, f, restrict);
        if (!m.ok) continue;
        ok = true;
        hits.addAll(m.hits);
        sem.addAll(m.semantic);
      }
      return ok ? new Match(true, hits, sem) : NO;
    }
    if (n instanceof Not) return eval(((Not) n).c, d, f, restrict).ok ? NO : YES;
    if (n instanceof Restrict) {
      Restrict r = (Restrict) n;
      return eval(r.c, d, f, r.path);
    }
    if (n instanceof Compare) {
      Compare c = (Compare) n;
      AppSearchIndex x = d.index();
      for (int i = 0; i < x.numPaths.size(); i++) {
        if (!x.numPaths.get(i).equals(c.path)) continue;
        long v = x.numValues.get(i);
        boolean ok;
        switch (c.op) {
          case "<": ok = v < c.value; break;
          case "<=": ok = v <= c.value; break;
          case ">": ok = v > c.value; break;
          case ">=": ok = v >= c.value; break;
          case "!=": ok = v != c.value; break;
          default: ok = v == c.value; break;
        }
        if (ok) return YES;
      }
      return NO;
    }
    if (n instanceof Defined) {
      Defined df = (Defined) n;
      return (df.has ? d.index().present : d.index().defined).contains(df.path) ? YES : NO;
    }
    if (n instanceof Semantic) {
      Semantic s = (Semantic) n;
      EmbeddingVector q = f.embeddings.get(s.vector);
      ArrayList<Double> scores = null;
      for (AppSearchIndex.Embedding e : d.index().embeddings) {
        if (!under(e.path, restrict) || !d.searchable(e.path)) continue;
        if (!e.vector.getModelSignature().equals(q.getModelSignature()) || e.vector.getValues().length != q.getValues().length) continue;
        double score = similarity(q.getValues(), e.vector.getValues(), s.metric);
        if (score >= s.low && score <= s.high) {
          if (scores == null) scores = new ArrayList<>();
          scores.add(score);
        }
      }
      return scores == null ? NO : new Match(true, Collections.emptyList(), scores);
    }
    return NO;
  }

  static double similarity(float[] a, float[] b, int metric) {
    double dot = 0, na = 0, nb = 0, dist = 0;
    for (int i = 0; i < a.length; i++) {
      dot += (double) a[i] * b[i];
      na += (double) a[i] * a[i];
      nb += (double) b[i] * b[i];
      double d = a[i] - b[i];
      dist += d * d;
    }
    switch (metric) {
      case SearchSpec.EMBEDDING_SEARCH_METRIC_TYPE_DOT_PRODUCT: return dot;
      case SearchSpec.EMBEDDING_SEARCH_METRIC_TYPE_EUCLIDEAN: return Math.sqrt(dist);
      default: return na == 0 || nb == 0 ? 0 : dot / (Math.sqrt(na) * Math.sqrt(nb));
    }
  }

  /** the query's terms that count for relevance (not under NOT) */
  static void positiveTerms(Node n, List<Term> out) {
    if (n instanceof Term) out.add((Term) n);
    else if (n instanceof And) for (Node c : ((And) n).c) positiveTerms(c, out);
    else if (n instanceof Or) for (Node c : ((Or) n).c) positiveTerms(c, out);
    else if (n instanceof Restrict) positiveTerms(((Restrict) n).c, out);
  }
  /** the query's last term (for suggestions) */
  static Term lastTerm(Node n) {
    if (n instanceof Term) return (Term) n;
    List<Node> c = n instanceof And ? ((And) n).c : n instanceof Or ? ((Or) n).c : null;
    if (c != null && !c.isEmpty()) return lastTerm(c.get(c.size() - 1));
    if (n instanceof Restrict) return lastTerm(((Restrict) n).c);
    return null;
  }

  // ---------------------------------------------------------------- advanced ranking expressions

  /** the signals of a result for a ranking expression */
  static final class Signals {
    double documentScore, creationTimestamp, relevanceScore;
    final double[] usageCount = new double[3], usageLastUsed = new double[3];
    List<Double> childrenSignals = Collections.emptyList(), propertyWeights = Collections.emptyList();
    List<Double> semantic = Collections.emptyList();
  }
  abstract static class Expr {
    abstract Object eval(Signals s) throws QueryException;
    double num(Signals s) throws QueryException {
      Object o = eval(s);
      if (!(o instanceof Double)) throw new QueryException("A list where a number is expected in the ranking expression");
      return (Double) o;
    }
    @SuppressWarnings("unchecked")
    List<Double> list(Signals s) throws QueryException {
      Object o = eval(s);
      if (!(o instanceof List)) throw new QueryException("A number where a list is expected in the ranking expression");
      return (List<Double>) o;
    }
  }
  /** whether the expression uses the relevance score (computed only then) */
  static final class Ranking {
    final Expr expr; final boolean relevance;
    Ranking(Expr expr, boolean relevance) { this.expr = expr; this.relevance = relevance; }
  }

  static Ranking parseRanking(String text, Features f) throws QueryException {
    RankParser p = new RankParser(text, f);
    p.skip();
    Expr e = p.additive();
    p.skip();
    if (p.i < text.length()) throw new QueryException("Unexpected '" + text.charAt(p.i) + "' in ranking expression: " + text);
    return new Ranking(e, p.relevance);
  }

  private static final class RankParser {
    final String s; final Features f; int i; boolean relevance;
    RankParser(String s, Features f) { this.s = s; this.f = f; }
    void skip() { while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++; }
    boolean eat(char c) { skip(); if (i < s.length() && s.charAt(i) == c) { i++; return true; } return false; }
    Expr additive() throws QueryException {
      Expr l = multiplicative();
      while (true) {
        if (eat('+')) { Expr a = l, b = multiplicative(); l = new Expr() { Object eval(Signals x) throws QueryException { return a.num(x) + b.num(x); } }; }
        else if (eat('-')) { Expr a = l, b = multiplicative(); l = new Expr() { Object eval(Signals x) throws QueryException { return a.num(x) - b.num(x); } }; }
        else return l;
      }
    }
    Expr multiplicative() throws QueryException {
      Expr l = unary();
      while (true) {
        if (eat('*')) { Expr a = l, b = unary(); l = new Expr() { Object eval(Signals x) throws QueryException { return a.num(x) * b.num(x); } }; }
        else if (eat('/')) { Expr a = l, b = unary(); l = new Expr() { Object eval(Signals x) throws QueryException { return a.num(x) / b.num(x); } }; }
        else return l;
      }
    }
    Expr unary() throws QueryException {
      if (eat('-')) { Expr a = unary(); return new Expr() { Object eval(Signals x) throws QueryException { return -a.num(x); } }; }
      return primary();
    }
    Expr primary() throws QueryException {
      skip();
      if (eat('(')) {
        Expr e = additive();
        if (!eat(')')) throw new QueryException("Missing ')' in ranking expression");
        return e;
      }
      int st = i;
      if (i < s.length() && (Character.isDigit(s.charAt(i)) || s.charAt(i) == '.')) {
        while (i < s.length() && (Character.isDigit(s.charAt(i)) || s.charAt(i) == '.' || s.charAt(i) == 'e' || s.charAt(i) == 'E'
            || (s.charAt(i) == '-' || s.charAt(i) == '+') && (s.charAt(i - 1) == 'e' || s.charAt(i - 1) == 'E'))) i++;
        final double v;
        try { v = Double.parseDouble(s.substring(st, i)); } catch (NumberFormatException e) { throw new QueryException("Bad number in ranking expression"); }
        return new Expr() { Object eval(Signals x) { return v; } };
      }
      while (i < s.length() && (Character.isLetterOrDigit(s.charAt(i)) || s.charAt(i) == '_' || s.charAt(i) == '.')) i++;
      String name = s.substring(st, i);
      if (name.isEmpty()) throw new QueryException("Unexpected '" + (i < s.length() ? s.charAt(i) : ' ') + "' in ranking expression");
      if (!eat('(')) throw new QueryException("Unknown name in ranking expression: " + name);
      ArrayList<Expr> args = new ArrayList<>();
      if (!eat(')')) {
        do { args.add(additive()); } while (eat(','));
        if (!eat(')')) throw new QueryException("Missing ')' after the arguments of " + name);
      }
      return function(name, args);
    }
    Expr function(String name, List<Expr> a) throws QueryException {
      int n = a.size();
      switch (name) {
        case "this.documentScore": arity(name, n, 0); return new Expr() { Object eval(Signals x) { return x.documentScore; } };
        case "this.creationTimestamp": arity(name, n, 0); return new Expr() { Object eval(Signals x) { return x.creationTimestamp; } };
        case "this.relevanceScore": arity(name, n, 0); relevance = true; return new Expr() { Object eval(Signals x) { return x.relevanceScore; } };
        case "this.usageCount":
        case "this.usageLastUsedTimestamp": {
          arity(name, n, 1);
          boolean count = name.equals("this.usageCount");
          Expr t = a.get(0);
          return new Expr() {
            Object eval(Signals x) throws QueryException {
              int type = (int) t.num(x);
              if (type < 1 || type > 2) throw new QueryException("Usage type must be 1 or 2");
              return count ? x.usageCount[type] : x.usageLastUsed[type];
            }
          };
        }
        case "this.childrenRankingSignals": arity(name, n, 0); return new Expr() { Object eval(Signals x) { return x.childrenSignals; } };
        case "this.propertyWeights": arity(name, n, 0); return new Expr() { Object eval(Signals x) { return x.propertyWeights; } };
        case "this.matchedSemanticScores": return new Expr() { Object eval(Signals x) { return x.semantic; } };
        case "getEmbeddingParameter": arity(name, n, 1); return new Expr() { Object eval(Signals x) throws QueryException { return a.get(0).num(x); } };
        case "log":
          if (n == 1) return math(a, v -> Math.log(v[0]));
          arity(name, n, 2);
          return math(a, v -> Math.log(v[1]) / Math.log(v[0]));
        case "pow": arity(name, n, 2); return math(a, v -> Math.pow(v[0], v[1]));
        case "sqrt": arity(name, n, 1); return math(a, v -> Math.sqrt(v[0]));
        case "abs": arity(name, n, 1); return math(a, v -> Math.abs(v[0]));
        case "sin": arity(name, n, 1); return math(a, v -> Math.sin(v[0]));
        case "cos": arity(name, n, 1); return math(a, v -> Math.cos(v[0]));
        case "tan": arity(name, n, 1); return math(a, v -> Math.tan(v[0]));
        case "min":
        case "max": {
          if (n == 0) throw new QueryException(name + "() needs arguments");
          boolean max = name.equals("max");
          return math(a, v -> { double r = v[0]; for (double d : v) r = max ? Math.max(r, d) : Math.min(r, d); return r; });
        }
        case "len": case "sum": case "avg": case "maxOrDefault": case "minOrDefault": {
          arity(name, n, name.endsWith("OrDefault") ? 2 : 1);
          Expr l = a.get(0);
          Expr def = n > 1 ? a.get(1) : null;
          return new Expr() {
            Object eval(Signals x) throws QueryException {
              List<Double> v = l.list(x);
              switch (name) {
                case "len": return (double) v.size();
                case "sum": { double r = 0; for (double d : v) r += d; return r; }
                case "avg": { if (v.isEmpty()) throw new QueryException("avg() of an empty list"); double r = 0; for (double d : v) r += d; return r / v.size(); }
                case "maxOrDefault": { if (v.isEmpty()) return def.num(x); double r = v.get(0); for (double d : v) r = Math.max(r, d); return r; }
                default: { if (v.isEmpty()) return def.num(x); double r = v.get(0); for (double d : v) r = Math.min(r, d); return r; }
              }
            }
          };
        }
        default:
          throw new QueryException("Unknown function in ranking expression: " + name);
      }
    }
    void arity(String name, int n, int want) throws QueryException {
      if (n != want) throw new QueryException(name + "() takes " + want + " argument" + (want == 1 ? "" : "s"));
    }
    interface Fn { double apply(double[] v); }
    Expr math(List<Expr> a, Fn fn) {
      return new Expr() {
        Object eval(Signals x) throws QueryException {
          double[] v = new double[a.size()];
          for (int k = 0; k < v.length; k++) v[k] = a.get(k).num(x);
          return fn.apply(v);
        }
      };
    }
  }
}
