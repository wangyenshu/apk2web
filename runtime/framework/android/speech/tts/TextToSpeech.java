package android.speech.tts;

import a2w.Device;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import java.io.File;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Text to speech with the browser's speech synthesis (speechSynthesis): its voices are the engine's voices. The queue
 * is kept here as the platform's engine keeps it (QUEUE_FLUSH drops what is queued, silences and earcons take their
 * turn); one utterance at a time goes to the browser. Earcons and speech added with addSpeech play as media files.
 * synthesizeToFile is not possible (the browser does not give the audio). Progress callbacks run on the main thread.
 * An app's own engine (a TextToSpeechService, requested by its package name or set as the default engine) is bound
 * and talked to as AOSP's TextToSpeech does (EngineClient).
 */
public class TextToSpeech {
  public static final int SUCCESS = 0, ERROR = -1, STOPPED = -2;
  public static final int ERROR_SYNTHESIS = -3, ERROR_SERVICE = -4, ERROR_OUTPUT = -5, ERROR_NETWORK = -6, ERROR_NETWORK_TIMEOUT = -7,
      ERROR_INVALID_REQUEST = -8, ERROR_NOT_INSTALLED_YET = -9;
  public static final int QUEUE_FLUSH = 0, QUEUE_ADD = 1;
  /** @hide (an engine's queue mode: drop everything of the caller, which goes away) */
  public static final int QUEUE_DESTROY = 2;
  public static final int LANG_COUNTRY_VAR_AVAILABLE = 2, LANG_COUNTRY_AVAILABLE = 1, LANG_AVAILABLE = 0, LANG_MISSING_DATA = -1, LANG_NOT_SUPPORTED = -2;
  public static final String ACTION_TTS_QUEUE_PROCESSING_COMPLETED = "android.speech.tts.TTS_QUEUE_PROCESSING_COMPLETED";
  /** the engine's package name */
  static final String ENGINE = "a2w.speech";
  private static final String TAG = "TextToSpeech";

  public interface OnInitListener { void onInit(int status); }
  @Deprecated public interface OnUtteranceCompletedListener { void onUtteranceCompleted(String utteranceId); }

  public class Engine {
    public static final int DEFAULT_RATE = 100, DEFAULT_PITCH = 100, USE_DEFAULTS = 0, DEFAULT_STREAM = 3;
    public static final float DEFAULT_VOLUME = 1.0f, DEFAULT_PAN = 0.0f;
    public static final int CHECK_VOICE_DATA_PASS = 1, CHECK_VOICE_DATA_FAIL = 0, CHECK_VOICE_DATA_BAD_DATA = -1,
        CHECK_VOICE_DATA_MISSING_DATA = -2, CHECK_VOICE_DATA_MISSING_VOLUME = -3;
    public static final String KEY_PARAM_UTTERANCE_ID = "utteranceId", KEY_PARAM_VOLUME = "volume", KEY_PARAM_PAN = "pan",
        KEY_PARAM_STREAM = "streamType", KEY_PARAM_SESSION_ID = "sessionId", KEY_FEATURE_NETWORK_SYNTHESIS = "networkTts",
        KEY_FEATURE_EMBEDDED_SYNTHESIS = "embeddedTts", KEY_FEATURE_NETWORK_TIMEOUT_MS = "networkTimeoutMs",
        KEY_FEATURE_NETWORK_RETRIES_COUNT = "networkRetriesCount", KEY_FEATURE_NOT_INSTALLED = "notInstalled",
        SERVICE_META_DATA = "android.speech.tts", INTENT_ACTION_TTS_SERVICE = "android.intent.action.TTS_SERVICE",
        ACTION_CHECK_TTS_DATA = "android.speech.tts.engine.CHECK_TTS_DATA", ACTION_INSTALL_TTS_DATA = "android.speech.tts.engine.INSTALL_TTS_DATA",
        ACTION_TTS_DATA_INSTALLED = "android.speech.tts.engine.TTS_DATA_INSTALLED", ACTION_GET_SAMPLE_TEXT = "android.speech.tts.engine.GET_SAMPLE_TEXT",
        EXTRA_SAMPLE_TEXT = "sampleText", EXTRA_AVAILABLE_VOICES = "availableVoices", EXTRA_UNAVAILABLE_VOICES = "unavailableVoices";
    /** @hide the request parameters a client sends its engine */
    public static final String KEY_PARAM_RATE = "rate", KEY_PARAM_VOICE_NAME = "voiceName", KEY_PARAM_LANGUAGE = "language",
        KEY_PARAM_COUNTRY = "country", KEY_PARAM_VARIANT = "variant", KEY_PARAM_ENGINE = "engine", KEY_PARAM_PITCH = "pitch",
        KEY_PARAM_AUDIO_ATTRIBUTES = "audioAttributes";
  }

