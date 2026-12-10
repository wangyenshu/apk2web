// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.os;

/** A vibration's usage (its class in the low bits) and flags. */
public final class VibrationAttributes implements Parcelable {
  public static final int FLAG_BYPASS_INTERRUPTION_POLICY = 1;
  public static final int USAGE_ACCESSIBILITY = 66;
  public static final int USAGE_ALARM = 17;
  public static final int USAGE_CLASS_ALARM = 1;
  public static final int USAGE_CLASS_FEEDBACK = 2;
  public static final int USAGE_CLASS_MASK = 15;
  public static final int USAGE_CLASS_MEDIA = 3;
  public static final int USAGE_CLASS_UNKNOWN = 0;
  public static final int USAGE_COMMUNICATION_REQUEST = 65;
  public static final int USAGE_HARDWARE_FEEDBACK = 50;
  public static final int USAGE_MEDIA = 19;
  public static final int USAGE_NOTIFICATION = 49;
  public static final int USAGE_PHYSICAL_EMULATION = 34;
  public static final int USAGE_RINGTONE = 33;
  public static final int USAGE_TOUCH = 18;
  public static final int USAGE_UNKNOWN = 0;
  private static final int FLAG_ALL_SUPPORTED = FLAG_BYPASS_INTERRUPTION_POLICY | 2 | 4 | 8 | 16;
  private final int mUsage, mFlags;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public VibrationAttributes(a2w.Hidden hidden) { this(USAGE_UNKNOWN, 0); }
  private VibrationAttributes(int usage, int flags) { mUsage = usage; mFlags = flags & FLAG_ALL_SUPPORTED; }

  public static VibrationAttributes createForUsage(int usage) { return new Builder().setUsage(usage).build(); }
  public int getUsageClass() { return mUsage & USAGE_CLASS_MASK; }
  public int getUsage() { return mUsage; }
  public int getFlags() { return mFlags; }
  public boolean isFlagSet(int flag) { return (mFlags & flag) > 0; }

  public int describeContents() { return 0; }
  public void writeToParcel(Parcel dest, int flags) { dest.writeInt(mUsage); dest.writeInt(mFlags); }
  public static final Parcelable.Creator<VibrationAttributes> CREATOR = new Parcelable.Creator<VibrationAttributes>() {
    public VibrationAttributes createFromParcel(Parcel in) { return new VibrationAttributes(in.readInt(), in.readInt()); }
    public VibrationAttributes[] newArray(int size) { return new VibrationAttributes[size]; }
  };
  @Override public boolean equals(Object o) {
    if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;
    VibrationAttributes rhs = (VibrationAttributes) o;
    return mUsage == rhs.mUsage && mFlags == rhs.mFlags;
  }
  @Override public int hashCode() { return java.util.Objects.hash(mUsage, mFlags); }
  @Override public String toString() {
    return "VibrationAttributes{mUsage=" + mUsage + ", mAudioUsage= " + 0 + ", mFlags=" + mFlags + '}';
  }

  public static final class Builder {
    private int mUsage = USAGE_UNKNOWN, mFlags;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Builder(a2w.Hidden hidden) { }
    public Builder() { }
    public Builder(VibrationAttributes vib) { if (vib != null) { mUsage = vib.mUsage; mFlags = vib.mFlags; } }
    /** the vibration usage of an audio usage, and its bypass of interruptions */
    public Builder(android.media.AudioAttributes audio) {
      switch (audio.getUsage()) {
        case android.media.AudioAttributes.USAGE_NOTIFICATION:
        case android.media.AudioAttributes.USAGE_NOTIFICATION_EVENT:
        case android.media.AudioAttributes.USAGE_NOTIFICATION_COMMUNICATION_DELAYED:
        case android.media.AudioAttributes.USAGE_NOTIFICATION_COMMUNICATION_INSTANT:
        case android.media.AudioAttributes.USAGE_NOTIFICATION_COMMUNICATION_REQUEST:
          mUsage = USAGE_NOTIFICATION; break;
        case android.media.AudioAttributes.USAGE_VOICE_COMMUNICATION:
        case android.media.AudioAttributes.USAGE_VOICE_COMMUNICATION_SIGNALLING:
        case android.media.AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE:
          mUsage = USAGE_COMMUNICATION_REQUEST; break;
        case android.media.AudioAttributes.USAGE_NOTIFICATION_RINGTONE: mUsage = USAGE_RINGTONE; break;
        case android.media.AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY: mUsage = USAGE_ACCESSIBILITY; break;
        case android.media.AudioAttributes.USAGE_ASSISTANCE_SONIFICATION: mUsage = USAGE_TOUCH; break;
        case android.media.AudioAttributes.USAGE_ALARM: mUsage = USAGE_ALARM; break;
        case android.media.AudioAttributes.USAGE_MEDIA:
        case android.media.AudioAttributes.USAGE_GAME:
        case android.media.AudioAttributes.USAGE_ASSISTANT:
          mUsage = USAGE_MEDIA; break;
        default: mUsage = USAGE_UNKNOWN;
      }
      if ((audio.getFlags() & 0x40) != 0) mFlags |= FLAG_BYPASS_INTERRUPTION_POLICY;   // (AudioAttributes.FLAG_BYPASS_INTERRUPTION_POLICY)
    }
    public Builder setUsage(int usage) { mUsage = usage; return this; }
    public Builder setFlags(int flags, int mask) { mask &= FLAG_ALL_SUPPORTED; mFlags = (mFlags & ~mask) | (flags & mask); return this; }
    public VibrationAttributes build() { return new VibrationAttributes(mUsage, mFlags); }
  }
}
