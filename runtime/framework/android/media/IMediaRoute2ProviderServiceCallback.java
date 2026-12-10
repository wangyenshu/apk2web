package android.media;

// IMediaRoute2ProviderServiceCallback.aidl (AOSP frameworks/base, Apache License 2.0) as an in-process interface: the
// Stub is a local Binder that asInterface finds with queryLocalInterface (there is no other process, so no proxy).
import java.util.List;

/** @hide */
public interface IMediaRoute2ProviderServiceCallback extends android.os.IInterface {
    void notifyProviderUpdated(MediaRoute2ProviderInfo providerInfo) throws android.os.RemoteException;
    void notifySessionCreated(long requestId, RoutingSessionInfo sessionInfo) throws android.os.RemoteException;
    void notifySessionsUpdated(List<RoutingSessionInfo> sessionInfo) throws android.os.RemoteException;
    void notifySessionReleased(RoutingSessionInfo sessionInfo) throws android.os.RemoteException;
    void notifyRequestFailed(long requestId, int reason) throws android.os.RemoteException;

    abstract class Stub extends android.os.Binder implements IMediaRoute2ProviderServiceCallback {
        private static final String DESCRIPTOR = "android.media.IMediaRoute2ProviderServiceCallback";
        public Stub() { attachInterface(this, DESCRIPTOR); }
        public static IMediaRoute2ProviderServiceCallback asInterface(android.os.IBinder obj) {
            if (obj == null) return null;
            return (IMediaRoute2ProviderServiceCallback) obj.queryLocalInterface(DESCRIPTOR);
        }
        @Override public android.os.IBinder asBinder() { return this; }
    }
}
