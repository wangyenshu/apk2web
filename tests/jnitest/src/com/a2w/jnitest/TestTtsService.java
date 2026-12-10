package com.a2w.jnitest;

import android.media.AudioFormat;
import android.speech.tts.SynthesisCallback;
import android.speech.tts.SynthesisRequest;
import android.speech.tts.TextToSpeech;
import android.speech.tts.TextToSpeechService;
import android.speech.tts.Voice;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** The test's speech engine: US English, one voice, a tone per character (16 kHz mono PCM); "long" text is slow. */
public class TestTtsService extends TextToSpeechService {
  static final String VOICE = "test-en-us";
  static final int RATE = 16000;
  /** what the engine was asked (the test reads them) */
  static final StringBuilder log = new StringBuilder();
  static volatile int stops, lastRate, lastPitch;
  static volatile String lastLanguage, lastVoice;

  private String[] mLanguage = {"eng", "USA", ""};

  @Override protected int onIsLanguageAvailable(String lang, String country, String variant) {
    if (!"eng".equals(lang)) return TextToSpeech.LANG_NOT_SUPPORTED;
    return "USA".equals(country) ? TextToSpeech.LANG_COUNTRY_AVAILABLE : TextToSpeech.LANG_AVAILABLE;
  }
  @Override protected String[] onGetLanguage() { return mLanguage; }
  @Override protected int onLoadLanguage(String lang, String country, String variant) {
    int r = onIsLanguageAvailable(lang, country, variant);
    if (r >= TextToSpeech.LANG_AVAILABLE) mLanguage = new String[] {"eng", "USA", ""};
    return r;
  }
  @Override protected void onStop() { stops++; }
  @Override protected Set<String> onGetFeaturesForLanguage(String lang, String country, String variant) {
    HashSet<String> s = new HashSet<>();
    if ("eng".equals(lang)) s.add(TextToSpeech.Engine.KEY_FEATURE_EMBEDDED_SYNTHESIS);
    return s;
  }
  @Override public List<Voice> onGetVoices() {
    ArrayList<Voice> l = new ArrayList<>();
    Set<String> f = new HashSet<>();
    f.add(TextToSpeech.Engine.KEY_FEATURE_EMBEDDED_SYNTHESIS);
    l.add(new Voice(VOICE, Locale.US, Voice.QUALITY_HIGH, Voice.LATENCY_LOW, false, f));
    return l;
  }
  @Override public String onGetDefaultVoiceNameFor(String lang, String country, String variant) {
    return "eng".equals(lang) ? VOICE : null;
  }
  @Override public int onIsValidVoiceName(String voiceName) { return VOICE.equals(voiceName) ? TextToSpeech.SUCCESS : TextToSpeech.ERROR; }
  @Override public int onLoadVoice(String voiceName) { return onIsValidVoiceName(voiceName); }

  @Override protected void onSynthesizeText(SynthesisRequest request, SynthesisCallback callback) {
    String text = request.getCharSequenceText().toString();
    lastRate = request.getSpeechRate();
    lastPitch = request.getPitch();
    lastLanguage = request.getLanguage();
    lastVoice = request.getVoiceName();
    synchronized (log) { log.append("synth:").append(text).append(' '); }
    if (onIsLanguageAvailable(request.getLanguage(), request.getCountry(), request.getVariant()) < TextToSpeech.LANG_AVAILABLE) {
      callback.error(TextToSpeech.ERROR_INVALID_REQUEST);
      return;
    }
    if (callback.start(RATE, AudioFormat.ENCODING_PCM_16BIT, 1) != TextToSpeech.SUCCESS) return;
    boolean slow = text.startsWith("long");
    int perChar = RATE / 50;   // 20 ms per character
    int max = callback.getMaxBufferSize();
    for (int i = 0; i < text.length(); i++) {
      callback.rangeStart(i * perChar, i, i + 1);
      byte[] b = new byte[perChar * 2];
      for (int k = 0; k < perChar; k++) {
        short v = (short) (Math.sin(2 * Math.PI * (300 + 20 * i) * k / RATE) * 8000);
        b[2 * k] = (byte) v;
        b[2 * k + 1] = (byte) (v >> 8);
      }
      for (int off = 0; off < b.length; off += max) {
        int r = callback.audioAvailable(b, off, Math.min(max, b.length - off));
        if (r != TextToSpeech.SUCCESS) {
          synchronized (log) { log.append("stopped:").append(text).append(' '); }
          return;
        }
      }
      if (slow) {
        try { Thread.sleep(40); } catch (InterruptedException e) { return; }
      }
    }
    callback.done();
  }
}
