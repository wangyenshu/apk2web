package com.a2w.jnitest;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.DialogInterface;
import android.content.Intent;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricManager.Authenticators;
import android.hardware.biometrics.BiometricPrompt;
import android.hardware.biometrics.PromptContentItemBulletedText;
import android.hardware.biometrics.PromptContentItemPlainText;
import android.hardware.biometrics.PromptVerticalListContentView;
import android.os.CancellationSignal;
import android.os.SystemClock;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.security.keystore.UserNotAuthenticatedException;
import android.util.Log;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import javax.crypto.Cipher;
import javax.crypto.IllegalBlockSizeException;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * BiometricManager, BiometricPrompt and the keyguard's credential confirmation with the browser's platform authenticator
 * (the test runs with a virtual one that verifies the user, which it turns off and on again through its log lines), and
 * Keystore keys bound to authentication: for every operation (a CryptoObject) and for a while after one.
 */
final class BiometricChecks {
  private BiometricChecks() {}
  static final String TITLE = "biometric prompt, credential confirmation and keys bound to authentication";

  static final CountDownLatch DONE = new CountDownLatch(1);

  static void run(MainActivity t) {
    new Thread(() -> {
      try {
        MiscApiChecks.DONE.await(400, TimeUnit.SECONDS);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      }
      StringBuilder b = new StringBuilder();
      try {
        t.check(TITLE, checks(t, b), b.toString());
      } catch (Throwable e) {
        Log.e("JNITEST", "biometrics", e);
        t.check(TITLE, false, b + " " + e);
      }
      DONE.countDown();
    }).start();
  }

