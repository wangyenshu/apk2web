package a2w.jdk.ctor;

/** new JSONException(message, cause) and new JSONException(cause) (API 27): the bundled org.json has only (message) */
public class JSONException extends org.json.JSONException {
  public JSONException(String message) { super(message); }
  public JSONException(String message, Throwable cause) {
    super(message);
    initCause(cause);
  }
  public JSONException(Throwable cause) {
    super(cause == null ? null : cause.toString());
    initCause(cause);
  }
}
