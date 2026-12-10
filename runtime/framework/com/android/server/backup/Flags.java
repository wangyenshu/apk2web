package com.android.server.backup;

/** (hidden) The backup feature flags, as this build has them. */
public final class Flags {
  private Flags() {}
  public static boolean enableClearPipeAfterRestoreFile() { return true; }
  public static boolean enableIncreaseDatatypesForAgentLogging() { return true; }
}
