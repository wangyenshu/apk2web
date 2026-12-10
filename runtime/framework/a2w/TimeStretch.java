package a2w;

/**
 * Changes the tempo of interleaved 16-bit audio and keeps its pitch, the way Sonic (the time stretcher Android's
 * audio tracks use) does: it finds the pitch period at each point, then drops a period (faster) or repeats one
 * (slower), cross-fading the two periods around the cut.
 */
public final class TimeStretch {
  private final int ch, minPeriod, maxPeriod, maxRequired, skip;
  private float tempo = 1f;
  private short[] in = new short[0], out = new short[0];
  private int inFrames, outFrames, remainingToCopy;

  public TimeStretch(int sampleRate, int channels) {
    ch = Math.max(1, channels);
    minPeriod = Math.max(2, sampleRate / 400);
    maxPeriod = Math.max(minPeriod + 1, sampleRate / 65);
    maxRequired = 2 * maxPeriod;
    skip = sampleRate > 4000 ? sampleRate / 4000 : 1;
  }
  public void setTempo(float t) { tempo = t; }
  public float tempo() { return tempo; }
  /** frames held until enough follow to find their pitch */
  public int buffered() { return inFrames; }
  public void clear() { inFrames = outFrames = remainingToCopy = 0; }

  /** takes frames in, returns the stretched frames ready so far (interleaved) */
  public short[] process(short[] data, int off, int frames) {
    grow(true, inFrames + frames);
    System.arraycopy(data, off, in, inFrames * ch, frames * ch);
    inFrames += frames;
    run();
    return take();
  }
  /** the frames still held, unstretched (the stream ends) */
  public short[] drain() {
    passThrough();
    remainingToCopy = 0;
    return take();
  }
  private void passThrough() {
    grow(false, outFrames + inFrames);
    System.arraycopy(in, 0, out, outFrames * ch, inFrames * ch);
    outFrames += inFrames;
    inFrames = 0;
  }

  private short[] take() {
    short[] r = java.util.Arrays.copyOf(out, outFrames * ch);
    outFrames = 0;
    return r;
  }
  private void grow(boolean input, int frames) {
    short[] a = input ? in : out;
    if (a.length >= frames * ch) return;
    short[] b = java.util.Arrays.copyOf(a, Math.max(frames * ch, a.length * 2));
    if (input) in = b; else out = b;
  }
  private void run() {
    if (Math.abs(tempo - 1f) < 1e-4f) { passThrough(); return; }   // nothing to stretch
    int pos = 0;
    while (pos + maxRequired <= inFrames) {
      if (remainingToCopy > 0) {
        int n = Math.min(maxRequired, remainingToCopy);
        copy(pos, n);
        remainingToCopy -= n;
        pos += n;
      } else {
        int period = findPeriod(pos);
        if (tempo > 1f) pos += period + skipPeriod(pos, period);
        else pos += insertPeriod(pos, period);
      }
    }
    System.arraycopy(in, pos * ch, in, 0, (inFrames - pos) * ch);
    inFrames -= pos;
  }
  private void copy(int pos, int n) {
    grow(false, outFrames + n);
    System.arraycopy(in, pos * ch, out, outFrames * ch, n * ch);
    outFrames += n;
  }
  /** a period cross-faded into the next one, which is dropped */
  private int skipPeriod(int pos, int period) {
    int n;
    if (tempo >= 2f) n = (int) (period / (tempo - 1f));
    else { n = period; remainingToCopy = (int) (period * (2f - tempo) / (tempo - 1f)); }
    n = Math.max(1, Math.min(period, n));
    grow(false, outFrames + n);
    overlapAdd(n, outFrames, pos, pos + period);
    outFrames += n;
    return n;
  }
  /** a period played, then played again cross-faded from the next */
  private int insertPeriod(int pos, int period) {
    int n;
    if (tempo < 0.5f) n = (int) (period * tempo / (1f - tempo));
    else { n = period; remainingToCopy = (int) (period * (2f * tempo - 1f) / (1f - tempo)); }
    n = Math.max(1, Math.min(period, n));
    grow(false, outFrames + period + n);
    System.arraycopy(in, pos * ch, out, outFrames * ch, period * ch);
    overlapAdd(n, outFrames + period, pos + period, pos);
    outFrames += period + n;
    return n;
  }
  private void overlapAdd(int n, int outPos, int downPos, int upPos) {
    for (int i = 0; i < n; i++) {
      for (int c = 0; c < ch; c++) {
        int down = in[(downPos + i) * ch + c], up = in[(upPos + i) * ch + c];
        out[(outPos + i) * ch + c] = (short) ((down * (n - i) + up * i) / n);
      }
    }
  }
  private int mono(int frame) {
    int s = 0;
    for (int c = 0; c < ch; c++) s += in[frame * ch + c];
    return s / ch;
  }
  /** the period (in frames) that best repeats at pos: least mean difference, coarse then refined */
  private int findPeriod(int pos) {
    int best = minPeriod;
    long bestDiff = Long.MAX_VALUE;
    for (int p = minPeriod; p <= maxPeriod; p += skip) {
      long diff = 0;
      for (int i = 0; i < p; i += skip) diff += Math.abs(mono(pos + i) - mono(pos + i + p));
      if (diff * best < bestDiff * p) { bestDiff = diff; best = p; }
    }
    if (skip == 1) return best;
    int lo = Math.max(minPeriod, best - skip), hi = Math.min(maxPeriod, best + skip);
    bestDiff = Long.MAX_VALUE;
    int refined = best;
    for (int p = lo; p <= hi; p++) {
      long diff = 0;
      for (int i = 0; i < p; i++) diff += Math.abs(mono(pos + i) - mono(pos + i + p));
      if (diff * refined < bestDiff * p) { bestDiff = diff; refined = p; }
    }
    return refined;
  }
}
