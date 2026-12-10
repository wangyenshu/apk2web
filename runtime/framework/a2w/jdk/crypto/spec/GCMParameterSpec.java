package a2w.jdk.crypto.spec;

/** javax.crypto.spec.GCMParameterSpec */
public class GCMParameterSpec implements a2w.jdk.sec.spec.AlgorithmParameterSpec {
  private final byte[] iv;
  private final int tLen;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public GCMParameterSpec(a2w.Hidden hidden) { iv = new byte[12]; tLen = 128; }
  public GCMParameterSpec(int tLen, byte[] src) {
    if (src == null) throw new IllegalArgumentException("src array is null");
    this.tLen = check(tLen);
    iv = src.clone();
  }
  public GCMParameterSpec(int tLen, byte[] src, int offset, int len) {
    if (src == null) throw new IllegalArgumentException("Invalid buffer arguments");
    if (offset < 0 || len < 0 || len > src.length - offset) throw new IllegalArgumentException("Invalid buffer arguments");
    this.tLen = check(tLen);
    iv = new byte[len];
    System.arraycopy(src, offset, iv, 0, len);
  }
  private static int check(int tLen) { if (tLen < 0) throw new IllegalArgumentException("Length argument is negative"); return tLen; }
  public int getTLen() { return tLen; }
  public byte[] getIV() { return iv.clone(); }
}
