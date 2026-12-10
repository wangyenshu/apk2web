package android.net;

import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import a2w.jdk.net.SocketException;
import a2w.jdk.net.SocketOptions;
import a2w.jdk.net.SocketTimeoutException;
import java.util.ArrayDeque;
import java.util.HashMap;

/**
 * (hidden) A Unix domain socket in the process: names bound in the abstract, reserved (/dev/socket) and filesystem
 * namespaces, listening sockets with a backlog that accept() takes from, and connections as a pair of pipes (stream
 * sockets as byte streams, datagram and sequenced-packet sockets as messages). File descriptors sent along
 * (setFileDescriptorsForSend) arrive with the data they were sent with; peer credentials are the process's own.
 */
class LocalSocketImpl {
    private static final HashMap<String, LocalSocketImpl> sBound = new HashMap<>();
    private static final HashMap<a2w.jdk.FileDescriptor, LocalSocketImpl> sByFd = new HashMap<>();

    private a2w.jdk.FileDescriptor fd;
    private boolean created, closed, listening, inputShutdown, outputShutdown;
    private int sockType = LocalSocket.SOCKET_STREAM;
    private LocalSocketAddress address, peerAddress;
    private String boundKey;
    private int backlog;
    private final ArrayDeque<LocalSocketImpl> pending = new ArrayDeque<>();
    private Pipe in, out;
    private int rcvbuf = 212992, sndbuf = 212992, timeout, linger = -1;
    private a2w.jdk.FileDescriptor[] outboundFds, inboundFds;
    private SocketInputStream fis;
    private SocketOutputStream fos;

    LocalSocketImpl() { }
    /** a socket that has its descriptor already (one of the process's local sockets, or not a socket at all) */
    LocalSocketImpl(a2w.jdk.FileDescriptor fd) {
        LocalSocketImpl other;
        synchronized (LocalSocketImpl.class) { other = sByFd.get(fd); }
        this.fd = fd;
        if (other != null) {
            // the same socket through another object: take its state
            created = true;
            sockType = other.sockType;
            address = other.address;
            peerAddress = other.peerAddress;
            in = other.in;
            out = other.out;
            boundKey = other.boundKey;
            listening = other.listening;
            mShared = other;
        }
    }
    private LocalSocketImpl mShared;

    @Override public String toString() { return "LocalSocketImpl; fd:" + fd; }

    /** one direction of a connection: bytes (stream) or messages, with the descriptors sent alongside */
    static final class Pipe {
        private final boolean messages;
        private final java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        private byte[] buf = new byte[0];
        private int pos;
        private final ArrayDeque<byte[]> queue = new ArrayDeque<>();
        private final ArrayDeque<Object[]> fds = new ArrayDeque<>();   // {byte offset in the stream, descriptors}
        private long written, read;
        private boolean eof, readerGone;
        Pipe(boolean messages) { this.messages = messages; }
        synchronized void write(byte[] b, int off, int len, a2w.jdk.FileDescriptor[] sent) throws IOException {
            if (readerGone) throw new IOException("Broken pipe");
            if (eof) throw new IOException("Broken pipe");
            if (sent != null && sent.length > 0) fds.add(new Object[] {written, sent});
            if (messages) {
                byte[] m = new byte[len];
                System.arraycopy(b, off, m, 0, len);
                queue.add(m);
            } else {
                if (pos > 0 && pos == buf.length) { buf = new byte[0]; pos = 0; }
                byte[] n = new byte[buf.length - pos + len];
                System.arraycopy(buf, pos, n, 0, buf.length - pos);
                System.arraycopy(b, off, n, buf.length - pos, len);
                buf = n;
                pos = 0;
            }
            written += len;
            notifyAll();
        }
        /** reads what has come (a whole message for message sockets, truncated to len); -1 at the end */
        synchronized int read(byte[] b, int off, int len, int timeout, LocalSocketImpl reader) throws IOException {
            long deadline = timeout > 0 ? System.currentTimeMillis() + timeout : 0;
            while (messages ? queue.isEmpty() : pos >= buf.length) {
                if (eof || readerGone) return -1;
                long wait = 0;
                if (deadline != 0) {
                    wait = deadline - System.currentTimeMillis();
                    if (wait <= 0) throw new SocketTimeoutException("Read timed out");
                }
                try { wait(wait); } catch (InterruptedException e) { throw new InterruptedIOException(); }
            }
            int n;
            if (messages) {
                byte[] m = queue.poll();
                n = Math.min(len, m.length);
                System.arraycopy(m, 0, b, off, n);
                read += m.length;
            } else {
                n = Math.min(len, buf.length - pos);
                System.arraycopy(buf, pos, b, off, n);
                pos += n;
                read += n;
            }
            // descriptors sent with the data read so far
            while (!fds.isEmpty() && (Long) fds.peek()[0] < read) reader.inboundFds = (a2w.jdk.FileDescriptor[]) fds.poll()[1];
            return n;
        }
        synchronized int available() { return messages ? (queue.isEmpty() ? 0 : queue.peek().length) : buf.length - pos; }
        synchronized void finish() { eof = true; notifyAll(); }
        synchronized void closeReader() { readerGone = true; queue.clear(); buf = new byte[0]; pos = 0; notifyAll(); }
    }

