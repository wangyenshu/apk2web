package android.media;

import android.media.audiofx.AudioEffect;
import android.os.Parcel;
import android.os.Parcelable;
import java.util.Objects;

/** An active recording: its session, source, format and effects (the page's microphone is the device). */
public final class AudioRecordingConfiguration implements Parcelable {
  private final int mSessionId, mClientSource;
  private final AudioFormat mClientFormat, mDeviceFormat;
  private final boolean mClientSilenced;
  AudioRecordingConfiguration(int session, int source, AudioFormat clientFormat, AudioFormat deviceFormat, boolean silenced) {
    mSessionId = session;
    mClientSource = source;
    mClientFormat = clientFormat;
    mDeviceFormat = deviceFormat;
    mClientSilenced = silenced;
  }
  /** (a2w) an app's recording at its format (the device records at the browser's rate) */
  static AudioRecordingConfiguration of(int session, int source, AudioFormat format) {
    AudioFormat dev = new AudioFormat.Builder().setSampleRate(a2w.Audio.sampleRate()).setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
        .setChannelMask(AudioFormat.CHANNEL_IN_MONO).build();
    return new AudioRecordingConfiguration(session, source, format, dev, false);
  }
  public int getClientAudioSource() { return mClientSource; }
  public int getClientAudioSessionId() { return mSessionId; }
  public AudioFormat getFormat() { return mDeviceFormat; }
  public AudioFormat getClientFormat() { return mClientFormat; }
  public AudioDeviceInfo getAudioDevice() { return AudioDeviceInfo.microphone(); }
  public int getAudioSource() { return mClientSource; }
  public boolean isClientSilenced() { return mClientSilenced; }
  /** the pre-processing effects enabled on the recording's session */
  public java.util.List<AudioEffect.Descriptor> getClientEffects() { return AudioEffect.enabledEffects(mSessionId); }
  /** the input stream's own effects: none (the browser's processing is the client's) */
  public java.util.List<AudioEffect.Descriptor> getEffects() { return java.util.Collections.emptyList(); }
  @Override public int hashCode() { return Objects.hash(mSessionId, mClientSource); }
  @Override public boolean equals(Object o) {
    if (this == o) return true;
    if (!(o instanceof AudioRecordingConfiguration)) return false;
    AudioRecordingConfiguration that = (AudioRecordingConfiguration) o;
    return mSessionId == that.mSessionId && mClientSource == that.mClientSource && mClientSilenced == that.mClientSilenced
        && Objects.equals(mClientFormat, that.mClientFormat) && Objects.equals(mDeviceFormat, that.mDeviceFormat);
  }
  @Override public String toString() {
    return "session:" + mSessionId + " -- source client=" + mClientSource + " -- format client=" + mClientFormat + ", dev=" + mDeviceFormat
        + " -- silenced:" + mClientSilenced;
  }
  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel dest, int flags) {
    dest.writeInt(mSessionId);
    dest.writeInt(mClientSource);
    writeFormat(dest, mClientFormat);
    writeFormat(dest, mDeviceFormat);
    dest.writeBoolean(mClientSilenced);
  }
  private static void writeFormat(Parcel dest, AudioFormat f) {
    dest.writeInt(f.getSampleRate());
    dest.writeInt(f.getEncoding());
    dest.writeInt(f.getChannelMask());
  }
  private static AudioFormat readFormat(Parcel in) {
    int rate = in.readInt(), encoding = in.readInt(), mask = in.readInt();
    return new AudioFormat.Builder().setSampleRate(rate).setEncoding(encoding).setChannelMask(mask).build();
  }
  public static final Parcelable.Creator<AudioRecordingConfiguration> CREATOR = new Parcelable.Creator<AudioRecordingConfiguration>() {
    @Override public AudioRecordingConfiguration createFromParcel(Parcel in) {
      int session = in.readInt(), source = in.readInt();
      AudioFormat client = readFormat(in), dev = readFormat(in);
      return new AudioRecordingConfiguration(session, source, client, dev, in.readBoolean());
    }
    @Override public AudioRecordingConfiguration[] newArray(int size) { return new AudioRecordingConfiguration[size]; }
  };
}
