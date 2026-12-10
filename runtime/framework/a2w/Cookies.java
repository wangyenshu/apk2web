package a2w;

import android.content.Context;
import android.net.Uri;
import android.webkit.CookieManager;
import android.webkit.ValueCallback;
import android.webkit.WebView;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Iterator;
import java.util.Locale;
import java.util.TimeZone;

/**
 * (not API) The WebView cookie store (AOSP's comes from Chromium's network stack): an RFC 6265 cookie jar of the
 * app's own. CookieManager reads and writes it, and a same-origin page's document.cookie is this jar for the
 * WebView's URL (no HttpOnly cookies there). The persistent cookies are kept in the app's webview directory
 * across runs. A page the browser loads itself sends the browser's cookies, not these.
 */
public final class Cookies extends CookieManager {
  public static final Cookies INSTANCE = new Cookies();
  private Cookies() {}

  static final class Cookie {
    String name, value, domain, path;
    boolean hostOnly, secure, httpOnly, persistent;
    String sameSite;
    long expiry = Long.MAX_VALUE, creation;
  }
  private final ArrayList<Cookie> jar = new ArrayList<>();
  private boolean loaded, accept = true, fileScheme, dirty;
  private long lastCreation;

  // ---------------------------------------------------------------- CookieManager

  @Override public synchronized void setAcceptCookie(boolean accept) { this.accept = accept; }
  @Override public synchronized boolean acceptCookie() { return accept; }
  @Override public void setAcceptThirdPartyCookies(WebView webview, boolean accept) {
    if (webview == null) throw new NullPointerException("webview");
    webview.a2w$setThirdPartyCookies(accept);
  }
  @Override public boolean acceptThirdPartyCookies(WebView webview) {
    if (webview == null) throw new NullPointerException("webview");
    return webview.a2w$thirdPartyCookies();
  }
  @Override public void setCookie(String url, String value) { set(url, value, false); }
  @Override public void setCookie(String url, String value, ValueCallback<Boolean> callback) {
    boolean ok = set(url, value, false);
    WebProvider.post(callback, ok);
  }
  @Override public String getCookie(String url) { return get(url, false); }
  @Override public String getCookie(String url, boolean privateBrowsing) { return get(url, false); }
  @Override public void removeSessionCookie() { removeSession(); }
  @Override public void removeSessionCookies(ValueCallback<Boolean> callback) { WebProvider.post(callback, removeSession()); }
  @Override public void removeAllCookie() { removeAll(); }
  @Override public void removeAllCookies(ValueCallback<Boolean> callback) { WebProvider.post(callback, removeAll()); }
  @Override public boolean hasCookies() { return hasCookies(false); }
  @Override public synchronized boolean hasCookies(boolean privateBrowsing) {
    load();
    long now = System.currentTimeMillis();
    for (Cookie c : jar) if (c.expiry > now) return true;
    return false;
  }
  @Override public synchronized void removeExpiredCookie() {
    load();
    if (purge(System.currentTimeMillis())) changed();
  }
  @Override public synchronized void flush() {
    load();
    save();
  }
  @Override protected synchronized boolean allowFileSchemeCookiesImpl() { return fileScheme; }
  @Override protected synchronized void setAcceptFileSchemeCookiesImpl(boolean accept) { fileScheme = accept; }

  // ---------------------------------------------------------------- the jar

