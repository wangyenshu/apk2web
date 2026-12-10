package android.media;

/** A request for audio focus: the gain asked for, the listener, the attributes and the ducking behaviour. */
public final class AudioFocusRequest {
  private static final AudioAttributes FOCUS_DEFAULT_ATTR = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build();
  final AudioManager.OnAudioFocusChangeListener mFocusListener;
  final android.os.Handler mListenerHandler;
  private final AudioAttributes mAttr;
  private final int mFocusGain;
  private final boolean mPauseOnDuck, mDelayedFocus, mForceDucking;
  private AudioFocusRequest(AudioManager.OnAudioFocusChangeListener listener, android.os.Handler handler, AudioAttributes attr, int focusGain,
      boolean pauseOnDuck, boolean delayed, boolean forceDucking) {
    mFocusListener = listener; mListenerHandler = handler; mAttr = attr; mFocusGain = focusGain; mPauseOnDuck = pauseOnDuck;
    mDelayedFocus = delayed; mForceDucking = forceDucking;
  }
  public AudioAttributes getAudioAttributes() { return mAttr; }
  public int getFocusGain() { return mFocusGain; }
  public boolean willPauseWhenDucked() { return mPauseOnDuck; }
  public boolean acceptsDelayedFocusGain() { return mDelayedFocus; }
  AudioManager.OnAudioFocusChangeListener getOnAudioFocusChangeListener() { return mFocusListener; }

  static boolean isValidFocusGain(int focusGain) {
    switch (focusGain) {
      case AudioManager.AUDIOFOCUS_GAIN: case AudioManager.AUDIOFOCUS_GAIN_TRANSIENT: case AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK:
      case AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE: return true;
      default: return false;
    }
  }

  public static final class Builder {
    private AudioManager.OnAudioFocusChangeListener mFocusListener;
    private android.os.Handler mListenerHandler;
    private AudioAttributes mAttr = FOCUS_DEFAULT_ATTR;
    private int mFocusGain;
    private boolean mPauseOnDuck, mDelayedFocus, mForceDucking;
    public Builder(int focusGain) { setFocusGain(focusGain); }
    public Builder(AudioFocusRequest requestToCopy) {
      if (requestToCopy == null) throw new IllegalArgumentException("Illegal null AudioFocusRequest");
      mAttr = requestToCopy.mAttr; mFocusListener = requestToCopy.mFocusListener; mListenerHandler = requestToCopy.mListenerHandler;
      mFocusGain = requestToCopy.mFocusGain; mPauseOnDuck = requestToCopy.mPauseOnDuck; mDelayedFocus = requestToCopy.mDelayedFocus;
      mForceDucking = requestToCopy.mForceDucking;
    }
    public Builder setFocusGain(int focusGain) {
      if (!isValidFocusGain(focusGain)) throw new IllegalArgumentException("Illegal audio focus gain type " + focusGain);
      mFocusGain = focusGain;
      return this;
    }
    public Builder setOnAudioFocusChangeListener(AudioManager.OnAudioFocusChangeListener listener) {
      if (listener == null) throw new NullPointerException("Illegal null focus listener");
      mFocusListener = listener;
      mListenerHandler = null;
      return this;
    }
    public Builder setOnAudioFocusChangeListener(AudioManager.OnAudioFocusChangeListener listener, android.os.Handler handler) {
      if (listener == null || handler == null) throw new NullPointerException("Illegal null focus listener or handler");
      mFocusListener = listener;
      mListenerHandler = handler;
      return this;
    }
    public Builder setAudioAttributes(AudioAttributes attributes) {
      if (attributes == null) throw new NullPointerException("Illegal null AudioAttributes");
      mAttr = attributes;
      return this;
    }
    public Builder setWillPauseWhenDucked(boolean pauseOnDuck) { mPauseOnDuck = pauseOnDuck; return this; }
    public Builder setAcceptsDelayedFocusGain(boolean acceptsDelayedFocusGain) { mDelayedFocus = acceptsDelayedFocusGain; return this; }
    public Builder setForceDucking(boolean forceDucking) { mForceDucking = forceDucking; return this; }
    public AudioFocusRequest build() {
      if ((mDelayedFocus || mPauseOnDuck) && mFocusListener == null) {
        throw new IllegalStateException("Can't use delayed focus or pause on duck without a listener");
      }
      return new AudioFocusRequest(mFocusListener, mListenerHandler, mAttr, mFocusGain, mPauseOnDuck, mDelayedFocus, mForceDucking);
    }
  }
}
