// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.view;

/**
 * Predicts where a touch or stylus gesture goes next: each pointer's last velocity (from its last two samples)
 * carried forward to the asked time, at most 50 ms ahead, as a move event. A gesture that ended predicts nothing.
 */
public final class MotionPredictor {
  private static final long MAX_HORIZON_NANOS = 50_000_000L;
  private MotionEvent mLast, mPrevious;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public MotionPredictor(a2w.Hidden hidden) { }
  public MotionPredictor(android.content.Context context) { this((a2w.Hidden) null); java.util.Objects.requireNonNull(context); }

  /** the page's touch screens and styluses */
  public boolean isPredictionAvailable(int deviceId, int source) {
    return (source & InputDevice.SOURCE_TOUCHSCREEN) == InputDevice.SOURCE_TOUCHSCREEN || (source & InputDevice.SOURCE_STYLUS) == InputDevice.SOURCE_STYLUS;
  }

  public void record(MotionEvent event) {
    if (!isPredictionAvailable(event.getDeviceId(), event.getSource())) {
      throw new IllegalArgumentException("Can only be called for touchscreen or stylus events");
    }
    int action = event.getActionMasked();
    if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) { clear(); return; }
    if (action == MotionEvent.ACTION_DOWN) clear();
    if (mPrevious != null) mPrevious.recycle();
    mPrevious = mLast;
    mLast = MotionEvent.obtain(event);
  }

  private void clear() {
    if (mLast != null) mLast.recycle();
    if (mPrevious != null) mPrevious.recycle();
    mLast = mPrevious = null;
  }

  public MotionEvent predict(long predictionTimeNanos) {
    if (mLast == null || mPrevious == null) return null;
    long t1 = mLast.getEventTimeNanos(), t0 = mPrevious.getEventTimeNanos();
    if (t1 <= t0 || predictionTimeNanos <= t1) return null;
    long ahead = Math.min(predictionTimeNanos - t1, MAX_HORIZON_NANOS);
    int n = mLast.getPointerCount();
    MotionEvent.PointerProperties[] props = new MotionEvent.PointerProperties[n];
    MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[n];
    for (int i = 0; i < n; i++) {
      props[i] = new MotionEvent.PointerProperties();
      mLast.getPointerProperties(i, props[i]);
      coords[i] = new MotionEvent.PointerCoords();
      mLast.getPointerCoords(i, coords[i]);
      int j = mPrevious.findPointerIndex(mLast.getPointerId(i));
      if (j < 0) continue;
      float vx = (mLast.getX(i) - mPrevious.getX(j)) / (t1 - t0), vy = (mLast.getY(i) - mPrevious.getY(j)) / (t1 - t0);
      coords[i].x += vx * ahead;
      coords[i].y += vy * ahead;
    }
    long time = (t1 + ahead) / 1_000_000L;
    return MotionEvent.obtain(mLast.getDownTime(), time, MotionEvent.ACTION_MOVE, n, props, coords, mLast.getMetaState(), mLast.getButtonState(),
        mLast.getXPrecision(), mLast.getYPrecision(), mLast.getDeviceId(), 0, mLast.getSource(), mLast.getFlags());
  }
}