  /** a cookie (a Set-Cookie header's value) for the URL; from a script, HttpOnly ones are refused */
  public synchronized boolean set(String url, String header, boolean script) {
    if (url == null || header == null || !accept) return false;
    Uri u = Uri.parse(url);
    String scheme = u.getScheme() == null ? "" : u.getScheme().toLowerCase(Locale.ROOT);
    boolean file = scheme.equals("file");
    if (file ? !fileScheme : !(scheme.equals("http") || scheme.equals("https") || scheme.equals("ws") || scheme.equals("wss"))) return false;
    String host = file ? "" : u.getHost() == null ? null : canon(u.getHost());
    if (host == null) return false;
    boolean secureUrl = scheme.equals("https") || scheme.equals("wss") || host.equals("localhost") || host.equals("127.0.0.1");
    load();
    long now = System.currentTimeMillis();
    // the name and value: up to the first ';' (RFC 6265 5.2; no '=' is a value with an empty name)
    String[] parts = header.split(";", -1);
    String nv = parts[0];
    int eq = nv.indexOf('=');
    Cookie c = new Cookie();
    c.name = eq < 0 ? "" : nv.substring(0, eq).trim();
    c.value = (eq < 0 ? nv : nv.substring(eq + 1)).trim();
    if (c.name.isEmpty() && c.value.isEmpty()) return false;
    String domainAttr = null, pathAttr = null;
    Long maxAge = null, expires = null;
    for (int i = 1; i < parts.length; i++) {
      String av = parts[i];
      int e = av.indexOf('=');
      String k = (e < 0 ? av : av.substring(0, e)).trim().toLowerCase(Locale.ROOT);
      String v = e < 0 ? "" : av.substring(e + 1).trim();
      switch (k) {
        case "expires": { Long t = parseDate(v); if (t != null) expires = t; break; }
        case "max-age": {
          if (v.isEmpty() || !(Character.isDigit(v.charAt(0)) || v.charAt(0) == '-')) break;
          boolean ok = true;
          for (int j = 1; j < v.length(); j++) if (!Character.isDigit(v.charAt(j))) ok = false;
          if (!ok) break;
          long s;
          try { s = Long.parseLong(v); } catch (NumberFormatException x) { s = v.startsWith("-") ? Long.MIN_VALUE : Long.MAX_VALUE; }
          maxAge = s <= 0 ? Long.MIN_VALUE : s > Long.MAX_VALUE / 1000 - now / 1000 ? Long.MAX_VALUE - 1 : now + s * 1000;
          break;
        }
        case "domain": if (!v.isEmpty()) domainAttr = canon(v.startsWith(".") ? v.substring(1) : v); break;
        case "path": pathAttr = v.isEmpty() || v.charAt(0) != '/' ? null : v; break;
        case "secure": c.secure = true; break;
        case "httponly": c.httpOnly = true; break;
        case "samesite": c.sameSite = v.toLowerCase(Locale.ROOT); break;
        default: break;
      }
    }
    if (maxAge != null) { c.persistent = true; c.expiry = maxAge; }
    else if (expires != null) { c.persistent = true; c.expiry = expires; }
    if (domainAttr != null && !domainAttr.isEmpty()) {
      if (!domainMatch(host, domainAttr)) return false;
      c.hostOnly = false;
      c.domain = domainAttr;
    } else {
      c.hostOnly = true;
      c.domain = host;
    }
    c.path = pathAttr != null ? pathAttr : defaultPath(u.getPath());
    if (c.secure && !secureUrl) return false;
    if (script && c.httpOnly) return false;
    // the cookie it replaces (same name, domain and path) keeps its creation time (RFC 6265 5.3 11)
    Cookie old = null;
    for (Cookie o : jar) if (o.name.equals(c.name) && o.domain.equals(c.domain) && o.path.equals(c.path)) { old = o; break; }
    if (old != null) {
      if (script && old.httpOnly) return false;
      jar.remove(old);
      c.creation = old.creation;
    } else {
      c.creation = Math.max(now, lastCreation + 1);
      lastCreation = c.creation;
    }
    if (c.expiry > now) jar.add(c);
    changed();
    return true;
  }

  /** the Cookie header for the URL ("a=1; b=2"), or null; from a script, no HttpOnly ones */
  public synchronized String get(String url, boolean script) {
    if (url == null || !accept) return null;
    Uri u = Uri.parse(url);
    String scheme = u.getScheme() == null ? "" : u.getScheme().toLowerCase(Locale.ROOT);
    boolean file = scheme.equals("file");
    if (file && !fileScheme) return null;
    String host = file ? "" : u.getHost() == null ? null : canon(u.getHost());
    if (host == null) return null;
    boolean secureUrl = scheme.equals("https") || scheme.equals("wss") || host.equals("localhost") || host.equals("127.0.0.1");
    String path = u.getPath() == null || u.getPath().isEmpty() ? "/" : u.getPath();
    load();
    long now = System.currentTimeMillis();
    if (purge(now)) changed();
    ArrayList<Cookie> out = new ArrayList<>();
    for (Cookie c : jar) {
      if (c.hostOnly ? !host.equals(c.domain) : !domainMatch(host, c.domain)) continue;
      if (!pathMatch(path, c.path)) continue;
      if (c.secure && !secureUrl) continue;
      if (script && c.httpOnly) continue;
      out.add(c);
    }
    if (out.isEmpty()) return null;
    // longer paths first, then the earlier created (RFC 6265 5.4 2)
    out.sort((a, b) -> a.path.length() != b.path.length() ? b.path.length() - a.path.length() : Long.compare(a.creation, b.creation));
    StringBuilder sb = new StringBuilder();
    for (Cookie c : out) {
      if (sb.length() > 0) sb.append("; ");
      if (!c.name.isEmpty()) sb.append(c.name).append('=');
      sb.append(c.value);
    }
    return sb.toString();
  }

