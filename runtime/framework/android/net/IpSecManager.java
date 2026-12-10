// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in as Connectivity's IpSecManager over
// the page's sockets: SPIs allocated per destination (64 at most, as IpSecService's quota), UDP encapsulation sockets
// bound on the page's loopback, and transport-mode transforms applied to sockets. Datagrams between the page's own
// sockets never leave the process, so a transform applied at both ends changes nothing they carry: it is recorded on
// the socket and counted in the transform's state.
package android.net;

import a2w.jdk.FileDescriptor;
import a2w.jdk.net.DatagramSocket;
import a2w.jdk.net.InetAddress;
import a2w.jdk.net.InetSocketAddress;
import a2w.jdk.net.Socket;
import android.util.AndroidException;
import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/** This class contains methods for managing IPsec sessions. */
public class IpSecManager {
  public static final int DIRECTION_IN = 0;
  public static final int DIRECTION_OUT = 1;
  /** @hide */
  public static final int DIRECTION_FWD = 2;
  /** @hide */
  public static final int INVALID_SECURITY_PARAMETER_INDEX = 0;
  /** @hide */
  public static final int INVALID_RESOURCE_ID = -1;
  private static final int MAX_SPIS = 64;

  private static final Set<Integer> sSpis = new HashSet<>();
  private static final Map<Object, Map<Integer, IpSecTransform>> sApplied = new HashMap<>();
  private static final Map<FileDescriptor, DatagramSocket> sEncapFds = new HashMap<>();
  private static final Random sRandom = new Random();
  private static int sNextResource = 1;
  static synchronized int nextResourceId() { return sNextResource++; }

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public IpSecManager(a2w.Hidden hidden) { }

  /** Thrown to indicate that a requested SPI is in use. */
  public static final class SpiUnavailableException extends AndroidException {
    private final int mSpi;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public SpiUnavailableException(a2w.Hidden hidden) { super(); mSpi = 0; }
    /** @hide */
    public SpiUnavailableException(String msg, int spi) {
      super(msg + " (spi: " + spi + ")");
      mSpi = spi;
    }
    /** Get the SPI that caused a collision. */
    public int getSpi() { return mSpi; }
  }

  /** Thrown to indicate that an IPsec resource is unavailable. */
  public static final class ResourceUnavailableException extends AndroidException {
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public ResourceUnavailableException(a2w.Hidden hidden) { super(); }
    /** @hide */
    public ResourceUnavailableException(String msg) { super(msg); }
  }

  /** This class represents a reserved SPI. */
  public static final class SecurityParameterIndex implements AutoCloseable {
    private final InetAddress mDestinationAddress;
    private volatile int mSpi = INVALID_SECURITY_PARAMETER_INDEX;
    private int mResourceId = INVALID_RESOURCE_ID;

    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public SecurityParameterIndex(a2w.Hidden hidden) { mDestinationAddress = null; }
    SecurityParameterIndex(InetAddress destinationAddress, int spi) throws ResourceUnavailableException, SpiUnavailableException {
      mDestinationAddress = destinationAddress;
      synchronized (sSpis) {
        if (sSpis.size() >= MAX_SPIS) throw new ResourceUnavailableException("No more SPIs may be allocated by this requester.");
        if (spi == INVALID_SECURITY_PARAMETER_INDEX) {
          // (the kernel's range: 256 and up; below is reserved)
          do { spi = 256 + sRandom.nextInt(Integer.MAX_VALUE - 256); } while (sSpis.contains(spi));
        } else if ((spi > 0 && spi < 256) || sSpis.contains(spi)) {
          throw new SpiUnavailableException("Requested SPI is unavailable", spi);
        }
        sSpis.add(spi);
      }
      mSpi = spi;
      mResourceId = nextResourceId();
    }
    /** Get the underlying SPI held by this object. */
    public int getSpi() { return mSpi; }
    /** Release an SPI that was previously reserved. */
    @Override public void close() {
      synchronized (sSpis) {
        if (mSpi != INVALID_SECURITY_PARAMETER_INDEX) sSpis.remove(mSpi);
      }
      mResourceId = INVALID_RESOURCE_ID;
      mSpi = INVALID_SECURITY_PARAMETER_INDEX;
    }
    @Override protected void finalize() throws Throwable { close(); }
    /** @hide */
    public int getResourceId() { return mResourceId; }
    InetAddress destination() { return mDestinationAddress; }
    @Override public String toString() { return "SecurityParameterIndex{spi=" + mSpi + ",resourceId=" + mResourceId + "}"; }
  }

