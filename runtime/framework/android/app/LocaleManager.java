package android.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.LocaleList;

/**
 * Per-app languages as LocaleManagerService keeps them: the app's locales outlive the page (hw.js picks the resource
 * locale from them before the app starts), a change reaches the app as a configuration change, and the override
 * LocaleConfig is kept for the app.
 */
public class LocaleManager {
  private static final String PREFS = "a2w.locale_manager";

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public LocaleManager(a2w.Hidden hidden) { }

  /** Sets the UI locales of the calling app; an empty list resets them to the system's. */
  public void setApplicationLocales(LocaleList locales) {
    if (locales == null) throw new NullPointerException("locales");
    a2w.AppSettings.setAppLocales(locales);
  }

  /** The calling app's UI locales; empty when it follows the system's. */
  public LocaleList getApplicationLocales() { return a2w.AppSettings.appLocales(); }

  /**
   * Another app's locales need READ_APP_SPECIFIC_LOCALES (a signature permission an app does not get); no other
   * package is visible here.
   */
  public LocaleList getApplicationLocales(String appPackageName) {
    if (appPackageName == null) throw new NullPointerException("appPackageName");
    if (appPackageName.equals(a2w.ActivityThread.baseContext().getPackageName())) return getApplicationLocales();
    throw new SecurityException("Caller does not have permission to query locales for package " + appPackageName
        + ": needs android.permission.READ_APP_SPECIFIC_LOCALES");
  }

  /** The system's locales: the browser's languages. */
  public LocaleList getSystemLocales() { return a2w.AppSettings.systemLocales(); }

  /** Sets (or with null, removes) the app's override of the manifest's LocaleConfig. */
  public void setOverrideLocaleConfig(LocaleConfig localeConfig) {
    SharedPreferences.Editor e = prefs().edit();
    if (localeConfig == null || localeConfig.getSupportedLocales() == null) e.remove("override");
    else e.putString("override", localeConfig.getSupportedLocales().toLanguageTags());
    e.apply();
  }

  /** The override LocaleConfig, or null when the app has not set one. */
  public LocaleConfig getOverrideLocaleConfig() {
    String tags = prefs().getString("override", null);
    return tags == null ? null : new LocaleConfig(LocaleList.forLanguageTags(tags));
  }

  private static SharedPreferences prefs() {
    return a2w.ActivityThread.baseContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
  }
}
