package a2w.jdk.javax.net.ssl;

import a2w.jdk.security.KeyStore;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** javax.net.ssl.KeyStoreBuilderParameters: KeyStore builders for a KeyManagerFactory. */
public class KeyStoreBuilderParameters implements ManagerFactoryParameters {
  private final List<KeyStore.Builder> parameters;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public KeyStoreBuilderParameters(a2w.Hidden hidden) { parameters = Collections.emptyList(); }

  public KeyStoreBuilderParameters(KeyStore.Builder builder) {
    if (builder == null) throw new NullPointerException();
    parameters = Collections.singletonList(builder);
  }

  public KeyStoreBuilderParameters(List<KeyStore.Builder> parameters) {
    if (parameters.isEmpty()) throw new IllegalArgumentException();
    this.parameters = Collections.unmodifiableList(new ArrayList<>(parameters));
  }

  public List<KeyStore.Builder> getParameters() { return parameters; }
}
