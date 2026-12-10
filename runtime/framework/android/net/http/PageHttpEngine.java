package android.net.http;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLStreamHandler;
import java.net.URLStreamHandlerFactory;
import java.nio.ByteBuffer;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.Executor;

/**
 * The page's HttpEngine: Cronet's request and stream state machines over the app's HTTP connections
 * (a2w.XhrConnection, XMLHttpRequest). The browser follows redirects itself, so a redirect is reported (to
 * onRedirectReceived, with the final URL) once the response has arrived; a bidirectional stream is half-duplex: its
 * body is sent with the request once the last write is flushed, then the response is read.
 *
 * @hide
 */
final class PageHttpEngine extends HttpEngine {
  static final String VERSION = "119.0.6045.31";

  private final String userAgent;
  private final boolean noCache;
  private int running;
  private boolean shutDown;

  PageHttpEngine(String userAgent, boolean noCache) {
    super();
    this.userAgent = userAgent;
    this.noCache = noCache;
  }

  private synchronized void started() {
    if (shutDown) throw new IllegalStateException("Engine is shut down.");
    running++;
  }
  private synchronized void finished() { running--; }

  @Override public synchronized void shutdown() {
    if (running > 0) throw new IllegalStateException("Cannot shutdown with running requests.");
    shutDown = true;
  }

  @Override public java.net.URLConnection openConnection(URL url) throws IOException { return open(url); }

  private static java.net.URLConnection open(URL url) throws IOException {
    String p = url.getProtocol();
    if ("https".equals(p)) return new a2w.jdk.HttpsURLConnection(url);
    if ("http".equals(p)) return new a2w.XhrConnection(url);
    throw new UnsupportedOperationException("Unexpected protocol:" + p);
  }

  @Override public URLStreamHandlerFactory createUrlStreamHandlerFactory() {
    return protocol -> {
      if (!"http".equals(protocol) && !"https".equals(protocol)) return null;
      return new URLStreamHandler() {
        @Override protected java.net.URLConnection openConnection(URL u) throws IOException { return open(u); }
      };
    };
  }

  @Override public UrlRequest.Builder newUrlRequestBuilder(String url, Executor executor, UrlRequest.Callback callback) {
    synchronized (this) {
      if (shutDown) throw new IllegalStateException("Engine is shut down.");
    }
    if (url == null) throw new NullPointerException("URL is required.");
    if (callback == null) throw new NullPointerException("Callback is required.");
    if (executor == null) throw new NullPointerException("Executor is required.");
    return new RequestBuilder(url, executor, callback);
  }

  @Override public BidirectionalStream.Builder newBidirectionalStreamBuilder(String url, Executor executor, BidirectionalStream.Callback callback) {
    synchronized (this) {
      if (shutDown) throw new IllegalStateException("Engine is shut down.");
    }
    if (url == null) throw new NullPointerException("URL is required.");
    if (callback == null) throw new NullPointerException("Callback is required.");
    if (executor == null) throw new NullPointerException("Executor is required.");
    return new StreamBuilder(url, executor, callback);
  }

  // ------------------------------------------------------------------ headers, responses, errors

  static final class Headers extends HeaderBlock {
    final List<Map.Entry<String, String>> list;
    Headers(List<Map.Entry<String, String>> list) {
      super();
      this.list = Collections.unmodifiableList(new ArrayList<>(list));
    }
    @Override public List<Map.Entry<String, String>> getAsList() { return list; }
    @Override public Map<String, List<String>> getAsMap() {
      Map<String, List<String>> m = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
      for (Map.Entry<String, String> e : list) m.computeIfAbsent(e.getKey(), k -> new ArrayList<>()).add(e.getValue());
      for (Map.Entry<String, List<String>> e : m.entrySet()) e.setValue(Collections.unmodifiableList(e.getValue()));
      return Collections.unmodifiableMap(m);
    }
  }

