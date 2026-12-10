package a2w;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.biometrics.BiometricAuthenticator;
import android.hardware.biometrics.BiometricConstants;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricManager.Authenticators;
import android.hardware.biometrics.BiometricPrompt;
import android.hardware.biometrics.IBiometricServiceReceiver;
import android.hardware.biometrics.PromptContentItem;
import android.hardware.biometrics.PromptContentItemBulletedText;
import android.hardware.biometrics.PromptContentItemPlainText;
import android.hardware.biometrics.PromptContentView;
import android.hardware.biometrics.PromptContentViewWithMoreOptionsButton;
import android.hardware.biometrics.PromptInfo;
import android.hardware.biometrics.PromptVerticalListContentView;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.RemoteException;
import android.os.SystemClock;
import android.security.keystore.KeyProperties;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;

/**
 * The runtime's biometric service (the system's AuthService and BiometricService behind BiometricManager,
 * BiometricPrompt and KeyguardManager's credential confirmation, with SystemUI's prompt): the browser's user-verifying
 * platform authenticator (Touch ID, Windows Hello, a phone's screen lock), through WebAuthn, is both a strong biometric
 * sensor with enrollments and the device's screen lock. The page makes a credential of its own the first time the user
 * verifies (hw.js keeps its ID) and asserts it, user verification required, after that; a verification is
 * the authenticator's answer with the user-verified flag. Without such an authenticator (or where the page's host can't be
 * a relying party, as an IP address can't) the device has no biometric hardware and no secure lock screen.
 * <p>
 * Authentications are Keystore's too: a successful one authorizes the operation of the prompt's CryptoObject (keys that
 * need authentication for every use) and is the last authentication of its kind (keys valid for a while after one,
 * BiometricManager.getLastAuthenticationTime).
 */
public final class AuthService {
  private static final String TAG = "AuthService";
  private static AuthService sInstance;

  public static synchronized AuthService get() {
    if (sInstance == null) sInstance = new AuthService();
    return sInstance;
  }
  private AuthService() {}

  // ------------------------------------------------------------------ the page's authenticator

  @JSBody(script = "return !!(globalThis.HW && HW.uvpa);")
  private static native boolean uvpa();
  @JSFunctor interface Verified extends JSObject { void call(int code); }
  @JSBody(params = {"id", "rp", "cb"}, script = "HW.uvVerify(id, rp, cb);")
  private static native void verify(int id, String rp, Verified cb);
  @JSBody(params = {"id"}, script = "HW.uvAbort(id);")
  private static native void abort(int id);
  /** hw.js's answers: verified, not allowed (the user cancelled, timed out or wasn't verified), aborted, failed */
  private static final int UV_OK = 0, UV_NOT_ALLOWED = 1, UV_ABORTED = 2;

  /** whether the browser has a user-verifying platform authenticator the page can use (decided when the page loads) */
  public static boolean available() {
    try { return uvpa(); } catch (Throwable t) { return false; }
  }

  // ------------------------------------------------------------------ Keystore's last authentications

  private static long sLastBiometric = -1, sLastCredential = -1;   // SystemClock.elapsedRealtime()

  /** whether the user authenticated with one of the types (KeyProperties.AUTH_*) within the last seconds */
  public static synchronized boolean authenticatedWithin(int authTypes, int seconds) {
    long now = SystemClock.elapsedRealtime(), limit = seconds * 1000L;
    if ((authTypes & KeyProperties.AUTH_BIOMETRIC_STRONG) != 0 && sLastBiometric >= 0 && now - sLastBiometric <= limit) return true;
    return (authTypes & KeyProperties.AUTH_DEVICE_CREDENTIAL) != 0 && sLastCredential >= 0 && now - sLastCredential <= limit;
  }

  private static synchronized void authenticated(boolean biometric, long operationId) {
    if (biometric) sLastBiometric = SystemClock.elapsedRealtime(); else sLastCredential = SystemClock.elapsedRealtime();
    if (operationId != 0) a2w.crypto.jca.AndroidKeyStore.authorizeOperation(operationId);
  }

