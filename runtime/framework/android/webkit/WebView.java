package android.webkit;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Picture;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.util.AttributeSet;
import android.view.View;
import android.widget.AbsoluteLayout;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.teavm.jso.JSBody;

/**
 * A WebView as an iframe placed over its view on the page. Pages of the app's own (asset pages served beside the page,
 * loaded data) are same-origin: their links ask shouldOverrideUrlLoading, and titles, find-in-page, scrolling, hit
 * tests and JavaScript interfaces reach into them; pages of other origins load and run, but only scripts posted to
 * them get in. The back/forward list is kept here: going back reloads the earlier entry.
 */
public class WebView extends AbsoluteLayout implements android.view.ViewTreeObserver.OnGlobalFocusChangeListener,
    android.view.ViewGroup.OnHierarchyChangeListener {
  public static final int RENDERER_PRIORITY_BOUND = 1;
  public static final int RENDERER_PRIORITY_IMPORTANT = 2;
  public static final int RENDERER_PRIORITY_WAIVED = 0;
  public static final String SCHEME_GEO = "geo:0,0?q=";
  public static final String SCHEME_MAILTO = "mailto:";
  public static final String SCHEME_TEL = "tel:";
  static final HashMap<Integer, WebView> live = new HashMap<>();
  static final ArrayList<WebView> drawn = new ArrayList<>();
  static int nextId = 1;
  private static String sDataDirectorySuffix;
  final int mId = nextId++;
  final WebSettings mSettings = new WebSettings();
  WebViewClient mClient = new WebViewClient();
  WebChromeClient mChrome;
  String mUrl, mPendingUrl, mPendingData, mBase;
  boolean mCreated, mShown;
  int lx = -1, ly, lw, lh;
  private final Looper mLooper = Looper.myLooper() != null ? Looper.myLooper() : Looper.getMainLooper();

  // ---------------------------------------------------------------- the back/forward list
  static final class Item extends WebHistoryItem {
    private static int sNextId = 1;
    final int id = sNextId++;
    final String url, originalUrl, data, base;
    String title;
    Item(String url, String originalUrl, String data, String base) { this.url = url; this.originalUrl = originalUrl; this.data = data; this.base = base; }
    @Override public int getId() { return id; }
    @Override public String getUrl() { return url; }
    @Override public String getOriginalUrl() { return originalUrl; }
    @Override public String getTitle() { return title == null ? url : title; }
    @Override public Bitmap getFavicon() { return null; }
    @Override protected Item clone() { Item i = new Item(url, originalUrl, data, base); i.title = title; return i; }
  }
  static final class History extends WebBackForwardList {
    final ArrayList<Item> items = new ArrayList<>();
    int index = -1;
    @Override public synchronized WebHistoryItem getCurrentItem() { return index < 0 ? null : items.get(index); }
    @Override public synchronized int getCurrentIndex() { return index; }
    @Override public synchronized WebHistoryItem getItemAtIndex(int i) { return i < 0 || i >= items.size() ? null : items.get(i); }
    @Override public synchronized int getSize() { return items.size(); }
    @Override protected synchronized History clone() {
      History h = new History();
      for (Item i : items) h.items.add(i.clone());
      h.index = index;
      return h;
    }
  }
  private final History mHistory = new History();
  /** the entry a back/forward navigation is loading (-1: a new page) */
  private int mHistoryTarget = -1;
  /** the page being loaded (its URL, or the data and base of loaded data) */
  private String mLoadingUrl, mLoadingData, mLoadingBase, mLoadingOriginal;
  private boolean mReload;

  public WebView(Context c) { this(c, null); }
  public WebView(Context c, AttributeSet a) { this(c, a, android.R.attr.webViewStyle); }
  public WebView(Context c, AttributeSet a, int d) { this(c, a, d, 0); }
  public WebView(Context c, AttributeSet a, int d, int r) { super(c, a, d); init(); }
  @Deprecated public WebView(Context c, AttributeSet a, int d, boolean privateBrowsing) { this(c, a, d); }
  void init() {
    CookieSyncManager.setGetInstanceIsAllowed();
    // (apps targeting KitKat or below accept third-party cookies by default)
    mThirdPartyCookies = getContext().getApplicationInfo() != null && getContext().getApplicationInfo().targetSdkVersion < android.os.Build.VERSION_CODES.LOLLIPOP;
    setWillNotDraw(false);
    setFocusable(true);
    setFocusableInTouchMode(true);
  }

  public WebSettings getSettings() { return mSettings; }
  public void setWebViewClient(WebViewClient c) { mClient = c == null ? new WebViewClient() : c; }
  public WebViewClient getWebViewClient() { return mClient; }
  public void setWebChromeClient(WebChromeClient c) { mChrome = c; }
  public WebChromeClient getWebChromeClient() { return mChrome; }
  final HashMap<String, Object> mInterfaces = new HashMap<>();

  // ---------------------------------------------------------------- loading
  public void loadUrl(String url, Map<String, String> headers) { loadUrl(url); }
  public void loadUrl(String url) {
    if (url != null && url.regionMatches(true, 0, "javascript:", 0, 11)) {
      if (mCreated) evalJS(mId, url.substring(11), true);
      return;
    }
    mHistoryTarget = -1;
    load(url, url, null, null);
  }
  public void postUrl(String url, byte[] postData) {
    if (!URLUtil.isNetworkUrl(url)) { loadUrl(url); return; }
    mHistoryTarget = -1;
    mUrl = url;
    mDocUrl = url;
    mLoadingUrl = url; mLoadingOriginal = url; mLoadingData = null; mLoadingBase = null;
    if (!mCreated) { mPendingUrl = url; mPendingData = null; return; }
    started(url);
    postJS(mId, url, postData == null ? "" : new String(postData, java.nio.charset.StandardCharsets.UTF_8));
  }
  /** the data is a data: URL's content: base64 when the encoding is "base64", else URL-encoded (%xx escapes) */
  public void loadData(String data, String mime, String enc) {
    boolean base64 = enc != null && enc.trim().equalsIgnoreCase("base64");
    loadDataWithBaseURL(null, dataUrlContent(data, mime, base64), mime, "utf-8", null);
  }
  /** the data as it is (encoding: its charset); with a data: base URL, as loadData (the history URL is ignored) */
  public void loadDataWithBaseURL(String base, String data, String mime, String enc, String historyUrl) {
    if (base != null && base.regionMatches(true, 0, "data:", 0, 5)) { loadData(data, mime, enc); return; }
    mHistoryTarget = -1;
    load(historyUrl != null ? historyUrl : "about:blank", null, data == null ? "" : data, base);
  }
  /** the text a data: URL's content stands for: base64, or %xx escapes as octets (other characters as UTF-8), read in
   *  the charset the MIME type names (UTF-8 when none); content that is not base64 shows nothing, as in Chromium */
  static String dataUrlContent(String data, String mime, boolean base64) {
    if (data == null) return "";
    java.nio.charset.Charset cs = java.nio.charset.StandardCharsets.UTF_8;
    int at = mime == null ? -1 : mime.toLowerCase(java.util.Locale.ROOT).indexOf("charset=");
    if (at >= 0) {
      try { cs = java.nio.charset.Charset.forName(mime.substring(at + 8).split("[;\\s]")[0].replace("\"", "")); }
      catch (RuntimeException e) { /* an unknown charset: UTF-8 */ }
    }
    byte[] b;
    if (base64) {
      try { b = android.util.Base64.decode(data, android.util.Base64.DEFAULT); } catch (IllegalArgumentException e) { return ""; }
    } else {
      byte[] in = data.getBytes(java.nio.charset.StandardCharsets.UTF_8);
      java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream(in.length);
      for (int i = 0; i < in.length; i++) {
        int h = i + 2 < in.length && in[i] == '%' ? Character.digit(in[i + 1], 16) : -1, l = h >= 0 ? Character.digit(in[i + 2], 16) : -1;
        if (l >= 0) { out.write(h * 16 + l); i += 2; } else out.write(in[i]);
      }
      b = out.toByteArray();
    }
    return new String(b, cs);
  }
  private void load(String url, String original, String data, String base) {
    mUrl = data != null ? (base != null && !base.startsWith("data:") ? base : "about:blank") : url;
    mDocUrl = mUrl;
    mLoadingUrl = data != null ? mUrl : url;
    mLoadingOriginal = original != null ? original : mLoadingUrl;
    mLoadingData = data;
    mLoadingBase = base;
    if (data != null) mBase = base;
    if (!mCreated) {
      if (data != null) { mPendingData = data; mPendingUrl = null; } else { mPendingUrl = url; mPendingData = null; }
      return;
    }
    started(mUrl);
    if (data != null) loadDataJS(mId, data, base); else loadUrlJS(mId, url);
  }
  private void started(String url) {
    // a geolocation prompt of the page navigated away from is withdrawn
    if (mGeoPrompts > 0) { mGeoPrompts = 0; if (mChrome != null) mChrome.onGeolocationPermissionsHidePrompt(); }
    mClient.onPageStarted(this, url, null);
    if (mChrome != null) mChrome.onProgressChanged(this, 10);
  }
  public String getUrl() { return mUrl; }
  public String getOriginalUrl() {
    WebHistoryItem i = mHistory.getCurrentItem();
    return i != null ? i.getOriginalUrl() : mUrl;
  }
  public String getTitle() {
    WebHistoryItem i = mHistory.getCurrentItem();
    return i != null ? i.getTitle() : null;
  }
  public Bitmap getFavicon() { return null; }
  public int getProgress() { return mLoadingUrl != null && mPendingUrl == null && mPendingData == null && loading() ? 10 : 100; }
  private boolean loading() { return mCreated && loadingJS(mId); }
  public void reload() {
    Item cur = (Item) mHistory.getCurrentItem();
    if (cur == null) { if (mUrl != null && mCreated) loadUrlJS(mId, mUrl); return; }
    mReload = true;
    mHistoryTarget = mHistory.index;
    load(cur.url, cur.originalUrl, cur.data, cur.base);
  }
  public void stopLoading() { if (mCreated) stopJS(mId); }

  // ---------------------------------------------------------------- history
  public boolean canGoBack() { return canGoBackOrForward(-1); }
  public boolean canGoForward() { return canGoBackOrForward(1); }
  public boolean canGoBackOrForward(int steps) {
    int t = mHistory.index + steps;
    return steps != 0 && t >= 0 && t < mHistory.items.size();
  }
  public void goBack() { goBackOrForward(-1); }
  public void goForward() { goBackOrForward(1); }
  public void goBackOrForward(int steps) {
    if (!canGoBackOrForward(steps)) return;
    mHistoryTarget = mHistory.index + steps;
    Item i = mHistory.items.get(mHistoryTarget);
    load(i.url, i.originalUrl, i.data, i.base);
  }
  public void clearHistory() {
    synchronized (mHistory) {
      Item cur = (Item) mHistory.getCurrentItem();
      mHistory.items.clear();
      mHistory.index = -1;
      if (cur != null) { mHistory.items.add(cur); mHistory.index = 0; }
    }
  }
  public WebBackForwardList copyBackForwardList() { return mHistory.clone(); }
  /** the back/forward list (URLs, titles, loaded data) into the bundle */
  public WebBackForwardList saveState(Bundle outState) {
    if (outState == null) throw new NullPointerException();
    if (mHistory.getSize() == 0) return null;
    ArrayList<String> urls = new ArrayList<>(), originals = new ArrayList<>(), titles = new ArrayList<>(), datas = new ArrayList<>(), bases = new ArrayList<>();
    for (Item i : mHistory.items) { urls.add(i.url); originals.add(i.originalUrl); titles.add(i.title); datas.add(i.data); bases.add(i.base); }
    outState.putStringArrayList("a2w.webview.urls", urls);
    outState.putStringArrayList("a2w.webview.originals", originals);
    outState.putStringArrayList("a2w.webview.titles", titles);
    outState.putStringArrayList("a2w.webview.data", datas);
    outState.putStringArrayList("a2w.webview.bases", bases);
    outState.putInt("a2w.webview.index", mHistory.index);
    return copyBackForwardList();
  }
  public WebBackForwardList restoreState(Bundle inState) {
    if (inState == null) throw new NullPointerException();
    ArrayList<String> urls = inState.getStringArrayList("a2w.webview.urls");
    if (urls == null || urls.isEmpty()) return null;
    ArrayList<String> originals = inState.getStringArrayList("a2w.webview.originals"), titles = inState.getStringArrayList("a2w.webview.titles"),
        datas = inState.getStringArrayList("a2w.webview.data"), bases = inState.getStringArrayList("a2w.webview.bases");
    synchronized (mHistory) {
      mHistory.items.clear();
      for (int k = 0; k < urls.size(); k++) {
        Item i = new Item(urls.get(k), originals.get(k), datas.get(k), bases.get(k));
        i.title = titles.get(k);
        mHistory.items.add(i);
      }
      mHistory.index = Math.min(inState.getInt("a2w.webview.index", urls.size() - 1), urls.size() - 1);
    }
    Item cur = mHistory.items.get(mHistory.index);
    mHistoryTarget = mHistory.index;
    load(cur.url, cur.originalUrl, cur.data, cur.base);
    return copyBackForwardList();
  }
  /** a page finished loading: the back/forward list and the clients */
  private void finished(String url, String title) {
    String finalUrl = url != null && !url.equals("about:srcdoc") && !url.isEmpty() ? url : mUrl;
    boolean reload = mReload;
    mReload = false;
    synchronized (mHistory) {
      if (mHistoryTarget >= 0 && mHistoryTarget < mHistory.items.size()) {
        mHistory.index = mHistoryTarget;
      } else {
        Item cur = (Item) mHistory.getCurrentItem();
        boolean same = cur != null && cur.url.equals(finalUrl) && (mLoadingData == null || mLoadingData.equals(cur.data));
        if (!same) {
          while (mHistory.items.size() > mHistory.index + 1) mHistory.items.remove(mHistory.items.size() - 1);
          mHistory.items.add(new Item(finalUrl, mLoadingOriginal != null && mLoadingData == null ? mLoadingOriginal : finalUrl, mLoadingData, mLoadingBase));
          mHistory.index = mHistory.items.size() - 1;
        } else {
          reload = true;
        }
      }
      if (title != null && !title.isEmpty()) ((Item) mHistory.getCurrentItem()).title = title;
    }
    mHistoryTarget = -1;
    mUrl = finalUrl;
    if (url != null && !url.isEmpty() && !url.startsWith("about:")) mDocUrl = url;
    mLoadingUrl = null;
    a2w.WebProvider.visited(mDocUrl);
    mClient.doUpdateVisitedHistory(this, finalUrl, reload);
    mClient.onPageCommitVisible(this, finalUrl);
    if (mChrome != null) {
      mChrome.onProgressChanged(this, 100);
      if (title != null && !title.isEmpty()) mChrome.onReceivedTitle(this, title);
    }
    mClient.onPageFinished(this, finalUrl);
    if (mPictureListener != null) mPictureListener.onNewPicture(this, null);
  }

  // ---------------------------------------------------------------- scripts
  public void addJavascriptInterface(Object o, String name) {
    mInterfaces.put(name, o);
    if (mCreated) ifaceJS(mId, name, true);
  }
  public void removeJavascriptInterface(String name) { mInterfaces.remove(name); if (mCreated) ifaceJS(mId, name, false); }
  public void evaluateJavascript(String script, ValueCallback<String> cb) {
    String r = mCreated ? evalJS(mId, script, false) : "null";
    if (cb != null) post(() -> cb.onReceiveValue(r));
  }
  public static void setWebContentsDebuggingEnabled(boolean b) {}
  /** from a page: window.<name>.<method>(args) (args and result as JSON) */
  public static String jsCall(int id, String name, String method, String argsJson) {
    WebView w = live.get(id);
    Object o = w == null ? null : w.mInterfaces.get(name);
    if (o == null) return "undefined";
    try {
      org.json.JSONArray a = new org.json.JSONArray(argsJson);
      for (Class<?> k = o.getClass(); k != null; k = k.getSuperclass()) {
        int mid = a2w.Reflection.method(k, method, a.length());
        if (mid <= 0) continue;
        Class<?>[] ps = a2w.Reflection.methodParams(mid);
        Object[] args = new Object[ps.length];
        for (int i = 0; i < ps.length; i++) args[i] = fromJs(a.isNull(i) ? null : a.get(i), ps[i]);
        Object r = a2w.Reflection.invoke(mid, o, args);
        if (r == null) return "null";
        if (r instanceof Number || r instanceof Boolean) return String.valueOf(r);
        return org.json.JSONObject.quote(String.valueOf(r));
      }
      android.util.Log.w("WebView", "no JavaScript interface method " + name + "." + method);
    } catch (Throwable e) {
      android.util.Log.e("WebView", "JavaScript interface " + name + "." + method + " threw", e);
    }
    return "undefined";
  }
  static Object fromJs(Object v, Class<?> t) {
    if (t == String.class) return v == null ? (Object) null : v instanceof String ? v : String.valueOf(v);
    double d = v instanceof Number ? ((Number) v).doubleValue() : v instanceof Boolean ? (((Boolean) v) ? 1 : 0) : parse(v);
    if (t == int.class || t == Integer.class) return (int) d;
    if (t == long.class || t == Long.class) return (long) d;
    if (t == float.class || t == Float.class) return (float) d;
    if (t == double.class || t == Double.class) return d;
    if (t == short.class || t == Short.class) return (short) d;
    if (t == byte.class || t == Byte.class) return (byte) d;
    if (t == char.class || t == Character.class) return (char) d;
    if (t == boolean.class || t == Boolean.class) return v instanceof Boolean ? v : d != 0;
    return v;
  }
  static double parse(Object v) { try { return v == null ? 0 : Double.parseDouble(String.valueOf(v)); } catch (NumberFormatException e) { return 0; } }

  /** a link in a same-origin page: whether the app takes the navigation over (else the page loads it) */
  public static boolean shouldOverride(int id, String url) {
    WebView w = live.get(id);
    if (w == null || url == null) return false;
    final Uri uri = Uri.parse(url);
    WebResourceRequest req = new WebResourceRequest() {
      @Override public Uri getUrl() { return uri; }
      @Override public boolean isForMainFrame() { return true; }
      @Override public boolean isRedirect() { return false; }
      @Override public boolean hasGesture() { return true; }
      @Override public String getMethod() { return "GET"; }
      @Override public Map<String, String> getRequestHeaders() { return new HashMap<>(); }
    };
    if (w.mClient.shouldOverrideUrlLoading(w, req)) return true;
    // the page navigates on: a new entry
    w.mHistoryTarget = -1;
    w.mUrl = url;
    w.mDocUrl = url;
    w.mLoadingUrl = url; w.mLoadingOriginal = url; w.mLoadingData = null; w.mLoadingBase = null;
    w.started(url);
    return false;
  }

  // ---------------------------------------------------------------- find, zoom, scrolling
  private FindListener mFindListener;
  private String mFindText;
  private int mFindCount, mFindActive;
  public void setFindListener(FindListener listener) { mFindListener = listener; }
  @Deprecated public int findAll(String find) {
    mFindText = find;
    mFindCount = mCreated && find != null && !find.isEmpty() ? findJS(mId, find) : 0;
    mFindActive = mFindCount > 0 ? 0 : -1;
    if (mFindCount > 0) findNextJS(mId, find, true);
    return mFindCount;
  }
  /** counts the matches (in a same-origin page) and selects the first; the listener hears the result */
  public void findAllAsync(String find) {
    final int count = findAll(find);
    post(() -> { if (mFindListener != null) mFindListener.onFindResultReceived(count > 0 ? 0 : 0, count, true); });
  }
  public void findNext(boolean forward) {
    if (mFindText == null || mFindCount == 0) return;
    mFindActive = ((mFindActive + (forward ? 1 : -1)) % mFindCount + mFindCount) % mFindCount;
    if (mCreated) findNextJS(mId, mFindText, forward);
    final int active = mFindActive, count = mFindCount;
    post(() -> { if (mFindListener != null) mFindListener.onFindResultReceived(active, count, true); });
  }
  public void clearMatches() {
    mFindText = null;
    mFindCount = 0;
    if (mCreated) clearFindJS(mId);
  }
  /** (no find dialog on the page) */
  @Deprecated public boolean showFindDialog(String text, boolean showIme) { return false; }
  @Deprecated public static String findAddress(String addr) { return FindAddress.findAddress(addr); }

  private float mScale = 1, mInitialScale;
  static final float MIN_SCALE = 0.25f, MAX_SCALE = 5f;
  public void setInitialScale(int scaleInPercent) {
    mInitialScale = scaleInPercent / 100f;
    if (scaleInPercent > 0) setScale(mInitialScale);
  }
  @Deprecated public float getScale() { return mScale; }
  public boolean canZoomIn() { return mScale < MAX_SCALE - 0.001f; }
  public boolean canZoomOut() { return mScale > MIN_SCALE + 0.001f; }
  public boolean zoomIn() { if (!canZoomIn()) return false; setScale(mScale * 1.25f); return true; }
  public boolean zoomOut() { if (!canZoomOut()) return false; setScale(mScale * 0.8f); return true; }
  public void zoomBy(float zoomFactor) {
    if (zoomFactor < 0.01f) throw new IllegalArgumentException("zoomFactor must be greater than 0.01.");
    if (zoomFactor > 100.0f) throw new IllegalArgumentException("zoomFactor must be less than 100.");
    setScale(mScale * zoomFactor);
  }
  private void setScale(float scale) {
    scale = Math.max(MIN_SCALE, Math.min(MAX_SCALE, scale));
    if (scale == mScale) return;
    float old = mScale;
    mScale = scale;
    if (mCreated) zoomJS(mId, scale);
    mClient.onScaleChanged(this, old, scale);
  }
  @Deprecated public void invokeZoomPicker() {}
  @Deprecated public View getZoomControls() { return null; }
  /** the page's height in CSS pixels (a same-origin page's; of another origin, the view's) */
  public int getContentHeight() {
    int h = mCreated ? contentHeightJS(mId) : -1;
    if (h >= 0) return h;
    return Math.round(getHeight() / getResources().getDisplayMetrics().density);
  }
  public boolean pageUp(boolean top) { return mCreated && scrollPageJS(mId, top ? -2 : -1); }
  public boolean pageDown(boolean bottom) { return mCreated && scrollPageJS(mId, bottom ? 2 : 1); }
  public void flingScroll(int vx, int vy) {
    float d = getResources().getDisplayMetrics().density;
    if (mCreated) flingJS(mId, vx / d, vy / d);
  }
  @Deprecated public int getVisibleTitleHeight() { return 0; }
  public void setHorizontalScrollbarOverlay(boolean overlay) { mHOverlay = overlay; }
  public void setVerticalScrollbarOverlay(boolean overlay) { mVOverlay = overlay; }
  public boolean overlayHorizontalScrollbar() { return mHOverlay; }
  @Deprecated public boolean overlayVerticalScrollbar() { return mVOverlay; }
  private boolean mHOverlay = true, mVOverlay;
  public void setMapTrackballToArrowKeys(boolean setMap) {}

  // ---------------------------------------------------------------- hit tests
  public static class HitTestResult {
    public static final int UNKNOWN_TYPE = 0;
    @Deprecated public static final int ANCHOR_TYPE = 1;
    public static final int PHONE_TYPE = 2;
    public static final int GEO_TYPE = 3;
    public static final int EMAIL_TYPE = 4;
    public static final int IMAGE_TYPE = 5;
    @Deprecated public static final int IMAGE_ANCHOR_TYPE = 6;
    public static final int SRC_ANCHOR_TYPE = 7;
    public static final int SRC_IMAGE_ANCHOR_TYPE = 8;
    public static final int EDIT_TEXT_TYPE = 9;
    private int mType = UNKNOWN_TYPE;
    private String mExtra;
    /** (hidden) */
    public HitTestResult() {}
    /** (hidden) */
    public void setType(int type) { mType = type; }
    /** (hidden) */
    public void setExtra(String extra) { mExtra = extra; }
    public int getType() { return mType; }
    public String getExtra() { return mExtra; }
  }
  /** what was last touched in a same-origin page (a link, an image, a text field ...) */
  public HitTestResult getHitTestResult() {
    HitTestResult r = new HitTestResult();
    String h = mCreated ? hitJS(mId) : null;
    if (h != null) {
      int bar = h.indexOf('|');
      r.setType(Integer.parseInt(h.substring(0, bar)));
      String extra = h.substring(bar + 1);
      r.setExtra(extra.isEmpty() ? null : extra);
    }
    return r;
  }
  /** the touched link's url, title and image src into the message's data */
  public void requestFocusNodeHref(Message hrefMsg) {
    if (hrefMsg == null) return;
    String[] parts = (mCreated ? focusNodeJS(mId) : "||").split("\\|", -1);
    Bundle data = hrefMsg.getData();
    data.putString("url", parts[0]);
    data.putString("title", parts.length > 1 ? parts[1] : "");
    data.putString("src", parts.length > 2 ? parts[2] : "");
    hrefMsg.setData(data);
    hrefMsg.sendToTarget();
  }
  public void requestImageRef(Message msg) {
    if (msg == null) return;
    String[] parts = (mCreated ? focusNodeJS(mId) : "||").split("\\|", -1);
    Bundle data = msg.getData();
    data.putString("url", parts.length > 2 ? parts[2] : "");
    msg.setData(data);
    msg.sendToTarget();
  }
  public void documentHasImages(Message response) {
    if (response == null) return;
    response.arg1 = mCreated && hasImagesJS(mId) ? 1 : 0;
    response.sendToTarget();
  }

  // ---------------------------------------------------------------- web messages
  /** two connected ports (a MessageChannel of the page): one to keep, one to post to the page */
  public WebMessagePort[] createWebMessageChannel() {
    int[] ids = channelJS();
    return new WebMessagePort[] {Port.of(ids[0]), Port.of(ids[1])};
  }
  /** posts to the page's window (its ports transferred) */
  public void postWebMessage(WebMessage message, Uri targetOrigin) {
    if (message == null || !mCreated) return;
    WebMessagePort[] ports = message.getPorts();
    int[] ids = new int[ports == null ? 0 : ports.length];
    for (int i = 0; i < ids.length; i++) ids[i] = ((Port) ports[i]).take();
    String origin = targetOrigin == null || targetOrigin.toString().isEmpty() || targetOrigin.equals(Uri.EMPTY) ? "*" : targetOrigin.toString();
    postMessageJS(mId, message.getData(), origin, ids);
  }
  /** a port of a page MessageChannel */
  static final class Port extends WebMessagePort {
    static final HashMap<Integer, Port> PORTS = new HashMap<>();
    final int id;
    private boolean mClosed, mTransferred;
    private WebMessageCallback mCallback;
    private Handler mHandler;
    private Port(int id) { this.id = id; }
    static Port of(int id) { Port p = new Port(id); PORTS.put(id, p); return p; }
    int take() {
      if (mClosed) throw new IllegalStateException("Port is already closed");
      if (mTransferred) throw new IllegalStateException("Port is already transferred");
      mTransferred = true;
      PORTS.remove(id);
      return id;
    }
    @Override public void postMessage(WebMessage message) {
      if (mClosed || mTransferred) throw new IllegalStateException("Port is already closed or transferred");
      WebMessagePort[] ports = message.getPorts();
      int[] ids = new int[ports == null ? 0 : ports.length];
      for (int i = 0; i < ids.length; i++) {
        if (ports[i] == this) throw new IllegalStateException("Source port cannot be transferred");
        ids[i] = ((Port) ports[i]).take();
      }
      portPostJS(id, message.getData(), ids);
    }
    @Override public void close() {
      if (mTransferred) throw new IllegalStateException("Port is already transferred");
      if (mClosed) return;
      mClosed = true;
      PORTS.remove(id);
      portCloseJS(id);
    }
    @Override public void setWebMessageCallback(WebMessageCallback callback) { setWebMessageCallback(callback, null); }
    @Override public void setWebMessageCallback(WebMessageCallback callback, Handler handler) {
      if (mClosed || mTransferred) throw new IllegalStateException("Port is already closed or transferred");
      mCallback = callback;
      mHandler = handler;
      portListenJS(id, callback != null);
    }
    void deliver(String data, int[] newPorts) {
      final WebMessageCallback cb = mCallback;
      if (cb == null) return;
      WebMessagePort[] ports = new WebMessagePort[newPorts.length];
      for (int i = 0; i < ports.length; i++) ports[i] = of(newPorts[i]);
      final WebMessage m = new WebMessage(data, ports.length == 0 ? null : ports);
      Runnable r = () -> cb.onMessage(this, m);
      if (mHandler != null) mHandler.post(r); else r.run();
    }
  }
  /** from the page: a message on one of the app's ports */
  public static void portMessage(int port, String data, int[] ports) {
    Port p = Port.PORTS.get(port);
    if (p != null) p.deliver(data, ports);
  }

  // ---------------------------------------------------------------- the rest of the API
  private DownloadListener mDownloadListener;
  private PictureListener mPictureListener;
  private android.view.textclassifier.TextClassifier mTextClassifier;
  private WebViewRenderProcessClient mRenderProcessClient;
  private java.util.concurrent.Executor mRenderProcessExecutor;
  private int mRendererPriority = RENDERER_PRIORITY_IMPORTANT;
  private boolean mRendererWaived;
  /** (downloads in the page go to the browser) */
  public void setDownloadListener(DownloadListener listener) { mDownloadListener = listener; }
  @Deprecated public void setPictureListener(PictureListener listener) { mPictureListener = listener; }
  public void setScrollBarStyle(int s) { super.setScrollBarStyle(s); }
  /** the page's base color, where the page paints no background of its own (white, as in Android; apps over a
   *  GLSurfaceView often make it transparent) */
  private int mBaseColor = 0xFFFFFFFF;
  public void setBackgroundColor(int c) {
    super.setBackgroundColor(c);
    mBaseColor = c;
    if (mCreated) baseColorJS(mId, c);
  }
  public void clearCache(boolean includeDiskFiles) {}
  public void clearFormData() {}
  public void clearSslPreferences() {}
  public static void clearClientCertPreferences(Runnable onCleared) { if (onCleared != null) new Handler(Looper.getMainLooper()).post(onCleared); }
  @Deprecated public void clearView() { if (mCreated) loadDataJS(mId, "", null); }
  @Deprecated public void freeMemory() {}
  public void destroy() { removeOverlay(); }
  public void onPause() {}
  public void onResume() {}
  public void pauseTimers() {}
  public void resumeTimers() {}
  public boolean isPrivateBrowsingEnabled() { return false; }
  /** the page's network state: a same-origin page gets online/offline events */
  public void setNetworkAvailable(boolean networkUp) { if (mCreated) networkJS(mId, networkUp); }
  /** the page's certificate is the browser's to check */
  public android.net.http.SslCertificate getCertificate() { return null; }
  @Deprecated public void setCertificate(android.net.http.SslCertificate certificate) {}
  @Deprecated public void savePassword(String host, String username, String password) {}
  /** (the WebView database keeps them, as in Chromium's WebView) */
  @Deprecated public void setHttpAuthUsernamePassword(String host, String realm, String username, String password) {
    WebViewDatabase.getInstance(getContext()).setHttpAuthUsernamePassword(host, realm, username, password);
  }
  @Deprecated public String[] getHttpAuthUsernamePassword(String host, String realm) {
    return WebViewDatabase.getInstance(getContext()).getHttpAuthUsernamePassword(host, realm);
  }
  @Deprecated public Picture capturePicture() { return new Picture(); }
  @Deprecated public boolean savePicture(Bundle b, java.io.File dest) { return false; }
  @Deprecated public boolean restorePicture(Bundle b, java.io.File src) { return false; }
  /** (no web archive of a page here: the callback gets null) */
  public void saveWebArchive(String filename) {}
  public void saveWebArchive(String basename, boolean autoname, ValueCallback<String> callback) { if (callback != null) post(() -> callback.onReceiveValue(null)); }
  public android.print.PrintDocumentAdapter createPrintDocumentAdapter() { return createPrintDocumentAdapter("default"); }
  /** prints the page as the browser prints it */
  public android.print.PrintDocumentAdapter createPrintDocumentAdapter(String documentName) {
    return new android.print.PrintDocumentAdapter() {
      @Override public void onLayout(android.print.PrintAttributes oldAttributes, android.print.PrintAttributes newAttributes, android.os.CancellationSignal cancel,
          LayoutResultCallback callback, Bundle extras) {
        callback.onLayoutFinished(new android.print.PrintDocumentInfo.Builder(documentName).setContentType(android.print.PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).build(), true);
      }
      @Override public void onWrite(android.print.PageRange[] pages, android.os.ParcelFileDescriptor destination, android.os.CancellationSignal cancel, WriteResultCallback callback) {
        if (mCreated) printJS(mId);
        callback.onWriteFinished(new android.print.PageRange[] {android.print.PageRange.ALL_PAGES});
      }
    };
  }
  public void postVisualStateCallback(long requestId, VisualStateCallback callback) {
    if (callback == null) return;
    invalidate();
    postOnAnimation(() -> callback.onComplete(requestId));
  }
  public android.view.textclassifier.TextClassifier getTextClassifier() {
    if (mTextClassifier != null) return mTextClassifier;
    android.view.textclassifier.TextClassificationManager m = getContext().getSystemService(android.view.textclassifier.TextClassificationManager.class);
    return m != null ? m.getTextClassifier() : android.view.textclassifier.TextClassifier.NO_OP;
  }
  public void setTextClassifier(android.view.textclassifier.TextClassifier textClassifier) { mTextClassifier = textClassifier; }
  public void setRendererPriorityPolicy(int rendererRequestedPriority, boolean waivedWhenNotVisible) {
    mRendererPriority = rendererRequestedPriority;
    mRendererWaived = waivedWhenNotVisible;
  }
  public int getRendererRequestedPriority() { return mRendererPriority; }
  public boolean getRendererPriorityWaivedWhenNotVisible() { return mRendererWaived; }
  public void setWebViewRenderProcessClient(WebViewRenderProcessClient client) { setWebViewRenderProcessClient(null, client); }
  public void setWebViewRenderProcessClient(java.util.concurrent.Executor executor, WebViewRenderProcessClient client) {
    mRenderProcessExecutor = executor;
    mRenderProcessClient = client;
  }
  public WebViewRenderProcessClient getWebViewRenderProcessClient() { return mRenderProcessClient; }
  /** the page renders in the browser: no render process of the app's */
  public WebViewRenderProcess getWebViewRenderProcess() { return null; }
  public Looper getWebViewLooper() { return mLooper; }
  public static ClassLoader getWebViewClassLoader() { return WebView.class.getClassLoader(); }
  /** the browser stands in for the WebView provider package */
  public static android.content.pm.PackageInfo getCurrentWebViewPackage() {
    android.content.pm.PackageInfo p = new android.content.pm.PackageInfo();
    p.packageName = "com.android.webview";
    p.versionName = browserVersionJS();
    p.applicationInfo = new android.content.pm.ApplicationInfo();
    p.applicationInfo.packageName = p.packageName;
    return p;
  }
  public static void setDataDirectorySuffix(String suffix) {
    if (suffix == null || suffix.indexOf('/') >= 0) throw new IllegalArgumentException("Suffix " + suffix + " contains a path separator");
    sDataDirectorySuffix = suffix;
  }
  public static void disableWebView() {}
  /** Safe Browsing is the browser's: the app's WebViews report it unavailable */
  public static void startSafeBrowsing(Context context, ValueCallback<Boolean> callback) {
    if (callback != null) new Handler(Looper.getMainLooper()).post(() -> callback.onReceiveValue(false));
  }
  public static void setSafeBrowsingWhitelist(List<String> hosts, ValueCallback<Boolean> callback) {
    if (callback != null) new Handler(Looper.getMainLooper()).post(() -> callback.onReceiveValue(true));
  }
  public static Uri getSafeBrowsingPrivacyPolicyUrl() { return Uri.parse("https://www.google.com/chrome/privacy/"); }
  @Deprecated public static void enablePlatformNotifications() {}
  /** (hidden, deprecated) as AOSP's: plugins are gone, an empty list */
  @Deprecated public synchronized PluginList getPluginList() { return new PluginList(); }
  @Deprecated public static void disablePlatformNotifications() {}
  @Deprecated public void refreshPlugins(boolean reloadOpenPages) {}
  @Deprecated public void debugDump() {}
  @Deprecated public void emulateShiftHeld() {}
  public void enableSlowWholeDocumentDraw() {}
  @Deprecated @Override public void onChildViewAdded(View parent, View child) {}
  @Deprecated @Override public void onChildViewRemoved(View p, View child) {}
  @Deprecated @Override public void onGlobalFocusChanged(View oldFocus, View newFocus) {}

  public interface FindListener { void onFindResultReceived(int activeMatchOrdinal, int numberOfMatches, boolean isDoneCounting); }
  @Deprecated public interface PictureListener { @Deprecated void onNewPicture(WebView view, Picture picture); }
  public static abstract class VisualStateCallback {
    public VisualStateCallback() {}
    public abstract void onComplete(long requestId);
  }
  public class WebViewTransport {
    private WebView mWebview;
    public WebViewTransport() {}
    public synchronized void setWebView(WebView webview) { mWebview = webview; }
    public synchronized WebView getWebView() { return mWebview; }
  }

  // ---------------------------------------------------------------- the page's iframe
  @Override protected void onAttachedToWindow() {
    super.onAttachedToWindow();
    if (!mCreated) {
      mCreated = true;
      live.put(mId, this);
      createJS(mId);
      for (String n : mInterfaces.keySet()) ifaceJS(mId, n, true);
      if (mScale != 1) zoomJS(mId, mScale);
      if (mBaseColor != 0xFFFFFFFF) baseColorJS(mId, mBaseColor);
      if (mPendingUrl != null) { String u = mPendingUrl; mPendingUrl = null; load(u, mLoadingOriginal, null, null); }
      else if (mPendingData != null) { String d = mPendingData; mPendingData = null; load(mLoadingUrl, null, d, mBase); }
    }
  }
  @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); hideOverlay(); }
  void removeOverlay() { if (mCreated) { mCreated = false; live.remove(mId); removeJS(mId); } }
  void hideOverlay() { if (mShown) { mShown = false; lx = -1; placeJS(mId, 0, 0, 0, 0, false); } }

  @Override protected void onDraw(Canvas c) {
    super.onDraw(c);
    if (!mCreated) return;
    int[] loc = new int[2];
    getLocationOnScreen(loc);
    drawn.add(this);
    if (!mShown || loc[0] != lx || loc[1] != ly || getWidth() != lw || getHeight() != lh) {
      mShown = true; lx = loc[0]; ly = loc[1]; lw = getWidth(); lh = getHeight();
      placeJS(mId, lx, ly, lw, lh, true);
    }
  }
  // ---------------------------------------------------------------- a same-origin page's console, dialogs, geolocation and cookies
  private boolean mThirdPartyCookies;
  /** the page's document URL (a page from data has its base URL, though getUrl() is its history URL) */
  private String mDocUrl;
  private int mGeoPrompts;
  /** (not API) CookieManager's setting for this WebView */
  public boolean a2w$thirdPartyCookies() { return mThirdPartyCookies; }
  public void a2w$setThirdPartyCookies(boolean accept) { mThirdPartyCookies = accept; }
  /** the page's source URL as the app sees it (a page from data has the WebView's URL) */
  private String sourceUrl(String source) {
    return source == null || source.isEmpty() || source.startsWith("about:") ? (mDocUrl != null ? mDocUrl : "") : source;
  }
  /** a console message (levels: ConsoleMessage.MessageLevel's order) or an uncaught error of the page; unhandled, logcat has it as Chromium logs it */
  public static void console(int id, int level, String message, String source, int line) {
    WebView w = live.get(id);
    if (w == null) return;
    ConsoleMessage.MessageLevel[] levels = ConsoleMessage.MessageLevel.values();
    ConsoleMessage.MessageLevel l = levels[Math.max(0, Math.min(levels.length - 1, level))];
    ConsoleMessage m = new ConsoleMessage(message == null ? "" : message, w.sourceUrl(source), line, l);
    if (w.mChrome != null && w.mChrome.onConsoleMessage(m)) return;
    String tag = l == ConsoleMessage.MessageLevel.ERROR ? "ERROR" : l == ConsoleMessage.MessageLevel.WARNING ? "WARNING" : l == ConsoleMessage.MessageLevel.DEBUG ? "VERBOSE1" : "INFO";
    String text = "[" + tag + ":CONSOLE(" + line + ")] \"" + m.message() + "\", source: " + m.sourceId() + " (" + line + ")";
    if (l == ConsoleMessage.MessageLevel.ERROR) android.util.Log.e("chromium", text);
    else if (l == ConsoleMessage.MessageLevel.WARNING) android.util.Log.w("chromium", text);
    else android.util.Log.i("chromium", text);
  }
  /**
   * alert (0), confirm (1) or prompt (2) of the page, given to the WebChromeClient (none: no dialog, as in Chromium).
   * The page can't wait for a result given later: what the client gave by the time its method returns is the
   * answer ("1" confirmed, "=" and the text for a prompt, null cancelled or none yet), and "!" (the client did not
   * handle it) has the browser's own dialog shown, as Chromium shows its default one.
   */
  public static String dialog(int id, int kind, String message, String defaultValue) {
    WebView w = live.get(id);
    if (w == null || w.mChrome == null) return null;
    String url = w.mDocUrl;
    final boolean[] done = {false};
    JsResult.ResultReceiver receiver = r -> done[0] = true;
    if (kind == 2) {
      JsPromptResult r = new JsPromptResult(receiver);
      if (!w.mChrome.onJsPrompt(w, url, message, defaultValue, r)) return "!";
      return done[0] && r.getResult() ? "=" + (r.getStringResult() == null ? "" : r.getStringResult()) : null;
    }
    JsResult r = new JsResult(receiver);
    if (!(kind == 0 ? w.mChrome.onJsAlert(w, url, message, r) : w.mChrome.onJsConfirm(w, url, message, r))) return "!";
    return done[0] && r.getResult() ? "1" : null;
  }
  /** the page asks for its location: the retained permission, else the WebChromeClient's prompt (none: denied) */
  public static void geolocation(int id, int request) {
    WebView w = live.get(id);
    String origin = w == null ? null : a2w.WebProvider.origin(w.mDocUrl);
    if (w == null || origin == null || !w.mSettings.geolocation) { geoAnswerJS(request, false); return; }
    Boolean retained = a2w.WebProvider.geolocationRetained(origin);
    if (retained != null) { geoAnswerJS(request, retained); return; }
    if (w.mChrome == null) { geoAnswerJS(request, false); return; }
    w.mGeoPrompts++;
    final boolean[] answered = {false};
    w.mChrome.onGeolocationPermissionsShowPrompt(origin, (o, allow, retain) -> {
      synchronized (answered) { if (answered[0]) return; answered[0] = true; }
      if (retain) a2w.WebProvider.retainGeolocation(origin, allow);
      new Handler(Looper.getMainLooper()).post(() -> { if (w.mGeoPrompts > 0) w.mGeoPrompts--; geoAnswerJS(request, allow); });
    });
  }
  /** document.cookie of the page: the cookie jar for the WebView's URL (no HttpOnly cookies) */
  public static String cookie(int id) {
    WebView w = live.get(id);
    return w == null ? null : a2w.Cookies.INSTANCE.get(w.mDocUrl, true);
  }
  public static void setCookie(int id, String value) {
    WebView w = live.get(id);
    if (w != null) a2w.Cookies.INSTANCE.set(w.mDocUrl, value, true);
  }

  /** Windows calls these around a full redraw so overlays of views that were not drawn are hidden. */
  public static void beginFrame() { drawn.clear(); }
  public static void endFrame() { for (WebView w : live.values()) if (!drawn.contains(w)) w.hideOverlay(); }

  /** from the page: 1 loaded (url, then title after a newline), 2 error */
  public static void event(int id, int ev, String url) {
    WebView w = live.get(id);
    if (w == null) return;
    if (ev == 1) {
      String title = null;
      int nl = url == null ? -1 : url.indexOf('\n');
      if (nl >= 0) { title = url.substring(nl + 1); url = url.substring(0, nl); }
      w.finished(url, title);
    } else if (ev == 2) {
      final String failing = url;
      final Uri uri = Uri.parse(url == null ? "" : url);
      WebResourceRequest req = new WebResourceRequest() {
        @Override public Uri getUrl() { return uri; }
        @Override public boolean isForMainFrame() { return true; }
        @Override public boolean isRedirect() { return false; }
        @Override public boolean hasGesture() { return false; }
        @Override public String getMethod() { return "GET"; }
        @Override public Map<String, String> getRequestHeaders() { return new HashMap<>(); }
      };
      WebResourceError err = new WebResourceError() {
        @Override public int getErrorCode() { return WebViewClient.ERROR_HOST_LOOKUP; }
        @Override public CharSequence getDescription() { return "net::ERR_FAILED"; }
      };
      w.mClient.onReceivedError(w, req, err);
      w.mLoadingUrl = null;
      if (failing == null) w.mClient.onPageFinished(w, w.mUrl);
    }
  }

  @JSBody(params = "id", script = "HW.web.create(id);") static native void createJS(int id);
  @JSBody(params = {"r", "ok"}, script = "HW.web.geoAnswer(r, ok);") static native void geoAnswerJS(int request, boolean allow);
  @JSBody(params = "id", script = "HW.web.remove(id);") static native void removeJS(int id);
  @JSBody(params = {"id", "u"}, script = "HW.web.url(id, u);") static native void loadUrlJS(int id, String u);
  @JSBody(params = {"id", "u", "b"}, script = "HW.web.post(id, u, b);") static native void postJS(int id, String u, String body);
  @JSBody(params = {"id", "d", "b"}, script = "HW.web.html(id, d, b);") static native void loadDataJS(int id, String d, String b);
  @JSBody(params = "id", script = "HW.web.stop(id);") static native void stopJS(int id);
  @JSBody(params = "id", script = "return HW.web.loading(id);") static native boolean loadingJS(int id);
  @JSBody(params = {"id", "n", "on"}, script = "HW.web.iface(id, n, on);") static native void ifaceJS(int id, String n, boolean on);
  @JSBody(params = {"id", "c", "u"}, script = "return HW.web.js(id, c, u);") static native String evalJS(int id, String c, boolean urlEncoded);
  @JSBody(params = {"id", "x", "y", "w", "h", "v"}, script = "HW.web.place(id, x, y, w, h, v);") static native void placeJS(int id, int x, int y, int w, int h, boolean v);
  @JSBody(params = {"id", "s"}, script = "HW.web.zoom(id, s);") static native void zoomJS(int id, float s);
  @JSBody(params = {"id", "c"}, script = "HW.web.baseColor(id, c);") static native void baseColorJS(int id, int argb);
  @JSBody(params = {"id", "t"}, script = "return HW.web.find(id, t);") static native int findJS(int id, String t);
  @JSBody(params = {"id", "t", "f"}, script = "HW.web.findNext(id, t, f);") static native void findNextJS(int id, String t, boolean forward);
  @JSBody(params = "id", script = "HW.web.clearFind(id);") static native void clearFindJS(int id);
  @JSBody(params = "id", script = "return HW.web.contentHeight(id);") static native int contentHeightJS(int id);
  @JSBody(params = {"id", "how"}, script = "return HW.web.page(id, how);") static native boolean scrollPageJS(int id, int how);
  @JSBody(params = {"id", "vx", "vy"}, script = "HW.web.fling(id, vx, vy);") static native void flingJS(int id, float vx, float vy);
  @JSBody(params = "id", script = "return HW.web.hit(id);") static native String hitJS(int id);
  @JSBody(params = "id", script = "return HW.web.focusNode(id);") static native String focusNodeJS(int id);
  @JSBody(params = "id", script = "return HW.web.hasImages(id);") static native boolean hasImagesJS(int id);
  @JSBody(params = {"id", "up"}, script = "HW.web.network(id, up);") static native void networkJS(int id, boolean up);
  @JSBody(params = "id", script = "HW.web.print(id);") static native void printJS(int id);
  @JSBody(script = "return HW.web.channel();") static native int[] channelJS();
  @JSBody(script = "var m = /(?:Chrome|Firefox|Version)\\/([\\d.]+)/.exec(navigator.userAgent); return m ? m[1] : '0';") static native String browserVersionJS();
  @JSBody(params = {"id", "d", "o", "p"}, script = "HW.web.postMessage(id, d, o, p);") static native void postMessageJS(int id, String d, String origin, int[] ports);
  @JSBody(params = {"port", "d", "p"}, script = "HW.web.portPost(port, d, p);") static native void portPostJS(int port, String d, int[] ports);
  @JSBody(params = "port", script = "HW.web.portClose(port);") static native void portCloseJS(int port);
  @JSBody(params = {"port", "on"}, script = "HW.web.portListen(port, on);") static native void portListenJS(int port, boolean on);
}
