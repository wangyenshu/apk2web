package android.media;

import android.content.ComponentName;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executor;

/**
 * Volumes, ringer mode, audio focus and devices of the page. Stream volumes are kept in the app's preferences, as a
 * device keeps them across restarts; the music stream's volume (through the platform's default volume curve) and its
 * mute state set the gain of everything the page plays. Audio focus is arbitrated among the app's own requests as
 * AudioService does: a new holder takes focus, the previous one is told of the loss, and gets focus back when a
 * transient holder abandons it. The only device is the browser's output, a built-in speaker.
 */
public class AudioManager {
  public static final String ACTION_AUDIO_BECOMING_NOISY = "android.media.AUDIO_BECOMING_NOISY";
  public static final String ACTION_HDMI_AUDIO_PLUG = "android.media.action.HDMI_AUDIO_PLUG";
  public static final String ACTION_HEADSET_PLUG = "android.intent.action.HEADSET_PLUG";
  public static final String ACTION_MICROPHONE_MUTE_CHANGED = "android.media.action.MICROPHONE_MUTE_CHANGED";
  public static final String ACTION_SCO_AUDIO_STATE_CHANGED = "android.media.SCO_AUDIO_STATE_CHANGED";
  public static final String ACTION_SCO_AUDIO_STATE_UPDATED = "android.media.ACTION_SCO_AUDIO_STATE_UPDATED";
  public static final String ACTION_SPEAKERPHONE_STATE_CHANGED = "android.media.action.SPEAKERPHONE_STATE_CHANGED";
  public static final int ADJUST_LOWER = -1;
  public static final int ADJUST_MUTE = -100;
  public static final int ADJUST_RAISE = 1;
  public static final int ADJUST_SAME = 0;
  public static final int ADJUST_TOGGLE_MUTE = 101;
  public static final int ADJUST_UNMUTE = 100;
  public static final int AUDIOFOCUS_GAIN = 1;
  public static final int AUDIOFOCUS_GAIN_TRANSIENT = 2;
  public static final int AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE = 4;
  public static final int AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK = 3;
  public static final int AUDIOFOCUS_LOSS = -1;
  public static final int AUDIOFOCUS_LOSS_TRANSIENT = -2;
  public static final int AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK = -3;
  public static final int AUDIOFOCUS_NONE = 0;
  public static final int AUDIOFOCUS_REQUEST_DELAYED = 2;
  public static final int AUDIOFOCUS_REQUEST_FAILED = 0;
  public static final int AUDIOFOCUS_REQUEST_GRANTED = 1;
  public static final int AUDIO_SESSION_ID_GENERATE = 0;
  public static final int DIRECT_PLAYBACK_BITSTREAM_SUPPORTED = 4;
  public static final int DIRECT_PLAYBACK_NOT_SUPPORTED = 0;
  public static final int DIRECT_PLAYBACK_OFFLOAD_GAPLESS_SUPPORTED = 3;
  public static final int DIRECT_PLAYBACK_OFFLOAD_SUPPORTED = 1;
  public static final int ENCODED_SURROUND_OUTPUT_ALWAYS = 2;
  public static final int ENCODED_SURROUND_OUTPUT_AUTO = 0;
  public static final int ENCODED_SURROUND_OUTPUT_MANUAL = 3;
  public static final int ENCODED_SURROUND_OUTPUT_NEVER = 1;
  public static final int ENCODED_SURROUND_OUTPUT_UNKNOWN = -1;
  public static final int ERROR = -1;
  public static final int ERROR_DEAD_OBJECT = -6;
  public static final String EXTRA_AUDIO_PLUG_STATE = "android.media.extra.AUDIO_PLUG_STATE";
  public static final String EXTRA_ENCODINGS = "android.media.extra.ENCODINGS";
  public static final String EXTRA_MAX_CHANNEL_COUNT = "android.media.extra.MAX_CHANNEL_COUNT";
  public static final String EXTRA_RINGER_MODE = "android.media.EXTRA_RINGER_MODE";
  public static final String EXTRA_SCO_AUDIO_PREVIOUS_STATE = "android.media.extra.SCO_AUDIO_PREVIOUS_STATE";
  public static final String EXTRA_SCO_AUDIO_STATE = "android.media.extra.SCO_AUDIO_STATE";
  public static final String EXTRA_VIBRATE_SETTING = "android.media.EXTRA_VIBRATE_SETTING";
  public static final String EXTRA_VIBRATE_TYPE = "android.media.EXTRA_VIBRATE_TYPE";
  public static final int FLAG_ALLOW_RINGER_MODES = 2;
  public static final int FLAG_PLAY_SOUND = 4;
  public static final int FLAG_REMOVE_SOUND_AND_VIBRATE = 8;
  public static final int FLAG_SHOW_UI = 1;
  public static final int FLAG_VIBRATE = 16;
  public static final int FX_BACK = 10;
  public static final int FX_FOCUS_NAVIGATION_DOWN = 2;
  public static final int FX_FOCUS_NAVIGATION_LEFT = 3;
  public static final int FX_FOCUS_NAVIGATION_RIGHT = 4;
  public static final int FX_FOCUS_NAVIGATION_UP = 1;
  public static final int FX_KEYPRESS_DELETE = 7;
  public static final int FX_KEYPRESS_INVALID = 9;
  public static final int FX_KEYPRESS_RETURN = 8;
  public static final int FX_KEYPRESS_SPACEBAR = 6;
  public static final int FX_KEYPRESS_STANDARD = 5;
  public static final int FX_KEY_CLICK = 0;
  public static final int GET_DEVICES_ALL = 3;
  public static final int GET_DEVICES_INPUTS = 1;
  public static final int GET_DEVICES_OUTPUTS = 2;
  public static final int MODE_CALL_REDIRECT = 5;
  public static final int MODE_CALL_SCREENING = 4;
  public static final int MODE_COMMUNICATION_REDIRECT = 6;
  public static final int MODE_CURRENT = -1;
  public static final int MODE_INVALID = -2;
  public static final int MODE_IN_CALL = 2;
  public static final int MODE_IN_COMMUNICATION = 3;
  public static final int MODE_NORMAL = 0;
  public static final int MODE_RINGTONE = 1;
  public static final int NUM_STREAMS = 5;
  public static final int PLAYBACK_OFFLOAD_GAPLESS_SUPPORTED = 2;
  public static final int PLAYBACK_OFFLOAD_NOT_SUPPORTED = 0;
  public static final int PLAYBACK_OFFLOAD_SUPPORTED = 1;
  public static final String PROPERTY_OUTPUT_FRAMES_PER_BUFFER = "android.media.property.OUTPUT_FRAMES_PER_BUFFER";
  public static final String PROPERTY_OUTPUT_SAMPLE_RATE = "android.media.property.OUTPUT_SAMPLE_RATE";
  public static final String PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED = "android.media.property.SUPPORT_AUDIO_SOURCE_UNPROCESSED";
  public static final String PROPERTY_SUPPORT_MIC_NEAR_ULTRASOUND = "android.media.property.SUPPORT_MIC_NEAR_ULTRASOUND";
  public static final String PROPERTY_SUPPORT_SPEAKER_NEAR_ULTRASOUND = "android.media.property.SUPPORT_SPEAKER_NEAR_ULTRASOUND";
  public static final String RINGER_MODE_CHANGED_ACTION = "android.media.RINGER_MODE_CHANGED";
  public static final int RINGER_MODE_NORMAL = 2;
  public static final int RINGER_MODE_SILENT = 0;
  public static final int RINGER_MODE_VIBRATE = 1;
  public static final int ROUTE_ALL = -1;
  public static final int ROUTE_BLUETOOTH = 4;
  public static final int ROUTE_BLUETOOTH_A2DP = 16;
  public static final int ROUTE_BLUETOOTH_SCO = 4;
  public static final int ROUTE_EARPIECE = 1;
  public static final int ROUTE_HEADSET = 8;
  public static final int ROUTE_SPEAKER = 2;
  public static final int SCO_AUDIO_STATE_CONNECTED = 1;
  public static final int SCO_AUDIO_STATE_CONNECTING = 2;
  public static final int SCO_AUDIO_STATE_DISCONNECTED = 0;
  public static final int SCO_AUDIO_STATE_ERROR = -1;
  public static final int STREAM_ACCESSIBILITY = 10;
  public static final int STREAM_ALARM = 4;
  public static final int STREAM_DTMF = 8;
  public static final int STREAM_MUSIC = 3;
  public static final int STREAM_NOTIFICATION = 5;
  public static final int STREAM_RING = 2;
  public static final int STREAM_SYSTEM = 1;
  public static final int STREAM_VOICE_CALL = 0;
  public static final int USE_DEFAULT_STREAM_TYPE = -2147483648;
  public static final String VIBRATE_SETTING_CHANGED_ACTION = "android.media.VIBRATE_SETTING_CHANGED";
  public static final int VIBRATE_SETTING_OFF = 0;
  public static final int VIBRATE_SETTING_ON = 1;
  public static final int VIBRATE_SETTING_ONLY_SILENT = 2;
  public static final int VIBRATE_TYPE_NOTIFICATION = 1;
  public static final int VIBRATE_TYPE_RINGER = 0;
  static final int STREAM_COUNT = 11;
  static final int[] MAX_VOLUME = {5, 7, 7, 15, 7, 7, 15, 7, 15, 15, 15};
  static final int[] MIN_VOLUME = {1, 0, 0, 0, 1, 0, 0, 0, 0, 0, 1};