    private static String key(LocalSocketAddress a) {
        LocalSocketAddress.Namespace ns = a.getNamespace();
        return ns + ":" + (ns == LocalSocketAddress.Namespace.RESERVED ? "/dev/socket/" + a.getName() : a.getName());
    }

    public void create(int sockType) throws IOException {
        if (fd != null) throw new IOException("LocalSocketImpl already has an fd");
        if (sockType != LocalSocket.SOCKET_DGRAM && sockType != LocalSocket.SOCKET_STREAM && sockType != LocalSocket.SOCKET_SEQPACKET) {
            throw new IllegalStateException("unknown sockType");
        }
        this.sockType = sockType;
        fd = new a2w.jdk.FileDescriptor();
        created = true;
        synchronized (LocalSocketImpl.class) { sByFd.put(fd, this); }
    }

    public void close() throws IOException {
        LocalSocketImpl target = mShared != null ? mShared : this;
        synchronized (LocalSocketImpl.class) {
            if (target.closed) return;
            target.closed = true;
            if (target.boundKey != null && sBound.get(target.boundKey) == target) sBound.remove(target.boundKey);
            sByFd.remove(target.fd);
        }
        if (target.in != null) target.in.closeReader();
        // (a datagram socket's peer queue is the bound socket's own: other senders keep it)
        if (target.out != null && target.sockType != LocalSocket.SOCKET_DGRAM) target.out.finish();
        synchronized (target.pending) {
            for (LocalSocketImpl p : target.pending) { if (p.in != null) p.in.finish(); }
            target.pending.clear();
            target.pending.notifyAll();
        }
        fd = null;
    }

    private void check() throws IOException {
        if (closed || (mShared != null && mShared.closed)) throw new IOException("socket not created");
        if (!created) throw new IOException("socket not created");
    }

    protected void connect(LocalSocketAddress address, int timeout) throws IOException {
        check();
        LocalSocketImpl server;
        synchronized (LocalSocketImpl.class) { server = sBound.get(key(address)); }
        if (server == null || server.closed || (!server.listening && server.sockType != LocalSocket.SOCKET_DGRAM)) {
            // (a socket file left by a closed socket refuses; no file at all is ENOENT)
            if (address.getNamespace() == LocalSocketAddress.Namespace.FILESYSTEM && !new java.io.File(address.getName()).exists()) {
                throw new IOException("No such file or directory");
            }
            throw new IOException("Connection refused");
        }
        if (server.sockType != sockType) throw new IOException("Protocol wrong type for socket");
        if (sockType == LocalSocket.SOCKET_DGRAM) {
            // datagrams go to the bound socket's queue; replies come to this one's (bound now if it was not)
            out = server.in;
            if (in == null) in = new Pipe(true);
            peerAddress = server.address;
            return;
        }
        boolean messages = sockType != LocalSocket.SOCKET_STREAM;
        LocalSocketImpl accepted = new LocalSocketImpl();
        accepted.sockType = sockType;
        accepted.created = true;
        accepted.fd = new a2w.jdk.FileDescriptor();
        accepted.address = server.address;
        accepted.peerAddress = this.address != null ? this.address : new LocalSocketAddress("", LocalSocketAddress.Namespace.ABSTRACT);
        Pipe toServer = new Pipe(messages), toClient = new Pipe(messages);
        accepted.in = toServer;
        accepted.out = toClient;
        synchronized (server.pending) {
            if (server.pending.size() >= Math.max(1, server.backlog)) throw new IOException("Connection refused");
            server.pending.add(accepted);
            server.pending.notifyAll();
        }
        in = toClient;
        out = toServer;
        peerAddress = server.address;
    }

