// From the Android SDK's declaration (tools/genapi.sh), moved here: AOSP's SEService on a device without the secure
// element service (the page has no secure elements): it never connects, so its listener is not called and its
// readers are unavailable, as AOSP's are when binding to the service fails.
package android.se.omapi;

public final class SEService {
  public static final java.lang.String ACTION_SECURE_ELEMENT_STATE_CHANGED = "android.se.omapi.action.SECURE_ELEMENT_STATE_CHANGED";
  public static final java.lang.String EXTRA_READER_NAME = "android.se.omapi.extra.READER_NAME";
  public static final java.lang.String EXTRA_READER_STATE = "android.se.omapi.extra.READER_STATE";
  private static final String TAG = "OMAPI.SEService";
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SEService(a2w.Hidden hidden) { }
  public SEService(android.content.Context context, java.util.concurrent.Executor executor, OnConnectedListener listener) {
    this((a2w.Hidden) null);
    if (context == null || listener == null || executor == null) {
      throw new NullPointerException("Arguments must not be null");
    }
    android.util.Log.w(TAG, "bindService failed: no secure element service");
  }
  /** AOSP's getReaders without a connection */
  public android.se.omapi.Reader[] getReaders() { throw new IllegalStateException("service not connected to system"); }
  public android.se.omapi.Reader getUiccReader(int slotNumber) {
    if (slotNumber < 1) throw new IllegalArgumentException("slotNumber should be larger than 0");
    throw new IllegalStateException("service not connected to system");
  }
  public java.lang.String getVersion() { return "3.3"; }
  public boolean isConnected() { return false; }
  public void shutdown() { }

  public interface OnConnectedListener {
    void onConnected();
  }
}