  // ------------------------------------------------------------------ BiometricManager's questions

  private static final int MODALITY_BIOMETRIC = BiometricAuthenticator.TYPE_FINGERPRINT | BiometricAuthenticator.TYPE_FACE;   // "biometrics"

  /** Utils.isValidAuthenticatorConfig: the public API's combinations */
  private static boolean valid(int authenticators) {
    if (authenticators == 0) return true;
    if ((authenticators & ~(Authenticators.DEVICE_CREDENTIAL | Authenticators.BIOMETRIC_MIN_STRENGTH)) != 0) return false;
    int bio = authenticators & Authenticators.BIOMETRIC_MIN_STRENGTH;
    return (bio == Authenticators.EMPTY_SET && (authenticators & Authenticators.DEVICE_CREDENTIAL) != 0)
        || bio == Authenticators.BIOMETRIC_STRONG || bio == Authenticators.BIOMETRIC_WEAK;
  }
  private static void check(int authenticators) {
    if (!valid(authenticators)) throw new SecurityException("Invalid authenticator configuration");
  }
  private static boolean biometric(int a) { return (a & Authenticators.BIOMETRIC_MIN_STRENGTH) != 0; }
  private static boolean credential(int a) { return (a & Authenticators.DEVICE_CREDENTIAL) != 0; }

  /** PreAuthInfo's status: {modality, BiometricConstants error or 0} */
  private static int[] status(int a) {
    boolean ok = available();
    if (credential(a)) {
      if (ok) return new int[] {(biometric(a) ? MODALITY_BIOMETRIC : 0) | BiometricAuthenticator.TYPE_CREDENTIAL, 0};
      return new int[] {BiometricAuthenticator.TYPE_CREDENTIAL, BiometricConstants.BIOMETRIC_ERROR_NO_DEVICE_CREDENTIAL};
    }
    if (biometric(a)) return ok ? new int[] {MODALITY_BIOMETRIC, 0} : new int[] {BiometricAuthenticator.TYPE_NONE, BiometricConstants.BIOMETRIC_ERROR_HW_NOT_PRESENT};
    return new int[] {BiometricAuthenticator.TYPE_NONE, BiometricConstants.BIOMETRIC_ERROR_HW_NOT_PRESENT};
  }

  public int canAuthenticate(String opPackageName, int userId, int authenticators) throws RemoteException {
    check(authenticators);
    switch (status(authenticators)[1]) {
      case 0: return BiometricManager.BIOMETRIC_SUCCESS;
      case BiometricConstants.BIOMETRIC_ERROR_NO_DEVICE_CREDENTIAL: return BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED;
      default: return BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE;
    }
  }

  private static int modality(int authenticators) {
    check(authenticators);
    int m = status(authenticators)[0];
    return m == BiometricAuthenticator.TYPE_CREDENTIAL ? m : m & ~BiometricAuthenticator.TYPE_CREDENTIAL;
  }

  public CharSequence getButtonLabel(int userId, String opPackageName, int authenticators) throws RemoteException {
    switch (modality(authenticators)) {
      case BiometricAuthenticator.TYPE_NONE: return null;
      case BiometricAuthenticator.TYPE_CREDENTIAL: return "Use screen lock";
      default: return "Use biometrics";
    }
  }

  public CharSequence getPromptMessage(int userId, String opPackageName, int authenticators) throws RemoteException {
    switch (modality(authenticators)) {
      case BiometricAuthenticator.TYPE_NONE: return null;
      case BiometricAuthenticator.TYPE_CREDENTIAL: return "Enter your screen lock to continue";
      default: return credential(authenticators) ? "Use your biometric or screen lock to continue" : "Use your biometric to continue";
    }
  }

  public CharSequence getSettingName(int userId, String opPackageName, int authenticators) throws RemoteException {
    check(authenticators);
    int m = status(authenticators)[0];
    if (m == BiometricAuthenticator.TYPE_NONE) return null;
    if (m == BiometricAuthenticator.TYPE_CREDENTIAL) return "Use screen lock";
    return (m & BiometricAuthenticator.TYPE_CREDENTIAL) != 0 ? "Use biometrics or screen lock" : "Use biometrics";
  }

