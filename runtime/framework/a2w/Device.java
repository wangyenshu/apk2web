package a2w;

import org.teavm.jso.JSBody;

/** The page's device services (site/hw.js "device", "text to speech"): motion sensors, geolocation, vibration, speech. */
public final class Device {
  private Device() {}

  /** motion readings the page has: 1 devicemotion, 2 deviceorientation, 4 absolute orientation (compass) */
  public static final int MOTION = 1, ORIENTATION = 2, ABSOLUTE = 4;
  @JSBody(script = "return HW.sensors.caps();")
  public static native int sensorCaps();
  /** which readings Java wants (the page forwards only these) */
  @JSBody(params = "m", script = "HW.sensors.activate(m);")
  public static native void sensorsActivate(int mask);
  /** the screen's rotation in degrees (0, 90, 180, 270), as Display.getRotation counts it */
  @JSBody(script = "return HW.sensors.screenAngle();")
  public static native int screenAngle();

  /** granted, prompt, denied or unavailable (no geolocation, or not a secure page) */
  @JSBody(script = "return HW.geo.state();")
  public static native String geoState();
  @JSBody(params = {"id", "high", "maxAge"}, script = "HW.geo.watch(id, high, maxAge);")
  public static native void geoWatch(int id, boolean highAccuracy, double maxAgeMs);
  @JSBody(params = "id", script = "HW.geo.clear(id);")
  public static native void geoClear(int id);
  @JSBody(params = {"id", "high", "timeout", "maxAge"}, script = "HW.geo.once(id, high, timeout, maxAge);")
  public static native void geoOnce(int id, boolean highAccuracy, double timeoutMs, double maxAgeMs);

  /** an Android pattern (off, on, off, ... milliseconds, comma separated); empty cancels */
  @JSBody(params = "p", script = "return HW.vibrate(p);")
  public static native boolean vibrate(String pattern);
  @JSBody(script = "return HW.hasVibrator();")
  public static native boolean hasVibrator();

  /** the page's Notification API: default (not asked yet), granted, denied or unsupported */
  @JSBody(script = "return HW.notify.permission();")
  public static native String notificationPermission();
  @JSBody(script = "HW.notify.request();")
  public static native void notificationRequest();
  /** Main.onNotification(key, 0) on a click, 1 when closed */
  @JSBody(params = {"k", "title", "body", "icon", "silent", "sticky"}, script = "HW.notify.show(k, title, body, icon, silent, sticky);")
  public static native void notificationShow(String key, String title, String body, String icon, boolean silent, boolean sticky);
  @JSBody(params = "k", script = "HW.notify.close(k);")
  public static native void notificationClose(String key);

  /** the browser's speech synthesis (speechSynthesis) */
  @JSBody(script = "return HW.tts.available();")
  public static native boolean ttsAvailable();
  /** Main.onTts(id, 5, hasSpeech, 0) once the browser has listed its voices */
  @JSBody(params = "id", script = "HW.tts.ready(id);")
  public static native void ttsReady(int id);
  /** name, language tag, local (1/0), default (1/0): a line per voice */
  @JSBody(script = "return HW.tts.voices();")
  public static native String ttsVoices();
  @JSBody(params = {"id", "text", "lang", "voice", "rate", "pitch", "volume"}, script = "HW.tts.speak(id, text, lang, voice, rate, pitch, volume);")
  public static native void ttsSpeak(int id, String text, String lang, String voice, float rate, float pitch, float volume);
  @JSBody(script = "HW.tts.cancel();")
  public static native void ttsCancel();
}
