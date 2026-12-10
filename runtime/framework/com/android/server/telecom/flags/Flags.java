package com.android.server.telecom.flags;

/** Telecom's aconfig flags as CallLog reads them: the business call composer is off. */
public final class Flags {
  private Flags() {}
  public static boolean businessCallComposer() { return false; }
}
