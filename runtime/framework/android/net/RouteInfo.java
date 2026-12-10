package android.net;

import android.os.Parcel;
import android.os.Parcelable;
import a2w.jdk.net.Inet4Address;
import a2w.jdk.net.InetAddress;
import a2w.jdk.net.UnknownHostException;
import java.util.Objects;

/** android.net.RouteInfo: a destination prefix reached directly or through a gateway, on an interface */
public final class RouteInfo implements Parcelable {
  public static final int RTN_UNICAST = 1;
  public static final int RTN_UNREACHABLE = 7;
  public static final int RTN_THROW = 9;

  private final IpPrefix mDestination;
  private final InetAddress mGateway;
  private final String mInterface;
  private final int mType;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public RouteInfo(a2w.Hidden hidden) { this(null, null, null, RTN_UNICAST); }

  /** (hidden API) a route; a missing destination is the default route of the gateway's family */
  public RouteInfo(IpPrefix destination, InetAddress gateway, String iface, int type) {
    if (type != RTN_UNICAST && type != RTN_UNREACHABLE && type != RTN_THROW) throw new IllegalArgumentException("Unknown route type " + type);
    if (destination == null) {
      boolean v6 = gateway != null && !(gateway instanceof Inet4Address);
      destination = new IpPrefix(new byte[v6 ? 16 : 4], 0);
    }
    if (gateway == null) gateway = any(destination.getAddress() instanceof Inet4Address);
    mDestination = destination;
    mGateway = gateway;
    mInterface = iface;
    mType = type;
  }

  /** (hidden API) */
  public RouteInfo(IpPrefix destination, InetAddress gateway, String iface) { this(destination, gateway, iface, RTN_UNICAST); }

  private static InetAddress any(boolean v4) {
    try {
      return InetAddress.getByAddress(new byte[v4 ? 4 : 16]);
    } catch (UnknownHostException e) {
      throw new IllegalStateException(e);
    }
  }

  public IpPrefix getDestination() { return mDestination; }

  public InetAddress getGateway() { return mGateway; }

  public String getInterface() { return mInterface; }

  public int getType() { return mType; }

  public boolean hasGateway() { return !mGateway.isAnyLocalAddress(); }

  /** a unicast route to everything (prefix length 0) */
  public boolean isDefaultRoute() { return mType == RTN_UNICAST && mDestination.getPrefixLength() == 0; }

  public boolean matches(InetAddress destination) { return destination != null && mDestination.contains(destination); }

  @Override public String toString() {
    String val = mDestination == null ? "" : mDestination.toString();
    if (mType == RTN_UNREACHABLE) val += " unreachable";
    else if (mType == RTN_THROW) val += " throw";
    else {
      val += " ->";
      if (mGateway != null) val += " " + mGateway.getHostAddress();
      if (mInterface != null) val += " " + mInterface;
    }
    return val;
  }

  @Override public boolean equals(Object o) {
    if (this == o) return true;
    if (!(o instanceof RouteInfo)) return false;
    RouteInfo r = (RouteInfo) o;
    return Objects.equals(mDestination, r.mDestination) && Objects.equals(mGateway, r.mGateway) && Objects.equals(mInterface, r.mInterface)
        && mType == r.mType;
  }

  @Override public int hashCode() {
    return mDestination.hashCode() * 41 + (mGateway == null ? 0 : mGateway.hashCode() * 47) + (mInterface == null ? 0 : mInterface.hashCode() * 67)
        + mType * 71;
  }

  @Override public int describeContents() { return 0; }

  @Override public void writeToParcel(Parcel dest, int flags) {
    dest.writeParcelable(mDestination, flags);
    dest.writeByteArray(mGateway == null ? null : mGateway.getAddress());
    dest.writeString(mInterface);
    dest.writeInt(mType);
  }

  public static final Creator<RouteInfo> CREATOR = new Creator<RouteInfo>() {
    @Override public RouteInfo createFromParcel(Parcel in) {
      IpPrefix dest = in.readParcelable(IpPrefix.class.getClassLoader());
      byte[] gw = in.createByteArray();
      InetAddress g = null;
      try {
        if (gw != null) g = InetAddress.getByAddress(gw);
      } catch (UnknownHostException e) {
        // left out
      }
      return new RouteInfo(dest, g, in.readString(), in.readInt());
    }
    @Override public RouteInfo[] newArray(int size) { return new RouteInfo[size]; }
  };
}
