package android.media;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

/**
 * (hidden) What the platform's players share here: volume shapers scaling the player's output while it plays (its
 * volume is set again each display frame while a shaper's curve moves).
 */
public abstract class PlayerBase {
  private final VolumeShaper.Engine mShapers = new VolumeShaper.Engine();
  private Handler mShaperHandler;
  private final Runnable mShaperTick = this::updateShaperVolume;
  PlayerBase() {}

  // ---------------------------------------------------------------- playback configurations: AudioService's
  // PlaybackActivityMonitor for this process's players (an app sees anonymized copies of the active ones)
  private static final Object sLock = new Object();
  private static int sNextPiid = 1;
  private static final java.util.LinkedHashMap<Integer, AudioPlaybackConfiguration> sPlayers = new java.util.LinkedHashMap<>();
  private static final java.util.ArrayList<Object[]> sCallbacks = new java.util.ArrayList<>();
  private int mPlayerIId = AudioPlaybackConfiguration.PLAYER_PIID_INVALID;

  /** the player is known to the monitor (an idle player of the type) */
  void baseRegisterPlayer(int type, AudioAttributes attributes, int sessionId) {
    synchronized (sLock) {
      if (mPlayerIId != AudioPlaybackConfiguration.PLAYER_PIID_INVALID) return;
      mPlayerIId = sNextPiid++;
      sPlayers.put(mPlayerIId, new AudioPlaybackConfiguration(type, attributes != null ? attributes : new AudioAttributes.Builder().build(),
          sessionId, mPlayerIId, android.os.Process.myUid(), android.os.Process.myPid()));
    }
  }
  void baseUpdateAudioAttributes(AudioAttributes attributes) {
    boolean changed;
    synchronized (sLock) {
      AudioPlaybackConfiguration c = sPlayers.get(mPlayerIId);
      changed = c != null && attributes != null && c.handleAudioAttributesEvent(attributes);
    }
    if (changed) dispatchPlaybackChange();
  }
  void baseUpdateSessionId(int sessionId) {
    synchronized (sLock) {
      AudioPlaybackConfiguration c = sPlayers.get(mPlayerIId);
      if (c != null) c.handleSessionIdEvent(sessionId);
    }
  }
  void baseStart() { playerEvent(AudioPlaybackConfiguration.PLAYER_STATE_STARTED); }
  void basePause() { playerEvent(AudioPlaybackConfiguration.PLAYER_STATE_PAUSED); }
  void baseStop() { playerEvent(AudioPlaybackConfiguration.PLAYER_STATE_STOPPED); }
  void baseRelease() {
    playerEvent(AudioPlaybackConfiguration.PLAYER_STATE_RELEASED);
    synchronized (sLock) { sPlayers.remove(mPlayerIId); }
  }
  private void playerEvent(int event) {
    boolean changed;
    int session = 0;
    synchronized (sLock) {
      AudioPlaybackConfiguration c = sPlayers.get(mPlayerIId);
      changed = c != null && c.handleStateEvent(event, AudioDeviceInfo.speaker().getId());
      if (c != null) session = c.getSessionId();
    }
    if (changed) dispatchPlaybackChange();
    if (changed && event == AudioPlaybackConfiguration.PLAYER_STATE_STARTED) LoudnessCodecController.a2w$playerStarted(session);
  }
  /** (runtime) whether any player plays */
  static boolean a2w$anyActive() {
    synchronized (sLock) {
      for (AudioPlaybackConfiguration c : sPlayers.values()) if (c.getPlayerState() == AudioPlaybackConfiguration.PLAYER_STATE_STARTED) return true;
    }
    return false;
  }
  /** (runtime) whether a player of the session plays */
  static boolean a2w$sessionActive(int sessionId) {
    synchronized (sLock) {
      for (AudioPlaybackConfiguration c : sPlayers.values()) if (c.getSessionId() == sessionId && c.getPlayerState() == AudioPlaybackConfiguration.PLAYER_STATE_STARTED) return true;
    }
    return false;
  }
  /** what an app may see: anonymized copies of the active players' configurations */
  static java.util.List<AudioPlaybackConfiguration> activePlaybackConfigurations() {
    java.util.ArrayList<AudioPlaybackConfiguration> l = new java.util.ArrayList<>();
    synchronized (sLock) {
      for (AudioPlaybackConfiguration c : sPlayers.values()) if (c.isActive()) l.add(AudioPlaybackConfiguration.anonymizedCopy(c));
    }
    return l;
  }
  static void registerPlaybackCallback(AudioManager.AudioPlaybackCallback cb, android.os.Handler handler) {
    synchronized (sLock) {
      for (Object[] e : sCallbacks) if (e[0] == cb) return;
      sCallbacks.add(new Object[] {cb, handler != null ? handler : new android.os.Handler(android.os.Looper.myLooper() != null ? android.os.Looper.myLooper() : android.os.Looper.getMainLooper())});
    }
  }
  static void unregisterPlaybackCallback(AudioManager.AudioPlaybackCallback cb) {
    synchronized (sLock) { sCallbacks.removeIf(e -> e[0] == cb); }
  }
  private static void dispatchPlaybackChange() {
    java.util.ArrayList<Object[]> cbs;
    synchronized (sLock) { cbs = new java.util.ArrayList<>(sCallbacks); }
    if (cbs.isEmpty()) return;
    final java.util.List<AudioPlaybackConfiguration> configs = activePlaybackConfigurations();
    for (Object[] e : cbs) {
      AudioManager.AudioPlaybackCallback cb = (AudioManager.AudioPlaybackCallback) e[0];
      ((android.os.Handler) e[1]).post(() -> {
        synchronized (sLock) { boolean still = false; for (Object[] x : sCallbacks) if (x[0] == cb) still = true; if (!still) return; }
        cb.onPlaybackConfigChanged(configs);
      });
    }
  }