  // ---------------------------------------------------------------- state shared by every instance
  private static int[] sVolume;
  private static final boolean[] sMuted = new boolean[STREAM_COUNT];
  private static int sRingerMode = RINGER_MODE_NORMAL, sMode = MODE_NORMAL, sCapturePolicy = AudioAttributes.ALLOW_CAPTURE_BY_ALL;
  private static boolean sSpeakerphone, sMicMute, sScoOn;
  private static final int[] sVibrateSetting = {VIBRATE_SETTING_ONLY_SILENT, VIBRATE_SETTING_ONLY_SILENT};
  private static int sNextSession = 1;
  private static final HashMap<String, String> sParameters = new HashMap<>();
  private static AudioDeviceInfo sCommunicationDevice;

  public AudioManager() { load(); }

  private static android.content.SharedPreferences prefs() {
    android.app.Application app = a2w.ActivityThread.application();
    return app == null ? null : app.getSharedPreferences("a2w.audio", 0);
  }
  private static void load() {
    if (sVolume != null) return;
    sVolume = MAX_VOLUME.clone();
    android.content.SharedPreferences p = prefs();
    if (p != null) {
      for (int s = 0; s < STREAM_COUNT; s++) sVolume[s] = Math.max(MIN_VOLUME[s], Math.min(MAX_VOLUME[s], p.getInt("volume_" + s, MAX_VOLUME[s])));
      sRingerMode = p.getInt("ringer_mode", RINGER_MODE_NORMAL);
    }
    applyGain();
  }
  private static void save(String key, int v) {
    android.content.SharedPreferences p = prefs();
    if (p != null) p.edit().putInt(key, v).apply();
  }
  private static int stream(int streamType) {
    if (streamType < 0 || streamType >= STREAM_COUNT) throw new IllegalArgumentException("Bad stream type " + streamType);
    return streamType;
  }
  /** AOSP's default media volume curve (index percentage to dB), and the page gain it gives */
  private static final float[][] MEDIA_CURVE = {{1, -58.0f}, {20, -40.0f}, {60, -17.0f}, {100, 0.0f}};
  static float volIndexToDb(int index, int max) {
    if (index <= 0) return Float.NEGATIVE_INFINITY;
    float pct = 100f * index / max;
    if (pct <= MEDIA_CURVE[0][0]) return MEDIA_CURVE[0][1];
    for (int i = 1; i < MEDIA_CURVE.length; i++) {
      if (pct <= MEDIA_CURVE[i][0]) {
        float t = (pct - MEDIA_CURVE[i - 1][0]) / (MEDIA_CURVE[i][0] - MEDIA_CURVE[i - 1][0]);
        return MEDIA_CURVE[i - 1][1] + t * (MEDIA_CURVE[i][1] - MEDIA_CURVE[i - 1][1]);
      }
    }
    return 0f;
  }
  private static void applyGain() {
    int v = sMuted[STREAM_MUSIC] ? 0 : sVolume[STREAM_MUSIC];
    float db = volIndexToDb(v, MAX_VOLUME[STREAM_MUSIC]);
    a2w.Audio.setMaster(db == Float.NEGATIVE_INFINITY ? 0f : (float) Math.pow(10, db / 20));
  }

