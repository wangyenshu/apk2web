package android.security;

/**
 * The gatekeeper's secure user ID: one while the browser has a user-verifying platform authenticator, the page's lock
 * screen (a2w.AuthService), none without one (keys that require user authentication can't be made then, as on a device
 * without a secure lock screen).
 * @hide
 */
public abstract class GateKeeper {
  private GateKeeper() {}
  public static final long INVALID_SECURE_USER_ID = 0;
  private static final long SECURE_USER_ID = 0x6132_7755_7365_7231L;
  public static long getSecureUserId() throws IllegalStateException { return getSecureUserId(0); }
  public static long getSecureUserId(int userId) throws IllegalStateException {
    return a2w.AuthService.available() ? SECURE_USER_ID : INVALID_SECURE_USER_ID;
  }
}
