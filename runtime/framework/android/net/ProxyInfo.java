package android.net;

import android.os.Parcel;
import android.os.Parcelable;
import android.text.TextUtils;
import java.util.List;
import java.util.Locale;

/** android.net.ProxyInfo: a direct proxy (host, port, hosts it is not used for) or a PAC script's URL */
public class ProxyInfo implements Parcelable {
  private final String mHost;
  private final int mPort;
  private final String mExclusionList;
  private final String[] mParsedExclusionList;
  private final Uri mPacFileUrl;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public ProxyInfo(a2w.Hidden hidden) { this(null, 0, "", Uri.EMPTY); }

  public ProxyInfo(ProxyInfo source) {
    this(source == null ? null : source.mHost, source == null ? 0 : source.mPort, source == null ? "" : source.mExclusionList,
        source == null ? Uri.EMPTY : source.mPacFileUrl);
  }

  /** (hidden API) */
  public ProxyInfo(String host, int port, String exclList) { this(host, port, exclList, Uri.EMPTY); }

  private ProxyInfo(String host, int port, String exclList, Uri pac) {
    mHost = host;
    mPort = port;
    mExclusionList = exclList == null ? "" : exclList.toLowerCase(Locale.ROOT);
    mParsedExclusionList = parse(mExclusionList);
    mPacFileUrl = pac == null ? Uri.EMPTY : pac;
  }

  private static String[] parse(String list) {
    if (list == null || list.isEmpty()) return new String[0];
    return list.split(",");
  }

  public static ProxyInfo buildDirectProxy(String host, int port) { return new ProxyInfo(host, port, null); }

  public static ProxyInfo buildDirectProxy(String host, int port, List<String> exclList) {
    String[] l = exclList.toArray(new String[0]);
    return new ProxyInfo(host, port, TextUtils.join(",", l));
  }

  public static ProxyInfo buildPacProxy(Uri pacUri) { return new ProxyInfo(null, -1, null, pacUri); }

  public static ProxyInfo buildPacProxy(Uri pacUrl, int port) {
    if (pacUrl == null) throw new NullPointerException();
    return new ProxyInfo("localhost", port, null, pacUrl);
  }

  public String getHost() { return mHost; }

  public int getPort() { return mPort; }

  public Uri getPacFileUrl() { return mPacFileUrl; }

  public String[] getExclusionList() { return mParsedExclusionList; }

  /** a PAC proxy, or a host and port in range whose exclusion list names hosts */
  public boolean isValid() {
    if (!Uri.EMPTY.equals(mPacFileUrl)) return true;
    if (TextUtils.isEmpty(mHost) || mPort <= 0 || mPort > 65535) return false;
    if (!mHost.matches("^$|^[a-zA-Z0-9]+(\\-[a-zA-Z0-9]+)*(\\.[a-zA-Z0-9]+(\\-[a-zA-Z0-9]+)*)*$")) return false;
    for (String e : mParsedExclusionList) {
      if (!e.matches("^$|^[a-zA-Z0-9*]+(\\-[a-zA-Z0-9*]+)*(\\.[a-zA-Z0-9*]+(\\-[a-zA-Z0-9*]+)*)*$")) return false;
    }
    return true;
  }

  @Override public String toString() {
    StringBuilder sb = new StringBuilder();
    if (!Uri.EMPTY.equals(mPacFileUrl)) sb.append("PAC Script: ").append(mPacFileUrl);
    if (mHost != null) {
      sb.append('[').append(mHost).append("] ").append(mPort);
      if (mExclusionList != null) sb.append(" xl=").append(mExclusionList);
    } else {
      sb.append("[ProxyProperties.mHost == null]");
    }
    return sb.toString();
  }

  @Override public boolean equals(Object o) {
    if (!(o instanceof ProxyInfo)) return false;
    ProxyInfo p = (ProxyInfo) o;
    if (!Uri.EMPTY.equals(mPacFileUrl)) return mPacFileUrl.equals(p.mPacFileUrl) && mPort == p.mPort;
    if (!Uri.EMPTY.equals(p.mPacFileUrl)) return false;
    if (mExclusionList != null && !mExclusionList.equals(p.mExclusionList)) return false;
    if (mHost != null && p.mHost != null && !mHost.equals(p.mHost)) return false;
    if ((mHost == null) != (p.mHost == null)) return false;
    return mPort == p.mPort;
  }

  @Override public int hashCode() {
    return (mHost == null ? 0 : mHost.hashCode()) + (mExclusionList == null ? 0 : mExclusionList.hashCode()) + mPort;
  }

  @Override public int describeContents() { return 0; }

  @Override public void writeToParcel(Parcel dest, int flags) {
    dest.writeString(mHost);
    dest.writeInt(mPort);
    dest.writeString(mExclusionList);
    dest.writeString(mPacFileUrl.toString());
  }

  public static final Creator<ProxyInfo> CREATOR = new Creator<ProxyInfo>() {
    @Override public ProxyInfo createFromParcel(Parcel in) {
      String host = in.readString();
      int port = in.readInt();
      String excl = in.readString();
      String pac = in.readString();
      return new ProxyInfo(host, port, excl, pac == null || pac.isEmpty() ? Uri.EMPTY : Uri.parse(pac));
    }
    @Override public ProxyInfo[] newArray(int size) { return new ProxyInfo[size]; }
  };
}
