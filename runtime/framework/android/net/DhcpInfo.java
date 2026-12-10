package android.net;

import android.os.Parcel;
import android.os.Parcelable;

/** (deprecated) The DHCP lease of a Wi-Fi connection; the page has none to tell (zeros). */
@Deprecated public class DhcpInfo implements Parcelable {
  public int ipAddress, gateway, netmask, dns1, dns2, serverAddress, leaseDuration;
  public DhcpInfo() {}
  private static void put(StringBuilder b, String name, int addr) {
    b.append(name).append(addr & 0xff).append('.').append((addr >>> 8) & 0xff).append('.').append((addr >>> 16) & 0xff).append('.').append((addr >>> 24) & 0xff);
  }
  @Override public String toString() {
    StringBuilder b = new StringBuilder();
    put(b, "ipaddr ", ipAddress); put(b, " gateway ", gateway); put(b, " netmask ", netmask); put(b, " dns1 ", dns1); put(b, " dns2 ", dns2);
    put(b, " DHCP server ", serverAddress);
    return b.append(" lease ").append(leaseDuration).append(" seconds").toString();
  }
  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel dest, int flags) {
    dest.writeInt(ipAddress); dest.writeInt(gateway); dest.writeInt(netmask); dest.writeInt(dns1); dest.writeInt(dns2);
    dest.writeInt(serverAddress); dest.writeInt(leaseDuration);
  }
  public static final Parcelable.Creator<DhcpInfo> CREATOR = new Parcelable.Creator<DhcpInfo>() {
    @Override public DhcpInfo createFromParcel(Parcel in) {
      DhcpInfo d = new DhcpInfo();
      d.ipAddress = in.readInt(); d.gateway = in.readInt(); d.netmask = in.readInt(); d.dns1 = in.readInt(); d.dns2 = in.readInt();
      d.serverAddress = in.readInt(); d.leaseDuration = in.readInt();
      return d;
    }
    @Override public DhcpInfo[] newArray(int size) { return new DhcpInfo[size]; }
  };
}
