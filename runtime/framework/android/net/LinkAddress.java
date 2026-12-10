package android.net;

import a2w.jdk.net.Inet4Address;
import a2w.jdk.net.InetAddress;

/** An address on a link: the address, its prefix length, flags (IFA_F_*) and scope (RT_SCOPE_*). */
public class LinkAddress implements android.os.Parcelable {
  static final int RT_SCOPE_UNIVERSE = 0, RT_SCOPE_SITE = 200, RT_SCOPE_LINK = 253, RT_SCOPE_HOST = 254;
  private final InetAddress address;
  private final int prefixLength, flags, scope;
  /** (hidden in Android) */
  public LinkAddress(InetAddress address, int prefixLength, int flags, int scope) {
    if (address == null || address.isMulticastAddress() || prefixLength < 0 || prefixLength > (address instanceof Inet4Address ? 32 : 128)) {
      throw new IllegalArgumentException("Bad LinkAddress params " + address + "/" + prefixLength);
    }
    this.address = address;
    this.prefixLength = prefixLength;
    this.flags = flags;
    this.scope = scope;
  }
  /** (hidden in Android) */
  public LinkAddress(InetAddress address, int prefixLength) { this(address, prefixLength, 0, scopeForUnicastAddress(address)); }
  /** (hidden in Android) "address/length" */
  public LinkAddress(String address) {
    this(InetAddress.parseNumericAddress(address.substring(0, address.indexOf('/'))), Integer.parseInt(address.substring(address.indexOf('/') + 1)));
  }
  static int scopeForUnicastAddress(InetAddress addr) {
    if (addr == null) return RT_SCOPE_UNIVERSE;
    if (addr.isAnyLocalAddress()) return RT_SCOPE_HOST;
    if (addr.isLoopbackAddress() || addr.isLinkLocalAddress()) return RT_SCOPE_LINK;
    if (!(addr instanceof Inet4Address) && addr.isSiteLocalAddress()) return RT_SCOPE_SITE;
    return RT_SCOPE_UNIVERSE;
  }
  public InetAddress getAddress() { return address; }
  /** (hidden) a global, preferred address: universe scope, not a unique local IPv6 address, not deprecated or failed, not tentative unless optimistic (AOSP's test) */
  public boolean isGlobalPreferred() {
    byte[] b = address.getAddress();
    boolean ula = address instanceof a2w.jdk.net.Inet6Address && (b[0] & 0xfe) == 0xfc;
    final int dadFailed = 0x08, deprecated = 0x20, tentative = 0x40, optimistic = 0x04;
    return scope == 0 && !ula && (flags & (dadFailed | deprecated)) == 0 && ((flags & tentative) == 0 || (flags & optimistic) != 0);
  }
  /** (system API) whether the address is IPv4 or IPv6 */
  public boolean isIpv4() { return address instanceof a2w.jdk.net.Inet4Address; }
  public boolean isIpv6() { return address instanceof a2w.jdk.net.Inet6Address; }
  public int getPrefixLength() { return prefixLength; }
  public int getFlags() { return flags; }
  public int getScope() { return scope; }
  @Override public String toString() { return address.getHostAddress() + "/" + prefixLength; }
  @Override public boolean equals(Object obj) {
    if (!(obj instanceof LinkAddress that)) return false;
    return address.equals(that.address) && prefixLength == that.prefixLength && flags == that.flags && scope == that.scope;
  }
  @Override public int hashCode() { return address.hashCode() + 11 * prefixLength + 19 * flags + 43 * scope; }
  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(android.os.Parcel dest, int flags) {
    dest.writeByteArray(address.getAddress());
    dest.writeInt(prefixLength);
    dest.writeInt(this.flags);
    dest.writeInt(scope);
  }
  public static final Creator<LinkAddress> CREATOR = new Creator<LinkAddress>() {
    @Override public LinkAddress createFromParcel(android.os.Parcel in) {
      InetAddress a;
      try { a = InetAddress.getByAddress(in.createByteArray()); } catch (a2w.jdk.net.UnknownHostException e) { throw new IllegalArgumentException(e); }
      return new LinkAddress(a, in.readInt(), in.readInt(), in.readInt());
    }
    @Override public LinkAddress[] newArray(int size) { return new LinkAddress[size]; }
  };
}
