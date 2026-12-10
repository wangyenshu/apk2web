// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in, as AOSP's VoiceInteractionService
// (frameworks/base, Apache License 2.0) without its hotword, visual query and keyphrase model machinery: the page
// has no sound trigger hardware, so an always-on hotword detector reports the hardware unavailable.
package android.service.voice;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.RemoteException;
import android.provider.Settings;
import android.util.ArraySet;
import android.util.Log;
import com.android.internal.app.IVoiceActionCheckCallback;
import com.android.internal.app.IVoiceInteractionManagerService;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Top-level service of the current global voice interactor, which is providing support for hotwording, the back-end
 * of a VoiceInteractor, etc. The system (a2w.Voice) keeps it bound while it is the user's digital assistant.
 */
public class VoiceInteractionService extends android.app.Service {
  static final String TAG = VoiceInteractionService.class.getSimpleName();

  /** The Intent that must be declared as handled by the service. */
  public static final String SERVICE_INTERFACE = "android.service.voice.VoiceInteractionService";
  /** Name under which a VoiceInteractionService component publishes information about itself. */
  public static final String SERVICE_META_DATA = "android.voice_interaction";

  IVoiceInteractionManagerService mSystemService;
  private final Object mLock = new Object();

  private static void post(Runnable r) {
    Handler h = new Handler(Looper.getMainLooper());
    if (Looper.myLooper() == Looper.getMainLooper()) r.run(); else h.post(r);
  }

  IVoiceInteractionService mInterface = new IVoiceInteractionService.Stub() {
    @Override public void ready() { post(VoiceInteractionService.this::onReady); }
    @Override public void shutdown() { post(VoiceInteractionService.this::onShutdown); }
    @Override public void soundModelsChanged() { /* no sound models on the page */ }
    @Override public void launchVoiceAssistFromKeyguard() { post(VoiceInteractionService.this::onLaunchVoiceAssistFromKeyguard); }
    @Override public void getActiveServiceSupportedActions(List<String> voiceActions, IVoiceActionCheckCallback callback) {
      post(() -> onHandleVoiceActionCheck(voiceActions, callback));
    }
    @Override public void prepareToShowSession(Bundle args, int flags) { post(() -> onPrepareToShowSession(args, flags)); }
    @Override public void showSessionFailed(Bundle args) { post(() -> onShowSessionFailed(args)); }
    @Override public void detectorRemoteExceptionOccurred(IBinder token, int detectorType) { Log.d(TAG, "detectorRemoteExceptionOccurred"); }
  };

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public VoiceInteractionService(a2w.Hidden hidden) { super(); }
  public VoiceInteractionService() { super(); }

  /** Called when a user has activated an affordance to launch voice assist from the Keyguard. */
  public void onLaunchVoiceAssistFromKeyguard() { }

  /** Check whether the given service component is the currently active VoiceInteractionService. */
  public static boolean isActiveService(Context context, ComponentName service) {
    String cur = Settings.Secure.getString(context.getContentResolver(), Settings.Secure.VOICE_INTERACTION_SERVICE);
    if (cur == null || cur.isEmpty()) return false;
    ComponentName curComp = ComponentName.unflattenFromString(cur);
    if (curComp == null) return false;
    return curComp.equals(service);
  }

  /** Set contextual options you would always like to have disabled when a session is shown. */
  public void setDisabledShowContext(int flags) {
    try { if (mSystemService != null) mSystemService.setDisabledShowContext(flags); } catch (RemoteException e) { /* in-process */ }
  }

  /** Return the value set by setDisabledShowContext. */
  public int getDisabledShowContext() {
    try { return mSystemService == null ? 0 : mSystemService.getDisabledShowContext(); } catch (RemoteException e) { return 0; }
  }

  /** Request that the associated VoiceInteractionSession be shown to the user, starting it if necessary. */
  public void showSession(Bundle args, int flags) {
    if (mSystemService == null) throw new IllegalStateException("Not available until onReady() is called");
    try { mSystemService.showSession(args, flags, getAttributionTag()); } catch (RemoteException e) { /* in-process */ }
  }

  /** @deprecated Use showSession(Bundle, int): the session shown without flags. */
  @Deprecated public void startSession(Bundle args) { showSession(args, 0); }

  /** Request to query for what extended voice actions this service supports. */
  public Set<String> onGetSupportedVoiceActions(Set<String> voiceActions) { return Collections.emptySet(); }

  @Override public IBinder onBind(Intent intent) {
    if (SERVICE_INTERFACE.equals(intent.getAction())) return mInterface.asBinder();
    return null;
  }

  /** Called during service initialization to tell you when the system is ready to receive interaction from it. */
  public void onReady() {
    mSystemService = a2w.Voice.manager();
    Objects.requireNonNull(mSystemService);
  }

  /** Called during service de-initialization to tell you when the system is shutting the service down. */
  public void onShutdown() { }

  /** Notify the interactor when the system prepares to show session. */
  public void onPrepareToShowSession(Bundle args, int flags) { }

  /** Called when the show session failed. */
  public void onShowSessionFailed(Bundle args) { }

  private void onHandleVoiceActionCheck(List<String> voiceActions, IVoiceActionCheckCallback callback) {
    if (callback == null) return;
    try {
      ArraySet<String> voiceActionsSet = new ArraySet<>(voiceActions);
      ArraySet<String> resultSet = new ArraySet<>(onGetSupportedVoiceActions(voiceActions == null ? new ArraySet<>() : voiceActionsSet));
      callback.onComplete(new ArrayList<>(resultSet));
    } catch (RemoteException e) { /* in-process */ }
  }

  /**
   * Creates an AlwaysOnHotwordDetector for the given keyphrase and locale. The page has no sound trigger module: the
   * detector reports STATE_HARDWARE_UNAVAILABLE.
   *
   * @deprecated Use the executor variant.
   */
  @Deprecated
  public final AlwaysOnHotwordDetector createAlwaysOnHotwordDetector(String keyphrase, Locale locale, AlwaysOnHotwordDetector.Callback callback) {
    Objects.requireNonNull(keyphrase);
    Objects.requireNonNull(locale);
    Objects.requireNonNull(callback);
    if (mSystemService == null) throw new IllegalStateException("Not available until onReady() is called");
    AlwaysOnHotwordDetector d = new AlwaysOnHotwordDetector((a2w.Hidden) null);
    new Handler(Looper.getMainLooper()).post(() -> callback.onAvailabilityChanged(AlwaysOnHotwordDetector.STATE_HARDWARE_UNAVAILABLE));
    return d;
  }

  /** Provide hints to be reflected in the system UI. */
  public final void setUiHints(Bundle hints) {
    Objects.requireNonNull(hints);
    try { if (mSystemService != null) mSystemService.setUiHints(hints); } catch (RemoteException e) { /* in-process */ }
  }

  @Override protected void dump(a2w.jdk.FileDescriptor fd, java.io.PrintWriter pw, String[] args) {
    pw.println("VOICE INTERACTION");
    pw.println("  mSystemService=" + mSystemService);
  }
}