    public void bind(LocalSocketAddress endpoint) throws IOException {
        check();
        String k = key(endpoint);
        synchronized (LocalSocketImpl.class) {
            if (sBound.containsKey(k)) throw new IOException("Address already in use");
            if (endpoint.getNamespace() == LocalSocketAddress.Namespace.FILESYSTEM) {
                // the socket file (it stays when the socket closes, as on Linux)
                java.io.File f = new java.io.File(endpoint.getName());
                if (f.exists()) throw new IOException("Address already in use");
                java.io.File parent = f.getAbsoluteFile().getParentFile();
                if (parent == null || !parent.isDirectory() || !f.createNewFile()) throw new IOException("No such file or directory");
            }
            sBound.put(k, this);
        }
        boundKey = k;
        address = endpoint;
        if (sockType == LocalSocket.SOCKET_DGRAM && in == null) in = new Pipe(true);
    }

    protected void listen(int backlog) throws IOException {
        if (fd == null && mShared == null) throw new IOException("socket not created");
        LocalSocketImpl target = mShared != null ? mShared : this;
        if (target.address == null) throw new IOException("Socket operation on non-socket");
        target.backlog = backlog;
        target.listening = true;
    }

    /** waits for a connection on this listening socket and makes s its accepted end */
    protected void accept(LocalSocketImpl s) throws IOException {
        LocalSocketImpl target = mShared != null ? mShared : this;
        if (target.closed || !target.listening) throw new IOException("socket not created");
        LocalSocketImpl c;
        synchronized (target.pending) {
            while (target.pending.isEmpty()) {
                if (target.closed) throw new SocketException("Socket closed");
                try { target.pending.wait(); } catch (InterruptedException e) { throw new InterruptedIOException(); }
            }
            c = target.pending.poll();
        }
        s.created = true;
        s.sockType = c.sockType;
        s.fd = c.fd;
        s.address = c.address;
        s.peerAddress = c.peerAddress;
        s.in = c.in;
        s.out = c.out;
        synchronized (LocalSocketImpl.class) { sByFd.put(s.fd, s); }
    }

    protected InputStream getInputStream() throws IOException {
        if (fd == null && mShared == null) throw new IOException("socket not created");
        synchronized (this) { if (fis == null) fis = new SocketInputStream(); return fis; }
    }
    protected OutputStream getOutputStream() throws IOException {
        if (fd == null && mShared == null) throw new IOException("socket not created");
        synchronized (this) { if (fos == null) fos = new SocketOutputStream(); return fos; }
    }
    protected int available() throws IOException { return getInputStream().available(); }

    protected void shutdownInput() throws IOException {
        if (fd == null && mShared == null) throw new IOException("socket not created");
        inputShutdown = true;
        if (in != null) in.closeReader();
    }
    protected void shutdownOutput() throws IOException {
        if (fd == null && mShared == null) throw new IOException("socket not created");
        outputShutdown = true;
        if (out != null) out.finish();
    }
    boolean isInputShutdown() { return inputShutdown; }
    boolean isOutputShutdown() { return outputShutdown; }
    boolean isConnected() { return in != null && out != null; }
    boolean isClosed() { return closed || (mShared != null && mShared.closed); }

    protected a2w.jdk.FileDescriptor getFileDescriptor() { return fd; }
    protected boolean supportsUrgentData() { return false; }
    protected void sendUrgentData(int data) throws IOException { throw new RuntimeException("not impled"); }

