package com.a2w.jnitest.suite;

import junit.framework.TestCase;

/** A JUnit 3 test case for TestSuiteBuilder: two tests, one of them failing. */
public class SampleTest extends TestCase {
  public void testPasses() { assertEquals(4, 2 + 2); }
  public void testFails() { assertEquals("expected", "actual"); }
}
