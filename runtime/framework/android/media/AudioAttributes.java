package android.media;

import android.os.Parcel;
import android.os.Parcelable;
import java.util.Objects;

/** What a sound is for (usage, content type, flags), with the platform's mapping from and to legacy stream types. */
public final class AudioAttributes implements Parcelable {
  public static final int USAGE_UNKNOWN = 0, USAGE_MEDIA = 1, USAGE_VOICE_COMMUNICATION = 2, USAGE_VOICE_COMMUNICATION_SIGNALLING = 3,
      USAGE_ALARM = 4, USAGE_NOTIFICATION = 5, USAGE_NOTIFICATION_RINGTONE = 6, USAGE_NOTIFICATION_COMMUNICATION_REQUEST = 7,
      USAGE_NOTIFICATION_COMMUNICATION_INSTANT = 8, USAGE_NOTIFICATION_COMMUNICATION_DELAYED = 9, USAGE_NOTIFICATION_EVENT = 10,
      USAGE_ASSISTANCE_ACCESSIBILITY = 11, USAGE_ASSISTANCE_NAVIGATION_GUIDANCE = 12, USAGE_ASSISTANCE_SONIFICATION = 13, USAGE_GAME = 14,
      USAGE_ASSISTANT = 16;
  public static final int CONTENT_TYPE_UNKNOWN = 0, CONTENT_TYPE_SPEECH = 1, CONTENT_TYPE_MUSIC = 2, CONTENT_TYPE_MOVIE = 3,
      CONTENT_TYPE_SONIFICATION = 4;
  public static final int FLAG_AUDIBILITY_ENFORCED = 1, FLAG_HW_AV_SYNC = 1 << 4, FLAG_LOW_LATENCY = 1 << 8;
  /** (hidden) a sound that plays through Do Not Disturb */
  public static final int FLAG_BYPASS_INTERRUPTION_POLICY = 1 << 6;
  static final int FLAG_SCO = 1 << 2, FLAG_BEACON = 1 << 3, FLAG_MUTE_HAPTIC = 1 << 11, FLAG_NO_SYSTEM_CAPTURE = 1 << 12,
      FLAG_CONTENT_SPATIALIZED = 1 << 14, FLAG_NEVER_SPATIALIZE = 1 << 15;
  private static final int FLAG_ALL_PUBLIC = FLAG_AUDIBILITY_ENFORCED | FLAG_HW_AV_SYNC | FLAG_LOW_LATENCY;
  public static final int ALLOW_CAPTURE_BY_ALL = 1, ALLOW_CAPTURE_BY_SYSTEM = 2, ALLOW_CAPTURE_BY_NONE = 3;
  public static final int SPATIALIZATION_BEHAVIOR_AUTO = 0, SPATIALIZATION_BEHAVIOR_NEVER = 1;
  // AudioManager / AudioSystem stream types
  private static final int STREAM_VOICE_CALL = 0, STREAM_SYSTEM = 1, STREAM_RING = 2, STREAM_MUSIC = 3, STREAM_ALARM = 4,
      STREAM_NOTIFICATION = 5, STREAM_BLUETOOTH_SCO = 6, STREAM_SYSTEM_ENFORCED = 7, STREAM_DTMF = 8, STREAM_TTS = 9,
      STREAM_ACCESSIBILITY = 10, STREAM_ASSISTANT = 11, STREAM_USE_DEFAULT = Integer.MIN_VALUE;

  private final int mUsage, mContentType, mFlags, mSpatializationBehavior;

