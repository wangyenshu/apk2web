// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in as GrammaticalInflectionService does
// for the app: its requested grammatical gender goes into its configuration (a configuration change).
package android.app;

import android.content.res.Configuration;

/** This class allows to apply the grammatical gender to the application's configuration. */
public class GrammaticalInflectionManager {
  private static final java.util.Set<Integer> VALID = new java.util.HashSet<>(java.util.Arrays.asList(
      Configuration.GRAMMATICAL_GENDER_NOT_SPECIFIED, Configuration.GRAMMATICAL_GENDER_NEUTRAL,
      Configuration.GRAMMATICAL_GENDER_FEMININE, Configuration.GRAMMATICAL_GENDER_MASCULINE));
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public GrammaticalInflectionManager(a2w.Hidden hidden) { }

  /** the grammatical gender of the app's configuration */
  public int getApplicationGrammaticalGender() {
    return a2w.ActivityThread.baseContext().getResources().getConfiguration().getGrammaticalGender();
  }

  /** the app's grammatical gender: its configuration changes (activities restart unless they handle it) */
  public void setRequestedApplicationGrammaticalGender(int grammaticalGender) {
    if (!VALID.contains(grammaticalGender)) throw new IllegalArgumentException("Unknown grammatical gender");
    final Configuration c = new Configuration(a2w.ActivityThread.baseContext().getResources().getConfiguration());
    c.setGrammaticalGender(grammaticalGender);
    android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
    h.post(() -> a2w.ActivityThread.configurationChanged(c));
  }

  /** the system's grammatical gender (the user's terms of address): none set (READ_SYSTEM_GRAMMATICAL_GENDER) */
  public int getSystemGrammaticalGender() {
    android.content.Context ctx = a2w.ActivityThread.baseContext();
    if (ctx.checkSelfPermission("android.permission.READ_SYSTEM_GRAMMATICAL_GENDER") != android.content.pm.PackageManager.PERMISSION_GRANTED) {
      throw new SecurityException("Requires android.permission.READ_SYSTEM_GRAMMATICAL_GENDER");
    }
    return Configuration.GRAMMATICAL_GENDER_NOT_SPECIFIED;
  }
}