  public boolean hasEnrolledBiometrics(int userId, String opPackageName) throws RemoteException { return available(); }

  /** the strong sensor's authenticator ID (keys bound to biometrics name it) */
  public long[] getAuthenticatorIds(int userId) throws RemoteException {
    return available() ? new long[] {0x6132_7742_696f_0001L} : new long[0];
  }

  public String getUiPackage() throws RemoteException { return "com.android.systemui"; }

  public long getLastAuthenticationTime(int userId, int authenticators) throws RemoteException {
    if (android.security.GateKeeper.getSecureUserId(userId) == android.security.GateKeeper.INVALID_SECURE_USER_ID) {
      return BiometricManager.BIOMETRIC_NO_AUTHENTICATION;
    }
    if ((authenticators & (Authenticators.DEVICE_CREDENTIAL | Authenticators.BIOMETRIC_STRONG)) == 0) {
      throw new IllegalArgumentException("authenticators must not be empty");
    }
    synchronized (AuthService.class) {
      long t = BiometricManager.BIOMETRIC_NO_AUTHENTICATION;
      if ((authenticators & Authenticators.DEVICE_CREDENTIAL) != 0) t = Math.max(t, sLastCredential);
      if ((authenticators & Authenticators.BIOMETRIC_STRONG) != 0) t = Math.max(t, sLastBiometric);
      return t;
    }
  }

  // ------------------------------------------------------------------ authentication: the prompt

  private final Handler mMain = new Handler(Looper.getMainLooper());
  private long mNextRequest = 1;
  private int mNextVerification = 1;
  private Session mCurrent;

  private final class Session {
    final long id, operationId;
    final IBiometricServiceReceiver receiver;
    final PromptInfo info;
    final int authenticators;
    final boolean biometric;
    int verification;   // the page's verification under way (0: none)
    boolean done;
    AlertDialog dialog;
    TextView status;
    View icon;
    Session(long id, long operationId, IBiometricServiceReceiver receiver, PromptInfo info, int authenticators) {
      this.id = id;
      this.operationId = operationId;
      this.receiver = receiver;
      this.info = info;
      this.authenticators = authenticators;
      biometric = AuthService.biometric(authenticators);
    }
  }

  /** Utils.combineAuthenticatorBundles, without changing the prompt's own PromptInfo */
  private static int authenticators(PromptInfo info) {
    if (info.getAuthenticators() != 0) return info.getAuthenticators();
    return info.isDeviceCredentialAllowed() ? Authenticators.DEVICE_CREDENTIAL | Authenticators.BIOMETRIC_WEAK : Authenticators.BIOMETRIC_WEAK;
  }

  /**
   * BiometricService.authenticate: the prompt shows (one at a time: a newer one cancels an older one), with the page's
   * verification begun at once (while the user's click that asked for it still counts as their gesture); the
   * receiver hears the outcome afterwards, as from the service.
   */
  public long authenticate(IBinder token, long operationId, int userId, IBiometricServiceReceiver receiver, String opPackageName,
      PromptInfo info) throws RemoteException {
    if (token == null || receiver == null || opPackageName == null || info == null) return -1;
    int a = authenticators(info);
    check(a);
    final Session s = new Session(mNextRequest++, operationId, receiver, info, a);
    if (Looper.myLooper() == Looper.getMainLooper()) start(s); else mMain.post(() -> start(s));
    return s.id;
  }

  public void cancelAuthentication(IBinder token, String opPackageName, long requestId) throws RemoteException {
    mMain.post(() -> {
      Session s = mCurrent;
      if (s != null && s.id == requestId && !s.done) error(s, BiometricConstants.BIOMETRIC_ERROR_CANCELED);
    });
  }

  private void start(Session s) {
    int[] st = status(s.authenticators);
    if (st[1] != 0) {
      s.done = true;
      final int modality = st[0], err = st[1];
      mMain.post(() -> { try { s.receiver.onError(modality, err, 0); } catch (RemoteException e) { } });
      return;
    }
    if (mCurrent != null && !mCurrent.done) error(mCurrent, BiometricConstants.BIOMETRIC_ERROR_CANCELED);
    mCurrent = s;
    try {
      show(s);
    } catch (Throwable t) {
      Host.log(5, "W/" + TAG + ": prompt: " + t);
    }
    begin(s);
  }

