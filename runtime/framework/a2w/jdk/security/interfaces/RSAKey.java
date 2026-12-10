package a2w.jdk.security.interfaces;

/** java.security.interfaces.RSAKey */
public interface RSAKey {
  java.math.BigInteger getModulus();
  /** the key's parameters (RSASSA-PSS keys have them; plain RSA keys none) */
  default a2w.jdk.sec.spec.AlgorithmParameterSpec getParams() { return null; }
}
