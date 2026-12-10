package junit.framework;

/** A test case: setUp, the test method named by the case's name (found by reflection), tearDown. */
public abstract class TestCase extends Assert implements Test {
  private String fName;
  public TestCase() { fName = null; }
  public TestCase(String name) { fName = name; }
  public int countTestCases() { return 1; }
  protected TestResult createResult() { return new TestResult(); }
  public TestResult run() {
    TestResult result = createResult();
    run(result);
    return result;
  }
  public void run(TestResult result) { result.run(this); }
  public void runBare() throws Throwable {
    Throwable exception = null;
    setUp();
    try {
      runTest();
    } catch (Throwable running) {
      exception = running;
    } finally {
      try { tearDown(); } catch (Throwable tearingDown) { if (exception == null) exception = tearingDown; }
    }
    if (exception != null) throw exception;
  }
  protected void runTest() throws Throwable {
    assertNotNull("TestCase.fName cannot be null", fName);
    a2w.jdk.reflect.Method runMethod = null;
    try {
      runMethod = a2w.jdk.Compat.Class_getMethod(getClass(), fName, (Class<?>[]) null);
    } catch (NoSuchMethodException e) {
      fail("Method \"" + fName + "\" not found");
    }
    if (!java.lang.reflect.Modifier.isPublic(runMethod.getModifiers())) fail("Method \"" + fName + "\" should be public");
    try {
      runMethod.invoke(this);
    } catch (a2w.jdk.reflect.InvocationTargetException e) {
      e.fillInStackTrace();
      throw e.getTargetException();
    } catch (IllegalAccessException e) {
      e.fillInStackTrace();
      throw e;
    }
  }
  protected void setUp() throws Exception {}
  protected void tearDown() throws Exception {}
  @Override public String toString() { return getName() + "(" + getClass().getName() + ")"; }
  public String getName() { return fName; }
  public void setName(String name) { fName = name; }
}
