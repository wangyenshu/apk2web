package a2w.jdk.net;

/** java.net.Inet4Address. */
public final class Inet4Address extends InetAddress {
  /** (hidden in Android) */
  public static final InetAddress ANY = new Inet4Address(null, 0), ALL = new Inet4Address(null, -1),
      LOOPBACK = new Inet4Address("localhost", 0x7f000001);
  final int address;
  Inet4Address(String hostName, int address) { super(AF_INET, hostName); this.address = address; }
  static int toInt(byte[] a, int off) {
    return (a[off] & 0xff) << 24 | (a[off + 1] & 0xff) << 16 | (a[off + 2] & 0xff) << 8 | (a[off + 3] & 0xff);
  }
  @Override public byte[] getAddress() { return new byte[] {(byte) (address >>> 24), (byte) (address >>> 16), (byte) (address >>> 8), (byte) address}; }
  @Override public String getHostAddress() {
    return (address >>> 24) + "." + ((address >>> 16) & 0xff) + "." + ((address >>> 8) & 0xff) + "." + (address & 0xff);
  }
  @Override public boolean isMulticastAddress() { return (address & 0xf0000000) == 0xe0000000; }
  @Override public boolean isAnyLocalAddress() { return address == 0; }
  @Override public boolean isLoopbackAddress() { return (address >>> 24) == 127; }
  /** 169.254/16 */
  @Override public boolean isLinkLocalAddress() { return (address >>> 16) == 0xa9fe; }
  /** 10/8, 172.16/12, 192.168/16 */
  @Override public boolean isSiteLocalAddress() {
    return (address >>> 24) == 10 || (address >>> 20) == 0xac1 || (address >>> 16) == 0xc0a8;
  }
  /** 224.0.1.0 to 238.255.255.255 */
  @Override public boolean isMCGlobal() {
    int b0 = address >>> 24, b1 = (address >>> 16) & 0xff, b2 = (address >>> 8) & 0xff;
    return b0 >= 224 && b0 <= 238 && !(b0 == 224 && b1 == 0 && b2 == 0);
  }
  @Override public boolean isMCNodeLocal() { return false; }
  /** 224.0.0/24 */
  @Override public boolean isMCLinkLocal() { return (address >>> 8) == 0xe00000; }
  /** 239.255/16 */
  @Override public boolean isMCSiteLocal() { return (address >>> 16) == 0xefff; }
  /** 239.192/14 */
  @Override public boolean isMCOrgLocal() { return (address >>> 18) == (0xefc0 >>> 2); }
  @Override public int hashCode() { return address; }
  @Override public boolean equals(Object obj) { return obj instanceof Inet4Address && ((Inet4Address) obj).address == address; }
}