  static final class Info extends UrlResponseInfo {
    final List<String> urlChain;
    final int code;
    final String text;
    final Headers headers;
    volatile long received;
    Info(List<String> urlChain, int code, String text, Headers headers) {
      super();
      this.urlChain = Collections.unmodifiableList(new ArrayList<>(urlChain));
      this.code = code;
      this.text = text;
      this.headers = headers;
    }
    @Override public HeaderBlock getHeaders() { return headers; }
    @Override public int getHttpStatusCode() { return code; }
    @Override public String getHttpStatusText() { return text; }
    @Override public String getNegotiatedProtocol() { return ""; }
    @Override public long getReceivedByteCount() { return received; }
    @Override public String getUrl() { return urlChain.get(urlChain.size() - 1); }
    @Override public List<String> getUrlChain() { return urlChain; }
    @Override public boolean wasCached() { return false; }
    @Override public String toString() {
      return "UrlResponseInfo@[" + Integer.toHexString(hashCode()) + "][" + getUrl() + "]: urlChain = " + urlChain + ", httpStatus = " + code + " "
          + text + ", headers = " + headers.list + ", wasCached = false, negotiatedProtocol = , receivedByteCount = " + received;
    }
  }

  static final class NetworkError extends NetworkException {
    private final int code;
    NetworkError(String message, Throwable cause, int code) {
      super(message, cause);
      this.code = code;
    }
    @Override public int getErrorCode() { return code; }
    @Override public boolean isImmediatelyRetryable() {
      return code == ERROR_NETWORK_CHANGED || code == ERROR_TIMED_OUT || code == ERROR_CONNECTION_RESET || code == ERROR_CONNECTION_CLOSED;
    }
  }

  static final class CallbackError extends CallbackException {
    CallbackError(String message, Throwable cause) { super(message, cause); }
  }

  /** an executor that refuses to run a task inline on the engine's thread (unless direct execution is allowed) */
  static Executor guarded(final Executor executor, boolean allowDirect) {
    if (allowDirect) return executor;
    return task -> {
      // as Cronet's DirectPreventingExecutor: a task run while execute() is still on the stack is refused
      final Thread[] caller = {Thread.currentThread()};
      final boolean[] inline = new boolean[1];
      executor.execute(() -> {
        if (Thread.currentThread() == caller[0]) {
          inline[0] = true;
          return;
        }
        task.run();
      });
      if (inline[0]) throw new InlineExecutionProhibitedException();
      caller[0] = null;
    };
  }

  /** the request sent through the app's HTTP connection: status, headers, body and final URL */
  static final class Exchange {
    int code;
    String text;
    List<Map.Entry<String, String>> headers = new ArrayList<>();
    byte[] body;
    String finalUrl;
  }

  /** how a request is sent (the app's HTTP connections; a test can put its own) */
  interface Transport {
    Exchange exchange(String url, String method, List<String[]> requestHeaders, String userAgent, byte[] body) throws IOException;
  }
  static Transport transport = PageHttpEngine::send;

  static Exchange exchange(String url, String method, List<String[]> requestHeaders, String userAgent, byte[] body) throws IOException {
    return transport.exchange(url, method, requestHeaders, userAgent, body);
  }

  private static Exchange send(String url, String method, List<String[]> requestHeaders, String userAgent, byte[] body) throws IOException {
    HttpURLConnection c = (HttpURLConnection) open(new URL(url));
    c.setUseCaches(false);
    c.setRequestMethod(method);
    boolean ua = false;
    for (String[] h : requestHeaders) {
      c.addRequestProperty(h[0], h[1]);
      ua |= h[0].equalsIgnoreCase("User-Agent");
    }
    if (!ua && userAgent != null) c.setRequestProperty("User-Agent", userAgent);
    if (body != null) {
      c.setDoOutput(true);
      try (OutputStream o = c.getOutputStream()) {
        o.write(body);
      }
    }
    Exchange x = new Exchange();
    x.code = c.getResponseCode();
    x.text = c.getResponseMessage();
    for (int i = 0; ; i++) {
      String k = c.getHeaderFieldKey(i), v = c.getHeaderField(i);
      if (k == null && v == null) break;
      if (k != null) x.headers.add(new AbstractMap.SimpleImmutableEntry<>(k, v));
    }
    InputStream in = x.code >= 400 ? c.getErrorStream() : c.getInputStream();
    ByteArrayOutputStream o = new ByteArrayOutputStream();
    if (in != null) {
      byte[] buf = new byte[8192];
      for (int n; (n = in.read(buf)) > 0; ) o.write(buf, 0, n);
    }
    x.body = o.toByteArray();
    x.finalUrl = c instanceof a2w.XhrConnection ? ((a2w.XhrConnection) c).finalUrl() : url;
    if (x.finalUrl == null || x.finalUrl.isEmpty()) x.finalUrl = url;
    return x;
  }

