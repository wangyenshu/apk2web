package a2w.jdk.net;

import java.util.Arrays;

/**
 * java.net.InetAddress. Numeric addresses (IPv4 dotted quads, IPv6 text with an optional scope, in brackets or not)
 * parse and format as with bionic's inet_pton and getnameinfo. The page has no name resolver: "localhost" and
 * "ip6-localhost" resolve as from the device's hosts file, other host names fail with UnknownHostException, and reverse
 * lookups give the numeric address.
 */
public class InetAddress implements java.io.Serializable {
  static final int AF_INET = 2, AF_INET6 = 10;
  /** the name the address was created with or looked up as (null: not known yet) */
  String hostName;
  private String canonicalHostName;
  final int family;

  InetAddress(int family, String hostName) { this.family = family; this.hostName = hostName; }

  // ---------------------------------------------------------------- lookups
  public static InetAddress getByName(String host) throws UnknownHostException { return getAllByName(host)[0]; }
  public static InetAddress[] getAllByName(String host) throws UnknownHostException {
    if (host == null || host.isEmpty()) return new InetAddress[] {Inet6Address.LOOPBACK, Inet4Address.LOOPBACK};
    InetAddress numeric = parseNumericAddressNoThrow(host, true);
    if (numeric != null) return new InetAddress[] {numeric};
    return lookup(host);
  }
  /** the device's hosts file; there is no DNS resolver on the page */
  private static InetAddress[] lookup(String host) throws UnknownHostException {
    String h = host.toLowerCase(java.util.Locale.ROOT);
    if (h.endsWith(".")) h = h.substring(0, h.length() - 1);
    if (h.equals("localhost")) return new InetAddress[] {new Inet4Address(host, ((Inet4Address) Inet4Address.LOOPBACK).address)};
    if (h.equals("ip6-localhost") || h.equals("ip6-loopback")) return new InetAddress[] {new Inet6Address(host, ((Inet6Address) Inet6Address.LOOPBACK).ipaddress, 0)};
    throw new UnknownHostException("Unable to resolve host \"" + host + "\": No address associated with hostname");
  }
  public static InetAddress getByAddress(byte[] addr) throws UnknownHostException { return getByAddress(null, addr); }
  public static InetAddress getByAddress(String host, byte[] addr) throws UnknownHostException {
    if (host != null && host.length() > 0 && host.charAt(0) == '[' && host.charAt(host.length() - 1) == ']') host = host.substring(1, host.length() - 1);
    if (addr != null) {
      if (addr.length == 4) return new Inet4Address(host, Inet4Address.toInt(addr, 0));
      if (addr.length == 16) {
        if (isIPv4Mapped(addr)) return new Inet4Address(host, Inet4Address.toInt(addr, 12));
        return new Inet6Address(host, addr, 0);
      }
    }
    throw new UnknownHostException("addr is of illegal length");
  }
  /** the device's name: localhost */
  public static InetAddress getLocalHost() throws UnknownHostException { return lookup("localhost")[0]; }
  public static InetAddress getLoopbackAddress() { return Inet6Address.LOOPBACK; }
  /** (hidden in Android) the wildcard address */
  public static InetAddress anyLocalAddress() { return Inet6Address.ANY; }