  private AudioAttributes(int usage, int content, int flags, int spatialization) {
    mUsage = usage;
    mContentType = content;
    mFlags = flags;
    mSpatializationBehavior = spatialization;
  }
  public int getUsage() { return mUsage; }
  public int getContentType() { return mContentType; }
  public int getFlags() { return mFlags & FLAG_ALL_PUBLIC; }
  public int getAllowedCapturePolicy() {
    if ((mFlags & FLAG_NO_SYSTEM_CAPTURE) == FLAG_NO_SYSTEM_CAPTURE) return ALLOW_CAPTURE_BY_NONE;
    return ALLOW_CAPTURE_BY_ALL;
  }
  public boolean areHapticChannelsMuted() { return (mFlags & FLAG_MUTE_HAPTIC) != 0; }
  public boolean isContentSpatialized() { return (mFlags & FLAG_CONTENT_SPATIALIZED) != 0; }
  public int getSpatializationBehavior() { return mSpatializationBehavior; }
  /** @hide the legacy stream type of attributes (AudioAttributes.toVolumeStreamType(false, aa)) */
  public static int toLegacyStreamType(AudioAttributes aa) {
    if ((aa.mFlags & FLAG_AUDIBILITY_ENFORCED) == FLAG_AUDIBILITY_ENFORCED) return STREAM_SYSTEM_ENFORCED;
    if ((aa.mFlags & FLAG_SCO) == FLAG_SCO) return STREAM_BLUETOOTH_SCO;
    if ((aa.mFlags & FLAG_BEACON) == FLAG_BEACON) return STREAM_TTS;
    switch (aa.mUsage) {
      case USAGE_VOICE_COMMUNICATION_SIGNALLING: return STREAM_DTMF;
      case USAGE_UNKNOWN: return STREAM_MUSIC;
      default: {
        int s = aa.getVolumeControlStream();
        return s == STREAM_USE_DEFAULT ? STREAM_MUSIC : s;
      }
    }
  }
  /** the stream type whose volume applies (AudioAttributes.toVolumeStreamType) */
  public int getVolumeControlStream() {
    if ((mFlags & FLAG_AUDIBILITY_ENFORCED) == FLAG_AUDIBILITY_ENFORCED) return STREAM_SYSTEM;   // as fromGetVolumeControlStream: the enforced stream's volume is the system one
    if ((mFlags & FLAG_SCO) == FLAG_SCO) return STREAM_BLUETOOTH_SCO;
    if ((mFlags & FLAG_BEACON) == FLAG_BEACON) return STREAM_MUSIC;
    switch (mUsage) {
      case USAGE_MEDIA: case USAGE_GAME: case USAGE_ASSISTANCE_NAVIGATION_GUIDANCE: return STREAM_MUSIC;
      case USAGE_ASSISTANCE_SONIFICATION: return STREAM_SYSTEM;
      case USAGE_VOICE_COMMUNICATION: return STREAM_VOICE_CALL;
      case USAGE_VOICE_COMMUNICATION_SIGNALLING: return STREAM_DTMF;
      case USAGE_ALARM: return STREAM_ALARM;
      case USAGE_NOTIFICATION_RINGTONE: return STREAM_RING;
      case USAGE_NOTIFICATION: case USAGE_NOTIFICATION_COMMUNICATION_REQUEST: case USAGE_NOTIFICATION_COMMUNICATION_INSTANT:
      case USAGE_NOTIFICATION_COMMUNICATION_DELAYED: case USAGE_NOTIFICATION_EVENT: return STREAM_NOTIFICATION;
      case USAGE_ASSISTANCE_ACCESSIBILITY: return STREAM_ACCESSIBILITY;
      case USAGE_ASSISTANT: return STREAM_ASSISTANT;
      default: return STREAM_USE_DEFAULT;
    }
  }

