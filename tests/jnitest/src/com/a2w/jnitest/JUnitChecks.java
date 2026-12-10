package com.a2w.jnitest;

import junit.framework.TestCase;
import junit.framework.TestFailure;
import junit.framework.TestResult;
import junit.framework.TestSuite;

/** JUnit 3 on the page: a suite made from a TestCase class, run with results; android.test's MoreAsserts. */
final class JUnitChecks {
  private JUnitChecks() {}
  /** a test case with a passing, a failing and an erroring test */
  public static class SampleTest extends TestCase {
    int setUps;
    @Override protected void setUp() { setUps++; }
    public void testPass() { assertEquals(2, 1 + 1); assertTrue(setUps == 1); }
    public void testFail() { assertEquals("abcdef", "abXdef"); }
    public void testError() { throw new IllegalStateException("boom"); }
    public void helper() {}
  }
  static void run(MainActivity t) {
    try {
      TestSuite suite = new TestSuite(SampleTest.class);
      TestResult result = new TestResult();
      suite.run(result);
      String failure = result.failures().hasMoreElements() ? result.failures().nextElement().exceptionMessage() : "";
      TestFailure error = result.errors().hasMoreElements() ? result.errors().nextElement() : null;
      boolean moreAsserts = true;
      try { android.test.MoreAsserts.assertContentsInOrder(java.util.Arrays.asList(1, 2, 3), 1, 3, 2); moreAsserts = false; }
      catch (junit.framework.AssertionFailedError e) { /* expected */ }
      android.test.MoreAsserts.assertMatchesRegex("a+b", "aaab");
      String got = suite.testCount() + " " + result.runCount() + " " + result.failureCount() + " " + result.errorCount() + " " + failure + " "
          + (error != null ? error.thrownException().getMessage() : "-");
      t.check("JUnit 3: TestSuite from a TestCase class, TestResult failures and errors, ComparisonFailure, MoreAsserts",
          suite.testCount() == 3 && result.runCount() == 3 && result.failureCount() == 1 && result.errorCount() == 1
              && "expected:<ab[c]def> but was:<ab[X]def>".equals(failure) && error != null && "boom".equals(error.thrownException().getMessage())
              && moreAsserts && !result.wasSuccessful(), got);
    } catch (Throwable e) { t.check("JUnit 3", false, String.valueOf(e)); android.util.Log.e("JNITEST", "junit", e); }
  }
}