  private void begin(final Session s) {
    final int v = mNextVerification++;
    s.verification = v;
    status(s, s.biometric ? "Verify it’s you" : "Confirm your screen lock", 0);
    try {
      verify(v, rpName(), code -> mMain.post(() -> verified(s, v, code)));
    } catch (Throwable t) {
      Host.log(5, "W/" + TAG + ": verification: " + t);
      mMain.post(() -> verified(s, v, -1));
    }
  }

  private static String rpName() {
    Context c = android.app.ActivityThread.currentApplication();
    if (c == null) return Res.pkg();
    CharSequence l = c.getApplicationInfo().loadLabel(c.getPackageManager());
    return l == null || l.length() == 0 ? Res.pkg() : l.toString();
  }

  private void verified(Session s, int v, int code) {
    if (s.done || s.verification != v) return;
    s.verification = 0;
    if (code == UV_OK) {
      s.done = true;
      authenticated(s.biometric, s.operationId);
      status(s, "Authenticated", 1);
      dismiss(s);
      final int type = s.biometric ? BiometricPrompt.AUTHENTICATION_RESULT_TYPE_BIOMETRIC : BiometricPrompt.AUTHENTICATION_RESULT_TYPE_DEVICE_CREDENTIAL;
      mMain.post(() -> { try { s.receiver.onAuthenticationSucceeded(type); } catch (RemoteException e) { } });
    } else if (code == UV_NOT_ALLOWED) {
      // a failed attempt: the prompt stays, to try again
      status(s, "Not recognized", 2);
      if (s.dialog != null) {
        Button retry = s.dialog.getButton(DialogInterface.BUTTON_POSITIVE);
        if (retry != null) retry.setVisibility(View.VISIBLE);
      }
      mMain.post(() -> { try { s.receiver.onAuthenticationFailed(); } catch (RemoteException e) { } });
    } else if (code != UV_ABORTED) {
      error(s, BiometricConstants.BIOMETRIC_ERROR_HW_UNAVAILABLE);
    }
  }

  private void retry(Session s) {
    if (s.done || s.verification != 0) return;
    if (s.dialog != null) {
      Button retry = s.dialog.getButton(DialogInterface.BUTTON_POSITIVE);
      if (retry != null) retry.setVisibility(View.GONE);
    }
    begin(s);
  }

  private void end(Session s) {
    s.done = true;
    if (s.verification != 0) {
      try { abort(s.verification); } catch (Throwable t) { }
      s.verification = 0;
    }
    dismiss(s);
    if (mCurrent == s) mCurrent = null;
  }

  private void error(final Session s, final int error) {
    end(s);
    final int modality = error == BiometricConstants.BIOMETRIC_ERROR_HW_UNAVAILABLE ? BiometricAuthenticator.TYPE_NONE : status(s.authenticators)[0];
    mMain.post(() -> { try { s.receiver.onError(modality, error, 0); } catch (RemoteException e) { } });
  }

  private void dismissed(final Session s, final int reason) {
    if (s.done) return;
    end(s);
    mMain.post(() -> { try { s.receiver.onDialogDismissed(reason); } catch (RemoteException e) { } });
  }

  private void dismiss(Session s) {
    AlertDialog d = s.dialog;
    s.dialog = null;
    if (d != null) {
      try { d.dismiss(); } catch (Throwable t) { }
    }
    if (mCurrent == s && s.done) mCurrent = null;
  }

  private static void status(Session s, String text, int kind) {
    if (s.status != null) s.status.setText(text);
    if (s.icon != null && s.icon.getBackground() instanceof GradientDrawable) {
      ((GradientDrawable) s.icon.getBackground()).setColor(kind == 1 ? 0xff1b873f : kind == 2 ? 0xffb3261e : 0xff1a73e8);
    }
  }

