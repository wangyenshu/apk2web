// Ported from AOSP platform/frameworks/base@cc8bb19595c6 IInlineContentProvider.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package com.android.internal.view.inline;

import android.os.IBinder;
import android.os.RemoteException;
import com.android.internal.view.inline.IInlineContentCallback;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IInlineContentProvider extends android.os.IInterface {
  void provideContent(int width, int height, IInlineContentCallback callback) throws RemoteException;
  void requestSurfacePackage() throws RemoteException;
  void onSurfacePackageReleased() throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IInlineContentProvider {
    public static final String DESCRIPTOR = "com.android.internal.view.inline.IInlineContentProvider";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IInlineContentProvider asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IInlineContentProvider ? (IInlineContentProvider) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
