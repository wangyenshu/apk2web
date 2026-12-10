package a2w;

import android.content.AttributionSource;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.ResolveInfo;
import android.os.Binder;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.RemoteException;
import android.speech.IModelDownloadListener;
import android.speech.IRecognitionListener;
import android.speech.IRecognitionService;
import android.speech.IRecognitionServiceManager;
import android.speech.IRecognitionServiceManagerCallback;
import android.speech.IRecognitionSupportCallback;
import android.speech.RecognitionService;
import android.speech.SpeechRecognizer;
import android.util.Log;

/**
 * (not API) The speech recognition manager (SpeechRecognitionManagerServiceImpl and RemoteSpeechRecognitionService
 * for the app): a session's service is the component the recognizer names (the app's RecognitionService, bound as the
 * system binds it) or, by default (Settings.Secure voice_recognition_service unset), the browser's recognizer
 * ({@link WebSpeech}). The client gets a proxy that unbinds the service when the recognizer shuts down. There is no
 * on-device recognizer (config_defaultOnDeviceSpeechRecognitionService is empty).
 */
public final class RecognitionManager extends IRecognitionServiceManager.Stub {
  private static final String TAG = "SpeechRecognitionManager";
  private static RecognitionManager sInstance;
  public static synchronized RecognitionManager get() {
    if (sInstance == null) sInstance = new RecognitionManager();
    return sInstance;
  }
  private RecognitionManager() {}

  private static Context ctx() { return ActivityThread.baseContext(); }
  private static Handler main() { return new Handler(Looper.getMainLooper()); }

  private ComponentName mTemporary;

  @Override public void createSession(ComponentName componentName, IBinder clientToken, boolean onDevice,
      IRecognitionServiceManagerCallback callback) {
    ComponentName c = mTemporary != null ? mTemporary : componentName;
    if (onDevice || c == null) {
      respondError(callback, SpeechRecognizer.ERROR_CLIENT);
      return;
    }
    if (WebSpeech.COMPONENT.equals(c)) {
      if (!WebSpeech.available()) {
        respondError(callback, SpeechRecognizer.ERROR_CLIENT);
        return;
      }
      try { callback.onSuccess(WebSpeech.get()); } catch (RemoteException e) { Log.w(TAG, "createSession", e); }
      return;
    }
    ResolveInfo ri = ctx().getPackageManager().resolveService(new Intent(RecognitionService.SERVICE_INTERFACE).setComponent(c), 0);
    if (ri == null || ri.serviceInfo == null) {
      Log.w(TAG, "No recognition service " + c.flattenToShortString());
      respondError(callback, SpeechRecognizer.ERROR_CLIENT);
      return;
    }
    final Session s = new Session(c);
    s.conn = new ServiceConnection() {
      @Override public void onServiceConnected(ComponentName name, IBinder b) {
        s.service = IRecognitionService.Stub.asInterface(b);
        try { callback.onSuccess(s); } catch (RemoteException e) { Log.w(TAG, "createSession", e); }
      }
      @Override public void onServiceDisconnected(ComponentName name) { s.service = null; }
      @Override public void onNullBinding(ComponentName name) {
        respondError(callback, SpeechRecognizer.ERROR_CLIENT);
        s.unbind();
      }
    };
    Intent intent = new Intent(RecognitionService.SERVICE_INTERFACE).setComponent(c);
    Binder.a2w$asSystem(() -> ActivityThread.bindService(ctx(), intent, s.conn));
  }

  @Override public void setTemporaryComponent(ComponentName componentName) {
    ctx().enforceCallingOrSelfPermission("android.permission.MANAGE_SPEECH_RECOGNITION", "setTemporaryComponent");
    mTemporary = componentName;
  }

  private static void respondError(IRecognitionServiceManagerCallback callback, int error) {
    try { callback.onError(error); } catch (RemoteException e) { Log.w(TAG, "createSession", e); }
  }

  /** a client's session with a bound service: calls go through; shutting down unbinds */
  static final class Session extends IRecognitionService.Stub {
    final ComponentName component;
    ServiceConnection conn;
    IRecognitionService service;
    Session(ComponentName component) { this.component = component; }

    private IRecognitionService s() throws RemoteException {
      IRecognitionService r = service;
      if (r == null) throw new android.os.DeadObjectException("The recognition service is gone");
      return r;
    }
    @Override public void startListening(Intent intent, IRecognitionListener listener, AttributionSource attributionSource) throws RemoteException {
      s().startListening(intent, listener, attributionSource);
    }
    @Override public void stopListening(IRecognitionListener listener) throws RemoteException { s().stopListening(listener); }
    @Override public void cancel(IRecognitionListener listener, boolean isShutdown) throws RemoteException {
      IRecognitionService r = service;
      if (r != null) r.cancel(listener, isShutdown);
      if (isShutdown) main().post(this::unbind);   // (after the service's cancel, which it runs on its handler)
    }
    @Override public void checkRecognitionSupport(Intent intent, AttributionSource attributionSource, IRecognitionSupportCallback callback) throws RemoteException {
      s().checkRecognitionSupport(intent, attributionSource, callback);
    }
    @Override public void triggerModelDownload(Intent intent, AttributionSource attributionSource, IModelDownloadListener listener) throws RemoteException {
      s().triggerModelDownload(intent, attributionSource, listener);
    }
    void unbind() {
      if (conn != null) ActivityThread.unbindService(conn);
      conn = null;
      service = null;
    }
  }
}
