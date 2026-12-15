package com.google.android.gms.chimera.container;

import android.os.Binder;
import android.os.Parcel;

/**
 * Google Play services' dynamite module loader (IDynamiteLoader), which DynamiteModule loads by name from Google Play
 * services' package context and instantiates, as microG's (play-services-core, the same class name) is: loader
 * version 2 (module versions asked one by one, not through the chimera provider), and no modules (version 0), so a
 * client uses its local copy of a module or fails as on a device without it. Apps never carry this class.
 */
public class DynamiteLoaderImpl extends Binder {
  static final String DESCRIPTOR = "com.google.android.gms.dynamite.IDynamiteLoader";
  public DynamiteLoaderImpl() { attachInterface(null, DESCRIPTOR); }
  @Override protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) {
    if (code == INTERFACE_TRANSACTION) { if (reply != null) reply.writeString(DESCRIPTOR); return true; }
    data.enforceInterface(DESCRIPTOR);
    if (reply == null) return true;
    switch (code) {
      case 6:   // getIDynamiteLoaderVersion()
        reply.writeNoException(); reply.writeInt(2); return true;
      case 1: case 3: case 5:   // getModuleVersion, getModuleVersion2, getModuleVersionV2: no such module
        reply.writeNoException(); reply.writeInt(0); return true;
      case 2: case 4: case 7: case 8:   // createModuleContext(V2, V3), getModuleVersionV3: none
        reply.writeNoException(); reply.writeStrongBinder(null); return true;
      default:
        return false;
    }
  }
}
