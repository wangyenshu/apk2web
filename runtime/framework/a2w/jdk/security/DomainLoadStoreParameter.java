package a2w.jdk.security;

import java.net.URI;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/** java.security.DomainLoadStoreParameter */
public final class DomainLoadStoreParameter implements KeyStore.LoadStoreParameter {
  private final URI configuration;
  private final Map<String, KeyStore.ProtectionParameter> protectionParams;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public DomainLoadStoreParameter(a2w.Hidden hidden) { configuration = null; protectionParams = null; }
  public DomainLoadStoreParameter(URI configuration, Map<String, KeyStore.ProtectionParameter> protectionParams) {
    if (configuration == null || protectionParams == null) throw new NullPointerException("invalid null input");
    this.configuration = configuration;
    this.protectionParams = Collections.unmodifiableMap(new HashMap<>(protectionParams));
  }
  public URI getConfiguration() { return configuration; }
  public Map<String, KeyStore.ProtectionParameter> getProtectionParams() { return protectionParams; }
  public KeyStore.ProtectionParameter getProtectionParameter() { return null; }
}
