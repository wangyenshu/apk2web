package junit.framework;

import java.util.Enumeration;
import java.util.Vector;

/** Collects the results of running tests: failures (assertions) and errors (other exceptions). */
public class TestResult {
  protected Vector<TestFailure> fFailures = new Vector<>();
  protected Vector<TestFailure> fErrors = new Vector<>();
  protected Vector<TestListener> fListeners = new Vector<>();
  protected int fRunTests;
  private boolean fStop;
  public TestResult() {}
  public synchronized void addError(Test test, Throwable t) {
    fErrors.addElement(new TestFailure(test, t));
    for (TestListener l : cloneListeners()) l.addError(test, t);
  }
  public synchronized void addFailure(Test test, AssertionFailedError t) {
    fFailures.addElement(new TestFailure(test, t));
    for (TestListener l : cloneListeners()) l.addFailure(test, t);
  }
  public synchronized void addListener(TestListener listener) { fListeners.addElement(listener); }
  public synchronized void removeListener(TestListener listener) { fListeners.removeElement(listener); }
  private synchronized Vector<TestListener> cloneListeners() { return new Vector<>(fListeners); }
  public void endTest(Test test) { for (TestListener l : cloneListeners()) l.endTest(test); }
  public synchronized int errorCount() { return fErrors.size(); }
  public synchronized Enumeration<TestFailure> errors() { return fErrors.elements(); }
  public synchronized int failureCount() { return fFailures.size(); }
  public synchronized Enumeration<TestFailure> failures() { return fFailures.elements(); }
  protected void run(final TestCase test) {
    startTest(test);
    runProtected(test, test::runBare);
    endTest(test);
  }
  public synchronized int runCount() { return fRunTests; }
  public void runProtected(final Test test, Protectable p) {
    try {
      p.protect();
    } catch (AssertionFailedError e) {
      addFailure(test, e);
    } catch (ThreadDeath e) {
      throw e;
    } catch (Throwable e) {
      addError(test, e);
    }
  }
  public synchronized boolean shouldStop() { return fStop; }
  public void startTest(Test test) {
    final int count = test.countTestCases();
    synchronized (this) { fRunTests += count; }
    for (TestListener l : cloneListeners()) l.startTest(test);
  }
  public synchronized void stop() { fStop = true; }
  public synchronized boolean wasSuccessful() { return failureCount() == 0 && errorCount() == 0; }
}
