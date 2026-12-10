package a2w;

import android.app.Activity;
import android.app.role.RoleManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.provider.Settings;
import android.util.Log;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * (not API) The role controller's part for the app: whether it qualifies for a role (as the platform's roles.xml asks
 * of its manifest), the roles it holds (a hidden secure setting; the assistant is the voice interaction service the
 * user picked), and the request dialog for the requestable roles.
 */
public final class Roles {
  private Roles() {}
  static final String TAG = "RoleController";
  static final String HELD = "a2w_roles_held";

  private static Context ctx() { return ActivityThread.baseContext(); }
  private static boolean activity(Intent i) { return !ctx().getPackageManager().queryIntentActivities(i.setPackage(ctx().getPackageName()), 0).isEmpty(); }
  private static boolean service(String action) { return !ctx().getPackageManager().queryIntentServices(new Intent(action).setPackage(ctx().getPackageName()), 0).isEmpty(); }

  /** the app has what the role asks for */
  public static boolean available(String role) {
    Context c = ctx();
    if (c == null) return false;
    switch (role) {
      case RoleManager.ROLE_ASSISTANT: return !Voice.services().isEmpty();
      case RoleManager.ROLE_BROWSER: return activity(new Intent(Intent.ACTION_VIEW, Uri.parse("http://")).addCategory(Intent.CATEGORY_BROWSABLE));
      case RoleManager.ROLE_DIALER: return activity(new Intent(Intent.ACTION_DIAL)) && activity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:")));
      case RoleManager.ROLE_SMS: return activity(new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")));
      case RoleManager.ROLE_HOME: return activity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME));
      case RoleManager.ROLE_CALL_SCREENING: return service("android.telecom.CallScreeningService");
      case RoleManager.ROLE_CALL_REDIRECTION: return service("android.telecom.CallRedirectionService");
      case RoleManager.ROLE_NOTES: return activity(new Intent("android.intent.action.CREATE_NOTE"));
      case RoleManager.ROLE_WALLET: return service("android.nfc.cardemulation.action.HOST_APDU_SERVICE");
      default: return false;   // emergency and the system's roles
    }
  }
  /** the roles an app may ask for with the request dialog (the assistant is Settings') */
  static boolean requestable(String role) {
    return !RoleManager.ROLE_ASSISTANT.equals(role) && !RoleManager.ROLE_EMERGENCY.equals(role);
  }
  static Set<String> heldSet() {
    Set<String> s = new LinkedHashSet<>();
    String v = Settings.Secure.getString(ctx().getContentResolver(), HELD);
    if (v != null) for (String r : v.split(",")) if (!r.isEmpty()) s.add(r);
    return s;
  }
  public static boolean held(String role) {
    if (RoleManager.ROLE_ASSISTANT.equals(role)) return Voice.assistantHeld();
    return available(role) && heldSet().contains(role);
  }
  static void grant(String role) {
    Set<String> s = heldSet();
    s.add(role);
    Settings.runAsSystem(() -> Settings.Secure.putString(ctx().getContentResolver(), HELD, String.join(",", s)));
  }
  static String label(String role) {
    switch (role) {
      case RoleManager.ROLE_BROWSER: return "browser app";
      case RoleManager.ROLE_DIALER: return "phone app";
      case RoleManager.ROLE_SMS: return "SMS app";
      case RoleManager.ROLE_HOME: return "home app";
      case RoleManager.ROLE_CALL_SCREENING: return "caller ID & spam app";
      case RoleManager.ROLE_CALL_REDIRECTION: return "call redirecting app";
      case RoleManager.ROLE_NOTES: return "notes app";
      case RoleManager.ROLE_WALLET: return "wallet app";
      default: return "app";
    }
  }

  public static boolean isRequest(Intent intent) { return RoleManager.ACTION_REQUEST_ROLE.equals(intent.getAction()); }
  /** the request dialog: "Set … as your default … ?" (an unavailable or unrequestable role is refused at once) */
  public static void request(final Activity from, Intent intent, final int requestCode) {
    final Context c = from != null ? from : ctx();
    final String role = intent.getStringExtra(Intent.EXTRA_ROLE_NAME);
    final java.util.function.IntConsumer result = code -> {
      if (from != null && requestCode >= 0) new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> android.app.ActivityHooks.result(from, requestCode, code, null));
    };
    if (role == null || !available(role) || !requestable(role)) {
      Log.w(TAG, "Role is not requestable or the app does not qualify: " + role);
      result.accept(Activity.RESULT_CANCELED);
      return;
    }
    if (held(role)) { result.accept(Activity.RESULT_OK); return; }
    CharSequence app = c.getApplicationInfo().loadLabel(c.getPackageManager());
    final boolean[] answered = {false};
    new android.app.AlertDialog.Builder(new android.view.ContextThemeWrapper(c.getApplicationContext(), Values.frameworkId("style/Theme.Material.Light.Dialog.Alert")))
        .setTitle("Set " + app + " as your default " + label(role) + "?")
        .setPositiveButton("Set as default", (d, w) -> { if (answered[0]) return; answered[0] = true; grant(role); result.accept(Activity.RESULT_OK); })
        .setNegativeButton(android.R.string.cancel, (d, w) -> { if (answered[0]) return; answered[0] = true; result.accept(Activity.RESULT_CANCELED); })
        .setOnCancelListener(d -> { if (answered[0]) return; answered[0] = true; result.accept(Activity.RESULT_CANCELED); })
        .show();
  }
}
