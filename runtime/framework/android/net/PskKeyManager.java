package android.net;

/**
 * Provider of key material for pre-shared key (PSK) key exchange used in TLS-PSK cipher suites (deprecated: the
 * platform's TLS never had the PSK cipher suites enabled for apps). As AOSP's: no identity hint for a server, an empty
 * identity for a client, and no key unless a subclass gives one.
 */
@Deprecated
public class PskKeyManager {
  /** Maximum supported length (in bytes) for PSK identity hint (in modified UTF-8 representation). */
  public static final int MAX_IDENTITY_HINT_LENGTH_BYTES = 128;
  /** Maximum supported length (in bytes) for PSK identity (in modified UTF-8 representation). */
  public static final int MAX_IDENTITY_LENGTH_BYTES = 128;
  /** Maximum supported length (in bytes) for PSK. */
  public static final int MAX_KEY_LENGTH_BYTES = 256;

  public PskKeyManager() {}

  /** Gets the PSK identity hint to report to the client (the default: none). */
  public String chooseServerKeyIdentityHint(a2w.jdk.net.Socket socket) { return null; }
  /** Gets the PSK identity hint to report to the client (the default: none). */
  public String chooseServerKeyIdentityHint(a2w.jdk.javax.net.ssl.SSLEngine engine) { return null; }
  /** Gets the PSK identity to report to the server (the default: an empty string). */
  public String chooseClientKeyIdentity(String identityHint, a2w.jdk.net.Socket socket) { return ""; }
  /** Gets the PSK identity to report to the server (the default: an empty string). */
  public String chooseClientKeyIdentity(String identityHint, a2w.jdk.javax.net.ssl.SSLEngine engine) { return ""; }
  /** Gets the PSK to use for the given identity hint and identity (the default: none). */
  public a2w.jdk.crypto.SecretKey getKey(String identityHint, String identity, a2w.jdk.net.Socket socket) { return null; }
  /** Gets the PSK to use for the given identity hint and identity (the default: none). */
  public a2w.jdk.crypto.SecretKey getKey(String identityHint, String identity, a2w.jdk.javax.net.ssl.SSLEngine engine) { return null; }
}
