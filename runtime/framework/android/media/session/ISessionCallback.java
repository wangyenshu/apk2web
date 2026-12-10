package android.media.session;

// ISessionCallback.aidl (AOSP frameworks/base, Apache License 2.0) as an in-process interface: the Stub is a local Binder that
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
public interface ISessionCallback extends android.os.IInterface {
    void onCommand(String packageName, int pid, int uid, String command, Bundle args, ResultReceiver cb) throws android.os.RemoteException;
    void onMediaButton(String packageName, int pid, int uid, Intent mediaButtonIntent, int sequenceNumber, ResultReceiver cb) throws android.os.RemoteException;
    void onMediaButtonFromController(String packageName, int pid, int uid, Intent mediaButtonIntent) throws android.os.RemoteException;
    void onPrepare(String packageName, int pid, int uid) throws android.os.RemoteException;
    void onPrepareFromMediaId(String packageName, int pid, int uid, String mediaId, Bundle extras) throws android.os.RemoteException;
    void onPrepareFromSearch(String packageName, int pid, int uid, String query, Bundle extras) throws android.os.RemoteException;
    void onPrepareFromUri(String packageName, int pid, int uid, Uri uri, Bundle extras) throws android.os.RemoteException;
    void onPlay(String packageName, int pid, int uid) throws android.os.RemoteException;
    void onPlayFromMediaId(String packageName, int pid, int uid, String mediaId, Bundle extras) throws android.os.RemoteException;
    void onPlayFromSearch(String packageName, int pid, int uid, String query, Bundle extras) throws android.os.RemoteException;
    void onPlayFromUri(String packageName, int pid, int uid, Uri uri, Bundle extras) throws android.os.RemoteException;
    void onSkipToTrack(String packageName, int pid, int uid, long id) throws android.os.RemoteException;
    void onPause(String packageName, int pid, int uid) throws android.os.RemoteException;
    void onStop(String packageName, int pid, int uid) throws android.os.RemoteException;
    void onNext(String packageName, int pid, int uid) throws android.os.RemoteException;
    void onPrevious(String packageName, int pid, int uid) throws android.os.RemoteException;
    void onFastForward(String packageName, int pid, int uid) throws android.os.RemoteException;
    void onRewind(String packageName, int pid, int uid) throws android.os.RemoteException;
    void onSeekTo(String packageName, int pid, int uid, long pos) throws android.os.RemoteException;
    void onRate(String packageName, int pid, int uid, Rating rating) throws android.os.RemoteException;
    void onSetPlaybackSpeed(String packageName, int pid, int uid, float speed) throws android.os.RemoteException;
    void onCustomAction(String packageName, int pid, int uid, String action, Bundle args) throws android.os.RemoteException;
    void onAdjustVolume(String packageName, int pid, int uid, int direction) throws android.os.RemoteException;
    void onSetVolumeTo(String packageName, int pid, int uid, int value) throws android.os.RemoteException;

    abstract class Stub extends android.os.Binder implements ISessionCallback {
        private static final String DESCRIPTOR = "android.media.session.ISessionCallback";
        public Stub() { attachInterface(this, DESCRIPTOR); }
        public static ISessionCallback asInterface(android.os.IBinder obj) {
            if (obj == null) return null;
            return (ISessionCallback) obj.queryLocalInterface(DESCRIPTOR);
        }
        @Override public android.os.IBinder asBinder() { return this; }
    }
}
