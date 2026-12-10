package android.icu.impl;

import android.icu.lang.UCharacter;
import android.icu.lang.UProperty;

/**
 * (ICU internal) Bidi properties of code points, from the runtime's Unicode data (a2w.UnicodeData, a2w.UcdData)
 * instead of ICU's ubidi.icu: the bidi class, mirroring, bidi and join controls, paired brackets, and joining types
 * and groups.
 */
public final class UBiDiProps {
  public static final UBiDiProps INSTANCE = new UBiDiProps();
  private UBiDiProps() {}
  public final int getMaxValue(int which) { return UCharacter.getIntPropertyMaxValue(which); }
  public final int getClass(int c) { return UCharacter.getDirection(c); }
  public final boolean isMirrored(int c) { return UCharacter.isMirrored(c); }
  public final int getMirror(int c) { return a2w.UcdData.mirror(c); }
  public final boolean isBidiControl(int c) { return UCharacter.hasBinaryProperty(c, UProperty.BIDI_CONTROL); }
  public final boolean isJoinControl(int c) { return c == 0x200C || c == 0x200D; }
  public final int getJoiningType(int c) { return UCharacter.getIntPropertyValue(c, UProperty.JOINING_TYPE); }
  public final int getJoiningGroup(int c) { return UCharacter.getIntPropertyValue(c, UProperty.JOINING_GROUP); }
  public final int getPairedBracketType(int c) { return a2w.UcdData.pairedBracketType(c); }
  public final int getPairedBracket(int c) { return a2w.UcdData.pairedBracket(c); }
}