  // ---------------------------------------------------------------- volume
  public int getStreamVolume(int streamType) { return sMuted[stream(streamType)] ? 0 : sVolume[streamType]; }
  public int getStreamMaxVolume(int streamType) { return MAX_VOLUME[stream(streamType)]; }
  public int getStreamMinVolume(int streamType) { return MIN_VOLUME[stream(streamType)]; }
  public float getStreamVolumeDb(int streamType, int index, int deviceType) {
    int s = stream(streamType);
    if (index < MIN_VOLUME[s] || index > MAX_VOLUME[s]) throw new IllegalArgumentException("Invalid stream volume index " + index);
    return volIndexToDb(index, MAX_VOLUME[s]);
  }
  public boolean isVolumeFixed() { return false; }
  public void setStreamVolume(int streamType, int index, int flags) {
    int s = stream(streamType);
    int v = Math.max(MIN_VOLUME[s], Math.min(MAX_VOLUME[s], index));
    if (s == STREAM_RING || s == STREAM_NOTIFICATION) {
      if (v == 0 && sRingerMode == RINGER_MODE_NORMAL) setRingerModeInternal(RINGER_MODE_VIBRATE);
      else if (v > 0 && sRingerMode != RINGER_MODE_NORMAL) setRingerModeInternal(RINGER_MODE_NORMAL);
    }
    sMuted[s] = false;
    if (sVolume[s] == v) { if (s == STREAM_MUSIC) applyGain(); return; }
    int prev = sVolume[s];
    sVolume[s] = v;
    save("volume_" + s, v);
    volumeChanged(s, prev, v);
    if (s == STREAM_MUSIC) applyGain();
    if ((flags & FLAG_PLAY_SOUND) != 0 && s != STREAM_MUSIC) playSoundEffect(FX_KEY_CLICK);
  }
  /** @hide the stream volume changed (AudioService's broadcast, which MediaRouter hears) */
  public static final String VOLUME_CHANGED_ACTION = "android.media.VOLUME_CHANGED_ACTION";
  /** @hide */ public static final String EXTRA_VOLUME_STREAM_TYPE = "android.media.EXTRA_VOLUME_STREAM_TYPE";
  /** @hide */ public static final String EXTRA_VOLUME_STREAM_VALUE = "android.media.EXTRA_VOLUME_STREAM_VALUE";
  /** @hide */ public static final String EXTRA_PREV_VOLUME_STREAM_VALUE = "android.media.EXTRA_PREV_VOLUME_STREAM_VALUE";
  private static void volumeChanged(int stream, int prev, int value) {
    android.content.Context c = a2w.ActivityThread.baseContext();
    if (c == null) return;
    android.content.Intent i = new android.content.Intent(VOLUME_CHANGED_ACTION)
        .putExtra(EXTRA_VOLUME_STREAM_TYPE, stream).putExtra(EXTRA_VOLUME_STREAM_VALUE, value).putExtra(EXTRA_PREV_VOLUME_STREAM_VALUE, prev);
    i.addFlags(android.content.Intent.FLAG_RECEIVER_REGISTERED_ONLY);
    c.sendBroadcast(i);
  }
  public void adjustStreamVolume(int streamType, int direction, int flags) {
    int s = stream(streamType);
    switch (direction) {
      case ADJUST_RAISE: setStreamVolume(s, sVolume[s] + 1, flags); break;
      case ADJUST_LOWER: setStreamVolume(s, sVolume[s] - 1, flags); break;
      case ADJUST_SAME: break;
      case ADJUST_MUTE: sMuted[s] = true; if (s == STREAM_MUSIC) applyGain(); break;
      case ADJUST_UNMUTE: sMuted[s] = false; if (s == STREAM_MUSIC) applyGain(); break;
      case ADJUST_TOGGLE_MUTE: sMuted[s] = !sMuted[s]; if (s == STREAM_MUSIC) applyGain(); break;
      default: throw new IllegalArgumentException("Bad direction " + direction);
    }
  }
  public void adjustVolume(int direction, int flags) { adjustStreamVolume(STREAM_MUSIC, direction, flags); }
  public void adjustSuggestedStreamVolume(int direction, int suggestedStreamType, int flags) {
    adjustStreamVolume(suggestedStreamType == USE_DEFAULT_STREAM_TYPE ? STREAM_MUSIC : suggestedStreamType, direction, flags);
  }
  @Deprecated public void setStreamMute(int streamType, boolean state) { adjustStreamVolume(streamType, state ? ADJUST_MUTE : ADJUST_UNMUTE, 0); }
  public boolean isStreamMute(int streamType) { return sMuted[stream(streamType)]; }
  /** (deprecated) mutes every other stream while on */
  @Deprecated public void setStreamSolo(int streamType, boolean state) {
    int s = stream(streamType);
    for (int i = 0; i < STREAM_COUNT; i++) if (i != s) sMuted[i] = state;
    applyGain();
  }
  /** volume groups: one per stream here */
  public int getVolumeGroupIdForAttributes(AudioAttributes attributes) {
    if (attributes == null) throw new NullPointerException("attributes");
    return attributes.getVolumeControlStream();
  }
  public void adjustVolumeGroupVolume(int groupId, int direction, int flags) { adjustStreamVolume(groupId, direction, flags); }
  public boolean isVolumeGroupMuted(int groupId) { return isStreamMute(groupId); }

