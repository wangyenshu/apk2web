package a2w.jdk.crypto.spec;

/** javax.crypto.spec.DESedeKeySpec */
public class DESedeKeySpec implements a2w.jdk.sec.spec.KeySpec {
  public static final int DES_EDE_KEY_LEN = 24;
  private final byte[] key;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public DESedeKeySpec(a2w.Hidden hidden) { key = new byte[24]; }
  public DESedeKeySpec(byte[] key) throws a2w.jdk.sec.InvalidKeyException { this(key, 0); }
  public DESedeKeySpec(byte[] key, int offset) throws a2w.jdk.sec.InvalidKeyException {
    if (key == null) throw new NullPointerException("key == null");
    if (key.length - offset < 24) throw new a2w.jdk.sec.InvalidKeyException("Wrong key size");
    this.key = new byte[24];
    System.arraycopy(key, offset, this.key, 0, 24);
  }
  public byte[] getKey() { return key.clone(); }
  public static boolean isParityAdjusted(byte[] key, int offset) throws a2w.jdk.sec.InvalidKeyException {
    if (key == null) throw new a2w.jdk.sec.InvalidKeyException("key == null");
    if (key.length - offset < 24) throw new a2w.jdk.sec.InvalidKeyException("Wrong key size");
    return a2w.crypto.Des.isParityAdjusted(key, offset) && a2w.crypto.Des.isParityAdjusted(key, offset + 8)
        && a2w.crypto.Des.isParityAdjusted(key, offset + 16);
  }
}
