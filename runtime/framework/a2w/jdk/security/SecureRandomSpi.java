package a2w.jdk.security;

/** java.security.SecureRandomSpi (SecureRandom itself is the classlib's, over crypto.getRandomValues). */
public abstract class SecureRandomSpi implements java.io.Serializable {
  private static final long serialVersionUID = -2991854161009191830L;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SecureRandomSpi(a2w.Hidden hidden) { }
  public SecureRandomSpi() { }
  protected SecureRandomSpi(SecureRandomParameters params) { }

  protected abstract void engineSetSeed(byte[] seed);
  protected abstract void engineNextBytes(byte[] bytes);
  protected void engineNextBytes(byte[] bytes, SecureRandomParameters params) { throw new UnsupportedOperationException(); }
  protected abstract byte[] engineGenerateSeed(int numBytes);
  protected void engineReseed(SecureRandomParameters params) { throw new UnsupportedOperationException(); }
  protected SecureRandomParameters engineGetParameters() { return null; }
  public String toString() { return getClass().getSimpleName(); }
}
