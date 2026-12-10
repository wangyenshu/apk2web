package android.net;

/**
 * Network statistics of the page. Received bytes are what the browser reports through the Resource Timing API
 * (responses from other origins without Timing-Allow-Origin count 0), and received packets are responses; what was
 * sent is not known ({@link #UNSUPPORTED}). Everything counts toward the app's own uid and the active interface.
 * Thread tags and uids are kept per thread, as the platform keeps them, and only label traffic.
 */
public class TrafficStats {
  public static final int UNSUPPORTED = -1;
  private static final ThreadLocal<Integer> sTag = new ThreadLocal<>(), sUid = new ThreadLocal<>();
  public TrafficStats() {}

  public static void setThreadStatsTag(int tag) { sTag.set(tag); }
  public static int getAndSetThreadStatsTag(int tag) { int old = getThreadStatsTag(); sTag.set(tag); return old; }
  public static int getThreadStatsTag() { Integer t = sTag.get(); return t == null ? 0 : t; }
  public static void clearThreadStatsTag() { sTag.set(0); }
  public static void setThreadStatsUid(int uid) { sUid.set(uid); }
  public static int getThreadStatsUid() { Integer u = sUid.get(); return u == null ? -1 : u; }
  public static void clearThreadStatsUid() { sUid.set(-1); }
  /** sockets are not available on the page; tagging one only labels traffic, so it does nothing here */
  public static void tagSocket(a2w.jdk.net.Socket socket) throws a2w.jdk.net.SocketException {}
  public static void untagSocket(a2w.jdk.net.Socket socket) throws a2w.jdk.net.SocketException {}
  public static void tagDatagramSocket(a2w.jdk.net.DatagramSocket socket) throws a2w.jdk.net.SocketException {}
  public static void untagDatagramSocket(a2w.jdk.net.DatagramSocket socket) throws a2w.jdk.net.SocketException {}
  public static void tagFileDescriptor(a2w.jdk.FileDescriptor fd) throws java.io.IOException {}
  public static void untagFileDescriptor(a2w.jdk.FileDescriptor fd) throws java.io.IOException {}
  /** (the platform ignores operation counts since API 28) */
  public static void incrementOperationCount(int operationCount) { incrementOperationCount(getThreadStatsTag(), operationCount); }
  public static void incrementOperationCount(int tag, int operationCount) {}

  private static boolean cellular() {
    ConnectivityManager cm = new ConnectivityManager();
    NetworkCapabilities nc = cm.getNetworkCapabilities(cm.getActiveNetwork());
    return nc != null && nc.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR);
  }
  private static String iface() {
    ConnectivityManager cm = new ConnectivityManager();
    LinkProperties lp = cm.getLinkProperties(cm.getActiveNetwork());
    return lp == null ? null : lp.getInterfaceName();
  }
  private static long rxBytes() { return (long) a2w.Net.received(); }
  private static long rxPackets() { return (long) a2w.Net.responses(); }

  public static long getMobileTxPackets() { return cellular() ? UNSUPPORTED : 0; }
  public static long getMobileRxPackets() { return cellular() ? rxPackets() : 0; }
  public static long getMobileTxBytes() { return cellular() ? UNSUPPORTED : 0; }
  public static long getMobileRxBytes() { return cellular() ? rxBytes() : 0; }
  public static long getTxPackets(String iface) { return iface != null && iface.equals(iface()) ? UNSUPPORTED : 0; }
  public static long getRxPackets(String iface) { return iface != null && iface.equals(iface()) ? rxPackets() : 0; }
  public static long getTxBytes(String iface) { return iface != null && iface.equals(iface()) ? UNSUPPORTED : 0; }
  public static long getRxBytes(String iface) { return iface != null && iface.equals(iface()) ? rxBytes() : 0; }
  public static long getTotalTxPackets() { return UNSUPPORTED; }
  public static long getTotalRxPackets() { return rxPackets(); }
  public static long getTotalTxBytes() { return UNSUPPORTED; }
  public static long getTotalRxBytes() { return rxBytes(); }
  /** the app's own uid only: other apps' statistics are not visible (as from API 24) */
  public static long getUidTxBytes(int uid) { return UNSUPPORTED; }
  public static long getUidRxBytes(int uid) { return uid == android.os.Process.myUid() ? rxBytes() : UNSUPPORTED; }
  public static long getUidTxPackets(int uid) { return UNSUPPORTED; }
  public static long getUidRxPackets(int uid) { return uid == android.os.Process.myUid() ? rxPackets() : UNSUPPORTED; }
  /** (deprecated: the platform answers UNSUPPORTED) */
  @Deprecated public static long getUidTcpTxBytes(int uid) { return UNSUPPORTED; }
  @Deprecated public static long getUidTcpRxBytes(int uid) { return UNSUPPORTED; }
  @Deprecated public static long getUidUdpTxBytes(int uid) { return UNSUPPORTED; }
  @Deprecated public static long getUidUdpRxBytes(int uid) { return UNSUPPORTED; }
  @Deprecated public static long getUidTcpTxSegments(int uid) { return UNSUPPORTED; }
  @Deprecated public static long getUidTcpRxSegments(int uid) { return UNSUPPORTED; }
  @Deprecated public static long getUidUdpTxPackets(int uid) { return UNSUPPORTED; }
  @Deprecated public static long getUidUdpRxPackets(int uid) { return UNSUPPORTED; }
}
