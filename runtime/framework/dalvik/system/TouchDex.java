// From the Android SDK's declaration (tools/genapi.sh), moved here: Dalvik's dexopt request (API 1-8). The page runs
// the app's code compiled ahead of time, so there is nothing to optimize and each request succeeds.
package dalvik.system;

public class TouchDex {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public TouchDex(a2w.Hidden hidden) { }
  public TouchDex() { this((a2w.Hidden) null); }
  /** dexFiles: paths separated by ':'; 0 when they are optimized */
  public static int start(java.lang.String dexFiles) { return 0; }
  public static void main(java.lang.String[] args) { }
}
