// Ported from AOSP platform/frameworks/base@cc8bb19595c6 ITransportStatusCallback.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package com.android.internal.backup;

import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface ITransportStatusCallback extends android.os.IInterface {
  void onOperationCompleteWithStatus(int status) throws RemoteException;
  void onOperationComplete() throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements ITransportStatusCallback {
    public static final String DESCRIPTOR = "com.android.internal.backup.ITransportStatusCallback";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static ITransportStatusCallback asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof ITransportStatusCallback ? (ITransportStatusCallback) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
