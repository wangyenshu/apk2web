package a2w.gms;

import android.os.Binder;
import android.os.IBinder;
import android.os.Parcel;
import android.util.Log;
import java.util.function.Consumer;

/**
 * IGmsServiceBroker (microG play-services-basement aidl/com/google/android/gms/common/internal): what a client's
 * GmsClient binds to (any GmsService action), and asks for its service with getService(callbacks, GetServiceRequest).
 * The answer goes to IGmsCallbacks: onPostInitCompleteWithConnectionInfo (the service's binder and the features it
 * has) when the client takes ConnectionInfo, else onPostInitComplete. A service that is not here answers
 * API_UNAVAILABLE (ConnectionResult 16): the client's task fails with an ApiException, as on a device without it.
 */
final class Broker extends Binder {
  static final String DESCRIPTOR = "com.google.android.gms.common.internal.IGmsServiceBroker";
  static final String CALLBACKS = "com.google.android.gms.common.internal.IGmsCallbacks";
  static final int GET_SERVICE = 46, VALIDATE_ACCOUNT = 47;
  static final int SUCCESS = 0, API_UNAVAILABLE = 16;
  /** the legacy getXService methods (transaction codes 1..24, 42): the service each one asks for */
  static final GmsService[] LEGACY = {GmsService.PLUS, GmsService.PANORAMA, GmsService.APP_DATA_SEARCH, GmsService.WALLET,
      GmsService.PEOPLE, GmsService.REPORTING, GmsService.LOCATION, GmsService.GOOGLE_LOCATION_MANAGER, GmsService.GAMES,
      GmsService.APP_STATE, GmsService.PLAY_LOG, GmsService.ADMOB, GmsService.DROID_GUARD, GmsService.LOCKBOX,
      GmsService.CAST_MIRRORING, GmsService.NETWORK_QUALITY, GmsService.IDENTITY, GmsService.FEEDBACK, GmsService.CAST,
      GmsService.DRIVE, GmsService.LIGHT_INDEX, GmsService.SEARCH_ADMINISTRATION, GmsService.AUTO_BACKUP, GmsService.ADDRESS};
  private static Broker instance;
  static synchronized Broker get() { if (instance == null) instance = new Broker(); return instance; }
  private Broker() { attachInterface(null, DESCRIPTOR); }

  @Override protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) {
    if (code == INTERFACE_TRANSACTION) { if (reply != null) reply.writeString(DESCRIPTOR); return true; }
    data.enforceInterface(DESCRIPTOR);
    IBinder cb = data.readStrongBinder();
    if (code == GET_SERVICE) {
      SafeParcels.Fields r = SafeParcels.read(data);
      int id = r == null ? -1 : r.getInt(2, -1);
      String pkg = r == null ? null : r.getString(4);
      boolean info = r != null && r.getBoolean(12, false);
      answer(cb, GmsService.byServiceId(id), id, pkg, info);
    } else if (code >= 1 && code <= 24 || code == 42) {
      int ignoredCode = data.readInt();
      String pkg = code == 4 ? null : data.readString();
      GmsService s = code == 42 ? GmsService.WALLET : LEGACY[code - 1];
      answer(cb, s, s.SERVICE_ID, pkg, false);
    } else if (code == VALIDATE_ACCOUNT) {
      Gms.post(() -> Gms.call(cb, CALLBACKS, 2, p -> { p.writeInt(API_UNAVAILABLE); p.writeInt(0); }));
    } else {
      return false;
    }
    if (reply != null) reply.writeNoException();
    return true;
  }

  /** the service's binder and features, or API_UNAVAILABLE */
  private static void answer(IBinder cb, GmsService service, int id, String pkg, boolean connectionInfo) {
    IBinder b = null;
    String[][] features = null;
    if (service == GmsService.GOOGLE_LOCATION_MANAGER || service == GmsService.LOCATION) {
      b = LocationService.get();
      features = LocationService.FEATURES;
    }
    Log.i(Gms.TAG, "getService " + service.toString(id) + " for " + pkg + (b == null ? ": not available" : ""));
    int status = b == null ? API_UNAVAILABLE : SUCCESS;
    IBinder service0 = b;
    String[][] f = features;
    Gms.post(() -> {
      if (connectionInfo && service0 != null) {
        Gms.call(cb, CALLBACKS, 3, p -> {
          p.writeInt(status);
          p.writeStrongBinder(service0);
          SafeParcels.arg(p, connectionInfo(f));
        });
      } else {
        Gms.call(cb, CALLBACKS, 1, p -> { p.writeInt(status); p.writeStrongBinder(service0); p.writeInt(0); });
      }
    });
  }
  /** ConnectionInfo (1: params, 2: the service's features) */
  static Consumer<Parcel> connectionInfo(String[][] features) {
    return p -> {
      java.util.ArrayList<Consumer<Parcel>> l = new java.util.ArrayList<>();
      if (features != null) for (String[] x : features) l.add(SafeParcels.feature(x[0], Long.parseLong(x[1])));
      SafeParcels.list(p, 2, l);
    };
  }
}
