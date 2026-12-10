// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in as libcore's VmSocketAddress
// (platform/libcore, Apache License 2.0).
package android.system;

/** A virtio-vsock address: the port and the context id (the page has no vsock sockets to bind it to). */
public final class VmSocketAddress extends a2w.jdk.net.SocketAddress {
  private final int svmPort;
  private final int svmCid;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public VmSocketAddress(a2w.Hidden hidden) { this(0, 0); }

  public VmSocketAddress(int svmPort, int svmCid) {
    this.svmPort = svmPort;
    this.svmCid = svmCid;
  }

  public int getSvmPort() { return svmPort; }

  public int getSvmCid() { return svmCid; }
}
