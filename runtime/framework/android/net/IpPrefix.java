package android.net;

import a2w.jdk.net.InetAddress;

/** An IP prefix: an address with the bits beyond the prefix length cleared. */
public final class IpPrefix implements android.os.Parcelable {
  private final byte[] address;
  private final int prefixLength;
  /** (hidden in Android) */
  public IpPrefix(byte[] address, int prefixLength) {
    this.address = address.clone();
    this.prefixLength = prefixLength;
    checkAndMaskAddressAndPrefixLength();
  }
  public IpPrefix(InetAddress address, int prefixLength) { this(address.getAddress(), prefixLength); }
  /** (hidden in Android) "address/length" */
  public IpPrefix(String prefix) {
    int slash = prefix.indexOf('/');
    if (slash < 0) throw new IllegalArgumentException("Invalid IP prefix string: " + prefix);
    InetAddress a = InetAddress.parseNumericAddress(prefix.substring(0, slash));
    this.address = a.getAddress();
    this.prefixLength = Integer.parseInt(prefix.substring(slash + 1));
    checkAndMaskAddressAndPrefixLength();
  }
  private void checkAndMaskAddressAndPrefixLength() {
    if (address.length != 4 && address.length != 16) throw new IllegalArgumentException("IpPrefix has " + address.length + " bytes which is neither 4 nor 16");
    if (prefixLength < 0 || prefixLength > address.length * 8) throw new IllegalArgumentException("IpPrefix with " + address.length + " bytes has invalid prefix length " + prefixLength);
    maskRawAddress(address, prefixLength);
  }
  static void maskRawAddress(byte[] array, int prefixLength) {
    int offset = prefixLength / 8, remainder = prefixLength % 8;
    if (offset == array.length) return;
    array[offset] &= (byte) (0xff << (8 - remainder));
    for (int i = offset + 1; i < array.length; i++) array[i] = 0;
  }
  public InetAddress getAddress() {
    try { return InetAddress.getByAddress(address); } catch (a2w.jdk.net.UnknownHostException e) { return null; }
  }
  public byte[] getRawAddress() { return address.clone(); }
  public int getPrefixLength() { return prefixLength; }
  public boolean contains(InetAddress address) {
    byte[] addrBytes = address == null ? null : address.getAddress();
    if (addrBytes == null || addrBytes.length != this.address.length) return false;
    maskRawAddress(addrBytes, prefixLength);
    return java.util.Arrays.equals(this.address, addrBytes);
  }
  @Override public boolean equals(Object obj) {
    if (!(obj instanceof IpPrefix that)) return false;
    return java.util.Arrays.equals(address, that.address) && prefixLength == that.prefixLength;
  }
  @Override public int hashCode() { return java.util.Arrays.hashCode(address) + 11 * prefixLength; }
  @Override public String toString() { return getAddress().getHostAddress() + "/" + prefixLength; }
  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(android.os.Parcel dest, int flags) {
    dest.writeByteArray(address);
    dest.writeInt(prefixLength);
  }
  public static final Creator<IpPrefix> CREATOR = new Creator<IpPrefix>() {
    @Override public IpPrefix createFromParcel(android.os.Parcel in) { return new IpPrefix(in.createByteArray(), in.readInt()); }
    @Override public IpPrefix[] newArray(int size) { return new IpPrefix[size]; }
  };
}
