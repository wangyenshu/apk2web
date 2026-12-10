package a2w.jdk.security.spec;

/** java.security.spec.ECGenParameterSpec */
public class ECGenParameterSpec extends NamedParameterSpec {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public ECGenParameterSpec(a2w.Hidden hidden) { super("secp256r1"); }
  public ECGenParameterSpec(String stdName) {
    super(check(stdName));
  }
  private static String check(String n) { if (n == null) throw new NullPointerException("stdName is null"); return n; }
}
