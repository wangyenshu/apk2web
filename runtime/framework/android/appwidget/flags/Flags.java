package android.appwidget.flags;

/** (not API) The app widget feature flags the ported classes read (AOSP's aconfig flags), at their Android 15 values. */
public final class Flags {
  private Flags() {}
  /** generated previews (AppWidgetManager.setWidgetPreview) are in Android 15's SDK */
  public static boolean generatedPreviews() { return true; }
}
