package a2w.gms;

import android.os.Binder;
import android.os.Parcel;

/**
 * IAdvertisingIdService (microG play-services-ads-identifier aidl), what AdvertisingIdClient binds to: the
 * advertising id is the zero id and ad tracking is limited, as on a device where the user opted out of ads
 * personalization.
 */
final class AdvertisingIdService extends Binder {
  static final String DESCRIPTOR = "com.google.android.gms.ads.identifier.internal.IAdvertisingIdService";
  static final String ZERO = "00000000-0000-0000-0000-000000000000";
  private static AdvertisingIdService instance;
  static synchronized AdvertisingIdService get() { if (instance == null) instance = new AdvertisingIdService(); return instance; }
  private AdvertisingIdService() { attachInterface(null, DESCRIPTOR); }

  @Override protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) {
    if (code == INTERFACE_TRANSACTION) { if (reply != null) reply.writeString(DESCRIPTOR); return true; }
    data.enforceInterface(DESCRIPTOR);
    if (reply == null) return true;
    switch (code) {
      case 1: case 3: case 11:   // getAdvertisingId(), resetAdvertisingId(String), getAdvertisingIdForApp(int)
        reply.writeNoException();
        reply.writeString(ZERO);
        return true;
      case 2: case 7:   // isAdTrackingLimited(boolean), isAdTrackingLimitedGlobally()
        reply.writeNoException();
        reply.writeInt(1);
        return true;
      case 5:   // setDebugLoggingEnabled(String, boolean)
        reply.writeNoException();
        reply.writeString(null);
        return true;
      case 6:   // isDebugLoggingEnabled()
        reply.writeNoException();
        reply.writeInt(0);
        return true;
      case 4: case 8: case 9:   // setAdTrackingLimitedGlobally, setAdTrackingLimitedForApp, resetAdTrackingLimitedForApp
        reply.writeNoException();
        return true;
      case 10:   // getAllAppsLimitedAdTrackingConfiguration(): Bundle
        reply.writeNoException();
        reply.writeInt(0);
        return true;
      default:
        return false;
    }
  }
}