  /** Reserve a random SPI for traffic bound to or from the specified destination address. */
  public SecurityParameterIndex allocateSecurityParameterIndex(InetAddress destinationAddress) throws ResourceUnavailableException {
    try {
      return new SecurityParameterIndex(destinationAddress, INVALID_SECURITY_PARAMETER_INDEX);
    } catch (SpiUnavailableException unlikely) {
      throw new ResourceUnavailableException("No SPIs available");
    }
  }

  /** Reserve the requested SPI for traffic bound to or from the specified destination address. */
  public SecurityParameterIndex allocateSecurityParameterIndex(InetAddress destinationAddress, int requestedSpi)
      throws SpiUnavailableException, ResourceUnavailableException {
    if (requestedSpi == INVALID_SECURITY_PARAMETER_INDEX) throw new IllegalArgumentException("Requested SPI must be a valid (non-zero) SPI");
    return new SecurityParameterIndex(destinationAddress, requestedSpi);
  }

  private static void checkDirection(int direction) {
    if (direction != DIRECTION_IN && direction != DIRECTION_OUT) throw new IllegalArgumentException("Invalid Direction: " + direction);
  }
  private static void apply(Object socket, int direction, IpSecTransform transform) throws IOException {
    checkDirection(direction);
    if (transform == null) throw new NullPointerException("transform");
    if (transform.isClosed()) throw new IllegalStateException("Transform is closed");
    synchronized (sApplied) { sApplied.computeIfAbsent(socket, k -> new HashMap<>()).put(direction, transform); }
  }
  private static void remove(Object socket) {
    synchronized (sApplied) { sApplied.remove(socket); }
  }
  /** (hidden) the transform applied to a socket in one direction, if any */
  public static IpSecTransform a2w$applied(Object socket, int direction) {
    synchronized (sApplied) {
      Map<Integer, IpSecTransform> m = sApplied.get(socket);
      return m == null ? null : m.get(direction);
    }
  }
  private static Object key(FileDescriptor fd) {
    synchronized (sEncapFds) {
      DatagramSocket s = sEncapFds.get(fd);
      return s != null ? s : fd;
    }
  }

  /** Apply an IPsec transform to a stream socket. */
  public void applyTransportModeTransform(Socket socket, int direction, IpSecTransform transform) throws IOException {
    if (socket.isClosed()) throw new IOException("Socket is closed");
    apply(socket, direction, transform);
  }
  /** Apply an IPsec transform to a datagram socket. */
  public void applyTransportModeTransform(DatagramSocket socket, int direction, IpSecTransform transform) throws IOException {
    if (socket.isClosed()) throw new IOException("Socket is closed");
    apply(socket, direction, transform);
  }
  /** Apply an IPsec transform to a socket. */
  public void applyTransportModeTransform(FileDescriptor socket, int direction, IpSecTransform transform) throws IOException {
    if (socket == null || !socket.valid()) throw new IOException("Bad file descriptor");
    apply(key(socket), direction, transform);
  }
  /** Remove an IPsec transform from a stream socket. */
  public void removeTransportModeTransforms(Socket socket) throws IOException { remove(socket); }
  /** Remove an IPsec transform from a datagram socket. */
  public void removeTransportModeTransforms(DatagramSocket socket) throws IOException { remove(socket); }
  /** Remove an IPsec transform from a socket. */
  public void removeTransportModeTransforms(FileDescriptor socket) throws IOException { remove(key(socket)); }

  /** This class provides access to a UDP encapsulation Socket. */
  public static final class UdpEncapsulationSocket implements AutoCloseable {
    private final DatagramSocket mSocket;
    private final FileDescriptor mFd;
    private final int mResourceId;

    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public UdpEncapsulationSocket(a2w.Hidden hidden) { mSocket = null; mFd = null; mResourceId = INVALID_RESOURCE_ID; }
    UdpEncapsulationSocket(int port) throws IOException, ResourceUnavailableException {
      DatagramSocket s;
      try {
        s = new DatagramSocket(new InetSocketAddress(port));
      } catch (IOException e) {
        if (port != 0) throw new IOException("Failed to bind port " + port + ": " + e.getMessage(), e);
        throw new ResourceUnavailableException("No more Sockets may be allocated by this requester.");
      }
      mSocket = s;
      mFd = new FileDescriptor();
      mFd.handle = s;
      mResourceId = nextResourceId();
      synchronized (sEncapFds) { sEncapFds.put(mFd, s); }
    }
    /** Access the inner UDP Encapsulation Socket. */
    public FileDescriptor getFileDescriptor() { return mFd; }
    /** Retrieve the port number of the inner encapsulation socket. */
    public int getPort() { return mSocket.getLocalPort(); }
    /** Close this socket. */
    @Override public void close() throws IOException {
      if (mSocket == null) return;
      remove(mSocket);
      synchronized (sEncapFds) { sEncapFds.remove(mFd); }
      mSocket.close();
    }
    @Override protected void finalize() throws Throwable { close(); }
    /** @hide */
    public int getResourceId() { return mResourceId; }
    DatagramSocket socket() { return mSocket; }
    @Override public String toString() {
      return "UdpEncapsulationSocket{port=" + getPort() + ",resourceId=" + mResourceId + ",fd=" + mFd + "}";
    }
  }

