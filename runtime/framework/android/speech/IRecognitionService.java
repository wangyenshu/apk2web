// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/android/speech/IRecognitionService.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.speech;

import android.content.AttributionSource;
import android.content.Intent;
import android.os.Bundle;
import android.os.IBinder;
import android.os.RemoteException;
import android.speech.IModelDownloadListener;
import android.speech.IRecognitionListener;
import android.speech.IRecognitionSupportCallback;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IRecognitionService extends android.os.IInterface {
  void startListening(Intent recognizerIntent, IRecognitionListener listener, AttributionSource attributionSource) throws RemoteException;
  void stopListening(IRecognitionListener listener) throws RemoteException;
  void cancel(IRecognitionListener listener, boolean isShutdown) throws RemoteException;
  void checkRecognitionSupport(Intent recognizerIntent, AttributionSource attributionSource, IRecognitionSupportCallback listener) throws RemoteException;
  void triggerModelDownload(Intent recognizerIntent, AttributionSource attributionSource, IModelDownloadListener listener) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IRecognitionService {
    public static final String DESCRIPTOR = "android.speech.IRecognitionService";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IRecognitionService asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IRecognitionService ? (IRecognitionService) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
