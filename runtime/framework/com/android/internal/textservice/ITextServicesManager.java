// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/com/android/internal/textservice/ITextServicesManager.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package com.android.internal.textservice;

import android.content.ComponentName;
import android.os.Bundle;
import android.os.IBinder;
import android.os.RemoteException;
import android.view.textservice.SpellCheckerInfo;
import android.view.textservice.SpellCheckerSubtype;
import com.android.internal.textservice.ISpellCheckerSessionListener;
import com.android.internal.textservice.ITextServicesSessionListener;
import java.util.List;
import java.util.Map;

/** @hide */
public interface ITextServicesManager extends android.os.IInterface {
  SpellCheckerInfo getCurrentSpellChecker(int userId, String locale) throws RemoteException;
  SpellCheckerSubtype getCurrentSpellCheckerSubtype(int userId, boolean allowImplicitlySelectedSubtype) throws RemoteException;
  void getSpellCheckerService(int userId, String sciId, String locale, ITextServicesSessionListener tsListener, ISpellCheckerSessionListener scListener, Bundle bundle, int supportedAttributes) throws RemoteException;
  void finishSpellCheckerService(int userId, ISpellCheckerSessionListener listener) throws RemoteException;
  boolean isSpellCheckerEnabled(int userId) throws RemoteException;
  SpellCheckerInfo[] getEnabledSpellCheckers(int userId) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements ITextServicesManager {
    public static final String DESCRIPTOR = "com.android.internal.textservice.ITextServicesManager";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static ITextServicesManager asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof ITextServicesManager ? (ITextServicesManager) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
