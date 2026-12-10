package com.a2w.jnitest;

import android.app.Activity;
import android.content.Intent;
import android.credentials.CreateCredentialResponse;
import android.credentials.Credential;
import android.credentials.GetCredentialResponse;
import android.os.Bundle;
import android.service.credentials.CreateCredentialRequest;
import android.service.credentials.CredentialProviderService;
import android.service.credentials.GetCredentialRequest;

/** The provider's screen for an entry: answers at once (alice's password; a create saved with a note) */
public class CredentialProviderActivity extends Activity {
  static volatile GetCredentialRequest lastGet;
  static volatile CreateCredentialRequest lastCreate;

  @Override protected void onCreate(Bundle state) {
    super.onCreate(state);
    Intent in = getIntent();
    Intent out = new Intent();
    if ("get".equals(in.getStringExtra("mode"))) {
      lastGet = in.getParcelableExtra(CredentialProviderService.EXTRA_GET_CREDENTIAL_REQUEST, GetCredentialRequest.class);
      Bundle b = new Bundle();
      b.putString("androidx.credentials.BUNDLE_KEY_ID", "alice");
      b.putString("androidx.credentials.BUNDLE_KEY_PASSWORD", "s3cret");
      out.putExtra(CredentialProviderService.EXTRA_GET_CREDENTIAL_RESPONSE, new GetCredentialResponse(new Credential(Credential.TYPE_PASSWORD_CREDENTIAL, b)));
    } else {
      lastCreate = in.getParcelableExtra(CredentialProviderService.EXTRA_CREATE_CREDENTIAL_REQUEST, CreateCredentialRequest.class);
      Bundle b = new Bundle();
      b.putString("saved", "in the test vault");
      out.putExtra(CredentialProviderService.EXTRA_CREATE_CREDENTIAL_RESPONSE, new CreateCredentialResponse(b));
    }
    setResult(RESULT_OK, out);
    finish();
  }
}