  public static class EngineInfo {
    public String name, label;
    public int icon;
    /** @hide whether the engine is the platform's; its rank among the others */
    public boolean system;
    /** @hide */
    public int priority;
    public EngineInfo() {}
    @Override public String toString() { return "EngineInfo{name=" + name + "}"; }
  }

  // ------------------------------------------------------------ the engine's queue (shared, like the platform's engine)
  private static final int SPEAK = 0, SILENCE = 1, AUDIO = 2;
  private static final class Item {
    final TextToSpeech owner;
    final int kind;
    final CharSequence text;
    final long silenceMs;
    final Object audio;   // Integer resource id, String path or Uri
    final String utteranceId;
    final float volume;
    int pageId;
    boolean started;
    MediaPlayer player;
    Item(TextToSpeech owner, int kind, CharSequence text, long silenceMs, Object audio, String utteranceId, float volume) {
      this.owner = owner; this.kind = kind; this.text = text; this.silenceMs = silenceMs; this.audio = audio;
      this.utteranceId = utteranceId; this.volume = volume;
    }
  }
  private static final ArrayDeque<Item> sQueue = new ArrayDeque<>();
  private static Item sCurrent;
  private static int sNextPageId = 1;
  private static final HashMap<Integer, Object> sPending = new HashMap<>();   // page id -> Item or TextToSpeech (ready)
  private static Handler sMain;
  private static Handler main() { if (sMain == null) sMain = new Handler(Looper.getMainLooper()); return sMain; }

  private final Context mContext;
  private OnInitListener mInitListener;
  private UtteranceProgressListener mProgress;
  private OnUtteranceCompletedListener mCompleted;
  private boolean mReady, mShutdown;
  private Locale mLanguage;
  private Voice mVoice;
  private float mRate = 1f, mPitch = 1f;
  private final HashMap<String, Object> mEarcons = new HashMap<>(), mSpeech = new HashMap<>();
  /** an app's engine in use (its TextToSpeechService); null with the browser's */
  private EngineClient mClient;
  private String mCurrentEngine, mRequestedEngine;
  private final boolean mUseFallback;

  public TextToSpeech(Context context, OnInitListener listener) { this(context, listener, null); }
  public TextToSpeech(Context context, OnInitListener listener, String engine) { this(context, listener, engine, null, true); }
  /** @hide */
  public TextToSpeech(Context context, OnInitListener listener, String engine, String packageName, boolean useFallback) {
    mContext = context;
    mInitListener = listener;
    mRequestedEngine = engine;
    mUseFallback = useFallback;
    initTts();
  }
  /** AOSP's initTts: the requested engine, else (with fallback) the default engine, else the highest ranked */
  private int initTts() {
    if (mRequestedEngine != null) {
      if (isEngineInstalled(mRequestedEngine)) {
        if (connectToEngine(mRequestedEngine)) return SUCCESS;
        if (!mUseFallback) return initFailed();
      } else if (!mUseFallback) {
        android.util.Log.i(TAG, "Requested engine not installed: " + mRequestedEngine);
        return initFailed();
      }
    }
    String dflt = getDefaultEngine();
    if (dflt != null && !dflt.equals(mRequestedEngine) && connectToEngine(dflt)) return SUCCESS;
    if (!ENGINE.equals(dflt) && !ENGINE.equals(mRequestedEngine) && connectToEngine(ENGINE)) return SUCCESS;
    return initFailed();
  }
  private int initFailed() {
    mCurrentEngine = null;
    main().post(() -> dispatchOnInit(ERROR));
    return ERROR;
  }
  private boolean connectToEngine(String engine) {
    if (ENGINE.equals(engine)) {
      if (!Device.ttsAvailable()) return false;
      mCurrentEngine = ENGINE;
      int id = sNextPageId++;
      sPending.put(id, this);
      Device.ttsReady(id);
      return true;
    }
    EngineClient c = new EngineClient(this, mContext, engine);
    if (!c.connect()) return false;
    mClient = c;
    mCurrentEngine = engine;
    return true;
  }
  void dispatchOnInit(int result) {
    if (mShutdown) return;
    mReady = result == SUCCESS;
    if (mInitListener != null) mInitListener.onInit(result);
  }
  UtteranceProgressListener progressListener() { return mProgress; }
  OnUtteranceCompletedListener completedListener() { return mCompleted; }
  /** @hide the engine in use (its package name) */
  public String getCurrentEngine() { return mCurrentEngine; }

