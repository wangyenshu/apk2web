// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.media;

import android.app.PendingIntent;
import android.content.Context;
import android.media.session.MediaSessionManager.RemoteUserInfo;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.util.Log;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/**
 * A session that controllers (MediaController2) connect to, in this process (as MediaSession2 and its Session2Link
 * do across processes): the callback allows or rejects each controller, takes its commands and hears their results;
 * playback activity goes to the controllers and, for a session of a MediaSession2Service, to its notification.
 */
public class MediaSession2 implements AutoCloseable {
  static final String TAG = "MediaSession2";
  private static final Object sSessionLock = new Object();
  private static final ArrayList<String> SESSION_ID_LIST = new ArrayList<>();
  private static final HashMap<Integer, MediaSession2> sHandles = new HashMap<>();
  private static int sNextHandle = 1;

  private final Object mLock = new Object();
  private final Context mContext;
  private final String mSessionId;
  private final PendingIntent mSessionActivity;
  private final Session2Token mSessionToken;
  private final Executor mCallbackExecutor;
  private final SessionCallback mCallback;
  private final Handler mResultHandler = new Handler(Looper.getMainLooper());
  private final int mHandle;
  private final ArrayList<ControllerInfo> mConnectedControllers = new ArrayList<>();
  private boolean mClosed;
  private boolean mPlaybackActive;
  /** the MediaSession2Service the session belongs to, if any: it hears of playback and of the close */
  MediaSession2Service mService;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public MediaSession2(a2w.Hidden hidden) {
    this(a2w.ActivityThread.baseContext(), "a2w$" + System.identityHashCode(new Object()), null, Runnable::run, new SessionCallback() { }, Bundle.EMPTY);
  }

  MediaSession2(Context context, String id, PendingIntent activity, Executor callbackExecutor, SessionCallback callback, Bundle tokenExtras) {
    synchronized (sSessionLock) {
      if (SESSION_ID_LIST.contains(id)) throw new IllegalStateException("Session ID must be unique. ID=" + id);
      SESSION_ID_LIST.add(id);
      mHandle = sNextHandle++;
      sHandles.put(mHandle, this);
    }
    mContext = context;
    mSessionId = id;
    mSessionActivity = activity;
    mCallbackExecutor = callbackExecutor;
    mCallback = callback;
    mSessionToken = new Session2Token(Process.myUid(), Session2Token.TYPE_SESSION, context.getPackageName(), this, tokenExtras);
    android.media.session.MediaSessionManager.a2w$session2TokensChanged();
  }

  /** (runtime) the session a parceled token names */
  static MediaSession2 a2w$byHandle(int handle) { synchronized (sSessionLock) { return sHandles.get(handle); } }
  int a2w$handle() { return mHandle; }
  /** (runtime) the open sessions' tokens (MediaCommunicationManager's list) */
  public static List<Session2Token> a2w$tokens() {
    ArrayList<Session2Token> l = new ArrayList<>();
    synchronized (sSessionLock) { for (MediaSession2 s : sHandles.values()) if (!s.isClosed()) l.add(s.mSessionToken); }
    return l;
  }

  @Override public void close() {
    MediaSession2Service service;
    List<ControllerInfo> controllers;
    synchronized (sSessionLock) {
      if (mClosed) return;
      mClosed = true;
      SESSION_ID_LIST.remove(mSessionId);
      sHandles.remove(mHandle);
    }
    synchronized (mLock) {
      controllers = new ArrayList<>(mConnectedControllers);
      mConnectedControllers.clear();
      service = mService;
      mService = null;
    }
    if (service != null) service.a2w$sessionClosed(this);
    for (ControllerInfo c : controllers) c.mController.a2w$onDisconnected();
    android.media.session.MediaSessionManager.a2w$session2TokensChanged();
  }
  boolean isClosed() { synchronized (sSessionLock) { return mClosed; } }

  public String getId() { return mSessionId; }
  public Session2Token getToken() { return mSessionToken; }
  /** (the activity to launch for the session's UI, as the builder set it) */
  PendingIntent getSessionActivity() { return mSessionActivity; }

