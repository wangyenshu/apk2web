package com.a2w.jnitest;

import android.app.PendingIntent;
import android.app.slice.Slice;
import android.app.slice.SliceSpec;
import android.content.Intent;
import android.credentials.ClearCredentialStateException;
import android.credentials.CreateCredentialException;
import android.credentials.Credential;
import android.credentials.GetCredentialException;
import android.net.Uri;
import android.os.CancellationSignal;
import android.os.OutcomeReceiver;
import android.service.credentials.BeginCreateCredentialRequest;
import android.service.credentials.BeginCreateCredentialResponse;
import android.service.credentials.BeginGetCredentialOption;
import android.service.credentials.BeginGetCredentialRequest;
import android.service.credentials.BeginGetCredentialResponse;
import android.service.credentials.ClearCredentialStateRequest;
import android.service.credentials.CreateEntry;
import android.service.credentials.CredentialEntry;
import android.service.credentials.CredentialProviderService;
import java.util.Collections;

/** A password provider: one saved sign-in (alice), and an account to save new ones in; it remembers the last requests. */
public class TestCredentialProvider extends CredentialProviderService {
  static volatile BeginGetCredentialRequest lastBeginGet;
  static volatile BeginCreateCredentialRequest lastBeginCreate;
  static volatile boolean cleared;

  static final String HINT_USER_NAME = "androidx.credentials.provider.credentialEntry.SLICE_HINT_USER_NAME";
  static final String HINT_TYPE_NAME = "androidx.credentials.provider.credentialEntry.SLICE_HINT_TYPE_DISPLAY_NAME";
  static final String HINT_ACCOUNT_NAME = "androidx.credentials.provider.createEntry.SLICE_HINT_ACCOUNT_NAME";

  private PendingIntent intent(String mode, int code) {
    Intent i = new Intent(this, CredentialProviderActivity.class).putExtra("mode", mode);
    return PendingIntent.getActivity(this, code, i, PendingIntent.FLAG_MUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
  }

  private static Slice slice(String uri, String spec, PendingIntent pi, String[][] texts) {
    Slice.Builder b = new Slice.Builder(Uri.parse(uri), new SliceSpec(spec, 1));
    for (String[] t : texts) b.addText(t[0], null, Collections.singletonList(t[1]));
    b.addAction(pi, new Slice.Builder(Uri.parse(uri + "/action"), new SliceSpec(spec, 1)).build(), null);
    return b.build();
  }

  @Override
  public void onBeginGetCredential(BeginGetCredentialRequest request, CancellationSignal cancellationSignal,
      OutcomeReceiver<BeginGetCredentialResponse, GetCredentialException> callback) {
    lastBeginGet = request;
    BeginGetCredentialResponse.Builder b = new BeginGetCredentialResponse.Builder();
    for (BeginGetCredentialOption o : request.getBeginGetCredentialOptions()) {
      if (!Credential.TYPE_PASSWORD_CREDENTIAL.equals(o.getType())) continue;
      b.addCredentialEntry(new CredentialEntry(o, slice("a2w://credentials/alice", o.getType(), intent("get", 1),
          new String[][] {{"alice", HINT_USER_NAME}, {"Password", HINT_TYPE_NAME}})));
    }
    callback.onResult(b.build());
  }

  @Override
  public void onBeginCreateCredential(BeginCreateCredentialRequest request, CancellationSignal cancellationSignal,
      OutcomeReceiver<BeginCreateCredentialResponse, CreateCredentialException> callback) {
    lastBeginCreate = request;
    callback.onResult(new BeginCreateCredentialResponse.Builder()
        .addCreateEntry(new CreateEntry(slice("a2w://credentials/account", request.getType(), intent("create", 2),
            new String[][] {{"Test Vault account", HINT_ACCOUNT_NAME}})))
        .build());
  }

  @Override
  public void onClearCredentialState(ClearCredentialStateRequest request, CancellationSignal cancellationSignal,
      OutcomeReceiver<Void, ClearCredentialStateException> callback) {
    cleared = true;
    callback.onResult(null);
  }
}