  /** events of the page's speech (site/hw.js "text to speech"), on the main thread */
  public static void onPageEvent(int id, int kind, int a, int b) {
    Object o = sPending.get(id);
    if (o instanceof TextToSpeech) {
      sPending.remove(id);
      TextToSpeech t = (TextToSpeech) o;
      if (t.mShutdown) return;
      t.mReady = a != 0;
      if (t.mInitListener != null) t.mInitListener.onInit(t.mReady ? SUCCESS : ERROR);
      return;
    }
    if (!(o instanceof Item) || o != sCurrent) return;
    Item it = (Item) o;
    switch (kind) {
      case 0: started(it); break;
      case 1: finish(it, SUCCESS, false); break;
      case 2: finish(it, ERROR_SYNTHESIS, false); break;
      case 3: if (it.utteranceId != null && it.owner.mProgress != null) it.owner.mProgress.onRangeStart(it.utteranceId, a, b, 0); break;
      default: break;
    }
  }

  private int enqueue(Item it, int queueMode) {
    if (mShutdown || !mReady) {
      android.util.Log.w(TAG, "speak failed: not bound to TTS engine");
      return ERROR;
    }
    if (queueMode == QUEUE_FLUSH) stopAll(this);   // the platform's engine keeps a queue per client
    else if (queueMode != QUEUE_ADD) return ERROR;
    sQueue.add(it);
    next();
    return SUCCESS;
  }
  private static void next() {
    if (sCurrent != null || sQueue.isEmpty()) return;
    Item it = sQueue.poll();
    sCurrent = it;
    switch (it.kind) {
      case SPEAK: {
        it.pageId = sNextPageId++;
        sPending.put(it.pageId, it);
        TextToSpeech t = it.owner;
        Locale l = t.mVoice != null ? t.mVoice.getLocale() : t.getLanguageOrDefault();
        Device.ttsSpeak(it.pageId, it.text.toString(), tag(l), t.mVoice != null ? t.mVoice.getName() : "", t.mRate, t.mPitch, it.volume);
        break;
      }
      case SILENCE:
        started(it);
        main().postDelayed(() -> { if (sCurrent == it) finish(it, SUCCESS, false); }, Math.max(0, it.silenceMs));
        break;
      default:
        playAudio(it);
        break;
    }
  }
  private static void playAudio(Item it) {
    try {
      MediaPlayer mp;
      if (it.audio instanceof Integer) {
        mp = MediaPlayer.create(it.owner.mContext, (Integer) it.audio);
      } else {
        mp = new MediaPlayer();
        if (it.audio instanceof Uri) mp.setDataSource(it.owner.mContext, (Uri) it.audio);
        else mp.setDataSource((String) it.audio);
        mp.prepare();
      }
      if (mp == null) throw new java.io.IOException("cannot open " + it.audio);
      it.player = mp;
      mp.setVolume(it.volume, it.volume);
      mp.setOnCompletionListener(p -> { if (sCurrent == it) finish(it, SUCCESS, false); });
      mp.setOnErrorListener((p, what, extra) -> { if (sCurrent == it) finish(it, ERROR_OUTPUT, false); return true; });
      started(it);
      mp.start();
    } catch (Exception e) {
      android.util.Log.w(TAG, "cannot play " + it.audio + ": " + e);
      main().post(() -> { if (sCurrent == it) finish(it, ERROR_OUTPUT, false); });
    }
  }
  private static void started(Item it) {
    if (it.started) return;
    it.started = true;
    if (it.utteranceId != null && it.owner.mProgress != null) it.owner.mProgress.onStart(it.utteranceId);
  }
  /** an item ended: SUCCESS, an error code, or STOPPED (interrupted if it had started) */
  private static void finish(Item it, int result, boolean stopped) {
    if (sCurrent == it) sCurrent = null;
    sPending.remove(it.pageId);
    if (it.player != null) { it.player.release(); it.player = null; }
    TextToSpeech t = it.owner;
    if (it.utteranceId != null) {
      if (stopped) {
        if (t.mProgress != null) t.mProgress.onStop(it.utteranceId, it.started);
      } else if (result == SUCCESS) {
        if (t.mProgress != null) t.mProgress.onDone(it.utteranceId);
        if (t.mCompleted != null) t.mCompleted.onUtteranceCompleted(it.utteranceId);
      } else if (t.mProgress != null) {
        t.mProgress.onError(it.utteranceId, result);
      }
    }
    if (!stopped) {
      next();
      if (sCurrent == null && sQueue.isEmpty() && t.mContext != null) t.mContext.sendBroadcast(new Intent(ACTION_TTS_QUEUE_PROCESSING_COMPLETED));
    }
  }
  /** drops the queue: the owner's items, or every item */
  private static void stopAll(TextToSpeech owner) {
    Item cur = sCurrent;
    if (cur != null && (owner == null || cur.owner == owner)) {
      sCurrent = null;
      if (cur.kind == SPEAK) Device.ttsCancel();
      finish(cur, STOPPED, true);
    }
    for (Item it : new ArrayList<>(sQueue)) {
      if (owner != null && it.owner != owner) continue;
      sQueue.remove(it);
      finish(it, STOPPED, true);
    }
    next();   // other clients' items
  }

