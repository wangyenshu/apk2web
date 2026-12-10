package a2w.jdk.crypto.spec;

/** javax.crypto.spec.PBEKeySpec */
public class PBEKeySpec implements a2w.jdk.sec.spec.KeySpec {
  private char[] password;
  private byte[] salt;
  private int iterationCount, keyLength;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public PBEKeySpec(a2w.Hidden hidden) { password = new char[0]; }
  public PBEKeySpec(char[] password) { this.password = password == null ? new char[0] : password.clone(); }
  public PBEKeySpec(char[] password, byte[] salt, int iterationCount, int keyLength) {
    this(password);
    if (salt == null) throw new NullPointerException("the salt parameter must be non-null");
    if (salt.length == 0) throw new IllegalArgumentException("the salt parameter must be non-empty");
    if (iterationCount <= 0) throw new IllegalArgumentException("invalid iterationCount value");
    if (keyLength <= 0) throw new IllegalArgumentException("invalid keyLength value");
    this.salt = salt.clone(); this.iterationCount = iterationCount; this.keyLength = keyLength;
  }
  public PBEKeySpec(char[] password, byte[] salt, int iterationCount) {
    this(password);
    if (salt == null) throw new NullPointerException("the salt parameter must be non-null");
    if (salt.length == 0) throw new IllegalArgumentException("the salt parameter must be non-empty");
    if (iterationCount <= 0) throw new IllegalArgumentException("invalid iterationCount value");
    this.salt = salt.clone(); this.iterationCount = iterationCount;
  }
  public final void clearPassword() {
    if (password != null) { java.util.Arrays.fill(password, ' '); password = null; }
  }
  public final char[] getPassword() {
    if (password == null) throw new IllegalStateException("password has been cleared");
    return password.clone();
  }
  public final byte[] getSalt() { return salt == null ? null : salt.clone(); }
  public final int getIterationCount() { return iterationCount; }
  public final int getKeyLength() { return keyLength; }
}
