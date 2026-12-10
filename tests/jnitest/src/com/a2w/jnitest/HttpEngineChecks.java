package com.a2w.jnitest;

import android.net.http.BidirectionalStream;
import android.net.http.HttpEngine;
import android.net.http.HttpException;
import android.net.http.HttpResponseCache;
import android.net.http.UploadDataProvider;
import android.net.http.UploadDataSink;
import android.net.http.UrlRequest;
import android.net.http.UrlResponseInfo;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.ByteBuffer;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * HTTP through the page (the server of the page's own files): HttpEngine's UrlRequest (a GET, a 404, an upload and a
 * cancel), a BidirectionalStream, and HttpResponseCache serving or revalidating a repeated GET.
 */
final class HttpEngineChecks {
  private HttpEngineChecks() {}

  /** a request's outcome: its status and body, or how it ended */
  static final class Outcome implements UrlRequest.Callback {
    final CountDownLatch done = new CountDownLatch(1);
    final ByteArrayOutputStream body = new ByteArrayOutputStream();
    volatile int status = -1;
    volatile String end = "";
    @Override public void onRedirectReceived(UrlRequest r, UrlResponseInfo info, String location) { r.followRedirect(); }
    @Override public void onResponseStarted(UrlRequest r, UrlResponseInfo info) {
      status = info.getHttpStatusCode();
      r.read(ByteBuffer.allocateDirect(4096));
    }
    @Override public void onReadCompleted(UrlRequest r, UrlResponseInfo info, ByteBuffer buf) {
      buf.flip();
      byte[] b = new byte[buf.remaining()];
      buf.get(b);
      body.write(b, 0, b.length);
      buf.clear();
      r.read(buf);
    }
    @Override public void onSucceeded(UrlRequest r, UrlResponseInfo info) { end = "succeeded"; done.countDown(); }
    @Override public void onFailed(UrlRequest r, UrlResponseInfo info, HttpException e) { end = "failed " + e; done.countDown(); }
    @Override public void onCanceled(UrlRequest r, UrlResponseInfo info) { end = "canceled"; done.countDown(); }
  }

  static void run(final MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean ok;
      ExecutorService ex = Executors.newSingleThreadExecutor();
      try {
        String page = System.getProperty("a2w.page.url");
        String res = new URL(new URL(page), "res.json").toString(), missing = new URL(new URL(page), "no-such-file.bin").toString();
        HttpEngine.Builder builder = new HttpEngine.Builder(t);
        HttpEngine engine = builder.build();
        boolean ua = builder.getDefaultUserAgent().startsWith("com.a2w.jnitest/1.0 (Linux; U; Android") && builder.getDefaultUserAgent().contains("Cronet/");

        Outcome get = new Outcome();
        engine.newUrlRequestBuilder(res, ex, get).build().start();
        get.done.await(20, TimeUnit.SECONDS);
        String json = new String(get.body.toByteArray(), "UTF-8");
        boolean getOk = get.end.equals("succeeded") && get.status == 200 && json.startsWith("{");
        b.append(" get=").append(getOk);

        Outcome notFound = new Outcome();
        engine.newUrlRequestBuilder(missing, ex, notFound).build().start();
        notFound.done.await(20, TimeUnit.SECONDS);
        boolean nf = notFound.end.equals("succeeded") && notFound.status == 404;
        b.append(" 404=").append(nf);

        final byte[] data = "upload body".getBytes("UTF-8");
        Outcome post = new Outcome();
        engine.newUrlRequestBuilder(res, ex, post).setUploadDataProvider(new UploadDataProvider() {
          @Override public long getLength() { return data.length; }
          @Override public void read(UploadDataSink sink, ByteBuffer buf) {
            buf.put(data);
            sink.onReadSucceeded(false);
          }
          @Override public void rewind(UploadDataSink sink) { sink.onRewindSucceeded(); }
        }, ex).build().start();
        post.done.await(20, TimeUnit.SECONDS);
        boolean upload = post.end.equals("succeeded") && post.status == 501;   // the page's server takes no POST
        b.append(" upload=").append(upload).append(upload ? "" : "(" + post.end + "," + post.status + ")");

        Outcome cancel = new Outcome();
        UrlRequest c = engine.newUrlRequestBuilder(res, ex, cancel).build();
        c.start();
        c.cancel();
        cancel.done.await(20, TimeUnit.SECONDS);
        boolean canceled = cancel.end.equals("canceled") && c.isDone();
        b.append(" cancel=").append(canceled);

        final CountDownLatch streamDone = new CountDownLatch(1);
        final StringBuilder events = new StringBuilder();
        BidirectionalStream s = engine.newBidirectionalStreamBuilder(res, ex, new BidirectionalStream.Callback() {
          @Override public void onStreamReady(BidirectionalStream st) {
            events.append("ready ");
            ByteBuffer buf = ByteBuffer.allocateDirect(4);
            buf.put(new byte[] {1, 2, 3, 4}).flip();
            st.write(buf, true);
            st.flush();
          }
          @Override public void onResponseHeadersReceived(BidirectionalStream st, UrlResponseInfo info) {
            events.append("headers:").append(info.getHttpStatusCode()).append(' ');
            st.read(ByteBuffer.allocateDirect(65536));
          }
          @Override public void onReadCompleted(BidirectionalStream st, UrlResponseInfo info, ByteBuffer buf, boolean end) {
            events.append("read").append(end ? "(end) " : " ");
            if (!end) {
              buf.clear();
              st.read(buf);
            }
          }
          @Override public void onWriteCompleted(BidirectionalStream st, UrlResponseInfo info, ByteBuffer buf, boolean end) { events.append("written "); }
          @Override public void onResponseTrailersReceived(BidirectionalStream st, UrlResponseInfo info, android.net.http.HeaderBlock trailers) {}
          @Override public void onSucceeded(BidirectionalStream st, UrlResponseInfo info) { events.append("succeeded"); streamDone.countDown(); }
          @Override public void onFailed(BidirectionalStream st, UrlResponseInfo info, HttpException e) { events.append("failed ").append(e); streamDone.countDown(); }
          @Override public void onCanceled(BidirectionalStream st, UrlResponseInfo info) { events.append("canceled"); streamDone.countDown(); }
        }).build();
        s.start();
        streamDone.await(20, TimeUnit.SECONDS);
        boolean stream = events.toString().startsWith("ready written headers:501 read") && events.toString().endsWith("succeeded");
        b.append(" stream=").append(stream).append(stream ? "" : "(" + events + ")");
        engine.shutdown();

        // HttpResponseCache: the second GET is served by the cache, fresh or revalidated
        HttpResponseCache cache = HttpResponseCache.install(new java.io.File(t.getCacheDir(), "http"), 1 << 20);
        for (int i = 0; i < 2; i++) {
          HttpURLConnection conn = (HttpURLConnection) new URL(res).openConnection();
          InputStream in = conn.getInputStream();
          while (in.read() != -1) { }
          in.close();
        }
        boolean cached = cache.getRequestCount() == 2 && cache.getHitCount() == 1 && cache.size() > 0 && HttpResponseCache.getInstalled() == cache;
        b.append(" cache=").append(cached).append(cached ? "" : "(" + cache.getRequestCount() + "/" + cache.getHitCount() + "/" + cache.getNetworkCount() + ")");
        cache.delete();
        ok = ua && getOk && nf && upload && canceled && stream && cached;
        if (!ua) b.append(" ua=").append(builder.getDefaultUserAgent());
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "httpengine", e);
        b.append(" ").append(e);
        ok = false;
      }
      ex.shutdown();
      final boolean result = ok;
      new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> t.check(
          "HttpEngine: UrlRequest (GET, 404, upload, cancel), BidirectionalStream, HttpResponseCache", result, b.toString()));
    }).start();
  }
}
