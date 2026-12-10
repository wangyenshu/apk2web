package android.media.session;

// ISessionController.aidl (AOSP frameworks/base, Apache License 2.0) as an in-process interface: the Stub is a local Binder that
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
public interface ISessionController extends android.os.IInterface {
    void sendCommand(String packageName, String command, Bundle args, ResultReceiver cb) throws android.os.RemoteException;
    boolean sendMediaButton(String packageName, KeyEvent mediaButton) throws android.os.RemoteException;
    void registerCallback(String packageName, ISessionControllerCallback cb) throws android.os.RemoteException;
    void unregisterCallback(ISessionControllerCallback cb) throws android.os.RemoteException;
    String getPackageName() throws android.os.RemoteException;
    String getTag() throws android.os.RemoteException;
    Bundle getSessionInfo() throws android.os.RemoteException;
    PendingIntent getLaunchPendingIntent() throws android.os.RemoteException;
    long getFlags() throws android.os.RemoteException;
    MediaController.PlaybackInfo getVolumeAttributes() throws android.os.RemoteException;
    void adjustVolume(String packageName, String opPackageName, int direction, int flags) throws android.os.RemoteException;
    void setVolumeTo(String packageName, String opPackageName, int value, int flags) throws android.os.RemoteException;
    void prepare(String packageName) throws android.os.RemoteException;
    void prepareFromMediaId(String packageName, String mediaId, Bundle extras) throws android.os.RemoteException;
    void prepareFromSearch(String packageName, String string, Bundle extras) throws android.os.RemoteException;
    void prepareFromUri(String packageName, Uri uri, Bundle extras) throws android.os.RemoteException;
    void play(String packageName) throws android.os.RemoteException;
    void playFromMediaId(String packageName, String mediaId, Bundle extras) throws android.os.RemoteException;
    void playFromSearch(String packageName, String string, Bundle extras) throws android.os.RemoteException;
    void playFromUri(String packageName, Uri uri, Bundle extras) throws android.os.RemoteException;
    void skipToQueueItem(String packageName, long id) throws android.os.RemoteException;
    void pause(String packageName) throws android.os.RemoteException;
    void stop(String packageName) throws android.os.RemoteException;
    void next(String packageName) throws android.os.RemoteException;
    void previous(String packageName) throws android.os.RemoteException;
    void fastForward(String packageName) throws android.os.RemoteException;
    void rewind(String packageName) throws android.os.RemoteException;
    void seekTo(String packageName, long pos) throws android.os.RemoteException;
    void rate(String packageName, Rating rating) throws android.os.RemoteException;
    void setPlaybackSpeed(String packageName, float speed) throws android.os.RemoteException;
    void sendCustomAction(String packageName, String action, Bundle args) throws android.os.RemoteException;
    MediaMetadata getMetadata() throws android.os.RemoteException;
    PlaybackState getPlaybackState() throws android.os.RemoteException;
    ParceledListSlice getQueue() throws android.os.RemoteException;
    CharSequence getQueueTitle() throws android.os.RemoteException;
    Bundle getExtras() throws android.os.RemoteException;
    int getRatingType() throws android.os.RemoteException;

    abstract class Stub extends android.os.Binder implements ISessionController {
        private static final String DESCRIPTOR = "android.media.session.ISessionController";
        public Stub() { attachInterface(this, DESCRIPTOR); }
        public static ISessionController asInterface(android.os.IBinder obj) {
            if (obj == null) return null;
            return (ISessionController) obj.queryLocalInterface(DESCRIPTOR);
        }
        @Override public android.os.IBinder asBinder() { return this; }
    }
}
