package com.a2w.jnitest;

import android.app.appsearch.AppSearchBatchResult;
import android.app.appsearch.AppSearchManager;
import android.app.appsearch.AppSearchResult;
import android.app.appsearch.AppSearchSchema;
import android.app.appsearch.AppSearchSchema.DocumentPropertyConfig;
import android.app.appsearch.AppSearchSchema.LongPropertyConfig;
import android.app.appsearch.AppSearchSchema.PropertyConfig;
import android.app.appsearch.AppSearchSchema.StringPropertyConfig;
import android.app.appsearch.AppSearchSession;
import android.app.appsearch.BatchResultCallback;
import android.app.appsearch.GenericDocument;
import android.app.appsearch.GetByDocumentIdRequest;
import android.app.appsearch.GlobalSearchSession;
import android.app.appsearch.Migrator;
import android.app.appsearch.PutDocumentsRequest;
import android.app.appsearch.RemoveByDocumentIdRequest;
import android.app.appsearch.ReportUsageRequest;
import android.app.appsearch.SearchResult;
import android.app.appsearch.SearchResults;
import android.app.appsearch.SearchSpec;
import android.app.appsearch.SearchSuggestionResult;
import android.app.appsearch.SearchSuggestionSpec;
import android.app.appsearch.SetSchemaRequest;
import android.app.appsearch.SetSchemaResponse;
import android.app.appsearch.StorageInfo;
import android.app.appsearch.observer.DocumentChangeInfo;
import android.app.appsearch.observer.ObserverCallback;
import android.app.appsearch.observer.ObserverSpec;
import android.app.appsearch.observer.SchemaChangeInfo;
import android.os.Handler;
import android.os.Looper;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * AppSearch: schemas (compatibility, forced and migrated changes), documents (validation, get, remove,
 * usage), the query language (prefixes, restricts, OR, NOT, numbers), ranking, snippets, projections, grouping,
 * paging, suggestions, storage info, observers and global search.
 */
final class AppSearchChecks {
  private AppSearchChecks() {}
  static final String TITLE = "AppSearch";
  static final Executor DIRECT = Runnable::run;

  /** a callback's value, waited for */
  static final class Box<T> implements Consumer<T> {
    final CountDownLatch latch = new CountDownLatch(1);
    T value;
    @Override public void accept(T t) { value = t; latch.countDown(); }
    T get() throws InterruptedException {
      if (!latch.await(20, TimeUnit.SECONDS)) throw new IllegalStateException("no callback");
      return value;
    }
  }
  static final class Batch<K, V> implements BatchResultCallback<K, V> {
    final Box<AppSearchBatchResult<K, V>> box = new Box<>();
    @Override public void onResult(AppSearchBatchResult<K, V> result) { box.accept(result); }
    @Override public void onSystemError(Throwable t) { box.accept(null); }
  }

