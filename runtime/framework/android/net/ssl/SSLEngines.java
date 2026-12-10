package android.net.ssl;

import a2w.crypto.jca.SslEngineImpl;
import a2w.jdk.javax.net.ssl.SSLEngine;
import a2w.jdk.javax.net.ssl.SSLException;

/** Static utility methods for the platform's SSLEngines (AndroidOpenSSL's: a2w.crypto.jca.SslEngineImpl), as Conscrypt's. */
public class SSLEngines {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SSLEngines(a2w.Hidden hidden) { }

  private static SslEngineImpl supported(SSLEngine x) {
    if (!(x instanceof SslEngineImpl)) throw new IllegalArgumentException("Not a supported engine: " + x);
    return (SslEngineImpl) x;
  }

  public static boolean isSupportedEngine(SSLEngine engine) { return engine instanceof SslEngineImpl; }

  public static void setUseSessionTickets(SSLEngine engine, boolean useSessionTickets) { supported(engine).setUseSessionTickets(useSessionTickets); }

  /** RFC 5705 keying material, or null before the handshake has completed */
  public static byte[] exportKeyingMaterial(SSLEngine engine, String label, byte[] context, int length) throws SSLException {
    return supported(engine).exportKeyingMaterial(label, context, length);
  }
}
