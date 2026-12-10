package android.net;

import android.os.Parcel;
import android.os.Parcelable;

/** A network the page is connected through; a reconnection, or a change of type, is a new network. */
public class Network implements Parcelable {
  private static final long HANDLE_MAGIC = 0xcafedL;
  private static final int HANDLE_MAGIC_SIZE = 32;
  final int netId;
  Network(int netId) { this.netId = netId; }
  /** (hidden) the network's id */
  public int getNetId() { return netId; }
  /** addresses of a host: the page cannot resolve names, so only literal addresses and localhost */
  public a2w.jdk.net.InetAddress[] getAllByName(String host) throws a2w.jdk.net.UnknownHostException { return a2w.jdk.net.InetAddress.getAllByName(host); }
  public a2w.jdk.net.InetAddress getByName(String host) throws a2w.jdk.net.UnknownHostException { return a2w.jdk.net.InetAddress.getByName(host); }
  public a2w.jdk.javax.net.SocketFactory getSocketFactory() { return a2w.jdk.javax.net.SocketFactory.getDefault(); }
  /** a connection over this network: the page's (fetch/XMLHttpRequest) */
  public java.net.URLConnection openConnection(java.net.URL url) throws java.io.IOException { return url.openConnection(); }
  public java.net.URLConnection openConnection(java.net.URL url, a2w.jdk.net.Proxy proxy) throws java.io.IOException {
    if (proxy == null) throw new IllegalArgumentException("proxy is null");
    return url.openConnection();   // the browser decides the proxy
  }
  public void bindSocket(a2w.jdk.net.DatagramSocket socket) throws java.io.IOException { throw new a2w.jdk.net.SocketException("no sockets on the page"); }
  public void bindSocket(a2w.jdk.net.Socket socket) throws java.io.IOException { throw new a2w.jdk.net.SocketException("no sockets on the page"); }
  public void bindSocket(a2w.jdk.FileDescriptor fd) throws java.io.IOException { throw new a2w.jdk.net.SocketException("no sockets on the page"); }
  public long getNetworkHandle() { return netId == 0 ? 0 : ((long) netId << HANDLE_MAGIC_SIZE) | HANDLE_MAGIC; }
  public static Network fromNetworkHandle(long networkHandle) {
    if (networkHandle == 0) throw new IllegalArgumentException("Network.fromNetworkHandle refusing to instantiate NETID_UNSET Network.");
    if ((networkHandle & ((1L << HANDLE_MAGIC_SIZE) - 1)) != HANDLE_MAGIC) throw new IllegalArgumentException("Value passed to fromNetworkHandle() is not a network handle.");
    return new Network((int) (networkHandle >>> HANDLE_MAGIC_SIZE));
  }
  @Override public boolean equals(Object obj) { return obj instanceof Network && ((Network) obj).netId == netId; }
  @Override public int hashCode() { return netId * 11; }
  @Override public String toString() { return Integer.toString(netId); }
  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel dest, int flags) { dest.writeInt(netId); }
  public static final Parcelable.Creator<Network> CREATOR = new Parcelable.Creator<Network>() {
    @Override public Network createFromParcel(Parcel in) { return new Network(in.readInt()); }
    @Override public Network[] newArray(int size) { return new Network[size]; }
  };
}