  // ---------------------------------------------------------------- ringer, vibration, mode
  public int getRingerMode() { return sRingerMode; }
  public static boolean isValidRingerMode(int ringerMode) { return ringerMode >= RINGER_MODE_SILENT && ringerMode <= RINGER_MODE_NORMAL; }
  public void setRingerMode(int ringerMode) {
    if (!isValidRingerMode(ringerMode)) return;
    if (ringerMode == RINGER_MODE_SILENT && a2w.Res.targetSdk() >= 24) throw new SecurityException("Not allowed to change Do Not Disturb state");
    setRingerModeInternal(ringerMode);
  }
  private static void setRingerModeInternal(int ringerMode) {
    if (sRingerMode == ringerMode) return;
    sRingerMode = ringerMode;
    save("ringer_mode", ringerMode);
    android.app.Application app = a2w.ActivityThread.application();
    if (app != null) app.sendBroadcast(new Intent(RINGER_MODE_CHANGED_ACTION).putExtra(EXTRA_RINGER_MODE, ringerMode));
  }
  public boolean isRampingRingerEnabled() { return false; }
  @Deprecated public boolean shouldVibrate(int vibrateType) {
    switch (getVibrateSetting(vibrateType)) {
      case VIBRATE_SETTING_ON: return sRingerMode != RINGER_MODE_SILENT;
      case VIBRATE_SETTING_ONLY_SILENT: return sRingerMode == RINGER_MODE_VIBRATE;
      default: return false;
    }
  }
  @Deprecated public int getVibrateSetting(int vibrateType) {
    return vibrateType == VIBRATE_TYPE_RINGER || vibrateType == VIBRATE_TYPE_NOTIFICATION ? sVibrateSetting[vibrateType] : VIBRATE_SETTING_OFF;
  }
  @Deprecated public void setVibrateSetting(int vibrateType, int vibrateSetting) {
    if (vibrateType == VIBRATE_TYPE_RINGER || vibrateType == VIBRATE_TYPE_NOTIFICATION) sVibrateSetting[vibrateType] = vibrateSetting;
  }
  public int getMode() { return sMode; }
  private static final ArrayList<Object[]> sModeListeners = new ArrayList<>();
  public void setMode(int mode) {
    if (mode < MODE_CURRENT || mode > MODE_COMMUNICATION_REDIRECT) throw new IllegalArgumentException("Invalid audio mode " + mode);
    if (mode == MODE_CURRENT || mode == sMode) return;
    sMode = mode;
    for (Object[] l : new ArrayList<>(sModeListeners)) ((Executor) l[0]).execute(() -> ((OnModeChangedListener) l[1]).onModeChanged(mode));
  }
  public void addOnModeChangedListener(Executor executor, OnModeChangedListener listener) {
    if (executor == null || listener == null) throw new NullPointerException();
    for (Object[] l : sModeListeners) if (l[1] == listener) throw new IllegalArgumentException("attempt to call addOnModeChangedListener() on a previously registered listener");
    sModeListeners.add(new Object[] {executor, listener});
  }
  public void removeOnModeChangedListener(OnModeChangedListener listener) {
    for (Object[] l : sModeListeners) if (l[1] == listener) { sModeListeners.remove(l); return; }
    throw new IllegalArgumentException("attempt to call removeOnModeChangedListener() on an unregistered listener");
  }
  public interface OnModeChangedListener { void onModeChanged(int mode); }
  public boolean isCallScreeningModeSupported() { return false; }
  @Deprecated public void setRouting(int mode, int routes, int mask) {}
  @Deprecated public int getRouting(int mode) { return -1; }