  /** an upload provider's whole body (its length, or chunks until the last one), read through its executor */
  static byte[] readUpload(final UploadDataProvider provider, Executor executor) throws Exception {
    final long length = provider.getLength();
    final ByteArrayOutputStream out = new ByteArrayOutputStream();
    final Object lock = new Object();
    final Object[] result = new Object[2];   // [done?, error or Boolean final chunk]
    while (true) {
      final ByteBuffer buffer = ByteBuffer.allocateDirect(length >= 0 ? (int) Math.max(1, Math.min(length - out.size(), 64 * 1024)) : 64 * 1024);
      if (length >= 0 && out.size() >= length) break;
      result[0] = result[1] = null;
      final UploadDataSink sink = new UploadDataSink() {
        private void done(Object r) {
          synchronized (lock) {
            result[0] = Boolean.TRUE;
            result[1] = r;
            lock.notifyAll();
          }
        }
        @Override public void onReadSucceeded(boolean finalChunk) {
          if (finalChunk && length >= 0) {
            done(new IllegalArgumentException("Non-chunked upload can't have last chunk"));
            return;
          }
          done(finalChunk);
        }
        @Override public void onReadError(Exception exception) { done(exception); }
        @Override public void onRewindSucceeded() { done(Boolean.FALSE); }
        @Override public void onRewindError(Exception exception) { done(exception); }
      };
      executor.execute(() -> {
        try {
          provider.read(sink, buffer);
        } catch (Exception e) {
          sink.onReadError(e);
        }
      });
      synchronized (lock) {
        while (result[0] == null) lock.wait();
      }
      if (result[1] instanceof Exception) throw (Exception) result[1];
      buffer.flip();
      if (length >= 0 && out.size() + buffer.remaining() > length) {
        throw new IllegalArgumentException("Read upload data length " + (out.size() + buffer.remaining()) + " exceeds expected length " + length);
      }
      byte[] b = new byte[buffer.remaining()];
      buffer.get(b);
      out.write(b, 0, b.length);
      if (Boolean.TRUE.equals(result[1])) break;   // the last chunk
    }
    executor.execute(() -> {
      try {
        provider.close();
      } catch (IOException e) {
        // ignored, as Cronet does
      }
    });
    return out.toByteArray();
  }

  static NetworkException networkError(IOException e) {
    String m = String.valueOf(e.getMessage());
    int code = m.contains("no network") || m.contains("Unable to reach") ? NetworkException.ERROR_INTERNET_DISCONNECTED : NetworkException.ERROR_OTHER;
    return new NetworkError("Exception in CronetUrlRequest: net::ERR_" + (code == NetworkException.ERROR_INTERNET_DISCONNECTED ? "INTERNET_DISCONNECTED" : "FAILED"), e, code);
  }

  // ------------------------------------------------------------------ UrlRequest

  final class RequestBuilder extends UrlRequest.Builder {
    final String url;
    final Executor executor;
    final UrlRequest.Callback callback;
    String method;
    final List<String[]> headers = new ArrayList<>();
    boolean cacheDisabled, directAllowed, hasTag, hasUid;
    int priority = UrlRequest.REQUEST_PRIORITY_MEDIUM, tag, uid;
    UploadDataProvider upload;
    Executor uploadExecutor;

