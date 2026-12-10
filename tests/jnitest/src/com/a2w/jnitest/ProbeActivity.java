package com.a2w.jnitest;

import android.app.Activity;
import android.app.Instrumentation;
import android.app.LocaleManager;
import android.app.UiModeManager;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.os.Handler;
import android.os.LocaleList;

/**
 * Started by AppChecks with ActivityOptions: who started it, per-app locales and night mode as configuration changes
 * it handles (android:configChanges), a blocking activity monitor answering its start for a result; then it finishes.
 */
public class ProbeActivity extends Activity {
  static final StringBuilder log = new StringBuilder();
  static boolean done;
  private Instrumentation.ActivityMonitor mBlock;

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    String pkg = getPackageName();
    log.append("caller=").append(getInitialCaller() != null && getInitialCaller().getUid() == android.os.Process.myUid()
        && pkg.equals(getInitialCaller().getPackage()) && getCaller() == getInitialCaller());
    log.append(" from=").append(pkg.equals(getLaunchedFromPackage()) && getLaunchedFromUid() == android.os.Process.myUid());
    log.append(" referrer=").append(("android-app://" + pkg).equals(String.valueOf(getReferrer())));
    new Handler().postDelayed(this::steps, 100);
  }

  private void steps() {
    try {
      LocaleManager lm = getSystemService(LocaleManager.class);
      lm.setApplicationLocales(LocaleList.forLanguageTags("fr-FR"));
      boolean fr = "fr".equals(getResources().getConfiguration().getLocales().get(0).getLanguage())
          && "fr".equals(java.util.Locale.getDefault().getLanguage()) && "fr-FR".equals(lm.getApplicationLocales().toLanguageTags());
      lm.setApplicationLocales(LocaleList.getEmptyLocaleList());
      boolean back = !"fr".equals(getResources().getConfiguration().getLocales().get(0).getLanguage()) && lm.getApplicationLocales().isEmpty();
      log.append(" locales=").append(fr && back);
      UiModeManager um = getSystemService(UiModeManager.class);
      um.setApplicationNightMode(UiModeManager.MODE_NIGHT_YES);
      boolean night = getResources().getConfiguration().isNightModeActive();
      um.setApplicationNightMode(UiModeManager.MODE_NIGHT_AUTO);
      log.append(" night=").append(night && !getResources().getConfiguration().isNightModeActive());
      // a blocking monitor answers the start with its result (Instrumentation.execStartActivity)
      Instrumentation ins = new Instrumentation();
      mBlock = ins.addMonitor(GLActivity.class.getName(), new Instrumentation.ActivityResult(RESULT_OK, new Intent().putExtra("m", 7)), true);
      startActivityForResult(new Intent(this, GLActivity.class), 5);
    } catch (Throwable e) { log.append(" ").append(e); android.util.Log.e("JNITEST", "probe", e); finishSoon(); }
  }

  private int configChanges;
  @Override public void onConfigurationChanged(Configuration c) {
    super.onConfigurationChanged(c);
    configChanges++;
  }

  @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
    log.append(" monitor=").append(requestCode == 5 && resultCode == RESULT_OK && data != null && data.getIntExtra("m", 0) == 7
        && mBlock.getHits() == 1 && mBlock.getLastActivity() == null);
    new Instrumentation().removeMonitor(mBlock);
    log.append(" configChanges=").append(configChanges);
    finishSoon();
  }

  private void finishSoon() {
    new Handler().postDelayed(() -> { done = true; finish(); }, 250);
  }
}