  private static String utteranceId(HashMap<String, String> params) { return params == null ? null : params.get(Engine.KEY_PARAM_UTTERANCE_ID); }
  private static float volume(Bundle params) { return params == null ? 1f : Math.max(0f, Math.min(1f, params.getFloat(Engine.KEY_PARAM_VOLUME, 1f))); }
  private static float volume(HashMap<String, String> params) {
    String v = params == null ? null : params.get(Engine.KEY_PARAM_VOLUME);
    try { return v == null ? 1f : Math.max(0f, Math.min(1f, Float.parseFloat(v))); } catch (NumberFormatException e) { return 1f; }
  }

  // ------------------------------------------------------------ speaking
  public int speak(CharSequence text, int queueMode, Bundle params, String utteranceId) {
    if (mClient != null) return mClient.speak(text, queueMode, params, utteranceId, text == null ? null : uri(mSpeech.get(text.toString())));
    if (text == null) return ERROR;
    if (text.length() > getMaxSpeechInputLength()) {
      android.util.Log.w(TAG, "Text too long: " + text.length() + " chars");
      return ERROR;
    }
    Object audio = mSpeech.get(text.toString());
    Item it = audio != null ? new Item(this, AUDIO, text, 0, audio, utteranceId, volume(params))
        : new Item(this, SPEAK, text, 0, null, utteranceId, volume(params));
    return enqueue(it, queueMode);
  }
  @Deprecated public int speak(String text, int queueMode, HashMap<String, String> params) {
    if (mClient != null) return speak(text, queueMode, bundle(params), utteranceId(params));
    if (text == null) return ERROR;
    Object audio = mSpeech.get(text);
    String id = utteranceId(params);
    Item it = audio != null ? new Item(this, AUDIO, text, 0, audio, id, volume(params)) : new Item(this, SPEAK, text, 0, null, id, volume(params));
    return enqueue(it, queueMode);
  }
  public int playSilentUtterance(long durationInMs, int queueMode, String utteranceId) {
    if (mClient != null) return mClient.playSilentUtterance(durationInMs, queueMode, utteranceId);
    return enqueue(new Item(this, SILENCE, null, durationInMs, null, utteranceId, 1f), queueMode);
  }
  @Deprecated public int playSilence(long durationInMs, int queueMode, HashMap<String, String> params) {
    return playSilentUtterance(durationInMs, queueMode, utteranceId(params));
  }
  public int playEarcon(String earcon, int queueMode, Bundle params, String utteranceId) {
    if (mClient != null) return mClient.playEarcon(earcon == null ? null : uri(mEarcons.get(earcon)), queueMode, params, utteranceId);
    Object audio = earcon == null ? null : mEarcons.get(earcon);
    if (audio == null) return ERROR;
    return enqueue(new Item(this, AUDIO, earcon, 0, audio, utteranceId, volume(params)), queueMode);
  }
  @Deprecated public int playEarcon(String earcon, int queueMode, HashMap<String, String> params) {
    if (mClient != null) return playEarcon(earcon, queueMode, bundle(params), utteranceId(params));
    Object audio = earcon == null ? null : mEarcons.get(earcon);
    if (audio == null) return ERROR;
    return enqueue(new Item(this, AUDIO, earcon, 0, audio, utteranceId(params), volume(params)), queueMode);
  }
  public boolean isSpeaking() { return mClient != null ? mClient.isSpeaking() : sCurrent != null || !sQueue.isEmpty(); }
  public int stop() {
    if (mShutdown) return ERROR;
    if (mClient != null) return mClient.stop();
    stopAll(this);
    return SUCCESS;
  }
  public void shutdown() {
    if (mShutdown) return;
    if (mClient != null) mClient.disconnect();
    else stopAll(this);
    mClient = null;
    mCurrentEngine = null;
    mShutdown = true;
    mReady = false;
  }
  /** an earcon's or recorded speech's audio as the engine takes it (AOSP keeps them as URIs) */
  private Uri uri(Object audio) {
    if (audio instanceof Uri) return (Uri) audio;
    if (audio instanceof Integer) return Uri.parse("android.resource://" + mContext.getPackageName() + "/" + audio);
    if (audio instanceof String) return Uri.parse((String) audio);
    return null;
  }
  /** AOSP's convertParamsHashMaptoBundle: the known parameters, and the engine's own (its package name as prefix) */
  private Bundle bundle(HashMap<String, String> params) {
    if (params == null || params.isEmpty()) return null;
    Bundle b = new Bundle();
    copyInt(b, params, Engine.KEY_PARAM_STREAM);
    copyInt(b, params, Engine.KEY_PARAM_SESSION_ID);
    String id = params.get(Engine.KEY_PARAM_UTTERANCE_ID);
    if (id != null) b.putString(Engine.KEY_PARAM_UTTERANCE_ID, id);
    copyFloat(b, params, Engine.KEY_PARAM_VOLUME);
    copyFloat(b, params, Engine.KEY_PARAM_PAN);
    for (String k : new String[] {Engine.KEY_FEATURE_NETWORK_SYNTHESIS, Engine.KEY_FEATURE_EMBEDDED_SYNTHESIS}) {
      if (params.get(k) != null) b.putString(k, params.get(k));
    }
    copyInt(b, params, Engine.KEY_FEATURE_NETWORK_TIMEOUT_MS);
    copyInt(b, params, Engine.KEY_FEATURE_NETWORK_RETRIES_COUNT);
    if (mCurrentEngine != null && !mCurrentEngine.isEmpty()) {
      for (java.util.Map.Entry<String, String> e : params.entrySet()) {
        if (e.getKey() != null && e.getKey().startsWith(mCurrentEngine)) b.putString(e.getKey(), e.getValue());
      }
    }
    return b;
  }
  private static void copyInt(Bundle b, HashMap<String, String> params, String key) {
    String v = params.get(key);
    if (v == null || v.isEmpty()) return;
    try { b.putInt(key, Integer.parseInt(v)); } catch (NumberFormatException e) { /* left out */ }
  }
  private static void copyFloat(Bundle b, HashMap<String, String> params, String key) {
    String v = params.get(key);
    if (v == null || v.isEmpty()) return;
    try { b.putFloat(key, Float.parseFloat(v)); } catch (NumberFormatException e) { /* left out */ }
  }

