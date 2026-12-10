// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/com/android/internal/textservice/ISpellCheckerService.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package com.android.internal.textservice;

import android.os.Bundle;
import android.os.IBinder;
import android.os.RemoteException;
import com.android.internal.textservice.ISpellCheckerServiceCallback;
import com.android.internal.textservice.ISpellCheckerSession;
import com.android.internal.textservice.ISpellCheckerSessionListener;
import java.util.List;
import java.util.Map;

/** @hide */
public interface ISpellCheckerService extends android.os.IInterface {
  void getISpellCheckerSession(String locale, ISpellCheckerSessionListener listener, Bundle bundle, int supportedAttributes, ISpellCheckerServiceCallback callback) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements ISpellCheckerService {
    public static final String DESCRIPTOR = "com.android.internal.textservice.ISpellCheckerService";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static ISpellCheckerService asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof ISpellCheckerService ? (ISpellCheckerService) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
