// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in as the DeviceLock module's DeviceId
// (platform/packages/modules/DeviceLock, Apache License 2.0).
package android.devicelock;

/** A device identifier (IMEI or MEID) the device lock controller registers the device with. */
public final class DeviceId {
  public static final int DEVICE_ID_TYPE_IMEI = 0;
  public static final int DEVICE_ID_TYPE_MEID = 1;
  private final int mType;
  private final String mId;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public DeviceId(a2w.Hidden hidden) { this(DEVICE_ID_TYPE_IMEI, ""); }

  /** (hidden) */
  public DeviceId(int type, String id) {
    mType = type;
    mId = id;
  }

  public int getType() { return mType; }

  public String getId() { return mId; }
}
