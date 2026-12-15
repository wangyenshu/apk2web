// From the Android SDK's declaration (tools/genapi.sh), moved here for its identity and parcel form (AOSP's): the
// page has no Bluetooth adapter, so a device only comes from a parcel; its connections and bonding are absent.
package android.bluetooth;

public final class BluetoothDevice implements android.os.Parcelable, Attributable {
  public static final java.lang.String ACTION_ACL_CONNECTED = "android.bluetooth.device.action.ACL_CONNECTED";
  public static final java.lang.String ACTION_ACL_DISCONNECTED = "android.bluetooth.device.action.ACL_DISCONNECTED";
  public static final java.lang.String ACTION_ACL_DISCONNECT_REQUESTED = "android.bluetooth.device.action.ACL_DISCONNECT_REQUESTED";
  public static final java.lang.String ACTION_ALIAS_CHANGED = "android.bluetooth.device.action.ALIAS_CHANGED";
  public static final java.lang.String ACTION_BOND_STATE_CHANGED = "android.bluetooth.device.action.BOND_STATE_CHANGED";
  public static final java.lang.String ACTION_CLASS_CHANGED = "android.bluetooth.device.action.CLASS_CHANGED";
  public static final java.lang.String ACTION_FOUND = "android.bluetooth.device.action.FOUND";
  public static final java.lang.String ACTION_NAME_CHANGED = "android.bluetooth.device.action.NAME_CHANGED";
  public static final java.lang.String ACTION_PAIRING_REQUEST = "android.bluetooth.device.action.PAIRING_REQUEST";
  public static final java.lang.String ACTION_UUID = "android.bluetooth.device.action.UUID";
  public static final int ADDRESS_TYPE_ANONYMOUS = 255;
  public static final int ADDRESS_TYPE_PUBLIC = 0;
  public static final int ADDRESS_TYPE_RANDOM = 1;
  public static final int ADDRESS_TYPE_UNKNOWN = 65535;
  public static final int BOND_BONDED = 12;
  public static final int BOND_BONDING = 11;
  public static final int BOND_NONE = 10;
  public static final int DEVICE_TYPE_CLASSIC = 1;
  public static final int DEVICE_TYPE_DUAL = 3;
  public static final int DEVICE_TYPE_LE = 2;
  public static final int DEVICE_TYPE_UNKNOWN = 0;
  public static final int ERROR = -2147483648;
  public static final java.lang.String EXTRA_BOND_STATE = "android.bluetooth.device.extra.BOND_STATE";
  public static final java.lang.String EXTRA_CLASS = "android.bluetooth.device.extra.CLASS";
  public static final java.lang.String EXTRA_DEVICE = "android.bluetooth.device.extra.DEVICE";
  public static final java.lang.String EXTRA_IS_COORDINATED_SET_MEMBER = "android.bluetooth.extra.IS_COORDINATED_SET_MEMBER";
  public static final java.lang.String EXTRA_NAME = "android.bluetooth.device.extra.NAME";
  public static final java.lang.String EXTRA_PAIRING_KEY = "android.bluetooth.device.extra.PAIRING_KEY";
  public static final java.lang.String EXTRA_PAIRING_VARIANT = "android.bluetooth.device.extra.PAIRING_VARIANT";
  public static final java.lang.String EXTRA_PREVIOUS_BOND_STATE = "android.bluetooth.device.extra.PREVIOUS_BOND_STATE";
  public static final java.lang.String EXTRA_RSSI = "android.bluetooth.device.extra.RSSI";
  public static final java.lang.String EXTRA_TRANSPORT = "android.bluetooth.device.extra.TRANSPORT";
  public static final java.lang.String EXTRA_UUID = "android.bluetooth.device.extra.UUID";
  public static final int PAIRING_VARIANT_PASSKEY_CONFIRMATION = 2;
  public static final int PAIRING_VARIANT_PIN = 0;
  public static final int PHY_LE_1M = 1;
  public static final int PHY_LE_1M_MASK = 1;
  public static final int PHY_LE_2M = 2;
  public static final int PHY_LE_2M_MASK = 2;
  public static final int PHY_LE_CODED = 3;
  public static final int PHY_LE_CODED_MASK = 4;
  public static final int PHY_OPTION_NO_PREFERRED = 0;
  public static final int PHY_OPTION_S2 = 1;
  public static final int PHY_OPTION_S8 = 2;
  public static final int TRANSPORT_AUTO = 0;
  public static final int TRANSPORT_BREDR = 1;
  public static final int TRANSPORT_LE = 2;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public BluetoothDevice(a2w.Hidden hidden) { mAddress = null; mAddressType = ADDRESS_TYPE_PUBLIC; }
  private final String mAddress;
  private final int mAddressType;
  private android.content.AttributionSource mAttributionSource;

