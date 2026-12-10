package a2w;


/** Entry points the page calls (teavm.exports.*); everything runs on the main looper. */
public final class Events {
  private Events() {}
  static volatile boolean framePosted;
  /** input and frames bypass the traversal barrier, as they do on Android */
  static void postAsync(Runnable r) {
    android.os.Message m = android.os.Message.obtain(ViewRoot.mainHandler(), r);
    m.setAsynchronous(true);
    ViewRoot.mainHandler().sendMessage(m);
  }

  public static void onFrame() {
    if (framePosted) return;
    framePosted = true;
    postAsync(() -> { framePosted = false; Windows.frame(); });
  }
  public static void onTouch(int action, int id, float x, float y) {
    postAsync(() -> Windows.touch(action, id, x, y, 1, android.view.MotionEvent.TOOL_TYPE_FINGER, 0));
  }
  public static void onKey(int code, boolean down, int repeat, int meta) {
    postAsync(() -> Windows.key(code, down, repeat, meta));
  }
  public static void onPointer(int action, int id, float x, float y, float pressure, int tool, int buttons) {
    postAsync(() -> Windows.touch(action, id, x, y, pressure, tool, buttons));
  }
  public static void onPointerSample(int id, float x, float y, float ageMs) { postAsync(() -> Windows.touchSample(id, x, y, ageMs)); }
  public static void onHover(int action, float x, float y) { postAsync(() -> Windows.hover(action, x, y)); }
  public static void onScroll(float x, float y, float h, float v) { postAsync(() -> Windows.scroll(x, y, h, v)); }
  public static void onText(String text, int action) {
    postAsync(() -> TextInput.onText(text, action));
  }
  public static void onSelection(int start, int end) { postAsync(() -> TextInput.onSelection(start, end)); }
  public static void onVisibility(boolean visible) {
    ViewRoot.mainHandler().post(() -> ActivityThread.onPageVisibility(visible));
  }
  public static void onAudio(int id, int event) {
    ViewRoot.mainHandler().post(() -> Audio.event(id, event));
  }
  public static void onResize() {
    ViewRoot.mainHandler().post(() -> Windows.scheduleFrame(true));
  }
  public static void onMotion(double ax, double ay, double az, double lx, double ly, double lz, double rx, double ry, double rz,
      double interval, double time, int angle) {
    postAsync(() -> SensorManagerImpl.get().onMotion(ax, ay, az, lx, ly, lz, rx, ry, rz, interval, time, angle));
  }
  public static void onOrientation(double alpha, double beta, double gamma, boolean absolute, double accuracy, double time, int angle) {
    postAsync(() -> SensorManagerImpl.get().onOrientation(alpha, beta, gamma, absolute, accuracy, time, angle));
  }
  public static void onLocation(int id, double lat, double lon, double alt, double acc, double altAcc, double heading, double speed,
      double time) {
    ViewRoot.mainHandler().post(() -> android.location.LocationManager.onFix(id, lat, lon, alt, acc, altAcc, heading, speed, time));
  }
  public static void onLocationError(int id, int code, String message) {
    ViewRoot.mainHandler().post(() -> android.location.LocationManager.onError(id, code, message));
  }
  public static void onNetwork() { ViewRoot.mainHandler().post(android.net.ConnectivityManager::onPageChange); }
  public static void onNotification(String key, int event) {
    ViewRoot.mainHandler().post(() -> android.app.NotificationManager.onPageEvent(key, event));
  }
  public static void onTts(int id, int kind, int a, int b) {
    ViewRoot.mainHandler().post(() -> android.speech.tts.TextToSpeech.onPageEvent(id, kind, a, b));
  }
  public static void onLocationState() { ViewRoot.mainHandler().post(android.location.LocationManager::onPageState); }
  public static void onWebPort(int port, String data, String ports) {
    String[] p = ports == null || ports.isEmpty() ? new String[0] : ports.split(",");
    int[] ids = new int[p.length];
    for (int i = 0; i < p.length; i++) ids[i] = Integer.parseInt(p[i]);
    ViewRoot.mainHandler().post(() -> android.webkit.WebView.portMessage(port, data, ids));
  }
  public static void onWebConsole(int id, int level, String message, String source, int line) {
    ViewRoot.mainHandler().post(() -> android.webkit.WebView.console(id, level, message, source, line));
  }
  public static void onWebGeolocation(int id, int request) {
    ViewRoot.mainHandler().post(() -> android.webkit.WebView.geolocation(id, request));
  }
  public static void onWeb(int id, int event, String url) {
    ViewRoot.mainHandler().post(() -> android.webkit.WebView.event(id, event, url));
  }
}
