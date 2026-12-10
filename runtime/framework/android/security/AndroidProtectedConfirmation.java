package android.security;

/**
 * keystore2's protected confirmation (APC) client. A page has no trusted UI to show a confirmation in, as a device
 * without protected confirmation: every prompt is refused as unimplemented.
 *
 * @hide
 */
public class AndroidProtectedConfirmation {
  public static final int ERROR_OK = 0;
  public static final int ERROR_CANCELED = 1;
  public static final int ERROR_ABORTED = 2;
  public static final int ERROR_OPERATION_PENDING = 3;
  public static final int ERROR_IGNORED = 4;
  public static final int ERROR_SYSTEM_ERROR = 5;
  public static final int ERROR_UNIMPLEMENTED = 6;
  public static final int ERROR_PERMISSION_DENIED = 30;
  public static final int FLAG_UI_OPTION_INVERTED = 1;
  public static final int FLAG_UI_OPTION_MAGNIFIED = 2;

  public AndroidProtectedConfirmation() {}

  public int presentConfirmationPrompt(android.security.apc.IConfirmationCallback listener, String promptText, byte[] extraData,
      String locale, int uiOptionsAsFlags) {
    return ERROR_UNIMPLEMENTED;
  }

  public int cancelConfirmationPrompt(android.security.apc.IConfirmationCallback listener) { return ERROR_IGNORED; }

  public boolean isConfirmationPromptSupported() { return false; }
}
