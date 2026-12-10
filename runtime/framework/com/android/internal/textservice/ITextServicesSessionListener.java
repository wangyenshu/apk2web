// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/com/android/internal/textservice/ITextServicesSessionListener.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package com.android.internal.textservice;

import android.os.IBinder;
import android.os.RemoteException;
import android.view.textservice.SpellCheckerInfo;
import com.android.internal.textservice.ISpellCheckerSession;
import java.util.List;
import java.util.Map;

/** @hide */
public interface ITextServicesSessionListener extends android.os.IInterface {
  void onServiceConnected(ISpellCheckerSession spellCheckerSession) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements ITextServicesSessionListener {
    public static final String DESCRIPTOR = "com.android.internal.textservice.ITextServicesSessionListener";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static ITextServicesSessionListener asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof ITextServicesSessionListener ? (ITextServicesSessionListener) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
