// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.app;

/**
 * The game manager for the app: a game (its application category, or the legacy isGame flag) runs in the standard
 * mode (no game mode configuration or interventions here); other apps' mode is unsupported. Game states are taken
 * as performance hints with nothing to act on them.
 */
public final class GameManager {
  public static final int GAME_MODE_BATTERY = 3;
  public static final int GAME_MODE_CUSTOM = 4;
  public static final int GAME_MODE_PERFORMANCE = 2;
  public static final int GAME_MODE_STANDARD = 1;
  public static final int GAME_MODE_UNSUPPORTED = 0;
  private GameState mState;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public GameManager(a2w.Hidden hidden) { }

  private static boolean isGame() {
    android.content.pm.ApplicationInfo ai = a2w.ActivityThread.baseContext().getApplicationInfo();
    return ai.category == android.content.pm.ApplicationInfo.CATEGORY_GAME || (ai.flags & android.content.pm.ApplicationInfo.FLAG_IS_GAME) != 0;
  }
  public int getGameMode() { return isGame() ? GAME_MODE_STANDARD : GAME_MODE_UNSUPPORTED; }
  /** the game's state (loading, its mode): kept for the platform's hints */
  public void setGameState(GameState gameState) {
    java.util.Objects.requireNonNull(gameState);
    if (isGame()) mState = gameState;
  }
}
