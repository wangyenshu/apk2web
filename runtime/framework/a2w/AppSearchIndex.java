package a2w;

import android.app.appsearch.AppSearchSchema;
import android.app.appsearch.AppSearchSchema.DocumentPropertyConfig;
import android.app.appsearch.AppSearchSchema.EmbeddingPropertyConfig;
import android.app.appsearch.AppSearchSchema.LongPropertyConfig;
import android.app.appsearch.AppSearchSchema.PropertyConfig;
import android.app.appsearch.AppSearchSchema.StringPropertyConfig;
import android.app.appsearch.EmbeddingVector;
import android.app.appsearch.GenericDocument;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * (not API) What AppSearch indexes of a document, as Icing indexes it: the terms of its indexed string properties
 * (by their tokenizer, normalized), the values of its range-indexed longs, its joinable values, its similarity-indexed
 * embeddings, and the property paths it has (nested documents' properties when the schema indexes them).
 */
final class AppSearchIndex {
  /** a term of an indexed string value */
  static final class Hit {
    final String path, pathWithIndex, text, term;
    final int start, end;
    final boolean prefixes;
    Hit(String path, String pathWithIndex, String text, String term, int start, int end, boolean prefixes) {
      this.path = path; this.pathWithIndex = pathWithIndex; this.text = text; this.term = term;
      this.start = start; this.end = end; this.prefixes = prefixes;
    }
  }
  static final class Embedding {
    final String path;
    final EmbeddingVector vector;
    Embedding(String path, EmbeddingVector vector) { this.path = path; this.vector = vector; }
  }

  final ArrayList<Hit> hits = new ArrayList<>();
  /** terms per section (property path), for relevance's document length */
  final HashMap<String, Integer> sectionLengths = new HashMap<>();
  final ArrayList<String> numPaths = new ArrayList<>();
  final ArrayList<Long> numValues = new ArrayList<>();
  final HashMap<String, ArrayList<String>> joinValues = new HashMap<>();
  final ArrayList<Embedding> embeddings = new ArrayList<>();
  /** property paths with values (hasProperty) and the paths its schema defines (propertyDefined) */
  final HashSet<String> present = new HashSet<>(), defined = new HashSet<>();

  interface Schemas { AppSearchSchema get(String type); }

  static AppSearchIndex of(GenericDocument doc, Schemas schemas) {
    AppSearchIndex x = new AppSearchIndex();
    AppSearchSchema s = schemas.get(doc.getSchemaType());
    if (s != null) x.add(doc, s, "", "", schemas, null, 0, true);
    return x;
  }

  /** a document's properties under the prefix; only: the nested paths to index (null: all) */
  private void add(GenericDocument doc, AppSearchSchema schema, String prefix, String prefixIdx, Schemas schemas, Set<String> only, int depth, boolean index) {
    if (depth > 32) return;
    for (PropertyConfig p : schema.getProperties()) {
      String name = p.getName(), path = prefix + name;
      defined.add(path);
      Object v = doc.getProperty(name);
      int n = length(v);
      if (n > 0) present.add(path);
      boolean repeated = p.getCardinality() == PropertyConfig.CARDINALITY_REPEATED;
      boolean indexThis = index && (only == null || only.contains(name) || hasNested(only, name));
      for (int i = 0; i < n; i++) {
        String pathIdx = prefixIdx + name + (repeated ? "[" + i + "]" : "");
        if (p instanceof StringPropertyConfig) {
          StringPropertyConfig sp = (StringPropertyConfig) p;
          String text = ((String[]) v)[i];
          if (sp.getJoinableValueType() == StringPropertyConfig.JOINABLE_VALUE_TYPE_QUALIFIED_ID) {
            joinValues.computeIfAbsent(path, k -> new ArrayList<>()).add(text);
          }
          if (!indexThis || only != null && !only.contains(name) || sp.getIndexingType() == StringPropertyConfig.INDEXING_TYPE_NONE) continue;
          boolean prefixes = sp.getIndexingType() == StringPropertyConfig.INDEXING_TYPE_PREFIXES;
          int count = 0;
          for (int[] t : tokenize(text, sp.getTokenizerType())) {
            hits.add(new Hit(path, pathIdx, text, normalize(text.substring(t[0], t[1])), t[0], t[1], prefixes));
            count++;
          }
          sectionLengths.merge(path, count, Integer::sum);
        } else if (p instanceof LongPropertyConfig) {
          if (indexThis && (only == null || only.contains(name)) && ((LongPropertyConfig) p).getIndexingType() == LongPropertyConfig.INDEXING_TYPE_RANGE) {
            numPaths.add(path);
            numValues.add(((long[]) v)[i]);
          }
        } else if (p instanceof EmbeddingPropertyConfig) {
          if (indexThis && (only == null || only.contains(name)) && ((EmbeddingPropertyConfig) p).getIndexingType() == EmbeddingPropertyConfig.INDEXING_TYPE_SIMILARITY) {
            embeddings.add(new Embedding(path, ((EmbeddingVector[]) v)[i]));
          }
        } else if (p instanceof DocumentPropertyConfig) {
          DocumentPropertyConfig dp = (DocumentPropertyConfig) p;
          GenericDocument nested = ((GenericDocument[]) v)[i];
          AppSearchSchema ns = schemas.get(dp.getSchemaType());
          if (ns == null) continue;
          Set<String> nestedOnly;
          boolean nestedIndex = indexThis;
          if (only != null) nestedOnly = sub(only, name);
          else if (dp.shouldIndexNestedProperties()) nestedOnly = null;
          else if (!dp.getIndexableNestedProperties().isEmpty()) nestedOnly = new HashSet<>(dp.getIndexableNestedProperties());
          else { nestedOnly = null; nestedIndex = false; }
          add(nested, ns, path + ".", pathIdx + ".", schemas, nestedOnly, depth + 1, nestedIndex);
        }
      }
      if (n == 0 && p instanceof DocumentPropertyConfig) {
        // the paths the schema defines below it
        AppSearchSchema ns = schemas.get(((DocumentPropertyConfig) p).getSchemaType());
        if (ns != null && depth < 8) defineAll(ns, path + ".", schemas, depth + 1);
      }
    }
  }
  private void defineAll(AppSearchSchema s, String prefix, Schemas schemas, int depth) {
    for (PropertyConfig p : s.getProperties()) {
      defined.add(prefix + p.getName());
      if (p instanceof DocumentPropertyConfig && depth < 8) {
        AppSearchSchema ns = schemas.get(((DocumentPropertyConfig) p).getSchemaType());
        if (ns != null) defineAll(ns, prefix + p.getName() + ".", schemas, depth + 1);
      }
    }
  }
  private static boolean hasNested(Set<String> only, String name) {
    for (String o : only) if (o.startsWith(name + ".")) return true;
    return false;
  }
  private static Set<String> sub(Set<String> only, String name) {
    HashSet<String> out = new HashSet<>();
    for (String o : only) if (o.startsWith(name + ".")) out.add(o.substring(name.length() + 1));
    return out;
  }

  // ---------------------------------------------------------------- tokenizers and normalization

  /** the [start, end) ranges of a value's tokens */
  static List<int[]> tokenize(String text, int tokenizer) {
    ArrayList<int[]> out = new ArrayList<>();
    if (text == null || text.isEmpty()) return out;
    switch (tokenizer) {
      case StringPropertyConfig.TOKENIZER_TYPE_NONE:
        return out;
      case StringPropertyConfig.TOKENIZER_TYPE_VERBATIM:
        out.add(new int[] {0, text.length()});
        return out;
      case StringPropertyConfig.TOKENIZER_TYPE_RFC822:
        return rfc822(text);
      default:
        return words(text);
    }
  }

  /** words: runs of letters and digits (ICU word boundaries), as Icing's plain tokenizer */
  static List<int[]> words(String text) {
    ArrayList<int[]> out = new ArrayList<>();
    android.icu.text.BreakIterator bi = android.icu.text.BreakIterator.getWordInstance(Locale.ROOT);
    bi.setText(text);
    int start = bi.first();
    for (int end = bi.next(); end != android.icu.text.BreakIterator.DONE; start = end, end = bi.next()) {
      boolean word = false;
      for (int i = start; i < end; i++) {
        if (Character.isLetterOrDigit(text.charAt(i))) { word = true; break; }
      }
      if (word) out.add(new int[] {start, end});
    }
    return out;
  }

  /** RFC 822 addresses: each address whole, its local part and host, and their dot-separated parts, besides the words */
  static List<int[]> rfc822(String text) {
    ArrayList<int[]> out = new ArrayList<>(words(text));
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("[^\\s<>(),;:\"]+@[^\\s<>(),;:\"]+").matcher(text);
    while (m.find()) {
      int s = m.start(), e = m.end(), at = text.indexOf('@', s);
      addRange(out, s, e);
      addRange(out, s, at);
      addRange(out, at + 1, e);
      for (int[] part : new int[][] {{s, at}, {at + 1, e}}) {
        int a = part[0];
        for (int i = part[0]; i <= part[1]; i++) {
          if (i == part[1] || text.charAt(i) == '.') { addRange(out, a, i); a = i + 1; }
        }
      }
    }
    return out;
  }
  private static void addRange(List<int[]> out, int s, int e) {
    if (e <= s) return;
    for (int[] r : out) if (r[0] == s && r[1] == e) return;
    out.add(new int[] {s, e});
  }

  /** a term as indexed: lower case, without accents (Icing's normalizer) */
  static String normalize(String term) {
    String lower = term.toLowerCase(Locale.ROOT);
    boolean ascii = true;
    for (int i = 0; i < lower.length(); i++) if (lower.charAt(i) > 0x7f) { ascii = false; break; }
    if (ascii) return lower;
    String nfd = android.icu.text.Normalizer2.getNFDInstance().normalize(lower);
    StringBuilder sb = new StringBuilder(nfd.length());
    for (int i = 0; i < nfd.length(); i++) {
      char c = nfd.charAt(i);
      if (Character.getType(c) != Character.NON_SPACING_MARK) sb.append(c);
    }
    // full-width ASCII as ASCII
    for (int i = 0; i < sb.length(); i++) {
      char c = sb.charAt(i);
      if (c >= '！' && c <= '～') sb.setCharAt(i, (char) (c - 0xfee0));
    }
    return sb.toString();
  }

  /** the document's string values at a path (nested paths through documents) */
  static void values(GenericDocument doc, String path, List<Object> out) {
    int dot = path.indexOf('.');
    String head = dot < 0 ? path : path.substring(0, dot);
    Object v = doc.getProperty(head);
    if (v == null) return;
    if (dot < 0) {
      int n = length(v);
      for (int i = 0; i < n; i++) out.add(element(v, i));
    } else if (v instanceof GenericDocument[]) {
      for (GenericDocument d : (GenericDocument[]) v) values(d, path.substring(dot + 1), out);
    }
  }

  /** a property value array's length and elements */
  static int length(Object v) {
    if (v instanceof Object[]) return ((Object[]) v).length;
    if (v instanceof long[]) return ((long[]) v).length;
    if (v instanceof double[]) return ((double[]) v).length;
    if (v instanceof boolean[]) return ((boolean[]) v).length;
    return 0;
  }
  static Object element(Object v, int i) {
    if (v instanceof Object[]) return ((Object[]) v)[i];
    if (v instanceof long[]) return ((long[]) v)[i];
    if (v instanceof double[]) return ((double[]) v)[i];
    if (v instanceof boolean[]) return ((boolean[]) v)[i];
    return null;
  }

  static Map<String, Integer> counts(List<Hit> hits) {
    HashMap<String, Integer> m = new HashMap<>();
    for (Hit h : hits) m.merge(h.term, 1, Integer::sum);
    return m;
  }
}
