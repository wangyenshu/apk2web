package android.net;

import android.os.Parcel;
import android.os.Parcelable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** What a network can do: transports, capabilities and link bandwidths (as AOSP's bit sets). */
public final class NetworkCapabilities implements Parcelable {
  /** (hidden) what a TransportInfo redacts for apps without the matching permission (AOSP's values) */
  public static final long REDACT_NONE = 0;
  public static final long REDACT_FOR_ACCESS_FINE_LOCATION = 1 << 0;
  public static final long REDACT_FOR_LOCAL_MAC_ADDRESS = 1 << 1;
  public static final long REDACT_FOR_NETWORK_SETTINGS = 1 << 2;
  public static final long REDACT_ALL = -1L;
  public static final int NET_CAPABILITY_CAPTIVE_PORTAL = 17;
  public static final int NET_CAPABILITY_CBS = 5;
  public static final int NET_CAPABILITY_DUN = 2;
  public static final int NET_CAPABILITY_EIMS = 10;
  public static final int NET_CAPABILITY_ENTERPRISE = 29;
  public static final int NET_CAPABILITY_FOREGROUND = 19;
  public static final int NET_CAPABILITY_FOTA = 3;
  public static final int NET_CAPABILITY_HEAD_UNIT = 32;
  public static final int NET_CAPABILITY_IA = 7;
  public static final int NET_CAPABILITY_IMS = 4;
  public static final int NET_CAPABILITY_INTERNET = 12;
  public static final int NET_CAPABILITY_LOCAL_NETWORK = 36;
  public static final int NET_CAPABILITY_MCX = 23;
  public static final int NET_CAPABILITY_MMS = 0;
  public static final int NET_CAPABILITY_MMTEL = 33;
  public static final int NET_CAPABILITY_NOT_CONGESTED = 20;
  public static final int NET_CAPABILITY_NOT_METERED = 11;
  public static final int NET_CAPABILITY_NOT_RESTRICTED = 13;
  public static final int NET_CAPABILITY_NOT_ROAMING = 18;
  public static final int NET_CAPABILITY_NOT_SUSPENDED = 21;
  public static final int NET_CAPABILITY_NOT_VPN = 15;
  public static final int NET_CAPABILITY_PRIORITIZE_BANDWIDTH = 35;
  public static final int NET_CAPABILITY_PRIORITIZE_LATENCY = 34;
  public static final int NET_CAPABILITY_RCS = 8;
  public static final int NET_CAPABILITY_SUPL = 1;
  public static final int NET_CAPABILITY_TEMPORARILY_NOT_METERED = 25;
  public static final int NET_CAPABILITY_TRUSTED = 14;
  public static final int NET_CAPABILITY_VALIDATED = 16;
  public static final int NET_CAPABILITY_WIFI_P2P = 6;
  public static final int NET_CAPABILITY_XCAP = 9;
  public static final int NET_ENTERPRISE_ID_1 = 1;
  public static final int NET_ENTERPRISE_ID_2 = 2;
  public static final int NET_ENTERPRISE_ID_3 = 3;
  public static final int NET_ENTERPRISE_ID_4 = 4;
  public static final int NET_ENTERPRISE_ID_5 = 5;
  public static final int SIGNAL_STRENGTH_UNSPECIFIED = -2147483648;
  public static final int TRANSPORT_BLUETOOTH = 2;
  public static final int TRANSPORT_CELLULAR = 0;
  public static final int TRANSPORT_ETHERNET = 3;
  public static final int TRANSPORT_LOWPAN = 6;
  /** (hidden) a test network */
  public static final int TRANSPORT_TEST = 7;
  public static final int TRANSPORT_SATELLITE = 10;
  public static final int TRANSPORT_THREAD = 9;
  public static final int TRANSPORT_USB = 8;
  public static final int TRANSPORT_VPN = 4;
  public static final int TRANSPORT_WIFI = 1;
  public static final int TRANSPORT_WIFI_AWARE = 5;
  static final long DEFAULT_CAPABILITIES = (1L << NET_CAPABILITY_INTERNET) | (1L << NET_CAPABILITY_NOT_RESTRICTED) | (1L << NET_CAPABILITY_TRUSTED)
      | (1L << NET_CAPABILITY_NOT_VPN);
  static final int LINK_BANDWIDTH_UNSPECIFIED = 0;
  long mTransportTypes, mNetworkCapabilities = DEFAULT_CAPABILITIES, mForbiddenNetworkCapabilities;
  int mLinkUpBandwidthKbps, mLinkDownBandwidthKbps, mSignalStrength = SIGNAL_STRENGTH_UNSPECIFIED, mOwnerUid = -1;
  NetworkSpecifier mNetworkSpecifier;
  TransportInfo mTransportInfo;
  Set<Integer> mSubIds = new HashSet<>();
  int[] mEnterpriseIds = new int[0];

  public NetworkCapabilities() {}
  public NetworkCapabilities(NetworkCapabilities nc) {
    if (nc == null) return;
    mTransportTypes = nc.mTransportTypes; mNetworkCapabilities = nc.mNetworkCapabilities; mForbiddenNetworkCapabilities = nc.mForbiddenNetworkCapabilities;
    mLinkUpBandwidthKbps = nc.mLinkUpBandwidthKbps; mLinkDownBandwidthKbps = nc.mLinkDownBandwidthKbps; mSignalStrength = nc.mSignalStrength;
    mOwnerUid = nc.mOwnerUid; mNetworkSpecifier = nc.mNetworkSpecifier; mTransportInfo = nc.mTransportInfo; mSubIds = new HashSet<>(nc.mSubIds);
    mEnterpriseIds = nc.mEnterpriseIds.clone();
  }

  // ---------------------------------------------------------------- the runtime builds networks' capabilities
  NetworkCapabilities addTransportType(int transportType) { mTransportTypes |= 1L << transportType; return this; }
  NetworkCapabilities removeTransportType(int transportType) { mTransportTypes &= ~(1L << transportType); return this; }
  NetworkCapabilities addCapability(int capability) {
    mNetworkCapabilities |= 1L << capability;
    mForbiddenNetworkCapabilities &= ~(1L << capability);
    return this;
  }
  NetworkCapabilities removeCapability(int capability) { mNetworkCapabilities &= ~(1L << capability); return this; }
  NetworkCapabilities clearCapabilities() { mNetworkCapabilities = 0; mForbiddenNetworkCapabilities = 0; return this; }
  NetworkCapabilities setLinkBandwidths(int upKbps, int downKbps) { mLinkUpBandwidthKbps = upKbps; mLinkDownBandwidthKbps = downKbps; return this; }

  // ---------------------------------------------------------------- reading
  private static int[] bits(long v) {
    int[] r = new int[Long.bitCount(v)];
    int j = 0;
    for (int i = 0; i < 64; i++) if ((v & (1L << i)) != 0) r[j++] = i;
    return r;
  }
  public int[] getCapabilities() { return bits(mNetworkCapabilities); }
  /** (not public before API 33's system API; used by NetworkRequest) */
  int[] getTransportTypes() { return bits(mTransportTypes); }
  public boolean hasCapability(int capability) { return capability >= 0 && capability < 64 && (mNetworkCapabilities & (1L << capability)) != 0; }
  public boolean hasTransport(int transportType) { return transportType >= 0 && transportType < 64 && (mTransportTypes & (1L << transportType)) != 0; }
  boolean hasForbiddenCapability(int capability) { return (mForbiddenNetworkCapabilities & (1L << capability)) != 0; }
  public int getOwnerUid() { return mOwnerUid; }
  public int getLinkUpstreamBandwidthKbps() { return mLinkUpBandwidthKbps; }
  public int getLinkDownstreamBandwidthKbps() { return mLinkDownBandwidthKbps; }
  public NetworkSpecifier getNetworkSpecifier() { return mNetworkSpecifier; }
  public TransportInfo getTransportInfo() { return mTransportInfo; }
  public int getSignalStrength() { return mSignalStrength; }
  public Set<Integer> getSubscriptionIds() { return new HashSet<>(mSubIds); }
  public int[] getEnterpriseIds() {
    if (mEnterpriseIds.length == 0 && hasCapability(NET_CAPABILITY_ENTERPRISE)) return new int[] {NET_ENTERPRISE_ID_1};
    return mEnterpriseIds.clone();
  }
  public boolean hasEnterpriseId(int enterpriseId) {
    for (int e : getEnterpriseIds()) if (e == enterpriseId) return true;
    return false;
  }

  /** whether a network with capabilities nc satisfies these (a request's) */
  boolean satisfiedBy(NetworkCapabilities nc) {
    if (nc == null) return false;
    if (mTransportTypes != 0 && (mTransportTypes & nc.mTransportTypes) == 0) return false;
    if ((nc.mNetworkCapabilities & mNetworkCapabilities) != mNetworkCapabilities) return false;
    if ((nc.mNetworkCapabilities & mForbiddenNetworkCapabilities) != 0) return false;
    if (mLinkUpBandwidthKbps > nc.mLinkUpBandwidthKbps || mLinkDownBandwidthKbps > nc.mLinkDownBandwidthKbps) return false;
    if (mSignalStrength != SIGNAL_STRENGTH_UNSPECIFIED && mSignalStrength > nc.mSignalStrength) return false;
    if (mNetworkSpecifier != null && !mNetworkSpecifier.equals(nc.mNetworkSpecifier)) return false;
    if (!mSubIds.isEmpty() && !nc.mSubIds.containsAll(mSubIds)) return false;
    return true;
  }

  @Override public boolean equals(Object obj) {
    if (!(obj instanceof NetworkCapabilities)) return false;
    NetworkCapabilities o = (NetworkCapabilities) obj;
    return mTransportTypes == o.mTransportTypes && mNetworkCapabilities == o.mNetworkCapabilities
        && mForbiddenNetworkCapabilities == o.mForbiddenNetworkCapabilities && mLinkUpBandwidthKbps == o.mLinkUpBandwidthKbps
        && mLinkDownBandwidthKbps == o.mLinkDownBandwidthKbps && mSignalStrength == o.mSignalStrength && mOwnerUid == o.mOwnerUid
        && java.util.Objects.equals(mNetworkSpecifier, o.mNetworkSpecifier) && java.util.Objects.equals(mTransportInfo, o.mTransportInfo)
        && mSubIds.equals(o.mSubIds) && Arrays.equals(mEnterpriseIds, o.mEnterpriseIds);
  }
  @Override public int hashCode() {
    return (int) (mNetworkCapabilities & 0xFFFFFFFF) + ((int) (mNetworkCapabilities >> 32) * 3) + ((int) (mForbiddenNetworkCapabilities & 0xFFFFFFFF) * 5)
        + ((int) (mTransportTypes & 0xFFFFFFFF) * 11) + ((int) (mTransportTypes >> 32) * 13) + mLinkUpBandwidthKbps * 17 + mLinkDownBandwidthKbps * 19
        + java.util.Objects.hashCode(mNetworkSpecifier) * 23 + mSignalStrength * 29 + mOwnerUid * 31 + mSubIds.hashCode() * 37;
  }

  static final String[] TRANSPORT_NAMES = {"CELLULAR", "WIFI", "BLUETOOTH", "ETHERNET", "VPN", "WIFI_AWARE", "LOWPAN", "TEST", "USB", "THREAD", "SATELLITE"};
  static String capabilityName(int c) {
    switch (c) {
      case NET_CAPABILITY_MMS: return "MMS";
      case NET_CAPABILITY_SUPL: return "SUPL";
      case NET_CAPABILITY_DUN: return "DUN";
      case NET_CAPABILITY_FOTA: return "FOTA";
      case NET_CAPABILITY_IMS: return "IMS";
      case NET_CAPABILITY_CBS: return "CBS";
      case NET_CAPABILITY_WIFI_P2P: return "WIFI_P2P";
      case NET_CAPABILITY_IA: return "IA";
      case NET_CAPABILITY_RCS: return "RCS";
      case NET_CAPABILITY_XCAP: return "XCAP";
      case NET_CAPABILITY_EIMS: return "EIMS";
      case NET_CAPABILITY_NOT_METERED: return "NOT_METERED";
      case NET_CAPABILITY_INTERNET: return "INTERNET";
      case NET_CAPABILITY_NOT_RESTRICTED: return "NOT_RESTRICTED";
      case NET_CAPABILITY_TRUSTED: return "TRUSTED";
      case NET_CAPABILITY_NOT_VPN: return "NOT_VPN";
      case NET_CAPABILITY_VALIDATED: return "VALIDATED";
      case NET_CAPABILITY_CAPTIVE_PORTAL: return "CAPTIVE_PORTAL";
      case NET_CAPABILITY_NOT_ROAMING: return "NOT_ROAMING";
      case NET_CAPABILITY_FOREGROUND: return "FOREGROUND";
      case NET_CAPABILITY_NOT_CONGESTED: return "NOT_CONGESTED";
      case NET_CAPABILITY_NOT_SUSPENDED: return "NOT_SUSPENDED";
      case NET_CAPABILITY_MCX: return "MCX";
      case NET_CAPABILITY_TEMPORARILY_NOT_METERED: return "TEMPORARILY_NOT_METERED";
      case NET_CAPABILITY_ENTERPRISE: return "ENTERPRISE";
      case NET_CAPABILITY_HEAD_UNIT: return "HEAD_UNIT";
      case NET_CAPABILITY_MMTEL: return "MMTEL";
      case NET_CAPABILITY_PRIORITIZE_LATENCY: return "PRIORITIZE_LATENCY";
      case NET_CAPABILITY_PRIORITIZE_BANDWIDTH: return "PRIORITIZE_BANDWIDTH";
      case NET_CAPABILITY_LOCAL_NETWORK: return "LOCAL_NETWORK";
      default: return Integer.toString(c);
    }
  }
  @Override public String toString() {
    StringBuilder sb = new StringBuilder("[");
    if (mTransportTypes != 0) {
      sb.append(" Transports: ");
      int[] t = getTransportTypes();
      for (int i = 0; i < t.length; i++) sb.append(i == 0 ? "" : "|").append(t[i] < TRANSPORT_NAMES.length ? TRANSPORT_NAMES[t[i]] : Integer.toString(t[i]));
    }
    if (mNetworkCapabilities != 0) {
      sb.append(" Capabilities: ");
      int[] c = getCapabilities();
      for (int i = 0; i < c.length; i++) sb.append(i == 0 ? "" : "&").append(capabilityName(c[i]));
    }
    if (mForbiddenNetworkCapabilities != 0) {
      sb.append(" Forbidden: ");
      int[] c = bits(mForbiddenNetworkCapabilities);
      for (int i = 0; i < c.length; i++) sb.append(i == 0 ? "" : "&").append(capabilityName(c[i]));
    }
    if (mLinkUpBandwidthKbps > 0) sb.append(" LinkUpBandwidth>=").append(mLinkUpBandwidthKbps).append("Kbps");
    if (mLinkDownBandwidthKbps > 0) sb.append(" LinkDnBandwidth>=").append(mLinkDownBandwidthKbps).append("Kbps");
    if (mNetworkSpecifier != null) sb.append(" Specifier: <").append(mNetworkSpecifier).append(">");
    if (mTransportInfo != null) sb.append(" TransportInfo: <").append(mTransportInfo).append(">");
    if (mSignalStrength != SIGNAL_STRENGTH_UNSPECIFIED) sb.append(" SignalStrength: ").append(mSignalStrength);
    if (mOwnerUid != -1) sb.append(" OwnerUid: ").append(mOwnerUid);
    if (!mSubIds.isEmpty()) sb.append(" SubscriptionIds: ").append(mSubIds);
    return sb.append(" ]").toString();
  }
  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel dest, int flags) {
    dest.writeLong(mNetworkCapabilities); dest.writeLong(mForbiddenNetworkCapabilities); dest.writeLong(mTransportTypes);
    dest.writeInt(mLinkUpBandwidthKbps); dest.writeInt(mLinkDownBandwidthKbps); dest.writeInt(mSignalStrength); dest.writeInt(mOwnerUid);
    int[] subs = new int[mSubIds.size()];
    int i = 0;
    for (int s : mSubIds) subs[i++] = s;
    dest.writeIntArray(subs);
    dest.writeIntArray(mEnterpriseIds);
  }
  public static final Parcelable.Creator<NetworkCapabilities> CREATOR = new Parcelable.Creator<NetworkCapabilities>() {
    @Override public NetworkCapabilities createFromParcel(Parcel in) {
      NetworkCapabilities nc = new NetworkCapabilities();
      nc.mNetworkCapabilities = in.readLong(); nc.mForbiddenNetworkCapabilities = in.readLong(); nc.mTransportTypes = in.readLong();
      nc.mLinkUpBandwidthKbps = in.readInt(); nc.mLinkDownBandwidthKbps = in.readInt(); nc.mSignalStrength = in.readInt(); nc.mOwnerUid = in.readInt();
      for (int s : in.createIntArray()) nc.mSubIds.add(s);
      nc.mEnterpriseIds = in.createIntArray();
      return nc;
    }
    @Override public NetworkCapabilities[] newArray(int size) { return new NetworkCapabilities[size]; }
  };
}
