// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/com/android/internal/textservice/ISpellCheckerSession.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package com.android.internal.textservice;

import android.os.IBinder;
import android.os.RemoteException;
import android.view.textservice.TextInfo;
import java.util.List;
import java.util.Map;

/** @hide */
public interface ISpellCheckerSession extends android.os.IInterface {
  void onGetSuggestionsMultiple(TextInfo[] textInfos, int suggestionsLimit, boolean multipleWords) throws RemoteException;
  void onGetSentenceSuggestionsMultiple(TextInfo[] textInfos, int suggestionsLimit) throws RemoteException;
  void onCancel() throws RemoteException;
  void onClose() throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements ISpellCheckerSession {
    public static final String DESCRIPTOR = "com.android.internal.textservice.ISpellCheckerSession";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static ISpellCheckerSession asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof ISpellCheckerSession ? (ISpellCheckerSession) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
