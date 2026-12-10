package android.net;

/** Numeric IP addresses: parsing without a name lookup. */
public class InetAddresses {
  private InetAddresses() {}
  public static boolean isNumericAddress(String address) {
    java.util.Objects.requireNonNull(address);
    return a2w.jdk.net.InetAddress.isNumeric(address);
  }
  public static a2w.jdk.net.InetAddress parseNumericAddress(String address) {
    java.util.Objects.requireNonNull(address);
    return a2w.jdk.net.InetAddress.parseNumericAddress(address);
  }
}