  private synchronized boolean removeSession() {
    load();
    boolean any = false;
    for (Iterator<Cookie> it = jar.iterator(); it.hasNext(); ) if (!it.next().persistent) { it.remove(); any = true; }
    if (any) changed();
    return any;
  }
  private synchronized boolean removeAll() {
    load();
    boolean any = !jar.isEmpty();
    jar.clear();
    if (any) changed();
    return any;
  }
  private boolean purge(long now) {
    boolean any = false;
    for (Iterator<Cookie> it = jar.iterator(); it.hasNext(); ) if (it.next().expiry <= now) { it.remove(); any = true; }
    return any;
  }

  static String canon(String host) {
    String h = host.toLowerCase(Locale.ROOT);
    if (h.startsWith("[") && h.endsWith("]")) h = h.substring(1, h.length() - 1);
    return h.endsWith(".") ? h.substring(0, h.length() - 1) : h;
  }
  static boolean isIp(String h) {
    if (h.indexOf(':') >= 0) return true;
    for (int i = 0; i < h.length(); i++) { char ch = h.charAt(i); if (!(ch == '.' || ch >= '0' && ch <= '9')) return false; }
    return !h.isEmpty();
  }
  /** RFC 6265 5.1.3 */
  static boolean domainMatch(String host, String domain) {
    if (host.equals(domain)) return true;
    return host.endsWith(domain) && host.length() > domain.length() && host.charAt(host.length() - domain.length() - 1) == '.' && !isIp(host);
  }
  /** RFC 6265 5.1.4 */
  static String defaultPath(String uriPath) {
    if (uriPath == null || uriPath.isEmpty() || uriPath.charAt(0) != '/') return "/";
    int last = uriPath.lastIndexOf('/');
    return last == 0 ? "/" : uriPath.substring(0, last);
  }
  static boolean pathMatch(String requestPath, String cookiePath) {
    if (requestPath.equals(cookiePath)) return true;
    if (!requestPath.startsWith(cookiePath)) return false;
    return cookiePath.endsWith("/") || requestPath.charAt(cookiePath.length()) == '/';
  }

  /** a cookie date (RFC 6265 5.1.1), or null */
  static Long parseDate(String s) {
    int hour = -1, minute = -1, second = -1, day = -1, month = -1, year = -1;
    StringBuilder tok = new StringBuilder();
    ArrayList<String> tokens = new ArrayList<>();
    for (int i = 0; i <= s.length(); i++) {
      char ch = i < s.length() ? s.charAt(i) : '\t';
      boolean delim = ch == 0x09 || ch >= 0x20 && ch <= 0x2f || ch >= 0x3b && ch <= 0x40 || ch >= 0x5b && ch <= 0x60 || ch >= 0x7b && ch <= 0x7e;
      if (delim) { if (tok.length() > 0) { tokens.add(tok.toString()); tok.setLength(0); } }
      else tok.append(ch);
    }
    String[] months = {"jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec"};
    for (String t : tokens) {
      if (hour < 0) {
        int[] hms = time(t);
        if (hms != null) { hour = hms[0]; minute = hms[1]; second = hms[2]; continue; }
      }
      if (day < 0) {
        int n = leadingDigits(t, 1, 2);
        if (n >= 0) { day = n; continue; }
      }
      if (month < 0 && t.length() >= 3) {
        String m = t.substring(0, 3).toLowerCase(Locale.ROOT);
        int k = java.util.Arrays.asList(months).indexOf(m);
        if (k >= 0) { month = k; continue; }
      }
      if (year < 0) {
        int n = leadingDigits(t, 2, 4);
        if (n >= 0) { year = n; continue; }
      }
    }
    if (year >= 70 && year <= 99) year += 1900;
    else if (year >= 0 && year <= 69) year += 2000;
    if (day < 1 || day > 31 || month < 0 || year < 1601 || hour < 0 || hour > 23 || minute > 59 || second > 59) return null;
    Calendar c = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
    c.clear();
    c.setLenient(false);
    try {
      c.set(year, month, day, hour, minute, second);
      return c.getTimeInMillis();
    } catch (RuntimeException e) {
      return null;
    }
  }
  /** 1*2DIGIT ":" 1*2DIGIT ":" 1*2DIGIT ( non-digit *OCTET ) */
  private static int[] time(String t) {
    String[] p = t.split(":", 3);
    if (p.length != 3) return null;
    int h = digits(p[0], 1, 2, false), m = digits(p[1], 1, 2, false), s = leadingDigits(p[2], 1, 2);
    return h < 0 || m < 0 || s < 0 ? null : new int[] {h, m, s};
  }
  /** min to max digits, then (when trailing is allowed) a non-digit and anything */
  private static int leadingDigits(String t, int min, int max) { return digits(t, min, max, true); }
  private static int digits(String t, int min, int max, boolean trailing) {
    int n = 0;
    while (n < t.length() && Character.isDigit(t.charAt(n)) && t.charAt(n) < 128) n++;
    if (n < min || n > max) return -1;
    if (!trailing && n != t.length()) return -1;
    return Integer.parseInt(t.substring(0, n));
  }

