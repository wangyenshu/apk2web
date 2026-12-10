package a2w.jdk.sql;

import java.util.HashMap;
import java.util.Map;

/** java.sql.SQLClientInfoException: client info properties a connection could not set, and why. */
public class SQLClientInfoException extends SQLException {
  private static final long serialVersionUID = -4319604256824655880L;
  private Map<String, ClientInfoStatus> failedProperties;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SQLClientInfoException(a2w.Hidden hidden) { super((a2w.Hidden) null); }
  public SQLClientInfoException() { failedProperties = null; }
  public SQLClientInfoException(Map<String, ClientInfoStatus> failedProperties) { this.failedProperties = copy(failedProperties); }
  public SQLClientInfoException(Map<String, ClientInfoStatus> failedProperties, Throwable cause) {
    super(cause != null ? cause.toString() : null);
    initCause(cause);
    this.failedProperties = copy(failedProperties);
  }
  public SQLClientInfoException(String reason, Map<String, ClientInfoStatus> failedProperties) {
    super(reason);
    this.failedProperties = copy(failedProperties);
  }
  public SQLClientInfoException(String reason, Map<String, ClientInfoStatus> failedProperties, Throwable cause) {
    super(reason);
    initCause(cause);
    this.failedProperties = copy(failedProperties);
  }
  public SQLClientInfoException(String reason, String SQLState, Map<String, ClientInfoStatus> failedProperties) {
    super(reason, SQLState);
    this.failedProperties = copy(failedProperties);
  }
  public SQLClientInfoException(String reason, String SQLState, Map<String, ClientInfoStatus> failedProperties, Throwable cause) {
    super(reason, SQLState);
    initCause(cause);
    this.failedProperties = copy(failedProperties);
  }
  public SQLClientInfoException(String reason, String SQLState, int vendorCode, Map<String, ClientInfoStatus> failedProperties) {
    super(reason, SQLState, vendorCode);
    this.failedProperties = copy(failedProperties);
  }
  public SQLClientInfoException(String reason, String SQLState, int vendorCode, Map<String, ClientInfoStatus> failedProperties, Throwable cause) {
    super(reason, SQLState, vendorCode);
    initCause(cause);
    this.failedProperties = copy(failedProperties);
  }

  private static Map<String, ClientInfoStatus> copy(Map<String, ClientInfoStatus> m) { return m == null ? null : new HashMap<>(m); }

  public Map<String, ClientInfoStatus> getFailedProperties() { return failedProperties; }
}
