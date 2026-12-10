package android.media;

// IMediaRouter2.aidl (AOSP frameworks/base, Apache License 2.0) as an in-process interface: the Stub is a local Binder
// that asInterface finds with queryLocalInterface (there is no other process, so no proxy).
import java.util.List;

/** @hide */
public interface IMediaRouter2 extends android.os.IInterface {
    void notifyRouterRegistered(List<MediaRoute2Info> currentRoutes, RoutingSessionInfo currentSystemSessionInfo) throws android.os.RemoteException;
    void notifyRoutesUpdated(List<MediaRoute2Info> routes) throws android.os.RemoteException;
    void notifySessionCreated(int requestId, RoutingSessionInfo sessionInfo) throws android.os.RemoteException;
    void notifySessionInfoChanged(RoutingSessionInfo sessionInfo) throws android.os.RemoteException;
    void notifySessionReleased(RoutingSessionInfo sessionInfo) throws android.os.RemoteException;
    void requestCreateSessionByManager(long uniqueRequestId, RoutingSessionInfo oldSession, MediaRoute2Info route) throws android.os.RemoteException;

    abstract class Stub extends android.os.Binder implements IMediaRouter2 {
        private static final String DESCRIPTOR = "android.media.IMediaRouter2";
        public Stub() { attachInterface(this, DESCRIPTOR); }
        public static IMediaRouter2 asInterface(android.os.IBinder obj) {
            if (obj == null) return null;
            return (IMediaRouter2) obj.queryLocalInterface(DESCRIPTOR);
        }
        @Override public android.os.IBinder asBinder() { return this; }
    }
}
