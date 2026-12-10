package android.security;

/**
 * The android.security aconfig flags the ported code reads, as the release build sets them.
 *
 * @hide
 */
public final class Flags {
  private Flags() {}
  /** the network security config's certificateTransparency element (off in the release) */
  public static boolean certificateTransparencyConfiguration() { return false; }
}
