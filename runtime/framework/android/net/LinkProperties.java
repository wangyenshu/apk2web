package android.net;

import android.os.Parcel;
import android.os.Parcelable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** The link a network runs over: interface, addresses, DNS servers, routes, MTU and proxy. */
public final class LinkProperties implements Parcelable {
  private String mIfaceName, mDomains, mPrivateDnsServerName;
  private final ArrayList<LinkAddress> mLinkAddresses = new ArrayList<>();
  private final ArrayList<a2w.jdk.net.InetAddress> mDnses = new ArrayList<>();
  private final ArrayList<RouteInfo> mRoutes = new ArrayList<>();
  private a2w.jdk.net.Inet4Address mDhcpServerAddress;
  private boolean mUsePrivateDns, mWakeOnLanSupported;
  private int mMtu;
  private ProxyInfo mHttpProxy;
  private IpPrefix mNat64Prefix;
  public LinkProperties() {}
  public void setInterfaceName(String iface) { mIfaceName = iface; }
  public String getInterfaceName() { return mIfaceName; }
  public List<LinkAddress> getLinkAddresses() { return new ArrayList<>(mLinkAddresses); }
  /** (hidden) the addresses of the link and its stacked links (the page's link has none stacked) */
  public List<LinkAddress> getAllLinkAddresses() { return getLinkAddresses(); }
  /** (hidden) whether the link has a global preferred IPv6 address */
  public boolean hasGlobalIpv6Address() {
    for (LinkAddress a : mLinkAddresses) if (a.getAddress() instanceof a2w.jdk.net.Inet6Address && a.isGlobalPreferred()) return true;
    return false;
  }
  public void setLinkAddresses(Collection<LinkAddress> addresses) { mLinkAddresses.clear(); mLinkAddresses.addAll(addresses); }
  public void setDnsServers(Collection<a2w.jdk.net.InetAddress> dnsServers) { mDnses.clear(); mDnses.addAll(dnsServers); }
  public List<a2w.jdk.net.InetAddress> getDnsServers() { return new ArrayList<>(mDnses); }
  public boolean isPrivateDnsActive() { return mUsePrivateDns; }
  public void setDhcpServerAddress(a2w.jdk.net.Inet4Address serverAddress) { mDhcpServerAddress = serverAddress; }
  public a2w.jdk.net.Inet4Address getDhcpServerAddress() { return mDhcpServerAddress; }
  public String getPrivateDnsServerName() { return mPrivateDnsServerName; }
  public void setDomains(String domains) { mDomains = domains; }
  public String getDomains() { return mDomains; }
  public void setMtu(int mtu) { mMtu = mtu; }
  public int getMtu() { return mMtu; }
  public boolean addRoute(RouteInfo route) {
    if (route == null || mRoutes.contains(route)) return false;
    mRoutes.add(route);
    return true;
  }
  public List<RouteInfo> getRoutes() { return new ArrayList<>(mRoutes); }
  public void setHttpProxy(ProxyInfo proxy) { mHttpProxy = proxy; }
  public ProxyInfo getHttpProxy() { return mHttpProxy; }
  public IpPrefix getNat64Prefix() { return mNat64Prefix; }
  public void setNat64Prefix(IpPrefix prefix) { mNat64Prefix = prefix; }
  public boolean isWakeOnLanSupported() { return mWakeOnLanSupported; }
  public void clear() {
    mIfaceName = null; mDomains = null; mPrivateDnsServerName = null; mLinkAddresses.clear(); mDnses.clear(); mRoutes.clear();
    mDhcpServerAddress = null; mUsePrivateDns = false; mWakeOnLanSupported = false; mMtu = 0; mHttpProxy = null; mNat64Prefix = null;
  }
  @Override public String toString() {
    StringBuilder sb = new StringBuilder("{");
    if (mIfaceName != null) sb.append("InterfaceName: ").append(mIfaceName).append(' ');
    sb.append("LinkAddresses: ").append(mLinkAddresses).append(' ');
    sb.append("DnsAddresses: ").append(mDnses).append(' ');
    if (mUsePrivateDns) sb.append("UsePrivateDns: true ");
    if (mPrivateDnsServerName != null) sb.append("PrivateDnsServerName: ").append(mPrivateDnsServerName).append(' ');
    if (mDomains != null) sb.append("Domains: ").append(mDomains).append(' ');
    if (mMtu != 0) sb.append("MTU: ").append(mMtu).append(' ');
    if (mWakeOnLanSupported) sb.append("WakeOnLanSupported: true ");
    if (mDhcpServerAddress != null) sb.append("ServerAddress: ").append(mDhcpServerAddress).append(' ');
    sb.append("Routes: ").append(mRoutes).append(' ');
    if (mHttpProxy != null) sb.append("HttpProxy: ").append(mHttpProxy).append(' ');
    if (mNat64Prefix != null) sb.append("Nat64Prefix: ").append(mNat64Prefix).append(' ');
    return sb.append("}").toString();
  }
  @Override public boolean equals(Object obj) {
    if (!(obj instanceof LinkProperties)) return false;
    LinkProperties o = (LinkProperties) obj;
    return java.util.Objects.equals(mIfaceName, o.mIfaceName) && java.util.Objects.equals(mDomains, o.mDomains) && mMtu == o.mMtu
        && mLinkAddresses.equals(o.mLinkAddresses) && mDnses.equals(o.mDnses) && mRoutes.equals(o.mRoutes) && mUsePrivateDns == o.mUsePrivateDns
        && java.util.Objects.equals(mPrivateDnsServerName, o.mPrivateDnsServerName) && java.util.Objects.equals(mHttpProxy, o.mHttpProxy)
        && java.util.Objects.equals(mNat64Prefix, o.mNat64Prefix) && java.util.Objects.equals(mDhcpServerAddress, o.mDhcpServerAddress)
        && mWakeOnLanSupported == o.mWakeOnLanSupported;
  }
  @Override public int hashCode() {
    return java.util.Objects.hash(mIfaceName, mDomains, mMtu, mLinkAddresses, mDnses, mRoutes, mUsePrivateDns, mPrivateDnsServerName, mHttpProxy, mNat64Prefix);
  }
  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel dest, int flags) {
    dest.writeString(mIfaceName); dest.writeString(mDomains); dest.writeString(mPrivateDnsServerName); dest.writeInt(mMtu);
    dest.writeInt(mUsePrivateDns ? 1 : 0); dest.writeInt(mWakeOnLanSupported ? 1 : 0);
  }
  public static final Parcelable.Creator<LinkProperties> CREATOR = new Parcelable.Creator<LinkProperties>() {
    @Override public LinkProperties createFromParcel(Parcel in) {
      LinkProperties lp = new LinkProperties();
      lp.mIfaceName = in.readString(); lp.mDomains = in.readString(); lp.mPrivateDnsServerName = in.readString(); lp.mMtu = in.readInt();
      lp.mUsePrivateDns = in.readInt() != 0; lp.mWakeOnLanSupported = in.readInt() != 0;
      return lp;
    }
    @Override public LinkProperties[] newArray(int size) { return new LinkProperties[size]; }
  };
}
