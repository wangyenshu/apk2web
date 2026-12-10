// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in as Connectivity's
// StaticIpConfiguration: an address, a gateway, DNS servers and search domains.
package android.net;

import a2w.jdk.net.InetAddress;
import android.os.Parcel;
import android.os.Parcelable;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Class that describes static IP configuration. */
public final class StaticIpConfiguration implements Parcelable {
  private LinkAddress ipAddress;
  private InetAddress gateway;
  private final ArrayList<InetAddress> dnsServers = new ArrayList<>();
  private String domains;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public StaticIpConfiguration(a2w.Hidden hidden) { }
  /** @hide */
  public StaticIpConfiguration() { }
  /** @hide */
  public StaticIpConfiguration(StaticIpConfiguration source) {
    if (source != null) {
      ipAddress = source.ipAddress;
      gateway = source.gateway;
      dnsServers.addAll(source.dnsServers);
      domains = source.domains;
    }
  }

  public LinkAddress getIpAddress() { return ipAddress; }
  public InetAddress getGateway() { return gateway; }
  public List<InetAddress> getDnsServers() { return new ArrayList<>(dnsServers); }
  public String getDomains() { return domains; }

  /** Helper class to build a new instance of StaticIpConfiguration. */
  public static final class Builder {
    private LinkAddress mIpAddress;
    private InetAddress mGateway;
    private Iterable<InetAddress> mDnsServers;
    private String mDomains;

    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Builder(a2w.Hidden hidden) { }
    public Builder() { }
    public Builder setIpAddress(LinkAddress ipAddress) {
      if (ipAddress != null) Objects.requireNonNull(ipAddress.getAddress());
      mIpAddress = ipAddress;
      return this;
    }
    public Builder setGateway(InetAddress gateway) {
      mGateway = gateway;
      return this;
    }
    public Builder setDnsServers(Iterable<InetAddress> dnsServers) {
      Objects.requireNonNull(dnsServers);
      mDnsServers = dnsServers;
      return this;
    }
    public Builder setDomains(String newDomains) {
      mDomains = newDomains;
      return this;
    }
    public StaticIpConfiguration build() {
      StaticIpConfiguration config = new StaticIpConfiguration();
      config.ipAddress = mIpAddress;
      config.gateway = mGateway;
      if (mDnsServers != null) for (InetAddress server : mDnsServers) config.dnsServers.add(server);
      config.domains = mDomains;
      return config;
    }
  }

  @Override public String toString() {
    StringBuilder str = new StringBuilder();
    str.append("IP address ");
    if (ipAddress != null) str.append(ipAddress).append(" ");
    str.append("Gateway ");
    if (gateway != null) str.append(gateway.getHostAddress()).append(" ");
    str.append(" DNS servers: [");
    for (InetAddress dnsServer : dnsServers) str.append(" ").append(dnsServer.getHostAddress());
    str.append(" ] Domains ");
    if (domains != null) str.append(domains);
    return str.toString();
  }
  @Override public int hashCode() {
    int result = 13;
    result = 47 * result + (ipAddress == null ? 0 : ipAddress.hashCode());
    result = 47 * result + (gateway == null ? 0 : gateway.hashCode());
    result = 47 * result + (domains == null ? 0 : domains.hashCode());
    result = 47 * result + dnsServers.hashCode();
    return result;
  }
  @Override public boolean equals(Object obj) {
    if (this == obj) return true;
    if (!(obj instanceof StaticIpConfiguration)) return false;
    StaticIpConfiguration other = (StaticIpConfiguration) obj;
    return Objects.equals(ipAddress, other.ipAddress) && Objects.equals(gateway, other.gateway)
        && dnsServers.equals(other.dnsServers) && Objects.equals(domains, other.domains);
  }

  @Override public int describeContents() { return 0; }
  private static void writeAddress(Parcel dest, InetAddress a) { dest.writeByteArray(a == null ? null : a.getAddress()); }
  private static InetAddress readAddress(Parcel in) {
    byte[] b = in.createByteArray();
    if (b == null) return null;
    try { return InetAddress.getByAddress(b); } catch (a2w.jdk.net.UnknownHostException e) { return null; }
  }
  @Override public void writeToParcel(Parcel dest, int flags) {
    dest.writeParcelable(ipAddress, flags);
    writeAddress(dest, gateway);
    dest.writeInt(dnsServers.size());
    for (InetAddress dnsServer : dnsServers) writeAddress(dest, dnsServer);
    dest.writeString(domains);
  }
  public static final Parcelable.Creator<StaticIpConfiguration> CREATOR = new Parcelable.Creator<StaticIpConfiguration>() {
    public StaticIpConfiguration createFromParcel(Parcel in) {
      StaticIpConfiguration s = new StaticIpConfiguration();
      s.ipAddress = in.readParcelable(LinkAddress.class.getClassLoader(), LinkAddress.class);
      s.gateway = readAddress(in);
      int size = in.readInt();
      for (int i = 0; i < size; i++) s.dnsServers.add(readAddress(in));
      s.domains = in.readString();
      return s;
    }
    public StaticIpConfiguration[] newArray(int size) { return new StaticIpConfiguration[size]; }
  };
}
