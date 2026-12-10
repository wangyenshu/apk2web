// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in as Connectivity's SocketKeepalive:
// requests checked as KeepaliveTracker checks them, then refused with ERROR_UNSUPPORTED (keepalives are offloaded to
// the network hardware, and the page's network has none to offload them to).
package android.net;

import a2w.jdk.net.InetAddress;
import java.util.Objects;
import java.util.concurrent.Executor;

/** Allows applications to request that the system periodically send specific packets on their behalf. */
public abstract class SocketKeepalive implements AutoCloseable {
  /** @hide */
  public static final int SUCCESS = 0;
  /** @hide */
  public static final int NO_KEEPALIVE = -1;
  /** @hide */
  public static final int DATA_RECEIVED = -2;
  /** @hide */
  public static final int BINDER_DIED = -10;
  public static final int ERROR_INVALID_NETWORK = -20;
  public static final int ERROR_INVALID_IP_ADDRESS = -21;
  public static final int ERROR_INVALID_PORT = -22;
  public static final int ERROR_INVALID_LENGTH = -23;
  public static final int ERROR_INVALID_INTERVAL = -24;
  public static final int ERROR_INVALID_SOCKET = -25;
  public static final int ERROR_SOCKET_NOT_IDLE = -26;
  /** @hide */
  public static final int ERROR_STOP_REASON_UNINITIALIZED = -27;
  public static final int ERROR_UNSUPPORTED = -30;
  public static final int ERROR_HARDWARE_ERROR = -31;
  public static final int ERROR_INSUFFICIENT_RESOURCES = -32;
  /** @hide */
  public static final int MIN_INTERVAL_SEC = 10;
  /** @hide */
  public static final int MAX_INTERVAL_SEC = 3600;

  final Network mNetwork;
  final Executor mExecutor;
  final Callback mCallback;
  private boolean mStarted;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SocketKeepalive(a2w.Hidden hidden) { mNetwork = null; mExecutor = null; mCallback = null; }
  SocketKeepalive(Network network, Executor executor, Callback callback) {
    mNetwork = network;
    mExecutor = Objects.requireNonNull(executor);
    mCallback = Objects.requireNonNull(callback);
  }

  /** (system API) the keepalive is paused while no TCP socket is open */
  public static final int FLAG_AUTOMATIC_ON_OFF = 1 << 0;
  /** (system API) started with flags and an underpinned network */
  public final void start(int intervalSec, int flags, Network underpinnedNetwork) {
    if ((flags & ~FLAG_AUTOMATIC_ON_OFF) != 0) throw new IllegalArgumentException("Illegal flag value for " + this.getClass().getSimpleName() + " : " + flags);
    start(intervalSec);
  }
  /** Request that keepalive be started with the given intervalSec. */
  public final void start(int intervalSec) {
    int error = check(intervalSec);
    final int e = error == SUCCESS ? ERROR_UNSUPPORTED : error;
    mExecutor.execute(() -> mCallback.onError(e));
  }
  /** what KeepaliveTracker refuses before trying the hardware */
  int check(int intervalSec) {
    if (intervalSec < MIN_INTERVAL_SEC || intervalSec > MAX_INTERVAL_SEC) return ERROR_INVALID_INTERVAL;
    Network active = a2w.ActivityThread.baseContext().getSystemService(ConnectivityManager.class).getActiveNetwork();
    if (mNetwork == null || !mNetwork.equals(active)) return ERROR_INVALID_NETWORK;
    return SUCCESS;
  }
  /** Requests that keepalive be stopped. */
  public final void stop() {
    if (!mStarted) return;
    mStarted = false;
    mExecutor.execute(mCallback::onStopped);
  }
  /** Deactivate this SocketKeepalive and free allocated resources. */
  @Override public final void close() { stop(); }

  /** The callback which app can use to learn the status changes of socket keepalive. */
  public static class Callback {
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Callback(a2w.Hidden hidden) { }
    public Callback() { }
    public void onStarted() { }
    /** @hide */
    public void onResumed() { }
    public void onStopped() { }
    /** @hide */
    public void onPaused() { }
    public void onError(int error) { }
    public void onDataReceived() { }
  }

  /** a NAT-T keepalive of an IPsec UDP encapsulation socket (ConnectivityManager.createSocketKeepalive) */
  static final class Natt extends SocketKeepalive {
    private final IpSecManager.UdpEncapsulationSocket mSocket;
    private final InetAddress mSource, mDestination;
    Natt(Network network, IpSecManager.UdpEncapsulationSocket socket, InetAddress source, InetAddress destination, Executor executor, Callback callback) {
      super(network, executor, callback);
      mSocket = Objects.requireNonNull(socket);
      mSource = Objects.requireNonNull(source);
      mDestination = Objects.requireNonNull(destination);
    }
    @Override int check(int intervalSec) {
      // (NAT-T keepalives are IPv4: the encapsulation's)
      if (!(mSource instanceof a2w.jdk.net.Inet4Address) || !(mDestination instanceof a2w.jdk.net.Inet4Address)) return ERROR_INVALID_IP_ADDRESS;
      if (mSocket.getPort() <= 0) return ERROR_INVALID_SOCKET;
      return super.check(intervalSec);
    }
  }
}
