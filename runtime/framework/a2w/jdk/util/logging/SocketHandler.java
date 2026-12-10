package a2w.jdk.util.logging;

import java.io.BufferedOutputStream;
import java.io.IOException;

/**
 * java.util.logging.SocketHandler: records as XML over a TCP connection (the runtime's sockets reach only the app's own
 * server sockets on the loopback interface).
 */
public class SocketHandler extends StreamHandler {
    private a2w.jdk.net.Socket sock;
    private String host;
    private int port;

    public SocketHandler() throws IOException {
        super("java.util.logging.SocketHandler", Level.ALL, new XMLFormatter(), null);
        LogManager manager = LogManager.getLogManager();
        port = LogManager.intProperty(manager.getProperty("java.util.logging.SocketHandler.port"), 0);
        host = manager.getProperty("java.util.logging.SocketHandler.host");
        try {
            connect();
        } catch (IOException ix) {
            System.err.println("SocketHandler: connect failed to " + host + ":" + port);
            throw ix;
        }
    }

    public SocketHandler(String host, int port) throws IOException {
        super("java.util.logging.SocketHandler", Level.ALL, new XMLFormatter(), null);
        this.port = port;
        this.host = host;
        connect();
    }

    private void connect() throws IOException {
        if (port == 0) throw new IllegalArgumentException("Bad port: " + port);
        if (host == null) throw new IllegalArgumentException("Null host name: " + host);
        sock = new a2w.jdk.net.Socket(host, port);
        setOutputStream(new BufferedOutputStream(sock.getOutputStream()));
    }

    @Override
    public synchronized void close() throws SecurityException {
        super.close();
        if (sock != null) {
            try {
                sock.close();
            } catch (IOException ix) {
                // drop through
            }
        }
        sock = null;
    }

    @Override
    public synchronized void publish(LogRecord record) {
        if (!isLoggable(record)) return;
        super.publish(record);
        flush();
    }
}