  // ------------------------------------------------------------ earcons and recorded speech
  public int addEarcon(String earcon, String packagename, int resourceId) { mEarcons.put(earcon, resourceId); return SUCCESS; }
  @Deprecated public int addEarcon(String earcon, String filename) { mEarcons.put(earcon, filename); return SUCCESS; }
  public int addEarcon(String earcon, File file) { mEarcons.put(earcon, file.getPath()); return SUCCESS; }
  public int addEarcon(String earcon, Uri uri) { mEarcons.put(earcon, uri); return SUCCESS; }
  public int addSpeech(String text, String packagename, int resourceId) { mSpeech.put(text, resourceId); return SUCCESS; }
  public int addSpeech(CharSequence text, String packagename, int resourceId) { mSpeech.put(text.toString(), resourceId); return SUCCESS; }
  public int addSpeech(String text, String filename) { mSpeech.put(text, filename); return SUCCESS; }
  public int addSpeech(CharSequence text, File file) { mSpeech.put(text.toString(), file.getPath()); return SUCCESS; }
  public int addSpeech(CharSequence text, Uri uri) { mSpeech.put(text.toString(), uri); return SUCCESS; }

  /** an app's engine writes its audio as a WAV file; the browser gives no access to its synthesized audio */
  public int synthesizeToFile(CharSequence text, Bundle params, File file, String utteranceId) {
    if (mClient == null) return synthesisUnsupported(utteranceId);
    if (file.exists() && !file.canWrite()) {
      android.util.Log.e(TAG, "Can't write to " + file);
      return ERROR;
    }
    try (ParcelFileDescriptor fd = ParcelFileDescriptor.open(file,
        ParcelFileDescriptor.MODE_WRITE_ONLY | ParcelFileDescriptor.MODE_CREATE | ParcelFileDescriptor.MODE_TRUNCATE)) {
      return synthesizeToFile(text, params, fd, utteranceId);
    } catch (java.io.IOException e) {
      android.util.Log.e(TAG, "Opening file " + file + " failed", e);
      return ERROR;
    }
  }
  public int synthesizeToFile(CharSequence text, Bundle params, ParcelFileDescriptor fileDescriptor, String utteranceId) {
    if (mClient != null) return mClient.synthesizeToFile(text, params, fileDescriptor, utteranceId);
    return synthesisUnsupported(utteranceId);
  }
  @Deprecated public int synthesizeToFile(String text, HashMap<String, String> params, String filename) {
    if (mClient != null) return synthesizeToFile(text, bundle(params), new File(filename), params.get(Engine.KEY_PARAM_UTTERANCE_ID));
    return synthesisUnsupported(utteranceId(params));
  }
  private int synthesisUnsupported(String utteranceId) {
    android.util.Log.w(TAG, "synthesizeToFile: the browser's speech cannot be written to a file");
    return ERROR;
  }

