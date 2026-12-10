package a2w.jdk.net;

import java.util.Arrays;

/** java.net.Inet6Address: formatted as getnameinfo does (RFC 5952 compression, a dotted quad for IPv4-compatible addresses). */
public final class Inet6Address extends InetAddress {
  /** (hidden in Android) */
  public static final InetAddress ANY = new Inet6Address(null, new byte[16], 0),
      LOOPBACK = new Inet6Address("ip6-localhost", new byte[] {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1}, 0);
  final byte[] ipaddress;
  int scopeId;
  NetworkInterface scopeInterface;
  Inet6Address(String hostName, byte[] address, int scopeId) {
    super(AF_INET6, hostName);
    ipaddress = address.clone();
    this.scopeId = scopeId;
  }
  public static Inet6Address getByAddress(String host, byte[] addr, int scope_id) throws UnknownHostException {
    if (host != null && host.length() > 0 && host.charAt(0) == '[' && host.charAt(host.length() - 1) == ']') host = host.substring(1, host.length() - 1);
    if (addr == null || addr.length != 16) throw new UnknownHostException("addr is of illegal length");
    return new Inet6Address(host, addr, scope_id < 0 ? 0 : scope_id);
  }
  public static Inet6Address getByAddress(String host, byte[] addr, NetworkInterface nif) throws UnknownHostException {
    Inet6Address a = getByAddress(host, addr, 0);
    if (nif != null) {
      a.scopeId = nif.getIndex();
      a.scopeInterface = nif;
    }
    return a;
  }
  public int getScopeId() { return scopeId; }
  public NetworkInterface getScopedInterface() { return scopeInterface; }
  @Override public byte[] getAddress() { return ipaddress.clone(); }
  @Override public String getHostAddress() {
    String s = format(ipaddress);
    if (scopeInterface != null) return s + "%" + scopeInterface.getName();
    return scopeId != 0 ? s + "%" + scopeId : s;
  }
  /** inet_ntop(AF_INET6) */
  static String format(byte[] a) {
    int[] w = new int[8];
    for (int i = 0; i < 8; i++) w[i] = (a[2 * i] & 0xff) << 8 | (a[2 * i + 1] & 0xff);
    int bestBase = -1, bestLen = 0, curBase = -1, curLen = 0;
    for (int i = 0; i < 8; i++) {
      if (w[i] == 0) {
        if (curBase < 0) { curBase = i; curLen = 1; } else curLen++;
      } else if (curBase >= 0) {
        if (bestBase < 0 || curLen > bestLen) { bestBase = curBase; bestLen = curLen; }
        curBase = -1;
      }
    }
    if (curBase >= 0 && (bestBase < 0 || curLen > bestLen)) { bestBase = curBase; bestLen = curLen; }
    if (bestBase >= 0 && bestLen < 2) bestBase = -1;
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < 8; i++) {
      if (bestBase >= 0 && i >= bestBase && i < bestBase + bestLen) {
        if (i == bestBase) sb.append(':');
        continue;
      }
      if (i != 0) sb.append(':');
      if (i == 6 && bestBase == 0 && (bestLen == 6 || (bestLen == 5 && w[5] == 0xffff))) {
        sb.append(a[12] & 0xff).append('.').append(a[13] & 0xff).append('.').append(a[14] & 0xff).append('.').append(a[15] & 0xff);
        return sb.toString();
      }
      sb.append(Integer.toHexString(w[i]));
    }
    if (bestBase >= 0 && bestBase + bestLen == 8) sb.append(':');
    return sb.toString();
  }
  @Override public boolean isMulticastAddress() { return ipaddress[0] == (byte) 0xff; }
  @Override public boolean isAnyLocalAddress() { for (byte b : ipaddress) if (b != 0) return false; return true; }
  @Override public boolean isLoopbackAddress() {
    for (int i = 0; i < 15; i++) if (ipaddress[i] != 0) return false;
    return ipaddress[15] == 1;
  }
  /** fe80::/10 */
  @Override public boolean isLinkLocalAddress() { return ipaddress[0] == (byte) 0xfe && (ipaddress[1] & 0xc0) == 0x80; }
  /** fec0::/10 */
  @Override public boolean isSiteLocalAddress() { return ipaddress[0] == (byte) 0xfe && (ipaddress[1] & 0xc0) == 0xc0; }
  private boolean mcScope(int scope) { return isMulticastAddress() && (ipaddress[1] & 0x0f) == scope; }
  @Override public boolean isMCGlobal() { return mcScope(0x0e); }
  @Override public boolean isMCNodeLocal() { return mcScope(0x01); }
  @Override public boolean isMCLinkLocal() { return mcScope(0x02); }
  @Override public boolean isMCSiteLocal() { return mcScope(0x05); }
  @Override public boolean isMCOrgLocal() { return mcScope(0x08); }
  /** ::a.b.c.d */
  public boolean isIPv4CompatibleAddress() {
    for (int i = 0; i < 12; i++) if (ipaddress[i] != 0) return false;
    return true;
  }
  @Override public int hashCode() {
    int h = 0;
    for (int i = 0; i < 16; i += 4) h += Inet4Address.toInt(ipaddress, i);
    return h;
  }
  @Override public boolean equals(Object obj) { return obj instanceof Inet6Address && Arrays.equals(((Inet6Address) obj).ipaddress, ipaddress); }
}
