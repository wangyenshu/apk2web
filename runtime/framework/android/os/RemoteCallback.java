package android.os;

/**
 * The hidden android.os.RemoteCallback: a result Bundle handed to a listener, on its handler when it has one.
 * @hide
 */
public final class RemoteCallback {
  public interface OnResultListener {
    void onResult(Bundle result);
  }

  private final OnResultListener mListener;
  private final Handler mHandler;

  public RemoteCallback(OnResultListener listener) { this(listener, null); }
  public RemoteCallback(OnResultListener listener, Handler handler) {
    if (listener == null) throw new NullPointerException("listener cannot be null");
    mListener = listener;
    mHandler = handler;
  }

  public void sendResult(final Bundle result) {
    if (mHandler != null) mHandler.post(() -> mListener.onResult(result));
    else mListener.onResult(result);
  }
}
