package a2w.jdk.security;

/** Calls into Spi objects' protected engine methods for the engine classes outside this package (runtime use). */
public final class Engines {
  private Engines() {}
  public static int digestLength(MessageDigestSpi s) { return s.engineGetDigestLength(); }
  public static void update(MessageDigestSpi s, byte b) { s.engineUpdate(b); }
  public static void update(MessageDigestSpi s, byte[] b, int off, int len) { s.engineUpdate(b, off, len); }
  public static void update(MessageDigestSpi s, java.nio.ByteBuffer b) { s.engineUpdate(b); }
  public static byte[] digest(MessageDigestSpi s) { return s.engineDigest(); }
  public static int digest(MessageDigestSpi s, byte[] buf, int off, int len) throws DigestException { return s.engineDigest(buf, off, len); }
  public static void reset(MessageDigestSpi s) { s.engineReset(); }

  public static void nextBytes(SecureRandomSpi s, byte[] b) { s.engineNextBytes(b); }
  public static void nextBytes(SecureRandomSpi s, byte[] b, SecureRandomParameters p) { s.engineNextBytes(b, p); }
  public static void setSeed(SecureRandomSpi s, byte[] seed) { s.engineSetSeed(seed); }
  public static byte[] generateSeed(SecureRandomSpi s, int n) { return s.engineGenerateSeed(n); }
  public static void reseed(SecureRandomSpi s, SecureRandomParameters p) { s.engineReseed(p); }
  public static SecureRandomParameters parameters(SecureRandomSpi s) { return s.engineGetParameters(); }
}
