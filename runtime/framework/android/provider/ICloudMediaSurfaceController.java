package android.provider;

/**
 * The photo picker's calls into a cloud media provider's surface controller (AIDL in AOSP; the picker and the provider
 * share the page, so a plain interface).
 * @hide
 */
public interface ICloudMediaSurfaceController extends android.os.IInterface {
  void onPlayerCreate();
  void onPlayerRelease();
  void onSurfaceCreated(int surfaceId, android.view.Surface surface, String mediaId);
  void onSurfaceChanged(int surfaceId, int format, int width, int height);
  void onSurfaceDestroyed(int surfaceId);
  void onMediaPlay(int surfaceId);
  void onMediaPause(int surfaceId);
  void onMediaSeekTo(int surfaceId, long timestampMillis);
  void onConfigChange(android.os.Bundle config);
  void onDestroy();

  abstract class Stub extends android.os.Binder implements ICloudMediaSurfaceController {
    public android.os.IBinder asBinder() { return this; }
    public static ICloudMediaSurfaceController asInterface(android.os.IBinder b) {
      return b instanceof ICloudMediaSurfaceController ? (ICloudMediaSurfaceController) b : null;
    }
  }
}
