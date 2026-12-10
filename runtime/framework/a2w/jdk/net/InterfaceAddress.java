package a2w.jdk.net;

/** java.net.InterfaceAddress */
public class InterfaceAddress {
  private final InetAddress address;
  private final Inet4Address broadcast;
  private final short maskLength;
  InterfaceAddress(InetAddress address, Inet4Address broadcast, int maskLength) {
    this.address = address;
    this.broadcast = broadcast;
    this.maskLength = (short) maskLength;
  }
  public InetAddress getAddress() { return address; }
  public InetAddress getBroadcast() { return broadcast; }
  public short getNetworkPrefixLength() { return maskLength; }
  @Override public boolean equals(Object obj) {
    if (!(obj instanceof InterfaceAddress cmp)) return false;
    return java.util.Objects.equals(address, cmp.address) && java.util.Objects.equals(broadcast, cmp.broadcast) && maskLength == cmp.maskLength;
  }
  @Override public int hashCode() { return address.hashCode() + (broadcast != null ? broadcast.hashCode() : 0) + maskLength; }
  @Override public String toString() { return address + "/" + maskLength + " [" + broadcast + "]"; }
}
