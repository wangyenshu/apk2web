package a2w.jdk.net;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** (not API) CookieManager's default store: cookies in memory, by the URI (scheme http, host) they came from. */
final class MemoryCookieStore implements CookieStore {
  private final LinkedHashMap<java.net.URI, List<HttpCookie>> map = new LinkedHashMap<>();
  private static java.net.URI key(java.net.URI uri) {
    if (uri == null) return null;
    try { return new java.net.URI("http", uri.getHost(), null, null, null); } catch (java.net.URISyntaxException e) { return uri; }
  }
  @Override public synchronized void add(java.net.URI uri, HttpCookie cookie) {
    if (cookie == null) throw new NullPointerException("cookie == null");
    for (List<HttpCookie> l : map.values()) l.remove(cookie);
    if (cookie.getMaxAge() == 0) return;
    map.computeIfAbsent(key(uri), k -> new ArrayList<>()).add(cookie);
  }
  @Override public synchronized List<HttpCookie> get(java.net.URI uri) {
    if (uri == null) throw new NullPointerException("uri == null");
    ArrayList<HttpCookie> out = new ArrayList<>();
    String host = uri.getHost();
    java.net.URI k = key(uri);
    for (Map.Entry<java.net.URI, List<HttpCookie>> e : map.entrySet()) {
      for (Iterator<HttpCookie> it = e.getValue().iterator(); it.hasNext(); ) {
        HttpCookie c = it.next();
        if (c.hasExpired()) { it.remove(); continue; }
        boolean match = java.util.Objects.equals(e.getKey(), k) || (host != null && c.getDomain() != null
            && (HttpCookie.domainMatches(c.getDomain(), host) || (c.getVersion() == 0 && netscapeMatches(c.getDomain(), host))));
        if (match && !out.contains(c)) out.add(c);
      }
    }
    return out;
  }
  private static boolean netscapeMatches(String domain, String host) {
    String d = domain.startsWith(".") ? domain.substring(1) : domain;
    String h = host.toLowerCase(java.util.Locale.ROOT);
    return h.equals(d) || h.endsWith("." + d);
  }
  @Override public synchronized List<HttpCookie> getCookies() {
    ArrayList<HttpCookie> out = new ArrayList<>();
    for (List<HttpCookie> l : map.values()) {
      l.removeIf(HttpCookie::hasExpired);
      for (HttpCookie c : l) if (!out.contains(c)) out.add(c);
    }
    return out;
  }
  @Override public synchronized List<java.net.URI> getURIs() {
    ArrayList<java.net.URI> out = new ArrayList<>();
    for (Map.Entry<java.net.URI, List<HttpCookie>> e : map.entrySet()) {
      e.getValue().removeIf(HttpCookie::hasExpired);
      if (!e.getValue().isEmpty() && e.getKey() != null) out.add(e.getKey());
    }
    return out;
  }
  @Override public synchronized boolean remove(java.net.URI uri, HttpCookie cookie) {
    if (cookie == null) throw new NullPointerException("cookie == null");
    boolean removed = false;
    if (uri == null) { for (List<HttpCookie> l : map.values()) removed |= l.remove(cookie); return removed; }
    List<HttpCookie> l = map.get(key(uri));
    return l != null && l.remove(cookie);
  }
  @Override public synchronized boolean removeAll() {
    boolean had = !map.isEmpty();
    map.clear();
    return had;
  }
}