    RequestBuilder(String url, Executor executor, UrlRequest.Callback callback) {
      super();
      this.url = url;
      this.executor = executor;
      this.callback = callback;
    }
    @Override public UrlRequest.Builder setHttpMethod(String method) {
      if (method == null) throw new NullPointerException("Method is required.");
      this.method = method;
      return this;
    }
    @Override public UrlRequest.Builder addHeader(String header, String value) {
      if (header == null) throw new NullPointerException("Invalid header name.");
      if (value == null) throw new NullPointerException("Invalid header value.");
      if ("Accept-Encoding".equalsIgnoreCase(header)) return this;   // the engine's own
      headers.add(new String[] {header, value});
      return this;
    }
    @Override public UrlRequest.Builder setCacheDisabled(boolean disable) {
      cacheDisabled = disable;
      return this;
    }
    @Override public UrlRequest.Builder setPriority(int priority) {
      this.priority = priority;
      return this;
    }
    @Override public UrlRequest.Builder setUploadDataProvider(UploadDataProvider provider, Executor executor) {
      if (provider == null) throw new NullPointerException("Invalid UploadDataProvider.");
      if (executor == null) throw new NullPointerException("Invalid UploadDataProvider Executor.");
      if (method == null) method = "POST";
      upload = provider;
      uploadExecutor = executor;
      return this;
    }
    @Override public UrlRequest.Builder setDirectExecutorAllowed(boolean allow) {
      directAllowed = allow;
      return this;
    }
    @Override public UrlRequest.Builder bindToNetwork(android.net.Network network) { return this; }
    @Override public UrlRequest.Builder setTrafficStatsTag(int tag) {
      this.tag = tag;
      hasTag = true;
      return this;
    }
    @Override public UrlRequest.Builder setTrafficStatsUid(int uid) {
      this.uid = uid;
      hasUid = true;
      return this;
    }
    @Override public UrlRequest build() {
      if (method == null) method = "GET";
      return new Request(this);
    }
  }

  final class Request extends UrlRequest {
    private static final int NOT_STARTED = 0, STARTED = 1, REDIRECT_RECEIVED = 2, AWAITING_FOLLOW = 3, AWAITING_READ = 4, READING = 5,
        ERROR = 6, COMPLETE = 7, CANCELLED = 8;
    private final RequestBuilder b;
    private final Executor executor;
    private final List<String[]> headers;
    private int state = NOT_STARTED;
    private Exchange exchange;
    private Info info;
    private int position;
    private final Object lock = new Object();

    Request(RequestBuilder b) {
      super();
      this.b = b;
      this.headers = new ArrayList<>(b.headers);
      this.executor = guarded(b.executor, b.directAllowed);
    }

    @Override public String getHttpMethod() { return b.method; }
    @Override public HeaderBlock getHeaders() {
      List<Map.Entry<String, String>> l = new ArrayList<>();
      for (String[] h : headers) l.add(new AbstractMap.SimpleImmutableEntry<>(h[0], h[1]));
      return new Headers(l);
    }
    @Override public boolean isCacheDisabled() { return b.cacheDisabled; }
    @Override public boolean isDirectExecutorAllowed() { return b.directAllowed; }
    @Override public int getPriority() { return b.priority; }
    @Override public boolean hasTrafficStatsTag() { return b.hasTag; }
    @Override public int getTrafficStatsTag() {
      if (!b.hasTag) throw new IllegalStateException("Traffic stats tag is not set");
      return b.tag;
    }
    @Override public boolean hasTrafficStatsUid() { return b.hasUid; }
    @Override public int getTrafficStatsUid() {
      if (!b.hasUid) throw new IllegalStateException("Traffic stats UID is not set");
      return b.uid;
    }

    private void post(Runnable r) {
      try {
        executor.execute(() -> {
          try {
            r.run();
          } catch (CallbackFailure f) {
            fail(new CallbackError("Exception received from UrlRequest.Callback", f.getCause()));
          }
        });
      } catch (RuntimeException e) {
        fail(new CallbackError("Exception posting task to executor", e));
      }
    }

    /** an exception a callback threw */
    private final class CallbackFailure extends RuntimeException {
      CallbackFailure(Throwable cause) { super(cause); }
    }

