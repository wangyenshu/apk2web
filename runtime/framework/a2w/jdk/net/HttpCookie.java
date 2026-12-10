package a2w.jdk.net;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * java.net.HttpCookie: Netscape (version 0, "Set-Cookie") and RFC 2965 (version 1, "Set-Cookie2") cookies, parsed from
 * response headers and written back as request header values.
 */
public final class HttpCookie implements Cloneable {
  public static final long MAX_AGE_UNSPECIFIED = -1;   // (hidden)
  private final String name;
  private String value, comment, commentURL, domain, path, portlist;
  private boolean toDiscard, secure, httpOnly;
  private long maxAge = MAX_AGE_UNSPECIFIED;
  private int version = 1;
  private final long whenCreated = System.currentTimeMillis();

  public HttpCookie(String name, String value) {
    name = name.trim();
    if (name.isEmpty() || !isToken(name) || name.charAt(0) == '$' || isReserved(name)) throw new IllegalArgumentException("Illegal cookie name");
    this.name = name;
    this.value = value;
  }
  private static boolean isReserved(String n) {
    switch (n.toLowerCase(Locale.ROOT)) {
      case "comment": case "commenturl": case "discard": case "domain": case "expires": case "max-age": case "path": case "port":
      case "secure": case "version": case "httponly": return true;
      default: return false;
    }
  }
  private static boolean isToken(String s) {
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c < 0x20 || c >= 0x7f || "()<>@,;:\\\"/[]?={} \t".indexOf(c) >= 0) return false;
    }
    return true;
  }

  // ---------------------------------------------------------------- parsing
  /** the cookies of a Set-Cookie or Set-Cookie2 header (with or without the header name) */
  public static List<HttpCookie> parse(String header) {
    int version = guessVersion(header);
    String lower = header.toLowerCase(Locale.ROOT);
    if (lower.startsWith("set-cookie2:")) { header = header.substring(12); version = 1; }
    else if (lower.startsWith("set-cookie:")) { header = header.substring(11); version = 0; }
    ArrayList<HttpCookie> cookies = new ArrayList<>();
    if (version == 0) {
      HttpCookie c = parseOne(header);
      c.version = 0;
      cookies.add(c);
    } else {
      for (String part : split(header, ',')) {
        HttpCookie c = parseOne(part);
        c.version = 1;
        cookies.add(c);
      }
    }
    return cookies;
  }
  private static int guessVersion(String header) {
    String h = header.toLowerCase(Locale.ROOT);
    if (h.contains("expires=")) return 0;
    if (h.contains("version=") || h.contains("max-age") || h.startsWith("set-cookie2:")) return 1;
    return 0;
  }
  /** splits at separators outside double quotes */
  private static List<String> split(String header, char sep) {
    ArrayList<String> out = new ArrayList<>();
    boolean quoted = false;
    int start = 0;
    for (int i = 0; i < header.length(); i++) {
      char c = header.charAt(i);
      if (c == '"') quoted = !quoted;
      else if (c == sep && !quoted) { out.add(header.substring(start, i)); start = i + 1; }
    }
    out.add(header.substring(start));
    return out;
  }
  private static String unquote(String s) {
    return s != null && s.length() >= 2 && s.charAt(0) == '"' && s.charAt(s.length() - 1) == '"' ? s.substring(1, s.length() - 1) : s;
  }
  private static HttpCookie parseOne(String text) {
    List<String> parts = split(text, ';');
    String first = parts.get(0).trim();
    int eq = first.indexOf('=');
    if (eq < 0) throw new IllegalArgumentException("Invalid cookie name-value pair");
    HttpCookie cookie = new HttpCookie(first.substring(0, eq).trim(), unquote(first.substring(eq + 1).trim()));
    for (int i = 1; i < parts.size(); i++) {
      String attr = parts.get(i).trim();
      if (attr.isEmpty()) continue;
      int e = attr.indexOf('=');
      String n = (e < 0 ? attr : attr.substring(0, e)).trim().toLowerCase(Locale.ROOT);
      String v = e < 0 ? null : unquote(attr.substring(e + 1).trim());
      switch (n) {
        case "comment": if (cookie.comment == null) cookie.comment = v; break;
        case "commenturl": if (cookie.commentURL == null) cookie.commentURL = v; break;
        case "discard": cookie.toDiscard = true; break;
        case "domain": if (cookie.domain == null) cookie.domain = v; break;
        case "expires":
          if (cookie.maxAge == MAX_AGE_UNSPECIFIED && v != null) cookie.maxAge = expiryToMaxAge(v, cookie.whenCreated);
          break;
        case "httponly": cookie.httpOnly = true; break;
        case "max-age":
          try { cookie.maxAge = Long.parseLong(v); } catch (NumberFormatException | NullPointerException x) { throw new IllegalArgumentException("Illegal cookie max-age attribute"); }
          break;
        case "path": if (cookie.path == null) cookie.path = v; break;
        case "port": if (cookie.portlist == null) cookie.portlist = v == null ? "" : v; break;
        case "secure": cookie.secure = true; break;
        case "version":
          try { cookie.version = Integer.parseInt(v); } catch (NumberFormatException | NullPointerException x) { throw new IllegalArgumentException("Illegal cookie version attribute"); }
          break;
        default: break;
      }
    }
    return cookie;
  }
  private static final String[] DATE_FORMATS = {"EEE',' dd-MMM-yyyy HH:mm:ss 'GMT'", "EEE',' dd MMM yyyy HH:mm:ss 'GMT'",
      "EEE MMM dd yyyy HH:mm:ss 'GMT'Z", "EEE',' dd-MMM-yy HH:mm:ss 'GMT'", "EEE',' dd MMM yy HH:mm:ss 'GMT'", "EEE MMM dd yy HH:mm:ss 'GMT'Z"};
  /** an expires date as a max age in seconds from the cookie's creation (0: in the past or unreadable) */
  private static long expiryToMaxAge(String date, long created) {
    for (String f : DATE_FORMATS) {
      java.text.SimpleDateFormat df = new java.text.SimpleDateFormat(f, Locale.US);
      df.setTimeZone(java.util.TimeZone.getTimeZone("GMT"));
      try {
        long when = df.parse(date).getTime();
        if (f.contains("yy ") || f.endsWith("yy HH:mm:ss 'GMT'")) {
          // two-digit years: 1970 to 2069
          java.util.Calendar cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("GMT"), Locale.US);
          cal.setTimeInMillis(when);
          int y = cal.get(java.util.Calendar.YEAR) % 100;
          cal.set(java.util.Calendar.YEAR, y < 70 ? 2000 + y : 1900 + y);
          when = cal.getTimeInMillis();
        }
        return when > created ? (when - created) / 1000 : 0;
      } catch (java.text.ParseException e) { /* the next format */ }
    }
    return 0;
  }

  // ---------------------------------------------------------------- properties
  public boolean hasExpired() {
    if (maxAge == 0) return true;
    if (maxAge < 0) return false;
    return (System.currentTimeMillis() - whenCreated) / 1000 > maxAge;
  }
  public void setComment(String purpose) { comment = purpose; }
  public String getComment() { return comment; }
  public void setCommentURL(String purpose) { commentURL = purpose; }
  public String getCommentURL() { return commentURL; }
  public void setDiscard(boolean discard) { toDiscard = discard; }
  public boolean getDiscard() { return toDiscard; }
  public void setPortlist(String ports) { portlist = ports; }
  public String getPortlist() { return portlist; }
  public void setDomain(String pattern) { domain = pattern != null ? pattern.toLowerCase(Locale.ROOT) : null; }
  public String getDomain() { return domain; }
  public void setMaxAge(long expiry) { maxAge = expiry; }
  public long getMaxAge() { return maxAge; }
  public void setPath(String uri) { path = uri; }
  public String getPath() { return path; }
  public void setSecure(boolean flag) { secure = flag; }
  public boolean getSecure() { return secure; }
  public String getName() { return name; }
  public void setValue(String newValue) { value = newValue; }
  public String getValue() { return value; }
  public int getVersion() { return version; }
  public void setVersion(int v) {
    if (v != 0 && v != 1) throw new IllegalArgumentException("cookie version should be 0 or 1");
    version = v;
  }
  public boolean isHttpOnly() { return httpOnly; }
  public void setHttpOnly(boolean httpOnly) { this.httpOnly = httpOnly; }

  /**
   * RFC 2965 domain matching: the domain has an embedded dot (or is .local), and the host is the domain, or ends with
   * it with nothing but one more label in front (a dotted domain), or is an unqualified name in .local.
   */
  public static boolean domainMatches(String domain, String host) {
    if (domain == null || host == null) return false;
    boolean isLocalDomain = ".local".equalsIgnoreCase(domain);
    int embeddedDot = domain.indexOf('.');
    if (embeddedDot == 0) embeddedDot = domain.indexOf('.', 1);
    if (!isLocalDomain && (embeddedDot == -1 || embeddedDot == domain.length() - 1)) return false;
    int firstDotInHost = host.indexOf('.');
    if (firstDotInHost == -1 && (isLocalDomain || domain.equalsIgnoreCase(host + ".local"))) return true;
    int diff = host.length() - domain.length();
    if (diff == 0) return host.equalsIgnoreCase(domain);
    if (diff > 0) {
      String hostTail = host.substring(diff);
      String head = host.substring(0, diff);
      return hostTail.equalsIgnoreCase(domain) && ((domain.startsWith(".") && head.indexOf('.') == -1) || isLocalDomain);
    }
    if (diff == -1) return domain.charAt(0) == '.' && host.equalsIgnoreCase(domain.substring(1));
    return false;
  }

  @Override public String toString() {
    if (version > 0) {
      StringBuilder sb = new StringBuilder(name).append("=\"").append(value).append('"');
      if (path != null) sb.append(";$Path=\"").append(path).append('"');
      if (domain != null) sb.append(";$Domain=\"").append(domain).append('"');
      if (portlist != null) sb.append(";$Port=\"").append(portlist).append('"');
      return sb.toString();
    }
    return name + "=" + value;
  }
  @Override public boolean equals(Object obj) {
    if (obj == this) return true;
    if (!(obj instanceof HttpCookie other)) return false;
    return name.equalsIgnoreCase(other.name) && (domain == null ? other.domain == null : domain.equalsIgnoreCase(other.domain))
        && java.util.Objects.equals(path, other.path);
  }
  @Override public int hashCode() {
    return name.toLowerCase(Locale.ROOT).hashCode() + (domain != null ? domain.toLowerCase(Locale.ROOT).hashCode() : 0)
        + (path != null ? path.hashCode() : 0);
  }
  @Override public Object clone() {
    try { return super.clone(); } catch (CloneNotSupportedException e) { throw new RuntimeException(e.getMessage()); }
  }
}
