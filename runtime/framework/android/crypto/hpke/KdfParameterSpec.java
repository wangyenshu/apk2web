package android.crypto.hpke;

/** The KDF of an HPKE suite, named as RFC 9180 names it; the names compose a suite name with Hpke.getSuiteName. */
public class KdfParameterSpec extends a2w.jdk.security.spec.NamedParameterSpec {
  public static final KdfParameterSpec HKDF_SHA256 = new KdfParameterSpec("HKDF_SHA256");
  public static final KdfParameterSpec HKDF_SHA384 = new KdfParameterSpec("HKDF_SHA384");
  public static final KdfParameterSpec HKDF_SHA512 = new KdfParameterSpec("HKDF_SHA512");

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public KdfParameterSpec(a2w.Hidden hidden) { super(hidden); }

  private KdfParameterSpec(String name) { super(name); }
}
