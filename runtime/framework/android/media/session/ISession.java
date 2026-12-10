package android.media.session;

// ISession.aidl (AOSP frameworks/base, Apache License 2.0) as an in-process interface: the Stub is a local Binder that
// asInterface finds with queryLocalInterface (there is no other process, so no proxy).
import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ParceledListSlice;
import android.media.AudioAttributes;
import android.media.MediaMetadata;
import android.media.Rating;
import android.net.Uri;
import android.os.Bundle;
import android.os.IBinder;
import android.os.ResultReceiver;
import android.view.KeyEvent;
import java.util.List;

/** @hide */
public interface ISession extends android.os.IInterface {
    void sendEvent(String event, Bundle data) throws android.os.RemoteException;
    ISessionController getController() throws android.os.RemoteException;
    void setFlags(int flags) throws android.os.RemoteException;
    void setActive(boolean active) throws android.os.RemoteException;
    void setMediaButtonReceiver(PendingIntent mbr) throws android.os.RemoteException;
    void setMediaButtonBroadcastReceiver(ComponentName broadcastReceiver) throws android.os.RemoteException;
    void setLaunchPendingIntent(PendingIntent pi) throws android.os.RemoteException;
    void destroySession() throws android.os.RemoteException;
    void setMetadata(MediaMetadata metadata, long duration, String metadataDescription) throws android.os.RemoteException;
    void setPlaybackState(PlaybackState state) throws android.os.RemoteException;
    void resetQueue() throws android.os.RemoteException;
    IBinder getBinderForSetQueue() throws android.os.RemoteException;
    void setQueueTitle(CharSequence title) throws android.os.RemoteException;
    void setExtras(Bundle extras) throws android.os.RemoteException;
    void setRatingType(int type) throws android.os.RemoteException;
    void setPlaybackToLocal(AudioAttributes attributes) throws android.os.RemoteException;
    void setPlaybackToRemote(int control, int max, String controlId) throws android.os.RemoteException;
    void setCurrentVolume(int currentVolume) throws android.os.RemoteException;
    /** the queue at once (AOSP sends a large queue through a binder of its own) */
    void setQueue(List<MediaSession.QueueItem> queue) throws android.os.RemoteException;

    abstract class Stub extends android.os.Binder implements ISession {
        private static final String DESCRIPTOR = "android.media.session.ISession";
        public Stub() { attachInterface(this, DESCRIPTOR); }
        public static ISession asInterface(android.os.IBinder obj) {
            if (obj == null) return null;
            return (ISession) obj.queryLocalInterface(DESCRIPTOR);
        }
        @Override public android.os.IBinder asBinder() { return this; }
    }
}