  /** SystemUI's prompt: logo, title, subtitle, description and content view, the sensor's status, its buttons */
  private void show(final Session s) {
    Context app = android.app.ActivityThread.currentApplication();
    if (app == null) return;
    Context c = new android.view.ContextThemeWrapper(app, Values.frameworkId("style/Theme.Material.Light.Dialog.Alert"));
    float dp = c.getResources().getDisplayMetrics().density;
    PromptInfo info = s.info;
    boolean credentialOnly = !s.biometric;
    LinearLayout v = new LinearLayout(c);
    v.setOrientation(LinearLayout.VERTICAL);
    int pad = (int) (24 * dp);
    v.setPadding(pad, pad, pad, (int) (8 * dp));
    Bitmap logo = info.getLogo();
    if (logo != null || !TextUtils.isEmpty(info.getLogoDescription())) {
      LinearLayout row = new LinearLayout(c);
      row.setGravity(Gravity.CENTER_VERTICAL);
      if (logo != null) {
        ImageView iv = new ImageView(c);
        iv.setImageBitmap(logo);
        row.addView(iv, new LinearLayout.LayoutParams((int) (32 * dp), (int) (32 * dp)));
      }
      if (!TextUtils.isEmpty(info.getLogoDescription())) row.addView(text(c, info.getLogoDescription(), 14, false, (int) (8 * dp)));
      v.addView(row);
    }
    CharSequence title = credentialOnly && !TextUtils.isEmpty(info.getDeviceCredentialTitle()) ? info.getDeviceCredentialTitle() : info.getTitle();
    if (TextUtils.isEmpty(title) && info.isUseDefaultTitle()) title = "Verify it’s you";
    CharSequence subtitle = credentialOnly && !TextUtils.isEmpty(info.getDeviceCredentialSubtitle()) ? info.getDeviceCredentialSubtitle() : info.getSubtitle();
    if (TextUtils.isEmpty(subtitle) && info.isUseDefaultSubtitle()) {
      try { subtitle = getPromptMessage(0, null, s.authenticators); } catch (RemoteException e) { }
    }
    CharSequence description = credentialOnly && !TextUtils.isEmpty(info.getDeviceCredentialDescription()) ? info.getDeviceCredentialDescription() : info.getDescription();
    if (!TextUtils.isEmpty(title)) v.addView(text(c, title, 20, true, 0));
    if (!TextUtils.isEmpty(subtitle)) v.addView(text(c, subtitle, 14, false, 0));
    if (!TextUtils.isEmpty(description)) v.addView(text(c, description, 14, false, 0));
    PromptContentView content = info.getContentView();
    if (content instanceof PromptVerticalListContentView) {
      PromptVerticalListContentView list = (PromptVerticalListContentView) content;
      if (!TextUtils.isEmpty(list.getDescription())) v.addView(text(c, list.getDescription(), 14, false, 0));
      for (PromptContentItem item : list.getListItems()) {
        if (item instanceof PromptContentItemBulletedText) v.addView(text(c, "•  " + ((PromptContentItemBulletedText) item).getText(), 14, false, 0));
        else if (item instanceof PromptContentItemPlainText) v.addView(text(c, ((PromptContentItemPlainText) item).getText(), 14, false, 0));
      }
    } else if (content instanceof PromptContentViewWithMoreOptionsButton) {
      PromptContentViewWithMoreOptionsButton more = (PromptContentViewWithMoreOptionsButton) content;
      if (!TextUtils.isEmpty(more.getDescription())) v.addView(text(c, more.getDescription(), 14, false, 0));
      Button b = new Button(c);
      b.setText("More Options");
      b.setOnClickListener(x -> dismissed(s, BiometricPrompt.DISMISSED_REASON_CONTENT_VIEW_MORE_OPTIONS));
      v.addView(b, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    }
    View icon = new View(c);
    GradientDrawable circle = new GradientDrawable();
    circle.setShape(GradientDrawable.OVAL);
    circle.setColor(0xff1a73e8);
    icon.setBackground(circle);
    LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams((int) (40 * dp), (int) (40 * dp));
    ip.gravity = Gravity.CENTER_HORIZONTAL;
    ip.topMargin = (int) (24 * dp);
    v.addView(icon, ip);
    TextView status = text(c, "", 14, false, 0);
    status.setGravity(Gravity.CENTER_HORIZONTAL);
    v.addView(status, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    s.icon = icon;
    s.status = status;

    AlertDialog.Builder b = new AlertDialog.Builder(c).setView(v);
    CharSequence negative = info.getNegativeButtonText();
    if (!credential(s.authenticators) && !TextUtils.isEmpty(negative)) {
      b.setNegativeButton(negative, (d, w) -> dismissed(s, BiometricPrompt.DISMISSED_REASON_NEGATIVE));
    } else {
      // the screen lock is the way out: cancelling it cancels the prompt (the user's cancel)
      b.setNegativeButton("Cancel", (d, w) -> userCancel(s));
    }
    b.setPositiveButton("Try again", null);
    b.setOnCancelListener(d -> userCancel(s));
    AlertDialog d = b.create();
    d.setCanceledOnTouchOutside(true);
    s.dialog = d;
    d.show();
    Button retry = d.getButton(DialogInterface.BUTTON_POSITIVE);
    if (retry != null) {
      retry.setVisibility(View.GONE);
      retry.setOnClickListener(x -> retry(s));   // (keeps the dialog showing)
    }
  }

  private void userCancel(Session s) {
    if (s.done) return;
    error(s, BiometricConstants.BIOMETRIC_ERROR_USER_CANCELED);
  }

  private static TextView text(Context c, CharSequence s, int sp, boolean bold, int startMargin) {
    TextView t = new TextView(c);
    t.setText(s);
    t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
    t.setTextColor(bold ? 0xff1f1f1f : 0xff444746);
    if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
    t.setPadding(startMargin, (int) (4 * c.getResources().getDisplayMetrics().density), 0, 0);
    return t;
  }

  // ------------------------------------------------------------------ KeyguardManager's credential confirmation

  /** KeyguardManager.createConfirmDeviceCredentialIntent's intent (Settings' ConfirmDeviceCredentialActivity) */
  public static boolean isConfirmRequest(Intent intent) {
    return KeyguardManager.ACTION_CONFIRM_DEVICE_CREDENTIAL.equals(intent.getAction());
  }

  /** the screen lock confirmed (RESULT_OK) or not (RESULT_CANCELED), as the activity's result */
  public static void confirmCredential(final Activity from, Intent intent, final int requestCode) {
    final Handler main = new Handler(Looper.getMainLooper());
    final java.util.function.IntConsumer result = code -> {
      if (from != null && requestCode >= 0) main.post(() -> android.app.ActivityHooks.result(from, requestCode, code, null));
    };
    if (!available()) { result.accept(Activity.RESULT_CANCELED); return; }
    PromptInfo info = new PromptInfo();
    CharSequence title = intent.getCharSequenceExtra(KeyguardManager.EXTRA_TITLE);
    info.setTitle(TextUtils.isEmpty(title) ? "Verify it’s you" : title);
    info.setDescription(intent.getCharSequenceExtra(KeyguardManager.EXTRA_DESCRIPTION));
    info.setAuthenticators(Authenticators.DEVICE_CREDENTIAL);
    IBiometricServiceReceiver receiver = new IBiometricServiceReceiver.Stub() {
      @Override public void onAuthenticationSucceeded(int authenticationType) { result.accept(Activity.RESULT_OK); }
      @Override public void onAuthenticationFailed() { }
      @Override public void onError(int modality, int error, int vendorCode) { result.accept(Activity.RESULT_CANCELED); }
      @Override public void onAcquired(int acquiredInfo, String message) { }
      @Override public void onDialogDismissed(int reason) { result.accept(Activity.RESULT_CANCELED); }
      @Override public void onSystemEvent(int event) { }
    };
    try {
      get().authenticate(new android.os.Binder(), 0, 0, receiver, Res.pkg(), info);
    } catch (RemoteException e) {
      result.accept(Activity.RESULT_CANCELED);
    }
  }
}
