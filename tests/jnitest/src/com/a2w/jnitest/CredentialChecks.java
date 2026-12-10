package com.a2w.jnitest;

import android.content.ComponentName;
import android.credentials.ClearCredentialStateException;
import android.credentials.ClearCredentialStateRequest;
import android.credentials.CreateCredentialException;
import android.credentials.CreateCredentialRequest;
import android.credentials.CreateCredentialResponse;
import android.credentials.Credential;
import android.credentials.CredentialManager;
import android.credentials.CredentialOption;
import android.credentials.GetCredentialException;
import android.credentials.GetCredentialRequest;
import android.credentials.GetCredentialResponse;
import android.credentials.PrepareGetCredentialResponse;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.OutcomeReceiver;
import android.util.Base64;
import android.util.Log;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Credential Manager: the app's provider (passwords: its entry in the selector, its activity's response, the selector's
 * cancel, a prepared request, saving, clearing) and the browser as the system provider (passkeys through WebAuthn, with
 * a virtual authenticator: made, asserted, refused when excluded).
 */
final class CredentialChecks {
  private CredentialChecks() {}
  static final String TITLE = "credential manager: the app's provider, the selector, passkeys through WebAuthn";
  static final String PASSKEY = "androidx.credentials.TYPE_PUBLIC_KEY_CREDENTIAL";
  static final String REQUEST_JSON = "androidx.credentials.BUNDLE_KEY_REQUEST_JSON";

  static final CountDownLatch DONE = new CountDownLatch(1);

  static void run(MainActivity t) {
    new Thread(() -> {
      try {
        BiometricChecks.DONE.await(400, TimeUnit.SECONDS);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      }
      StringBuilder b = new StringBuilder();
      try {
        t.check(TITLE, checks(t, b), b.toString());
      } catch (Throwable e) {
        Log.e("JNITEST", "credentials", e);
        t.check(TITLE, false, b + " " + e);
      }
      DONE.countDown();
    }).start();
  }

  /** an outcome, awaited */
  static final class Out<R, E extends Throwable> implements OutcomeReceiver<R, E> {
    final CountDownLatch latch = new CountDownLatch(1);
    volatile R result;
    volatile E error;
    @Override public void onResult(R r) { result = r; latch.countDown(); }
    @Override public void onError(E e) { error = e; latch.countDown(); }
    boolean await() throws InterruptedException { return latch.await(15, TimeUnit.SECONDS); }
    String what() { return result != null ? "result " + result : error != null ? "error " + error : "nothing"; }
  }

  static String b64(byte[] b) { return Base64.encodeToString(b, Base64.URL_SAFE | Base64.NO_PADDING | Base64.NO_WRAP); }

  static GetCredentialRequest passwordRequest() {
    return new GetCredentialRequest.Builder(new Bundle())
        .addCredentialOption(new CredentialOption.Builder(Credential.TYPE_PASSWORD_CREDENTIAL, new Bundle(), new Bundle()).build()).build();
  }

