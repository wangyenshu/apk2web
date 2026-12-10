package android.graphics;

/** dashes for strokes: on/off lengths (an even count, at least two) from the phase (canvas setLineDash) */
public class DashPathEffect extends PathEffect {
  final float[] intervals;
  final float phase;
  public DashPathEffect(float[] intervals, float phase) {
    if (intervals.length < 2) throw new ArrayIndexOutOfBoundsException();
    this.intervals = intervals.clone();
    this.phase = phase;
  }

  /** drawn as the canvas's line dash; within another effect (or getFillPath) the dashes are made here */
  @Override boolean geometric() { return false; }

  @Override Path apply(Path src, boolean[] fill) {
    int n = intervals.length & ~1;
    float total = 0;
    for (int i = 0; i < n; i++) total += Math.max(0, intervals[i]);
    if (total <= 0) return null;
    Path out = new Path();
    for (Poly c : polys(src)) {
      float len = c.length();
      // the phase is where along the intervals the contour starts
      float start = phase % total;
      if (start < 0) start += total;
      int idx = 0;
      while (start >= Math.max(0, intervals[idx])) { start -= Math.max(0, intervals[idx]); idx = (idx + 1) % n; }
      float d = -start;
      while (d < len) {
        float iv = Math.max(0, intervals[idx]);
        if (idx % 2 == 0 && iv > 0) c.segment(d, d + iv, out);
        d += iv;
        idx = (idx + 1) % n;
      }
    }
    return out;
  }
}
