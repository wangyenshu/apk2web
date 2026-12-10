package com.a2w.jnitest;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.RemoteException;
import android.speech.RecognitionService;
import android.speech.RecognitionSupport;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;

/** A speech recognizer: it "hears" hello world (partial results first), and knows no language "xx". */
public class TestRecognitionService extends RecognitionService {
  private final Handler h = new Handler(Looper.getMainLooper());

  @Override protected void onStartListening(Intent intent, Callback cb) {
    TestNotificationListener.add("rec:start:" + cb.getCallingUid());
    if ("xx".equals(intent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE))) {
      h.post(() -> { try { cb.error(SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED); } catch (RemoteException e) { throw new RuntimeException(e); } });
      return;
    }
    final boolean partial = intent.getBooleanExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false);
    h.postDelayed(() -> {
      try {
        cb.readyForSpeech(new Bundle());
        cb.beginningOfSpeech();
        cb.rmsChanged(3f);
        if (partial) {
          Bundle p = new Bundle();
          p.putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, new ArrayList<>(Collections.singletonList("hel")));
          cb.partialResults(p);
        }
        cb.endOfSpeech();
        Bundle r = new Bundle();
        r.putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, new ArrayList<>(Arrays.asList("hello world", "hello word")));
        r.putFloatArray(SpeechRecognizer.CONFIDENCE_SCORES, new float[] {0.9f, 0.4f});
        cb.results(r);
      } catch (RemoteException e) {
        throw new RuntimeException(e);
      }
    }, 50);
  }
  @Override protected void onCancel(Callback cb) { TestNotificationListener.add("rec:cancel"); }
  @Override protected void onStopListening(Callback cb) { TestNotificationListener.add("rec:stop"); }
  @Override public void onCheckRecognitionSupport(Intent intent, SupportCallback cb) {
    cb.onSupportResult(new RecognitionSupport.Builder().setInstalledOnDeviceLanguages(Collections.singletonList("en-US"))
        .setOnlineLanguages(Arrays.asList("en-US", "de-DE")).build());
  }
  @Override public void onTriggerModelDownload(Intent intent) { TestNotificationListener.add("rec:download:" + intent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE)); }
  @Override public void onDestroy() { TestNotificationListener.add("rec:destroyed"); super.onDestroy(); }
}