  // ---------------------------------------------------------------- persistence

  private File file() {
    Context c = ActivityThread.baseContext();
    return c == null ? null : new File(c.getDir("webview", Context.MODE_PRIVATE), "Cookies");
  }
  private void changed() {
    if (dirty) return;
    dirty = true;
    android.os.Looper l = android.os.Looper.getMainLooper();
    if (l != null) new android.os.Handler(l).postDelayed(() -> { synchronized (Cookies.this) { if (dirty) save(); } }, 1000);
  }
  private void load() {
    if (loaded) return;
    loaded = true;
    File f = file();
    if (f == null || !f.exists()) return;
    try (FileInputStream in = new FileInputStream(f)) {
      String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
      long now = System.currentTimeMillis();
      for (String line : text.split("\n")) {
        String[] p = line.split("\t", -1);
        if (p.length < 10) continue;
        Cookie c = new Cookie();
        c.name = unesc(p[0]); c.value = unesc(p[1]); c.domain = p[2]; c.path = unesc(p[3]);
        c.hostOnly = p[4].equals("1"); c.secure = p[5].equals("1"); c.httpOnly = p[6].equals("1");
        c.sameSite = p[7].isEmpty() ? null : p[7];
        c.expiry = Long.parseLong(p[8]); c.creation = Long.parseLong(p[9]);
        c.persistent = true;
        if (c.expiry > now) jar.add(c);
        lastCreation = Math.max(lastCreation, c.creation);
      }
    } catch (IOException | RuntimeException e) {
      android.util.Log.w("CookieManager", "Unable to read the cookies", e);
    }
  }
  private void save() {
    dirty = false;
    File f = file();
    if (f == null) return;
    StringBuilder sb = new StringBuilder();
    long now = System.currentTimeMillis();
    for (Cookie c : jar) {
      if (!c.persistent || c.expiry <= now) continue;
      sb.append(esc(c.name)).append('\t').append(esc(c.value)).append('\t').append(c.domain).append('\t').append(esc(c.path)).append('\t')
          .append(c.hostOnly ? 1 : 0).append('\t').append(c.secure ? 1 : 0).append('\t').append(c.httpOnly ? 1 : 0).append('\t')
          .append(c.sameSite == null ? "" : c.sameSite).append('\t').append(c.expiry).append('\t').append(c.creation).append('\n');
    }
    try (FileOutputStream out = new FileOutputStream(f)) {
      out.write(sb.toString().getBytes(StandardCharsets.UTF_8));
    } catch (IOException e) {
      android.util.Log.w("CookieManager", "Unable to write the cookies", e);
    }
  }
  private static String esc(String s) { return s.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n"); }
  private static String unesc(String s) {
    StringBuilder b = new StringBuilder();
    for (int i = 0; i < s.length(); i++) {
      char ch = s.charAt(i);
      if (ch == '\\' && i + 1 < s.length()) { char n = s.charAt(++i); b.append(n == 't' ? '\t' : n == 'n' ? '\n' : n); }
      else b.append(ch);
    }
    return b.toString();
  }
}
