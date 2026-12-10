package android.os;

import android.util.AndroidException;

/** RemoteException, as AOSP's: a failed binder call, and its rethrowing as a RuntimeException. */
public class RemoteException extends AndroidException {
  public RemoteException() {}
  public RemoteException(String m) { super(m); }
  /** @hide */
  public RemoteException(Throwable cause) { super(cause == null ? null : cause.getMessage(), cause); }
  public RuntimeException rethrowAsRuntimeException() { throw new RuntimeException(this); }
  /** a call to the system server failed: the system is gone (DeadSystemException), or the RuntimeException of this */
  public RuntimeException rethrowFromSystemServer() {
    if (this instanceof DeadObjectException) throw new RuntimeException(new DeadSystemException());
    throw new RuntimeException(this);
  }
}