    public Object getOption(int optID) throws IOException {
        if (fd == null && mShared == null) throw new IOException("socket not created");
        switch (optID) {
            case SocketOptions.SO_TIMEOUT: return timeout;
            case SocketOptions.SO_RCVBUF: return rcvbuf;
            case SocketOptions.SO_SNDBUF: return sndbuf;
            case SocketOptions.SO_LINGER: return linger;
            case SocketOptions.SO_REUSEADDR: return 0;
            default: throw new IOException("Unknown option: " + optID);
        }
    }
    public void setOption(int optID, Object value) throws IOException {
        if (fd == null && mShared == null) throw new IOException("socket not created");
        int v = value instanceof Integer ? (Integer) value : value instanceof Boolean ? ((Boolean) value ? 1 : 0) : 0;
        switch (optID) {
            case SocketOptions.SO_TIMEOUT: timeout = v; break;
            // (the kernel doubles a buffer size it is given)
            case SocketOptions.SO_RCVBUF: rcvbuf = v * 2; break;
            case SocketOptions.SO_SNDBUF: sndbuf = v * 2; break;
            case SocketOptions.SO_LINGER: linger = v; break;
            case SocketOptions.SO_REUSEADDR: break;
            default: throw new IOException("Unknown option: " + optID);
        }
    }

    public void setFileDescriptorsForSend(a2w.jdk.FileDescriptor[] fds) {
        synchronized (this) { outboundFds = fds; }
    }
    public a2w.jdk.FileDescriptor[] getAncillaryFileDescriptors() throws IOException {
        synchronized (this) {
            a2w.jdk.FileDescriptor[] r = inboundFds;
            inboundFds = null;
            return r;
        }
    }
    /** the peer is this process */
    public Credentials getPeerCredentials() throws IOException {
        return new Credentials(android.os.Process.myPid(), android.os.Process.myUid(), android.os.Process.myUid());
    }
    public LocalSocketAddress getSockAddress() throws IOException {
        LocalSocketImpl target = mShared != null ? mShared : this;
        if (target.fd == null && !target.created) throw new IOException("Socket operation on non-socket");
        return target.address;
    }
    LocalSocketAddress getPeerAddress() { return peerAddress; }

    private final class SocketInputStream extends InputStream {
        @Override public int available() throws IOException {
            if (in == null) throw new IOException("socket not connected");
            return in.available();
        }
        @Override public void close() throws IOException { LocalSocketImpl.this.close(); }
        @Override public int read() throws IOException {
            byte[] b = new byte[1];
            int n = read(b, 0, 1);
            return n <= 0 ? -1 : b[0] & 0xff;
        }
        @Override public int read(byte[] b) throws IOException { return read(b, 0, b.length); }
        @Override public int read(byte[] b, int off, int len) throws IOException {
            if (b == null) throw new NullPointerException("b == null");
            if (off < 0 || len < 0 || off + len > b.length) throw new ArrayIndexOutOfBoundsException();
            if (in == null) throw new IOException("socket not connected");
            if (isClosed()) throw new IOException("socket closed");
            if (len == 0) return 0;
            return in.read(b, off, len, timeout, LocalSocketImpl.this);
        }
    }
    private final class SocketOutputStream extends OutputStream {
        @Override public void close() throws IOException { LocalSocketImpl.this.close(); }
        @Override public void write(byte[] b) throws IOException { write(b, 0, b.length); }
        @Override public void write(byte[] b, int off, int len) throws IOException {
            if (b == null) throw new NullPointerException("null byte array");
            if (off < 0 || len < 0 || off + len > b.length) throw new ArrayIndexOutOfBoundsException();
            if (out == null) throw new IOException("socket not connected");
            if (isClosed()) throw new IOException("socket closed");
            a2w.jdk.FileDescriptor[] fds;
            synchronized (LocalSocketImpl.this) { fds = outboundFds; outboundFds = null; }
            out.write(b, off, len, fds);
        }
        @Override public void write(int b) throws IOException { write(new byte[] {(byte) b}, 0, 1); }
        @Override public void flush() throws IOException { }
    }
}