    @Override public void start() {
      synchronized (lock) {
        if (state != NOT_STARTED) throw new IllegalStateException("Request is already started.");
        state = STARTED;
      }
      PageHttpEngine.this.started();
      Thread t = new Thread(() -> {
        try {
          byte[] body = null;
          if (b.upload != null) {
            try {
              body = readUpload(b.upload, b.uploadExecutor);
            } catch (Exception e) {
              fail(new CallbackError("Exception received from UploadDataProvider", e));
              return;
            }
          }
          Exchange x = exchange(b.url, b.method, headers, userAgent, body);
          synchronized (lock) {
            if (state == CANCELLED) return;
            exchange = x;
          }
          List<String> chain = new ArrayList<>();
          chain.add(b.url);
          if (!x.finalUrl.equals(b.url)) {
            // the browser followed a redirect: told now, with the final URL
            Info redirect = new Info(chain, 302, "Found", new Headers(Collections.singletonList(new AbstractMap.SimpleImmutableEntry<>("Location", x.finalUrl))));
            chain.add(x.finalUrl);
            info = new Info(chain, x.code, x.text, new Headers(x.headers));
            synchronized (lock) {
              state = REDIRECT_RECEIVED;
            }
            post(() -> {
              try {
                b.callback.onRedirectReceived(this, redirect, x.finalUrl);
              } catch (Exception e) {
                throw new CallbackFailure(e);
              }
              synchronized (lock) {
                if (state == REDIRECT_RECEIVED) state = AWAITING_FOLLOW;
              }
            });
            return;
          }
          info = new Info(chain, x.code, x.text, new Headers(x.headers));
          responseStarted();
        } catch (IOException e) {
          fail(networkError(e));
        }
      }, "HttpEngine");
      t.start();
    }

    private void responseStarted() {
      synchronized (lock) {
        if (state == CANCELLED || state == ERROR) return;
        state = AWAITING_READ;
      }
      post(() -> {
        try {
          b.callback.onResponseStarted(this, info);
        } catch (Exception e) {
          throw new CallbackFailure(e);
        }
      });
    }

    @Override public void followRedirect() {
      synchronized (lock) {
        if (state != AWAITING_FOLLOW && state != REDIRECT_RECEIVED) throw new IllegalStateException("No redirect to follow.");
        state = STARTED;
      }
      responseStarted();
    }

    @Override public void read(ByteBuffer buffer) {
      if (!buffer.hasRemaining()) throw new IllegalArgumentException("ByteBuffer is already full.");
      if (!buffer.isDirect()) throw new IllegalArgumentException("byteBuffer must be a direct ByteBuffer.");
      synchronized (lock) {
        if (state != AWAITING_READ) throw new IllegalStateException("Unexpected read attempt.");
        state = READING;
      }
      final byte[] body = exchange.body;
      if (position >= body.length) {
        synchronized (lock) {
          state = COMPLETE;
        }
        PageHttpEngine.this.finished();
        post(() -> b.callback.onSucceeded(this, info));
        return;
      }
      int n = Math.min(buffer.remaining(), body.length - position);
      buffer.put(body, position, n);
      position += n;
      info.received = position;
      post(() -> {
        synchronized (lock) {
          if (state == READING) state = AWAITING_READ;
        }
        try {
          b.callback.onReadCompleted(this, info, buffer);
        } catch (Exception e) {
          throw new CallbackFailure(e);
        }
      });
    }

    @Override public void cancel() {
      synchronized (lock) {
        if (state == NOT_STARTED || state == COMPLETE || state == ERROR || state == CANCELLED) return;   // as Cronet: nothing to cancel
        state = CANCELLED;
      }
      PageHttpEngine.this.finished();
      post(() -> b.callback.onCanceled(this, info));
    }

    private void fail(HttpException e) {
      synchronized (lock) {
        if (state == COMPLETE || state == ERROR || state == CANCELLED) return;
        state = ERROR;
      }
      PageHttpEngine.this.finished();
      try {
        b.executor.execute(() -> b.callback.onFailed(this, info, e));
      } catch (RuntimeException x) {
        android.util.Log.e("HttpEngine", "Exception posting onFailed", x);
      }
    }

