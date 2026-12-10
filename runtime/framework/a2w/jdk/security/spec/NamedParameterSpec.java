package a2w.jdk.security.spec;

/** java.security.spec.NamedParameterSpec */
public class NamedParameterSpec implements a2w.jdk.sec.spec.AlgorithmParameterSpec {
  public static final NamedParameterSpec X25519 = new NamedParameterSpec("X25519");
  public static final NamedParameterSpec X448 = new NamedParameterSpec("X448");
  public static final NamedParameterSpec ED25519 = new NamedParameterSpec("Ed25519");
  public static final NamedParameterSpec ED448 = new NamedParameterSpec("Ed448");
  private final String name;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public NamedParameterSpec(a2w.Hidden hidden) { name = ""; }
  public NamedParameterSpec(String stdName) {
    if (stdName == null) throw new NullPointerException("stdName must not be null");
    name = stdName;
  }
  public String getName() { return name; }
  public String toString() { return name; }
}
