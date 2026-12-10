// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.media;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Bundle;
import android.os.IBinder;
import android.os.Process;
import android.util.Log;
import java.util.HashMap;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/**
 * A controller of a MediaSession2: connected to the session a token names directly, or through the MediaSession2Service
 * it names (bound, which gives the service's session for the controller). It sends commands and hears the session's.
 */
public class MediaController2 implements AutoCloseable {
  static final String TAG = "MediaController2";

  private final Object mLock = new Object();
  private final Context mContext;
  private final Session2Token mSessionToken;
  private final Bundle mConnectionHints;
  private final Executor mCallbackExecutor;
  private final ControllerCallback mCallback;
  private final HashMap<Object, Integer> mPendingCommands = new HashMap<>();
  private int mNextSeq;
  private MediaSession2 mSession;
  private Session2Token mConnectedToken;
  private boolean mPlaybackActive;
  private boolean mClosed;
  private ServiceConnection mServiceConnection;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public MediaController2(a2w.Hidden hidden) {
    mContext = null; mSessionToken = null; mConnectionHints = Bundle.EMPTY; mCallbackExecutor = Runnable::run; mCallback = new ControllerCallback() { };
  }

  MediaController2(Context context, Session2Token token, Bundle connectionHints, Executor executor, ControllerCallback callback) {
    mContext = context;
    mSessionToken = token;
    mConnectionHints = connectionHints;
    mCallbackExecutor = executor;
    mCallback = callback;
    if (token.getType() == Session2Token.TYPE_SESSION) {
      MediaSession2 session = token.mSession;
      if (session == null || session.isClosed()) {
        Log.w(TAG, "Session is gone: " + token);
        a2w$onDisconnected();
      } else {
        session.a2w$connect(this, context.getPackageName(), Process.myUid(), Process.myPid(), connectionHints);
      }
    } else {
      bindToService();
    }
  }

  /** the session service: bound, it gives the session this controller connects to */
  private void bindToService() {
    Intent intent = new Intent(MediaSession2Service.SERVICE_INTERFACE);
    intent.setClassName(mSessionToken.getPackageName(), mSessionToken.getServiceName());
    mServiceConnection = new ServiceConnection() {
      @Override public void onServiceConnected(ComponentName name, IBinder service) {
        if (!(service instanceof MediaSession2Service.Stub)) {
          Log.w(TAG, "Service interface is missing: " + name);
          close();
          return;
        }
        ((MediaSession2Service.Stub) service).connect(MediaController2.this, mContext.getPackageName(), Process.myUid(), Process.myPid(), mConnectionHints);
      }
      @Override public void onServiceDisconnected(ComponentName name) { close(); }
    };
    boolean bound;
    try {
      bound = mContext.bindService(intent, mServiceConnection, Context.BIND_AUTO_CREATE | Context.BIND_INCLUDE_CAPABILITIES);
    } catch (RuntimeException e) {
      bound = false;
    }
    if (!bound) {
      Log.w(TAG, "bind to " + mSessionToken + " failed");
      mServiceConnection = null;
      a2w$onDisconnected();
    }
  }

  @Override public void close() {
    MediaSession2 session;
    synchronized (mLock) {
      if (mClosed) return;
      mClosed = true;
      session = mSession;
      mSession = null;
      mConnectedToken = null;
      mPendingCommands.clear();
    }
    if (session != null) session.a2w$disconnect(this);
    if (mServiceConnection != null) {
      try { mContext.unbindService(mServiceConnection); } catch (RuntimeException e) { }
      mServiceConnection = null;
    }
    mCallbackExecutor.execute(() -> mCallback.onDisconnected(MediaController2.this));
  }

  public Session2Token getConnectedToken() { synchronized (mLock) { return mConnectedToken; } }
  public boolean isPlaybackActive() { synchronized (mLock) { return mPlaybackActive; } }

  public Object sendSessionCommand(Session2Command command, Bundle args) {
    if (command == null) throw new IllegalArgumentException("command shouldn't be null");
    final Object token = new Object();
    MediaSession2 session;
    int seq;
    synchronized (mLock) {
      session = mSession;
      if (session == null) {
        Log.w(TAG, "Session isn't active", new IllegalStateException());
        return token;
      }
      seq = ++mNextSeq;
      mPendingCommands.put(token, seq);
    }
    session.a2w$sessionCommand(this, seq, command, args, result -> session.a2w$post(() -> {
      synchronized (mLock) { mPendingCommands.remove(token); }
      mCallbackExecutor.execute(() -> mCallback.onCommandResult(MediaController2.this, token, command, result));
    }));
    return token;
  }
  public void cancelSessionCommand(Object token) {
    if (token == null) throw new IllegalArgumentException("token shouldn't be null");
    MediaSession2 session;
    Integer seq;
    synchronized (mLock) {
      session = mSession;
      seq = mPendingCommands.remove(token);
    }
    if (session != null && seq != null) session.a2w$cancelCommand(this, seq);
  }

