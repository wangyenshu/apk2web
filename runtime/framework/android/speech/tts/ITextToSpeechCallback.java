// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/android/speech/tts/ITextToSpeechCallback.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.speech.tts;

import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface ITextToSpeechCallback extends android.os.IInterface {
  void onStart(String utteranceId) throws RemoteException;
  void onSuccess(String utteranceId) throws RemoteException;
  void onStop(String utteranceId, boolean isStarted) throws RemoteException;
  void onError(String utteranceId, int errorCode) throws RemoteException;
  void onBeginSynthesis(String utteranceId, int sampleRateInHz, int audioFormat, int channelCount) throws RemoteException;
  void onAudioAvailable(String utteranceId, byte[] audio) throws RemoteException;
  void onRangeStart(String utteranceId, int start, int end, int frame) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements ITextToSpeechCallback {
    public static final String DESCRIPTOR = "android.speech.tts.ITextToSpeechCallback";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static ITextToSpeechCallback asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof ITextToSpeechCallback ? (ITextToSpeechCallback) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
