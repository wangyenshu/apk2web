// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in: the roles the app can hold, and
// the request dialog (a2w.Roles, the role controller's side).
package android.app.role;

/**
 * This class provides information about and manages roles. The app qualifies for a role by its manifest (a browser,
 * a dialer, a home activity, an assistant...); a requestable role it qualifies for is granted through the request
 * dialog (createRequestRoleIntent), and the assistant through Settings' assistant screen.
 */
public final class RoleManager {
  public static final java.lang.String ROLE_ASSISTANT = "android.app.role.ASSISTANT";
  public static final java.lang.String ROLE_BROWSER = "android.app.role.BROWSER";
  public static final java.lang.String ROLE_CALL_REDIRECTION = "android.app.role.CALL_REDIRECTION";
  public static final java.lang.String ROLE_CALL_SCREENING = "android.app.role.CALL_SCREENING";
  public static final java.lang.String ROLE_DIALER = "android.app.role.DIALER";
  public static final java.lang.String ROLE_EMERGENCY = "android.app.role.EMERGENCY";
  public static final java.lang.String ROLE_HOME = "android.app.role.HOME";
  public static final java.lang.String ROLE_NOTES = "android.app.role.NOTES";
  public static final java.lang.String ROLE_SMS = "android.app.role.SMS";
  public static final java.lang.String ROLE_WALLET = "android.app.role.WALLET";
  /** (hidden) the request activity's action */
  public static final java.lang.String ACTION_REQUEST_ROLE = "android.app.role.action.REQUEST_ROLE";
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public RoleManager(a2w.Hidden hidden) { }

  /** Returns an Intent suitable for passing to Activity#startActivityForResult which prompts the user to grant a role. */
  public android.content.Intent createRequestRoleIntent(java.lang.String roleName) {
    if (roleName == null || roleName.isEmpty()) throw new IllegalArgumentException("roleName cannot be null or empty");
    return new android.content.Intent(ACTION_REQUEST_ROLE).putExtra(android.content.Intent.EXTRA_ROLE_NAME, roleName);
  }
  /** Check whether a role is available in the system: here, whether the app qualifies for it. */
  public boolean isRoleAvailable(java.lang.String roleName) {
    if (roleName == null || roleName.isEmpty()) throw new IllegalArgumentException("roleName cannot be null or empty");
    return a2w.Roles.available(roleName);
  }
  /** Check whether the calling application is holding a particular role. */
  public boolean isRoleHeld(java.lang.String roleName) {
    if (roleName == null || roleName.isEmpty()) throw new IllegalArgumentException("roleName cannot be null or empty");
    return a2w.Roles.held(roleName);
  }
}
