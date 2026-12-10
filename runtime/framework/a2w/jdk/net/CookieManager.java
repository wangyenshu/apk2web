package a2w.jdk.net;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** java.net.CookieManager: keeps the cookies of responses in its store and gives them back for matching requests. */
public class CookieManager extends CookieHandler {
  private CookiePolicy policy;
  private final CookieStore store;
  public CookieManager() { this(null, null); }
  public CookieManager(CookieStore store, CookiePolicy cookiePolicy) {
    policy = cookiePolicy == null ? CookiePolicy.ACCEPT_ORIGINAL_SERVER : cookiePolicy;
    this.store = store == null ? new MemoryCookieStore() : store;
  }
  public void setCookiePolicy(CookiePolicy cookiePolicy) { if (cookiePolicy != null) policy = cookiePolicy; }
  public CookieStore getCookieStore() { return store; }

  @Override public Map<String, List<String>> get(java.net.URI uri, Map<String, List<String>> requestHeaders) throws IOException {
    if (uri == null || requestHeaders == null) throw new IllegalArgumentException("Argument is null");
    ArrayList<HttpCookie> cookies = new ArrayList<>();
    boolean secureLink = "https".equalsIgnoreCase(uri.getScheme());
    String path = uri.getPath() == null || uri.getPath().isEmpty() ? "/" : uri.getPath();
    for (HttpCookie c : store.get(uri)) {
      if (!pathMatches(path, c.getPath())) continue;
      if (c.getSecure() && !secureLink) continue;
      if (c.isHttpOnly() && !"http".equalsIgnoreCase(uri.getScheme()) && !secureLink) continue;
      String ports = c.getPortlist();
      if (ports != null && !ports.isEmpty() && !isInPortList(ports, port(uri))) continue;
      cookies.add(c);
    }
    if (cookies.isEmpty()) return Collections.emptyMap();
    // longer paths first
    cookies.sort((a, b) -> Integer.compare(b.getPath() == null ? 0 : b.getPath().length(), a.getPath() == null ? 0 : a.getPath().length()));
    ArrayList<String> header = new ArrayList<>();
    int minVersion = 1;
    for (HttpCookie c : cookies) {
      minVersion = Math.min(minVersion, c.getVersion());
      header.add(c.toString());
    }
    if (minVersion == 1) header.add(0, "$Version=\"1\"");
    return Collections.singletonMap("Cookie", header);
  }
  @Override public void put(java.net.URI uri, Map<String, List<String>> responseHeaders) throws IOException {
    if (uri == null || responseHeaders == null) throw new IllegalArgumentException("Argument is null");
    for (Map.Entry<String, List<String>> e : responseHeaders.entrySet()) {
      String key = e.getKey();
      if (key == null || !(key.equalsIgnoreCase("Set-Cookie") || key.equalsIgnoreCase("Set-Cookie2"))) continue;
      for (String value : e.getValue()) {
        List<HttpCookie> cookies;
        try {
          cookies = HttpCookie.parse(key.equalsIgnoreCase("Set-Cookie2") ? value : "set-cookie:" + value);
        } catch (IllegalArgumentException x) {
          continue;   // an invalid header is skipped
        }
        for (HttpCookie c : cookies) {
          if (c.getPath() == null) {
            String path = uri.getPath() == null || uri.getPath().isEmpty() ? "/" : uri.getPath();
            if (!path.endsWith("/")) {
              int i = path.lastIndexOf('/');
              path = i > 0 ? path.substring(0, i + 1) : "/";
            }
            c.setPath(path);
          }
          if (c.getDomain() == null) {
            String host = uri.getHost();
            if (host != null && !host.contains(".")) host += ".local";
            c.setDomain(host);
          }
          String ports = c.getPortlist();
          if (ports != null) {
            int port = port(uri);
            if (ports.isEmpty()) c.setPortlist(String.valueOf(port));
            else if (!isInPortList(ports, port)) continue;
          }
          if (policy.shouldAccept(uri, c)) store.add(uri, c);
        }
      }
    }
  }
  private static int port(java.net.URI uri) {
    if (uri.getPort() != -1) return uri.getPort();
    return "https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80;
  }
  private static boolean isInPortList(String ports, int port) {
    for (String p : ports.split(",")) {
      try { if (Integer.parseInt(p.trim()) == port) return true; } catch (NumberFormatException e) { /* skipped */ }
    }
    return false;
  }
  private static boolean pathMatches(String path, String pathToMatchWith) {
    if (path == pathToMatchWith) return true;
    if (path == null || pathToMatchWith == null) return false;
    return path.startsWith(pathToMatchWith);
  }
}
