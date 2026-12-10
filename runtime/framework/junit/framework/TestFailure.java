package junit.framework;

/** A failed test and what it threw. */
public class TestFailure {
  protected Test fFailedTest;
  protected Throwable fThrownException;
  public TestFailure(Test failedTest, Throwable thrownException) { fFailedTest = failedTest; fThrownException = thrownException; }
  public Test failedTest() { return fFailedTest; }
  public Throwable thrownException() { return fThrownException; }
  @Override public String toString() { return fFailedTest + ": " + fThrownException.getMessage(); }
  public String trace() {
    java.io.StringWriter stringWriter = new java.io.StringWriter();
    java.io.PrintWriter writer = new java.io.PrintWriter(stringWriter);
    thrownException().printStackTrace(writer);
    return stringWriter.toString();
  }
  public String exceptionMessage() { return thrownException().getMessage(); }
  public boolean isFailure() { return thrownException() instanceof AssertionFailedError; }
}
