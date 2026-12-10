// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in as libcore's SystemCleaner.
package android.system;

/** The shared Cleaner, for cleaning actions that are quick and do not block. */
public final class SystemCleaner {
  private static java.lang.ref.Cleaner sCleaner;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SystemCleaner(a2w.Hidden hidden) { }

  public static synchronized java.lang.ref.Cleaner cleaner() {
    if (sCleaner == null) sCleaner = java.lang.ref.Cleaner.create();
    return sCleaner;
  }
}
