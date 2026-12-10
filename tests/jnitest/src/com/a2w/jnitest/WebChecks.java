package com.a2w.jnitest;

import android.content.Context;
import android.graphics.PixelFormat;
import android.net.Uri;
import android.view.WindowManager;
import android.webkit.WebMessage;
import android.webkit.WebMessagePort;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

/** A WebView: page callbacks, titles, a link the app takes over, find in page, history, zoom, a web message channel. */
final class WebChecks {
  private WebChecks() {}
  static void run(final MainActivity t) {
    try {
      final WindowManager wm = (WindowManager) t.getApplicationContext().getSystemService(Context.WINDOW_SERVICE);
      final FrameLayout frame = new FrameLayout(t);
      final WebView web = new WebView(t);
      web.getSettings().setJavaScriptEnabled(true);
      frame.addView(web, new FrameLayout.LayoutParams(200, 200));
      final StringBuilder log = new StringBuilder();
      final int[] step = {0};
      final String one = "<html><head><title>One</title></head><body><p>apple banana apple</p><a id=l href='https://example.invalid/next'>next</a>"
          + "<script>onmessage=function(e){if(e.ports.length)e.ports[0].postMessage('echo:'+e.data);};</script></body></html>";
      final String two = "<html><head><title>Two</title></head><body>two</body></html>";
      web.setWebViewClient(new WebViewClient() {
        @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
          log.append("override:").append(request.getUrl()).append(' ');
          return true;
        }
        @Override public void onScaleChanged(WebView view, float oldScale, float newScale) { log.append("scale:").append(newScale).append(' '); }
        @Override public void onPageFinished(final WebView view, String url) {
          step[0]++;
          log.append("finished:").append(view.getTitle()).append(' ');
          if (step[0] == 1) {
            view.setFindListener((active, count, done) -> log.append("find:").append(active).append('/').append(count).append(' '));
            view.findAllAsync("apple");
            view.evaluateJavascript("document.getElementById('l').click(); 1", null);
            log.append("height:").append(view.getContentHeight() > 0).append(' ');
            view.zoomIn();
            final WebMessagePort[] ports = view.createWebMessageChannel();
            ports[0].setWebMessageCallback(new WebMessagePort.WebMessageCallback() {
              @Override public void onMessage(WebMessagePort port, WebMessage message) {
                log.append("message:").append(message.getData()).append(' ');
                view.loadDataWithBaseURL(null, two, "text/html", "utf-8", null);
              }
            });
            view.postWebMessage(new WebMessage("hi", new WebMessagePort[] {ports[1]}), Uri.parse("*"));
          } else if (step[0] == 2) {
            log.append("back:").append(view.canGoBack()).append(view.copyBackForwardList().getSize()).append(' ');
            view.goBack();
          } else if (step[0] == 3) {
            boolean ok = log.toString().contains("override:https://example.invalid/next") && log.toString().contains("find:0/2")
                && log.toString().contains("message:echo:hi") && log.toString().contains("finished:Two") && log.toString().contains("back:true2")
                && "One".equals(view.getTitle()) && view.canGoForward() && view.copyBackForwardList().getCurrentIndex() == 0
                && log.toString().contains("scale:1.25") && log.toString().contains("height:true");
            wm.removeView(frame);
            t.check("WebView: page callbacks, titles, shouldOverrideUrlLoading, find, history, zoom, web messages", ok, log.toString());
          }
        }
      });
      wm.addView(frame, new WindowManager.LayoutParams(220, 220, WindowManager.LayoutParams.TYPE_APPLICATION, 0, PixelFormat.OPAQUE));
      web.loadDataWithBaseURL(null, one, "text/html", "utf-8", null);
      new android.os.Handler().postDelayed(() -> { if (step[0] < 3) t.check("WebView", false, "stuck at " + step[0] + ": " + log); }, 8000);
    } catch (Throwable e) { t.check("WebView", false, String.valueOf(e)); android.util.Log.e("JNITEST", "web", e); }
  }
}