  /** a prompt's callback, with what it heard */
  static final class Cb extends BiometricPrompt.AuthenticationCallback {
    final List<String> events = Collections.synchronizedList(new ArrayList<>());
    final CountDownLatch end = new CountDownLatch(1), failed = new CountDownLatch(1);
    volatile BiometricPrompt.AuthenticationResult result;
    volatile int error = -1;
    volatile CharSequence message;
    @Override public void onAuthenticationError(int code, CharSequence s) { error = code; message = s; events.add("error " + code); end.countDown(); }
    @Override public void onAuthenticationHelp(int code, CharSequence s) { events.add("help " + code); }
    @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult r) { result = r; events.add("ok " + r.getAuthenticationType()); end.countDown(); }
    @Override public void onAuthenticationFailed() { events.add("failed"); failed.countDown(); }
  }

  interface Start { void start(Cb cb, CancellationSignal cancel); }

  /** starts prompts (on the main thread) until one fails (the virtual authenticator stops verifying a moment after the log line) */
  static Object[] untilFailed(MainActivity t, Start s) throws InterruptedException {
    for (int i = 0; i < 25; i++) {
      final Cb cb = new Cb();
      final CancellationSignal cancel = new CancellationSignal();
      t.runOnUiThread(() -> s.start(cb, cancel));
      if (cb.failed.await(4, TimeUnit.SECONDS)) return new Object[] {cb, cancel};
      cb.end.await(2, TimeUnit.SECONDS);
      Thread.sleep(300);
    }
    return null;
  }

  static SecretKey key(String alias, int seconds, int types) throws Exception {
    KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
    kg.init(new KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setUserAuthenticationRequired(true).setUserAuthenticationParameters(seconds, types).build());
    return kg.generateKey();
  }

  static boolean checks(MainActivity t, StringBuilder b) throws Exception {
    final Executor exec = t.getMainExecutor();
    BiometricManager bm = t.getSystemService(BiometricManager.class);
    KeyguardManager km = t.getSystemService(KeyguardManager.class);

    // ---- the manager: a strong sensor with enrollments and a screen lock; its strings; no authentication yet
    boolean invalid = false;
    try { bm.canAuthenticate(1 << 16); } catch (SecurityException e) { invalid = "Invalid authenticator configuration".equals(e.getMessage()); }
    boolean weakTime = false;
    try { bm.getLastAuthenticationTime(Authenticators.BIOMETRIC_WEAK); } catch (IllegalArgumentException e) { weakTime = true; }
    boolean manager = bm.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS
        && bm.canAuthenticate(Authenticators.BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS
        && bm.canAuthenticate(Authenticators.DEVICE_CREDENTIAL) == BiometricManager.BIOMETRIC_SUCCESS
        && bm.canAuthenticate(Authenticators.BIOMETRIC_WEAK | Authenticators.DEVICE_CREDENTIAL) == BiometricManager.BIOMETRIC_SUCCESS
        && invalid && weakTime
        && "Use biometrics".contentEquals(bm.getStrings(Authenticators.BIOMETRIC_STRONG).getButtonLabel())
        && "Use your biometric to continue".contentEquals(bm.getStrings(Authenticators.BIOMETRIC_STRONG).getPromptMessage())
        && "Use biometrics or screen lock".contentEquals(bm.getStrings(Authenticators.BIOMETRIC_STRONG | Authenticators.DEVICE_CREDENTIAL).getSettingName())
        && "Use your biometric or screen lock to continue".contentEquals(bm.getStrings(Authenticators.BIOMETRIC_WEAK | Authenticators.DEVICE_CREDENTIAL).getPromptMessage())
        && "Use screen lock".contentEquals(bm.getStrings(Authenticators.DEVICE_CREDENTIAL).getButtonLabel())
        && "Enter your screen lock to continue".contentEquals(bm.getStrings(Authenticators.DEVICE_CREDENTIAL).getPromptMessage())
        && bm.getLastAuthenticationTime(Authenticators.BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_NO_AUTHENTICATION
        && km.isDeviceSecure() && km.isKeyguardSecure() && !km.isDeviceLocked();
    b.append(manager ? " manager" : " manager?" + bm.canAuthenticate() + "," + bm.canAuthenticate(Authenticators.DEVICE_CREDENTIAL) + invalid + weakTime
        + bm.getStrings(Authenticators.BIOMETRIC_STRONG).getButtonLabel() + km.isDeviceSecure());

    // ---- keys: one for every operation (the operation begins, but can't finish), one valid for a minute after one
    KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
    ks.load(null);
    SecretKey opKey = key("bio-op", 0, KeyProperties.AUTH_BIOMETRIC_STRONG);
    SecretKey timedKey = key("bio-timed", 60, KeyProperties.AUTH_BIOMETRIC_STRONG | KeyProperties.AUTH_DEVICE_CREDENTIAL);
    SecretKey credKey = key("bio-cred", 60, KeyProperties.AUTH_DEVICE_CREDENTIAL);
    final Cipher op = Cipher.getInstance("AES/GCM/NoPadding");
    op.init(Cipher.ENCRYPT_MODE, opKey);
    long handle = new BiometricPrompt.CryptoObject(op).getOperationHandle();
    boolean opBlocked = false;
    try {
      op.doFinal(new byte[] {1, 2, 3});
    } catch (IllegalBlockSizeException e) {
      opBlocked = e.getCause() instanceof android.security.KeyStoreException
          && ((android.security.KeyStoreException) e.getCause()).getNumericErrorCode() == android.security.KeyStoreException.ERROR_USER_AUTHENTICATION_REQUIRED;
    }
    boolean timedBlocked = false;
    try { Cipher.getInstance("AES/GCM/NoPadding").init(Cipher.ENCRYPT_MODE, timedKey); } catch (UserNotAuthenticatedException e) { timedBlocked = true; }
    boolean uninitialized = false;
    try { new BiometricPrompt.CryptoObject(Cipher.getInstance("AES/GCM/NoPadding")).getOperationHandle(); } catch (IllegalStateException e) { uninitialized = true; }
    boolean keys = handle != 0 && opBlocked && timedBlocked && uninitialized;
    b.append(keys ? " keys" : " keys?" + handle + opBlocked + timedBlocked + uninitialized);

    // ---- a prompt with a CryptoObject: verified at once; the operation finishes, and the next one waits again
    final BiometricPrompt[] prompt = new BiometricPrompt[1];
    final List<String> negatives = Collections.synchronizedList(new ArrayList<>());
    final CountDownLatch negative = new CountDownLatch(1);
    final DialogInterface.OnClickListener onNegative = (d, which) -> { negatives.add("negative " + which); negative.countDown(); };
    final Cb first = new Cb();
    final long before = SystemClock.elapsedRealtime();
    t.runOnUiThread(() -> {
      prompt[0] = new BiometricPrompt.Builder(t).setTitle("Unlock the vault").setSubtitle("Your keys").setDescription("For the test")
          .setContentView(new PromptVerticalListContentView.Builder().setDescription("Steps")
              .addListItem(new PromptContentItemBulletedText("Touch the sensor")).addListItem(new PromptContentItemPlainText("Done")).build())
          .setNegativeButton("Not now", exec, onNegative).build();
      prompt[0].authenticate(new BiometricPrompt.CryptoObject(op), new CancellationSignal(), exec, first);
    });
    boolean ended = first.end.await(15, TimeUnit.SECONDS);
    BiometricPrompt.AuthenticationResult r = first.result;
    boolean cryptoOk = false, nextWaits = false;
    if (r != null && r.getCryptoObject() != null && r.getCryptoObject().getCipher() == op) {
      byte[] ct = op.doFinal(new byte[] {1, 2, 3});
      cryptoOk = ct.length == 3 + 16;
      op.init(Cipher.ENCRYPT_MODE, opKey);
      try { op.doFinal(new byte[] {4}); } catch (IllegalBlockSizeException e) { nextWaits = new BiometricPrompt.CryptoObject(op).getOperationHandle() != handle; }
    }
    long last = bm.getLastAuthenticationTime(Authenticators.BIOMETRIC_STRONG);
    // the timed key now works (both ways); the key bound to the screen lock alone does not
    Cipher enc = Cipher.getInstance("AES/GCM/NoPadding");
    enc.init(Cipher.ENCRYPT_MODE, timedKey);
    byte[] ct = enc.doFinal("timed".getBytes("UTF-8"));
    Cipher dec = Cipher.getInstance("AES/GCM/NoPadding");
    dec.init(Cipher.DECRYPT_MODE, timedKey, new GCMParameterSpec(128, enc.getIV()));
    boolean timed = "timed".equals(new String(dec.doFinal(ct), "UTF-8"));
    boolean credBlocked = false;
    try { Cipher.getInstance("AES/GCM/NoPadding").init(Cipher.ENCRYPT_MODE, credKey); } catch (UserNotAuthenticatedException e) { credBlocked = true; }
    boolean authenticated = ended && r != null && r.getAuthenticationType() == BiometricPrompt.AUTHENTICATION_RESULT_TYPE_BIOMETRIC && cryptoOk && nextWaits
        && last >= before && last <= SystemClock.elapsedRealtime() && timed && credBlocked
        && bm.getLastAuthenticationTime(Authenticators.DEVICE_CREDENTIAL) == BiometricManager.BIOMETRIC_NO_AUTHENTICATION
        && "Unlock the vault".contentEquals(prompt[0].getTitle()) && "Not now".contentEquals(prompt[0].getNegativeButtonText())
        && prompt[0].getAllowedAuthenticators() == 0 && prompt[0].getContentView() instanceof PromptVerticalListContentView;
    b.append(authenticated ? " authenticated" : " authenticated?" + ended + first.events + cryptoOk + nextWaits + (last - before) + timed + credBlocked);

    // ---- the user isn't verified: a failed attempt keeps the prompt, which offers to try again; its negative button
    Log.i("JNITEST", "BIO UV OFF");
    final Cb[] last2 = new Cb[1];
    Object[] f = untilFailed(t, (cb, cancel) -> {
      last2[0] = cb;
      new BiometricPrompt.Builder(t).setTitle("Second try").setNegativeButton("Not now", exec, onNegative).build().authenticate(cancel, exec, cb);
    });
    boolean shown = f != null && ControlsChecks.waitText("Not recognized") && ControlsChecks.waitText("Second try") && ControlsChecks.waitText("Try again");
    boolean clicked = shown && AppWidgetChecks.clickExact("Not now");
    boolean negativeHeard = negative.await(5, TimeUnit.SECONDS);
    boolean gone = ControlsChecks.waitGone("Second try");
    boolean failedOk = shown && clicked && negativeHeard && gone && negatives.size() == 1 && negatives.get(0).equals("negative " + DialogInterface.BUTTON_NEGATIVE)
        && f != null && ((Cb) f[0]).error == -1 && ((Cb) f[0]).result == null;
    b.append(failedOk ? " failed" : " failed?" + (f != null) + shown + clicked + negativeHeard + gone + negatives + (last2[0] == null ? "" : last2[0].events));

    // ---- the screen lock allowed: cancelling the prompt is the user's cancel; the app's cancel is an error too
    f = untilFailed(t, (cb, cancel) -> new BiometricPrompt.Builder(t).setTitle("Third try")
        .setAllowedAuthenticators(Authenticators.BIOMETRIC_STRONG | Authenticators.DEVICE_CREDENTIAL).build().authenticate(cancel, exec, cb));
    boolean cancelClicked = f != null && ControlsChecks.waitText("Third try") && AppWidgetChecks.clickExact("Cancel");
    Cb userCb = f == null ? null : (Cb) f[0];
    boolean userCancel = cancelClicked && userCb.end.await(5, TimeUnit.SECONDS) && userCb.error == BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED
        && "Authentication canceled".contentEquals(userCb.message);
    f = untilFailed(t, (cb, cancel) -> new BiometricPrompt.Builder(t).setTitle("Fourth try").setNegativeButton("Not now", exec, onNegative).build()
        .authenticate(cancel, exec, cb));
    Cb appCb = f == null ? null : (Cb) f[0];
    if (f != null) ((CancellationSignal) f[1]).cancel();
    boolean appCancel = appCb != null && appCb.end.await(5, TimeUnit.SECONDS) && appCb.error == BiometricPrompt.BIOMETRIC_ERROR_CANCELED
        && ControlsChecks.waitGone("Fourth try");
    boolean cancels = userCancel && appCancel;
    b.append(cancels ? " cancels" : " cancels?" + cancelClicked + userCancel + (userCb == null ? "" : userCb.events) + appCancel + (appCb == null ? "" : appCb.events));

    // ---- verified again: the screen lock alone (a prompt for it, and the keyguard's confirmation intent)
    Log.i("JNITEST", "BIO UV ON");
    Cb cred = null;
    for (int i = 0; i < 25 && (cred == null || cred.result == null); i++) {
      final Cb cb = new Cb();
      cred = cb;
      t.runOnUiThread(() -> new BiometricPrompt.Builder(t).setTitle("Screen lock").setAllowedAuthenticators(Authenticators.DEVICE_CREDENTIAL).build()
          .authenticate(new CancellationSignal(), exec, cb));
      if (!cb.end.await(4, TimeUnit.SECONDS) || cb.result == null) {
        // a failed attempt still showing: cancel it and try again
        if (cb.failed.getCount() == 0) AppWidgetChecks.clickExact("Cancel");
        Thread.sleep(300);
      }
    }
    boolean credOk = cred != null && cred.result != null && cred.result.getAuthenticationType() == BiometricPrompt.AUTHENTICATION_RESULT_TYPE_DEVICE_CREDENTIAL
        && bm.getLastAuthenticationTime(Authenticators.DEVICE_CREDENTIAL) > 0;
    boolean credKeyOk = false;
    try { Cipher.getInstance("AES/GCM/NoPadding").init(Cipher.ENCRYPT_MODE, credKey); credKeyOk = true; } catch (UserNotAuthenticatedException e) { }
    Intent confirm = km.createConfirmDeviceCredentialIntent("Confirm it", "For the test");
    final int[] confirmed = {0};
    final CountDownLatch confirmDone = new CountDownLatch(1);
    t.runOnUiThread(() -> t.startForResult(confirm, (code, data) -> { confirmed[0] = code; confirmDone.countDown(); }));
    boolean confirmOk = confirm != null && confirmDone.await(15, TimeUnit.SECONDS) && confirmed[0] == Activity.RESULT_OK;
    boolean screenLock = credOk && credKeyOk && confirmOk;
    b.append(screenLock ? " screen-lock" : " screen-lock?" + (cred == null ? "" : cred.events) + credKeyOk + confirmOk + confirmed[0]);
    ks.deleteEntry("bio-op");
    ks.deleteEntry("bio-timed");
    ks.deleteEntry("bio-cred");
    return manager && keys && authenticated && failedOk && cancels && screenLock;
  }
}
