package junit.runner;

public interface TestSuiteLoader {
  Class load(String p0) throws ClassNotFoundException;
  Class reload(Class p0) throws ClassNotFoundException;
}
