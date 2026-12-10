package android.crypto.hpke;

/** The AEAD of an HPKE suite, named as RFC 9180 names it; the names compose a suite name with Hpke.getSuiteName. */
public class AeadParameterSpec extends a2w.jdk.security.spec.NamedParameterSpec {
  public static final AeadParameterSpec AES_128_GCM = new AeadParameterSpec("AES_128_GCM");
  public static final AeadParameterSpec AES_256_GCM = new AeadParameterSpec("AES_256_GCM");
  public static final AeadParameterSpec CHACHA20POLY1305 = new AeadParameterSpec("CHACHA20POLY1305");

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public AeadParameterSpec(a2w.Hidden hidden) { super(hidden); }

  private AeadParameterSpec(String name) { super(name); }
}
