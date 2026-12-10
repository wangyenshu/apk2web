package junit.framework;

public interface TestListener {
  void addError(junit.framework.Test p0, Throwable p1);
  void addFailure(junit.framework.Test p0, junit.framework.AssertionFailedError p1);
  void endTest(junit.framework.Test p0);
  void startTest(junit.framework.Test p0);
}
