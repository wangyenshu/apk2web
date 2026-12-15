// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.view;

/**
 * An input queue native code reads (AInputQueue): the window of a native activity sends it its events, which the
 * runtime's libandroid (native/libandroid) holds until native code gets them; finishing one tells its sender whether
 * it was handled.
 */
public final class InputQueue {
  private int mPtr;
  private int mSeq;
  private final android.util.SparseArray<Object[]> mActive = new android.util.SparseArray<>();
  private static final java.util.HashMap<Integer, InputQueue> QUEUES = new java.util.HashMap<>();

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public InputQueue(a2w.Hidden hidden) { this(); }
  /** @hide a queue in libandroid (none when the page has no libandroid: its events are not handled) */
  public InputQueue() {
    mPtr = a2w.Jni.androidLoaded() ? a2w.Jni.sym("a2w_iq_new", null) : 0;
    if (mPtr != 0) QUEUES.put(mPtr, this);
  }
  /** @hide */
  public void dispose() {
    if (mPtr == 0) return;
    QUEUES.remove(mPtr);
    a2w.Jni.sym("a2w_iq_dispose", null, mPtr);
    mPtr = 0;
    // (events native code still had are not handled)
    for (int i = 0; i < mActive.size(); i++) finished(mActive.valueAt(i), false);
    mActive.clear();
  }
  /** @hide the AInputQueue */
  public long getNativePtr() { return mPtr & 0xffffffffL; }
  /** @hide an event for native code; the callback hears, on the main thread, whether it was handled */
  public void sendInputEvent(InputEvent e, Object token, boolean predispatch, FinishedInputEventCallback callback) {
    int seq = ++mSeq & 0x7fffffff;
    Object[] active = {token, callback};
    mActive.put(seq, active);
    if (mPtr == 0 || a2w.Jni.sym("a2w_iq_send", null, mPtr, seq, a2w.NativeBridge.pack(e)) == 0) finishInputEvent(seq, false);
  }
  /** libandroid: native code finished an event (AInputQueue_finishEvent) */
  public static void a2w$finished(int ptr, int seq, boolean handled) {
    InputQueue q = QUEUES.get(ptr);
    if (q != null) q.finishInputEvent(seq, handled);
  }
  private void finishInputEvent(int seq, boolean handled) {
    Object[] a = mActive.get(seq);
    if (a == null) return;
    mActive.remove(seq);
    finished(a, handled);
  }
  private static void finished(Object[] a, boolean handled) {
    FinishedInputEventCallback cb = (FinishedInputEventCallback) a[1];
    if (cb != null) a2w.ViewRoot.mainHandler().post(() -> cb.onFinishedInputEvent(a[0], handled));
  }
  protected void finalize() throws java.lang.Throwable { super.finalize(); }

  /** @hide */
  public interface FinishedInputEventCallback {
    void onFinishedInputEvent(Object token, boolean handled);
  }
  public interface Callback {
    void onInputQueueCreated(android.view.InputQueue p0);
    void onInputQueueDestroyed(android.view.InputQueue p0);
  }
}