  // ---------------------------------------------------------------- routes of the page: its speaker
  public void setSpeakerphoneOn(boolean on) { sSpeakerphone = on; }
  public boolean isSpeakerphoneOn() { return sSpeakerphone; }
  public boolean isBluetoothScoAvailableOffCall() { return false; }
  public void startBluetoothSco() {
    android.app.Application app = a2w.ActivityThread.application();
    if (app != null) app.sendBroadcast(new Intent(ACTION_SCO_AUDIO_STATE_UPDATED).putExtra(EXTRA_SCO_AUDIO_STATE, SCO_AUDIO_STATE_ERROR));
  }
  public void stopBluetoothSco() {}
  public void setBluetoothScoOn(boolean on) { sScoOn = on; }
  public boolean isBluetoothScoOn() { return sScoOn; }
  @Deprecated public void setBluetoothA2dpOn(boolean on) {}
  @Deprecated public boolean isBluetoothA2dpOn() { return false; }
  @Deprecated public void setWiredHeadsetOn(boolean on) {}
  @Deprecated public boolean isWiredHeadsetOn() { return false; }
  public void setMicrophoneMute(boolean on) { sMicMute = on; }
  public boolean isMicrophoneMute() { return sMicMute; }
  /** (runtime) the app's capture policy */
  public static int a2w$capturePolicy() { return sCapturePolicy; }
  public void setAllowedCapturePolicy(int capturePolicy) {
    if (capturePolicy < AudioAttributes.ALLOW_CAPTURE_BY_ALL || capturePolicy > AudioAttributes.ALLOW_CAPTURE_BY_NONE) {
      throw new IllegalArgumentException("Invalid capture policy " + capturePolicy);
    }
    sCapturePolicy = capturePolicy;
  }
  public int getAllowedCapturePolicy() { return sCapturePolicy; }