  // ------------------------------------------------------------ settings
  public int setSpeechRate(float speechRate) {
    if (speechRate <= 0 || (int) (speechRate * 100) <= 0) return ERROR;
    mRate = Math.max(0.1f, Math.min(10f, speechRate));
    if (mClient != null) mClient.mParams.putInt(Engine.KEY_PARAM_RATE, (int) (speechRate * 100));
    return SUCCESS;
  }
  public int setPitch(float pitch) {
    if (pitch <= 0 || (int) (pitch * 100) <= 0) return ERROR;
    mPitch = Math.max(0f, Math.min(2f, pitch));
    if (mClient != null) mClient.mParams.putInt(Engine.KEY_PARAM_PITCH, (int) (pitch * 100));
    return SUCCESS;
  }
  public int setAudioAttributes(AudioAttributes audioAttributes) {
    if (audioAttributes == null) return ERROR;
    if (mClient != null) mClient.mParams.putParcelable(Engine.KEY_PARAM_AUDIO_ATTRIBUTES, audioAttributes);
    return SUCCESS;
  }
  public int setOnUtteranceProgressListener(UtteranceProgressListener listener) { mProgress = listener; return SUCCESS; }
  @Deprecated public int setOnUtteranceCompletedListener(OnUtteranceCompletedListener listener) { mCompleted = listener; return SUCCESS; }
  public static int getMaxSpeechInputLength() { return 4000; }

