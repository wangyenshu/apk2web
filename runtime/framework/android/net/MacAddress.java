package android.net;

import android.os.Parcel;
import android.os.Parcelable;
import a2w.jdk.net.Inet6Address;
import a2w.jdk.net.UnknownHostException;
import java.util.Arrays;

/** android.net.MacAddress: an EUI-48 address kept in the low 48 bits of a long */
public final class MacAddress implements Parcelable {
  public static final int TYPE_UNICAST = 1;
  public static final int TYPE_MULTICAST = 2;
  public static final int TYPE_BROADCAST = 3;
  private static final int LEN = 6;
  private static final long MASK = 0xffffffffffffL;

  public static final MacAddress BROADCAST_ADDRESS = new MacAddress(MASK);
  /** (hidden) 02:00:00:00:00:00, what apps see instead of a device's real address */
  public static final MacAddress DEFAULT_MAC_ADDRESS = new MacAddress(0x020000000000L);

  private final long mAddr;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public MacAddress(a2w.Hidden hidden) { mAddr = 0; }

  private MacAddress(long addr) { mAddr = addr & MASK; }

  public int getAddressType() {
    if (equals(BROADCAST_ADDRESS)) return TYPE_BROADCAST;
    return (mAddr >> 40 & 0x01) != 0 ? TYPE_MULTICAST : TYPE_UNICAST;
  }

  public boolean isLocallyAssigned() { return (mAddr >> 40 & 0x02) != 0; }

  public byte[] toByteArray() {
    byte[] b = new byte[LEN];
    for (int i = 0; i < LEN; i++) b[i] = (byte) (mAddr >> (8 * (LEN - 1 - i)));
    return b;
  }

  @Override public String toString() {
    StringBuilder sb = new StringBuilder();
    for (byte x : toByteArray()) {
      if (sb.length() > 0) sb.append(':');
      sb.append(String.format("%02x", x & 0xff));
    }
    return sb.toString();
  }

  /** the organizationally unique identifier: the first three bytes */
  public String toOuiString() {
    byte[] b = toByteArray();
    return String.format("%02x:%02x:%02x", b[0] & 0xff, b[1] & 0xff, b[2] & 0xff);
  }

  @Override public int hashCode() { return (int) ((mAddr >> 32) ^ mAddr); }

  @Override public boolean equals(Object o) { return o instanceof MacAddress && ((MacAddress) o).mAddr == mAddr; }

  @Override public int describeContents() { return 0; }

  @Override public void writeToParcel(Parcel out, int flags) { out.writeLong(mAddr); }

  public static final Parcelable.Creator<MacAddress> CREATOR = new Parcelable.Creator<MacAddress>() {
    @Override public MacAddress createFromParcel(Parcel in) { return new MacAddress(in.readLong()); }
    @Override public MacAddress[] newArray(int size) { return new MacAddress[size]; }
  };

  private static long longOf(byte[] b) {
    long v = 0;
    for (byte x : b) v = (v << 8) | (x & 0xff);
    return v;
  }

  public static MacAddress fromString(String addr) {
    if (addr == null) throw new NullPointerException();
    String[] parts = addr.split(":");
    if (parts.length != LEN) throw new IllegalArgumentException(addr + " was not a valid MAC address");
    byte[] b = new byte[LEN];
    for (int i = 0; i < LEN; i++) {
      int x = Integer.valueOf(parts[i], 16);
      if (x < 0 || x > 0xff) throw new IllegalArgumentException(addr + " was not a valid MAC address");
      b[i] = (byte) x;
    }
    return new MacAddress(longOf(b));
  }

  public static MacAddress fromBytes(byte[] addr) {
    if (addr == null) throw new NullPointerException();
    if (addr.length != LEN) throw new IllegalArgumentException(Arrays.toString(addr) + " was not a valid MAC address");
    return new MacAddress(longOf(addr));
  }

  /** fe80:: with the modified EUI-64 interface identifier (universal/local bit flipped, ff:fe in the middle) */
  public Inet6Address getLinkLocalIpv6FromEui48Mac() {
    byte[] mac = toByteArray();
    byte[] a = new byte[16];
    a[0] = (byte) 0xfe;
    a[1] = (byte) 0x80;
    a[8] = (byte) (mac[0] ^ 0x02);
    a[9] = mac[1];
    a[10] = mac[2];
    a[11] = (byte) 0xff;
    a[12] = (byte) 0xfe;
    a[13] = mac[3];
    a[14] = mac[4];
    a[15] = mac[5];
    try {
      return Inet6Address.getByAddress(null, a, 0);
    } catch (UnknownHostException e) {
      return null;
    }
  }

  /** whether this address and base agree on the bits set in mask */
  public boolean matches(MacAddress baseAddress, MacAddress mask) {
    if (baseAddress == null || mask == null) throw new NullPointerException();
    return (mAddr & mask.mAddr) == (baseAddress.mAddr & mask.mAddr);
  }
}
