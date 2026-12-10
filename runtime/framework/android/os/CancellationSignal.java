package android.os;

public final class CancellationSignal {
  public interface OnCancelListener { void onCancel(); }
  private boolean mIsCanceled;
  private OnCancelListener mOnCancelListener;
  private ICancellationSignal mRemote;
  public CancellationSignal() {}
  public boolean isCanceled() { synchronized (this) { return mIsCanceled; } }
  public void throwIfCanceled() { if (isCanceled()) throw new OperationCanceledException(); }
  public void cancel() {
    OnCancelListener l;
    ICancellationSignal remote;
    synchronized (this) { if (mIsCanceled) return; mIsCanceled = true; l = mOnCancelListener; remote = mRemote; }
    if (l != null) l.onCancel();
    if (remote != null) { try { remote.cancel(); } catch (RemoteException e) { /* in-process */ } }
  }
  /** (hidden) the remote signal a cancel goes on to (cancelled at once when this one already is) */
  public void setRemote(ICancellationSignal remote) {
    synchronized (this) { if (mRemote == remote) return; mRemote = remote; if (!mIsCanceled || remote == null) return; }
    try { remote.cancel(); } catch (RemoteException e) { /* in-process */ }
  }
  /** (hidden) a transport for a signal: cancelling it cancels the signal fromTransport gives */
  public static ICancellationSignal createTransport() { return new Transport(); }
  /** (hidden) */
  public static CancellationSignal fromTransport(ICancellationSignal transport) {
    return transport instanceof Transport ? ((Transport) transport).mCancellationSignal : null;
  }
  private static final class Transport extends ICancellationSignal.Stub {
    final CancellationSignal mCancellationSignal = new CancellationSignal();
    @Override public void cancel() { mCancellationSignal.cancel(); }
  }
  public void setOnCancelListener(OnCancelListener listener) {
    synchronized (this) { if (mOnCancelListener == listener) return; mOnCancelListener = listener; if (!mIsCanceled || listener == null) return; }
    listener.onCancel();
  }
}
