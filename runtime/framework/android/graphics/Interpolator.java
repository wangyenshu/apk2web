// The Java side is AOSP's (frameworks/base graphics/java/android/graphics/Interpolator.java, Apache License 2.0); the
// keyframe interpolation that was Skia's SkInterpolator is written here in Java.
package android.graphics;

import android.os.SystemClock;

/**
 * Key frames of values over time, sampled with linear steps shaped by each frame's cubic blend (from the frame to the
 * next), repeated a (fractional) number of times, mirrored if asked.
 */
public class Interpolator {
  private int mValueCount, mFrameCount;
  private int[] mTimes;
  private float[] mValues;
  private float[][] mBlends;
  private float mRepeat = 1;
  private boolean mMirror;
  private static final float[] IDENTITY_BLEND = {0.33333333f, 0.33333333f, 0.66666667f, 0.66666667f};

  public Interpolator(int valueCount) { this(valueCount, 2); }
  public Interpolator(int valueCount, int frameCount) { reset(valueCount, frameCount); }

  public void reset(int valueCount) { reset(valueCount, 2); }
  public void reset(int valueCount, int frameCount) {
    mValueCount = valueCount;
    mFrameCount = frameCount;
    mTimes = new int[frameCount];
    mValues = new float[frameCount * valueCount];
    mBlends = new float[frameCount][];
    mRepeat = 1;
    mMirror = false;
  }

  public final int getKeyFrameCount() { return mFrameCount; }
  public final int getValueCount() { return mValueCount; }

  public void setKeyFrame(int index, int msec, float[] values) { setKeyFrame(index, msec, values, null); }
  public void setKeyFrame(int index, int msec, float[] values, float[] blend) {
    if (index < 0 || index >= mFrameCount) throw new IndexOutOfBoundsException();
    if (values.length < mValueCount) throw new ArrayStoreException();
    if (blend != null && blend.length < 4) throw new ArrayStoreException();
    mTimes[index] = msec;
    System.arraycopy(values, 0, mValues, index * mValueCount, mValueCount);
    mBlends[index] = blend == null ? IDENTITY_BLEND : java.util.Arrays.copyOf(blend, 4);
  }

  public void setRepeatMirror(float repeatCount, boolean mirror) {
    if (repeatCount >= 0) { mRepeat = repeatCount; mMirror = mirror; }
  }

  public enum Result {
    NORMAL,
    FREEZE_START,
    FREEZE_END
  }

  public Result timeToValues(float[] values) { return timeToValues((int) SystemClock.uptimeMillis(), values); }

  public Result timeToValues(int msec, float[] values) {
    if (values != null && values.length < mValueCount) throw new ArrayStoreException();
    if (mFrameCount <= 0) return Result.NORMAL;
    Result result = Result.NORMAL;
    int time = msec;
    if (mRepeat != 1) {
      int start = mTimes[0], total = mTimes[mFrameCount - 1] - start, offset = time - start;
      int end = (int) Math.floor(mRepeat * total);
      if (offset >= end) {
        float fraction = mRepeat - (float) Math.floor(mRepeat);
        offset = fraction == 0 && mRepeat > 0 ? total : (int) Math.floor(fraction * total);
        result = Result.FREEZE_END;
      } else if (total > 0) {
        int span = mMirror ? total * 2 : total;
        offset = ((offset % span) + span) % span;
        if (offset > total) offset = total * 2 - offset;
      }
      time = offset + start;
    }
    int index = java.util.Arrays.binarySearch(mTimes, 0, mFrameCount, time);
    boolean exact = true;
    if (index < 0) {
      index = ~index;
      if (index == 0) result = Result.FREEZE_START;
      else if (index == mFrameCount) { index -= 1; result = Result.FREEZE_END; }
      else exact = false;
    }
    if (values != null) {
      int next = index * mValueCount;
      if (exact) System.arraycopy(mValues, next, values, 0, mValueCount);
      else {
        int prevT = mTimes[index - 1], nextT = mTimes[index];
        float t = (float) (time - prevT) / (nextT - prevT);
        float[] b = mBlends[index - 1] == null ? IDENTITY_BLEND : mBlends[index - 1];
        t = unitCubic(t, b[0], b[1], b[2], b[3]);
        int prev = next - mValueCount;
        for (int i = 0; i < mValueCount; i++) values[i] = mValues[prev + i] + (mValues[next + i] - mValues[prev + i]) * t;
      }
    }
    return result;
  }

  /** the cubic from (0,0) through (bx,by), (cx,cy) to (1,1): its y where its x is the value (Skia's SkUnitCubicInterp) */
  private static float unitCubic(float value, float bx, float by, float cx, float cy) {
    if (value <= 0) return 0;
    if (value >= 1) return 1;
    double lo = 0, hi = 1, t = value;
    for (int i = 0; i < 32; i++) {
      t = (lo + hi) / 2;
      double x = cubic(t, bx, cx);
      if (Math.abs(x - value) < 1e-7) break;
      if (x < value) lo = t; else hi = t;
    }
    return (float) cubic(t, by, cy);
  }
  private static double cubic(double t, double b, double c) {
    double u = 1 - t;
    return 3 * u * u * t * b + 3 * u * t * t * c + t * t * t;
  }

  @Override protected void finalize() throws Throwable { }
}
