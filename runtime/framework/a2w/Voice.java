package a2w;

import android.app.Activity;
import android.app.assist.AssistContent;
import android.app.assist.AssistStructure;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.os.Binder;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.RemoteCallback;
import android.os.RemoteException;
import android.provider.Settings;
import android.service.voice.IVoiceInteractionService;
import android.service.voice.IVoiceInteractionSession;
import android.service.voice.IVoiceInteractionSessionService;
import android.service.voice.VoiceInteractionService;
import android.service.voice.VoiceInteractionServiceInfo;
import android.service.voice.VoiceInteractionSession;
import android.util.Log;
import com.android.internal.app.IVoiceInteractionManagerService;
import com.android.internal.app.IVoiceInteractionSessionShowCallback;
import com.android.internal.app.IVoiceInteractor;
import java.util.ArrayList;
import java.util.List;

/**
 * (not API) The voice interaction manager service's part for the app's own digital assistant. The app's voice
 * interaction services (BIND_VOICE_INTERACTION, their {@code voice-interaction-service} meta-data read into AOSP's
 * VoiceInteractionServiceInfo) are picked in Settings' "Assist & voice input" screen (ACTION_VOICE_INPUT_SETTINGS);
 * the choice is the secure settings voice_interaction_service and assistant, as on a device, and the assistant role.
 * The active service is bound and told it is ready. Showing a session binds its session service, which makes the
 * session; it gets the show arguments and, with SHOW_WITH_ASSIST, the top activity's assist data, structure and
 * content (its onProvideAssistData and onProvideAssistContent), with SHOW_WITH_SCREENSHOT the screen. Its window is
 * a TYPE_VOICE_INTERACTION window over the apps. The session starts voice activities with its interactor (they are
 * voice interaction roots) and serves local voice interactions of activities.
 */
public final class Voice {
  private Voice() {}
  static final String TAG = "VoiceInteractionManager";
  static final String ASSISTANT = "assistant";

  private static Handler main() { return new Handler(Looper.getMainLooper()); }
  private static Context ctx() { return ActivityThread.baseContext(); }

  // ---------------------------------------------------------------- the services and the active one

