package android.graphics.pdf;

/**
 * (hidden) The PDF module's statsd atoms, as the build writes them from atoms.proto: the load, search and API usage
 * reports; written to the event log here (the page has no statsd).
 */
public final class PdfStatsLog {
  private PdfStatsLog() {}
  public static final int PDF_LOAD_REPORTED = 859, PDF_API_USAGE_REPORTED = 860, PDF_SEARCH_REPORTED = 861;
  public static final int PDF_LOAD_REPORTED__TYPE__UNKNOWN_TYPE = 0, PDF_LOAD_REPORTED__TYPE__LINEARIZED_TYPE = 1,
      PDF_LOAD_REPORTED__TYPE__NON_LINEARIZED_TYPE = 2;
  public static final int PDF_LOAD_REPORTED__LOAD_RESULT__RESULT_UNKNOWN = 0, PDF_LOAD_REPORTED__LOAD_RESULT__RESULT_LOADED = 1,
      PDF_LOAD_REPORTED__LOAD_RESULT__RESULT_ERROR = 2, PDF_LOAD_REPORTED__LOAD_RESULT__RESULT_WRONG_PASSWORD = 3;
  public static final int PDF_API_USAGE_REPORTED__API_TYPE__API_TYPE_UNKNOWN = 0, PDF_API_USAGE_REPORTED__API_TYPE__API_TYPE_SELECT_CONTENT = 1;
  public static final int PDF_API_USAGE_REPORTED__API_RESPONSE_STATUS__RESPONSE_UNKNOWN = 0,
      PDF_API_USAGE_REPORTED__API_RESPONSE_STATUS__RESPONSE_SUCCESS = 1, PDF_API_USAGE_REPORTED__API_RESPONSE_STATUS__RESPONSE_FAILURE = 2;
  public static void write(int code, Object... fields) { android.util.EventLog.writeEvent(code, fields); }
}
