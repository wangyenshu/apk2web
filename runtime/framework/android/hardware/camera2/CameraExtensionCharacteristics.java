// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.hardware.camera2;

import android.util.Range;
import android.util.Size;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * A camera's extensions (night, HDR, bokeh and the rest, vendor processing behind the camera extensions proxy
 * service): the page's cameras have none, so the list is empty and every query about an extension says it is
 * unsupported, as the platform does for an extension the camera lacks.
 */
public final class CameraExtensionCharacteristics {
  public static final int EXTENSION_AUTOMATIC = 0;
  public static final int EXTENSION_FACE_RETOUCH = 1;
  @Deprecated public static final int EXTENSION_BEAUTY = EXTENSION_FACE_RETOUCH;
  public static final int EXTENSION_BOKEH = 2;
  public static final int EXTENSION_HDR = 3;
  public static final int EXTENSION_NIGHT = 4;
  /** @hide */
  public static final int EXTENSION_EYES_FREE_VIDEOGRAPHY = 5;
  /** @hide */
  public static final int NON_PROCESSING_INPUT_FORMAT = android.graphics.ImageFormat.PRIVATE;
  /** @hide */
  public static final int PROCESSING_INPUT_FORMAT = android.graphics.ImageFormat.YUV_420_888;

  private final String mCameraId;

  /** @hide */
  public CameraExtensionCharacteristics(String cameraId) { mCameraId = cameraId; }

  /** @hide whether the camera has the extension (no camera here has any) */
  public static boolean isExtensionSupported(String cameraId, int extensionType, CameraCharacteristics chars) { return false; }

  public List<Integer> getSupportedExtensions() { return new ArrayList<>(); }

  private void check(int extension) {
    if (!getSupportedExtensions().contains(extension)) throw new IllegalArgumentException("Unsupported extension");
  }

  public <T> T get(int extension, CameraCharacteristics.Key<T> key) { check(extension); return null; }
  public Set<CameraCharacteristics.Key> getKeys(int extension) { check(extension); return null; }
  public boolean isPostviewAvailable(int extension) { check(extension); return false; }
  public List<Size> getPostviewSupportedSizes(int extension, Size captureSize, int format) { check(extension); return null; }
  public <T> List<Size> getExtensionSupportedSizes(int extension, Class<T> klass) { check(extension); return null; }
  public List<Size> getExtensionSupportedSizes(int extension, int format) { check(extension); return null; }
  public Range<Long> getEstimatedCaptureLatencyRangeMillis(int extension, Size captureOutputSize, int format) { check(extension); return null; }
  public boolean isCaptureProcessProgressAvailable(int extension) { check(extension); return false; }
  public Set<CaptureRequest.Key> getAvailableCaptureRequestKeys(int extension) { check(extension); return null; }
  public Set<CaptureResult.Key> getAvailableCaptureResultKeys(int extension) { check(extension); return null; }

  @Override public String toString() { return "CameraExtensionCharacteristics{" + mCameraId + "}"; }
}
