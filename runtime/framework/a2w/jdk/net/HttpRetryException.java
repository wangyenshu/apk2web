package a2w.jdk.net;

/** java.net.HttpRetryException */
public class HttpRetryException extends java.io.IOException {
  private final int responseCode;
  private String location;
  public HttpRetryException(String detail, int code) { super(detail); responseCode = code; }
  public HttpRetryException(String detail, int code, String location) { this(detail, code); this.location = location; }
  public int responseCode() { return responseCode; }
  public String getReason() { return super.getMessage(); }
  public String getLocation() { return location; }
}
