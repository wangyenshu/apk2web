package a2w;

import android.app.appsearch.AppSearchResult;
import android.app.appsearch.AppSearchSchema;
import android.app.appsearch.AppSearchSchema.DocumentPropertyConfig;
import android.app.appsearch.AppSearchSchema.PropertyConfig;
import android.app.appsearch.AppSearchSchema.StringPropertyConfig;
import android.app.appsearch.EmbeddingVector;
import android.app.appsearch.GenericDocument;
import android.app.appsearch.InternalSetSchemaResponse;
import android.app.appsearch.InternalVisibilityConfig;
import android.app.appsearch.JoinSpec;
import android.app.appsearch.SearchResult;
import android.app.appsearch.SearchSpec;
import android.app.appsearch.SearchSuggestionResult;
import android.app.appsearch.SearchSuggestionSpec;
import android.app.appsearch.SetSchemaResponse;
import android.app.appsearch.StorageInfo;
import android.app.appsearch.safeparcel.GenericDocumentParcel;
import android.app.appsearch.util.DocumentIdUtil;
import android.os.Parcel;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * (not API) The AppSearch store (AOSP's AppSearchImpl over Icing): each package's databases with their schemas,
 * visibility settings, documents and usage, kept in the AppSearch directory. Schema changes are checked for
 * compatibility as Icing checks them, documents are validated against their schema types, and searches run the
 * query language (AppSearchQuery) over the documents' indexes (AppSearchIndex), with the spec's filters, ranking
 * strategies (relevance is BM25F, as Icing scores it), grouping, snippets, projections and joins.
 */
final class AppSearchStore {
  static final String TAG = "AppSearchStore";

  /** an operation's failure: an AppSearchResult code and message */
  static final class Failure extends Exception {
    final int code;
    Failure(int code, String message) { super(message); this.code = code; }
    AppSearchResult<?> result() { return AppSearchResult.newFailedResult(code, getMessage()); }
  }

  static final class Doc {
    GenericDocument doc;
    final long id;
    final int[] usage = new int[3];
    final long[] lastUsed = new long[3];
    AppSearchIndex index;
    Doc(GenericDocument doc, long id) { this.doc = doc; this.id = id; }
  }

  static final class Db {
    final String pkg, name;
    int version;
    final LinkedHashMap<String, AppSearchSchema> schemas = new LinkedHashMap<>();
    final LinkedHashMap<String, InternalVisibilityConfig> visibility = new LinkedHashMap<>();
    final LinkedHashMap<String, Doc> docs = new LinkedHashMap<>();
    Db(String pkg, String name) { this.pkg = pkg; this.name = name; }
    static String key(String ns, String id) { return ns + "\u0000" + id; }
    /** a type and its ancestors (parent types, breadth first) */
    List<String> ancestors(String type) {
      ArrayList<String> out = new ArrayList<>();
      ArrayDeque<String> q = new ArrayDeque<>();
      q.add(type);
      HashSet<String> seen = new HashSet<>();
      while (!q.isEmpty()) {
        String t = q.poll();
        if (!seen.add(t)) continue;
        if (!t.equals(type)) out.add(t);
        AppSearchSchema s = schemas.get(t);
        if (s != null) q.addAll(s.getParentTypes());
      }
      return out;
    }
    AppSearchIndex index(Doc d) {
      if (d.index == null) d.index = AppSearchIndex.of(d.doc, schemas::get);
      return d.index;
    }
  }

  private final File dir;
  private final LinkedHashMap<String, Db> dbs = new LinkedHashMap<>();
  private final HashSet<String> loaded = new HashSet<>();
  private long nextId = 1;
  /** packages with changes not yet written */
  final LinkedHashSet<String> dirty = new LinkedHashSet<>();

  AppSearchStore(File dir) { this.dir = dir; }

  // ---------------------------------------------------------------- databases

  Db db(String pkg, String name, boolean create) {
    load(pkg);
    String k = pkg + "/" + name;
    Db d = dbs.get(k);
    if (d == null && create) { d = new Db(pkg, name); dbs.put(k, d); }
    return d;
  }
  /** every database (of every package loaded: global search) */
  List<Db> all() { return new ArrayList<>(dbs.values()); }
  List<Db> databasesOf(String pkg) {
    load(pkg);
    ArrayList<Db> out = new ArrayList<>();
    for (Db d : dbs.values()) if (d.pkg.equals(pkg)) out.add(d);
    return out;
  }
  /** loads every package kept in the directory (for global search) */
  void loadAll() {
    String[] names = dir.list();
    if (names == null) return;
    for (String n : names) if (n.endsWith(".store")) load(n.substring(0, n.length() - 6));
  }

  static boolean alive(Doc d, long now) {
    long ttl = d.doc.getTtlMillis();
    return ttl == 0 || d.doc.getCreationTimestampMillis() + ttl > now;
  }

  // ---------------------------------------------------------------- schemas

  /** the types whose schema changed (for observers) */
  static final class SchemaChange {
    final InternalSetSchemaResponse response;
    final Set<String> changed;
    SchemaChange(InternalSetSchemaResponse response, Set<String> changed) { this.response = response; this.changed = changed; }
  }

  SchemaChange setSchema(String pkg, String name, List<AppSearchSchema> schemas, List<InternalVisibilityConfig> visibility, boolean force, int version)
      throws Failure {
    LinkedHashMap<String, AppSearchSchema> next = new LinkedHashMap<>();
    for (AppSearchSchema s : schemas) {
      if (next.put(s.getSchemaType(), s) != null) throw new Failure(AppSearchResult.RESULT_INVALID_ARGUMENT, "Schema type " + s.getSchemaType() + " is defined twice");
    }
    validate(next);
    Db db = db(pkg, name, true);
    SetSchemaResponse.Builder rb = new SetSchemaResponse.Builder();
    LinkedHashSet<String> deleted = new LinkedHashSet<>(), incompatible = new LinkedHashSet<>(), changed = new LinkedHashSet<>();
    for (Map.Entry<String, AppSearchSchema> e : db.schemas.entrySet()) {
      AppSearchSchema now = next.get(e.getKey());
      if (now == null) { deleted.add(e.getKey()); changed.add(e.getKey()); continue; }
      if (!now.equals(e.getValue())) changed.add(e.getKey());
      if (!compatible(e.getValue(), now)) incompatible.add(e.getKey());
    }
    for (String t : next.keySet()) if (!db.schemas.containsKey(t)) changed.add(t);
    rb.addDeletedTypes(deleted);
    rb.addIncompatibleTypes(incompatible);
    SetSchemaResponse response = rb.build();
    if (!force && (!deleted.isEmpty() || !incompatible.isEmpty())) {
      return new SchemaChange(InternalSetSchemaResponse.newFailedSetSchemaResponse(response, "Schema is incompatible."), Collections.emptySet());
    }
    // applied: the documents of deleted types and (forced) of incompatible ones go
    db.docs.values().removeIf(d -> deleted.contains(d.doc.getSchemaType()) || incompatible.contains(d.doc.getSchemaType()));
    db.schemas.clear();
    db.schemas.putAll(next);
    db.visibility.clear();
    if (visibility != null) for (InternalVisibilityConfig v : visibility) if (next.containsKey(v.getSchemaType())) db.visibility.put(v.getSchemaType(), v);
    db.version = version;
    for (Doc d : db.docs.values()) d.index = null;   // re-indexed by the new schemas
    if (next.isEmpty() && db.docs.isEmpty()) dbs.remove(pkg + "/" + name);
    changed(pkg);
    return new SchemaChange(InternalSetSchemaResponse.newSuccessfulSetSchemaResponse(response), changed);
  }

  /** Icing's checks of a schema set: types the properties name, parent types, joinable properties, indexed cycles */
  private static void validate(Map<String, AppSearchSchema> next) throws Failure {
    for (AppSearchSchema s : next.values()) {
      for (PropertyConfig p : s.getProperties()) {
        if (p instanceof DocumentPropertyConfig) {
          String t = ((DocumentPropertyConfig) p).getSchemaType();
          if (!next.containsKey(t)) throw new Failure(AppSearchResult.RESULT_INVALID_ARGUMENT, "Undefined schema type: " + t);
        }
        if (p instanceof StringPropertyConfig && ((StringPropertyConfig) p).getJoinableValueType() == StringPropertyConfig.JOINABLE_VALUE_TYPE_QUALIFIED_ID
            && p.getCardinality() == PropertyConfig.CARDINALITY_REPEATED) {
          throw new Failure(AppSearchResult.RESULT_INVALID_ARGUMENT, "Joinable property " + p.getName() + " of " + s.getSchemaType() + " can't be repeated");
        }
      }
      for (String parent : s.getParentTypes()) {
        AppSearchSchema ps = next.get(parent);
        if (ps == null) throw new Failure(AppSearchResult.RESULT_INVALID_ARGUMENT, "Undefined parent type: " + parent);
        for (PropertyConfig pp : ps.getProperties()) {
          PropertyConfig cp = null;
          for (PropertyConfig c : s.getProperties()) if (c.getName().equals(pp.getName())) cp = c;
          if (cp == null || cp.getDataType() != pp.getDataType()) {
            throw new Failure(AppSearchResult.RESULT_INVALID_ARGUMENT, "Property " + pp.getName() + " of parent type " + parent + " is not compatible with " + s.getSchemaType());
          }
        }
      }
    }
    // inheritance cycles
    for (String t : next.keySet()) {
      ArrayDeque<String> q = new ArrayDeque<>(next.get(t).getParentTypes());
      HashSet<String> seen = new HashSet<>();
      while (!q.isEmpty()) {
        String p = q.poll();
        if (p.equals(t)) throw new Failure(AppSearchResult.RESULT_INVALID_ARGUMENT, "Inheritance cycle at " + t);
        if (seen.add(p) && next.containsKey(p)) q.addAll(next.get(p).getParentTypes());
      }
    }
    // document properties whose nested properties are all indexed may not form a cycle
    for (String t : next.keySet()) {
      if (indexedCycle(next, t, t, new HashSet<>())) throw new Failure(AppSearchResult.RESULT_INVALID_ARGUMENT, "Invalid cycle as all nested properties of " + t + " are indexed");
    }
  }
  private static boolean indexedCycle(Map<String, AppSearchSchema> next, String start, String at, Set<String> seen) {
    if (!seen.add(at)) return false;
    AppSearchSchema s = next.get(at);
    if (s == null) return false;
    for (PropertyConfig p : s.getProperties()) {
      if (!(p instanceof DocumentPropertyConfig) || !((DocumentPropertyConfig) p).shouldIndexNestedProperties()) continue;
      String t = ((DocumentPropertyConfig) p).getSchemaType();
      if (t.equals(start) || indexedCycle(next, start, t, seen)) return true;
    }
    return false;
  }

  /** Icing's backwards compatibility: no property removed or changed in type, none newly required, none narrowed */
  static boolean compatible(AppSearchSchema old, AppSearchSchema now) {
    HashMap<String, PropertyConfig> byName = new HashMap<>();
    for (PropertyConfig p : now.getProperties()) byName.put(p.getName(), p);
    for (PropertyConfig o : old.getProperties()) {
      PropertyConfig n = byName.remove(o.getName());
      if (n == null || n.getDataType() != o.getDataType()) return false;
      if (o instanceof DocumentPropertyConfig && !((DocumentPropertyConfig) o).getSchemaType().equals(((DocumentPropertyConfig) n).getSchemaType())) return false;
      int oc = o.getCardinality(), nc = n.getCardinality();
      if (oc == PropertyConfig.CARDINALITY_REPEATED && nc != PropertyConfig.CARDINALITY_REPEATED) return false;
      if (oc == PropertyConfig.CARDINALITY_OPTIONAL && nc == PropertyConfig.CARDINALITY_REQUIRED) return false;
    }
    for (PropertyConfig n : byName.values()) if (n.getCardinality() == PropertyConfig.CARDINALITY_REQUIRED) return false;
    return true;
  }

  List<String> namespaces(String pkg, String name) {
    Db db = db(pkg, name, false);
    LinkedHashSet<String> out = new LinkedHashSet<>();
    if (db == null) return new ArrayList<>(out);
    long now = System.currentTimeMillis();
    for (Doc d : db.docs.values()) if (alive(d, now)) out.add(d.doc.getNamespace());
    return new ArrayList<>(out);
  }

  // ---------------------------------------------------------------- documents

  /** puts a document (replacing the one with its namespace and id); the replaced one's usage stays */
  void put(String pkg, String name, GenericDocument doc) throws Failure {
    Db db = db(pkg, name, false);
    if (db == null || !db.schemas.containsKey(doc.getSchemaType())) {
      throw new Failure(AppSearchResult.RESULT_NOT_FOUND, "Schema type config '" + pkg + "$" + name + "/" + doc.getSchemaType() + "' not found");
    }
    if (doc.getNamespace().isEmpty()) throw new Failure(AppSearchResult.RESULT_INVALID_ARGUMENT, "Field 'namespace' is empty.");
    if (doc.getId().isEmpty()) throw new Failure(AppSearchResult.RESULT_INVALID_ARGUMENT, "Field 'uri' is empty.");
    validateDocument(db, doc, db.schemas.get(doc.getSchemaType()), 0);
    String k = Db.key(doc.getNamespace(), doc.getId());
    Doc old = db.docs.remove(k);
    Doc d = new Doc(doc, nextId++);
    if (old != null) {
      System.arraycopy(old.usage, 0, d.usage, 0, 3);
      System.arraycopy(old.lastUsed, 0, d.lastUsed, 0, 3);
    }
    db.docs.put(k, d);
    changed(pkg);
  }

  /** Icing's DocumentValidator: defined properties of the right types and cardinalities, nested documents of their types */
  private static void validateDocument(Db db, GenericDocument doc, AppSearchSchema schema, int depth) throws Failure {
    if (depth > 64) throw new Failure(AppSearchResult.RESULT_INVALID_ARGUMENT, "Documents are nested too deeply");
    HashMap<String, PropertyConfig> props = new HashMap<>();
    for (PropertyConfig p : schema.getProperties()) props.put(p.getName(), p);
    String key = "(" + doc.getSchemaType() + ", ";
    for (String name : doc.getPropertyNames()) {
      PropertyConfig p = props.get(name);
      if (p == null) throw new Failure(AppSearchResult.RESULT_NOT_FOUND, "Property config '" + name + "' not found for key: " + key + name + ").");
      Object v = doc.getProperty(name);
      int n = AppSearchIndex.length(v);
      boolean typed;
      switch (p.getDataType()) {
        case PropertyConfig.DATA_TYPE_STRING: typed = v instanceof String[]; break;
        case PropertyConfig.DATA_TYPE_LONG: typed = v instanceof long[]; break;
        case PropertyConfig.DATA_TYPE_DOUBLE: typed = v instanceof double[]; break;
        case PropertyConfig.DATA_TYPE_BOOLEAN: typed = v instanceof boolean[]; break;
        case PropertyConfig.DATA_TYPE_BYTES: typed = v instanceof byte[][]; break;
        case PropertyConfig.DATA_TYPE_DOCUMENT: typed = v instanceof GenericDocument[]; break;
        case PropertyConfig.DATA_TYPE_EMBEDDING: typed = v instanceof EmbeddingVector[]; break;
        default: typed = false;
      }
      if (!typed) throw new Failure(AppSearchResult.RESULT_INVALID_ARGUMENT, "Property config '" + name + "' has a value of the wrong data type for key: " + key + name + ").");
      if (p.getCardinality() != PropertyConfig.CARDINALITY_REPEATED && n > 1) {
        throw new Failure(AppSearchResult.RESULT_INVALID_ARGUMENT, "Property '" + name + "' is optional but " + n + " elements are found for key: " + key + name + ").");
      }
      if (v instanceof GenericDocument[]) {
        String want = ((DocumentPropertyConfig) p).getSchemaType();
        for (GenericDocument nested : (GenericDocument[]) v) {
          AppSearchSchema ns = db.schemas.get(nested.getSchemaType());
          if (ns == null || !(nested.getSchemaType().equals(want) || db.ancestors(nested.getSchemaType()).contains(want))) {
            throw new Failure(AppSearchResult.RESULT_INVALID_ARGUMENT, "Property '" + name + "' should be type '" + want + "', but given '" + nested.getSchemaType() + "'.");
          }
          validateDocument(db, nested, ns, depth + 1);
        }
      }
    }
    for (PropertyConfig p : schema.getProperties()) {
      if (p.getCardinality() == PropertyConfig.CARDINALITY_REQUIRED && AppSearchIndex.length(doc.getProperty(p.getName())) == 0) {
        throw new Failure(AppSearchResult.RESULT_INVALID_ARGUMENT, "One or more required fields missing for key: " + key + p.getName() + ").");
      }
    }
  }

  Doc find(String pkg, String name, String ns, String id) {
    Db db = db(pkg, name, false);
    if (db == null) return null;
    Doc d = db.docs.get(Db.key(ns, id));
    return d != null && alive(d, System.currentTimeMillis()) ? d : null;
  }

  GenericDocument get(String pkg, String name, String ns, String id, Map<String, List<String>> projections) throws Failure {
    Doc d = find(pkg, name, ns, id);
    if (d == null) throw new Failure(AppSearchResult.RESULT_NOT_FOUND, "Document (" + ns + ", " + id + ") not found.");
    return output(db(pkg, name, false), d.doc, projections);
  }

  /** removes a document; its schema type (for observers) */
  String remove(String pkg, String name, String ns, String id) throws Failure {
    Doc d = find(pkg, name, ns, id);
    if (d == null) throw new Failure(AppSearchResult.RESULT_NOT_FOUND, "Document (" + ns + ", " + id + ") not found.");
    db(pkg, name, false).docs.remove(Db.key(ns, id));
    changed(pkg);
    return d.doc.getSchemaType();
  }

  void reportUsage(String pkg, String name, String ns, String id, long when, boolean system) throws Failure {
    Doc d = find(pkg, name, ns, id);
    if (d == null) throw new Failure(AppSearchResult.RESULT_NOT_FOUND, "Document (" + ns + ", " + id + ") not found.");
    int type = system ? 2 : 1;
    d.usage[type]++;
    d.lastUsed[type] = Math.max(d.lastUsed[type], when);
    changed(pkg);
  }

  StorageInfo storageInfo(String pkg, String name) {
    Db db = db(pkg, name, false);
    long size = 0;
    int docs = 0;
    HashSet<String> ns = new HashSet<>();
    if (db != null) {
      long now = System.currentTimeMillis();
      for (Doc d : db.docs.values()) {
        if (!alive(d, now)) continue;
        docs++;
        ns.add(d.doc.getNamespace());
        size += sizeOf(d.doc);
      }
    }
    return new StorageInfo.Builder().setSizeBytes(size).setAliveDocumentsCount(docs).setAliveNamespacesCount(ns.size()).build();
  }
  private static long sizeOf(GenericDocument doc) {
    Parcel p = Parcel.obtain();
    try {
      doc.getDocumentParcel().writeToParcel(p, 0);
      return p.dataSize();
    } finally {
      p.recycle();
    }
  }

  /** a document as returned: projected, with its type's ancestors as its parent types */
  static GenericDocument output(Db db, GenericDocument doc, Map<String, List<String>> projections) {
    List<String> paths = null;
    if (projections != null) {
      paths = projections.get(doc.getSchemaType());
      if (paths == null) paths = projections.get(SearchSpec.SCHEMA_TYPE_WILDCARD);
    }
    List<String> parents = db.ancestors(doc.getSchemaType());
    if (paths == null && parents.isEmpty()) return doc;
    GenericDocument out = paths == null ? doc : project(doc, paths);
    if (parents.isEmpty()) return out;
    @SuppressWarnings({"rawtypes", "unchecked"}) GenericDocument.Builder b = new GenericDocument.Builder(out);
    b.setParentTypes(parents);
    return b.build();
  }
  /** a document with only the properties on the paths */
  static GenericDocument project(GenericDocument doc, List<String> paths) {
    @SuppressWarnings({"rawtypes", "unchecked"}) GenericDocument.Builder b = new GenericDocument.Builder(doc.getNamespace(), doc.getId(), doc.getSchemaType());
    b.setScore(doc.getScore()).setCreationTimestampMillis(doc.getCreationTimestampMillis()).setTtlMillis(doc.getTtlMillis());
    for (String name : doc.getPropertyNames()) {
      Object v = doc.getProperty(name);
      boolean whole = false;
      ArrayList<String> sub = new ArrayList<>();
      for (String p : paths) {
        if (p.equals(name)) whole = true;
        else if (p.startsWith(name + ".")) sub.add(p.substring(name.length() + 1));
      }
      if (!whole && sub.isEmpty()) continue;
      if (!whole && v instanceof GenericDocument[]) {
        GenericDocument[] in = (GenericDocument[]) v, out = new GenericDocument[in.length];
        for (int i = 0; i < in.length; i++) out[i] = project(in[i], sub);
        v = out;
      } else if (!whole) {
        continue;
      }
      setProperty(b, name, v);
    }
    return b.build();
  }
  @SuppressWarnings({"rawtypes", "unchecked"})
  static void setProperty(GenericDocument.Builder b, String name, Object v) {
    if (v instanceof String[]) b.setPropertyString(name, (String[]) v);
    else if (v instanceof long[]) b.setPropertyLong(name, (long[]) v);
    else if (v instanceof double[]) b.setPropertyDouble(name, (double[]) v);
    else if (v instanceof boolean[]) b.setPropertyBoolean(name, (boolean[]) v);
    else if (v instanceof byte[][]) b.setPropertyBytes(name, (byte[][]) v);
    else if (v instanceof GenericDocument[]) b.setPropertyDocument(name, (GenericDocument[]) v);
    else if (v instanceof EmbeddingVector[]) b.setPropertyEmbedding(name, (EmbeddingVector[]) v);
  }

  // ---------------------------------------------------------------- search

  /** a matched document */
  static final class Ranked {
    final Db db; final Doc doc; final AppSearchQuery.Match match;
    double score;
    final ArrayList<Double> informational = new ArrayList<>();
    List<Ranked> children = Collections.emptyList();
    Ranked(Db db, Doc doc, AppSearchQuery.Match match) { this.db = db; this.doc = doc; this.match = match; }
  }

  /** whether a schema type of a database may be searched by the caller */
  interface Visibility { boolean visible(Db db, String schemaType); }

  /** the documents of the databases matching the query and the spec, ranked, grouped and joined */
  List<Ranked> search(List<Db> sources, String query, SearchSpec spec, Visibility visibility) throws Failure {
    AppSearchQuery.Features f = AppSearchQuery.Features.of(spec);
    AppSearchQuery.Node q;
    AppSearchQuery.Ranking advanced = null;
    ArrayList<AppSearchQuery.Ranking> informational = new ArrayList<>();
    try {
      q = AppSearchQuery.parse(query, f);
      if (spec.getRankingStrategy() == SearchSpec.RANKING_STRATEGY_ADVANCED_RANKING_EXPRESSION) advanced = AppSearchQuery.parseRanking(spec.getAdvancedRankingExpression(), f);
      for (String e : spec.getInformationalRankingExpressions()) informational.add(AppSearchQuery.parseRanking(e, f));
    } catch (AppSearchQuery.QueryException e) {
      throw new Failure(AppSearchResult.RESULT_INVALID_ARGUMENT, e.getMessage());
    }
    List<Ranked> out = match(sources, q, spec, f, visibility);
    boolean relevance = spec.getRankingStrategy() == SearchSpec.RANKING_STRATEGY_RELEVANCE_SCORE || advanced != null && advanced.relevance;
    for (AppSearchQuery.Ranking r : informational) relevance |= r.relevance;
    Map<Ranked, Double> rel = relevance ? relevance(out, q, spec, f) : Collections.emptyMap();
    JoinSpec join = spec.getJoinSpec();
    if (join != null) joinChildren(out, sources, join, visibility);
    try {
      for (Ranked r : out) {
        AppSearchQuery.Signals s = signals(r, rel, spec);
        switch (spec.getRankingStrategy()) {
          case SearchSpec.RANKING_STRATEGY_DOCUMENT_SCORE: r.score = r.doc.doc.getScore(); break;
          case SearchSpec.RANKING_STRATEGY_CREATION_TIMESTAMP: r.score = r.doc.doc.getCreationTimestampMillis(); break;
          case SearchSpec.RANKING_STRATEGY_RELEVANCE_SCORE: r.score = s.relevanceScore; break;
          case SearchSpec.RANKING_STRATEGY_USAGE_COUNT: r.score = r.doc.usage[1]; break;
          case SearchSpec.RANKING_STRATEGY_USAGE_LAST_USED_TIMESTAMP: r.score = r.doc.lastUsed[1]; break;
          case SearchSpec.RANKING_STRATEGY_SYSTEM_USAGE_COUNT: r.score = r.doc.usage[2]; break;
          case SearchSpec.RANKING_STRATEGY_SYSTEM_USAGE_LAST_USED_TIMESTAMP: r.score = r.doc.lastUsed[2]; break;
          case SearchSpec.RANKING_STRATEGY_JOIN_AGGREGATE_SCORE: r.score = aggregate(join, r.children); break;
          case SearchSpec.RANKING_STRATEGY_ADVANCED_RANKING_EXPRESSION: r.score = advanced.expr.num(s); break;
          default: r.score = 0;
        }
        for (AppSearchQuery.Ranking i : informational) r.informational.add(i.expr.num(s));
      }
    } catch (AppSearchQuery.QueryException e) {
      throw new Failure(AppSearchResult.RESULT_INVALID_ARGUMENT, e.getMessage());
    }
    sort(out, spec);
    return group(out, spec);
  }

  /** the alive documents of the sources that pass the spec's filters and match the query */
  private List<Ranked> match(List<Db> sources, AppSearchQuery.Node q, SearchSpec spec, AppSearchQuery.Features f, Visibility visibility) {
    long now = System.currentTimeMillis();
    List<String> types = spec.getFilterSchemas(), namespaces = spec.getFilterNamespaces(), packages = spec.getFilterPackageNames();
    Map<String, List<String>> props = spec.getFilterProperties();
    ArrayList<Ranked> out = new ArrayList<>();
    for (Db db : sources) {
      if (!packages.isEmpty() && !packages.contains(db.pkg)) continue;
      for (Doc d : db.docs.values()) {
        if (!alive(d, now)) continue;
        String type = d.doc.getSchemaType();
        if (!namespaces.isEmpty() && !namespaces.contains(d.doc.getNamespace())) continue;
        if (!types.isEmpty() && !types.contains(type)) {
          boolean any = false;
          for (String a : db.ancestors(type)) if (types.contains(a)) { any = true; break; }
          if (!any) continue;
        }
        if (visibility != null && !visibility.visible(db, type)) continue;
        List<String> filter = props.get(type);
        if (filter == null) filter = props.get(SearchSpec.SCHEMA_TYPE_WILDCARD);
        final List<String> allowed = filter;
        final AppSearchIndex index = db.index(d);
        AppSearchQuery.Match m = AppSearchQuery.eval(q, new AppSearchQuery.Target() {
          @Override public AppSearchIndex index() { return index; }
          @Override public boolean searchable(String path) {
            if (allowed == null) return true;
            for (String a : allowed) if (path.equals(a) || path.startsWith(a + ".")) return true;
            return false;
          }
        }, f);
        if (m.ok) out.add(new Ranked(db, d, m));
      }
    }
    return out;
  }

  private static final double K1 = 1.2, B = 0.7;

  /** BM25F over each namespace's documents, with the spec's property weights (normalized to a maximum of 1) */
  private Map<Ranked, Double> relevance(List<Ranked> results, AppSearchQuery.Node q, SearchSpec spec, AppSearchQuery.Features f) {
    IdentityHashMap<Ranked, Double> out = new IdentityHashMap<>();
    ArrayList<AppSearchQuery.Term> terms = new ArrayList<>();
    AppSearchQuery.positiveTerms(q, terms);
    if (terms.isEmpty()) return out;
    Map<String, Map<String, Double>> weights = spec.getPropertyWeights();
    // corpus statistics per database and namespace
    HashMap<String, double[]> corpus = new HashMap<>();   // key -> {documents, total length}
    HashMap<String, Integer> containing = new HashMap<>();   // key + term -> documents with it
    long now = System.currentTimeMillis();
    HashSet<Db> seenDb = new HashSet<>();
    for (Ranked r : results) {
      if (!seenDb.add(r.db)) continue;
      for (Doc d : r.db.docs.values()) {
        if (!alive(d, now)) continue;
        String key = r.db.pkg + "/" + r.db.name + "/" + d.doc.getNamespace();
        AppSearchIndex x = r.db.index(d);
        double[] c = corpus.computeIfAbsent(key, k -> new double[2]);
        c[0]++;
        c[1] += x.hits.size();
        for (AppSearchQuery.Term t : terms) {
          for (AppSearchIndex.Hit h : x.hits) {
            if (termMatches(t, h, f)) { containing.merge(key + "\u0000" + t.term, 1, Integer::sum); break; }
          }
        }
      }
    }
    for (Ranked r : results) {
      String key = r.db.pkg + "/" + r.db.name + "/" + r.doc.doc.getNamespace();
      double[] c = corpus.get(key);
      AppSearchIndex x = r.db.index(r.doc);
      Map<String, Double> w = weights.get(r.doc.doc.getSchemaType());
      double max = 1;
      if (w != null) for (double v : w.values()) max = Math.max(max, v);
      double avg = c == null || c[0] == 0 ? 1 : Math.max(1, c[1] / c[0]);
      double len = x.hits.size();
      double score = 0;
      Set<AppSearchIndex.Hit> matched = Collections.newSetFromMap(new IdentityHashMap<>());
      matched.addAll(r.match.hits);
      for (AppSearchQuery.Term t : terms) {
        double tf = 0;
        for (AppSearchIndex.Hit h : x.hits) {
          if (!matched.contains(h) || !termMatches(t, h, f)) continue;
          Double pw = w == null ? null : w.get(h.path);
          tf += (pw == null ? 1 : pw) / max;
        }
        if (tf == 0) continue;
        int n = containing.getOrDefault(key + "\u0000" + t.term, 1);
        double docs = c == null ? 1 : c[0];
        double idf = Math.log(1 + (docs - n + 0.5) / (n + 0.5));
        score += idf * tf * (K1 + 1) / (tf + K1 * (1 - B + B * len / avg));
      }
      out.put(r, score);
    }
    return out;
  }
  static boolean termMatches(AppSearchQuery.Term t, AppSearchIndex.Hit h, AppSearchQuery.Features f) {
    return h.term.equals(t.term) || (t.prefix || f.termMatch == SearchSpec.TERM_MATCH_PREFIX) && h.prefixes && h.term.startsWith(t.term);
  }

  private AppSearchQuery.Signals signals(Ranked r, Map<Ranked, Double> rel, SearchSpec spec) {
    AppSearchQuery.Signals s = new AppSearchQuery.Signals();
    s.documentScore = r.doc.doc.getScore();
    s.creationTimestamp = r.doc.doc.getCreationTimestampMillis();
    Double v = rel.get(r);
    s.relevanceScore = v == null ? 0 : v;
    for (int t = 1; t <= 2; t++) { s.usageCount[t] = r.doc.usage[t]; s.usageLastUsed[t] = r.doc.lastUsed[t]; }
    ArrayList<Double> children = new ArrayList<>();
    for (Ranked c : r.children) children.add(c.score);
    s.childrenSignals = children;
    Map<String, Double> w = spec.getPropertyWeights().get(r.doc.doc.getSchemaType());
    double max = 1;
    if (w != null) for (double x : w.values()) max = Math.max(max, x);
    LinkedHashSet<String> sections = new LinkedHashSet<>();
    for (AppSearchIndex.Hit h : r.match.hits) sections.add(h.path);
    ArrayList<Double> pw = new ArrayList<>();
    for (String p : sections) { Double x = w == null ? null : w.get(p); pw.add((x == null ? 1 : x) / max); }
    s.propertyWeights = pw;
    s.semantic = r.match.semantic;
    return s;
  }

  private static double aggregate(JoinSpec join, List<Ranked> children) {
    if (join == null) return 0;
    switch (join.getAggregationScoringStrategy()) {
      case JoinSpec.AGGREGATION_SCORING_RESULT_COUNT: return children.size();
      case JoinSpec.AGGREGATION_SCORING_MIN_RANKING_SIGNAL: { double m = Double.POSITIVE_INFINITY; for (Ranked c : children) m = Math.min(m, c.score); return children.isEmpty() ? 0 : m; }
      case JoinSpec.AGGREGATION_SCORING_MAX_RANKING_SIGNAL: { double m = Double.NEGATIVE_INFINITY; for (Ranked c : children) m = Math.max(m, c.score); return children.isEmpty() ? 0 : m; }
      case JoinSpec.AGGREGATION_SCORING_SUM_RANKING_SIGNAL: { double m = 0; for (Ranked c : children) m += c.score; return m; }
      case JoinSpec.AGGREGATION_SCORING_AVG_RANKING_SIGNAL: { double m = 0; for (Ranked c : children) m += c.score; return children.isEmpty() ? 0 : m / children.size(); }
      default: return 0;
    }
  }

  /** each parent's children: the nested query's results whose joinable property holds the parent's qualified id */
  private void joinChildren(List<Ranked> parents, List<Db> sources, JoinSpec join, Visibility visibility) throws Failure {
    SearchSpec nested = join.getNestedSearchSpec();
    List<Ranked> children = search(sources, join.getNestedQuery(), nested, visibility);
    String path = join.getChildPropertyExpression();
    HashMap<String, ArrayList<Ranked>> byParent = new HashMap<>();
    for (Ranked c : children) {
      ArrayList<String> ids = c.db.index(c.doc).joinValues.get(path);
      if (ids == null) continue;
      for (String id : ids) byParent.computeIfAbsent(id, k -> new ArrayList<>()).add(c);
    }
    for (Ranked p : parents) {
      String id = DocumentIdUtil.createQualifiedId(p.db.pkg, p.db.name, p.doc.doc.getNamespace(), p.doc.doc.getId());
      List<Ranked> mine = byParent.get(id);
      p.children = mine == null ? Collections.emptyList() : mine;
    }
  }

  private static void sort(List<Ranked> out, SearchSpec spec) {
    boolean none = spec.getRankingStrategy() == SearchSpec.RANKING_STRATEGY_NONE;
    boolean asc = spec.getOrder() == SearchSpec.ORDER_ASCENDING;
    out.sort((a, b) -> {
      if (!none) {
        int c = Double.compare(a.score, b.score);
        if (c != 0) return asc ? c : -c;
      }
      return Long.compare(b.doc.id, a.doc.id);   // then the newest first
    });
  }

  private static List<Ranked> group(List<Ranked> out, SearchSpec spec) {
    int flags = spec.getResultGroupingTypeFlags(), limit = spec.getResultGroupingLimit();
    if (flags == 0) return out;
    HashMap<String, Integer> counts = new HashMap<>();
    ArrayList<Ranked> kept = new ArrayList<>();
    for (Ranked r : out) {
      StringBuilder k = new StringBuilder();
      if ((flags & SearchSpec.GROUPING_TYPE_PER_PACKAGE) != 0) k.append(r.db.pkg).append('\u0000');
      if ((flags & (SearchSpec.GROUPING_TYPE_PER_NAMESPACE | SearchSpec.GROUPING_TYPE_PER_SCHEMA)) != 0) k.append(r.db.pkg).append('/').append(r.db.name).append('\u0000');
      if ((flags & SearchSpec.GROUPING_TYPE_PER_NAMESPACE) != 0) k.append(r.doc.doc.getNamespace()).append('\u0000');
      if ((flags & SearchSpec.GROUPING_TYPE_PER_SCHEMA) != 0) k.append(r.doc.doc.getSchemaType());
      int c = counts.merge(k.toString(), 1, Integer::sum);
      if (c <= limit) kept.add(r);
    }
    return kept;
  }

  /** a result as the app gets it: projected, with snippets (when it is among the first snippeted) and its joined results */
  SearchResult result(Ranked r, SearchSpec spec, String query, boolean snippet) {
    SearchResult.Builder b = new SearchResult.Builder(r.db.pkg, r.db.name);
    b.setGenericDocument(output(r.db, r.doc.doc, spec.getProjections().isEmpty() ? null : spec.getProjections()));
    b.setRankingSignal(r.score);
    for (double i : r.informational) b.addInformationalRankingSignal(i);
    if (snippet && spec.getSnippetCount() > 0) {
      for (SearchResult.MatchInfo m : snippets(r, spec, query)) b.addMatchInfo(m);
    }
    JoinSpec join = spec.getJoinSpec();
    if (join != null) {
      int n = 0;
      for (Ranked c : r.children) {
        if (n >= join.getMaxJoinedResultCount()) break;
        b.addJoinedResult(result(c, join.getNestedSearchSpec(), join.getNestedQuery(), n < join.getNestedSearchSpec().getSnippetCount()));
        n++;
      }
    }
    return b.build();
  }

  /** the matches in the document's string values, per property (up to the spec's count each), with windows */
  private List<SearchResult.MatchInfo> snippets(Ranked r, SearchSpec spec, String query) {
    ArrayList<SearchResult.MatchInfo> out = new ArrayList<>();
    AppSearchQuery.Features f = AppSearchQuery.Features.of(spec);
    ArrayList<AppSearchQuery.Term> terms = new ArrayList<>();
    try {
      AppSearchQuery.positiveTerms(AppSearchQuery.parse(query, f), terms);
    } catch (AppSearchQuery.QueryException e) {
      return out;
    }
    Set<AppSearchIndex.Hit> matched = Collections.newSetFromMap(new IdentityHashMap<>());
    matched.addAll(r.match.hits);
    HashMap<String, Integer> perProperty = new HashMap<>();
    int window = spec.getMaxSnippetSize();
    for (AppSearchIndex.Hit h : r.db.index(r.doc).hits) {
      if (!matched.contains(h)) continue;
      int count = perProperty.getOrDefault(h.pathWithIndex, 0);
      if (count >= spec.getSnippetCountPerProperty()) continue;
      perProperty.put(h.pathWithIndex, count + 1);
      int sub = h.end - h.start;
      for (AppSearchQuery.Term t : terms) {
        if (h.term.equals(t.term)) { sub = h.end - h.start; break; }
        if (termMatches(t, h, f)) sub = Math.min(sub, t.term.length());
      }
      out.add(new SearchResult.MatchInfo.Builder(h.pathWithIndex)
          .setExactMatchRange(new SearchResult.MatchRange(h.start, h.end))
          .setSubmatchRange(new SearchResult.MatchRange(h.start, h.start + Math.min(sub, h.end - h.start)))
          .setSnippetRange(windowOf(h, window))
          .build());
    }
    return out;
  }
  /** a window of up to size characters around the match, on token boundaries (Icing's snippet window) */
  private static SearchResult.MatchRange windowOf(AppSearchIndex.Hit h, int size) {
    String text = h.text;
    int len = h.end - h.start;
    if (size <= 0) return new SearchResult.MatchRange(h.start, h.start);
    if (size <= len) return new SearchResult.MatchRange(h.start, h.end);
    int extra = size - len, before = extra / 2;
    int ws = h.start - before, we = h.end + (extra - before);
    if (ws < 0) { we -= ws; ws = 0; }
    if (we > text.length()) { ws = Math.max(0, ws - (we - text.length())); we = text.length(); }
    // shrunk to the whole tokens in it
    int s = h.start, e = h.end;
    for (int[] t : AppSearchIndex.words(text)) {
      if (t[0] >= ws && t[0] < s) s = t[0];
      if (t[1] <= we && t[1] > e) e = t[1];
    }
    return new SearchResult.MatchRange(s, e);
  }

  // ---------------------------------------------------------------- suggestions

  List<SearchSuggestionResult> suggest(Db db, String query, SearchSuggestionSpec spec) throws Failure {
    if (db == null || query == null || query.trim().isEmpty()) return new ArrayList<>();
    String head = "", last = query;
    int sp = query.lastIndexOf(' ');
    if (sp >= 0) { head = query.substring(0, sp + 1); last = query.substring(sp + 1); }
    String prefix = AppSearchIndex.normalize(last);
    AppSearchQuery.Node rest;
    AppSearchQuery.Features f = new AppSearchQuery.Features();
    f.listFilter = true;
    f.hasProperty = true;
    try {
      rest = AppSearchQuery.parse(head, f);
    } catch (AppSearchQuery.QueryException e) {
      throw new Failure(AppSearchResult.RESULT_INVALID_ARGUMENT, e.getMessage());
    }
    long now = System.currentTimeMillis();
    List<String> types = spec.getFilterSchemas(), namespaces = spec.getFilterNamespaces();
    Map<String, List<String>> ids = spec.getFilterDocumentIds(), props = spec.getFilterProperties();
    HashMap<String, int[]> found = new HashMap<>();   // term -> {documents, frequency}
    ArrayList<String> order = new ArrayList<>();
    for (Doc d : db.docs.values()) {
      if (!alive(d, now)) continue;
      String ns = d.doc.getNamespace();
      if (!namespaces.isEmpty() && !namespaces.contains(ns)) continue;
      if (!types.isEmpty() && !types.contains(d.doc.getSchemaType())) continue;
      List<String> idf = ids.get(ns);
      if (idf != null && !idf.isEmpty() && !idf.contains(d.doc.getId())) continue;
      AppSearchIndex x = db.index(d);
      List<String> allowed = props.get(d.doc.getSchemaType());
      AppSearchQuery.Target target = new AppSearchQuery.Target() {
        @Override public AppSearchIndex index() { return x; }
        @Override public boolean searchable(String path) {
          if (allowed == null) return true;
          for (String a : allowed) if (path.equals(a) || path.startsWith(a + ".")) return true;
          return false;
        }
      };
      if (!AppSearchQuery.eval(rest, target, f).ok) continue;
      HashSet<String> inDoc = new HashSet<>();
      for (AppSearchIndex.Hit h : x.hits) {
        if (!h.term.startsWith(prefix) || !target.searchable(h.path)) continue;
        int[] c = found.get(h.term);
        if (c == null) { c = new int[2]; found.put(h.term, c); order.add(h.term); }
        c[1]++;
        if (inDoc.add(h.term)) c[0]++;
      }
    }
    if (spec.getRankingStrategy() != SearchSuggestionSpec.SUGGESTION_RANKING_STRATEGY_NONE) {
      int k = spec.getRankingStrategy() == SearchSuggestionSpec.SUGGESTION_RANKING_STRATEGY_TERM_FREQUENCY ? 1 : 0;
      order.sort((a, b) -> found.get(b)[k] != found.get(a)[k] ? found.get(b)[k] - found.get(a)[k] : a.compareTo(b));
    }
    ArrayList<SearchSuggestionResult> out = new ArrayList<>();
    for (String t : order) {
      if (out.size() >= spec.getMaximumResultCount()) break;
      out.add(new SearchSuggestionResult.Builder().setSuggestedResult(head + t).build());
    }
    return out;
  }

  // ---------------------------------------------------------------- persistence

  private void changed(String pkg) { dirty.add(pkg); }

  private File fileOf(String pkg) { return new File(dir, pkg + ".store"); }

  private void load(String pkg) {
    if (!loaded.add(pkg)) return;
    File f = fileOf(pkg);
    if (!f.exists()) return;
    Parcel p = Parcel.obtain();
    try (FileInputStream in = new FileInputStream(f)) {
      byte[] bytes = in.readAllBytes();
      p.unmarshall(bytes, 0, bytes.length);
      p.setDataPosition(0);
      if (p.readInt() != 1) return;
      int n = p.readInt();
      for (int i = 0; i < n; i++) {
        Db db = new Db(pkg, p.readString());
        db.version = p.readInt();
        for (AppSearchSchema s : p.createTypedArrayList(AppSearchSchema.CREATOR)) db.schemas.put(s.getSchemaType(), s);
        for (InternalVisibilityConfig v : p.createTypedArrayList(InternalVisibilityConfig.CREATOR)) db.visibility.put(v.getSchemaType(), v);
        int docs = p.readInt();
        for (int k = 0; k < docs; k++) {
          GenericDocument doc = new GenericDocument(GenericDocumentParcel.CREATOR.createFromParcel(p));
          Doc d = new Doc(doc, nextId++);
          for (int t = 1; t <= 2; t++) { d.usage[t] = p.readInt(); d.lastUsed[t] = p.readLong(); }
          db.docs.put(Db.key(doc.getNamespace(), doc.getId()), d);
        }
        dbs.put(pkg + "/" + db.name, db);
      }
    } catch (IOException | RuntimeException e) {
      android.util.Log.w(TAG, "Unable to read the AppSearch data of " + pkg, e);
    } finally {
      p.recycle();
    }
  }

  /** writes the packages with changes */
  void save() {
    for (String pkg : new ArrayList<>(dirty)) {
      dirty.remove(pkg);
      List<Db> mine = databasesOf(pkg);
      File f = fileOf(pkg);
      if (mine.isEmpty()) { if (f.exists() && !f.delete()) android.util.Log.w(TAG, "Unable to delete " + f); continue; }
      Parcel p = Parcel.obtain();
      try {
        p.writeInt(1);
        p.writeInt(mine.size());
        long now = System.currentTimeMillis();
        for (Db db : mine) {
          p.writeString(db.name);
          p.writeInt(db.version);
          p.writeTypedList(new ArrayList<>(db.schemas.values()));
          p.writeTypedList(new ArrayList<>(db.visibility.values()));
          ArrayList<Doc> docs = new ArrayList<>();
          for (Doc d : db.docs.values()) if (alive(d, now)) docs.add(d);
          p.writeInt(docs.size());
          for (Doc d : docs) {
            d.doc.getDocumentParcel().writeToParcel(p, 0);
            for (int t = 1; t <= 2; t++) { p.writeInt(d.usage[t]); p.writeLong(d.lastUsed[t]); }
          }
        }
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("can't create " + dir);
        try (FileOutputStream out = new FileOutputStream(f)) { out.write(p.marshall()); }
      } catch (IOException | RuntimeException e) {
        android.util.Log.w(TAG, "Unable to write the AppSearch data of " + pkg, e);
      } finally {
        p.recycle();
      }
    }
  }

  static <T> T nonNull(T t) { return Objects.requireNonNull(t); }
}