  // ---------------------------------------------------------------- devices
  public AudioDeviceInfo[] getDevices(int flags) {
    if ((flags & ~GET_DEVICES_ALL) != 0) throw new IllegalArgumentException("Invalid flags " + flags);
    java.util.ArrayList<AudioDeviceInfo> l = new java.util.ArrayList<>();
    if ((flags & GET_DEVICES_INPUTS) != 0 && a2w.Audio.micAvailable()) l.add(AudioDeviceInfo.microphone());
    if ((flags & GET_DEVICES_OUTPUTS) != 0) l.add(AudioDeviceInfo.speaker());
    return l.toArray(new AudioDeviceInfo[0]);
  }
  public List<AudioDeviceInfo> getAudioDevicesForAttributes(AudioAttributes attributes) {
    List<AudioDeviceInfo> l = new ArrayList<>();
    l.add(AudioDeviceInfo.speaker());
    return l;
  }
  public Set<Integer> getSupportedDeviceTypes(int direction) {
    Set<Integer> s = new HashSet<>();
    if (direction == GET_DEVICES_OUTPUTS) s.add(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER);
    if (direction == GET_DEVICES_INPUTS && a2w.Audio.micAvailable()) s.add(AudioDeviceInfo.TYPE_BUILTIN_MIC);
    else if (direction != GET_DEVICES_INPUTS) throw new IllegalArgumentException("Invalid direction " + direction);
    return s;
  }
  private static final ArrayList<Object[]> sDeviceCallbacks = new ArrayList<>();
  /** the callback hears of the devices present now (the page's devices never change) */
  public void registerAudioDeviceCallback(AudioDeviceCallback callback, Handler handler) {
    if (callback == null) return;
    for (Object[] c : sDeviceCallbacks) if (c[0] == callback) return;
    sDeviceCallbacks.add(new Object[] {callback});
    Handler h = handler != null ? handler : new Handler(Looper.getMainLooper());
    h.post(() -> callback.onAudioDevicesAdded(getDevices(GET_DEVICES_ALL)));
  }
  public void unregisterAudioDeviceCallback(AudioDeviceCallback callback) { sDeviceCallbacks.removeIf(c -> c[0] == callback); }
  public List<MicrophoneInfo> getMicrophones() throws java.io.IOException { return new ArrayList<>(); }
  public boolean setCommunicationDevice(AudioDeviceInfo device) {
    if (device == null) throw new NullPointerException("device");
    if (device.getType() != AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) return false;
    sCommunicationDevice = device;
    sSpeakerphone = true;
    return true;
  }
  public void clearCommunicationDevice() { sCommunicationDevice = null; sSpeakerphone = false; }
  public AudioDeviceInfo getCommunicationDevice() { return sCommunicationDevice != null ? sCommunicationDevice : AudioDeviceInfo.speaker(); }
  public List<AudioDeviceInfo> getAvailableCommunicationDevices() { return getAudioDevicesForAttributes(null); }
  public void addOnCommunicationDeviceChangedListener(Executor executor, OnCommunicationDeviceChangedListener listener) {
    if (executor == null || listener == null) throw new NullPointerException();
  }
  public void removeOnCommunicationDeviceChangedListener(OnCommunicationDeviceChangedListener listener) {}
  public interface OnCommunicationDeviceChangedListener { void onCommunicationDeviceChanged(AudioDeviceInfo device); }
  public List<AudioProfile> getDirectProfilesForAttributes(AudioAttributes attributes) { return new ArrayList<>(); }
  public static int getDirectPlaybackSupport(AudioFormat format, AudioAttributes attributes) { return DIRECT_PLAYBACK_NOT_SUPPORTED; }
  @Deprecated public static boolean isOffloadedPlaybackSupported(AudioFormat format, AudioAttributes attributes) { return false; }
  public static int getPlaybackOffloadSupport(AudioFormat format, AudioAttributes attributes) { return PLAYBACK_OFFLOAD_NOT_SUPPORTED; }
  public Spatializer getSpatializer() { return new Spatializer(); }
  public List<AudioMixerAttributes> getSupportedMixerAttributes(AudioDeviceInfo device) { return new ArrayList<>(); }
  public boolean setPreferredMixerAttributes(AudioAttributes attributes, AudioDeviceInfo device, AudioMixerAttributes mixerAttributes) { return false; }
  public AudioMixerAttributes getPreferredMixerAttributes(AudioAttributes attributes, AudioDeviceInfo device) { return null; }
  public boolean clearPreferredMixerAttributes(AudioAttributes attributes, AudioDeviceInfo device) { return false; }
  public void addOnPreferredMixerAttributesChangedListener(Executor executor, OnPreferredMixerAttributesChangedListener listener) {
    if (executor == null || listener == null) throw new NullPointerException();
  }
  public void removeOnPreferredMixerAttributesChangedListener(OnPreferredMixerAttributesChangedListener listener) {}
  public interface OnPreferredMixerAttributesChangedListener {
    void onPreferredMixerAttributesChanged(AudioAttributes attributes, AudioDeviceInfo device, AudioMixerAttributes mixerAttributes);
  }
  public boolean setEncodedSurroundMode(int mode) { return false; }
  public int getEncodedSurroundMode() { return ENCODED_SURROUND_OUTPUT_AUTO; }
  public boolean setSurroundFormatEnabled(int audioFormat, boolean enabled) { return false; }
  public boolean isSurroundFormatEnabled(int audioFormat) { return false; }
  public static boolean isHapticPlaybackSupported() { return false; }
  public int getAudioHwSyncForSession(int sessionId) { return 0; }   // AUDIO_HW_SYNC_INVALID: no hardware A/V sync
  public int generateAudioSessionId() { return newSessionId(); }
  /** (hidden) a new audio session id */
  static synchronized int newSessionId() { return ++sNextSession; }

  // ---------------------------------------------------------------- properties and parameters
  public String getProperty(String key) {
    if (PROPERTY_OUTPUT_SAMPLE_RATE.equals(key)) return Integer.toString(a2w.Audio.sampleRate());
    if (PROPERTY_OUTPUT_FRAMES_PER_BUFFER.equals(key)) return Integer.toString(a2w.Audio.framesPerBuffer());
    if (PROPERTY_SUPPORT_MIC_NEAR_ULTRASOUND.equals(key) || PROPERTY_SUPPORT_SPEAKER_NEAR_ULTRASOUND.equals(key)
        || PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED.equals(key)) {
      return "false";
    }
    return null;
  }
  /** key=value pairs (separated by ';') kept for getParameters, as an audio HAL keeps those it knows */
  public void setParameters(String keyValuePairs) {
    if (keyValuePairs == null) return;
    for (String kv : keyValuePairs.split(";")) {
      int eq = kv.indexOf('=');
      if (eq > 0) sParameters.put(kv.substring(0, eq).trim(), kv.substring(eq + 1).trim());
    }
  }
  public String getParameters(String keys) {
    if (keys == null) return "";
    StringBuilder b = new StringBuilder();
    for (String k : keys.split(";")) {
      String v = sParameters.get(k.trim());
      if (v != null) b.append(b.length() == 0 ? "" : ";").append(k.trim()).append('=').append(v);
    }
    return b.toString();
  }

