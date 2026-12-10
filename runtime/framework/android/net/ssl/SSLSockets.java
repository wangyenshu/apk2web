package android.net.ssl;

import a2w.crypto.jca.SslSocketImpl;
import a2w.jdk.javax.net.ssl.SSLSocket;
import a2w.jdk.javax.net.ssl.SSLException;

/** Static utility methods for the platform's SSLSockets (AndroidOpenSSL's: a2w.crypto.jca.SslSocketImpl), as Conscrypt's. */
public class SSLSockets {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SSLSockets(a2w.Hidden hidden) { }

  private static SslSocketImpl supported(SSLSocket x) {
    if (!(x instanceof SslSocketImpl)) throw new IllegalArgumentException("Not a supported socket: " + x);
    return (SslSocketImpl) x;
  }

  public static boolean isSupportedSocket(SSLSocket socket) { return socket instanceof SslSocketImpl; }

  public static void setUseSessionTickets(SSLSocket socket, boolean useSessionTickets) { supported(socket).setUseSessionTickets(useSessionTickets); }

  /** RFC 5705 keying material, or null before the handshake has completed */
  public static byte[] exportKeyingMaterial(SSLSocket socket, String label, byte[] context, int length) throws SSLException {
    return supported(socket).exportKeyingMaterial(label, context, length);
  }
}
