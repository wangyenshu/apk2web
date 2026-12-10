package a2w.jdk.crypto.spec;

import java.util.Arrays;

/** javax.crypto.spec.RC5ParameterSpec */
public class RC5ParameterSpec implements a2w.jdk.sec.spec.AlgorithmParameterSpec {
  private byte[] iv;
  private int version, rounds, wordSize;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public RC5ParameterSpec(a2w.Hidden hidden) { }
  public RC5ParameterSpec(int version, int rounds, int wordSize) { this.version = version; this.rounds = rounds; this.wordSize = wordSize; }
  public RC5ParameterSpec(int version, int rounds, int wordSize, byte[] iv) { this(version, rounds, wordSize, iv, 0); }
  public RC5ParameterSpec(int version, int rounds, int wordSize, byte[] iv, int offset) {
    this(version, rounds, wordSize);
    if (iv == null) throw new IllegalArgumentException("IV missing");
    if (offset < 0) throw new ArrayIndexOutOfBoundsException("Offset is negative");
    int blockSize = (wordSize / 8) * 2;
    if (iv.length - offset < blockSize) throw new IllegalArgumentException("IV too short");
    this.iv = Arrays.copyOfRange(iv, offset, offset + blockSize);
  }
  public int getVersion() { return version; }
  public int getRounds() { return rounds; }
  public int getWordSize() { return wordSize; }
  public byte[] getIV() { return iv == null ? null : iv.clone(); }
  public boolean equals(Object obj) {
    if (obj == this) return true;
    if (!(obj instanceof RC5ParameterSpec)) return false;
    RC5ParameterSpec o = (RC5ParameterSpec) obj;
    return version == o.version && rounds == o.rounds && wordSize == o.wordSize && Arrays.equals(iv, o.iv);
  }
  public int hashCode() {
    int h = 0;
    if (iv != null) for (int i = 1; i < iv.length; i++) h += iv[i] * i;
    return h + version + rounds + wordSize;
  }
}