  // ---------------------------------------------------------------- sound effects: synthesized on the page
  public void playSoundEffect(int effectType) { playSoundEffect(effectType, -1f); }
  public void playSoundEffect(int effectType, float volume) {
    if (effectType < 0 || effectType > FX_BACK) return;
    if (sRingerMode != RINGER_MODE_NORMAL) return;
    a2w.Audio.effect(effectType, volume);
  }
  public void loadSoundEffects() {}
  public void unloadSoundEffects() {}

  // ---------------------------------------------------------------- audio focus: a stack of the app's requests
  public interface OnAudioFocusChangeListener { void onAudioFocusChange(int focusChange); }
  private static final class Holder {
    final Object key;
    final AudioFocusRequest request;
    Holder(Object key, AudioFocusRequest request) { this.key = key; this.request = request; }
    void tell(int change) {
      OnAudioFocusChangeListener l = request.getOnAudioFocusChangeListener();
      if (l == null) return;
      Handler h = request.mListenerHandler != null ? request.mListenerHandler : new Handler(Looper.getMainLooper());
      h.post(() -> l.onAudioFocusChange(change));
    }
  }
  private static final ArrayList<Holder> sFocusStack = new ArrayList<>();
  /** the loss a holder hears when another request takes focus with this gain */
  private static int lossFor(int gain) {
    switch (gain) {
      case AUDIOFOCUS_GAIN: return AUDIOFOCUS_LOSS;
      case AUDIOFOCUS_GAIN_TRANSIENT: case AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE: return AUDIOFOCUS_LOSS_TRANSIENT;
      default: return AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK;
    }
  }
  private static int request(Object key, AudioFocusRequest req) {
    Holder top = sFocusStack.isEmpty() ? null : sFocusStack.get(sFocusStack.size() - 1);
    for (int i = sFocusStack.size() - 1; i >= 0; i--) if (sFocusStack.get(i).key == key) sFocusStack.remove(i);
    if (top != null && top.key != key) {
      int loss = lossFor(req.getFocusGain());
      top.tell(loss);
      if (loss == AUDIOFOCUS_LOSS) sFocusStack.remove(top);   // a permanent loss: it will not get focus back
    }
    sFocusStack.add(new Holder(key, req));
    return AUDIOFOCUS_REQUEST_GRANTED;
  }
  private static int abandon(Object key) {
    boolean wasTop = !sFocusStack.isEmpty() && sFocusStack.get(sFocusStack.size() - 1).key == key;
    for (int i = sFocusStack.size() - 1; i >= 0; i--) if (sFocusStack.get(i).key == key) sFocusStack.remove(i);
    if (wasTop && !sFocusStack.isEmpty()) sFocusStack.get(sFocusStack.size() - 1).tell(AUDIOFOCUS_GAIN);
    return AUDIOFOCUS_REQUEST_GRANTED;
  }
  @Deprecated public int requestAudioFocus(OnAudioFocusChangeListener l, int streamType, int durationHint) {
    if (!AudioFocusRequest.isValidFocusGain(durationHint)) throw new IllegalArgumentException("Invalid duration hint");
    AudioFocusRequest.Builder b = new AudioFocusRequest.Builder(durationHint)
        .setAudioAttributes(new AudioAttributes.Builder().setLegacyStreamType(streamType).build());
    if (l != null) b.setOnAudioFocusChangeListener(l);
    return request(l == null ? (Object) this : l, b.build());
  }
  public int requestAudioFocus(AudioFocusRequest focusRequest) {
    if (focusRequest == null) throw new NullPointerException("Illegal null AudioFocusRequest");
    Object key = focusRequest.getOnAudioFocusChangeListener() != null ? focusRequest.getOnAudioFocusChangeListener() : focusRequest;
    return request(key, focusRequest);
  }
  @Deprecated public int abandonAudioFocus(OnAudioFocusChangeListener l) { return abandon(l == null ? (Object) this : l); }
  public int abandonAudioFocusRequest(AudioFocusRequest focusRequest) {
    if (focusRequest == null) throw new IllegalArgumentException("Illegal null AudioFocusRequest");
    return abandon(focusRequest.getOnAudioFocusChangeListener() != null ? focusRequest.getOnAudioFocusChangeListener() : focusRequest);
  }

