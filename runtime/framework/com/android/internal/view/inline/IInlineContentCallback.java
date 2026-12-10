// Ported from AOSP platform/frameworks/base@cc8bb19595c6 IInlineContentCallback.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package com.android.internal.view.inline;

import android.os.IBinder;
import android.os.RemoteException;
import android.view.SurfaceControlViewHost;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IInlineContentCallback extends android.os.IInterface {
  void onContent(SurfaceControlViewHost.SurfacePackage content, int width, int height) throws RemoteException;
  void onClick() throws RemoteException;
  void onLongClick() throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IInlineContentCallback {
    public static final String DESCRIPTOR = "com.android.internal.view.inline.IInlineContentCallback";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IInlineContentCallback asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IInlineContentCallback ? (IInlineContentCallback) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
