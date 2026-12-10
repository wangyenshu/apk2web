package android.speech.tts;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.os.RemoteException;
import android.text.TextUtils;
import android.util.Log;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.Set;

/**
 * (not API) A TextToSpeech's connection to an app's engine (a TextToSpeechService, bound by its
 * android.intent.action.TTS_SERVICE intent), as AOSP's TextToSpeech talks to an engine: the calls go to the engine's
 * ITextToSpeechService with this connection's callback as the caller identity and the client's parameters (rate,
 * pitch, language, voice), and the engine's callbacks reach the client's progress listener. The browser's engine
 * is TextToSpeech's own.
 */
final class EngineClient implements ServiceConnection {
  private static final String TAG = "TextToSpeech";
  private final TextToSpeech mTts;
  private final Context mContext;
  final String mEngine;
  final Bundle mParams = new Bundle();
  private ITextToSpeechService mService;
  private boolean mEstablished, mBound;
  private final Object mLock = new Object();

  EngineClient(TextToSpeech tts, Context context, String engine) {
    mTts = tts;
    mContext = context;
    mEngine = engine;
  }

  private final ITextToSpeechCallback.Stub mCallback = new ITextToSpeechCallback.Stub() {
    @Override public void onStop(String utteranceId, boolean isStarted) {
      UtteranceProgressListener l = mTts.progressListener();
      if (l != null) l.onStop(utteranceId, isStarted);
    }
    @Override public void onSuccess(String utteranceId) {
      UtteranceProgressListener l = mTts.progressListener();
      if (l != null) l.onDone(utteranceId);
      TextToSpeech.OnUtteranceCompletedListener c = mTts.completedListener();
      if (c != null) c.onUtteranceCompleted(utteranceId);
    }
    @Override public void onError(String utteranceId, int errorCode) {
      UtteranceProgressListener l = mTts.progressListener();
      if (l != null) l.onError(utteranceId, errorCode);
    }
    @Override public void onStart(String utteranceId) {
      UtteranceProgressListener l = mTts.progressListener();
      if (l != null) l.onStart(utteranceId);
    }
    @Override public void onBeginSynthesis(String utteranceId, int sampleRateInHz, int audioFormat, int channelCount) {
      UtteranceProgressListener l = mTts.progressListener();
      if (l != null) l.onBeginSynthesis(utteranceId, sampleRateInHz, audioFormat, channelCount);
    }
    @Override public void onAudioAvailable(String utteranceId, byte[] audio) {
      UtteranceProgressListener l = mTts.progressListener();
      if (l != null) l.onAudioAvailable(utteranceId, audio);
    }
    @Override public void onRangeStart(String utteranceId, int start, int end, int frame) {
      UtteranceProgressListener l = mTts.progressListener();
      if (l != null) l.onRangeStart(utteranceId, start, end, frame);
    }
  };
  IBinder identity() { return mCallback; }

