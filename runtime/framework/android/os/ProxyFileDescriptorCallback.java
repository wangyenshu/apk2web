// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.os;

import android.system.ErrnoException;
import android.system.OsConstants;

public abstract class ProxyFileDescriptorCallback {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public ProxyFileDescriptorCallback(a2w.Hidden hidden) { }
  public ProxyFileDescriptorCallback() { this((a2w.Hidden) null); }
  public long onGetSize() throws ErrnoException { throw new ErrnoException("onGetSize", OsConstants.EBADF); }
  public int onRead(long offset, int size, byte[] data) throws ErrnoException { throw new ErrnoException("onRead", OsConstants.EBADF); }
  public int onWrite(long offset, int size, byte[] data) throws ErrnoException { throw new ErrnoException("onWrite", OsConstants.EBADF); }
  public void onFsync() throws ErrnoException { }
  public abstract void onRelease();
}
