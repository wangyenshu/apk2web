package android.crypto.hpke;

/** The KEM of an HPKE suite, named as RFC 9180 names it; the names compose a suite name with Hpke.getSuiteName. */
public class KemParameterSpec extends a2w.jdk.security.spec.NamedParameterSpec {
  public static final KemParameterSpec DHKEM_P256_HKDF_SHA256 = new KemParameterSpec("DHKEM_P256_HKDF_SHA256");
  public static final KemParameterSpec DHKEM_P384_HKDF_SHA384 = new KemParameterSpec("DHKEM_P384_HKDF_SHA384");
  public static final KemParameterSpec DHKEM_P521_HKDF_SHA256 = new KemParameterSpec("DHKEM_P521_HKDF_SHA256");
  public static final KemParameterSpec DHKEM_X25519_HKDF_SHA256 = new KemParameterSpec("DHKEM_X25519_HKDF_SHA256");
  public static final KemParameterSpec DHKEM_X448_HKDF_SHA512 = new KemParameterSpec("DHKEM_X448_HKDF_SHA512");

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public KemParameterSpec(a2w.Hidden hidden) { super(hidden); }

  private KemParameterSpec(String name) { super(name); }
}
