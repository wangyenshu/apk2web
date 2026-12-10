package android.provider;

/**
 * A provider's playback state updates to the photo picker (AIDL in AOSP; in one page, a plain interface).
 * @hide
 */
public interface ICloudMediaSurfaceStateChangedCallback extends android.os.IInterface {
  void setPlaybackState(int surfaceId, int playbackState, android.os.Bundle playbackStateInfo);

  abstract class Stub extends android.os.Binder implements ICloudMediaSurfaceStateChangedCallback {
    public android.os.IBinder asBinder() { return this; }
    public static ICloudMediaSurfaceStateChangedCallback asInterface(android.os.IBinder b) {
      return b instanceof ICloudMediaSurfaceStateChangedCallback ? (ICloudMediaSurfaceStateChangedCallback) b : null;
    }
  }
}