  @Override public boolean equals(Object o) {
    if (this == o) return true;
    if (!(o instanceof AudioAttributes)) return false;
    AudioAttributes that = (AudioAttributes) o;
    return mContentType == that.mContentType && mFlags == that.mFlags && mUsage == that.mUsage && mSpatializationBehavior == that.mSpatializationBehavior;
  }
  @Override public int hashCode() { return Objects.hash(mContentType, mFlags, mUsage, mSpatializationBehavior); }
  @Override public String toString() {
    return "AudioAttributes: usage=" + usageToString(mUsage) + " content=" + contentToString(mContentType) + " flags=0x"
        + Integer.toHexString(mFlags).toUpperCase(java.util.Locale.ROOT) + " tags= bundle=null";
  }
  private static String usageToString(int usage) {
    String[] n = {"USAGE_UNKNOWN", "USAGE_MEDIA", "USAGE_VOICE_COMMUNICATION", "USAGE_VOICE_COMMUNICATION_SIGNALLING", "USAGE_ALARM",
        "USAGE_NOTIFICATION", "USAGE_NOTIFICATION_RINGTONE", "USAGE_NOTIFICATION_COMMUNICATION_REQUEST", "USAGE_NOTIFICATION_COMMUNICATION_INSTANT",
        "USAGE_NOTIFICATION_COMMUNICATION_DELAYED", "USAGE_NOTIFICATION_EVENT", "USAGE_ASSISTANCE_ACCESSIBILITY",
        "USAGE_ASSISTANCE_NAVIGATION_GUIDANCE", "USAGE_ASSISTANCE_SONIFICATION", "USAGE_GAME", "USAGE_VIRTUAL_SOURCE", "USAGE_ASSISTANT"};
    return usage >= 0 && usage < n.length ? n[usage] : "unknown usage " + usage;
  }
  private static String contentToString(int content) {
    String[] n = {"CONTENT_TYPE_UNKNOWN", "CONTENT_TYPE_SPEECH", "CONTENT_TYPE_MUSIC", "CONTENT_TYPE_MOVIE", "CONTENT_TYPE_SONIFICATION"};
    return content >= 0 && content < n.length ? n[content] : "unknown content type " + content;
  }
  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel dest, int flags) {
    dest.writeInt(mUsage);
    dest.writeInt(mContentType);
    dest.writeInt(mFlags);
    dest.writeInt(mSpatializationBehavior);
  }
  public static final Parcelable.Creator<AudioAttributes> CREATOR = new Parcelable.Creator<AudioAttributes>() {
    @Override public AudioAttributes createFromParcel(Parcel p) { return new AudioAttributes(p.readInt(), p.readInt(), p.readInt(), p.readInt()); }
    @Override public AudioAttributes[] newArray(int size) { return new AudioAttributes[size]; }
  };

  public static class Builder {
    private int mUsage = USAGE_UNKNOWN, mContentType = CONTENT_TYPE_UNKNOWN, mFlags, mSpatializationBehavior = SPATIALIZATION_BEHAVIOR_AUTO;
    public Builder() {}
    public Builder(AudioAttributes aa) {
      mUsage = aa.mUsage;
      mContentType = aa.mContentType;
      mFlags = aa.mFlags;
      mSpatializationBehavior = aa.mSpatializationBehavior;
    }
    public AudioAttributes build() { return new AudioAttributes(mUsage, mContentType, mFlags, mSpatializationBehavior); }
    /** an unknown usage is recorded as USAGE_UNKNOWN */
    public Builder setUsage(int usage) {
      mUsage = usage >= USAGE_UNKNOWN && usage <= USAGE_ASSISTANT && usage != 15 ? usage : USAGE_UNKNOWN;
      return this;
    }
    public Builder setContentType(int contentType) {
      mContentType = contentType >= CONTENT_TYPE_UNKNOWN && contentType <= CONTENT_TYPE_SONIFICATION ? contentType : CONTENT_TYPE_UNKNOWN;
      return this;
    }
    public Builder setFlags(int flags) { mFlags |= flags & FLAG_ALL_PUBLIC; return this; }
    public Builder setAllowedCapturePolicy(int capturePolicy) {
      if (capturePolicy < ALLOW_CAPTURE_BY_ALL || capturePolicy > ALLOW_CAPTURE_BY_NONE) throw new IllegalArgumentException("Invalid capture policy " + capturePolicy);
      mFlags = capturePolicy == ALLOW_CAPTURE_BY_ALL ? mFlags & ~FLAG_NO_SYSTEM_CAPTURE : mFlags | FLAG_NO_SYSTEM_CAPTURE;
      return this;
    }
    public Builder setHapticChannelsMuted(boolean muted) { mFlags = muted ? mFlags | FLAG_MUTE_HAPTIC : mFlags & ~FLAG_MUTE_HAPTIC; return this; }
    public Builder setSpatializationBehavior(int sb) {
      if (sb != SPATIALIZATION_BEHAVIOR_AUTO && sb != SPATIALIZATION_BEHAVIOR_NEVER) throw new IllegalArgumentException("Invalid spatialization behavior " + sb);
      mSpatializationBehavior = sb;
      return this;
    }
    public Builder setIsContentSpatialized(boolean isSpatialized) {
      mFlags = isSpatialized ? mFlags | FLAG_CONTENT_SPATIALIZED : mFlags & ~FLAG_CONTENT_SPATIALIZED;
      return this;
    }
    /** @hide */
    public Builder setInternalLegacyStreamType(int streamType) { return setLegacyStreamType(streamType); }
    /** the usage and content type of a legacy stream (AudioAttributes.Builder.setInternalLegacyStreamType) */
    public Builder setLegacyStreamType(int streamType) {
      mContentType = CONTENT_TYPE_UNKNOWN;
      switch (streamType) {
        case STREAM_VOICE_CALL: mContentType = CONTENT_TYPE_SPEECH; mUsage = USAGE_VOICE_COMMUNICATION; break;
        case STREAM_SYSTEM_ENFORCED: mFlags |= FLAG_AUDIBILITY_ENFORCED; mContentType = CONTENT_TYPE_SONIFICATION; mUsage = USAGE_ASSISTANCE_SONIFICATION; break;
        case STREAM_SYSTEM: mContentType = CONTENT_TYPE_SONIFICATION; mUsage = USAGE_ASSISTANCE_SONIFICATION; break;
        case STREAM_RING: mContentType = CONTENT_TYPE_SONIFICATION; mUsage = USAGE_NOTIFICATION_RINGTONE; break;
        case STREAM_MUSIC: mContentType = CONTENT_TYPE_MUSIC; mUsage = USAGE_MEDIA; break;
        case STREAM_ALARM: mContentType = CONTENT_TYPE_SONIFICATION; mUsage = USAGE_ALARM; break;
        case STREAM_NOTIFICATION: mContentType = CONTENT_TYPE_SONIFICATION; mUsage = USAGE_NOTIFICATION; break;
        case STREAM_BLUETOOTH_SCO: mContentType = CONTENT_TYPE_SPEECH; mUsage = USAGE_VOICE_COMMUNICATION; mFlags |= FLAG_SCO; break;
        case STREAM_DTMF: mContentType = CONTENT_TYPE_SONIFICATION; mUsage = USAGE_VOICE_COMMUNICATION_SIGNALLING; break;
        case STREAM_TTS: mContentType = CONTENT_TYPE_SONIFICATION; mUsage = USAGE_ASSISTANCE_SONIFICATION; mFlags |= FLAG_BEACON; break;
        case STREAM_ACCESSIBILITY: mContentType = CONTENT_TYPE_SPEECH; mUsage = USAGE_ASSISTANCE_ACCESSIBILITY; break;
        case STREAM_ASSISTANT: mContentType = CONTENT_TYPE_SPEECH; mUsage = USAGE_ASSISTANT; break;
        default: android.util.Log.e("AudioAttributes", "Invalid stream type " + streamType + " for AudioAttributes"); break;
      }
      return this;
    }
  }
}
