package com.a2w.jnitest;

import android.app.VoiceInteractor;
import android.content.Context;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.service.voice.VoiceInteractionSession;
import android.view.View;
import android.widget.TextView;

/** The voice checks' session: it keeps what it is shown and answers confirmations yes. */
public class TestVoiceSession extends VoiceInteractionSession {
  static volatile TestVoiceSession instance;
  static volatile Bundle showArgs;
  static volatile int showFlags;
  static volatile AssistState assist;
  static volatile Bitmap screenshot;
  static volatile String prompt;

  TestVoiceSession(Context c) { super(c); }
  @Override public void onCreate() { super.onCreate(); instance = this; TestVoiceService.note("session create"); }
  @Override public View onCreateContentView() {
    TextView t = new TextView(getContext());
    t.setText("jnitest assistant");
    t.setBackgroundColor(0xffffffff);
    return t;
  }
  @Override public void onShow(Bundle args, int flags) { showArgs = args; showFlags = flags; TestVoiceService.note("show"); }
  @Override public void onHandleAssist(AssistState state) { assist = state; TestVoiceService.note("assist"); }
  @Override public void onHandleScreenshot(Bitmap shot) { screenshot = shot; TestVoiceService.note("screenshot"); }
  @Override public void onHide() { TestVoiceService.note("hide"); }
  @Override public void onDestroy() { TestVoiceService.note("session destroy"); super.onDestroy(); }
  @Override public void onRequestConfirmation(ConfirmationRequest request) {
    VoiceInteractor.Prompt p = request.getVoicePrompt();
    prompt = p == null ? null : String.valueOf(p.getVoicePromptAt(0));
    Bundle result = new Bundle();
    result.putString("k", "v");
    request.sendConfirmationResult(true, result);
    TestVoiceService.note("confirmation");
  }
}
