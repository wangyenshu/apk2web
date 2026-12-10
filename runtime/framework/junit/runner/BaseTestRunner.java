package junit.runner;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.Properties;
import junit.framework.AssertionFailedError;
import junit.framework.Test;
import junit.framework.TestListener;
import junit.framework.TestSuite;

/** The base of JUnit 3's test runners: finding a suite (a static suite() method, else the class's tests) and reporting. */
public abstract class BaseTestRunner implements TestListener {
  public static final String SUITE_METHODNAME = "suite";
  private static Properties fPreferences;
  static int fgMaxMessageLength = 500;
  static boolean fgFilterStack = true;
  boolean fLoading = true;

  public BaseTestRunner() {}
  public synchronized void startTest(Test test) { testStarted(test.toString()); }
  protected static void setPreferences(Properties preferences) { fPreferences = preferences; }
  protected static Properties getPreferences() {
    if (fPreferences == null) {
      fPreferences = new Properties();
      fPreferences.put("loading", "true");
      fPreferences.put("filterstack", "true");
      readPreferences();
    }
    return fPreferences;
  }
  private static java.io.File getPreferencesFile() { return new java.io.File(System.getProperty("user.home", "/"), "junit.properties"); }
  private static void readPreferences() {
    java.io.File f = getPreferencesFile();
    if (!f.exists()) return;
    try (java.io.InputStream is = new java.io.FileInputStream(f)) {
      setPreferences(new Properties(getPreferences()));
      getPreferences().load(is);
    } catch (IOException e) { /* the defaults stay */ }
  }
  public static void savePreferences() throws IOException {
    try (java.io.FileOutputStream fos = new java.io.FileOutputStream(getPreferencesFile())) { getPreferences().store(fos, ""); }
  }
  public void setPreference(String key, String value) { getPreferences().put(key, value); }
  public synchronized void endTest(Test test) { testEnded(test.toString()); }
  public synchronized void addError(final Test test, final Throwable t) { testFailed(1 /* TestRunListener.STATUS_ERROR */, test, t); }
  public synchronized void addFailure(final Test test, final AssertionFailedError t) { testFailed(2 /* TestRunListener.STATUS_FAILURE */, test, t); }
  public abstract void testStarted(String testName);
  public abstract void testEnded(String testName);
  public abstract void testFailed(int status, Test test, Throwable t);

  /** the suite of a class: its static suite() method, or a TestSuite of its test methods */
  public Test getTest(String suiteClassName) {
    if (suiteClassName.length() <= 0) { clearStatus(); return null; }
    Class<?> testClass;
    try {
      testClass = loadSuiteClass(suiteClassName);
    } catch (ClassNotFoundException e) {
      String clazz = e.getMessage();
      if (clazz == null) clazz = suiteClassName;
      runFailed("Class not found \"" + clazz + "\"");
      return null;
    } catch (Exception e) {
      runFailed("Error: " + e.toString());
      return null;
    }
    a2w.jdk.reflect.Method suiteMethod;
    try {
      suiteMethod = a2w.jdk.Compat.Class_getMethod(testClass, SUITE_METHODNAME, new Class<?>[0]);
    } catch (Exception e) {
      clearStatus();
      return new TestSuite(testClass);
    }
    Test test;
    try {
      test = (Test) suiteMethod.invoke(null);
      if (test == null) return null;
    } catch (a2w.jdk.reflect.InvocationTargetException e) {
      runFailed("Failed to invoke suite():" + e.getTargetException().toString());
      return null;
    } catch (IllegalAccessException e) {
      runFailed("Failed to invoke suite():" + e.toString());
      return null;
    }
    clearStatus();
    return test;
  }
  public String elapsedTimeAsString(long runTime) { return java.text.NumberFormat.getInstance().format((double) runTime / 1000); }
  protected String processArguments(String[] args) {
    String suiteName = null;
    for (int i = 0; i < args.length; i++) {
      if (args[i].equals("-noloading")) setLoading(false);
      else if (args[i].equals("-nofilterstack")) fgFilterStack = false;
      else if (args[i].equals("-c")) { if (args.length > i + 1) suiteName = extractClassName(args[i + 1]); else System.out.println("Missing Test class name"); i++; }
      else suiteName = args[i];
    }
    return suiteName;
  }
  public void setLoading(boolean enable) { fLoading = enable; }
  public String extractClassName(String className) {
    if (className.startsWith("Default package for")) return className.substring(className.lastIndexOf(".") + 1);
    return className;
  }
  public static String truncate(String s) {
    if (fgMaxMessageLength != -1 && s.length() > fgMaxMessageLength) s = s.substring(0, fgMaxMessageLength) + "...";
    return s;
  }
  protected abstract void runFailed(String message);
  protected Class<?> loadSuiteClass(String suiteClassName) throws ClassNotFoundException { return a2w.Reflection.forName(suiteClassName); }
  protected void clearStatus() {}
  protected boolean useReloadingTestSuiteLoader() { return getPreference("loading").equals("true") && fLoading; }
  /** the loader: classes by name (there is no reloading) */
  public TestSuiteLoader getLoader() {
    return new TestSuiteLoader() {
      @Override public Class load(String suiteClassName) throws ClassNotFoundException { return loadSuiteClass(suiteClassName); }
      @Override public Class reload(Class aClass) { return aClass; }
    };
  }
  public static String getPreference(String key) { return getPreferences().getProperty(key); }
  public static int getPreference(String key, int dflt) {
    String value = getPreference(key);
    if (value == null) return dflt;
    try { return Integer.parseInt(value); } catch (NumberFormatException ne) { return dflt; }
  }
  public static boolean inVAJava() { return false; }
  /** the trace without JUnit's own frames */
  public static String getFilteredTrace(Throwable t) {
    StringWriter stringWriter = new StringWriter();
    t.printStackTrace(new PrintWriter(stringWriter));
    return getFilteredTrace(stringWriter.getBuffer().toString());
  }
  public static String getFilteredTrace(String stack) {
    if (showStackRaw()) return stack;
    StringWriter sw = new StringWriter();
    PrintWriter pw = new PrintWriter(sw);
    BufferedReader br = new BufferedReader(new StringReader(stack));
    String line;
    try {
      while ((line = br.readLine()) != null) if (!filterLine(line)) pw.println(line);
    } catch (Exception IOException) {
      return stack;
    }
    return sw.toString();
  }
  protected static boolean showStackRaw() { return !getPreference("filterstack").equals("true") || !fgFilterStack; }
  static boolean filterLine(String line) {
    String[] patterns = {"junit.framework.TestCase", "junit.framework.TestResult", "junit.framework.TestSuite", "junit.framework.Assert.",
        "junit.swingui.TestRunner", "junit.awtui.TestRunner", "junit.textui.TestRunner", "java.lang.reflect.Method.invoke("};
    for (String p : patterns) if (line.indexOf(p) > 0) return true;
    return false;
  }
}
