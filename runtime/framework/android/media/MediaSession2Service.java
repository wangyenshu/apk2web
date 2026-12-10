// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.media;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.os.Binder;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.ArrayMap;
import java.util.ArrayList;
import java.util.List;

/**
 * A service of sessions controllers bind to: each binding controller gets the session onGetSession gives (added to the
 * service), and a session that plays puts the service in the foreground with its notification (onUpdateNotification).
 */
public abstract class MediaSession2Service extends Service {
  public static final String SERVICE_INTERFACE = "android.media.MediaSession2Service";

  private final Object mLock = new Object();
  private final ArrayMap<String, MediaSession2> mSessions = new ArrayMap<>();
  private final ArrayMap<MediaSession2, MediaNotification> mNotifications = new ArrayMap<>();
  private Stub mStub;
  private Handler mHandler;
  private NotificationManager mNotificationManager;
  private boolean mForeground;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public MediaSession2Service(a2w.Hidden hidden) { super(); }
  public MediaSession2Service() { super(); }

  @Override public void onCreate() {
    super.onCreate();
    mStub = new Stub();
    mHandler = new Handler(Looper.getMainLooper());
    mNotificationManager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
  }
  @Override public IBinder onBind(Intent intent) {
    if (SERVICE_INTERFACE.equals(intent.getAction())) {
      synchronized (mLock) { return mStub; }
    }
    return null;
  }
  @Override public void onDestroy() {
    super.onDestroy();
    synchronized (mLock) {
      for (MediaSession2 s : mSessions.values()) if (s.mService == this) s.mService = null;
      mSessions.clear();
      mNotifications.clear();
    }
    if (mStub != null) mStub.mClosed = true;
  }

  public abstract MediaSession2 onGetSession(MediaSession2.ControllerInfo controllerInfo);
  public abstract MediaNotification onUpdateNotification(MediaSession2 session);

  public final void addSession(MediaSession2 session) {
    if (session == null) throw new IllegalArgumentException("session shouldn't be null");
    if (session.isClosed()) throw new IllegalArgumentException("session is already closed");
    synchronized (mLock) {
      MediaSession2 old = mSessions.get(session.getId());
      if (old != null && old != session) {
        throw new IllegalArgumentException("Session ID should be unique, ID=" + session.getId() + ", previous=" + old + ", session=" + session);
      }
      mSessions.put(session.getId(), session);
      session.mService = this;
    }
  }
  public final void removeSession(MediaSession2 session) {
    if (session == null) throw new IllegalArgumentException("session shouldn't be null");
    MediaNotification notification;
    synchronized (mLock) {
      if (mSessions.get(session.getId()) != session) return;
      mSessions.remove(session.getId());
      notification = mNotifications.remove(session);
      if (session.mService == this) session.mService = null;
    }
    if (notification != null) mNotificationManager.cancel(notification.getNotificationId());
  }
  public final List<MediaSession2> getSessions() { synchronized (mLock) { return new ArrayList<>(mSessions.values()); } }

  /** (runtime) a session of the service closed */
  void a2w$sessionClosed(MediaSession2 session) { mHandler.post(() -> removeSession(session)); }

  /** (runtime) a session started or stopped playing: its notification, the service in the foreground while one plays */
  void a2w$playbackActiveChanged(MediaSession2 session, boolean playbackActive) {
    mHandler.post(() -> {
      MediaNotification mediaNotification = onUpdateNotification(session);
      if (mediaNotification == null) return;
      synchronized (mLock) { mNotifications.put(session, mediaNotification); }
      int id = mediaNotification.getNotificationId();
      Notification notification = mediaNotification.getNotification();
      if (playbackActive) {
        if (!mForeground) {
          startForegroundService(new Intent(MediaSession2Service.this, MediaSession2Service.this.getClass()));
          mForeground = true;
        }
        startForeground(id, notification);
      } else {
        boolean anyActive = false;
        for (MediaSession2 s : getSessions()) anyActive |= s.isPlaybackActive();
        if (!anyActive && mForeground) {
          stopForeground(false);
          mForeground = false;
        }
        mNotificationManager.notify(id, notification);
      }
    });
  }

  /** (runtime) the service's binder: a binding controller connects to the service's session for it */
  final class Stub extends Binder {
    boolean mClosed;
    void connect(MediaController2 controller, String packageName, int uid, int pid, Bundle connectionHints) {
      mHandler.post(() -> {
        if (mClosed) { controller.a2w$onDisconnected(); return; }
        MediaSession2.ControllerInfo info = new MediaSession2.ControllerInfo(
            new android.media.session.MediaSessionManager.RemoteUserInfo(packageName, pid, uid), controller, connectionHints);
        MediaSession2 session = onGetSession(info);
        if (session == null) { controller.a2w$onDisconnected(); return; }
        addSession(session);
        session.a2w$connect(controller, packageName, uid, pid, connectionHints);
      });
    }
  }

  /** A notification for a session of the service. */
  public static class MediaNotification {
    private final int mNotificationId;
    private final Notification mNotification;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public MediaNotification(a2w.Hidden hidden) { this(0, null); }
    public MediaNotification(int notificationId, Notification notification) {
      if (notification == null) throw new IllegalArgumentException("notification shouldn't be null");
      mNotificationId = notificationId;
      mNotification = notification;
    }
    public int getNotificationId() { return mNotificationId; }
    public Notification getNotification() { return mNotification; }
  }
}
