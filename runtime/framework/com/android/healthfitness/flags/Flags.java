package com.android.healthfitness.flags;

/**
 * (not API) The HealthFitness module's aconfig flags that its ported code reads, as the Android 15 release sets them
 * (written for the runtime in place of the generated class): personal health records came later.
 */
public final class Flags {
  private Flags() {}
  public static boolean personalHealthRecord() { return false; }
}
