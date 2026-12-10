package junit.framework;

/** Two strings differ: the message shows the difference in brackets, with up to 20 characters of context. */
public class ComparisonFailure extends AssertionFailedError {
  private static final int MAX_CONTEXT_LENGTH = 20;
  private final String fExpected, fActual;
  public ComparisonFailure(String message, String expected, String actual) {
    super(message);
    fExpected = expected;
    fActual = actual;
  }
  @Override public String getMessage() { return compact(super.getMessage(), fExpected, fActual); }
  public String getActual() { return fActual; }
  public String getExpected() { return fExpected; }

  static String compact(String message, String expected, String actual) {
    if (expected == null || actual == null || expected.equals(actual)) return Assert.format(message, expected, actual);
    int prefix = 0, end = Math.min(expected.length(), actual.length());
    while (prefix < end && expected.charAt(prefix) == actual.charAt(prefix)) prefix++;
    int e = expected.length() - 1, a = actual.length() - 1;
    while (a >= prefix && e >= prefix && expected.charAt(e) == actual.charAt(a)) { a--; e--; }
    int suffix = expected.length() - e;
    return Assert.format(message, compactString(expected, expected, prefix, suffix), compactString(actual, expected, prefix, actual.length() - a));
  }
  private static String compactString(String source, String expected, int prefix, int suffix) {
    String result = "[" + source.substring(prefix, source.length() - suffix + 1) + "]";
    if (prefix > 0) result = (prefix > MAX_CONTEXT_LENGTH ? "..." : "") + expected.substring(Math.max(0, prefix - MAX_CONTEXT_LENGTH), prefix) + result;
    if (suffix > 0) {
      int start = source.length() - suffix + 1;
      int stop = Math.min(start + MAX_CONTEXT_LENGTH, source.length());
      result = result + source.substring(start, stop) + (start < source.length() - MAX_CONTEXT_LENGTH ? "..." : "");
    }
    return result;
  }
}
