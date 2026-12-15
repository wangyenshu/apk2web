// From the Android SDK's declaration (tools/genapi.sh), moved here: Dalvik's Zygote calls (API 1-8). The page is one
// process and cannot fork, so each call fails as fork(2) does, with -1.
package dalvik.system;

public class Zygote {
  public static final int DEBUG_ENABLE_ASSERT = 4;
  public static final int DEBUG_ENABLE_CHECKJNI = 2;
  public static final int DEBUG_ENABLE_DEBUGGER = 1;
  public static final int DEBUG_ENABLE_SAFEMODE = 8;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public Zygote(a2w.Hidden hidden) { }
  public static int fork() { return -1; }
  public static int forkAndSpecialize(int uid, int gid, int[] gids, int debugFlags, int[][] rlimits) { return -1; }
  public static int forkAndSpecialize(int uid, int gid, int[] gids, boolean enableDebugger, int[][] rlimits) { return -1; }
  public static int forkSystemServer(int uid, int gid, int[] gids, int debugFlags, int[][] rlimits) { return -1; }
  public static int forkSystemServer(int uid, int gid, int[] gids, boolean enableDebugger, int[][] rlimits) { return -1; }
}