  public void broadcastSessionCommand(Session2Command command, Bundle args) {
    if (command == null) throw new IllegalArgumentException("command shouldn't be null");
    for (ControllerInfo c : getConnectedControllers()) c.sendSessionCommand(command, args, null);
  }
  public Object sendSessionCommand(ControllerInfo controller, Session2Command command, Bundle args) {
    if (controller == null) throw new IllegalArgumentException("controller shouldn't be null");
    if (command == null) throw new IllegalArgumentException("command shouldn't be null");
    final Object token = new Object();
    controller.sendSessionCommand(command, args, result -> {
      synchronized (controller.mLock) { controller.mPendingTokens.remove(token); }
      mCallbackExecutor.execute(() -> mCallback.onCommandResult(MediaSession2.this, controller, token, command, result));
    }, token);
    return token;
  }
  public void cancelSessionCommand(ControllerInfo controller, Object token) {
    if (controller == null) throw new IllegalArgumentException("controller shouldn't be null");
    if (token == null) throw new IllegalArgumentException("token shouldn't be null");
    controller.cancelSessionCommand(token);
  }
  public void setPlaybackActive(boolean playbackActive) {
    MediaSession2Service service;
    List<ControllerInfo> controllers;
    synchronized (mLock) {
      if (mPlaybackActive == playbackActive) return;
      mPlaybackActive = playbackActive;
      service = mService;
      controllers = new ArrayList<>(mConnectedControllers);
    }
    if (service != null) service.a2w$playbackActiveChanged(this, playbackActive);
    for (ControllerInfo c : controllers) c.mController.a2w$onPlaybackActiveChanged(playbackActive);
  }
  public boolean isPlaybackActive() { synchronized (mLock) { return mPlaybackActive; } }
  public List<ControllerInfo> getConnectedControllers() { synchronized (mLock) { return new ArrayList<>(mConnectedControllers); } }

  // ------------------------------------------------------------------ the controllers' calls (Session2Link)

  /** a controller asks to connect: the callback allows it (then it hears it is connected) or not */
  void a2w$connect(MediaController2 controller, String packageName, int uid, int pid, Bundle connectionHints) {
    final ControllerInfo info = new ControllerInfo(new RemoteUserInfo(packageName, pid, uid), controller, connectionHints);
    mCallbackExecutor.execute(() -> {
      boolean connected = false;
      try {
        if (isClosed()) return;
        info.mAllowedCommands = mCallback.onConnect(MediaSession2.this, info);
        if (info.mAllowedCommands == null) return;
        synchronized (mLock) { mConnectedControllers.add(info); }
        connected = true;
        controller.a2w$onConnected(this, info.mAllowedCommands, isPlaybackActive());
        mCallback.onPostConnect(MediaSession2.this, info);
      } finally {
        if (!connected || isClosed()) {
          synchronized (mLock) { mConnectedControllers.remove(info); }
          controller.a2w$onDisconnected();
        }
      }
    });
  }
  void a2w$disconnect(MediaController2 controller) {
    ControllerInfo info = find(controller);
    if (info == null) return;
    synchronized (mLock) { mConnectedControllers.remove(info); }
    mCallbackExecutor.execute(() -> mCallback.onDisconnected(MediaSession2.this, info));
  }
  /** a controller's command: the callback's result goes back (skipped when cancelled first or when there is none) */
  void a2w$sessionCommand(MediaController2 controller, int seq, Session2Command command, Bundle args, Consumer<Session2Command.Result> reply) {
    ControllerInfo info = find(controller);
    if (info == null) return;
    synchronized (info.mLock) { info.mRequestedSeqs.add(seq); }
    mCallbackExecutor.execute(() -> {
      boolean live;
      synchronized (info.mLock) { live = info.mRequestedSeqs.remove(Integer.valueOf(seq)); }
      if (!live) {
        if (reply != null) reply.accept(new Session2Command.Result(Session2Command.Result.RESULT_INFO_SKIPPED, null));
        return;
      }
      Session2Command.Result result = mCallback.onSessionCommand(MediaSession2.this, info, command, args);
      if (reply != null) reply.accept(result != null ? result : new Session2Command.Result(Session2Command.Result.RESULT_INFO_SKIPPED, null));
    });
  }
  void a2w$cancelCommand(MediaController2 controller, int seq) {
    ControllerInfo info = find(controller);
    if (info == null) return;
    synchronized (info.mLock) { info.mRequestedSeqs.remove(Integer.valueOf(seq)); }
  }
  private ControllerInfo find(MediaController2 controller) {
    synchronized (mLock) { for (ControllerInfo c : mConnectedControllers) if (c.mController == controller) return c; }
    return null;
  }
  void a2w$post(Runnable r) { mResultHandler.post(r); }

  /** Builds a session. */
  public static final class Builder {
    private final Context mContext;
    private String mId;
    private PendingIntent mSessionActivity;
    private Executor mCallbackExecutor;
    private SessionCallback mCallback;
    private Bundle mExtras;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Builder(a2w.Hidden hidden) { mContext = a2w.ActivityThread.baseContext(); }
    public Builder(Context context) {
      if (context == null) throw new IllegalArgumentException("context shouldn't be null");
      mContext = context;
    }
    public Builder setSessionActivity(PendingIntent pi) { mSessionActivity = pi; return this; }
    public Builder setId(String id) {
      if (id == null) throw new IllegalArgumentException("id shouldn't be null");
      mId = id;
      return this;
    }
    public Builder setSessionCallback(Executor executor, SessionCallback callback) {
      if (executor == null) throw new IllegalArgumentException("executor shouldn't be null");
      if (callback == null) throw new IllegalArgumentException("callback shouldn't be null");
      mCallbackExecutor = executor;
      mCallback = callback;
      return this;
    }
    public Builder setExtras(Bundle extras) {
      if (extras == null) throw new NullPointerException("extras shouldn't be null");
      if (hasCustomParcelable(extras)) throw new IllegalArgumentException("extras shouldn't contain any custom parcelables");
      mExtras = new Bundle(extras);
      return this;
    }
    public MediaSession2 build() {
      if (mCallbackExecutor == null) mCallbackExecutor = mContext.getMainExecutor();
      if (mCallback == null) mCallback = new SessionCallback() { };
      if (mId == null) mId = "";
      if (mExtras == null) mExtras = Bundle.EMPTY;
      return new MediaSession2(mContext, mId, mSessionActivity, mCallbackExecutor, mCallback, mExtras);
    }
  }

