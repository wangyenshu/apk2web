package junit.framework;

import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Vector;

/** A composite of tests: made from a TestCase class, one test per public void no-argument method named test*. */
public class TestSuite implements Test {
  private String fName;
  private final Vector<Test> fTests = new Vector<>(10);

  public static Test createTest(Class<?> theClass, String name) {
    a2w.jdk.reflect.Constructor<?> constructor;
    try {
      constructor = getTestConstructor(theClass);
    } catch (NoSuchMethodException e) {
      return warning("Class " + theClass.getName() + " has no public constructor TestCase(String name) or TestCase()");
    }
    Object test;
    try {
      if (constructor.getParameterTypes().length == 0) {
        test = constructor.newInstance();
        if (test instanceof TestCase) ((TestCase) test).setName(name);
      } else {
        test = constructor.newInstance(name);
      }
    } catch (InstantiationException e) {
      return warning("Cannot instantiate test case: " + name + " (" + exceptionToString(e) + ")");
    } catch (a2w.jdk.reflect.InvocationTargetException e) {
      return warning("Exception in constructor: " + name + " (" + exceptionToString(e.getTargetException()) + ")");
    } catch (IllegalAccessException e) {
      return warning("Cannot access test case: " + name + " (" + exceptionToString(e) + ")");
    }
    return (Test) test;
  }
  public static a2w.jdk.reflect.Constructor<?> getTestConstructor(Class<?> theClass) throws NoSuchMethodException {
    try {
      return a2w.jdk.Compat.Class_getConstructor(theClass, new Class<?>[] {String.class});
    } catch (NoSuchMethodException e) {
      // the no-argument constructor, below
    }
    return a2w.jdk.Compat.Class_getConstructor(theClass, new Class<?>[0]);
  }
  public static Test warning(final String message) {
    return new TestCase("warning") {
      @Override protected void runTest() { fail(message); }
    };
  }
  private static String exceptionToString(Throwable t) {
    java.io.StringWriter stringWriter = new java.io.StringWriter();
    t.printStackTrace(new java.io.PrintWriter(stringWriter));
    return stringWriter.toString();
  }

  public TestSuite() {}
  public TestSuite(final Class<?> theClass) { addTestsFromTestCase(theClass); }
  private void addTestsFromTestCase(final Class<?> theClass) {
    fName = theClass.getName();
    try {
      getTestConstructor(theClass);
    } catch (NoSuchMethodException e) {
      addTest(warning("Class " + theClass.getName() + " has no public constructor TestCase(String name) or TestCase()"));
      return;
    }
    if (!java.lang.reflect.Modifier.isPublic(theClass.getModifiers())) {
      addTest(warning("Class " + theClass.getName() + " is not public"));
      return;
    }
    List<String> names = new ArrayList<>();
    for (Class<?> superClass = theClass; superClass != null && Test.class.isAssignableFrom(superClass); superClass = superClass.getSuperclass()) {
      a2w.jdk.reflect.Method[] methods = a2w.jdk.Compat.Class_getDeclaredMethods(superClass);
      java.util.Arrays.sort(methods, (x, y) -> x.getName().compareTo(y.getName()));
      for (a2w.jdk.reflect.Method each : methods) addTestMethod(each, names, theClass);
    }
    if (fTests.size() == 0) addTest(warning("No tests found in " + theClass.getName()));
  }
  public TestSuite(Class<? extends TestCase> theClass, String name) { this(theClass); setName(name); }
  public TestSuite(String name) { setName(name); }
  public TestSuite(Class<?>... classes) { for (Class<?> each : classes) addTest(testCaseForClass(each)); }
  public TestSuite(Class<? extends TestCase>[] classes, String name) { this(classes); setName(name); }
  private Test testCaseForClass(Class<?> each) {
    if (TestCase.class.isAssignableFrom(each)) return new TestSuite(each.asSubclass(TestCase.class));
    return warning(each.getCanonicalName() + " does not extend TestCase");
  }
  public void addTest(Test test) { fTests.add(test); }
  public void addTestSuite(Class<? extends TestCase> testClass) { addTest(new TestSuite(testClass)); }
  public int countTestCases() {
    int count = 0;
    for (Test each : fTests) count += each.countTestCases();
    return count;
  }
  public String getName() { return fName; }
  public void run(TestResult result) {
    for (Test each : fTests) {
      if (result.shouldStop()) break;
      runTest(each, result);
    }
  }
  public void runTest(Test test, TestResult result) { test.run(result); }
  public void setName(String name) { fName = name; }
  public Test testAt(int index) { return fTests.get(index); }
  public int testCount() { return fTests.size(); }
  public Enumeration<Test> tests() { return fTests.elements(); }
  @Override public String toString() { return getName() != null ? getName() : super.toString(); }
  private void addTestMethod(a2w.jdk.reflect.Method m, List<String> names, Class<?> theClass) {
    String name = m.getName();
    if (names.contains(name)) return;
    if (!isPublicTestMethod(m)) {
      if (isTestMethod(m)) addTest(warning("Test method isn't public: " + m.getName() + "(" + theClass.getCanonicalName() + ")"));
      return;
    }
    names.add(name);
    addTest(createTest(theClass, name));
  }
  private boolean isPublicTestMethod(a2w.jdk.reflect.Method m) { return isTestMethod(m) && java.lang.reflect.Modifier.isPublic(m.getModifiers()); }
  private boolean isTestMethod(a2w.jdk.reflect.Method m) {
    // (the runtime's method registry keeps no return types: Object stands for "not known")
    Class<?> r = m.getReturnType();
    return m.getParameterTypes().length == 0 && m.getName().startsWith("test") && (r == Void.TYPE || r == Object.class);
  }
}