  // ------------------------------------------------------------------ the session's calls (the controller's link)

  void a2w$onConnected(MediaSession2 session, Session2CommandGroup allowedCommands, boolean playbackActive) {
    synchronized (mLock) {
      if (mClosed) return;
      mSession = session;
      mConnectedToken = session.getToken();
      mPlaybackActive = playbackActive;
    }
    mCallbackExecutor.execute(() -> mCallback.onConnected(MediaController2.this, allowedCommands));
  }
  void a2w$onDisconnected() { close(); }
  void a2w$onPlaybackActiveChanged(boolean playbackActive) {
    synchronized (mLock) { mPlaybackActive = playbackActive; }
    mCallbackExecutor.execute(() -> mCallback.onPlaybackActiveChanged(MediaController2.this, playbackActive));
  }
  /** a command from the session: the callback's result goes back (skipped when cancelled first or when there is none) */
  private final java.util.ArrayList<Integer> mRequestedSeqs = new java.util.ArrayList<>();
  void a2w$onSessionCommand(int seq, Session2Command command, Bundle args, Consumer<Session2Command.Result> reply) {
    synchronized (mLock) { mRequestedSeqs.add(seq); }
    mCallbackExecutor.execute(() -> {
      boolean live;
      synchronized (mLock) { live = mRequestedSeqs.remove(Integer.valueOf(seq)); }
      Session2Command.Result result = live ? mCallback.onSessionCommand(MediaController2.this, command, args) : null;
      if (reply != null) {
        Session2Command.Result r = result != null ? result : new Session2Command.Result(Session2Command.Result.RESULT_INFO_SKIPPED, null);
        new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> reply.accept(r));
      }
    });
  }
  void a2w$onCancelCommand(int seq) { synchronized (mLock) { mRequestedSeqs.remove(Integer.valueOf(seq)); } }

  /** Builds a controller. */
  public static final class Builder {
    private final Context mContext;
    private final Session2Token mToken;
    private Bundle mConnectionHints;
    private Executor mCallbackExecutor;
    private ControllerCallback mCallback;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Builder(a2w.Hidden hidden) { mContext = null; mToken = null; }
    public Builder(Context context, Session2Token token) {
      if (context == null) throw new IllegalArgumentException("context shouldn't be null");
      if (token == null) throw new IllegalArgumentException("token shouldn't be null");
      mContext = context;
      mToken = token;
    }
    public Builder setConnectionHints(Bundle connectionHints) {
      if (connectionHints == null) throw new IllegalArgumentException("connectionHints shouldn't be null");
      if (MediaSession2.hasCustomParcelable(connectionHints)) throw new IllegalArgumentException("connectionHints shouldn't contain any custom parcelables");
      mConnectionHints = new Bundle(connectionHints);
      return this;
    }
    public Builder setControllerCallback(Executor executor, ControllerCallback callback) {
      if (executor == null) throw new IllegalArgumentException("executor shouldn't be null");
      if (callback == null) throw new IllegalArgumentException("callback shouldn't be null");
      mCallbackExecutor = executor;
      mCallback = callback;
      return this;
    }
    public MediaController2 build() {
      if (mCallbackExecutor == null) mCallbackExecutor = mContext.getMainExecutor();
      if (mCallback == null) mCallback = new ControllerCallback() { };
      if (mConnectionHints == null) mConnectionHints = Bundle.EMPTY;
      return new MediaController2(mContext, mToken, mConnectionHints, mCallbackExecutor, mCallback);
    }
  }

  /** The controller's callback: the connection, the session's commands, playback activity. */
  public abstract static class ControllerCallback {
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public ControllerCallback(a2w.Hidden hidden) { }
    public ControllerCallback() { }
    public void onConnected(MediaController2 controller, Session2CommandGroup allowedCommands) { }
    public void onDisconnected(MediaController2 controller) { }
    public void onPlaybackActiveChanged(MediaController2 controller, boolean playbackActive) { }
    public Session2Command.Result onSessionCommand(MediaController2 controller, Session2Command command, Bundle args) { return null; }
    public void onCommandResult(MediaController2 controller, Object token, Session2Command command, Session2Command.Result result) { }
  }
}
