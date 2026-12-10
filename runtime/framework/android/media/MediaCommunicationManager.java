// From the Android SDK's declaration (tools/genapi.sh), moved here so the runtime can create it as a system service.
package android.media;

/** The media communication service, for this process: the open MediaSession2 sessions' tokens. */
public class MediaCommunicationManager {
  /** the service's version (the media module's first) */
  private static final int CURRENT_VERSION = 1;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public MediaCommunicationManager(a2w.Hidden hidden) { }
  /** the tokens of the open sessions (Session2Token.TYPE_SESSION) */
  public java.util.List<android.media.Session2Token> getSession2Tokens() { return MediaSession2.a2w$tokens(); }
  public int getVersion() { return CURRENT_VERSION; }
}
