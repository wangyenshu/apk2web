package a2w.jdk.javax.net.ssl;

import a2w.jdk.security.Principal;

/** javax.net.ssl.X509ExtendedKeyManager: no alias for an engine unless a subclass chooses one. */
public abstract class X509ExtendedKeyManager implements X509KeyManager {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public X509ExtendedKeyManager(a2w.Hidden hidden) { }
  protected X509ExtendedKeyManager() { }
  public String chooseEngineClientAlias(String[] keyType, Principal[] issuers, SSLEngine engine) { return null; }
  public String chooseEngineServerAlias(String keyType, Principal[] issuers, SSLEngine engine) { return null; }
}