    @Override public boolean isDone() {
      synchronized (lock) {
        return state == COMPLETE || state == ERROR || state == CANCELLED;
      }
    }

    @Override public void getStatus(final UrlRequest.StatusListener listener) {
      final int status;
      synchronized (lock) {
        switch (state) {
          case NOT_STARTED: status = UrlRequest.Status.INVALID; break;
          case STARTED: status = exchange == null ? UrlRequest.Status.WAITING_FOR_RESPONSE : UrlRequest.Status.IDLE; break;
          case READING: status = UrlRequest.Status.READING_RESPONSE; break;
          case COMPLETE: case ERROR: case CANCELLED: status = UrlRequest.Status.INVALID; break;
          default: status = UrlRequest.Status.IDLE;
        }
      }
      b.executor.execute(() -> listener.onStatus(status));
    }
  }

  // ------------------------------------------------------------------ BidirectionalStream (half-duplex)

  final class StreamBuilder extends BidirectionalStream.Builder {
    final String url;
    final Executor executor;
    final BidirectionalStream.Callback callback;
    String method = "POST";
    final List<String[]> headers = new ArrayList<>();
    int priority = BidirectionalStream.STREAM_PRIORITY_MEDIUM, tag, uid;
    boolean delayHeaders, hasTag, hasUid;

    StreamBuilder(String url, Executor executor, BidirectionalStream.Callback callback) {
      super();
      this.url = url;
      this.executor = executor;
      this.callback = callback;
    }
    @Override public BidirectionalStream.Builder setHttpMethod(String method) {
      if (method == null) throw new NullPointerException("Method is required.");
      this.method = method;
      return this;
    }
    @Override public BidirectionalStream.Builder addHeader(String header, String value) {
      if (header == null) throw new NullPointerException("Invalid header name.");
      if (value == null) throw new NullPointerException("Invalid header value.");
      headers.add(new String[] {header, value});
      return this;
    }
    @Override public BidirectionalStream.Builder setPriority(int priority) {
      this.priority = priority;
      return this;
    }
    @Override public BidirectionalStream.Builder setDelayRequestHeadersUntilFirstFlushEnabled(boolean delay) {
      delayHeaders = delay;
      return this;
    }
    @Override public BidirectionalStream.Builder setTrafficStatsTag(int tag) {
      this.tag = tag;
      hasTag = true;
      return this;
    }
    @Override public BidirectionalStream.Builder setTrafficStatsUid(int uid) {
      this.uid = uid;
      hasUid = true;
      return this;
    }
    @Override public BidirectionalStream build() { return new Stream(this); }
  }

  final class Stream extends BidirectionalStream {
    private final StreamBuilder b;
    private final Object lock = new Object();
    private boolean started, ready, writeDone, sent, done, readPending;
    private final List<ByteBuffer> pending = new ArrayList<>(), flushed = new ArrayList<>();
    private final ByteArrayOutputStream body = new ByteArrayOutputStream();
    private Exchange exchange;
    private Info info;
    private int position;
    private boolean responseDelivered;

    Stream(StreamBuilder b) {
      super();
      this.b = b;
    }

    @Override public String getHttpMethod() { return b.method; }
    @Override public HeaderBlock getHeaders() {
      List<Map.Entry<String, String>> l = new ArrayList<>();
      for (String[] h : b.headers) l.add(new AbstractMap.SimpleImmutableEntry<>(h[0], h[1]));
      return new Headers(l);
    }
    @Override public int getPriority() { return b.priority; }
    @Override public boolean isDelayRequestHeadersUntilFirstFlushEnabled() { return b.delayHeaders; }
    @Override public boolean hasTrafficStatsTag() { return b.hasTag; }
    @Override public int getTrafficStatsTag() {
      if (!b.hasTag) throw new IllegalStateException("Traffic stats tag is not set");
      return b.tag;
    }
    @Override public boolean hasTrafficStatsUid() { return b.hasUid; }
    @Override public int getTrafficStatsUid() {
      if (!b.hasUid) throw new IllegalStateException("Traffic stats UID is not set");
      return b.uid;
    }

