package com.a2w.jnitest;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;
import java.io.File;
import java.io.FileInputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** An app's own speech engine (TestTtsService): binding, languages and voices, speaking with progress, files, stop. */
final class TtsEngineChecks {
  private TtsEngineChecks() {}

  static void run(MainActivity t) {
    final TextToSpeech[] holder = new TextToSpeech[1];
    final CountDownLatch init = new CountDownLatch(1);
    final int[] status = {-99};
    holder[0] = new TextToSpeech(t, s -> { status[0] = s; init.countDown(); }, t.getPackageName());
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean pass;
      try {
        pass = init.await(10, TimeUnit.SECONDS) && checks(t, holder[0], status[0], b);
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "tts engine", e);
        b.append(' ').append(e);
        pass = false;
      }
      final boolean ok = pass;
      t.runOnUiThread(() -> t.check("TextToSpeechService: an app's engine, languages, voices, speaking, file synthesis, stop", ok, b.toString()));
    }).start();
  }

  static final class Events extends UtteranceProgressListener {
    final List<String> ev = new ArrayList<>();
    int bytes;
    final CountDownLatch[] ends = new CountDownLatch[] {new CountDownLatch(1), new CountDownLatch(1), new CountDownLatch(1), new CountDownLatch(1)};
    void add(String s) { synchronized (ev) { ev.add(s); } }
    void end(String id) {
      int i = "u1".equals(id) ? 0 : "f1".equals(id) ? 1 : "s1".equals(id) ? 2 : "u2".equals(id) ? 3 : -1;
      if (i >= 0) ends[i].countDown();
    }
    @Override public void onStart(String id) { add("start:" + id); }
    @Override public void onDone(String id) { add("done:" + id); end(id); }
    @Override public void onError(String id) { add("error:" + id); end(id); }
    @Override public void onError(String id, int code) { add("error:" + id + ":" + code); end(id); }
    @Override public void onStop(String id, boolean interrupted) { add("stop:" + id + ":" + interrupted); end(id); }
    @Override public void onBeginSynthesis(String id, int rate, int format, int channels) { add("begin:" + id + ":" + rate + "/" + format + "/" + channels); }
    @Override public void onAudioAvailable(String id, byte[] audio) { synchronized (ev) { bytes += audio.length; } }
    @Override public void onRangeStart(String id, int start, int end, int frame) { if (start == 0) add("range:" + id + ":" + start + "-" + end); }
    String list() { synchronized (ev) { return ev.toString(); } }
    boolean has(String s) { synchronized (ev) { return ev.contains(s); } }
  }

  static boolean checks(MainActivity t, TextToSpeech tts, int status, StringBuilder b) throws Exception {
    String pkg = t.getPackageName();
    // ---- the engine: bound, listed
    boolean listed = false;
    for (TextToSpeech.EngineInfo e : tts.getEngines()) if (pkg.equals(e.name) && "Test speech".equals(e.label)) listed = true;
    boolean bound = status == TextToSpeech.SUCCESS && listed;
    b.append(bound ? " bound" : " bound?" + status + listed + tts.getEngines());

    // ---- languages and voices come from the engine
    Voice def = tts.getDefaultVoice();
    int us = tts.isLanguageAvailable(Locale.US), en = tts.isLanguageAvailable(Locale.UK), de = tts.isLanguageAvailable(Locale.GERMANY);
    int set = tts.setLanguage(Locale.US);
    Voice v = tts.getVoice();
    boolean langs = def != null && TestTtsService.VOICE.equals(def.getName()) && us == TextToSpeech.LANG_COUNTRY_AVAILABLE
        && en == TextToSpeech.LANG_AVAILABLE && de == TextToSpeech.LANG_NOT_SUPPORTED && set == TextToSpeech.LANG_COUNTRY_AVAILABLE
        && v != null && TestTtsService.VOICE.equals(v.getName()) && tts.getVoices().size() == 1
        && tts.getAvailableLanguages().contains(Locale.US) && tts.setVoice(v) == TextToSpeech.SUCCESS
        && tts.getFeatures(Locale.US) != null && tts.getFeatures(Locale.US).contains(TextToSpeech.Engine.KEY_FEATURE_EMBEDDED_SYNTHESIS);
    b.append(langs ? " languages" : " languages?" + def + us + en + de + set + v + tts.getVoices());

    // ---- speaking: the request's parameters, progress with the engine's audio
    Events ev = new Events();
    tts.setOnUtteranceProgressListener(ev);
    tts.setSpeechRate(2f);
    tts.setPitch(0.5f);
    final CountDownLatch idle = new CountDownLatch(1);
    BroadcastReceiver r = new BroadcastReceiver() {
      @Override public void onReceive(Context c, Intent i) { idle.countDown(); }
    };
    t.registerReceiver(r, new IntentFilter(TextToSpeech.ACTION_TTS_QUEUE_PROCESSING_COMPLETED));
    Bundle params = new Bundle();
    params.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 0.5f);
    // (longer than the engine's audio buffer: a short utterance's track is stopped at once, and its markers may not come)
    int sp = tts.speak("hello speech engine", TextToSpeech.QUEUE_ADD, params, "u1");
    boolean spoke = sp == TextToSpeech.SUCCESS && ev.ends[0].await(10, TimeUnit.SECONDS)
        && ev.has("start:u1") && ev.has("begin:u1:16000/2/1") && ev.has("range:u1:0-1") && ev.has("done:u1")
        && ev.bytes == 19 * 320 * 2 && TestTtsService.lastRate == 200 && TestTtsService.lastPitch == 50
        && "eng".equals(TestTtsService.lastLanguage) && TestTtsService.VOICE.equals(TestTtsService.lastVoice);
    b.append(spoke ? " speak" : " speak?" + sp + ev.list() + ev.bytes + "/" + TestTtsService.lastRate + "/" + TestTtsService.lastPitch
        + "/" + TestTtsService.lastLanguage + "/" + TestTtsService.lastVoice);
    boolean queueDone = idle.await(5, TimeUnit.SECONDS);
    t.unregisterReceiver(r);
    b.append(queueDone ? " idle" : " idle?");

    // ---- synthesis to a file: a WAV of the engine's audio
    File f = new File(t.getCacheDir(), "tts.wav");
    int fr = tts.synthesizeToFile("abc", null, f, "f1");
    boolean file = fr == TextToSpeech.SUCCESS && ev.ends[1].await(10, TimeUnit.SECONDS) && ev.has("done:f1");
    byte[] wav = new byte[0];
    if (file) {
      try (FileInputStream in = new FileInputStream(f)) {
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        for (int n; (n = in.read(buf)) > 0; ) o.write(buf, 0, n);
        wav = o.toByteArray();
      }
      file = wav.length == 44 + 3 * 320 * 2 && wav[0] == 'R' && wav[1] == 'I' && wav[2] == 'F' && wav[3] == 'F' && wav[8] == 'W'
          && (wav[24] & 0xff | (wav[25] & 0xff) << 8) == 16000;
    }
    b.append(file ? " file" : " file?" + fr + ev.list() + wav.length);

    // ---- silence, then stopping a long utterance
    int si = tts.playSilentUtterance(50, TextToSpeech.QUEUE_ADD, "s1");
    boolean silence = si == TextToSpeech.SUCCESS && ev.ends[2].await(5, TimeUnit.SECONDS) && ev.has("start:s1") && ev.has("done:s1");
    b.append(silence ? " silence" : " silence?" + ev.list());
    int stops = TestTtsService.stops;
    tts.speak("long utterance to stop", TextToSpeech.QUEUE_ADD, null, "u2");
    for (int i = 0; i < 100 && !ev.has("start:u2"); i++) Thread.sleep(20);
    boolean speaking = tts.isSpeaking();
    int st = tts.stop();
    boolean stopped = st == TextToSpeech.SUCCESS && speaking && ev.ends[3].await(5, TimeUnit.SECONDS) && ev.has("stop:u2:true")
        && TestTtsService.stops > stops;
    b.append(stopped ? " stop" : " stop?" + speaking + st + ev.list() + TestTtsService.stops);

    // ---- shutdown unbinds
    tts.shutdown();
    boolean down = tts.speak("x", TextToSpeech.QUEUE_ADD, null, "z") == TextToSpeech.ERROR;
    b.append(down ? " shutdown" : " shutdown?");
    return bound && langs && spoke && queueDone && file && silence && stopped && down;
  }
}
