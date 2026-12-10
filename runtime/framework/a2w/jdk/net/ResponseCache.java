package a2w.jdk.net;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/** java.net.ResponseCache: the system-wide cache (none by default). */
public abstract class ResponseCache {
  private static ResponseCache theResponseCache;
  public ResponseCache() {}
  public static synchronized ResponseCache getDefault() { return theResponseCache; }
  public static synchronized void setDefault(ResponseCache responseCache) { theResponseCache = responseCache; }
  public abstract CacheResponse get(java.net.URI uri, String rqstMethod, Map<String, List<String>> rqstHeaders) throws IOException;
  public abstract CacheRequest put(java.net.URI uri, java.net.URLConnection conn) throws IOException;
}
