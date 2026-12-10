package a2w;

import android.content.res.Configuration;
import android.os.LocaleList;
import java.util.Locale;
import org.teavm.jso.JSBody;

/**
 * The settings the platform keeps for the app outside its data (LocaleManagerService's app locales,
 * UiModeManagerService's application night mode): in the page's localStorage, so the page reads them before the app
 * starts (hw.js picks the resource locale from the app locales).
 */
public final class AppSettings {
  private AppSettings() {}

  @JSBody(params = {"k"}, script = "return HW.appSetting(k);")
  static native String get(String key);
  @JSBody(params = {"k", "v"}, script = "HW.setAppSetting(k, v);")
  static native void set(String key, String value);
  @JSBody(params = {"tags"}, script = "return HW.setAppLocales(tags);")
  static native String setLocales(String tags);
  @JSBody(script = "return HW.systemLocales();")
  static native String systemTags();
  @JSBody(script = "return HW.contrast();")
  public static native float contrast();
  @JSBody(params = {"cb"}, script = "HW.onContrast(function (v) { cb(v); });")
  static native void onContrast(Host.IntCb cb);

  private static final java.util.ArrayList<Runnable> sContrastListeners = new java.util.ArrayList<>();
  /** the browser's contrast preference changed: the listeners run on the main thread */
  public static void onContrastChange(Runnable r) {
    if (sContrastListeners.isEmpty()) {
      onContrast(v -> ViewRoot.mainHandler().post(() -> { for (Runnable l : sContrastListeners.toArray(new Runnable[0])) l.run(); }));
    }
    if (!sContrastListeners.contains(r)) sContrastListeners.add(r);
  }

  /** the app's locales (empty: it follows the system's) */
  public static LocaleList appLocales() { return LocaleList.forLanguageTags(get("appLocales")); }
  /** the locales the page started with when they were the system's (Main): what an empty app locale list returns to */
  static LocaleList sStartLocales;
  /** the browser's languages */
  public static LocaleList systemLocales() {
    LocaleList l = LocaleList.forLanguageTags(systemTags());
    return l.isEmpty() ? new LocaleList(Locale.US) : l;
  }

  /**
   * LocaleManager.setApplicationLocales: kept for later loads; the resources switch to the best locale the app has, the
   * default locale and the configuration's locales become the app's (else the system's), and the app's components get
   * the configuration change as on a device (activities that do not handle it are recreated).
   */
  public static void setAppLocales(LocaleList locales) {
    String tags = locales.toLanguageTags();
    if (tags.equals(get("appLocales"))) return;
    setLocales(tags);
    LocaleList list = !locales.isEmpty() ? locales : sStartLocales != null ? sStartLocales : systemLocales();
    LocaleList.setDefault(list);
    Configuration c = new Configuration(ContextImpl.RESOURCES.getConfiguration());
    c.setLocales(list);
    ActivityThread.configurationChanged(c);
  }

  /** SplashScreen.setSplashScreenTheme: the theme of the app's next starting window, by resource name ("": none) */
  public static String splashTheme() { return get("splashTheme"); }
  public static void setSplashTheme(String name) { set("splashTheme", name == null ? "" : name); }

  /** UiModeManager.setApplicationNightMode: MODE_NIGHT_YES/NO set the app's night bit; others follow the system (not night) */
  public static int appNightMode() {
    String v = get("appNightMode");
    try { return v.isEmpty() ? android.app.UiModeManager.MODE_NIGHT_AUTO : Integer.parseInt(v); } catch (NumberFormatException e) { return android.app.UiModeManager.MODE_NIGHT_AUTO; }
  }
  public static void setAppNightMode(int mode) {
    set("appNightMode", mode == android.app.UiModeManager.MODE_NIGHT_AUTO ? "" : String.valueOf(mode));
    Configuration c = new Configuration(ContextImpl.RESOURCES.getConfiguration());
    c.uiMode = (c.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | nightBits(mode);
    ActivityThread.configurationChanged(c);
  }
  /** the configuration's night bits for the app's night mode */
  public static int nightBits(int mode) {
    return mode == android.app.UiModeManager.MODE_NIGHT_YES ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO;
  }
}
