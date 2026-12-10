package a2w.media;

/** Codec details shared by the demuxers, the muxers and the codecs: profile and level mappings. */
public final class Codecs {
  private Codecs() {}

  /** an AVC profile_idc, constraint flags and level_idc as MediaCodecInfo.CodecProfileLevel's [profile, level] */
  public static int[] avcProfileLevel(int profileIdc, int constraints, int levelIdc) {
    int profile;
    switch (profileIdc) {
      case 66: profile = (constraints & 0x40) != 0 ? 0x10000 : 0x01; break;   // constrained baseline, baseline
      case 77: profile = 0x02; break;
      case 88: profile = 0x04; break;
      case 100: profile = (constraints & 0x0c) == 0x0c ? 0x80000 : 0x08; break;   // constrained high, high
      case 110: profile = 0x10; break;
      case 122: profile = 0x20; break;
      case 244: profile = 0x40; break;
      default: return null;
    }
    int level;
    switch (levelIdc) {
      case 9: level = 0x02; break;
      case 10: level = 0x01; break;
      case 11: level = (constraints & 0x10) != 0 && (profileIdc == 66 || profileIdc == 77 || profileIdc == 88) ? 0x02 : 0x04; break;
      case 12: level = 0x08; break;
      case 13: level = 0x10; break;
      case 20: level = 0x20; break;
      case 21: level = 0x40; break;
      case 22: level = 0x80; break;
      case 30: level = 0x100; break;
      case 31: level = 0x200; break;
      case 32: level = 0x400; break;
      case 40: level = 0x800; break;
      case 41: level = 0x1000; break;
      case 42: level = 0x2000; break;
      case 50: level = 0x4000; break;
      case 51: level = 0x8000; break;
      case 52: level = 0x10000; break;
      case 60: level = 0x20000; break;
      case 61: level = 0x40000; break;
      case 62: level = 0x80000; break;
      default: return null;
    }
    return new int[] {profile, level};
  }

  /** an HEVC general_profile_idc, tier and general_level_idc as [profile, level] */
  public static int[] hevcProfileLevel(int profileIdc, boolean highTier, int levelIdc) {
    int profile;
    switch (profileIdc) {
      case 1: profile = 0x01; break;
      case 2: profile = 0x02; break;
      case 3: profile = 0x04; break;
      default: return null;
    }
    int[] idc = {30, 60, 63, 90, 93, 120, 123, 150, 153, 156, 180, 183, 186};
    for (int i = 0; i < idc.length; i++) {
      if (idc[i] == levelIdc) return new int[] {profile, 1 << (2 * i + (highTier ? 1 : 0))};
    }
    return null;
  }

  /** a VP9 profile (0-3) and level (10 = 1, 11 = 1.1, ...) as [profile, level] */
  public static int[] vp9ProfileLevel(int profile, int level) {
    int p = 1 << Math.max(0, Math.min(3, profile));
    int[] lv = {10, 11, 20, 21, 30, 31, 40, 41, 50, 51, 52, 60, 61, 62};
    for (int i = 0; i < lv.length; i++) if (lv[i] == level) return new int[] {p, 1 << i};
    return new int[] {p, 0};
  }

  /** an AV1 seq_profile, seq_level_idx and bit depth as [profile, level] */
  public static int[] av1ProfileLevel(int seqProfile, int levelIdx, boolean tenBit) {
    int p = seqProfile == 0 ? (tenBit ? 0x2 : 0x1) : 0;
    if (p == 0) return null;
    return new int[] {p, levelIdx >= 0 && levelIdx < 24 ? 1 << levelIdx : 0};
  }
}