  /** the engine of the settings (tts_default_synth) when it is there, else the browser's */
  public String getDefaultEngine() {
    String e = mContext == null ? null : android.provider.Settings.Secure.getString(mContext.getContentResolver(),
        android.provider.Settings.Secure.TTS_DEFAULT_SYNTH);
    return e != null && isEngineInstalled(e) ? e : ENGINE;
  }
  @Deprecated public boolean areDefaultsEnforced() { return false; }
  /** the browser's engine (the platform's), then the app's engines (TextToSpeechService), by priority */
  public List<EngineInfo> getEngines() {
    ArrayList<EngineInfo> l = new ArrayList<>();
    EngineInfo e = new EngineInfo();
    e.name = ENGINE;
    e.label = "Browser speech";
    e.system = true;
    l.add(e);
    if (mContext != null) l.addAll(new TtsEngines(mContext).getEngines());
    return l;
  }
  private boolean isEngineInstalled(String name) {
    if (ENGINE.equals(name)) return true;
    return name != null && mContext != null && new TtsEngines(mContext).isEngineInstalled(name);
  }
  /** switches engines, as AOSP's does: the new engine's onInit follows */
  @Deprecated public int setEngineByPackageName(String enginePackageName) {
    if (mClient != null) mClient.disconnect();
    else stopAll(this);
    mClient = null;
    mReady = false;
    mRequestedEngine = enginePackageName;
    return initTts();
  }

