package a2w.jdk.net;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;

/**
 * java.net.NetworkInterface: the page's device has the loopback interface lo (127.0.0.1/8, ::1/128); the network the
 * browser uses is not visible as an interface.
 */
public final class NetworkInterface {
  private static final NetworkInterface LO = new NetworkInterface("lo", 1, true,
      new InterfaceAddress[] {new InterfaceAddress(Inet6Address.LOOPBACK, null, 128),
          new InterfaceAddress(Inet4Address.LOOPBACK, null, 8)});
  private final String name;
  private final int index;
  private final boolean loopback;
  private final InterfaceAddress[] bindings;
  private NetworkInterface(String name, int index, boolean loopback, InterfaceAddress[] bindings) {
    this.name = name;
    this.index = index;
    this.loopback = loopback;
    this.bindings = bindings;
  }
  /** the placeholder for "no interface set" (MulticastSocket): index 0, the wildcard address */
  static NetworkInterface unset() {
    return new NetworkInterface("0.0.0.0", 0, false, new InterfaceAddress[] {new InterfaceAddress(Inet4Address.ANY, null, 0)});
  }
  static NetworkInterface byName(String name) { return LO.name.equals(name) ? LO : null; }

  public static NetworkInterface getByName(String name) throws SocketException {
    if (name == null) throw new NullPointerException("name == null");
    return byName(name);
  }
  public static NetworkInterface getByIndex(int index) throws SocketException {
    if (index < 0) throw new IllegalArgumentException("Interface index can't be negative");
    return index == LO.index ? LO : null;
  }
  public static NetworkInterface getByInetAddress(InetAddress addr) throws SocketException {
    if (addr == null) throw new NullPointerException();
    if (!(addr instanceof Inet4Address) && !(addr instanceof Inet6Address)) throw new IllegalArgumentException("invalid address type");
    for (InterfaceAddress b : LO.bindings) if (b.getAddress().equals(addr)) return LO;
    return null;
  }
  public static Enumeration<NetworkInterface> getNetworkInterfaces() throws SocketException { return Collections.enumeration(List.of(LO)); }
  public static java.util.stream.Stream<NetworkInterface> networkInterfaces() throws SocketException { return java.util.stream.Stream.of(LO); }

  public String getName() { return name; }
  public String getDisplayName() { return name; }
  public int getIndex() { return index; }
  public Enumeration<InetAddress> getInetAddresses() { return Collections.enumeration(addresses()); }
  public java.util.stream.Stream<InetAddress> inetAddresses() { return addresses().stream(); }
  private List<InetAddress> addresses() {
    ArrayList<InetAddress> l = new ArrayList<>();
    for (InterfaceAddress b : bindings) l.add(b.getAddress());
    return l;
  }
  public List<InterfaceAddress> getInterfaceAddresses() { return new ArrayList<>(List.of(bindings)); }
  public Enumeration<NetworkInterface> getSubInterfaces() { return Collections.emptyEnumeration(); }
  public java.util.stream.Stream<NetworkInterface> subInterfaces() { return java.util.stream.Stream.empty(); }
  public NetworkInterface getParent() { return null; }
  public boolean isUp() throws SocketException { return index != 0; }
  public boolean isLoopback() throws SocketException { return loopback; }
  public boolean isPointToPoint() throws SocketException { return false; }
  public boolean supportsMulticast() throws SocketException { return false; }
  /** the loopback interface has no hardware address */
  public byte[] getHardwareAddress() throws SocketException { return null; }
  public int getMTU() throws SocketException { return loopback ? 65536 : 0; }
  public boolean isVirtual() { return false; }
  @Override public boolean equals(Object obj) {
    if (!(obj instanceof NetworkInterface that)) return false;
    return name.equals(that.name) && addresses().equals(that.addresses());
  }
  @Override public int hashCode() { return name.hashCode(); }
  @Override public String toString() { return "name:" + name + " (" + name + ")"; }
}
