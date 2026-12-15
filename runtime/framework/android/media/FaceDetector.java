package android.media;

import android.graphics.Bitmap;
import android.graphics.PointF;
import org.teavm.interop.Async;
import org.teavm.interop.AsyncCallback;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;
import org.teavm.jso.typedarrays.Int32Array;

/**
 * android.media.FaceDetector: faces found by the browser's shape detection (the Shape Detection API's FaceDetector,
 * where the browser has one; where it has none, no face is found). The midpoint is between the eyes the detector
 * marks (the face box's center without them), the eye distance theirs (a third of the box's width without them);
 * the browser gives no confidence or pose, so each face found has the detector's threshold confidence plus half its
 * margin and no rotation. As on Android, the bitmap must be RGB_565 and of the size the detector was made for.
 */
public class FaceDetector {
  private final int mWidth, mHeight, mMaxFaces;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public FaceDetector(a2w.Hidden hidden) { mWidth = mHeight = mMaxFaces = 0; }
  public FaceDetector(int width, int height, int maxFaces) {
    mWidth = width;
    mHeight = height;
    mMaxFaces = maxFaces;
  }

  public int findFaces(Bitmap bitmap, Face[] faces) {
    if (bitmap.getWidth() != mWidth || bitmap.getHeight() != mHeight) {
      throw new IllegalArgumentException("bitmap size doesn't match initialization");
    }
    if (faces.length < mMaxFaces) throw new IllegalArgumentException("faces[] smaller than maxFaces");
    if (bitmap.getConfig() != Bitmap.Config.RGB_565) throw new IllegalArgumentException("only RGB_565 is supported");
    if (!available() || mMaxFaces <= 0) return 0;
    int[] px = new int[mWidth * mHeight];
    bitmap.getPixels(px, 0, mWidth, 0, 0, mWidth, mHeight);
    String json = detect(Int32Array.copyFromJavaArray(px), mWidth, mHeight, mMaxFaces);
    if (json == null) return 0;
    try {
      org.json.JSONArray arr = new org.json.JSONArray(json);
      int n = Math.min(arr.length(), mMaxFaces);
      for (int i = 0; i < n; i++) {
        org.json.JSONObject f = arr.getJSONObject(i);
        if (faces[i] == null) faces[i] = new Face();
        Face face = faces[i];
        double x = f.getDouble("x"), y = f.getDouble("y"), w = f.getDouble("w"), h = f.getDouble("h");
        org.json.JSONArray eyes = f.optJSONArray("eyes");
        if (eyes != null && eyes.length() == 4) {
          double ax = eyes.getDouble(0), ay = eyes.getDouble(1), bx = eyes.getDouble(2), by = eyes.getDouble(3);
          face.mMidPointX = (float) ((ax + bx) / 2);
          face.mMidPointY = (float) ((ay + by) / 2);
          face.mEyesDist = (float) Math.hypot(bx - ax, by - ay);
        } else {
          face.mMidPointX = (float) (x + w / 2);
          face.mMidPointY = (float) (y + h * 0.4);
          face.mEyesDist = (float) (w / 3);
        }
        face.mConfidence = Face.CONFIDENCE_THRESHOLD + (1 - Face.CONFIDENCE_THRESHOLD) / 2;
      }
      return n;
    } catch (org.json.JSONException e) {
      return 0;
    }
  }
  @Override protected void finalize() throws Throwable { super.finalize(); }

  public class Face {
    public static final float CONFIDENCE_THRESHOLD = 0.4f;
    public static final int EULER_X = 0;
    public static final int EULER_Y = 1;
    public static final int EULER_Z = 2;
    float mConfidence, mMidPointX, mMidPointY, mEyesDist, mPoseEulerX, mPoseEulerY, mPoseEulerZ;

    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Face(a2w.Hidden hidden) { }
    private Face() { }
    public float confidence() { return mConfidence; }
    public void getMidPoint(PointF point) { point.set(mMidPointX, mMidPointY); }
    public float eyesDistance() { return mEyesDist; }
    public float pose(int euler) {
      if (euler == EULER_X) return mPoseEulerX;
      if (euler == EULER_Y) return mPoseEulerY;
      if (euler == EULER_Z) return mPoseEulerZ;
      throw new IllegalArgumentException();
    }
  }

  @JSBody(script = "return typeof FaceDetector !== 'undefined';")
  private static native boolean available();
  @JSFunctor interface Done extends JSObject { void call(String json); }
  @JSBody(params = {"px", "w", "h", "max", "cb"}, script = "HW.detectFaces(px, w, h, max).then(cb, function(e){ cb(null); });")
  private static native void detectJS(Int32Array px, int w, int h, int max, Done cb);
  @Async private static native String detect(Int32Array px, int w, int h, int max);
  private static void detect(Int32Array px, int w, int h, int max, AsyncCallback<String> cb) { detectJS(px, w, h, max, cb::complete); }
}
