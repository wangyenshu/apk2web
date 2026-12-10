// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/android/speech/tts/ITextToSpeechService.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.speech.tts;

import android.net.Uri;
import android.os.Bundle;
import android.os.IBinder;
import android.os.ParcelFileDescriptor;
import android.os.RemoteException;
import android.speech.tts.ITextToSpeechCallback;
import android.speech.tts.Voice;
import java.util.List;
import java.util.Map;

/** @hide */
public interface ITextToSpeechService extends android.os.IInterface {
  int speak(IBinder callingInstance, CharSequence text, int queueMode, Bundle params, String utteranceId) throws RemoteException;
  int synthesizeToFileDescriptor(IBinder callingInstance, CharSequence text, ParcelFileDescriptor fileDescriptor, Bundle params, String utteranceId) throws RemoteException;
  int playAudio(IBinder callingInstance, Uri audioUri, int queueMode, Bundle params, String utteranceId) throws RemoteException;
  int playSilence(IBinder callingInstance, long duration, int queueMode, String utteranceId) throws RemoteException;
  boolean isSpeaking() throws RemoteException;
  int stop(IBinder callingInstance) throws RemoteException;
  String[] getLanguage() throws RemoteException;
  String[] getClientDefaultLanguage() throws RemoteException;
  int isLanguageAvailable(String lang, String country, String variant) throws RemoteException;
  String[] getFeaturesForLanguage(String lang, String country, String variant) throws RemoteException;
  int loadLanguage(IBinder caller, String lang, String country, String variant) throws RemoteException;
  void setCallback(IBinder caller, ITextToSpeechCallback cb) throws RemoteException;
  List<Voice> getVoices() throws RemoteException;
  int loadVoice(IBinder caller, String voiceName) throws RemoteException;
  String getDefaultVoiceNameFor(String lang, String country, String variant) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements ITextToSpeechService {
    public static final String DESCRIPTOR = "android.speech.tts.ITextToSpeechService";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static ITextToSpeechService asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof ITextToSpeechService ? (ITextToSpeechService) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
