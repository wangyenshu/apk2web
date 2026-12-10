package android.media;

// IMediaRouterService.aidl's methods for MediaRouter2 (AOSP frameworks/base, Apache License 2.0) as an in-process
// interface: the service is a2w.MediaRouterService.
import android.os.Bundle;
import java.util.List;

/** @hide */
public interface IMediaRouterService {
    List<MediaRoute2Info> getSystemRoutes(String callerPackageName, boolean isProxyRouter) throws android.os.RemoteException;
    RoutingSessionInfo getSystemSessionInfo() throws android.os.RemoteException;
    boolean showMediaOutputSwitcherWithRouter2(String packageName) throws android.os.RemoteException;
    void registerRouter2(IMediaRouter2 router, String packageName) throws android.os.RemoteException;
    void unregisterRouter2(IMediaRouter2 router) throws android.os.RemoteException;
    void updateScanningStateWithRouter2(IMediaRouter2 router, int scanningState) throws android.os.RemoteException;
    void setDiscoveryRequestWithRouter2(IMediaRouter2 router, RouteDiscoveryPreference preference) throws android.os.RemoteException;
    void setRouteListingPreference(IMediaRouter2 router, RouteListingPreference routeListingPreference) throws android.os.RemoteException;
    void setRouteVolumeWithRouter2(IMediaRouter2 router, MediaRoute2Info route, int volume) throws android.os.RemoteException;
    void requestCreateSessionWithRouter2(IMediaRouter2 router, int requestId, long managerRequestId, RoutingSessionInfo oldSession,
            MediaRoute2Info route, Bundle sessionHints) throws android.os.RemoteException;
    void selectRouteWithRouter2(IMediaRouter2 router, String sessionId, MediaRoute2Info route) throws android.os.RemoteException;
    void deselectRouteWithRouter2(IMediaRouter2 router, String sessionId, MediaRoute2Info route) throws android.os.RemoteException;
    void transferToRouteWithRouter2(IMediaRouter2 router, String sessionId, MediaRoute2Info route) throws android.os.RemoteException;
    void setSessionVolumeWithRouter2(IMediaRouter2 router, String sessionId, int volume) throws android.os.RemoteException;
    void releaseSessionWithRouter2(IMediaRouter2 router, String sessionId) throws android.os.RemoteException;
}
