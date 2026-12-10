package junit.textui;

import java.io.PrintStream;
import java.text.NumberFormat;
import java.util.Enumeration;
import junit.framework.AssertionFailedError;
import junit.framework.Test;
import junit.framework.TestFailure;
import junit.framework.TestListener;
import junit.framework.TestResult;

/**
 * The text runner's result printer (the runtime's: InstrumentationTestRunner reports with one): a dot per test, "E"
 * for an error and "F" for a failure as they happen, then the time, the errors and failures with their traces, and
 * "OK (n tests)" or the counts.
 */
public class ResultPrinter implements TestListener {
  private final PrintStream fWriter;
  private int fColumn = 0;

  public ResultPrinter(PrintStream writer) { fWriter = writer; }

  /** the whole report of a run */
  synchronized void print(TestResult result, long runTime) {
    printHeader(runTime);
    printErrors(result);
    printFailures(result);
    printFooter(result);
  }
  void printWaitPrompt() {
    getWriter().println();
    getWriter().println("<RETURN> to continue");
  }

  protected void printHeader(long runTime) {
    getWriter().println();
    getWriter().println("Time: " + elapsedTimeAsString(runTime));
  }
  protected void printErrors(TestResult result) { printDefects(result.errors(), result.errorCount(), "error"); }
  protected void printFailures(TestResult result) { printDefects(result.failures(), result.failureCount(), "failure"); }
  protected void printDefects(Enumeration<TestFailure> booBoos, int count, String type) {
    if (count == 0) return;
    getWriter().println("There " + (count == 1 ? "was " : "were ") + count + " " + type + (count == 1 ? "" : "s") + ":");
    for (int i = 1; booBoos.hasMoreElements(); i++) printDefect(booBoos.nextElement(), i);
  }
  public void printDefect(TestFailure booBoo, int count) {
    printDefectHeader(booBoo, count);
    printDefectTrace(booBoo);
  }
  protected void printDefectHeader(TestFailure booBoo, int count) { getWriter().print(count + ") " + booBoo.failedTest()); }
  protected void printDefectTrace(TestFailure booBoo) { getWriter().print(junit.runner.BaseTestRunner.getFilteredTrace(booBoo.trace())); }
  protected void printFooter(TestResult result) {
    if (result.wasSuccessful()) {
      getWriter().println();
      getWriter().print("OK");
      getWriter().println(" (" + result.runCount() + " test" + (result.runCount() == 1 ? "" : "s") + ")");
    } else {
      getWriter().println();
      getWriter().println("FAILURES!!!");
      getWriter().println("Tests run: " + result.runCount() + ",  Failures: " + result.failureCount() + ",  Errors: " + result.errorCount());
    }
    getWriter().println();
  }

  /** the run time as seconds, as the text runner shows it */
  protected String elapsedTimeAsString(long runTime) { return NumberFormat.getInstance().format((double) runTime / 1000); }

  public PrintStream getWriter() { return fWriter; }

  @Override public void addError(Test test, Throwable t) { getWriter().print("E"); }
  @Override public void addFailure(Test test, AssertionFailedError t) { getWriter().print("F"); }
  @Override public void endTest(Test test) {}
  @Override public void startTest(Test test) {
    getWriter().print(".");
    if (fColumn++ >= 40) {
      getWriter().println();
      fColumn = 0;
    }
  }
}
