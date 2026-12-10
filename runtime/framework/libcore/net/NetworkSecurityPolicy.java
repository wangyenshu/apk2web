package libcore.net;

/**
 * libcore's network security policy: whether cleartext traffic and certificate transparency are wanted. The
 * platform installs the app's network security config's (android.security.net.config.ConfigNetworkSecurityPolicy)
 * when the app starts; until then, everything is permitted.
 *
 * @hide
 */
public abstract class NetworkSecurityPolicy {
  private static volatile NetworkSecurityPolicy instance = new DefaultNetworkSecurityPolicy();

  public static NetworkSecurityPolicy getInstance() { return instance; }

  public static void setInstance(NetworkSecurityPolicy policy) {
    if (policy == null) throw new NullPointerException("policy == null");
    instance = policy;
  }

  public abstract boolean isCleartextTrafficPermitted();
  public abstract boolean isCleartextTrafficPermitted(String hostname);
  public abstract boolean isCertificateTransparencyVerificationRequired(String hostname);

  public static final class DefaultNetworkSecurityPolicy extends NetworkSecurityPolicy {
    @Override public boolean isCleartextTrafficPermitted() { return true; }
    @Override public boolean isCleartextTrafficPermitted(String hostname) { return true; }
    @Override public boolean isCertificateTransparencyVerificationRequired(String hostname) { return false; }
  }
}
