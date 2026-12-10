package com.a2w.jnitest;

import android.app.Activity;
import android.app.VoiceInteractor;
import android.os.Bundle;

/** The voice checks' voice activity: it asks the assistant to confirm. */
public class VoiceActivity extends Activity {
  static volatile boolean voice, root, localSupported, confirmed;
  static volatile String result;

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    voice = isVoiceInteraction();
    root = isVoiceInteractionRoot();
    localSupported = isLocalVoiceInteractionSupported();
    VoiceInteractor vi = getVoiceInteractor();
    if (vi == null) { TestVoiceService.note("no interactor"); finish(); return; }
    vi.submitRequest(new VoiceInteractor.ConfirmationRequest(new VoiceInteractor.Prompt("Are you sure?"), null) {
      @Override public void onConfirmationResult(boolean c, Bundle r) {
        confirmed = c;
        result = r == null ? null : r.getString("k");
        TestVoiceService.note("confirmed");
        finish();
      }
    });
  }
}
