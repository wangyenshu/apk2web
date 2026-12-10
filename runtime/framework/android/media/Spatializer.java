package android.media;

import java.util.concurrent.Executor;

/** Spatial audio: the page renders stereo only, so it is not available. */
public class Spatializer {
  public static final int SPATIALIZER_IMMERSIVE_LEVEL_MULTICHANNEL = 1;
  public static final int SPATIALIZER_IMMERSIVE_LEVEL_NONE = 0;
  public static final int SPATIALIZER_IMMERSIVE_LEVEL_OTHER = -1;
  Spatializer() {}
  public boolean isEnabled() { return false; }
  public boolean isAvailable() { return false; }
  public boolean isHeadTrackerAvailable() { return false; }
  public int getImmersiveAudioLevel() { return SPATIALIZER_IMMERSIVE_LEVEL_NONE; }
  public boolean canBeSpatialized(AudioAttributes attributes, AudioFormat format) {
    if (attributes == null || format == null) throw new NullPointerException();
    return false;
  }
  private final java.util.ArrayList<Object> mListeners = new java.util.ArrayList<>();
  public void addOnHeadTrackerAvailableListener(Executor executor, OnHeadTrackerAvailableListener listener) {
    if (executor == null || listener == null) throw new NullPointerException();
    mListeners.add(listener);
  }
  public void removeOnHeadTrackerAvailableListener(OnHeadTrackerAvailableListener listener) { mListeners.remove(listener); }
  public void addOnSpatializerStateChangedListener(Executor executor, OnSpatializerStateChangedListener listener) {
    if (executor == null || listener == null) throw new NullPointerException();
    if (mListeners.contains(listener)) throw new IllegalArgumentException("attempt to call addOnSpatializerStateChangedListener() on a previously registered listener");
    mListeners.add(listener);
  }
  public void removeOnSpatializerStateChangedListener(OnSpatializerStateChangedListener listener) {
    if (!mListeners.remove(listener)) throw new IllegalArgumentException("attempt to call removeOnSpatializerStateChangedListener() on an unregistered listener");
  }
  public interface OnSpatializerStateChangedListener {
    void onSpatializerEnabledChanged(Spatializer spat, boolean enabled);
    void onSpatializerAvailableChanged(Spatializer spat, boolean available);
  }
  public interface OnHeadTrackerAvailableListener { void onHeadTrackerAvailableChanged(Spatializer spatializer, boolean available); }
}
