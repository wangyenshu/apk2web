package android.net.http;

import a2w.jdk.net.CacheRequest;
import a2w.jdk.net.CacheResponse;
import a2w.jdk.net.ResponseCache;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.URLConnection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Caches HTTP and HTTPS responses to the file system so they may be reused, as Android's (OkHttp's cache behind
 * HttpURLConnection): the app's http and https connections (a2w.XhrConnection) consult the installed cache, serve
 * fresh responses from it, revalidate stale ones with their validators, and store cacheable responses. Entries are
 * kept as files in the directory (OkHttp's entry format: the metadata and the body), the oldest evicted beyond the
 * maximum size.
 */
public final class HttpResponseCache extends ResponseCache implements Closeable {
  private final File directory;
  private final long maxSize;
  private int networkCount, hitCount, requestCount;
  private boolean closed;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public HttpResponseCache(a2w.Hidden hidden) { this(null, 0); }

  private HttpResponseCache(File directory, long maxSize) {
    this.directory = directory;
    this.maxSize = maxSize;
  }

  public static HttpResponseCache getInstalled() {
    ResponseCache installed = ResponseCache.getDefault();
    return installed instanceof HttpResponseCache ? (HttpResponseCache) installed : null;
  }

  public static synchronized HttpResponseCache install(File directory, long maxSize) throws IOException {
    ResponseCache installed = ResponseCache.getDefault();
    if (installed instanceof HttpResponseCache) {
      HttpResponseCache c = (HttpResponseCache) installed;
      // don't close and reopen if an equivalent cache is already installed
      if (c.directory.equals(directory) && c.maxSize == maxSize && !c.closed && directory.exists()) return c;
      c.close();
    }
    if (maxSize <= 0) throw new IllegalArgumentException("maxSize <= 0");
    if (!directory.exists() && !directory.mkdirs() || !directory.isDirectory()) throw new IOException("Unable to create the cache directory " + directory);
    HttpResponseCache c = new HttpResponseCache(directory, maxSize);
    ResponseCache.setDefault(c);
    return c;
  }

  // ------------------------------------------------------------------ the entries

  /** a stored response: its status, headers and body, and when its request was sent and its response received */
  public static final class Entry {
    public String url, method = "GET";
    public int code;
    public String message;
    public final List<String> keys = new ArrayList<>(), values = new ArrayList<>();
    /** the request's values of the response's Vary headers */
    public final Map<String, List<String>> varyHeaders = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    public byte[] body;
    public long sentMillis, receivedMillis;

    public String header(String name) {
      String v = null;
      for (int i = 0; i < keys.size(); i++) if (keys.get(i).equalsIgnoreCase(name)) v = values.get(i);
      return v;
    }
    public List<String> headers(String name) {
      List<String> l = new ArrayList<>();
      for (int i = 0; i < keys.size(); i++) if (keys.get(i).equalsIgnoreCase(name)) l.add(values.get(i));
      return l;
    }
    public Map<String, List<String>> headerMap() {
      Map<String, List<String>> m = new LinkedHashMap<>();
      m.put(null, Collections.singletonList("HTTP/1.1 " + code + " " + (message == null ? "" : message)));
      for (int i = 0; i < keys.size(); i++) m.computeIfAbsent(keys.get(i), k -> new ArrayList<>()).add(values.get(i));
      return m;
    }
  }

  private static String key(String url) {
    byte[] d = a2w.jdk.MessageDigest.newDigest("MD5").digest(url.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    StringBuilder sb = new StringBuilder();
    for (byte b : d) sb.append(Character.forDigit((b >> 4) & 0xf, 16)).append(Character.forDigit(b & 0xf, 16));
    return sb.toString();
  }

  /** @hide the entry for a URL whose Vary headers the request matches, or null */
  public synchronized Entry lookup(String url, Map<String, List<String>> requestHeaders) {
    if (closed || directory == null) return null;
    File meta = new File(directory, key(url) + ".0"), body = new File(directory, key(url) + ".1");
    if (!meta.isFile() || !body.isFile()) return null;
    Entry e = new Entry();
    try (DataInputStream in = new DataInputStream(new FileInputStream(meta))) {
      e.url = in.readUTF();
      e.method = in.readUTF();
      int n = in.readInt();
      for (int i = 0; i < n; i++) {
        String k = in.readUTF(), v = in.readUTF();
        e.varyHeaders.computeIfAbsent(k, x -> new ArrayList<>()).add(v);
      }
      e.code = in.readInt();
      e.message = in.readUTF();
      n = in.readInt();
      for (int i = 0; i < n; i++) {
        e.keys.add(in.readUTF());
        e.values.add(in.readUTF());
      }
      e.sentMillis = in.readLong();
      e.receivedMillis = in.readLong();
    } catch (IOException x) {
      return null;
    }
    if (!e.url.equals(url)) return null;
    // the Vary headers must match the request's
    for (String vary : e.headers("Vary")) {
      for (String name : vary.split(",")) {
        name = name.trim();
        if (name.isEmpty()) continue;
        List<String> stored = e.varyHeaders.get(name), now = requestHeaders == null ? null : getIgnoreCase(requestHeaders, name);
        if (!(stored == null ? now == null || now.isEmpty() : stored.equals(now))) return null;
      }
    }
    try {
      e.body = readAll(new FileInputStream(body));
    } catch (IOException x) {
      return null;
    }
    body.setLastModified(System.currentTimeMillis());   // the least recently used goes first
    return e;
  }

  private static List<String> getIgnoreCase(Map<String, List<String>> m, String name) {
    for (Map.Entry<String, List<String>> x : m.entrySet()) if (x.getKey() != null && x.getKey().equalsIgnoreCase(name)) return x.getValue();
    return null;
  }

  private static byte[] readAll(InputStream in) throws IOException {
    try (InputStream i = in) {
      ByteArrayOutputStream o = new ByteArrayOutputStream();
      byte[] b = new byte[8192];
      for (int n; (n = i.read(b)) > 0; ) o.write(b, 0, n);
      return o.toByteArray();
    }
  }

  /** @hide stores an entry (a cacheable GET response) */
  public synchronized void store(Entry e, Map<String, List<String>> requestHeaders) {
    if (closed || directory == null) return;
    for (String vary : e.headers("Vary")) {
      for (String name : vary.split(",")) {
        name = name.trim();
        if (name.equals("*")) return;   // never matches
        List<String> v = requestHeaders == null ? null : getIgnoreCase(requestHeaders, name);
        if (v != null && !name.isEmpty()) e.varyHeaders.put(name, new ArrayList<>(v));
      }
    }
    String k = key(e.url);
    try {
      try (DataOutputStream out = new DataOutputStream(new FileOutputStream(new File(directory, k + ".0")))) {
        out.writeUTF(e.url);
        out.writeUTF(e.method);
        int n = 0;
        for (List<String> l : e.varyHeaders.values()) n += l.size();
        out.writeInt(n);
        for (Map.Entry<String, List<String>> x : e.varyHeaders.entrySet()) {
          for (String v : x.getValue()) {
            out.writeUTF(x.getKey());
            out.writeUTF(v);
          }
        }
        out.writeInt(e.code);
        out.writeUTF(e.message == null ? "" : e.message);
        out.writeInt(e.keys.size());
        for (int i = 0; i < e.keys.size(); i++) {
          out.writeUTF(e.keys.get(i));
          out.writeUTF(e.values.get(i));
        }
        out.writeLong(e.sentMillis);
        out.writeLong(e.receivedMillis);
      }
      try (OutputStream out = new FileOutputStream(new File(directory, k + ".1"))) {
        out.write(e.body == null ? new byte[0] : e.body);
      }
    } catch (IOException x) {
      remove(e.url);
      return;
    }
    trim();
  }

  /** @hide removes a URL's entry (a POST, PUT or DELETE invalidates it) */
  public synchronized void remove(String url) {
    if (directory == null) return;
    String k = key(url);
    new File(directory, k + ".0").delete();
    new File(directory, k + ".1").delete();
  }

  private void trim() {
    File[] files = directory.listFiles((d, name) -> name.endsWith(".1"));
    if (files == null) return;
    long total = 0;
    for (File f : files) total += f.length() + new File(directory, f.getName().replace(".1", ".0")).length();
    if (total <= maxSize) return;
    Arrays.sort(files, (a, b) -> Long.compare(a.lastModified(), b.lastModified()));
    for (File f : files) {
      if (total <= maxSize) break;
      File meta = new File(directory, f.getName().replace(".1", ".0"));
      total -= f.length() + meta.length();
      f.delete();
      meta.delete();
    }
  }

  /** @hide a request, and whether it went to the network and whether the cache answered it */
  public synchronized void trackResponse(boolean network, boolean cache) {
    requestCount++;
    if (network) networkCount++;
    else if (cache) hitCount++;
  }
  /** @hide a stale entry the server confirmed (304) */
  public synchronized void trackConditionalCacheHit() { hitCount++; }

  // ------------------------------------------------------------------ java.net.ResponseCache

  @Override public CacheResponse get(URI uri, String requestMethod, Map<String, List<String>> requestHeaders) throws IOException {
    if (!"GET".equals(requestMethod)) return null;
    final Entry e = lookup(uri.toString(), requestHeaders);
    if (e == null) return null;
    return new CacheResponse() {
      @Override public InputStream getBody() { return new ByteArrayInputStream(e.body); }
      @Override public Map<String, List<String>> getHeaders() { return e.headerMap(); }
    };
  }

  @Override public CacheRequest put(URI uri, URLConnection connection) throws IOException {
    if (!(connection instanceof java.net.HttpURLConnection)) return null;
    final java.net.HttpURLConnection c = (java.net.HttpURLConnection) connection;
    if (!"GET".equals(c.getRequestMethod())) {
      remove(uri.toString());
      return null;
    }
    final Entry e = new Entry();
    e.url = uri.toString();
    e.code = c.getResponseCode();
    e.message = c.getResponseMessage();
    for (int i = 0; ; i++) {
      String k = c.getHeaderFieldKey(i), v = c.getHeaderField(i);
      if (k == null && v == null) break;
      if (k == null) continue;
      e.keys.add(k);
      e.values.add(v);
    }
    if (!isCacheable(e, null)) return null;
    e.sentMillis = e.receivedMillis = System.currentTimeMillis();
    final ByteArrayOutputStream body = new ByteArrayOutputStream();
    return new CacheRequest() {
      private boolean aborted;
      @Override public void abort() { aborted = true; }
      @Override public OutputStream getBody() {
        return new OutputStream() {
          @Override public void write(int b) { body.write(b); }
          @Override public void write(byte[] b, int off, int len) { body.write(b, off, len); }
          @Override public void close() {
            if (aborted) return;
            e.body = body.toByteArray();
            store(e, c.getRequestProperties());
          }
        };
      }
    };
  }

  // ------------------------------------------------------------------ RFC 7234's rules, as OkHttp's CacheStrategy

  /** a response that may be stored */
  public static boolean isCacheable(Entry e, Map<String, List<String>> requestHeaders) {
    switch (e.code) {
      case 200: case 203: case 204: case 300: case 301: case 308: case 404: case 405: case 410: case 414: case 501:
        break;
      case 302: case 307:
        if (e.header("Expires") != null || directive(e, "max-age") != null || hasDirective(e, "public") || hasDirective(e, "private")) break;
        return false;
      default:
        return false;
    }
    if (hasDirective(e, "no-store")) return false;
    if (requestHeaders != null) {
      List<String> cc = getIgnoreCase(requestHeaders, "Cache-Control");
      if (cc != null) for (String v : cc) if (v.toLowerCase(Locale.US).contains("no-store")) return false;
    }
    return true;
  }

  static boolean hasDirective(Entry e, String name) {
    for (String v : e.headers("Cache-Control")) {
      for (String d : v.split(",")) if (d.trim().toLowerCase(Locale.US).startsWith(name)) return true;
    }
    for (String v : e.headers("Pragma")) if (v.toLowerCase(Locale.US).contains(name)) return true;
    return false;
  }

  static String directive(Entry e, String name) {
    for (String v : e.headers("Cache-Control")) {
      for (String d : v.split(",")) {
        d = d.trim();
        if (d.toLowerCase(Locale.US).startsWith(name + "=")) return d.substring(name.length() + 1).replace("\"", "").trim();
      }
    }
    return null;
  }

  static long date(String v) {
    if (v == null) return -1;
    for (String f : new String[] {"EEE, dd MMM yyyy HH:mm:ss zzz", "EEEE, dd-MMM-yy HH:mm:ss zzz", "EEE MMM d HH:mm:ss yyyy"}) {
      try {
        java.text.SimpleDateFormat p = new java.text.SimpleDateFormat(f, Locale.US);
        p.setTimeZone(java.util.TimeZone.getTimeZone("GMT"));
        return p.parse(v).getTime();
      } catch (Exception x) {
        // the next format
      }
    }
    return -1;
  }

  /** whether the stored response may be served without asking the server */
  public static boolean isFresh(Entry e, long now) {
    if (hasDirective(e, "no-cache")) return false;
    long served = date(e.header("Date"));
    long apparent = served < 0 ? 0 : Math.max(0, e.receivedMillis - served);
    String ageHeader = e.header("Age");
    long received = apparent;
    if (ageHeader != null) {
      try {
        received = Math.max(apparent, Long.parseLong(ageHeader.trim()) * 1000);
      } catch (NumberFormatException x) {
        // ignored
      }
    }
    long age = received + (e.receivedMillis - e.sentMillis) + (now - e.receivedMillis);
    long freshness;
    String maxAge = directive(e, "max-age");
    if (maxAge != null) {
      try {
        freshness = Long.parseLong(maxAge) * 1000;
      } catch (NumberFormatException x) {
        freshness = 0;
      }
    } else if (e.header("Expires") != null) {
      long expires = date(e.header("Expires"));
      long base = served >= 0 ? served : e.receivedMillis;
      freshness = expires < 0 ? 0 : Math.max(0, expires - base);
    } else if (e.header("Last-Modified") != null && !e.url.contains("?")) {
      long lm = date(e.header("Last-Modified"));
      long base = served >= 0 ? served : e.sentMillis;
      freshness = lm < 0 ? 0 : Math.max(0, (base - lm) / 10);
    } else {
      freshness = 0;
    }
    return age < freshness;
  }

  // ------------------------------------------------------------------ the API

  public long size() {
    if (directory == null) return -1;
    File[] files = directory.listFiles();
    long total = 0;
    if (files != null) for (File f : files) total += f.length();
    return total;
  }

  public long maxSize() { return maxSize; }

  public void flush() {}

  public synchronized int getNetworkCount() { return networkCount; }
  public synchronized int getHitCount() { return hitCount; }
  public synchronized int getRequestCount() { return requestCount; }

  @Override public synchronized void close() throws IOException {
    if (ResponseCache.getDefault() == this) ResponseCache.setDefault(null);
    closed = true;
  }

  public synchronized void delete() throws IOException {
    if (ResponseCache.getDefault() == this) ResponseCache.setDefault(null);
    closed = true;
    File[] files = directory == null ? null : directory.listFiles();
    if (files != null) for (File f : files) f.delete();
  }
}
