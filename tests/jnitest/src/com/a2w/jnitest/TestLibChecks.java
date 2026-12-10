package com.a2w.jnitest;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.test.ProviderTestCase2;
import android.test.RenamingDelegatingContext;
import android.test.mock.MockContentProvider;
import android.test.mock.MockContentResolver;
import android.test.mock.MockContext;
import android.test.mock.MockPackageManager;
import android.test.suitebuilder.TestSuiteBuilder;
import junit.framework.TestResult;
import junit.framework.TestSuite;

/** The android.test libraries: mock resolvers and providers, mocks that refuse, renamed contexts, provider test cases, suite building. */
@SuppressWarnings("deprecation")
final class TestLibChecks {
  private TestLibChecks() {}

  static void run(MainActivity t) {
    t.runOnUiThread(() -> {
      StringBuilder b = new StringBuilder();
      boolean pass;
      try {
        pass = checks(t, b);
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "test libs", e);
        b.append(' ').append(e);
        pass = false;
      }
      t.check("android.test libraries: mock resolver and providers, mocks, renamed contexts, ProviderTestCase2, TestSuiteBuilder", pass, b.toString());
    });
  }

  /** a provider with one row */
  public static class RowProvider extends MockContentProvider {
    public RowProvider() { super(); }
    @Override public boolean onCreate() { return true; }
    @Override public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
      MatrixCursor c = new MatrixCursor(new String[] {"name"});
      c.addRow(new Object[] {"row:" + uri.getLastPathSegment()});
      return c;
    }
    @Override public void attachInfo(android.content.Context context, android.content.pm.ProviderInfo info) {}
  }

  /** a provider test case over RowProvider */
  public static class RowProviderTest extends ProviderTestCase2<RowProvider> {
    public RowProviderTest() { super(RowProvider.class, "com.a2w.rows"); }
    void up() throws Exception { setUp(); }
    void down() throws Exception { tearDown(); }
  }

  static boolean checks(final MainActivity t, StringBuilder b) throws Exception {
    // ---- a mock resolver routes its authorities to the providers added; notifications go nowhere
    MockContentResolver r = new MockContentResolver(t);
    r.addProvider("com.a2w.rows", new RowProvider());
    Cursor c = r.query(Uri.parse("content://com.a2w.rows/item/7"), null, null, null, null);
    boolean resolver = c != null && c.moveToFirst() && "row:7".equals(c.getString(0)) && r.query(Uri.parse("content://nobody/x"), null, null, null, null) == null;
    if (c != null) c.close();
    boolean refused = false;
    try { new RowProvider().insert(Uri.parse("content://com.a2w.rows/x"), new ContentValues()); } catch (UnsupportedOperationException e) { refused = true; }
    b.append(" resolver:").append(resolver).append(refused);

    // ---- mocks refuse everything
    int refusals = 0;
    try { new MockContext().getPackageName(); } catch (UnsupportedOperationException e) { refusals++; }
    try { new MockPackageManager().getPackageInfo("x", 0); } catch (UnsupportedOperationException e) { refusals++; }
    try { new MockContext().getPackageCodePath(); } catch (UnsupportedOperationException e) { refusals++; }
    b.append(" mocks:").append(refusals);

    // ---- a renamed context: files and databases under a prefix
    RenamingDelegatingContext rc = new RenamingDelegatingContext(t, "rdc.");
    SQLiteDatabase db = rc.openOrCreateDatabase("renamed.db", 0, null);
    db.close();
    java.io.FileOutputStream out = rc.openFileOutput("note.txt", 0);
    out.write(1);
    out.close();
    boolean renamed = "rdc.".equals(rc.getDatabasePrefix()) && t.getDatabasePath("rdc.renamed.db").exists()
        && new java.io.File(t.getFilesDir(), "rdc.note.txt").exists() && java.util.Arrays.asList(rc.fileList()).contains("note.txt")
        && rc.deleteDatabase("renamed.db") && rc.deleteFile("note.txt");
    b.append(" renamed:").append(renamed);

    // ---- a provider test case: an isolated context, a mock resolver with the provider
    RowProviderTest pt = new RowProviderTest();
    pt.setContext(t);
    pt.up();
    Cursor pc = pt.getMockContentResolver().query(Uri.parse("content://com.a2w.rows/item/9"), null, null, null, null);
    boolean providerCase = pt.getProvider() != null && pc != null && pc.moveToFirst() && "row:9".equals(pc.getString(0))
        && pt.getMockContext() != null;
    if (pc != null) pc.close();
    pt.down();
    b.append(" providerCase:").append(providerCase);

    // ---- a suite of the package's test cases, run
    TestSuite suite = new TestSuiteBuilder(com.a2w.jnitest.suite.SampleTest.class).includePackages("com.a2w.jnitest.suite").build();
    TestResult result = new TestResult();
    suite.run(result);
    boolean built = suite.countTestCases() == 2 && result.runCount() == 2 && result.failureCount() == 1;
    if (!built) {   // (what the suite builder relies on)
      Class<?> sc = Class.forName("com.a2w.jnitest.suite.SampleTest");
      boolean listed = false;
      for (java.util.Enumeration<String> e = new dalvik.system.DexFile(t.getPackageCodePath()).entries(); e.hasMoreElements(); ) {
        if ("com.a2w.jnitest.suite.SampleTest".equals(e.nextElement())) listed = true;
      }
      int tests = 0;
      for (java.lang.reflect.Method m : sc.getMethods()) if (m.getName().startsWith("test")) tests++;
      b.append(" [dot:").append(new java.io.File(".").exists()).append(" listed:").append(listed).append(" ctors:")
          .append(sc.getConstructors().length).append(" public:").append(java.lang.reflect.Modifier.isPublic(sc.getModifiers()))
          .append(" tests:").append(tests).append(']');
    }
    b.append(" suite:").append(built).append(' ').append(suite.countTestCases()).append('/').append(result.runCount()).append('/').append(result.failureCount());
    return resolver && refused && refusals == 3 && renamed && providerCase && built;
  }
}
