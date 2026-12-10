package a2w.jdk.crypto.spec;

import java.util.Arrays;

/** javax.crypto.spec.RC2ParameterSpec */
public class RC2ParameterSpec implements a2w.jdk.sec.spec.AlgorithmParameterSpec {
  private byte[] iv;
  private int effectiveKeyBits;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public RC2ParameterSpec(a2w.Hidden hidden) { }
  public RC2ParameterSpec(int effectiveKeyBits) { this.effectiveKeyBits = effectiveKeyBits; }
  public RC2ParameterSpec(int effectiveKeyBits, byte[] iv) { this(effectiveKeyBits, iv, 0); }
  public RC2ParameterSpec(int effectiveKeyBits, byte[] iv, int offset) {
    this.effectiveKeyBits = effectiveKeyBits;
    if (iv == null) throw new IllegalArgumentException("IV missing");
    int blockSize = 8;
    if (iv.length - offset < blockSize) throw new IllegalArgumentException("IV too short");
    this.iv = Arrays.copyOfRange(iv, offset, offset + blockSize);
  }
  public int getEffectiveKeyBits() { return effectiveKeyBits; }
  public byte[] getIV() { return iv == null ? null : iv.clone(); }
  public boolean equals(Object obj) {
    if (obj == this) return true;
    if (!(obj instanceof RC2ParameterSpec)) return false;
    RC2ParameterSpec o = (RC2ParameterSpec) obj;
    return effectiveKeyBits == o.effectiveKeyBits && Arrays.equals(iv, o.iv);
  }
  public int hashCode() {
    int h = 0;
    if (iv != null) for (int i = 1; i < iv.length; i++) h += iv[i] * i;
    return h + effectiveKeyBits;
  }
}