  boolean connect() {
    Intent intent = new Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE);
    intent.setPackage(mEngine);
    mBound = mContext.bindService(intent, this, Context.BIND_AUTO_CREATE);
    if (!mBound) Log.e(TAG, "Failed to bind to " + mEngine);
    return mBound;
  }
  void disconnect() {
    synchronized (mLock) {
      if (mService != null) {
        try {
          mService.setCallback(identity(), null);
          mService.stop(identity());
        } catch (RemoteException e) {
          Log.w(TAG, "Error stopping the engine", e);
        }
      }
      mService = null;
      mEstablished = false;
    }
    if (mBound) {
      mBound = false;
      try { mContext.unbindService(this); } catch (RuntimeException e) { /* already unbound */ }
    }
  }

  @Override public void onServiceConnected(ComponentName name, IBinder service) {
    Log.i(TAG, "Connected to TTS engine");
    synchronized (mLock) {
      mService = ITextToSpeechService.Stub.asInterface(service);
      mEstablished = false;
    }
    // SetupConnectionAsyncTask: the callback and the client's default language, then onInit on the main thread
    new Thread(() -> {
      int result;
      synchronized (mLock) {
        try {
          if (mService == null) return;
          mService.setCallback(identity(), mCallback);
          if (mParams.getString(TextToSpeech.Engine.KEY_PARAM_LANGUAGE) == null) {
            String[] lang = mService.getClientDefaultLanguage();
            mParams.putString(TextToSpeech.Engine.KEY_PARAM_LANGUAGE, lang[0]);
            mParams.putString(TextToSpeech.Engine.KEY_PARAM_COUNTRY, lang[1]);
            mParams.putString(TextToSpeech.Engine.KEY_PARAM_VARIANT, lang[2]);
            mParams.putString(TextToSpeech.Engine.KEY_PARAM_VOICE_NAME, mService.getDefaultVoiceNameFor(lang[0], lang[1], lang[2]));
          }
          Log.i(TAG, "Setting up the connection to TTS engine...");
          result = TextToSpeech.SUCCESS;
        } catch (RemoteException | RuntimeException e) {
          Log.e(TAG, "Error connecting to service, setCallback() failed");
          result = TextToSpeech.ERROR;
        }
      }
      final int r = result;
      new Handler(Looper.getMainLooper()).post(() -> {
        synchronized (mLock) { mEstablished = true; }
        mTts.dispatchOnInit(r);
      });
    }, "TtsSetup").start();
  }
  @Override public void onServiceDisconnected(ComponentName name) {
    Log.i(TAG, "Disconnected from TTS engine");
    synchronized (mLock) {
      mService = null;
      mEstablished = false;
    }
  }

  interface Action<R> { R run(ITextToSpeechService service) throws RemoteException; }
  <R> R run(Action<R> action, R error, String method) {
    synchronized (mLock) {
      if (mService == null) {
        Log.w(TAG, method + " failed: not connected to TTS engine");
        return error;
      }
      if (!mEstablished) {
        Log.w(TAG, method + " failed: TTS engine connection not fully set up");
        return error;
      }
      try {
        return action.run(mService);
      } catch (RemoteException e) {
        Log.e(TAG, method + " failed", e);
        return error;
      }
    }
  }

  // ---------------------------------------------------------------- the calls
  /** the request's parameters over the client's (AOSP's getParams, with its type checks) */
  Bundle params(Bundle params) {
    if (params == null || params.isEmpty()) return mParams;
    Bundle b = new Bundle(mParams);
    b.putAll(params);
    check(b, TextToSpeech.Engine.KEY_PARAM_STREAM, Integer.class, Long.class);
    check(b, TextToSpeech.Engine.KEY_PARAM_SESSION_ID, Integer.class, Long.class);
    check(b, TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, String.class, String.class);
    check(b, TextToSpeech.Engine.KEY_PARAM_VOLUME, Float.class, Double.class);
    check(b, TextToSpeech.Engine.KEY_PARAM_PAN, Float.class, Double.class);
    check(b, TextToSpeech.Engine.KEY_FEATURE_NETWORK_SYNTHESIS, Boolean.class, String.class);
    check(b, TextToSpeech.Engine.KEY_FEATURE_EMBEDDED_SYNTHESIS, Boolean.class, String.class);
    check(b, TextToSpeech.Engine.KEY_FEATURE_NETWORK_TIMEOUT_MS, Integer.class, Long.class);
    check(b, TextToSpeech.Engine.KEY_FEATURE_NETWORK_RETRIES_COUNT, Integer.class, Long.class);
    return b;
  }
  private static void check(Bundle b, String key, Class<?> a, Class<?> c) {
    if (!b.containsKey(key)) return;
    Object v = b.get(key);
    if (!a.isInstance(v) && !c.isInstance(v)) {
      b.remove(key);
      Log.w(TAG, "Synthesis request paramter " + key + " containst value  with invalid type. Should be a " + a.getSimpleName()
          + " or a " + c.getSimpleName());
    }
  }

  int speak(CharSequence text, int queueMode, Bundle params, String utteranceId, Uri recorded) {
    return run(s -> recorded != null ? s.playAudio(identity(), recorded, queueMode, params(params), utteranceId)
        : s.speak(identity(), text, queueMode, params(params), utteranceId), TextToSpeech.ERROR, "speak");
  }
  int playEarcon(Uri earcon, int queueMode, Bundle params, String utteranceId) {
    return run(s -> earcon == null ? TextToSpeech.ERROR : s.playAudio(identity(), earcon, queueMode, params(params), utteranceId),
        TextToSpeech.ERROR, "playEarcon");
  }
  int playSilentUtterance(long durationInMs, int queueMode, String utteranceId) {
    return run(s -> s.playSilence(identity(), durationInMs, queueMode, utteranceId), TextToSpeech.ERROR, "playSilentUtterance");
  }
  boolean isSpeaking() { return run(ITextToSpeechService::isSpeaking, false, "isSpeaking"); }
  int stop() { return run(s -> s.stop(identity()), TextToSpeech.ERROR, "stop"); }
  int synthesizeToFile(CharSequence text, Bundle params, ParcelFileDescriptor fd, String utteranceId) {
    return run(s -> s.synthesizeToFileDescriptor(identity(), text, fd, params(params), utteranceId), TextToSpeech.ERROR, "synthesizeToFile");
  }
  Set<String> getFeatures(Locale locale) {
    return run(s -> {
      String[] features;
      try {
        features = s.getFeaturesForLanguage(locale.getISO3Language(), locale.getISO3Country(), locale.getVariant());
      } catch (MissingResourceException e) {
        Log.w(TAG, "Couldn't retrieve 3 letter ISO 639-2/T language and/or ISO 3166 country code for locale: " + locale, e);
        return null;
      }
      if (features == null) return null;
      HashSet<String> set = new HashSet<>();
      Collections.addAll(set, features);
      return set;
    }, null, "getFeatures");
  }
  Locale getDefaultLanguage() {
    return run(s -> {
      String[] l = s.getClientDefaultLanguage();
      return new Locale(l[0], l[1], l[2]);
    }, null, "getDefaultLanguage");
  }
  int setLanguage(Locale loc) {
    return run(s -> {
      if (loc == null) return TextToSpeech.LANG_NOT_SUPPORTED;
      String language, country;
      try {
        language = loc.getISO3Language();
        country = loc.getISO3Country();
      } catch (MissingResourceException e) {
        Log.w(TAG, "Couldn't retrieve ISO 639-2/T language or ISO 3166 country code for locale: " + loc, e);
        return TextToSpeech.LANG_NOT_SUPPORTED;
      }
      String variant = loc.getVariant();
      int result = s.isLanguageAvailable(language, country, variant);
      if (result >= TextToSpeech.LANG_AVAILABLE) {
        String voiceName = s.getDefaultVoiceNameFor(language, country, variant);
        if (TextUtils.isEmpty(voiceName)) {
          Log.w(TAG, "Couldn't find the default voice for " + language + "-" + country + "-" + variant);
          return TextToSpeech.LANG_NOT_SUPPORTED;
        }
        if (s.loadVoice(identity(), voiceName) == TextToSpeech.ERROR) {
          Log.w(TAG, "The service claimed " + language + "-" + country + "-" + variant + " was available with voice name "
              + voiceName + " but loadVoice returned ERROR");
          return TextToSpeech.LANG_NOT_SUPPORTED;
        }
        Voice voice = voice(s, voiceName);
        if (voice == null) {
          Log.w(TAG, "getDefaultVoiceNameFor returned " + voiceName + " for locale " + language + "-" + country + "-" + variant
              + " but getVoice returns null");
          return TextToSpeech.LANG_NOT_SUPPORTED;
        }
        putVoice(voice);
      }
      return result;
    }, TextToSpeech.LANG_NOT_SUPPORTED, "setLanguage");
  }
  private void putVoice(Voice voice) {
    String language = "", country = "";
    try { language = voice.getLocale().getISO3Language(); } catch (MissingResourceException e) { /* none */ }
    try { country = voice.getLocale().getISO3Country(); } catch (MissingResourceException e) { /* none */ }
    mParams.putString(TextToSpeech.Engine.KEY_PARAM_VOICE_NAME, voice.getName());
    mParams.putString(TextToSpeech.Engine.KEY_PARAM_LANGUAGE, language);
    mParams.putString(TextToSpeech.Engine.KEY_PARAM_COUNTRY, country);
    mParams.putString(TextToSpeech.Engine.KEY_PARAM_VARIANT, voice.getLocale().getVariant());
  }
  Locale getLanguage() {
    return run(s -> new Locale(mParams.getString(TextToSpeech.Engine.KEY_PARAM_LANGUAGE, ""),
        mParams.getString(TextToSpeech.Engine.KEY_PARAM_COUNTRY, ""), mParams.getString(TextToSpeech.Engine.KEY_PARAM_VARIANT, "")),
        null, "getLanguage");
  }
  Set<Locale> getAvailableLanguages() {
    return run(s -> {
      List<Voice> voices = s.getVoices();
      HashSet<Locale> l = new HashSet<>();
      if (voices != null) for (Voice v : voices) l.add(v.getLocale());
      return l;
    }, null, "getAvailableLanguages");
  }
  Set<Voice> getVoices() {
    return run(s -> {
      List<Voice> voices = s.getVoices();
      return voices != null ? new HashSet<>(voices) : new HashSet<Voice>();
    }, null, "getVoices");
  }
  int setVoice(Voice voice) {
    return run(s -> {
      int result = s.loadVoice(identity(), voice.getName());
      if (result == TextToSpeech.SUCCESS) putVoice(voice);
      return result;
    }, TextToSpeech.LANG_NOT_SUPPORTED, "setVoice");
  }
  Voice getVoice() {
    return run(s -> {
      String name = mParams.getString(TextToSpeech.Engine.KEY_PARAM_VOICE_NAME, "");
      return TextUtils.isEmpty(name) ? null : voice(s, name);
    }, null, "getVoice");
  }
  private static Voice voice(ITextToSpeechService s, String name) throws RemoteException {
    List<Voice> voices = s.getVoices();
    if (voices == null) {
      Log.w(TAG, "getVoices returned null");
      return null;
    }
    for (Voice v : voices) if (v.getName().equals(name)) return v;
    Log.w(TAG, "Could not find voice " + name + " in voice list");
    return null;
  }
  Voice getDefaultVoice() {
    return run(s -> {
      String[] l = s.getClientDefaultLanguage();
      if (l == null || l.length == 0) {
        Log.e(TAG, "service.getClientDefaultLanguage() returned empty array");
        return null;
      }
      String language = l[0], country = l.length > 1 ? l[1] : "", variant = l.length > 2 ? l[2] : "";
      if (s.isLanguageAvailable(language, country, variant) < TextToSpeech.LANG_AVAILABLE) return null;
      String name = s.getDefaultVoiceNameFor(language, country, variant);
      if (TextUtils.isEmpty(name)) return null;
      List<Voice> voices = s.getVoices();
      if (voices == null) return null;
      for (Voice v : voices) if (v.getName().equals(name)) return v;
      return null;
    }, null, "getDefaultVoice");
  }
  int isLanguageAvailable(Locale loc) {
    return run(s -> {
      try {
        return s.isLanguageAvailable(loc.getISO3Language(), loc.getISO3Country(), loc.getVariant());
      } catch (MissingResourceException e) {
        Log.w(TAG, "Couldn't retrieve ISO 639-2/T language or ISO 3166 country code for locale: " + loc, e);
        return TextToSpeech.LANG_NOT_SUPPORTED;
      }
    }, TextToSpeech.LANG_NOT_SUPPORTED, "isLanguageAvailable");
  }
}
