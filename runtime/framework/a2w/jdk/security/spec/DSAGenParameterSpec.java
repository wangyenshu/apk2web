package a2w.jdk.security.spec;

/** java.security.spec.DSAGenParameterSpec (FIPS 186-3 sizes) */
public final class DSAGenParameterSpec implements a2w.jdk.sec.spec.AlgorithmParameterSpec {
  private final int pLen, qLen, seedLen;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public DSAGenParameterSpec(a2w.Hidden hidden) { pLen = qLen = seedLen = 0; }
  public DSAGenParameterSpec(int primePLen, int subprimeQLen) { this(primePLen, subprimeQLen, subprimeQLen); }
  public DSAGenParameterSpec(int primePLen, int subprimeQLen, int seedLen) {
    switch (primePLen) {
      case 1024:
        if (subprimeQLen != 160) throw new IllegalArgumentException("subprimeQLen must be 160 when primePLen=1024");
        break;
      case 2048:
        if (subprimeQLen != 224 && subprimeQLen != 256) throw new IllegalArgumentException("subprimeQLen must be 224 or 256 when primePLen=2048");
        break;
      case 3072:
        if (subprimeQLen != 256) throw new IllegalArgumentException("subprimeQLen must be 256 when primePLen=3072");
        break;
      default:
        throw new IllegalArgumentException("primePLen must be 1024, 2048, or 3072");
    }
    if (seedLen < subprimeQLen) throw new IllegalArgumentException("seedLen must be equal to or greater than subprimeQLen");
    this.pLen = primePLen;
    this.qLen = subprimeQLen;
    this.seedLen = seedLen;
  }
  public int getPrimePLength() { return pLen; }
  public int getSubprimeQLength() { return qLen; }
  public int getSeedLength() { return seedLen; }
}
