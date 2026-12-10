package a2w.jdk.ctor;

import a2w.jdk.security.Engines;
import a2w.jdk.security.Provider;
import a2w.jdk.security.SecureRandomSpi;

/**
 * new SecureRandom(spi, provider) (TeaVM's SecureRandom has no such constructor): the random bytes come from the
 * SecureRandomSpi. Also what SecureRandom.getInstance returns, and the superclass of an app's SecureRandom subclass
 * that passes its own Spi (the linker rebases it).
 */
public class SecureRandom extends java.security.SecureRandom {
  private static final long serialVersionUID = 1L;
  private final SecureRandomSpi spi;
  private final Provider provider;
  private final String algorithm;

  public SecureRandom() { super(); spi = null; provider = null; algorithm = null; }
  public SecureRandom(byte[] seed) { super(seed); spi = null; provider = null; algorithm = null; }
  public SecureRandom(SecureRandomSpi secureRandomSpi, Provider provider) { this(secureRandomSpi, provider, null); }
  public SecureRandom(SecureRandomSpi secureRandomSpi, Provider provider, String algorithm) {
    super();
    this.spi = secureRandomSpi;
    this.provider = provider;
    this.algorithm = algorithm;
  }

  public Provider provider() { return provider; }
  public SecureRandomSpi spi() { return spi; }

  @Override public String getAlgorithm() {
    if (spi == null) return super.getAlgorithm();
    return algorithm != null ? algorithm : "unknown";
  }
  @Override public void setSeed(byte[] seed) {
    if (spi == null) super.setSeed(seed);
    else Engines.setSeed(spi, seed);
  }
  @Override public void setSeed(long seed) {
    if (spi == null) { super.setSeed(seed); return; }
    if (seed == 0) return;
    byte[] b = new byte[8];
    for (int i = 0; i < 8; i++) b[i] = (byte) (seed >>> (56 - 8 * i));
    Engines.setSeed(spi, b);
  }
  @Override public void nextBytes(byte[] bytes) {
    if (spi == null) super.nextBytes(bytes);
    else Engines.nextBytes(spi, bytes);
  }
  /** Random.next over the Spi's bytes (java.security.SecureRandom.next is final in the JDK) */
  private int bits(int numBits) {
    int numBytes = (numBits + 7) / 8;
    byte[] b = new byte[numBytes];
    int next = 0;
    nextBytes(b);
    for (int i = 0; i < numBytes; i++) next = (next << 8) + (b[i] & 0xFF);
    return next >>> (numBytes * 8 - numBits);
  }
  @Override public int nextInt() { return spi == null ? super.nextInt() : bits(32); }
  @Override public int nextInt(int bound) {
    if (spi == null) return super.nextInt(bound);
    if (bound <= 0) throw new IllegalArgumentException("bound must be positive");
    int r = bits(31);
    int m = bound - 1;
    if ((bound & m) == 0) return (int) ((bound * (long) r) >> 31);
    for (int u = r; u - (r = u % bound) + m < 0; u = bits(31)) { }
    return r;
  }
  @Override public long nextLong() { return spi == null ? super.nextLong() : ((long) bits(32) << 32) + bits(32); }
  @Override public boolean nextBoolean() { return spi == null ? super.nextBoolean() : bits(1) != 0; }
  @Override public float nextFloat() { return spi == null ? super.nextFloat() : bits(24) / ((float) (1 << 24)); }
  @Override public double nextDouble() {
    if (spi == null) return super.nextDouble();
    return (((long) bits(26) << 27) + bits(27)) * 0x1.0p-53;
  }
  @Override public byte[] generateSeed(int numBytes) {
    if (numBytes < 0) throw new IllegalArgumentException("numBytes cannot be negative");
    return spi == null ? super.generateSeed(numBytes) : Engines.generateSeed(spi, numBytes);
  }
  @Override public String toString() { return spi == null ? super.toString() : spi.toString(); }
}