    private boolean bodiless() { return b.method.equals("GET") || b.method.equals("HEAD"); }

    @Override public void start() {
      synchronized (lock) {
        if (started) throw new IllegalStateException("Stream is already started.");
        started = true;
      }
      PageHttpEngine.this.started();
      b.executor.execute(() -> {
        synchronized (lock) {
          ready = true;
          if (bodiless()) writeDone = true;
        }
        b.callback.onStreamReady(this);
        if (bodiless()) send();
      });
    }

    @Override public void write(ByteBuffer buffer, boolean endOfStream) {
      synchronized (lock) {
        if (!ready || writeDone) throw new IllegalStateException("Unexpected write attempt.");
        if (!buffer.hasRemaining() && !endOfStream) throw new IllegalArgumentException("Empty buffer when endOfStream is not set");
        if (!buffer.isDirect()) throw new IllegalArgumentException("byteBuffer must be a direct ByteBuffer.");
        pending.add(buffer);
        if (endOfStream) writeDone = true;
      }
    }

    @Override public void flush() {
      final List<ByteBuffer> now;
      final boolean last;
      synchronized (lock) {
        if (!ready || done) return;
        now = new ArrayList<>(pending);
        pending.clear();
        last = writeDone && !sent;
      }
      for (int i = 0; i < now.size(); i++) {
        final ByteBuffer buf = now.get(i);
        byte[] bytes = new byte[buf.remaining()];
        buf.get(bytes);
        body.write(bytes, 0, bytes.length);
        final boolean end = last && i == now.size() - 1;
        b.executor.execute(() -> b.callback.onWriteCompleted(this, info, buf, end));
      }
      if (last) send();
    }

    private void send() {
      synchronized (lock) {
        if (sent) return;
        sent = true;
      }
      new Thread(() -> {
        try {
          Exchange x = exchange(b.url, b.method, b.headers, userAgent, bodiless() ? null : body.toByteArray());
          List<String> chain = new ArrayList<>();
          chain.add(b.url);
          if (!x.finalUrl.equals(b.url)) chain.add(x.finalUrl);
          synchronized (lock) {
            if (done) return;
            exchange = x;
            info = new Info(chain, x.code, x.text, new Headers(x.headers));
          }
          b.executor.execute(() -> {
            synchronized (lock) {
              responseDelivered = true;
            }
            b.callback.onResponseHeadersReceived(this, info);
          });
        } catch (IOException e) {
          fail(networkError(e));
        }
      }, "HttpEngine").start();
    }

    @Override public void read(ByteBuffer buffer) {
      synchronized (lock) {
        // reads come after the response headers, one at a time
        if (!started || done || !responseDelivered || readPending) throw new IllegalStateException("Unexpected read attempt.");
        if (!buffer.hasRemaining()) throw new IllegalArgumentException("ByteBuffer is already full.");
        if (!buffer.isDirect()) throw new IllegalArgumentException("byteBuffer must be a direct ByteBuffer.");
        readPending = true;
      }
      final byte[] data = exchange.body;
      int n = Math.min(buffer.remaining(), data.length - position);
      buffer.put(data, position, n);
      position += n;
      info.received = position;
      final boolean end = position >= data.length;
      b.executor.execute(() -> {
        synchronized (lock) {
          readPending = false;
        }
        b.callback.onReadCompleted(this, info, buffer, end);
        if (end) {
          synchronized (lock) {
            if (done) return;
            done = true;
          }
          PageHttpEngine.this.finished();
          b.callback.onSucceeded(this, info);
        }
      });
    }

    @Override public void cancel() {
      synchronized (lock) {
        if (done || !started) return;
        done = true;
      }
      PageHttpEngine.this.finished();
      b.executor.execute(() -> b.callback.onCanceled(this, info));
    }

    private void fail(HttpException e) {
      synchronized (lock) {
        if (done) return;
        done = true;
      }
      PageHttpEngine.this.finished();
      b.executor.execute(() -> b.callback.onFailed(this, info, e));
    }

    @Override public boolean isDone() {
      synchronized (lock) {
        return done;
      }
    }
  }
}
