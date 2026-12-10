package a2w.jdk.crypto.spec;

/** javax.crypto.spec.OAEPParameterSpec */
public class OAEPParameterSpec implements a2w.jdk.sec.spec.AlgorithmParameterSpec {
  public static final OAEPParameterSpec DEFAULT = new OAEPParameterSpec();
  private final String mdName, mgfName;
  private final a2w.jdk.sec.spec.AlgorithmParameterSpec mgfSpec;
  private final PSource pSrc;
  private OAEPParameterSpec() {
    mdName = "SHA-1"; mgfName = "MGF1"; mgfSpec = a2w.jdk.security.spec.MGF1ParameterSpec.SHA1; pSrc = PSource.PSpecified.DEFAULT;
  }
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public OAEPParameterSpec(a2w.Hidden hidden) { this(); }
  public OAEPParameterSpec(String mdName, String mgfName, a2w.jdk.sec.spec.AlgorithmParameterSpec mgfSpec, PSource pSrc) {
    if (mdName == null) throw new NullPointerException("digest algorithm is null");
    if (mgfName == null) throw new NullPointerException("mask generation function algorithm is null");
    if (pSrc == null) throw new NullPointerException("source of the encoding input is null");
    this.mdName = mdName; this.mgfName = mgfName; this.mgfSpec = mgfSpec; this.pSrc = pSrc;
  }
  public String getDigestAlgorithm() { return mdName; }
  public String getMGFAlgorithm() { return mgfName; }
  public a2w.jdk.sec.spec.AlgorithmParameterSpec getMGFParameters() { return mgfSpec; }
  public PSource getPSource() { return pSrc; }
}
