package com.a2w.jnitest;

import android.content.ComponentName;
import android.content.Intent;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognitionSupport;
import android.speech.RecognitionSupportCallback;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import java.util.ArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Speech recognition: the app's RecognitionService through SpeechRecognizer (results, errors, support, downloads), the system's recognizer. */
final class SpeechChecks {
  private SpeechChecks() {}

  static void run(MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean pass;
      try {
        pass = checks(t, b);
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "speech", e);
        b.append(' ').append(e);
        pass = false;
      }
      final boolean ok = pass;
      t.runOnUiThread(() -> t.check("Speech recognition: the app's RecognitionService, results and errors, support, model downloads, the system recognizer", ok, b.toString()));
    }).start();
  }

  /** what a recognizer's listener hears, in order */
  static final class Log implements RecognitionListener {
    final StringBuffer s = new StringBuffer();
    final CountDownLatch done = new CountDownLatch(1);
    @Override public void onReadyForSpeech(Bundle params) { s.append("ready,"); }
    @Override public void onBeginningOfSpeech() { s.append("begin,"); }
    @Override public void onRmsChanged(float rmsdB) { s.append("rms").append((int) rmsdB).append(','); }
    @Override public void onBufferReceived(byte[] buffer) { s.append("buffer,"); }
    @Override public void onEndOfSpeech() { s.append("end,"); }
    @Override public void onError(int error) { s.append("error").append(error); done.countDown(); }
    @Override public void onResults(Bundle results) {
      ArrayList<String> r = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
      float[] c = results.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES);
      s.append("results:").append(r != null ? String.join("|", r) : null).append(c != null && c.length > 0 ? "/" + c[0] : "");
      done.countDown();
    }
    @Override public void onPartialResults(Bundle partialResults) {
      ArrayList<String> r = partialResults.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
      s.append("partial:").append(r != null ? String.join("|", r) : null).append(',');
    }
    @Override public void onEvent(int eventType, Bundle params) {}
  }

  static boolean checks(final MainActivity t, StringBuilder b) throws Exception {
    final ComponentName cn = new ComponentName(t, TestRecognitionService.class);
    boolean available = SpeechRecognizer.isRecognitionAvailable(t) && !SpeechRecognizer.isOnDeviceRecognitionAvailable(t);
    boolean onDeviceThrew = false;
    try { SpeechRecognizer.createOnDeviceSpeechRecognizer(t); } catch (UnsupportedOperationException e) { onDeviceThrew = true; }
    b.append(" available:").append(available).append(onDeviceThrew);

    // ---- the app's recognizer: results (with partial ones), then an unsupported language
    final SpeechRecognizer[] sr = new SpeechRecognizer[1];
    final Log log = new Log();
    AccessibilityServiceChecks.onMain(() -> {
      sr[0] = SpeechRecognizer.createSpeechRecognizer(t, cn);
      sr[0].setRecognitionListener(log);
      sr[0].startListening(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
          .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US"));
    });
    boolean results = log.done.await(5, TimeUnit.SECONDS) && TestNotificationListener.await("rec:start:", 2000) != null
        && "ready,begin,rms3,partial:hel,end,results:hello world|hello word/0.9".equals(log.s.toString());
    b.append(" results:").append(results).append(' ').append(log.s);
    final Log log2 = new Log();
    AccessibilityServiceChecks.onMain(() -> {
      sr[0].setRecognitionListener(log2);
      sr[0].startListening(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE, "xx"));
    });
    boolean error = log2.done.await(5, TimeUnit.SECONDS) && ("error" + SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED).equals(log2.s.toString());
    TestNotificationListener.await("rec:start:", 1000);
    b.append(" error:").append(error).append(' ').append(log2.s);

    // ---- a session cancelled; recognition support; a model download
    final Log log3 = new Log();
    AccessibilityServiceChecks.onMain(() -> {
      sr[0].setRecognitionListener(log3);
      sr[0].startListening(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH));
      sr[0].cancel();
    });
    boolean cancel = "rec:cancel".equals(TestNotificationListener.await("rec:cancel", 3000));
    b.append(" cancel:").append(cancel);
    final RecognitionSupport[] support = new RecognitionSupport[1];
    final CountDownLatch supported = new CountDownLatch(1);
    AccessibilityServiceChecks.onMain(() -> sr[0].checkRecognitionSupport(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH), Runnable::run,
        new RecognitionSupportCallback() {
          @Override public void onSupportResult(RecognitionSupport s) { support[0] = s; supported.countDown(); }
          @Override public void onError(int error) { supported.countDown(); }
        }));
    boolean sup = supported.await(3, TimeUnit.SECONDS) && support[0] != null && support[0].getInstalledOnDeviceLanguages().contains("en-US")
        && support[0].getOnlineLanguages().size() == 2;
    AccessibilityServiceChecks.onMain(() -> sr[0].triggerModelDownload(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "de-DE")));
    sup &= "rec:download:de-DE".equals(TestNotificationListener.await("rec:download:", 3000));
    b.append(" support:").append(sup);
    AccessibilityServiceChecks.onMain(() -> sr[0].destroy());
    boolean destroyed = "rec:destroyed".equals(TestNotificationListener.await("rec:destroyed", 3000));
    b.append(" destroyed:").append(destroyed);

    // ---- the system's recognizer (the browser's, where it has one): it answers (results or an error)
    final Log log4 = new Log();
    final SpeechRecognizer[] sys = new SpeechRecognizer[1];
    AccessibilityServiceChecks.onMain(() -> {
      sys[0] = SpeechRecognizer.createSpeechRecognizer(t);
      sys[0].setRecognitionListener(log4);
      sys[0].startListening(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH));
    });
    boolean system = log4.done.await(8, TimeUnit.SECONDS) || log4.s.length() > 0;
    AccessibilityServiceChecks.onMain(() -> sys[0].destroy());
    b.append(" system:").append(system).append(' ').append(log4.s);
    boolean details = RecognizerIntent.getVoiceDetailsIntent(t) == null;
    return available && onDeviceThrew && results && error && cancel && sup && destroyed && system && details;
  }
}
