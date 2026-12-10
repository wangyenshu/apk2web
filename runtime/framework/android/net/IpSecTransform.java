// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in as Connectivity's IpSecTransform: the
// configuration checked as IpSecService checks it, a resource id, and the state of the security association.
package android.net;

import a2w.jdk.net.Inet4Address;
import a2w.jdk.net.InetAddress;
import android.content.Context;
import android.os.OutcomeReceiver;
import java.io.IOException;
import java.util.Objects;
import java.util.concurrent.Executor;

/** This class represents a transform, which roughly corresponds to an IPsec Security Association. */
public final class IpSecTransform implements AutoCloseable {
  private IpSecAlgorithm mEncryption, mAuthentication, mAead;
  private IpSecManager.SecurityParameterIndex mSpi;
  private int mSpiValue;
  private InetAddress mSource, mDestination;
  private IpSecManager.UdpEncapsulationSocket mEncapSocket;
  private int mEncapRemotePort;
  private int mResourceId = IpSecManager.INVALID_RESOURCE_ID;
  private final long mCreated = System.currentTimeMillis();

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public IpSecTransform(a2w.Hidden hidden) { }

  /** @hide */
  public int getResourceId() { return mResourceId; }
  boolean isClosed() { return mResourceId == IpSecManager.INVALID_RESOURCE_ID; }

  /** Deactivate this IpSecTransform and free allocated resources. */
  @Override public void close() { mResourceId = IpSecManager.INVALID_RESOURCE_ID; }
  @Override protected void finalize() throws Throwable { close(); }

  /** Retrieve the current state of this IpSecTransform. */
  public void requestIpSecTransformState(Executor executor, OutcomeReceiver<IpSecTransformState, RuntimeException> callback) {
    Objects.requireNonNull(executor);
    Objects.requireNonNull(callback);
    if (isClosed()) {
      executor.execute(() -> callback.onError(new IllegalStateException("Transform is closed")));
      return;
    }
    // (the page's datagrams carry no ESP: no packet has used the association)
    IpSecTransformState state = new IpSecTransformState.Builder()
        .setTimestampMillis(System.currentTimeMillis())
        .setTxHighestSequenceNumber(0)
        .setRxHighestSequenceNumber(0)
        .setPacketCount(0)
        .setByteCount(0)
        .setReplayBitmap(new byte[4])
        .build();
    executor.execute(() -> callback.onResult(state));
  }

  /** @hide */
  public static boolean equals(IpSecTransform lhs, IpSecTransform rhs) {
    if (lhs == null || rhs == null) return lhs == rhs;
    return lhs.mResourceId == rhs.mResourceId && IpSecAlgorithm.equals(lhs.mEncryption, rhs.mEncryption)
        && IpSecAlgorithm.equals(lhs.mAuthentication, rhs.mAuthentication) && IpSecAlgorithm.equals(lhs.mAead, rhs.mAead)
        && lhs.mSpiValue == rhs.mSpiValue && Objects.equals(lhs.mSource, rhs.mSource) && Objects.equals(lhs.mDestination, rhs.mDestination)
        && lhs.mEncapRemotePort == rhs.mEncapRemotePort;
  }
  @Override public boolean equals(Object other) {
    if (this == other) return true;
    if (!(other instanceof IpSecTransform)) return false;
    return equals(this, (IpSecTransform) other);
  }
  @Override public int hashCode() { return Objects.hash(mResourceId, mSpiValue, mSource, mDestination); }
  @Override public String toString() { return "IpSecTransform{resourceId=" + mResourceId + "}"; }

  /** This class is used to build IpSecTransform objects. */
  public static class Builder {
    private final Context mContext;
    private IpSecAlgorithm mEncryption, mAuthentication, mAead;
    private IpSecManager.UdpEncapsulationSocket mEncapSocket;
    private int mEncapRemotePort;

    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Builder(a2w.Hidden hidden) { mContext = null; }
    /** Create a new IpSecTransform.Builder. */
    public Builder(Context context) {
      Objects.requireNonNull(context, "context must not be null");
      mContext = context;
    }

