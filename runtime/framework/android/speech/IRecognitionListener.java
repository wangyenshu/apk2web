// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/android/speech/IRecognitionListener.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.speech;

import android.os.Bundle;
import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IRecognitionListener extends android.os.IInterface {
  void onReadyForSpeech(Bundle params) throws RemoteException;
  void onBeginningOfSpeech() throws RemoteException;
  void onRmsChanged(float rmsdB) throws RemoteException;
  void onBufferReceived(byte[] buffer) throws RemoteException;
  void onEndOfSpeech() throws RemoteException;
  void onError(int error) throws RemoteException;
  void onResults(Bundle results) throws RemoteException;
  void onPartialResults(Bundle results) throws RemoteException;
  void onSegmentResults(Bundle results) throws RemoteException;
  void onEndOfSegmentedSession() throws RemoteException;
  void onLanguageDetection(Bundle results) throws RemoteException;
  void onEvent(int eventType, Bundle params) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IRecognitionListener {
    public static final String DESCRIPTOR = "android.speech.IRecognitionListener";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IRecognitionListener asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IRecognitionListener ? (IRecognitionListener) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
