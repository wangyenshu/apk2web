// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/com/android/internal/textservice/ISpellCheckerSessionListener.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package com.android.internal.textservice;

import android.os.IBinder;
import android.os.RemoteException;
import android.view.textservice.SentenceSuggestionsInfo;
import android.view.textservice.SuggestionsInfo;
import java.util.List;
import java.util.Map;

/** @hide */
public interface ISpellCheckerSessionListener extends android.os.IInterface {
  void onGetSuggestions(SuggestionsInfo[] results) throws RemoteException;
  void onGetSentenceSuggestions(SentenceSuggestionsInfo[] result) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements ISpellCheckerSessionListener {
    public static final String DESCRIPTOR = "com.android.internal.textservice.ISpellCheckerSessionListener";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static ISpellCheckerSessionListener asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof ISpellCheckerSessionListener ? (ISpellCheckerSessionListener) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