    /** Set the encryption algorithm. */
    public Builder setEncryption(IpSecAlgorithm algo) {
      Objects.requireNonNull(algo);
      mEncryption = algo;
      return this;
    }
    /** Set the authentication (integrity) algorithm. */
    public Builder setAuthentication(IpSecAlgorithm algo) {
      Objects.requireNonNull(algo);
      mAuthentication = algo;
      return this;
    }
    /** Set the authenticated encryption algorithm. */
    public Builder setAuthenticatedEncryption(IpSecAlgorithm algo) {
      Objects.requireNonNull(algo);
      mAead = algo;
      return this;
    }
    /** Add UDP encapsulation to an IPv4 transform. */
    public Builder setIpv4Encapsulation(IpSecManager.UdpEncapsulationSocket localSocket, int remotePort) {
      Objects.requireNonNull(localSocket);
      if (remotePort < 0 || remotePort > 0xFFFF) throw new IllegalArgumentException("Invalid remote port: " + remotePort);
      mEncapSocket = localSocket;
      mEncapRemotePort = remotePort;
      return this;
    }

    /** Build a transport mode IpSecTransform. */
    /** (system API) a tunnel-mode transform: the page has no IPsec tunnels (IpSecManager's checks) */
    public IpSecTransform buildTunnelModeTransform(InetAddress sourceAddress, IpSecManager.SecurityParameterIndex spi)
        throws IpSecManager.ResourceUnavailableException, IpSecManager.SpiUnavailableException, IOException {
      Objects.requireNonNull(sourceAddress);
      Objects.requireNonNull(spi);
      if (spi.getResourceId() == IpSecManager.INVALID_RESOURCE_ID) throw new IllegalArgumentException("Invalid SecurityParameterIndex");
      IpSecManager.enforceTunnelFeature();
      return buildTransportModeTransform(sourceAddress, spi);
    }
    public IpSecTransform buildTransportModeTransform(InetAddress sourceAddress, IpSecManager.SecurityParameterIndex spi)
        throws IpSecManager.ResourceUnavailableException, IpSecManager.SpiUnavailableException, IOException {
      Objects.requireNonNull(sourceAddress);
      Objects.requireNonNull(spi);
      if (spi.getResourceId() == IpSecManager.INVALID_RESOURCE_ID) throw new IllegalArgumentException("Invalid SecurityParameterIndex");
      // (IpSecService's validateAlgorithms)
      if (mAead == null && mEncryption == null && mAuthentication == null) {
        throw new IllegalArgumentException("No Encryption or Authentication algorithms specified");
      }
      if (mAuthentication != null && !mAuthentication.isAuthentication()) throw new IllegalArgumentException("Unsupported algorithm for Authentication");
      if (mEncryption != null && !mEncryption.isEncryption()) throw new IllegalArgumentException("Unsupported algorithm for Encryption");
      if (mAead != null && !mAead.isAead()) throw new IllegalArgumentException("Unsupported algorithm for Authenticated Encryption");
      if (mAead != null && (mAuthentication != null || mEncryption != null)) {
        throw new IllegalArgumentException("Authenticated Encryption is mutually exclusive with other Authentication or Encryption algorithms");
      }
      InetAddress destination = spi.destination();
      if (destination != null && sourceAddress.getClass() != destination.getClass()) {
        throw new IllegalArgumentException("Source and destination address families must match");
      }
      if (mEncapSocket != null && !(sourceAddress instanceof Inet4Address)) {
        throw new IllegalArgumentException("UDP Encapsulation is not supported for this address family");
      }
      IpSecTransform t = new IpSecTransform((a2w.Hidden) null);
      t.mEncryption = mEncryption;
      t.mAuthentication = mAuthentication;
      t.mAead = mAead;
      t.mSpi = spi;
      t.mSpiValue = spi.getSpi();
      t.mSource = sourceAddress;
      t.mDestination = destination;
      t.mEncapSocket = mEncapSocket;
      t.mEncapRemotePort = mEncapRemotePort;
      t.mResourceId = IpSecManager.nextResourceId();
      return t;
    }
  }
}