  // ------------------------------------------------------------ languages and voices
  private static String tag(Locale l) {
    if (l == null) return "";
    String lang = l.getLanguage(), c = l.getCountry();
    if ("iw".equals(lang)) lang = "he";
    else if ("in".equals(lang)) lang = "id";
    else if ("ji".equals(lang)) lang = "yi";
    return c == null || c.isEmpty() ? lang : lang + "-" + c;
  }
  private static Locale parse(String tag) {
    String[] p = tag.replace('_', '-').split("-");
    String lang = p[0].toLowerCase(Locale.ROOT), country = "";
    for (int i = 1; i < p.length; i++) if (p[i].length() == 2 || (p[i].length() == 3 && Character.isDigit(p[i].charAt(0)))) { country = p[i].toUpperCase(Locale.ROOT); break; }
    return new Locale(lang, country);
  }
  private static boolean sameLanguage(String a, String b) {
    if (a.equals(b)) return true;
    String[][] alias = {{"he", "iw"}, {"id", "in"}, {"yi", "ji"}};
    for (String[] x : alias) if ((a.equals(x[0]) || a.equals(x[1])) && (b.equals(x[0]) || b.equals(x[1]))) return true;
    return false;
  }
  /** the browser's voices, read each time (the list can change) */
  private ArrayList<Voice> voices(boolean[] defaults) {
    ArrayList<Voice> out = new ArrayList<>();
    String all = Device.ttsVoices();
    if (all == null || all.isEmpty()) return out;
    String[] lines = all.split("\n");
    for (int i = 0; i < lines.length; i++) {
      String[] f = lines[i].split("\t");
      if (f.length < 4) continue;
      boolean local = "1".equals(f[2]);
      Set<String> features = new LinkedHashSet<>();
      features.add(local ? Engine.KEY_FEATURE_EMBEDDED_SYNTHESIS : Engine.KEY_FEATURE_NETWORK_SYNTHESIS);
      out.add(new Voice(f[0], parse(f[1]), Voice.QUALITY_NORMAL, local ? Voice.LATENCY_NORMAL : Voice.LATENCY_HIGH, !local, features));
      if (defaults != null && i < defaults.length) defaults[i] = "1".equals(f[3]);
    }
    return out;
  }
  public Set<Voice> getVoices() { return mClient != null ? mClient.getVoices() : new LinkedHashSet<>(voices(null)); }
  public Set<Locale> getAvailableLanguages() {
    if (mClient != null) return mClient.getAvailableLanguages();
    LinkedHashSet<Locale> s = new LinkedHashSet<>();
    for (Voice v : voices(null)) s.add(v.getLocale());
    return s;
  }
  public int isLanguageAvailable(Locale loc) {
    if (mClient != null) return mClient.isLanguageAvailable(loc);
    if (loc == null) return LANG_NOT_SUPPORTED;
    ArrayList<Voice> vs = voices(null);
    if (vs.isEmpty()) return mReady ? LANG_MISSING_DATA : LANG_NOT_SUPPORTED;
    int best = LANG_NOT_SUPPORTED;
    for (Voice v : vs) {
      Locale l = v.getLocale();
      if (!sameLanguage(l.getLanguage(), loc.getLanguage())) continue;
      int r = LANG_AVAILABLE;
      if (!loc.getCountry().isEmpty() && loc.getCountry().equalsIgnoreCase(l.getCountry())) r = loc.getVariant().isEmpty() ? LANG_COUNTRY_AVAILABLE : LANG_COUNTRY_VAR_AVAILABLE;
      best = Math.max(best, r);
    }
    return best;
  }
  public int setLanguage(Locale loc) {
    if (mShutdown) return LANG_NOT_SUPPORTED;
    if (mClient != null) return mClient.setLanguage(loc);
    int r = isLanguageAvailable(loc);
    if (r >= LANG_AVAILABLE) {
      mLanguage = loc;
      mVoice = null;
    }
    return r;
  }
  private Locale getLanguageOrDefault() { return mLanguage != null ? mLanguage : Locale.getDefault(); }
  @Deprecated public Locale getLanguage() { return mClient != null ? mClient.getLanguage() : getLanguageOrDefault(); }
  @Deprecated public Locale getDefaultLanguage() { return mClient != null ? mClient.getDefaultLanguage() : Locale.getDefault(); }
  @Deprecated public Set<String> getFeatures(Locale locale) {
    if (mClient != null) return mClient.getFeatures(locale);
    Set<String> s = new LinkedHashSet<>();
    for (Voice v : voices(null)) if (sameLanguage(v.getLocale().getLanguage(), locale.getLanguage())) s.addAll(v.getFeatures());
    return s;
  }
  public Voice getDefaultVoice() {
    if (mClient != null) return mClient.getDefaultVoice();
    String[] lines = Device.ttsVoices().split("\n");
    boolean[] defaults = new boolean[lines.length];
    ArrayList<Voice> vs = voices(defaults);
    Locale want = Locale.getDefault();
    Voice first = null;
    for (int i = 0; i < vs.size(); i++) {
      Voice v = vs.get(i);
      if (!sameLanguage(v.getLocale().getLanguage(), want.getLanguage())) continue;
      if (defaults[i]) return v;
      if (first == null) first = v;
    }
    return first != null ? first : vs.isEmpty() ? null : vs.get(0);
  }
  public Voice getVoice() {
    if (mClient != null) return mClient.getVoice();
    if (mVoice != null) return mVoice;
    Locale want = getLanguageOrDefault();
    Voice lang = null;
    for (Voice v : voices(null)) {
      if (!sameLanguage(v.getLocale().getLanguage(), want.getLanguage())) continue;
      if (v.getLocale().getCountry().equalsIgnoreCase(want.getCountry())) return v;
      if (lang == null) lang = v;
    }
    return lang;
  }
  public int setVoice(Voice voice) {
    if (mClient != null) return voice == null ? ERROR : mClient.setVoice(voice);
    if (voice == null) return ERROR;
    for (Voice v : voices(null)) {
      if (v.getName().equals(voice.getName())) {
        mVoice = v;
        mLanguage = v.getLocale();
        return SUCCESS;
      }
    }
    return ERROR;
  }
}
