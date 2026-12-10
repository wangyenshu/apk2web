package android.service.media;

// IMediaBrowserService.aidl (AOSP frameworks/base, Apache License 2.0) as an in-process interface: the Stub is a local Binder that
// asInterface finds with queryLocalInterface (there is no other process, so no proxy).
import android.content.pm.ParceledListSlice;
import android.media.session.MediaSession;
import android.os.Bundle;
import android.os.IBinder;
import android.os.ResultReceiver;

/** @hide */
public interface IMediaBrowserService extends android.os.IInterface {
    void connect(String pkg, Bundle rootHints, IMediaBrowserServiceCallbacks callbacks) throws android.os.RemoteException;
    void disconnect(IMediaBrowserServiceCallbacks callbacks) throws android.os.RemoteException;
    void addSubscriptionDeprecated(String uri, IMediaBrowserServiceCallbacks callbacks) throws android.os.RemoteException;
    void removeSubscriptionDeprecated(String uri, IMediaBrowserServiceCallbacks callbacks) throws android.os.RemoteException;
    void getMediaItem(String uri, ResultReceiver cb, IMediaBrowserServiceCallbacks callbacks) throws android.os.RemoteException;
    void addSubscription(String uri, IBinder token, Bundle options, IMediaBrowserServiceCallbacks callbacks) throws android.os.RemoteException;
    void removeSubscription(String uri, IBinder token, IMediaBrowserServiceCallbacks callbacks) throws android.os.RemoteException;

    abstract class Stub extends android.os.Binder implements IMediaBrowserService {
        private static final String DESCRIPTOR = "android.service.media.IMediaBrowserService";
        public Stub() { attachInterface(this, DESCRIPTOR); }
        public static IMediaBrowserService asInterface(android.os.IBinder obj) {
            if (obj == null) return null;
            return (IMediaBrowserService) obj.queryLocalInterface(DESCRIPTOR);
        }
        @Override public android.os.IBinder asBinder() { return this; }
    }
}