  static void run(final MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean pass;
      try {
        pass = checks(t, b);
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "appsearch", e);
        b.append(' ').append(e);
        pass = false;
      }
      final boolean ok = pass;
      new Handler(Looper.getMainLooper()).post(() -> t.check(TITLE + ": schemas, documents, queries, ranking, snippets, paging, observers", ok, b.toString()));
    }).start();
  }

  static AppSearchSchema emailSchema(boolean withBody) {
    AppSearchSchema.Builder e = new AppSearchSchema.Builder("Email")
        .addProperty(new StringPropertyConfig.Builder("subject").setCardinality(PropertyConfig.CARDINALITY_OPTIONAL)
            .setIndexingType(StringPropertyConfig.INDEXING_TYPE_PREFIXES).setTokenizerType(StringPropertyConfig.TOKENIZER_TYPE_PLAIN).build());
    if (withBody) {
      e.addProperty(new StringPropertyConfig.Builder("body").setCardinality(PropertyConfig.CARDINALITY_OPTIONAL)
          .setIndexingType(StringPropertyConfig.INDEXING_TYPE_EXACT_TERMS).setTokenizerType(StringPropertyConfig.TOKENIZER_TYPE_PLAIN).build());
    }
    return e.addProperty(new DocumentPropertyConfig.Builder("sender", "Person").setCardinality(PropertyConfig.CARDINALITY_OPTIONAL)
            .setShouldIndexNestedProperties(true).build())
        .addProperty(new LongPropertyConfig.Builder("size").setCardinality(PropertyConfig.CARDINALITY_OPTIONAL)
            .setIndexingType(LongPropertyConfig.INDEXING_TYPE_RANGE).build())
        .addProperty(new StringPropertyConfig.Builder("tags").setCardinality(PropertyConfig.CARDINALITY_REPEATED)
            .setIndexingType(StringPropertyConfig.INDEXING_TYPE_EXACT_TERMS).setTokenizerType(StringPropertyConfig.TOKENIZER_TYPE_VERBATIM).build())
        .build();
  }
  static final AppSearchSchema PERSON = new AppSearchSchema.Builder("Person")
      .addProperty(new StringPropertyConfig.Builder("name").setCardinality(PropertyConfig.CARDINALITY_OPTIONAL)
          .setIndexingType(StringPropertyConfig.INDEXING_TYPE_PREFIXES).setTokenizerType(StringPropertyConfig.TOKENIZER_TYPE_PLAIN).build())
      .build();

  static GenericDocument email(String ns, String id, String subject, String body, String sender, long size, int score) {
    return new GenericDocument.Builder<>(ns, id, "Email").setScore(score).setCreationTimestampMillis(1000L * score)
        .setPropertyString("subject", subject).setPropertyString("body", body).setPropertyLong("size", size)
        .setPropertyDocument("sender", new GenericDocument.Builder<>(ns, id + "-p", "Person").setPropertyString("name", sender).build())
        .setPropertyString("tags", "red tag", "blue")
        .build();
  }

  /** a search's results, every page */
  static List<SearchResult> all(SearchResults r) throws InterruptedException {
    ArrayList<SearchResult> out = new ArrayList<>();
    while (true) {
      Box<AppSearchResult<List<SearchResult>>> p = new Box<>();
      r.getNextPage(DIRECT, p);
      AppSearchResult<List<SearchResult>> page = p.get();
      if (!page.isSuccess()) throw new IllegalStateException(page.getErrorMessage());
      if (page.getResultValue().isEmpty()) break;
      out.addAll(page.getResultValue());
    }
    r.close();
    return out;
  }
  static String ids(List<SearchResult> rs) {
    StringBuilder sb = new StringBuilder();
    for (SearchResult r : rs) sb.append(sb.length() > 0 ? "," : "").append(r.getGenericDocument().getId());
    return sb.toString();
  }
  static String q(AppSearchSession s, String query, SearchSpec spec) throws InterruptedException { return ids(all(s.search(query, spec))); }

  static boolean checks(MainActivity t, StringBuilder b) throws Exception {
    AppSearchManager m = t.getSystemService(AppSearchManager.class);
    Box<AppSearchResult<AppSearchSession>> sb = new Box<>();
    m.createSearchSession(new AppSearchManager.SearchContext.Builder("mail").build(), DIRECT, sb);
    AppSearchSession s = sb.get().getResultValue();

    // ---- an observer of the app's own documents
    Box<AppSearchResult<GlobalSearchSession>> gb = new Box<>();
    m.createGlobalSearchSession(DIRECT, gb);
    GlobalSearchSession g = gb.get().getResultValue();
    final List<String> seen = Collections.synchronizedList(new ArrayList<>());
    g.registerObserverCallback(t.getPackageName(), new ObserverSpec.Builder().addFilterSchemas("Email").build(), DIRECT, new ObserverCallback() {
      @Override public void onSchemaChanged(SchemaChangeInfo info) { seen.add("schema:" + new java.util.TreeSet<>(info.getChangedSchemaNames())); }
      @Override public void onDocumentChanged(DocumentChangeInfo info) { seen.add("docs:" + info.getNamespace() + ":" + new java.util.TreeSet<>(info.getChangedDocumentIds())); }
    });

    // ---- schema, documents
    Box<AppSearchResult<SetSchemaResponse>> set = new Box<>();
    s.setSchema(new SetSchemaRequest.Builder().addSchemas(emailSchema(true), PERSON).setForceOverride(true).setVersion(1).build(), DIRECT, DIRECT, set);
    boolean schema = set.get().isSuccess();
    Batch<String, Void> put = new Batch<>();
    s.put(new PutDocumentsRequest.Builder().addGenericDocuments(
        email("inbox", "e1", "Hello world", "first message about cats", "Alice Smith", 120, 5),
        email("inbox", "e2", "Holiday plans", "cats and dogs", "Bob", 4000, 10),
        email("archive", "e3", "World news", "nothing here", "Carol", 50, 1),
        new GenericDocument.Builder<>("inbox", "bad", "Unknown").build(),
        new GenericDocument.Builder<>("inbox", "bad2", "Email").setPropertyLong("subject", 3).build()).build(), DIRECT, put);
    AppSearchBatchResult<String, Void> pr = put.box.get();
    boolean puts = pr.getSuccesses().keySet().equals(new HashSet<>(Arrays.asList("e1", "e2", "e3")))
        && pr.getFailures().get("bad").getResultCode() == AppSearchResult.RESULT_NOT_FOUND
        && pr.getFailures().get("bad2").getResultCode() == AppSearchResult.RESULT_INVALID_ARGUMENT;
    b.append("schema:").append(schema).append(" puts:").append(puts).append(' ');

    Batch<String, GenericDocument> get = new Batch<>();
    s.getByDocumentId(new GetByDocumentIdRequest.Builder("inbox").addIds("e1", "nope").addProjection("Email", Arrays.asList("subject", "sender.name")).build(), DIRECT, get);
    AppSearchBatchResult<String, GenericDocument> gr = get.box.get();
    GenericDocument e1 = gr.getSuccesses().get("e1");
    boolean gets = e1 != null && "Hello world".equals(e1.getPropertyString("subject")) && e1.getProperty("body") == null
        && "Alice Smith".equals(e1.getPropertyString("sender.name")) && gr.getFailures().get("nope").getResultCode() == AppSearchResult.RESULT_NOT_FOUND;
    b.append("get:").append(gets).append(' ');

    // ---- queries
    SearchSpec byScore = new SearchSpec.Builder().setRankingStrategy(SearchSpec.RANKING_STRATEGY_DOCUMENT_SCORE).build();
    SearchSpec exact = new SearchSpec.Builder().setTermMatch(SearchSpec.TERM_MATCH_EXACT_ONLY).setRankingStrategy(SearchSpec.RANKING_STRATEGY_DOCUMENT_SCORE).build();
    SearchSpec numeric = new SearchSpec.Builder().setNumericSearchEnabled(true).setRankingStrategy(SearchSpec.RANKING_STRATEGY_DOCUMENT_SCORE).build();
    String[][] cases = {
        {"hel", "e1"}, {"cats", "e2,e1"}, {"subject:world", "e1,e3"}, {"cats -dogs", "e1"}, {"cats OR news", "e2,e1,e3"},
        {"sender.name:ali", "e1"}, {"\"red tag\"", "e2,e1,e3"}, {"wor* AND (news OR hello)", "e1,e3"}, {"NOT cats", "e3"},
    };
    StringBuilder qs = new StringBuilder();
    boolean queries = true;
    for (String[] c : cases) {
      String got = q(s, c[0], byScore);
      if (!got.equals(c[1])) { queries = false; qs.append(c[0]).append("=>").append(got).append(';'); }
    }
    String hol = q(s, "hol", exact), big = q(s, "size > 100", numeric);
    queries &= hol.isEmpty() && big.equals("e2,e1");
    SearchResults bad = s.search("size > 100", byScore);   // numbers without NUMERIC_SEARCH
    Box<AppSearchResult<List<SearchResult>>> badPage = new Box<>();
    bad.getNextPage(DIRECT, badPage);
    queries &= badPage.get().getResultCode() == AppSearchResult.RESULT_INVALID_ARGUMENT;
    bad.close();
    b.append("queries:").append(queries).append(' ').append(qs).append("hol=").append(hol).append(" big=").append(big).append(' ');

    // ---- ranking, snippets, projection, filters, grouping, paging
    List<SearchResult> rel = all(s.search("cats", new SearchSpec.Builder().setRankingStrategy(SearchSpec.RANKING_STRATEGY_RELEVANCE_SCORE).build()));
    List<SearchResult> adv = all(s.search("", new SearchSpec.Builder().setRankingStrategy("this.documentScore() * 2 + 1").build()));
    List<SearchResult> snip = all(s.search("cats", new SearchSpec.Builder().setRankingStrategy(SearchSpec.RANKING_STRATEGY_DOCUMENT_SCORE)
        .setSnippetCount(1).setSnippetCountPerProperty(2).setMaxSnippetSize(10).build()));
    List<SearchResult> projected = all(s.search("cats", new SearchSpec.Builder().setRankingStrategy(SearchSpec.RANKING_STRATEGY_DOCUMENT_SCORE)
        .addProjection("Email", Collections.singletonList("subject")).build()));
    SearchResult.MatchInfo mi = snip.get(0).getMatchInfos().isEmpty() ? null : snip.get(0).getMatchInfos().get(0);
    boolean ranking = rel.size() == 2 && rel.get(0).getRankingSignal() > 0 && adv.size() == 3 && adv.get(0).getRankingSignal() == 21
        && "e2".equals(adv.get(0).getGenericDocument().getId());
    boolean snippets = mi != null && "body".equals(mi.getPropertyPath()) && "cats".equals(mi.getExactMatch().toString())
        && mi.getExactMatchRange().getStart() == 0 && mi.getSnippet().toString().startsWith("cats") && snip.get(1).getMatchInfos().isEmpty()
        && projected.get(0).getGenericDocument().getProperty("body") == null && "Holiday plans".equals(projected.get(0).getGenericDocument().getPropertyString("subject"));
    String ns = q(s, "", new SearchSpec.Builder().addFilterNamespaces("archive").build());
    String grouped = q(s, "", new SearchSpec.Builder().setRankingStrategy(SearchSpec.RANKING_STRATEGY_DOCUMENT_SCORE)
        .setResultGrouping(SearchSpec.GROUPING_TYPE_PER_NAMESPACE, 1).build());
    List<SearchResult> paged = all(s.search("", new SearchSpec.Builder().setResultCountPerPage(1).setRankingStrategy(SearchSpec.RANKING_STRATEGY_CREATION_TIMESTAMP)
        .setOrder(SearchSpec.ORDER_ASCENDING).build()));
    boolean shaping = ns.equals("e3") && grouped.equals("e2,e3") && ids(paged).equals("e3,e1,e2");
    b.append("ranking:").append(ranking).append(" snippets:").append(snippets).append(" shaping:").append(shaping).append(" grouped=").append(grouped)
        .append(" paged=").append(ids(paged)).append(' ');
    if (mi != null) b.append("snippet=").append(mi.getSnippet()).append(' ');

    // ---- usage, suggestions, namespaces
    Box<AppSearchResult<Void>> use = new Box<>();
    s.reportUsage(new ReportUsageRequest.Builder("archive", "e3").setUsageTimestampMillis(5000).build(), DIRECT, use);
    boolean usage = use.get().isSuccess() && q(s, "", new SearchSpec.Builder().setRankingStrategy(SearchSpec.RANKING_STRATEGY_USAGE_COUNT).build()).startsWith("e3");
    Box<AppSearchResult<List<SearchSuggestionResult>>> sug = new Box<>();
    s.searchSuggestion("ca", new SearchSuggestionSpec.Builder(5).build(), DIRECT, sug);
    List<SearchSuggestionResult> sr = sug.get().getResultValue();
    Box<AppSearchResult<Set<String>>> nsb = new Box<>();
    s.getNamespaces(DIRECT, nsb);
    boolean misc = usage && sr != null && !sr.isEmpty() && "cats".equals(sr.get(0).getSuggestedResult())
        && nsb.get().getResultValue().equals(new HashSet<>(Arrays.asList("inbox", "archive")));
    b.append("misc:").append(misc).append(' ');

    // ---- global search, removal, storage
    List<SearchResult> global = all(g.search("hello", new SearchSpec.Builder().build()));
    boolean globalOk = global.size() == 1 && global.get(0).getPackageName().equals(t.getPackageName()) && "mail".equals(global.get(0).getDatabaseName());
    Batch<String, Void> rm = new Batch<>();
    s.remove(new RemoveByDocumentIdRequest.Builder("archive").addIds("e3", "e9").build(), DIRECT, rm);
    AppSearchBatchResult<String, Void> rmr = rm.box.get();
    Box<AppSearchResult<Void>> rq = new Box<>();
    s.remove("dogs", new SearchSpec.Builder().build(), DIRECT, rq);
    boolean removal = rmr.getSuccesses().containsKey("e3") && rmr.getFailures().containsKey("e9") && rq.get().isSuccess() && q(s, "", byScore).equals("e1");
    Box<AppSearchResult<StorageInfo>> st = new Box<>();
    s.getStorageInfo(DIRECT, st);
    StorageInfo info = st.get().getResultValue();
    boolean storage = info.getAliveDocumentsCount() == 1 && info.getAliveNamespacesCount() == 1 && info.getSizeBytes() > 0;
    b.append("global:").append(globalOk).append(" removal:").append(removal).append(" storage:").append(storage).append(' ');

    // ---- schema changes: incompatible, then migrated
    Box<AppSearchResult<SetSchemaResponse>> inc = new Box<>();
    s.setSchema(new SetSchemaRequest.Builder().addSchemas(emailSchema(false), PERSON).setVersion(1).build(), DIRECT, DIRECT, inc);
    boolean incompatible = inc.get().getResultCode() == AppSearchResult.RESULT_INVALID_SCHEMA;
    Box<AppSearchResult<SetSchemaResponse>> mig = new Box<>();
    s.setSchema(new SetSchemaRequest.Builder().addSchemas(emailSchema(false), PERSON).setVersion(2).setMigrator("Email", new Migrator() {
      @Override public boolean shouldMigrate(int currentVersion, int finalVersion) { return currentVersion != finalVersion; }
      @Override public GenericDocument onUpgrade(int currentVersion, int finalVersion, GenericDocument document) {
        return new GenericDocument.Builder<>(document.getNamespace(), document.getId(), "Email")
            .setPropertyString("subject", "migrated " + document.getPropertyString("body")).build();
      }
      @Override public GenericDocument onDowngrade(int currentVersion, int finalVersion, GenericDocument document) { return document; }
    }).build(), DIRECT, DIRECT, mig);
    AppSearchResult<SetSchemaResponse> mr = mig.get();
    List<SearchResult> after = all(s.search("migrated", new SearchSpec.Builder().build()));
    boolean migration = mr.isSuccess() && mr.getResultValue().getMigratedTypes().contains("Email") && after.size() == 1
        && "migrated first message about cats".equals(after.get(0).getGenericDocument().getPropertyString("subject"));
    b.append("incompatible:").append(incompatible).append(" migration:").append(migration).append(' ');
    if (!mr.isSuccess()) b.append(mr.getErrorMessage()).append(' ');

    // the observer heard of the schema and the documents (posted to it)
    Thread.sleep(300);
    String heard = seen.toString();
    boolean observed = heard.contains("schema:[Email]") && heard.contains("docs:inbox:[e1, e2]") && heard.contains("docs:archive:[e3]");
    b.append("observed:").append(observed).append(' ').append(heard).append(' ');
    s.close();
    g.close();
    return schema && puts && gets && queries && ranking && snippets && shaping && misc && globalOk && removal && storage && incompatible && migration && observed;
  }
}
