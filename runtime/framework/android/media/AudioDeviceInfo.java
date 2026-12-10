package android.media;

import java.util.ArrayList;
import java.util.List;

/** An audio device: on the page, the browser's output (a built-in speaker). */
public final class AudioDeviceInfo {
  public static final int TYPE_AUX_LINE = 19;
  public static final int TYPE_BLE_BROADCAST = 30;
  public static final int TYPE_BLE_HEADSET = 26;
  public static final int TYPE_BLE_SPEAKER = 27;
  public static final int TYPE_BLUETOOTH_A2DP = 8;
  public static final int TYPE_BLUETOOTH_SCO = 7;
  public static final int TYPE_BUILTIN_EARPIECE = 1;
  public static final int TYPE_BUILTIN_MIC = 15;
  public static final int TYPE_BUILTIN_SPEAKER = 2;
  public static final int TYPE_BUILTIN_SPEAKER_SAFE = 24;
  public static final int TYPE_BUS = 21;
  public static final int TYPE_DOCK = 13;
  public static final int TYPE_DOCK_ANALOG = 31;
  public static final int TYPE_FM = 14;
  public static final int TYPE_FM_TUNER = 16;
  public static final int TYPE_HDMI = 9;
  public static final int TYPE_HDMI_ARC = 10;
  public static final int TYPE_HDMI_EARC = 29;
  public static final int TYPE_HEARING_AID = 23;
  public static final int TYPE_IP = 20;
  public static final int TYPE_LINE_ANALOG = 5;
  public static final int TYPE_LINE_DIGITAL = 6;
  public static final int TYPE_REMOTE_SUBMIX = 25;
  public static final int TYPE_TELEPHONY = 18;
  public static final int TYPE_TV_TUNER = 17;
  public static final int TYPE_UNKNOWN = 0;
  public static final int TYPE_USB_ACCESSORY = 12;
  public static final int TYPE_USB_DEVICE = 11;
  public static final int TYPE_USB_HEADSET = 22;
  public static final int TYPE_WIRED_HEADPHONES = 4;
  public static final int TYPE_WIRED_HEADSET = 3;
  private final int mId, mType;
  private final boolean mSource;
  private final CharSequence mName;
  private final int[] mRates;
  AudioDeviceInfo(int id, int type, boolean source, CharSequence name, int[] sampleRates) {
    mId = id; mType = type; mSource = source; mName = name; mRates = sampleRates;
  }
  /** the page's microphone (getUserMedia) */
  static AudioDeviceInfo microphone() {
    return new AudioDeviceInfo(1, TYPE_BUILTIN_MIC, true, android.os.Build.MODEL, new int[] {8000, 11025, 16000, 22050, 44100, 48000});
  }
  /** the page's output */
  static AudioDeviceInfo speaker() {
    return new AudioDeviceInfo(2, TYPE_BUILTIN_SPEAKER, false, android.os.Build.MODEL, new int[] {a2w.Audio.sampleRate()});
  }
  public int getId() { return mId; }
  public CharSequence getProductName() { return mName; }
  public String getAddress() { return ""; }
  public boolean isSource() { return mSource; }
  public boolean isSink() { return !mSource; }
  public int[] getSampleRates() { return mRates.clone(); }
  public int[] getChannelMasks() { return new int[] {mSource ? AudioFormat.CHANNEL_IN_MONO : AudioFormat.CHANNEL_OUT_STEREO}; }
  public int[] getChannelIndexMasks() { return new int[] {mSource ? 1 : 3}; }
  public int[] getChannelCounts() { return new int[] {mSource ? 1 : 2}; }
  public int[] getEncodings() { return new int[] {AudioFormat.ENCODING_PCM_16BIT, AudioFormat.ENCODING_PCM_FLOAT}; }
  public List<AudioProfile> getAudioProfiles() { return new ArrayList<>(); }
  public List<AudioDescriptor> getAudioDescriptors() { return new ArrayList<>(); }
  public int[] getEncapsulationModes() { return new int[0]; }
  public int[] getEncapsulationMetadataTypes() { return new int[0]; }
  public int getType() { return mType; }
  @Override public boolean equals(Object o) { return o instanceof AudioDeviceInfo && ((AudioDeviceInfo) o).mId == mId; }
  @Override public int hashCode() { return mId; }
  // AudioSystem's output device bits for the public types (AudioDeviceInfo's EXT_TO_INT_DEVICE_MAPPING)
  private static final int[][] OUT_DEVICES = {{1, 0x1}, {2, 0x2}, {3, 0x4}, {4, 0x8}, {7, 0x10}, {8, 0x80}, {9, 0x400},
      {31, 0x800}, {13, 0x1000}, {12, 0x2000}, {11, 0x4000}, {22, 0x4000000}, {18, 0x10000}, {5, 0x20000},
      {10, 0x40000}, {29, 0x40001}, {6, 0x80000}, {14, 0x100000}, {19, 0x200000}, {20, 0x800000}, {21, 0x1000000},
      {23, 0x8000000}, {24, 0x400000}, {25, 0x8000}, {26, 0x20000000}, {27, 0x20000001}, {30, 0x20000002}};
  private static final int[][] OUT_ALIASES = {{0x100, 8}, {0x200, 8}, {0x20, 7}, {0x40, 7}};

  /** @hide */
  public static int convertDeviceTypeToInternalDevice(int deviceType) {
    for (int[] m : OUT_DEVICES) if (m[0] == deviceType) return m[1];
    return 0;
  }

  /** @hide */
  public static int convertInternalDeviceToDeviceType(int intDevice) {
    for (int[] m : OUT_DEVICES) if (m[1] == intDevice) return m[0];
    for (int[] m : OUT_ALIASES) if (m[0] == intDevice) return m[1];
    return TYPE_UNKNOWN;
  }
}