  /** @hide stream types qualify volume control only now; for playback they are logged (STREAM_ACCESSIBILITY is refused) */
  public static void deprecateStreamTypeForPlayback(int streamType, String className, String opName) throws IllegalArgumentException {
    if (streamType == AudioManager.STREAM_ACCESSIBILITY) {
      throw new IllegalArgumentException("Use of STREAM_ACCESSIBILITY is reserved for volume control");
    }
    android.util.Log.w(className, "Use of stream types is deprecated for operations other than volume control");
    android.util.Log.w(className, "See the documentation of " + opName + " for what to use instead with "
        + "android.media.AudioAttributes to qualify your playback use case");
  }

  int playerApplyVolumeShaper(VolumeShaper.Configuration configuration, VolumeShaper.Operation operation) {
    int id = mShapers.apply(configuration, operation, SystemClock.uptimeMillis());
    updateShaperVolume();
    return id;
  }
  VolumeShaper.State playerGetVolumeShaperState(int id) { return mShapers.state(id, SystemClock.uptimeMillis()); }
  /** the player started or stopped playing: the shapers move only while it plays */
  void shapersPlaying(boolean playing) {
    mShapers.playing(playing, SystemClock.uptimeMillis());
    updateShaperVolume();
  }
  /** the shapers' volume (1 without any) */
  float shaperVolume() { return mShapers.isEmpty() ? 1f : mShapers.volume(SystemClock.uptimeMillis()); }
  /** applies the volume the shapers scale the output to */
  abstract void playerSetShaperVolume(float volume);
  private void updateShaperVolume() {
    long now = SystemClock.uptimeMillis();
    playerSetShaperVolume(mShapers.volume(now));
    if (mShaperHandler == null) mShaperHandler = new Handler(Looper.getMainLooper());
    mShaperHandler.removeCallbacks(mShaperTick);
    if (mShapers.moving(now)) mShaperHandler.postDelayed(mShaperTick, 16);
  }
}
