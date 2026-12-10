// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in. The page has no conditional access
// system: as on a device without CAS plugins, none is listed and a MediaCas cannot be made for any system id.
package android.media;

public final class MediaCas implements java.lang.AutoCloseable {
  public static final int PLUGIN_STATUS_PHYSICAL_MODULE_CHANGED = 0;
  public static final int PLUGIN_STATUS_SESSION_NUMBER_CHANGED = 1;
  public static final int SCRAMBLING_MODE_AES128 = 9;
  public static final int SCRAMBLING_MODE_AES_CBC = 14;
  public static final int SCRAMBLING_MODE_AES_ECB = 10;
  public static final int SCRAMBLING_MODE_AES_SCTE52 = 11;
  public static final int SCRAMBLING_MODE_DVB_CISSA_V1 = 6;
  public static final int SCRAMBLING_MODE_DVB_CSA1 = 1;
  public static final int SCRAMBLING_MODE_DVB_CSA2 = 2;
  public static final int SCRAMBLING_MODE_DVB_CSA3_ENHANCE = 5;
  public static final int SCRAMBLING_MODE_DVB_CSA3_MINIMAL = 4;
  public static final int SCRAMBLING_MODE_DVB_CSA3_STANDARD = 3;
  public static final int SCRAMBLING_MODE_DVB_IDSA = 7;
  public static final int SCRAMBLING_MODE_MULTI2 = 8;
  public static final int SCRAMBLING_MODE_RESERVED = 0;
  public static final int SCRAMBLING_MODE_TDES_ECB = 12;
  public static final int SCRAMBLING_MODE_TDES_SCTE52 = 13;
  public static final int SESSION_USAGE_LIVE = 0;
  public static final int SESSION_USAGE_PLAYBACK = 1;
  public static final int SESSION_USAGE_RECORD = 2;
  public static final int SESSION_USAGE_TIMESHIFT = 3;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public MediaCas(a2w.Hidden hidden) { }
  private boolean mClosed;
  private EventListener mListener;
  /** (no plugin is behind a MediaCas: its calls fail as a released one's) */
  private IllegalStateException closed() { return new IllegalStateException("Cas has been closed"); }
  public MediaCas(int casSystemId) throws android.media.MediaCasException.UnsupportedCasException { this((a2w.Hidden) null); throw new MediaCasException.UnsupportedCasException("Unsupported CA_system_id " + casSystemId); }
  public MediaCas(android.content.Context context, int casSystemId, java.lang.String tvInputServiceSessionId, int priorityHint) throws android.media.MediaCasException.UnsupportedCasException { this((a2w.Hidden) null); throw new MediaCasException.UnsupportedCasException("Unsupported CA_system_id " + casSystemId); }
  public MediaCas(android.content.Context context, int casSystemId, java.lang.String tvInputServiceSessionId, int priorityHint, android.os.Handler handler, android.media.MediaCas.EventListener listener) throws android.media.MediaCasException.UnsupportedCasException { this((a2w.Hidden) null); throw new MediaCasException.UnsupportedCasException("Unsupported CA_system_id " + casSystemId); }
  public void close() { mClosed = true; }
  public static android.media.MediaCas.PluginDescriptor[] enumeratePlugins() { return new PluginDescriptor[0]; }
  protected void finalize() { close(); }
  public static boolean isSystemIdSupported(int CA_system_id) { return false; }
  public android.media.MediaCas.Session openSession() throws android.media.MediaCasException { throw closed(); }
  public android.media.MediaCas.Session openSession(int sessionUsage, int scramblingMode) throws android.media.MediaCasException { throw closed(); }
  public void processEmm(byte[] data) throws android.media.MediaCasException { throw closed(); }
  public void processEmm(byte[] data, int offset, int length) throws android.media.MediaCasException { throw closed(); }
  public void provision(java.lang.String provisionString) throws android.media.MediaCasException { throw closed(); }
  public void refreshEntitlements(int refreshType, byte[] refreshData) throws android.media.MediaCasException { throw closed(); }
  public void sendEvent(int event, int arg, byte[] data) throws android.media.MediaCasException { throw closed(); }
  public void setEventListener(android.media.MediaCas.EventListener listener, android.os.Handler handler) { mListener = listener; }
  public void setPrivateData(byte[] data) throws android.media.MediaCasException { throw closed(); }

    public interface EventListener {
    void onEvent(android.media.MediaCas p0, int p1, int p2, byte[] p3);
    default void onPluginStatusUpdate(android.media.MediaCas mediaCas, int status, int arg) { }
    default void onResourceLost(android.media.MediaCas mediaCas) { }
    default void onSessionEvent(android.media.MediaCas mediaCas, android.media.MediaCas.Session session, int event, int arg, byte[] data) { }
  }

    public static class PluginDescriptor {
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    private final int mCASystemId;
    private final String mName;
    public PluginDescriptor(a2w.Hidden hidden) { this(0, ""); }
    PluginDescriptor(int systemId, String name) { mCASystemId = systemId; mName = name; }
    public java.lang.String getName() { return mName; }
    public int getSystemId() { return mCASystemId; }
    @Override public java.lang.String toString() { return "PluginDescriptor {" + mCASystemId + ", " + mName + "}"; }
  }

    public final class Session implements java.lang.AutoCloseable {
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    private final byte[] mSessionId;
    private boolean mClosed;
    public Session(a2w.Hidden hidden) { mSessionId = new byte[0]; }
    public void close() { mClosed = true; }
    @Override public boolean equals(java.lang.Object obj) { return obj instanceof Session && java.util.Arrays.equals(mSessionId, ((Session) obj).mSessionId); }
    @Override public int hashCode() { return java.util.Arrays.hashCode(mSessionId); }
    public byte[] getSessionId() { return mSessionId.clone(); }
    public void processEcm(byte[] data) throws android.media.MediaCasException { processEcm(data, 0, data.length); }
    public void processEcm(byte[] data, int offset, int length) throws android.media.MediaCasException { throw closed(); }
    public void sendSessionEvent(int event, int arg, byte[] data) throws android.media.MediaCasException { throw closed(); }
    public void setPrivateData(byte[] data) throws android.media.MediaCasException { throw closed(); }
  }
}