  static boolean checks(MainActivity t, StringBuilder b) throws Exception {
    final Executor exec = t.getMainExecutor();
    final CredentialManager cm = t.getSystemService(CredentialManager.class);

    // ---- the service and its providers
    boolean service = cm.isEnabledCredentialProviderService(new ComponentName(t, TestCredentialProvider.class))
        && !cm.isEnabledCredentialProviderService(new ComponentName(t, "com.a2w.jnitest.NoProvider"));
    b.append(service ? " service" : " service?");

    // ---- a password: the provider's entry, picked in the selector; its activity answers
    final Out<GetCredentialResponse, GetCredentialException> got = new Out<>();
    t.runOnUiThread(() -> cm.getCredential(t, passwordRequest(), new CancellationSignal(), exec, got));
    boolean selector = ControlsChecks.waitText("Choose a saved sign-in") && ControlsChecks.waitText("Test Vault") && ControlsChecks.waitText("alice")
        && ImeChecks.tap("alice");
    boolean answered = got.await();
    Credential c = got.result == null ? null : got.result.getCredential();
    boolean password = selector && answered && c != null && Credential.TYPE_PASSWORD_CREDENTIAL.equals(c.getType())
        && "alice".equals(c.getData().getString("androidx.credentials.BUNDLE_KEY_ID")) && "s3cret".equals(c.getData().getString("androidx.credentials.BUNDLE_KEY_PASSWORD"))
        && TestCredentialProvider.lastBeginGet != null && TestCredentialProvider.lastBeginGet.getBeginGetCredentialOptions().size() == 1
        && CredentialProviderActivity.lastGet != null && t.getPackageName().equals(CredentialProviderActivity.lastGet.getCallingAppInfo().getPackageName())
        && CredentialProviderActivity.lastGet.getCredentialOptions().size() == 1
        && Credential.TYPE_PASSWORD_CREDENTIAL.equals(CredentialProviderActivity.lastGet.getCredentialOptions().get(0).getType());
    b.append(password ? " password" : " password?" + selector + answered + got.what() + CredentialProviderActivity.lastGet);

    // ---- the selector cancelled; a type nobody has; a prepared request, shown later
    final Out<GetCredentialResponse, GetCredentialException> cancelled = new Out<>();
    t.runOnUiThread(() -> cm.getCredential(t, passwordRequest(), new CancellationSignal(), exec, cancelled));
    boolean cancelClicked = ControlsChecks.waitText("Choose a saved sign-in") && AppWidgetChecks.clickExact("Cancel");
    boolean userCancel = cancelClicked && cancelled.await() && cancelled.error != null
        && GetCredentialException.TYPE_USER_CANCELED.equals(cancelled.error.getType());
    final Out<GetCredentialResponse, GetCredentialException> none = new Out<>();
    t.runOnUiThread(() -> cm.getCredential(t, new GetCredentialRequest.Builder(new Bundle())
        .addCredentialOption(new CredentialOption.Builder("com.a2w.jnitest.NO_SUCH_TYPE", new Bundle(), new Bundle()).build()).build(),
        new CancellationSignal(), exec, none));
    boolean noCredential = none.await() && none.error != null && GetCredentialException.TYPE_NO_CREDENTIAL.equals(none.error.getType());
    final Out<PrepareGetCredentialResponse, GetCredentialException> prepared = new Out<>();
    t.runOnUiThread(() -> cm.prepareGetCredential(passwordRequest(), new CancellationSignal(), exec, prepared));
    boolean prep = prepared.await() && prepared.result != null && prepared.result.hasCredentialResults(Credential.TYPE_PASSWORD_CREDENTIAL)
        && !prepared.result.hasCredentialResults(PASSKEY) && !prepared.result.hasAuthenticationResults() && !prepared.result.hasRemoteResults();
    final Out<GetCredentialResponse, GetCredentialException> shown = new Out<>();
    if (prep) t.runOnUiThread(() -> cm.getCredential(t, prepared.result.getPendingGetCredentialHandle(), new CancellationSignal(), exec, shown));
    boolean preparedShown = prep && ControlsChecks.waitText("Choose a saved sign-in") && ImeChecks.tap("alice") && shown.await()
        && shown.result != null && "alice".equals(shown.result.getCredential().getData().getString("androidx.credentials.BUNDLE_KEY_ID"));
    boolean flows = userCancel && noCredential && preparedShown;
    b.append(flows ? " flows" : " flows?" + userCancel + cancelled.what() + noCredential + none.what() + prep + prepared.what() + preparedShown + shown.what());

    // ---- saving a password: the provider's account in the selector
    Bundle pw = new Bundle();
    pw.putString("androidx.credentials.BUNDLE_KEY_ID", "bob");
    pw.putString("androidx.credentials.BUNDLE_KEY_PASSWORD", "hunter2");
    final Out<CreateCredentialResponse, CreateCredentialException> saved = new Out<>();
    t.runOnUiThread(() -> cm.createCredential(t, new CreateCredentialRequest.Builder(Credential.TYPE_PASSWORD_CREDENTIAL, pw, new Bundle()).build(),
        new CancellationSignal(), exec, saved));
    boolean saveSelector = ControlsChecks.waitText("Save password for") && ImeChecks.tap("Test Vault account");
    boolean save = saveSelector && saved.await() && saved.result != null && "in the test vault".equals(saved.result.getData().getString("saved"))
        && TestCredentialProvider.lastBeginCreate != null && Credential.TYPE_PASSWORD_CREDENTIAL.equals(TestCredentialProvider.lastBeginCreate.getType())
        && CredentialProviderActivity.lastCreate != null && "bob".equals(CredentialProviderActivity.lastCreate.getData().getString("androidx.credentials.BUNDLE_KEY_ID"));
    b.append(save ? " save" : " save?" + saveSelector + saved.what());

    // ---- a passkey: the browser alone (the provider only keeps passwords): made, asserted, excluded
    byte[] challenge = new byte[32];
    new java.security.SecureRandom().nextBytes(challenge);
    JSONObject create = new JSONObject()
        .put("rp", new JSONObject().put("id", "localhost").put("name", "jnitest"))
        .put("user", new JSONObject().put("id", b64("user-1".getBytes("UTF-8"))).put("name", "alice").put("displayName", "Alice"))
        .put("challenge", b64(challenge))
        .put("pubKeyCredParams", new JSONArray().put(new JSONObject().put("type", "public-key").put("alg", -7)))
        .put("authenticatorSelection", new JSONObject().put("residentKey", "required").put("userVerification", "required"))
        .put("timeout", 60000);
    Bundle cd = new Bundle();
    cd.putString(REQUEST_JSON, create.toString());
    final Out<CreateCredentialResponse, CreateCredentialException> made = new Out<>();
    t.runOnUiThread(() -> cm.createCredential(t, new CreateCredentialRequest.Builder(PASSKEY, cd, cd).build(), new CancellationSignal(), exec, made));
    String id = null;
    boolean madeOk = made.await() && made.result != null;
    if (madeOk) {
      JSONObject reg = new JSONObject(made.result.getData().getString("androidx.credentials.BUNDLE_KEY_REGISTRATION_RESPONSE_JSON"));
      id = reg.getString("id");
      madeOk = "public-key".equals(reg.getString("type")) && reg.getJSONObject("response").getString("attestationObject").length() > 0
          && new String(Base64.decode(reg.getJSONObject("response").getString("clientDataJSON"), Base64.URL_SAFE), "UTF-8").contains(b64(challenge));
    }
    JSONObject request = new JSONObject().put("challenge", b64(challenge)).put("rpId", "localhost").put("userVerification", "required")
        .put("allowCredentials", new JSONArray().put(new JSONObject().put("type", "public-key").put("id", id)));
    Bundle rd = new Bundle();
    rd.putString(REQUEST_JSON, request.toString());
    final Out<GetCredentialResponse, GetCredentialException> asserted = new Out<>();
    t.runOnUiThread(() -> cm.getCredential(t, new GetCredentialRequest.Builder(new Bundle())
        .addCredentialOption(new CredentialOption.Builder(PASSKEY, rd, rd).build()).build(), new CancellationSignal(), exec, asserted));
    boolean assertedOk = asserted.await() && asserted.result != null && PASSKEY.equals(asserted.result.getCredential().getType());
    if (assertedOk) {
      JSONObject auth = new JSONObject(asserted.result.getCredential().getData().getString("androidx.credentials.BUNDLE_KEY_AUTHENTICATION_RESPONSE_JSON"));
      assertedOk = id.equals(auth.getString("id")) && auth.getJSONObject("response").getString("signature").length() > 0
          && auth.getJSONObject("response").getString("authenticatorData").length() > 0;
    }
    create.put("excludeCredentials", new JSONArray().put(new JSONObject().put("type", "public-key").put("id", id)));
    Bundle xd = new Bundle();
    xd.putString(REQUEST_JSON, create.toString());
    final Out<CreateCredentialResponse, CreateCredentialException> excluded = new Out<>();
    t.runOnUiThread(() -> cm.createCredential(t, new CreateCredentialRequest.Builder(PASSKEY, xd, xd).build(), new CancellationSignal(), exec, excluded));
    boolean excludedOk = excluded.await() && excluded.error != null
        && "androidx.credentials.TYPE_CREATE_PUBLIC_KEY_CREDENTIAL_DOM_EXCEPTION/androidx.credentials.TYPE_INVALID_STATE_ERROR".equals(excluded.error.getType());
    boolean passkey = madeOk && assertedOk && excludedOk;
    b.append(passkey ? " passkey" : " passkey?" + madeOk + made.what() + assertedOk + asserted.what() + excludedOk + excluded.what());

    // ---- clearing the state: the providers hear it
    final Out<Void, ClearCredentialStateException> clear = new Out<>();
    t.runOnUiThread(() -> cm.clearCredentialState(new ClearCredentialStateRequest(new Bundle()), new CancellationSignal(), exec, clear));
    boolean clearOk = clear.await() && clear.error == null && TestCredentialProvider.cleared;
    b.append(clearOk ? " clear" : " clear?" + clear.what());
    return service && password && flows && save && passkey && clearOk;
  }
}
