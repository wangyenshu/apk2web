package a2w.jdk.crypto.spec;

/** javax.crypto.spec.PSource: the source of OAEP's encoding input P (the label) */
public class PSource {
  private final String pSrcName;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public PSource(a2w.Hidden hidden) { pSrcName = "PSpecified"; }
  protected PSource(String pSrcName) {
    if (pSrcName == null) throw new NullPointerException("pSource algorithm is null");
    this.pSrcName = pSrcName;
  }
  public String getAlgorithm() { return pSrcName; }

  public static final class PSpecified extends PSource {
    public static final PSpecified DEFAULT = new PSpecified(new byte[0]);
    private final byte[] p;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public PSpecified(a2w.Hidden hidden) { this(new byte[0]); }
    public PSpecified(byte[] p) { super("PSpecified"); this.p = p.clone(); }
    public byte[] getValue() { return p.length == 0 ? p : p.clone(); }
  }
}
