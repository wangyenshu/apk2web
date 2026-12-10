package android.net;

import android.os.Parcel;
import android.os.Parcelable;
import java.util.Set;

/** What an app asks of a network: the capabilities and transports it needs. */
public class NetworkRequest implements Parcelable {
  final NetworkCapabilities networkCapabilities;
  private static int sNextId = 1;
  final int requestId;
  NetworkRequest(NetworkCapabilities nc) { networkCapabilities = nc; requestId = sNextId++; }
  public boolean hasCapability(int capability) { return networkCapabilities.hasCapability(capability); }
  public boolean hasTransport(int transportType) { return networkCapabilities.hasTransport(transportType); }
  public int[] getCapabilities() { return networkCapabilities.getCapabilities(); }
  public int[] getTransportTypes() { return networkCapabilities.getTransportTypes(); }
  public NetworkSpecifier getNetworkSpecifier() { return networkCapabilities.getNetworkSpecifier(); }
  public Set<Integer> getSubscriptionIds() { return networkCapabilities.getSubscriptionIds(); }
  public boolean canBeSatisfiedBy(NetworkCapabilities nc) { return networkCapabilities.satisfiedBy(nc); }
  @Override public String toString() { return "NetworkRequest [ LISTEN id=" + requestId + ", " + networkCapabilities + " ]"; }
  @Override public boolean equals(Object obj) {
    return obj instanceof NetworkRequest && ((NetworkRequest) obj).networkCapabilities.equals(networkCapabilities);
  }
  @Override public int hashCode() { return networkCapabilities.hashCode(); }
  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel dest, int flags) { networkCapabilities.writeToParcel(dest, flags); }
  public static final Parcelable.Creator<NetworkRequest> CREATOR = new Parcelable.Creator<NetworkRequest>() {
    @Override public NetworkRequest createFromParcel(Parcel in) { return new NetworkRequest(NetworkCapabilities.CREATOR.createFromParcel(in)); }
    @Override public NetworkRequest[] newArray(int size) { return new NetworkRequest[size]; }
  };

  public static class Builder {
    private final NetworkCapabilities mNetworkCapabilities;
    public Builder() { mNetworkCapabilities = new NetworkCapabilities(); mNetworkCapabilities.mOwnerUid = -1; }
    public Builder(NetworkRequest request) { mNetworkCapabilities = new NetworkCapabilities(request.networkCapabilities); }
    public NetworkRequest build() { return new NetworkRequest(new NetworkCapabilities(mNetworkCapabilities)); }
    public Builder addCapability(int capability) { mNetworkCapabilities.addCapability(capability); return this; }
    public Builder removeCapability(int capability) { mNetworkCapabilities.removeCapability(capability); return this; }
    public Builder clearCapabilities() { mNetworkCapabilities.clearCapabilities(); return this; }
    public Builder addTransportType(int transportType) { mNetworkCapabilities.addTransportType(transportType); return this; }
    public Builder removeTransportType(int transportType) { mNetworkCapabilities.removeTransportType(transportType); return this; }
    @Deprecated public Builder setNetworkSpecifier(String networkSpecifier) {
      if (networkSpecifier == null) return setNetworkSpecifier((NetworkSpecifier) null);
      try {
        int subId = Integer.parseInt(networkSpecifier);
        return setNetworkSpecifier(new TelephonyNetworkSpecifier.Builder().setSubscriptionId(subId).build());
      } catch (NumberFormatException e) {
        throw new IllegalArgumentException("Network specifier must be an integer subscription id: " + networkSpecifier);
      }
    }
    public Builder setNetworkSpecifier(NetworkSpecifier networkSpecifier) { mNetworkCapabilities.mNetworkSpecifier = networkSpecifier; return this; }
    public Builder setSubscriptionIds(Set<Integer> subIds) { mNetworkCapabilities.mSubIds = new java.util.HashSet<>(subIds); return this; }
    public Builder setIncludeOtherUidNetworks(boolean include) { return this; }   // only the app's own networks exist here
  }
}
