package a2w.crypto.jca;

import a2w.jdk.javax.net.ssl.SSLSession;
import a2w.jdk.javax.net.ssl.SSLSessionContext;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Enumeration;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Conscrypt's session contexts: the sessions by id, kept for their timeout (8 hours) up to the cache's size. */
final class SslSessionContextImpl implements SSLSessionContext {
  private static final int DEFAULT_TIMEOUT_SECONDS = 8 * 60 * 60;
  private final Map<String, SslSessionImpl> sessions = new LinkedHashMap<>();
  private int timeout = DEFAULT_TIMEOUT_SECONDS, cacheSize;

  SslSessionContextImpl(int cacheSize) { this.cacheSize = cacheSize; }

  private static String key(byte[] id) { return Arrays.toString(id); }

  synchronized void add(SslSessionImpl s) {
    byte[] id = s.getId();
    if (id.length == 0) return;
    sessions.put(key(id), s);
    trim();
  }
  synchronized void remove(SslSessionImpl s) { sessions.remove(key(s.getId())); }

  private void trim() {
    for (Iterator<SslSessionImpl> it = sessions.values().iterator(); it.hasNext(); ) {
      if (!it.next().isValid()) it.remove();
    }
    if (cacheSize > 0) {
      Iterator<String> it = sessions.keySet().iterator();
      while (sessions.size() > cacheSize && it.hasNext()) {
        it.next();
        it.remove();
      }
    }
  }

  @Override public synchronized Enumeration<byte[]> getIds() {
    trim();
    List<byte[]> ids = new ArrayList<>();
    for (SslSessionImpl s : sessions.values()) ids.add(s.getId());
    return Collections.enumeration(ids);
  }

  @Override public synchronized SSLSession getSession(byte[] sessionId) {
    if (sessionId == null) throw new NullPointerException("sessionId");
    SslSessionImpl s = sessions.get(key(sessionId));
    return s != null && s.isValid() ? s : null;
  }

  @Override public synchronized void setSessionTimeout(int seconds) {
    if (seconds < 0) throw new IllegalArgumentException("seconds < 0");
    timeout = seconds;
    trim();
  }
  @Override public synchronized int getSessionTimeout() { return timeout; }

  @Override public synchronized void setSessionCacheSize(int size) {
    if (size < 0) throw new IllegalArgumentException("size < 0");
    cacheSize = size;
    trim();
  }
  @Override public synchronized int getSessionCacheSize() { return cacheSize; }
}