  // ---------------------------------------------------------------- media buttons and playback state
  private static ComponentName sMediaButtonComponent;
  private static android.app.PendingIntent sMediaButtonIntent;
  @Deprecated public void registerMediaButtonEventReceiver(ComponentName eventReceiver) { sMediaButtonComponent = eventReceiver; }
  @Deprecated public void registerMediaButtonEventReceiver(android.app.PendingIntent eventReceiver) { sMediaButtonIntent = eventReceiver; }
  @Deprecated public void unregisterMediaButtonEventReceiver(ComponentName eventReceiver) {
    if (eventReceiver != null && eventReceiver.equals(sMediaButtonComponent)) sMediaButtonComponent = null;
  }
  @Deprecated public void unregisterMediaButtonEventReceiver(android.app.PendingIntent eventReceiver) {
    if (eventReceiver != null && eventReceiver.equals(sMediaButtonIntent)) sMediaButtonIntent = null;
  }
  /** a media key: to the registered media button receiver, as ACTION_MEDIA_BUTTON */
  public void dispatchMediaKeyEvent(android.view.KeyEvent keyEvent) {
    if (keyEvent == null) throw new NullPointerException("keyEvent");
    android.app.Application app = a2w.ActivityThread.application();
    Intent i = new Intent(Intent.ACTION_MEDIA_BUTTON).putExtra(Intent.EXTRA_KEY_EVENT, keyEvent);
    if (sMediaButtonIntent != null) {
      try { sMediaButtonIntent.send(app, 0, i); } catch (android.app.PendingIntent.CanceledException e) { sMediaButtonIntent = null; }
    } else if (sMediaButtonComponent != null && app != null) {
      app.sendBroadcast(i.setComponent(sMediaButtonComponent));
    }
  }
  private static final ArrayList<Object> sClients = new ArrayList<>();
  /** the client's media session (MediaSessionLegacyHelper's) carries its metadata and playback state */
  @Deprecated public void registerRemoteControlClient(RemoteControlClient rcClient) {
    if (rcClient == null || rcClient.getRcMediaIntent() == null) return;
    rcClient.registerWithSession(android.media.session.MediaSessionLegacyHelper.getHelper(a2w.ActivityThread.baseContext()));
  }
  @Deprecated public void unregisterRemoteControlClient(RemoteControlClient rcClient) {
    if (rcClient == null || rcClient.getRcMediaIntent() == null) return;
    rcClient.unregisterWithSession(android.media.session.MediaSessionLegacyHelper.getHelper(a2w.ActivityThread.baseContext()));
  }
  /** the controller listens to the active sessions (which needs its notification listener enabled) */
  @Deprecated public boolean registerRemoteController(RemoteController rctlr) {
    if (rctlr == null) return false;
    rctlr.startListeningToSessions();
    return true;
  }
  @Deprecated public void unregisterRemoteController(RemoteController rctlr) {
    if (rctlr == null) return;
    rctlr.stopListeningToSessions();
  }
  public boolean isMusicActive() { return a2w.Audio.active(); }
  public abstract static class AudioPlaybackCallback {
    public AudioPlaybackCallback() {}
    public void onPlaybackConfigChanged(List<AudioPlaybackConfiguration> configs) {}
  }
  public abstract static class AudioRecordingCallback {
    public AudioRecordingCallback() {}
    public void onRecordingConfigChanged(List<AudioRecordingConfiguration> configs) {}
  }
  public void registerAudioPlaybackCallback(AudioPlaybackCallback cb, Handler handler) {
    if (cb == null) throw new IllegalArgumentException("Illegal null AudioPlaybackCallback argument");
    PlayerBase.registerPlaybackCallback(cb, handler);
  }
  public void unregisterAudioPlaybackCallback(AudioPlaybackCallback cb) {
    if (cb == null) throw new IllegalArgumentException("Illegal null AudioPlaybackCallback argument");
    PlayerBase.unregisterPlaybackCallback(cb);
  }
  /** the app's own players that play (the configurations anonymized, as an app gets them) */
  public List<AudioPlaybackConfiguration> getActivePlaybackConfigurations() { return PlayerBase.activePlaybackConfigurations(); }
  public void registerAudioRecordingCallback(AudioRecordingCallback cb, Handler handler) {
    if (cb == null) throw new IllegalArgumentException("Illegal null AudioRecordingCallback argument");
    sClients.add(cb);
  }
  public void unregisterAudioRecordingCallback(AudioRecordingCallback cb) {
    if (cb == null) throw new IllegalArgumentException("Illegal null AudioRecordingCallback argument");
    sClients.remove(cb);
  }
  public List<AudioRecordingConfiguration> getActiveRecordingConfigurations() { return new ArrayList<>(); }

  /** @hide the system's ringtone player (in system UI): none here; ringtones play in the app */
  public IRingtonePlayer getRingtonePlayer() { return null; }
  /** @hide whether the audio has haptic channels: the browser's decoders give none */
  public static boolean hasHapticChannels(android.content.Context context, android.net.Uri uri) {
    java.util.Objects.requireNonNull(uri);
    return false;
  }
}
