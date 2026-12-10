// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/com/android/internal/os/IResultReceiver.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package com.android.internal.os;

import android.os.Bundle;
import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IResultReceiver extends android.os.IInterface {
  void send(int resultCode, Bundle resultData) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IResultReceiver {
    public static final String DESCRIPTOR = "com.android.internal.os.IResultReceiver";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IResultReceiver asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IResultReceiver ? (IResultReceiver) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
