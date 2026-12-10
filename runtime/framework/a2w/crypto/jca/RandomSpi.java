package a2w.crypto.jca;

/** AndroidOpenSSL's SHA1PRNG (Conscrypt's OpenSSLRandom): the browser's crypto.getRandomValues, which takes no seed. */
public final class RandomSpi extends a2w.jdk.security.SecureRandomSpi {
  private static final long serialVersionUID = 1L;
  private final java.security.SecureRandom r = new java.security.SecureRandom();
  protected void engineSetSeed(byte[] seed) { }
  protected void engineNextBytes(byte[] bytes) { r.nextBytes(bytes); }
  protected byte[] engineGenerateSeed(int numBytes) {
    byte[] b = new byte[numBytes];
    r.nextBytes(b);
    return b;
  }
}