  /** the app's voice interaction services that require BIND_VOICE_INTERACTION */
  public static List<ResolveInfo> services() {
    List<ResolveInfo> out = new ArrayList<>();
    Context c = ctx();
    if (c == null) return out;
    for (ResolveInfo ri : c.getPackageManager().queryIntentServices(new Intent(VoiceInteractionService.SERVICE_INTERFACE), PackageManager.GET_META_DATA)) {
      if (ri.serviceInfo == null) continue;
      if (!android.Manifest.permission.BIND_VOICE_INTERACTION.equals(ri.serviceInfo.permission)) {
        Log.w(TAG, "Skipping voice interaction service " + ri.serviceInfo.name + ": it does not require " + android.Manifest.permission.BIND_VOICE_INTERACTION);
        continue;
      }
      out.add(ri);
    }
    return out;
  }
  static VoiceInteractionServiceInfo info(ComponentName cn) {
    for (ResolveInfo ri : services()) {
      if (cn.equals(new ComponentName(ri.serviceInfo.packageName, ri.serviceInfo.name))) {
        VoiceInteractionServiceInfo i = new VoiceInteractionServiceInfo(ctx().getPackageManager(), ri.serviceInfo);
        if (i.getParseError() != null) { Log.w(TAG, "Bad voice interaction service " + cn.flattenToShortString() + ": " + i.getParseError()); return null; }
        return i;
      }
    }
    return null;
  }
  /** VOICE_INTERACTION_SERVICE when it names one of the app's services */
  public static ComponentName active() {
    Context c = ctx();
    if (c == null) return null;
    String v = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.VOICE_INTERACTION_SERVICE);
    ComponentName cn = v == null || v.isEmpty() ? null : ComponentName.unflattenFromString(v);
    if (cn == null) return null;
    for (ResolveInfo ri : services()) if (cn.equals(new ComponentName(ri.serviceInfo.packageName, ri.serviceInfo.name))) return cn;
    return null;
  }
  public static boolean assistantHeld() { return active() != null; }
  static void setActive(ComponentName cn) {
    VoiceInteractionServiceInfo i = cn == null ? null : info(cn);
    Settings.runAsSystem(() -> {
      Settings.Secure.putString(ctx().getContentResolver(), Settings.Secure.VOICE_INTERACTION_SERVICE, cn == null ? "" : cn.flattenToString());
      Settings.Secure.putString(ctx().getContentResolver(), ASSISTANT, cn == null ? "" : cn.flattenToString());
      Settings.Secure.putString(ctx().getContentResolver(), Settings.Secure.VOICE_RECOGNITION_SERVICE,
          i == null || i.getRecognitionService() == null ? "" : new ComponentName(cn.getPackageName(), i.getRecognitionService()).flattenToString());
    });
    sync();
  }

  // ---------------------------------------------------------------- the bound service

  static final class Bound {
    final ComponentName component;
    final VoiceInteractionServiceInfo info;
    ServiceConnection conn;
    IVoiceInteractionService service;
    Bound(ComponentName c, VoiceInteractionServiceInfo i) { component = c; info = i; }
  }
  static Bound bound;
  static int disabledShowContext;
  static Bundle uiHints;

  /** binds the active service (the app's start: the one the user picked before), unbinding one no longer active */
  public static void sync() {
    if (Looper.myLooper() != Looper.getMainLooper()) { main().post(Voice::sync); return; }
    ComponentName want = active();
    Bound b = bound;
    if (b != null && !b.component.equals(want)) {
      endSession();
      try { if (b.service != null) b.service.shutdown(); } catch (RemoteException e) { /* in-process */ }
      ActivityThread.unbindService(b.conn);
      bound = null;
    }
    if (want == null || bound != null) return;
    VoiceInteractionServiceInfo info = info(want);
    if (info == null) return;
    final Bound nb = new Bound(want, info);
    bound = nb;
    nb.conn = new ServiceConnection() {
      @Override public void onServiceConnected(ComponentName name, IBinder binder) {
        if (bound != nb) return;
        nb.service = IVoiceInteractionService.Stub.asInterface(binder);
        if (nb.service == null) { Log.w(TAG, "Voice interaction service " + name.flattenToShortString() + " gave no interface"); return; }
        Log.i(TAG, "Bound voice interaction service " + name.flattenToShortString());
        try { nb.service.ready(); } catch (RemoteException e) { /* in-process */ }
      }
      @Override public void onServiceDisconnected(ComponentName name) { }
    };
    ActivityThread.bindService(ctx(), new Intent(VoiceInteractionService.SERVICE_INTERFACE).setComponent(want), nb.conn);
  }

  // ---------------------------------------------------------------- sessions

  static final class Session {
    final IBinder token = new Binder();
    ServiceConnection conn;
    IVoiceInteractionSessionService sessionService;
    IVoiceInteractionSession session;
    IVoiceInteractor interactor;
    Bundle args;
    int flags;
    Activity localFor;
    boolean shown;
  }
  static Session session;

  public static IVoiceInteractionManagerService manager() { return MANAGER; }

  static void showSession(Bundle args, int flags) {
    if (Looper.myLooper() != Looper.getMainLooper()) { main().post(() -> showSession(args, flags)); return; }
    Bound b = bound;
    if (b == null || b.info.getSessionService() == null) { Log.w(TAG, "No active voice interaction service to show a session"); return; }
    int effective = flags & ~disabledShowContext;
    Session s = session;
    if (s != null && s.session != null) { show(s, args, effective); return; }
    if (s == null) {
      s = new Session();
      session = s;
      final Session ns = s;
      ns.args = args;
      ns.flags = effective;
      try { if (b.service != null) b.service.prepareToShowSession(args, effective); } catch (RemoteException e) { /* in-process */ }
      ns.conn = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder binder) {
          if (session != ns) return;
          ns.sessionService = IVoiceInteractionSessionService.Stub.asInterface(binder);
          try { ns.sessionService.newSession(ns.token, ns.args, ns.flags); } catch (RemoteException e) { /* in-process */ }
        }
        @Override public void onServiceDisconnected(ComponentName name) { }
      };
      ComponentName sc = new ComponentName(b.component.getPackageName(), b.info.getSessionService());
      if (!ActivityThread.bindService(ctx(), new Intent(VoiceInteractionService.SERVICE_INTERFACE).setComponent(sc), ns.conn)) {
        session = null;
        try { if (b.service != null) b.service.showSessionFailed(args); } catch (RemoteException e) { /* in-process */ }
      }
    }
  }
  /** the session shows: its arguments and flags, then what the flags ask for */
  static void show(final Session s, Bundle args, int flags) {
    s.args = args;
    s.flags = flags;
    try {
      s.session.show(args, flags, new IVoiceInteractionSessionShowCallback.Stub() {
        @Override public void onFailed() { }
        @Override public void onShown() { s.shown = true; }
      });
    } catch (RemoteException e) { /* in-process */ }
    if ((flags & VoiceInteractionSession.SHOW_WITH_ASSIST) != 0) deliverAssist(s);
    if ((flags & VoiceInteractionSession.SHOW_WITH_SCREENSHOT) != 0) {
      main().post(() -> {
        Bitmap shot = null;
        try { shot = Windows.screenshot(); } catch (Throwable t) { Log.w(TAG, "No screenshot for the assistant", t); }
        try { if (s.session != null) s.session.handleScreenshot(shot); } catch (RemoteException e) { /* in-process */ }
      });
    }
  }
  /** as ActivityThread.handleRequestAssistContextExtras: the top activity's data, structure and content */
  static void deliverAssist(final Session s) {
    main().post(() -> {
      Activity a = ActivityThread.top();
      if (s.session == null) return;
      try {
        if (a == null) { s.session.handleAssist(0, null, null, null, null, 0, 0); return; }
        Bundle data = new Bundle();
        data.putString(Intent.EXTRA_ASSIST_PACKAGE, a.getPackageName());
        data.putInt(Intent.EXTRA_ASSIST_UID, android.os.Process.myUid());
        try { a.onProvideAssistData(data); } catch (Throwable t) { Host.uncaught(t); }
        long start = android.os.SystemClock.uptimeMillis();
        AssistStructure structure = new AssistStructure(a, false, 0);
        structure.setActivityComponent(a.getComponentName());
        structure.setTaskId(a.getTaskId());
        structure.setAcquisitionStartTime(start);
        structure.setAcquisitionEndTime(android.os.SystemClock.uptimeMillis());
        AssistContent content = new AssistContent();
        Intent ai = a.getIntent();
        if (ai != null) {
          Intent copy = new Intent(ai);
          copy.setFlags(copy.getFlags() & ~(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION));
          content.setDefaultIntent(copy);
        } else {
          content.setDefaultIntent(new Intent());
        }
        try { a.onProvideAssistContent(content); } catch (Throwable t) { Host.uncaught(t); }
        s.session.handleAssist(a.getTaskId(), a.getAssistToken(), data, structure, content, 0, 1);
      } catch (RemoteException e) { /* in-process */ }
    });
  }
  static void hideSession() {
    Session s = session;
    if (s == null || s.session == null) return;
    try { s.session.hide(); } catch (RemoteException e) { /* in-process */ }
    s.shown = false;
    if (s.localFor != null) stopLocal(s);
  }
  static void endSession() {
    Session s = session;
    if (s == null) return;
    session = null;
    if (s.localFor != null) stopLocal(s);
    try { if (s.session != null) s.session.destroy(); } catch (RemoteException e) { /* in-process */ }
    if (s.conn != null) ActivityThread.unbindService(s.conn);
  }
  private static void stopLocal(Session s) {
    Activity a = s.localFor;
    s.localFor = null;
    if (a == null) return;
    a.setVoiceInteractor(null);
    try { a.onLocalVoiceInteractionStopped(); } catch (Throwable t) { Host.uncaught(t); }
  }
  static Session sessionFor(IBinder token) { Session s = session; return s != null && s.token == token ? s : null; }

  // ---------------------------------------------------------------- voice activities and local voice interaction

  private static IVoiceInteractor pendingInteractor;
  private static ComponentName pendingComponent;
  /** a launched activity: the voice activity a session started gets the session's interactor */
  public static void attached(Activity a, Intent intent) {
    IVoiceInteractor vi = pendingInteractor;
    if (vi == null || pendingComponent == null || !pendingComponent.equals(a.getComponentName())) return;
    pendingInteractor = null;
    pendingComponent = null;
    a.setVoiceInteractor(vi);
    a.a2w$setVoiceRoot(true);
  }
  public static void checkStartActivityResult(int res, Intent intent) {
    if (res >= 0) return;
    throw new android.content.ActivityNotFoundException("Unable to find explicit activity class " + intent.getComponent() + "; have you declared this activity in your AndroidManifest.xml?");
  }
  public static boolean supportsLocalVoiceInteraction() {
    Bound b = bound;
    return b != null && b.info.getSupportsLocalInteraction();
  }
  public static void startLocalVoiceInteraction(Activity a, Bundle options) {
    if (!supportsLocalVoiceInteraction()) return;
    Session s = session;
    if (s != null && s.localFor != null) return;
    Bundle args = options == null ? new Bundle() : new Bundle(options);
    showSession(args, VoiceInteractionSession.SHOW_SOURCE_ACTIVITY);
    main().post(() -> {
      Session cur = session;
      if (cur != null) cur.localFor = a;
      if (cur != null && cur.interactor != null) giveLocal(cur);
    });
  }
  private static void giveLocal(Session s) {
    Activity a = s.localFor;
    if (a == null || a.getVoiceInteractor() != null) return;
    a.setVoiceInteractor(s.interactor);
    try { a.onLocalVoiceInteractionStarted(); } catch (Throwable t) { Host.uncaught(t); }
  }
  public static void stopLocalVoiceInteraction(Activity a) {
    Session s = session;
    if (s == null || s.localFor != a) return;
    hideSession();
  }
  /** VoiceInteractor.getPackageName: the active service's package */
  public static String interactorPackage(IBinder interactor) {
    Bound b = bound;
    return b == null ? null : b.component.getPackageName();
  }
  /** Activity.showAssist: the assistant's session with the assist data, as the app asks */
  public static boolean showAssist(Activity a, Bundle args) {
    if (bound == null || !bound.info.getSupportsAssist()) return false;
    showSession(args, VoiceInteractionSession.SHOW_WITH_ASSIST | VoiceInteractionSession.SHOW_WITH_SCREENSHOT | VoiceInteractionSession.SHOW_SOURCE_APPLICATION);
    return true;
  }
  /** the assist key nothing took: the assistant's session (as the assist gesture) */
  public static boolean assistKey() {
    if (bound == null || !bound.info.getSupportsAssist()) return false;
    showSession(new Bundle(), VoiceInteractionSession.SHOW_WITH_ASSIST | VoiceInteractionSession.SHOW_WITH_SCREENSHOT | VoiceInteractionSession.SHOW_SOURCE_ASSIST_GESTURE);
    return true;
  }

  // ---------------------------------------------------------------- the manager the services and sessions call

  static final IVoiceInteractionManagerService MANAGER = new IVoiceInteractionManagerService.Stub() {
    @Override public void showSession(Bundle sessionArgs, int flags, String attributionTag) { Voice.showSession(sessionArgs, flags); }
    @Override public boolean deliverNewSession(IBinder token, IVoiceInteractionSession s, IVoiceInteractor interactor) {
      Session cur = sessionFor(token);
      if (cur == null) return false;
      cur.session = s;
      cur.interactor = interactor;
      main().post(() -> {
        if (session != cur) return;
        show(cur, cur.args, cur.flags);
        if (cur.localFor != null) giveLocal(cur);
      });
      return true;
    }
    @Override public boolean showSessionFromSession(IBinder token, Bundle sessionArgs, int flags, String attributionTag) {
      if (sessionFor(token) == null) return false;
      Voice.showSession(sessionArgs, flags);
      return true;
    }
    @Override public boolean hideSessionFromSession(IBinder token) {
      if (sessionFor(token) == null) return false;
      hideSession();
      return true;
    }
    @Override public int startVoiceActivity(IBinder token, Intent intent, String resolvedType, String attributionTag) {
      Session s = sessionFor(token);
      if (s == null) return -96;   // START_NOT_VOICE_COMPATIBLE: no session
      String cls = Intents.resolveOne(Intents.ACTIVITIES, intent);
      if (cls == null) return -92;   // START_CLASS_NOT_FOUND
      pendingInteractor = s.interactor;
      pendingComponent = new ComponentName(ctx().getPackageName(), cls);
      Intent in = new Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
      main().post(() -> ctx().startActivity(in));
      return 0;
    }
    @Override public int startAssistantActivity(IBinder token, Intent intent, String resolvedType, String attributionTag, Bundle bundle) {
      if (sessionFor(token) == null) return -96;
      if (Intents.resolveOne(Intents.ACTIVITIES, intent) == null) return -92;
      Intent in = new Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
      main().post(() -> ctx().startActivity(in));
      return 0;
    }
    @Override public void setKeepAwake(IBinder token, boolean keepAwake) { }
    @Override public void closeSystemDialogs(IBinder token) { }
    @Override public void finish(IBinder token) { if (sessionFor(token) != null) main().post(Voice::endSession); }
    @Override public void setDisabledShowContext(int flags) { disabledShowContext = flags; }
    @Override public int getDisabledShowContext() { return disabledShowContext; }
    @Override public int getUserDisabledShowContext() {
      int f = 0;
      Context c = ctx();
      if (Settings.Secure.getInt(c.getContentResolver(), "assist_structure_enabled", 1) == 0) f |= VoiceInteractionSession.SHOW_WITH_ASSIST;
      if (Settings.Secure.getInt(c.getContentResolver(), "assist_screenshot_enabled", 1) == 0) f |= VoiceInteractionSession.SHOW_WITH_SCREENSHOT;
      return f;
    }
    @Override public void setUiHints(Bundle hints) { uiHints = hints; }
    @Override public void setSessionWindowVisible(IBinder token, boolean visible) { }
    @Override public void requestDirectActions(IBinder token, int taskId, IBinder assistToken, RemoteCallback cancellationCallback, RemoteCallback callback) {
      Activity a = ActivityThread.top();
      Bundle result = new Bundle();
      if (a == null || a.getAssistToken() != assistToken) { callback.sendResult(result); return; }
      main().post(() -> {
        android.os.CancellationSignal cs = new android.os.CancellationSignal();
        try {
          a.onGetDirectActions(cs, actions -> {
            for (android.app.DirectAction d : actions) d.setSource(a.getTaskId(), a.getAssistToken());
            result.putParcelable(android.app.DirectAction.KEY_ACTIONS_LIST, new android.content.pm.ParceledListSlice<>(actions));
            callback.sendResult(result);
          });
        } catch (Throwable t) { Host.uncaught(t); callback.sendResult(result); }
      });
    }
    @Override public void performDirectAction(IBinder token, String actionId, Bundle arguments, int taskId, IBinder assistToken, RemoteCallback cancellationCallback, RemoteCallback resultCallback) {
      Activity a = ActivityThread.top();
      if (a == null || a.getAssistToken() != assistToken) { resultCallback.sendResult(null); return; }
      main().post(() -> {
        try {
          a.onPerformDirectAction(actionId, arguments == null ? new Bundle() : arguments, new android.os.CancellationSignal(), r -> resultCallback.sendResult(r));
        } catch (Throwable t) { Host.uncaught(t); resultCallback.sendResult(null); }
      });
    }
    @Override public void startListeningVisibleActivityChanged(IBinder token) { }
    @Override public void stopListeningVisibleActivityChanged(IBinder token) { }
  };

  // ---------------------------------------------------------------- Settings' assistant screen

  public static boolean isRequest(Intent intent) {
    return Settings.ACTION_VOICE_INPUT_SETTINGS.equals(intent.getAction()) && !services().isEmpty();
  }
  public static void request(final Activity from, Intent intent, final int requestCode) {
    final Context c = from != null ? from : ctx();
    final List<ResolveInfo> list = services();
    final CharSequence[] labels = new CharSequence[list.size() + 1];
    labels[0] = "None";
    int checked = 0;
    ComponentName cur = active();
    for (int i = 0; i < list.size(); i++) {
      ResolveInfo ri = list.get(i);
      labels[i + 1] = ri.loadLabel(c.getPackageManager());
      if (new ComponentName(ri.serviceInfo.packageName, ri.serviceInfo.name).equals(cur)) checked = i + 1;
    }
    final Runnable result = () -> {
      if (from != null && requestCode >= 0) main().post(() -> android.app.ActivityHooks.result(from, requestCode, Activity.RESULT_CANCELED, null));
    };
    new android.app.AlertDialog.Builder(new android.view.ContextThemeWrapper(c.getApplicationContext(), Values.frameworkId("style/Theme.Material.Light.Dialog.Alert")))
        .setTitle("Default digital assistant app")
        .setSingleChoiceItems(labels, checked, (d, which) -> {
          d.dismiss();
          if (which == 0) setActive(null);
          else { ResolveInfo ri = list.get(which - 1); setActive(new ComponentName(ri.serviceInfo.packageName, ri.serviceInfo.name)); }
          result.run();
        })
        .setOnCancelListener(d -> result.run())
        .show();
  }
}
