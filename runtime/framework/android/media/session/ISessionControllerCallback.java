package android.media.session;

// ISessionControllerCallback.aidl (AOSP frameworks/base, Apache License 2.0) as an in-process interface: the Stub is a local Binder that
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
public interface ISessionControllerCallback extends android.os.IInterface {
    void onEvent(String event, Bundle extras) throws android.os.RemoteException;
    void onSessionDestroyed() throws android.os.RemoteException;
    void onPlaybackStateChanged(PlaybackState state) throws android.os.RemoteException;
    void onMetadataChanged(MediaMetadata metadata) throws android.os.RemoteException;
    void onQueueChanged(ParceledListSlice queue) throws android.os.RemoteException;
    void onQueueTitleChanged(CharSequence title) throws android.os.RemoteException;
    void onExtrasChanged(Bundle extras) throws android.os.RemoteException;
    void onVolumeInfoChanged(MediaController.PlaybackInfo info) throws android.os.RemoteException;

    abstract class Stub extends android.os.Binder implements ISessionControllerCallback {
        private static final String DESCRIPTOR = "android.media.session.ISessionControllerCallback";
        public Stub() { attachInterface(this, DESCRIPTOR); }
        public static ISessionControllerCallback asInterface(android.os.IBinder obj) {
            if (obj == null) return null;
            return (ISessionControllerCallback) obj.queryLocalInterface(DESCRIPTOR);
        }
        @Override public android.os.IBinder asBinder() { return this; }
    }
}
