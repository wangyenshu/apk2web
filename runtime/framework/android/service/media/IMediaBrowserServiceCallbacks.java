package android.service.media;

// IMediaBrowserServiceCallbacks.aidl (AOSP frameworks/base, Apache License 2.0) as an in-process interface: the Stub is a local Binder that
// asInterface finds with queryLocalInterface (there is no other process, so no proxy).
import android.content.pm.ParceledListSlice;
import android.media.session.MediaSession;
import android.os.Bundle;
import android.os.IBinder;
import android.os.ResultReceiver;

/** @hide */
public interface IMediaBrowserServiceCallbacks extends android.os.IInterface {
    void onConnect(String root, MediaSession.Token session, Bundle extras) throws android.os.RemoteException;
    void onConnectFailed() throws android.os.RemoteException;
    void onLoadChildren(String mediaId, ParceledListSlice list, Bundle options) throws android.os.RemoteException;
    void onDisconnect() throws android.os.RemoteException;

    abstract class Stub extends android.os.Binder implements IMediaBrowserServiceCallbacks {
        private static final String DESCRIPTOR = "android.service.media.IMediaBrowserServiceCallbacks";
        public Stub() { attachInterface(this, DESCRIPTOR); }
        public static IMediaBrowserServiceCallbacks asInterface(android.os.IBinder obj) {
            if (obj == null) return null;
            return (IMediaBrowserServiceCallbacks) obj.queryLocalInterface(DESCRIPTOR);
        }
        @Override public android.os.IBinder asBinder() { return this; }
    }
}
