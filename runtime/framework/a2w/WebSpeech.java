package a2w;

import android.content.AttributionSource;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.RemoteException;
import android.speech.IModelDownloadListener;
import android.speech.IRecognitionListener;
import android.speech.IRecognitionService;
import android.speech.IRecognitionSupportCallback;
import android.speech.RecognitionSupport;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.util.Log;
import java.util.ArrayList;
import java.util.Collections;
import org.teavm.jso.JSBody;

/**
 * (not API) The system's speech recognizer: the browser's Web Speech API (SpeechRecognition), where the browser has it.
 * One session at a time, as a RecognitionService serves: the intent's language, partial results and maximum results
 * go to the browser's recognition; its audio and speech starting and ending, interim and final results and errors
 * come back as the listener's calls (no RMS levels or audio buffers: the browser gives none). It needs RECORD_AUDIO,
 * as the platform's recognizers do; the browser asks for the microphone itself.
 */
public final class WebSpeech extends IRecognitionService.Stub {
  private static final String TAG = "WebSpeech";
  /** the recognizer's name in voice_recognition_service, and what SpeechRecognizer connects to by default */
  public static final ComponentName COMPONENT = new ComponentName("android", "a2w.WebSpeech");
  private static WebSpeech sInstance;
  public static synchronized WebSpeech get() {
    if (sInstance == null) sInstance = new WebSpeech();
    return sInstance;
  }
  private WebSpeech() {}

  @JSBody(script = "return !!(HW.speech && HW.speech.available());")
  public static native boolean available();
  @JSBody(params = {"id", "lang", "interim", "max"}, script = "HW.speech.start(id, lang, interim, max);")
  private static native void jsStart(int id, String lang, boolean interim, int max);
  @JSBody(params = "id", script = "HW.speech.stop(id);")
  private static native void jsStop(int id);
  @JSBody(params = "id", script = "HW.speech.abort(id);")
  private static native void jsAbort(int id);

  private IRecognitionListener mListener;
  private int mSession;
  private boolean mFinal;

  @Override public synchronized void startListening(Intent intent, IRecognitionListener listener, AttributionSource attributionSource) throws RemoteException {
    if (mListener != null && mListener.asBinder() != listener.asBinder()) {
      listener.onError(SpeechRecognizer.ERROR_RECOGNIZER_BUSY);
      return;
    }
    if (ActivityThread.baseContext().checkPermission(android.Manifest.permission.RECORD_AUDIO, android.os.Process.myPid(),
        android.os.Process.myUid()) != PackageManager.PERMISSION_GRANTED) {
      listener.onError(SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS);
      return;
    }
    if (mListener != null) jsAbort(mSession);
    mListener = listener;
    mSession++;
    mFinal = false;
    String lang = intent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE);
    boolean partial = intent.getBooleanExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false);
    int max = intent.getIntExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5);
    jsStart(mSession, lang != null ? lang.replace('_', '-') : "", partial, Math.max(1, max));
  }
  @Override public synchronized void stopListening(IRecognitionListener listener) throws RemoteException {
    if (mListener == null || mListener.asBinder() != listener.asBinder()) {
      listener.onError(SpeechRecognizer.ERROR_CLIENT);
      return;
    }
    jsStop(mSession);
  }
  @Override public synchronized void cancel(IRecognitionListener listener, boolean isShutdown) {
    if (mListener != null && mListener.asBinder() == listener.asBinder()) {
      jsAbort(mSession);
      mListener = null;
    }
  }
  /** what the browser's recognizer supports is not listed: the language asked for, if any, as installed */
  @Override public void checkRecognitionSupport(Intent intent, AttributionSource attributionSource, IRecognitionSupportCallback callback) throws RemoteException {
    String lang = intent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE);
    RecognitionSupport.Builder b = new RecognitionSupport.Builder();
    if (lang != null) b.setInstalledOnDeviceLanguages(Collections.emptyList()).setOnlineLanguages(Collections.singletonList(lang));
    callback.onSupportResult(b.build());
  }
  @Override public void triggerModelDownload(Intent intent, AttributionSource attributionSource, IModelDownloadListener listener) throws RemoteException {
    listener.onError(SpeechRecognizer.ERROR_CANNOT_LISTEN_TO_DOWNLOAD_EVENTS);
  }

  /**
   * the browser's event (Main.onSpeech): 0 audio started, 1 speech started, 2 speech ended, 3 interim results,
   * 4 final results (data: "text\tconfidence" lines), 5 error (data: the Web Speech error), 6 the recognition ended
   */
  static void event(int session, int kind, String data) {
    IRecognitionListener l;
    WebSpeech w = get();
    synchronized (w) {
      if (session != w.mSession || w.mListener == null) return;
      l = w.mListener;
      if (kind == 4) w.mFinal = true;
      if (kind == 4 || kind == 5) w.mListener = null;
      if (kind == 6) {
        // ended with neither results nor an error: nothing recognized
        if (!w.mFinal) { w.mListener = null; kind = 5; data = "no-match"; } else return;
      }
    }
    try {
      switch (kind) {
        case 0: l.onReadyForSpeech(new Bundle()); break;
        case 1: l.onBeginningOfSpeech(); break;
        case 2: l.onEndOfSpeech(); break;
        case 3: l.onPartialResults(results(data)); break;
        case 4: l.onResults(results(data)); break;
        case 5: l.onError(error(data)); break;
        default: break;
      }
    } catch (RemoteException | RuntimeException e) {
      Log.w(TAG, "listener", e);
    }
  }
  private static Bundle results(String data) {
    ArrayList<String> texts = new ArrayList<>();
    ArrayList<Float> conf = new ArrayList<>();
    for (String line : data.split("\n")) {
      if (line.isEmpty()) continue;
      int t = line.lastIndexOf('\t');
      texts.add(t < 0 ? line : line.substring(0, t));
      float c = -1;
      if (t >= 0) try { c = Float.parseFloat(line.substring(t + 1)); } catch (NumberFormatException ignored) { }
      conf.add(c);
    }
    Bundle b = new Bundle();
    b.putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, texts);
    float[] f = new float[conf.size()];
    for (int i = 0; i < f.length; i++) f[i] = conf.get(i);
    b.putFloatArray(SpeechRecognizer.CONFIDENCE_SCORES, f);
    return b;
  }
  /** the Web Speech error as SpeechRecognizer's */
  static int error(String e) {
    switch (e) {
      case "no-speech": return SpeechRecognizer.ERROR_SPEECH_TIMEOUT;
      case "audio-capture": return SpeechRecognizer.ERROR_AUDIO;
      case "network": return SpeechRecognizer.ERROR_NETWORK;
      case "not-allowed": case "service-not-allowed": return SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS;
      case "language-not-supported": return SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED;
      case "no-match": return SpeechRecognizer.ERROR_NO_MATCH;
      case "aborted": return SpeechRecognizer.ERROR_CLIENT;
      default: return SpeechRecognizer.ERROR_SERVER;
    }
  }
}
