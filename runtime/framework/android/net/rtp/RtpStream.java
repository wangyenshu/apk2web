// Ported from AOSP platform/frameworks/opt/net/voip@92e8eaa7ff67 src/java/android/net/rtp/RtpStream.java (Apache License 2.0):
// the native socket (librtp_jni's create and close) is a DatagramSocket.
package android.net.rtp;

import a2w.jdk.net.DatagramSocket;
import a2w.jdk.net.Inet4Address;
import a2w.jdk.net.Inet6Address;
import a2w.jdk.net.InetAddress;
import a2w.jdk.net.InetSocketAddress;
import a2w.jdk.net.SocketException;

/**
 * RtpStream represents the base class of streams which send and receive network packets with media payloads over
 * Real-time Transport Protocol (RTP). The local port is an even one, bound on the address as librtp_jni does (the page
 * reaches only the loopback interface).
 */
public class RtpStream {
    public static final int MODE_NORMAL = 0;
    public static final int MODE_SEND_ONLY = 1;
    public static final int MODE_RECEIVE_ONLY = 2;
    private static final int MODE_LAST = 2;

    private final InetAddress mLocalAddress;
    private final int mLocalPort;
    private InetAddress mRemoteAddress;
    private int mRemotePort = -1;
    private int mMode = MODE_NORMAL;
    private DatagramSocket mSocket;

    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public RtpStream(a2w.Hidden hidden) { mLocalAddress = null; mLocalPort = 0; }

    RtpStream(InetAddress address) throws SocketException {
        mLocalPort = create(address);
        mLocalAddress = address;
    }

    /** librtp_jni's create: a UDP socket on a random even port of the address */
    private int create(InetAddress address) throws SocketException {
        java.util.Random random = new java.util.Random();
        SocketException last = null;
        for (int i = 0; i < 1000; ++i) {
            int port = 1024 + (random.nextInt(65536 - 1024) & ~1);
            try {
                mSocket = new DatagramSocket(new InetSocketAddress(address, port));
                return port;
            } catch (SocketException e) {
                last = e;
            }
        }
        throw last != null ? last : new SocketException("Cannot bind a port");
    }

    public InetAddress getLocalAddress() { return mLocalAddress; }
    public int getLocalPort() { return mLocalPort; }
    public InetAddress getRemoteAddress() { return mRemoteAddress; }
    public int getRemotePort() { return mRemotePort; }
    public boolean isBusy() { return false; }
    public int getMode() { return mMode; }

    public void setMode(int mode) {
        if (isBusy()) {
            throw new IllegalStateException("Busy");
        }
        if (mode < 0 || mode > MODE_LAST) {
            throw new IllegalArgumentException("Invalid mode");
        }
        mMode = mode;
    }

    public void associate(InetAddress address, int port) {
        if (isBusy()) {
            throw new IllegalStateException("Busy");
        }
        if (!(address instanceof Inet4Address && mLocalAddress instanceof Inet4Address) &&
                !(address instanceof Inet6Address && mLocalAddress instanceof Inet6Address)) {
            throw new IllegalArgumentException("Unsupported address");
        }
        if (port < 0 || port > 65535) {
            throw new IllegalArgumentException("Invalid port");
        }
        mRemoteAddress = address;
        mRemotePort = port;
    }

    /** the socket (librtp_jni's descriptor) */
    DatagramSocket getSocket() { return mSocket; }

    public void release() {
        synchronized (this) {
            if (isBusy()) {
                throw new IllegalStateException("Busy");
            }
            close();
        }
    }

    private void close() {
        DatagramSocket s = mSocket;
        mSocket = null;
        if (s != null) s.close();
    }

    @Override protected void finalize() throws Throwable {
        close();
        super.finalize();
    }
}