  // ---------------------------------------------------------------- numeric addresses (hidden in Android)
  /** (hidden in Android) a numeric address, in brackets or not; the loopback address for null or "" */
  public static InetAddress parseNumericAddress(String numericAddress) {
    if (numericAddress == null || numericAddress.isEmpty()) return Inet6Address.LOOPBACK;
    InetAddress result = parseNumericAddressNoThrow(numericAddress, true);
    if (result == null) throw new IllegalArgumentException("Not a numeric address: " + numericAddress);
    return result;
  }
  /** (hidden in Android) whether the text is a numeric address (no brackets) */
  public static boolean isNumeric(String address) { return parseNumericAddressNoThrow(address, false) != null; }
  static InetAddress parseNumericAddressNoThrow(String address, boolean brackets) {
    if (address == null) return null;
    if (brackets && address.length() > 1 && address.charAt(0) == '[' && address.charAt(address.length() - 1) == ']') {
      address = address.substring(1, address.length() - 1);
      byte[] v6 = parseIPv6(address);
      return v6 == null ? null : v6Address(null, v6, scopeOf(address));
    }
    byte[] v4 = parseIPv4(address);
    if (v4 != null) return new Inet4Address(null, Inet4Address.toInt(v4, 0));
    byte[] v6 = parseIPv6(address);
    return v6 == null ? null : v6Address(null, v6, scopeOf(address));
  }
  private static InetAddress v6Address(String host, byte[] v6, Object scope) {
    if (isIPv4Mapped(v6)) return new Inet4Address(host, Inet4Address.toInt(v6, 12));
    Inet6Address a = new Inet6Address(host, v6, scope instanceof Integer i ? i : 0);
    if (scope instanceof NetworkInterface ni) { a.scopeId = ni.getIndex(); a.scopeInterface = ni; }
    return a;
  }
  private static Object scopeOf(String address) {
    int pct = address.indexOf('%');
    if (pct < 0) return null;
    String s = address.substring(pct + 1);
    try { return Integer.parseInt(s); } catch (NumberFormatException e) { /* an interface name */ }
    NetworkInterface ni = NetworkInterface.byName(s);
    return ni != null ? ni : 0;
  }
  static boolean isIPv4Mapped(byte[] a) {
    if (a.length != 16) return false;
    for (int i = 0; i < 10; i++) if (a[i] != 0) return false;
    return a[10] == (byte) 0xff && a[11] == (byte) 0xff;
  }
  /** inet_pton(AF_INET): four decimal parts 0-255, no leading zeros */
  static byte[] parseIPv4(String s) {
    byte[] out = new byte[4];
    int part = 0, value = -1;
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c >= '0' && c <= '9') {
        if (value == 0) return null;   // a leading zero
        value = (value < 0 ? 0 : value * 10) + (c - '0');
        if (value > 255) return null;
      } else if (c == '.') {
        if (value < 0 || part == 3) return null;
        out[part++] = (byte) value;
        value = -1;
      } else {
        return null;
      }
    }
    if (value < 0 || part != 3) return null;
    out[3] = (byte) value;
    return out;
  }
  /** inet_pton(AF_INET6), with a trailing %scope allowed */
  static byte[] parseIPv6(String s) {
    int pct = s.indexOf('%');
    if (pct >= 0) {
      if (pct == s.length() - 1) return null;
      s = s.substring(0, pct);
    }
    if (s.isEmpty() || s.indexOf(':') < 0) return null;
    byte[] out = new byte[16];
    int pos = 0, colonp = -1, i = 0, n = s.length();
    if (s.charAt(0) == ':') { if (n < 2 || s.charAt(1) != ':') return null; i = 1; }
    int curtok = i, val = 0, digits = 0;
    boolean sawXdigit = false;
    for (; i < n; i++) {
      char c = s.charAt(i);
      int d = Character.digit(c, 16);
      if (d >= 0 && c < 128) {
        val = (val << 4) | d;
        if (++digits > 4) return null;
        sawXdigit = true;
        continue;
      }
      if (c == ':') {
        curtok = i + 1;
        if (!sawXdigit) {
          if (colonp >= 0) return null;
          colonp = pos;
          continue;
        } else if (i + 1 >= n) {
          return null;
        }
        if (pos + 2 > 16) return null;
        out[pos++] = (byte) (val >> 8);
        out[pos++] = (byte) val;
        sawXdigit = false;
        val = 0;
        digits = 0;
        continue;
      }
      if (c == '.' && pos + 4 <= 16) {
        byte[] v4 = parseIPv4(s.substring(curtok));
        if (v4 == null) return null;
        System.arraycopy(v4, 0, out, pos, 4);
        pos += 4;
        sawXdigit = false;
        break;
      }
      return null;
    }
    if (sawXdigit) {
      if (pos + 2 > 16) return null;
      out[pos++] = (byte) (val >> 8);
      out[pos++] = (byte) val;
    }
    if (colonp >= 0) {
      if (pos == 16) return null;
      int move = pos - colonp;
      for (int k = 1; k <= move; k++) {
        out[16 - k] = out[colonp + move - k];
        out[colonp + move - k] = 0;
      }
      pos = 16;
    }
    return pos == 16 ? out : null;
  }

  // ---------------------------------------------------------------- the address
  public byte[] getAddress() { return null; }
  public String getHostAddress() { return null; }
  /** the name given or looked up, else the reverse lookup's (the numeric address but for the loopback addresses) */
  public String getHostName() {
    if (hostName == null) hostName = reverse();
    return hostName;
  }
  public String getCanonicalHostName() {
    if (canonicalHostName == null) canonicalHostName = reverse();
    return canonicalHostName;
  }
  String reverse() {
    if (this instanceof Inet4Address && getAddress()[0] == 127 && Arrays.equals(getAddress(), Inet4Address.LOOPBACK.getAddress())) return "localhost";
    if (this instanceof Inet6Address && isLoopbackAddress()) return "ip6-localhost";
    return getHostAddress();
  }
  /** (hidden in Android) the name the address was made with, without a lookup */
  public String getHostString() { return hostName; }
  public boolean isMulticastAddress() { return false; }
  public boolean isAnyLocalAddress() { return false; }
  public boolean isLoopbackAddress() { return false; }
  public boolean isLinkLocalAddress() { return false; }
  public boolean isSiteLocalAddress() { return false; }
  public boolean isMCGlobal() { return false; }
  public boolean isMCNodeLocal() { return false; }
  public boolean isMCLinkLocal() { return false; }
  public boolean isMCSiteLocal() { return false; }
  public boolean isMCOrgLocal() { return false; }
  /** only this device answers: the loopback and wildcard addresses */
  public boolean isReachable(int timeout) throws java.io.IOException { return isReachable(null, 0, timeout); }
  public boolean isReachable(NetworkInterface netif, int ttl, int timeout) throws java.io.IOException {
    if (ttl < 0) throw new IllegalArgumentException("ttl can't be negative");
    if (timeout < 0) throw new IllegalArgumentException("timeout can't be negative");
    return isLoopbackAddress() || isAnyLocalAddress();
  }
  @Override public int hashCode() { return 0; }
  @Override public boolean equals(Object obj) { return false; }
  @Override public String toString() { return (hostName != null ? hostName : "") + "/" + getHostAddress(); }
}