  /** whether the bundle holds a parcelable of an app's own class (which another process could not read) */
  static boolean hasCustomParcelable(Bundle bundle) {
    if (bundle == null) return false;
    for (String key : bundle.keySet()) {
      Object v = bundle.get(key);
      if (v instanceof Bundle) { if (hasCustomParcelable((Bundle) v)) return true; }
      else if (v instanceof android.os.Parcelable) {
        String n = v.getClass().getName();
        if (!n.startsWith("android.") && !n.startsWith("java.")) return true;
      }
    }
    return false;
  }

  /** A controller connected to (or connecting to) the session. */
  public static final class ControllerInfo {
    private final RemoteUserInfo mRemoteUserInfo;
    final MediaController2 mController;
    private final Bundle mConnectionHints;
    final Object mLock = new Object();
    final ArrayList<Integer> mRequestedSeqs = new ArrayList<>();
    final HashMap<Object, Integer> mPendingTokens = new HashMap<>();
    private int mNextSeq;
    Session2CommandGroup mAllowedCommands;

    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public ControllerInfo(a2w.Hidden hidden) { this(new RemoteUserInfo("", 0, 0), null, Bundle.EMPTY); }
    ControllerInfo(RemoteUserInfo remoteUserInfo, MediaController2 controller, Bundle connectionHints) {
      mRemoteUserInfo = remoteUserInfo;
      mController = controller;
      mConnectionHints = connectionHints;
    }

    public String getPackageName() { return mRemoteUserInfo.getPackageName(); }
    public RemoteUserInfo getRemoteUserInfo() { return mRemoteUserInfo; }
    public int getUid() { return mRemoteUserInfo.getUid(); }
    public Bundle getConnectionHints() { return mConnectionHints == null ? Bundle.EMPTY : new Bundle(mConnectionHints); }
    /** (whether the controller may control media sessions: same as the app's own) */
    boolean isTrusted() { return false; }

    @Override public int hashCode() { return Objects.hash(mController, mRemoteUserInfo); }
    @Override public boolean equals(Object obj) {
      if (!(obj instanceof ControllerInfo)) return false;
      if (this == obj) return true;
      ControllerInfo other = (ControllerInfo) obj;
      if (mController != null || other.mController != null) return mController == other.mController;
      return mRemoteUserInfo.equals(other.mRemoteUserInfo);
    }
    @Override public String toString() {
      return "ControllerInfo {pkg=" + mRemoteUserInfo.getPackageName() + ", uid=" + mRemoteUserInfo.getUid() + ", allowedCommands="
          + mAllowedCommands + "})";
    }

    void sendSessionCommand(Session2Command command, Bundle args, Consumer<Session2Command.Result> reply) { sendSessionCommand(command, args, reply, null); }
    void sendSessionCommand(Session2Command command, Bundle args, Consumer<Session2Command.Result> reply, Object token) {
      if (mController == null) return;
      int seq;
      synchronized (mLock) {
        seq = ++mNextSeq;
        if (token != null) mPendingTokens.put(token, seq);
      }
      mController.a2w$onSessionCommand(seq, command, args, reply);
    }
    void cancelSessionCommand(Object token) {
      Integer seq;
      synchronized (mLock) { seq = mPendingTokens.remove(token); }
      if (seq != null && mController != null) mController.a2w$onCancelCommand(seq);
    }
  }

  /** The session's callback: connections, commands and their results. */
  public abstract static class SessionCallback {
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public SessionCallback(a2w.Hidden hidden) { }
    public SessionCallback() { }
    /** the commands the controller is allowed, or null to reject it (the default) */
    public Session2CommandGroup onConnect(MediaSession2 session, ControllerInfo controller) { return null; }
    public void onPostConnect(MediaSession2 session, ControllerInfo controller) { }
    public void onDisconnected(MediaSession2 session, ControllerInfo controller) { }
    public Session2Command.Result onSessionCommand(MediaSession2 session, ControllerInfo controller, Session2Command command, Bundle args) { return null; }
    public void onCommandResult(MediaSession2 session, ControllerInfo controller, Object token, Session2Command command, Session2Command.Result result) { }
  }
}
