// Ported from AOSP platform/packages/modules/Wifi@63706364976a framework/java/android/net/wifi/aware/MacAddrMapping.aidl (Apache License 2.0):
// the structured parcelable as Java, as the AIDL compiler writes it.
package android.net.wifi.aware;

import android.os.Parcel;
import android.os.Parcelable;

/** (hidden) Mapping from a peer id to its MAC address. */
public class MacAddrMapping implements Parcelable {
  public int peerId = 0;
  public byte[] macAddress;

  public MacAddrMapping() {}
  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel dest, int flags) {
    int start = dest.dataPosition();
    dest.writeInt(0);
    dest.writeInt(peerId);
    dest.writeByteArray(macAddress);
    int end = dest.dataPosition();
    dest.setDataPosition(start);
    dest.writeInt(end - start);
    dest.setDataPosition(end);
  }
  public void readFromParcel(Parcel in) {
    int start = in.dataPosition();
    int size = in.readInt();
    try {
      if (size < 4) return;
      if (in.dataPosition() - start < size) peerId = in.readInt();
      if (in.dataPosition() - start < size) macAddress = in.createByteArray();
    } finally {
      in.setDataPosition(start + size);
    }
  }
  public static final Creator<MacAddrMapping> CREATOR = new Creator<MacAddrMapping>() {
    @Override public MacAddrMapping createFromParcel(Parcel in) { MacAddrMapping m = new MacAddrMapping(); m.readFromParcel(in); return m; }
    @Override public MacAddrMapping[] newArray(int size) { return new MacAddrMapping[size]; }
  };
}
