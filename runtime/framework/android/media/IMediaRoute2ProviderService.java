package android.media;

// IMediaRoute2ProviderService.aidl (AOSP frameworks/base, Apache License 2.0) as an in-process interface: the Stub is a
// local Binder that asInterface finds with queryLocalInterface (there is no other process, so no proxy).
import android.os.Bundle;

/** @hide */
public interface IMediaRoute2ProviderService extends android.os.IInterface {
    void setCallback(IMediaRoute2ProviderServiceCallback callback) throws android.os.RemoteException;
    void updateDiscoveryPreference(RouteDiscoveryPreference discoveryPreference) throws android.os.RemoteException;
    void setRouteVolume(long requestId, String routeId, int volume) throws android.os.RemoteException;
    void requestCreateSession(long requestId, String packageName, String routeId, Bundle sessionHints) throws android.os.RemoteException;
    void selectRoute(long requestId, String sessionId, String routeId) throws android.os.RemoteException;
    void deselectRoute(long requestId, String sessionId, String routeId) throws android.os.RemoteException;
    void transferToRoute(long requestId, String sessionId, String routeId) throws android.os.RemoteException;
    void setSessionVolume(long requestId, String sessionId, int volume) throws android.os.RemoteException;
    void releaseSession(long requestId, String sessionId) throws android.os.RemoteException;

    abstract class Stub extends android.os.Binder implements IMediaRoute2ProviderService {
        private static final String DESCRIPTOR = "android.media.IMediaRoute2ProviderService";
        public Stub() { attachInterface(this, DESCRIPTOR); }
        public static IMediaRoute2ProviderService asInterface(android.os.IBinder obj) {
            if (obj == null) return null;
            return (IMediaRoute2ProviderService) obj.queryLocalInterface(DESCRIPTOR);
        }
        @Override public android.os.IBinder asBinder() { return this; }
    }
}