  /** @hide */
  BluetoothDevice(String address, int addressType) {
    if (!BluetoothAdapter.checkBluetoothAddress(address)) throw new IllegalArgumentException(address + " is not a valid Bluetooth address");
    if (addressType != ADDRESS_TYPE_PUBLIC && addressType != ADDRESS_TYPE_RANDOM && addressType != ADDRESS_TYPE_ANONYMOUS) {
      throw new IllegalArgumentException(addressType + " is not a Bluetooth address type");
    }
    if (addressType == ADDRESS_TYPE_ANONYMOUS && !"FF:FF:FF:FF:FF:FF".equals(address)) {
      throw new IllegalArgumentException("Invalid address for anonymous address type: " + anonymized(address));
    }
    mAddress = address;
    mAddressType = addressType;
  }
  /** @hide */
  BluetoothDevice(String address) { this(address, ADDRESS_TYPE_PUBLIC); }
  private BluetoothDevice(android.os.Parcel in) { this(in.readString(), in.readInt()); }
  /** @hide */
  public void setAttributionSource(android.content.AttributionSource attributionSource) { mAttributionSource = attributionSource; }
  /** @hide */
  public void prepareToEnterProcess(android.content.AttributionSource attributionSource) { setAttributionSource(attributionSource); }
  private static String anonymized(String address) { return address == null || address.length() < 11 ? address : "XX:XX:XX:XX" + address.substring(11); }
  /** @hide */
  public String getAnonymizedAddress() { return anonymized(mAddress); }
  public static final android.os.Parcelable.Creator<BluetoothDevice> CREATOR = new android.os.Parcelable.Creator<BluetoothDevice>() {
    public BluetoothDevice createFromParcel(android.os.Parcel in) { return new BluetoothDevice(in); }
    public BluetoothDevice[] newArray(int size) { return new BluetoothDevice[size]; }
  };
  @a2w.Absent public android.bluetooth.BluetoothGatt connectGatt(android.content.Context context, boolean autoConnect, android.bluetooth.BluetoothGattCallback callback) { return null; }
  @a2w.Absent public android.bluetooth.BluetoothGatt connectGatt(android.content.Context context, boolean autoConnect, android.bluetooth.BluetoothGattCallback callback, int transport) { return null; }
  @a2w.Absent public android.bluetooth.BluetoothGatt connectGatt(android.content.Context context, boolean autoConnect, android.bluetooth.BluetoothGattCallback callback, int transport, int phy) { return null; }
  @a2w.Absent public android.bluetooth.BluetoothGatt connectGatt(android.content.Context context, boolean autoConnect, android.bluetooth.BluetoothGattCallback callback, int transport, int phy, android.os.Handler handler) { return null; }
  @a2w.Absent public boolean createBond() { return false; }
  @a2w.Absent public android.bluetooth.BluetoothSocket createInsecureL2capChannel(int psm) throws java.io.IOException { return null; }
  @a2w.Absent public android.bluetooth.BluetoothSocket createInsecureRfcommSocketToServiceRecord(a2w.jdk.util.UUID uuid) throws java.io.IOException { return null; }
  @a2w.Absent public android.bluetooth.BluetoothSocket createL2capChannel(int psm) throws java.io.IOException { return null; }
  @a2w.Absent public android.bluetooth.BluetoothSocket createRfcommSocketToServiceRecord(a2w.jdk.util.UUID uuid) throws java.io.IOException { return null; }
  public int describeContents() { return 0; }
  public boolean equals(java.lang.Object o) {
    return o instanceof BluetoothDevice && java.util.Objects.equals(mAddress, ((BluetoothDevice) o).getAddress());
  }
  @a2w.Absent public boolean fetchUuidsWithSdp() { return false; }
  public java.lang.String getAddress() { return mAddress; }
  public int getAddressType() { return mAddressType; }
  @a2w.Absent public java.lang.String getAlias() { return null; }
  @a2w.Absent public android.bluetooth.BluetoothClass getBluetoothClass() { return null; }
  @a2w.Absent public int getBondState() { return 0; }
  @a2w.Absent public java.lang.String getName() { return null; }
  @a2w.Absent public int getType() { return 0; }
  @a2w.Absent public android.os.ParcelUuid[] getUuids() { return new android.os.ParcelUuid[0]; }
  public int hashCode() { return mAddress == null ? 0 : mAddress.hashCode(); }
  @a2w.Absent public int setAlias(java.lang.String alias) { return 0; }
  @a2w.Absent public boolean setPairingConfirmation(boolean confirm) { return false; }
  @a2w.Absent public boolean setPin(byte[] pin) { return false; }
  /** the address, redacted for apps targeting API 34 or higher (as their logs show it) */
  public java.lang.String toString() {
    android.app.Application app = android.app.ActivityThread.currentApplication();
    int target = app == null ? 34 : app.getApplicationInfo().targetSdkVersion;
    return target >= 34 ? getAnonymizedAddress() : mAddress;
  }
  public void writeToParcel(android.os.Parcel out, int flags) {
    out.writeString(mAddress);
    out.writeInt(mAddressType);
  }
}
