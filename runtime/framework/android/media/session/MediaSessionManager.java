package android.media.session;

import android.content.ComponentName;
import android.content.Context;
import android.media.Session2Token;
import android.os.Bundle;
import android.os.Handler;
import android.os.Process;
import android.text.TextUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Executor;

/**
 * MediaSessionManager, written for the runtime: sessions are created with records in the app's process
 * ({@link MediaSessionRecord}). Listing or watching other sessions needs MEDIA_CONTENT_CONTROL or an enabled
 * notification listener, which an app on the page cannot have, so those calls throw SecurityException as on a device;
 * Session2 tokens are those this app notified.
 */
public final class MediaSessionManager {
    /** (the listeners of every manager: the open sessions' tokens are the process's) */
    private static final ArrayList<Object[]> sSession2Listeners = new ArrayList<>();
    private final Object mSession2Tokens = sSession2Listeners;
    private final ArrayList<Object[]> mSession2Listeners = sSession2Listeners;
    private Context mContext;

    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public MediaSessionManager(a2w.Hidden hidden) {}

    /** @hide */
    public MediaSessionManager(Context context) {
        mContext = context;
    }

    /** @hide the session's record (AOSP asks MediaSessionService for one) */
    public ISession createSession(MediaSession.CallbackStub cbStub, String tag, Bundle sessionInfo) {
        Context context = mContext != null ? mContext : android.app.ActivityThread.currentApplication();
        MediaSessionRecord record = new MediaSessionRecord(context, cbStub, tag, sessionInfo);
        a2w.MediaSessions.add(record);
        return record.getSessionBinder();
    }

    private static SecurityException noPermission() {
        return new SecurityException("Missing permission to control media.");
    }

    private void verifyListener(ComponentName notificationListener) {
        Context context = mContext != null ? mContext : android.app.ActivityThread.currentApplication();
        if (notificationListener != null && context != null
                && !TextUtils.equals(notificationListener.getPackageName(), context.getPackageName())) {
            throw new SecurityException("Package name in ComponentName doesn't match caller");
        }
    }

    public List<MediaController> getActiveSessions(ComponentName notificationListener) {
        verifyListener(notificationListener);
        throw noPermission();
    }

    public void addOnActiveSessionsChangedListener(OnActiveSessionsChangedListener sessionListener, ComponentName notificationListener) {
        addOnActiveSessionsChangedListener(sessionListener, notificationListener, null);
    }

    public void addOnActiveSessionsChangedListener(OnActiveSessionsChangedListener sessionListener, ComponentName notificationListener,
            Handler handler) {
        Objects.requireNonNull(sessionListener, "sessionListener shouldn't be null");
        verifyListener(notificationListener);
        throw noPermission();
    }

    public void removeOnActiveSessionsChangedListener(OnActiveSessionsChangedListener sessionListener) {
        Objects.requireNonNull(sessionListener, "sessionListener shouldn't be null");
    }

    /** the open MediaSession2 sessions' tokens */
    public List<Session2Token> getSession2Tokens() {
        return android.media.MediaSession2.a2w$tokens();
    }

    public void notifySession2Created(Session2Token token) {
        Objects.requireNonNull(token, "token shouldn't be null");
        if (token.getType() != Session2Token.TYPE_SESSION) {
            throw new IllegalArgumentException("token's type should be TYPE_SESSION");
        }
        a2w$session2TokensChanged();
    }

    /** (runtime) a session opened or closed: the listeners hear of the tokens */
    public static void a2w$session2TokensChanged() {
        List<Session2Token> tokens = android.media.MediaSession2.a2w$tokens();
        ArrayList<Object[]> listeners;
        synchronized (sSession2Listeners) {
            listeners = new ArrayList<>(sSession2Listeners);
        }
        for (Object[] l : listeners) {
            OnSession2TokensChangedListener listener = (OnSession2TokensChangedListener) l[0];
            ((Handler) l[1]).post(() -> listener.onSession2TokensChanged(tokens));
        }
    }

    public void addOnSession2TokensChangedListener(OnSession2TokensChangedListener listener) {
        addOnSession2TokensChangedListener(listener, new Handler());
    }

    public void addOnSession2TokensChangedListener(OnSession2TokensChangedListener listener, Handler handler) {
        Objects.requireNonNull(listener, "listener shouldn't be null");
        Objects.requireNonNull(handler, "handler shouldn't be null");
        synchronized (mSession2Tokens) {
            for (Object[] l : mSession2Listeners) {
                if (l[0] == listener) {
                    android.util.Log.w("SessionManager", "Attempted to add session listener twice, ignoring.");
                    return;
                }
            }
            mSession2Listeners.add(new Object[] {listener, handler});
        }
    }

    public void removeOnSession2TokensChangedListener(OnSession2TokensChangedListener listener) {
        Objects.requireNonNull(listener, "listener shouldn't be null");
        synchronized (mSession2Tokens) {
            mSession2Listeners.removeIf(l -> l[0] == listener);
        }
    }

    public MediaSession.Token getMediaKeyEventSession() {
        throw new SecurityException("MEDIA_CONTENT_CONTROL permission is required to get the media key event session");
    }

    public String getMediaKeyEventSessionPackageName() {
        throw new SecurityException("MEDIA_CONTENT_CONTROL permission is required to get the media key event session");
    }

    public void addOnMediaKeyEventSessionChangedListener(Executor executor, OnMediaKeyEventSessionChangedListener listener) {
        Objects.requireNonNull(executor, "executor shouldn't be null");
        Objects.requireNonNull(listener, "listener shouldn't be null");
        throw new SecurityException("MEDIA_CONTENT_CONTROL permission is required to listen to the media key event session");
    }

    public void removeOnMediaKeyEventSessionChangedListener(OnMediaKeyEventSessionChangedListener listener) {
        Objects.requireNonNull(listener, "listener shouldn't be null");
    }

    /** trusted: the system (an app on the page holds neither MEDIA_CONTENT_CONTROL nor an enabled notification listener) */
    public boolean isTrustedForMediaControl(RemoteUserInfo userInfo) {
        Objects.requireNonNull(userInfo, "userInfo shouldn't be null");
        if (userInfo.getPackageName() == null) return false;
        return userInfo.getUid() == Process.SYSTEM_UID;
    }

    public interface OnActiveSessionsChangedListener {
        void onActiveSessionsChanged(List<MediaController> controllers);
    }

    public interface OnMediaKeyEventSessionChangedListener {
        void onMediaKeyEventSessionChanged(String packageName, MediaSession.Token sessionToken);
    }

    public interface OnSession2TokensChangedListener {
        void onSession2TokensChanged(List<Session2Token> tokens);
    }

    /** Information of a remote user of MediaSession or MediaBrowserService. */
    public static final class RemoteUserInfo {
        private final String mPackageName;
        private final int mPid;
        private final int mUid;

        public RemoteUserInfo(String packageName, int pid, int uid) {
            mPackageName = packageName;
            mPid = pid;
            mUid = uid;
        }

        public String getPackageName() { return mPackageName; }
        public int getPid() { return mPid; }
        public int getUid() { return mUid; }

        @Override
        public boolean equals(Object obj) {
            if (!(obj instanceof RemoteUserInfo)) return false;
            if (this == obj) return true;
            RemoteUserInfo otherUserInfo = (RemoteUserInfo) obj;
            return TextUtils.equals(mPackageName, otherUserInfo.mPackageName) && mPid == otherUserInfo.mPid
                && mUid == otherUserInfo.mUid;
        }

        @Override
        public int hashCode() {
            return Objects.hash(mPackageName, mPid, mUid);
        }
    }
}