  /** Open a socket for UDP encapsulation and bind to the given port. */
  public UdpEncapsulationSocket openUdpEncapsulationSocket(int port) throws IOException, ResourceUnavailableException {
    if (port == 0) throw new IllegalArgumentException("Specified port must be a valid port number!");
    if (port < 1024 || port > 0xFFFF) throw new IllegalArgumentException("Specified port number must be a valid non-reserved UDP port");
    return new UdpEncapsulationSocket(port);
  }
  /** Open a socket for UDP encapsulation on a free port. */
  public UdpEncapsulationSocket openUdpEncapsulationSocket() throws IOException, ResourceUnavailableException {
    return new UdpEncapsulationSocket(0);
  }

  // ---------------------------------------------------------------- tunnel mode (system API)
  /** (IpSecService's enforceTunnelFeatureAndPermissions) tunnel mode needs FEATURE_IPSEC_TUNNELS, which the page has not */
  static void enforceTunnelFeature() {
    android.content.Context c = a2w.ActivityThread.baseContext();
    if (c == null || !c.getPackageManager().hasSystemFeature(android.content.pm.PackageManager.FEATURE_IPSEC_TUNNELS)) {
      throw new UnsupportedOperationException("IPsec Tunnel Mode requires PackageManager.FEATURE_IPSEC_TUNNELS");
    }
    if (c.checkSelfPermission("android.permission.MANAGE_IPSEC_TUNNELS") != android.content.pm.PackageManager.PERMISSION_GRANTED) {
      throw new SecurityException("Requires MANAGE_IPSEC_TUNNELS");
    }
  }
  /** (system API) a virtual network interface for IPsec tunnel mode */
  public static final class IpSecTunnelInterface implements AutoCloseable {
    private final String mInterfaceName;
    private final InetAddress mLocalAddress, mRemoteAddress;
    private Network mUnderlyingNetwork;
    private final java.util.ArrayList<LinkAddress> mAddresses = new java.util.ArrayList<>();
    private boolean mClosed;
    IpSecTunnelInterface(String name, InetAddress local, InetAddress remote, Network underlying) {
      mInterfaceName = name; mLocalAddress = local; mRemoteAddress = remote; mUnderlyingNetwork = underlying;
    }
    public String getInterfaceName() { return mInterfaceName; }
    public void addAddress(InetAddress address, int prefixLen) throws IOException {
      if (mClosed) throw new IllegalStateException("Tunnel interface is closed");
      mAddresses.add(new LinkAddress(address, prefixLen));
    }
    public void removeAddress(InetAddress address, int prefixLen) throws IOException {
      mAddresses.remove(new LinkAddress(address, prefixLen));
    }
    public void setUnderlyingNetwork(Network underlyingNetwork) throws IOException {
      if (mClosed) throw new IllegalStateException("Tunnel interface is closed");
      mUnderlyingNetwork = java.util.Objects.requireNonNull(underlyingNetwork);
    }
    @Override public void close() { mClosed = true; mAddresses.clear(); }
    @Override public String toString() { return "IpSecTunnelInterface{ifname=" + mInterfaceName + ", closed=" + mClosed + "}"; }
  }
  public IpSecTunnelInterface createIpSecTunnelInterface(InetAddress localAddress, InetAddress remoteAddress, Network underlyingNetwork)
      throws ResourceUnavailableException, IOException {
    enforceTunnelFeature();
    return new IpSecTunnelInterface("ipsec" + (sTunnels++), localAddress, remoteAddress, underlyingNetwork);
  }
  private static int sTunnels;
  public void applyTunnelModeTransform(IpSecTunnelInterface tunnel, int direction, IpSecTransform transform) throws IOException {
    enforceTunnelFeature();
  }
  /** (system API) migrates a tunnel-mode transform to new addresses: Android 14's tunnel migration feature */
  public void startTunnelModeTransformMigration(IpSecTransform transform, InetAddress newSourceAddress, InetAddress newDestinationAddress) {
    android.content.Context c = a2w.ActivityThread.baseContext();
    if (c == null || !c.getPackageManager().hasSystemFeature(android.content.pm.PackageManager.FEATURE_IPSEC_TUNNEL_MIGRATION)) {
      throw new UnsupportedOperationException("Transform migration only supported for Android 14+");
    }
    enforceTunnelFeature();
  }
}
