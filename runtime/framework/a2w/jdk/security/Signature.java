package a2w.jdk.security;

import a2w.crypto.jca.Providers;
import a2w.jdk.NoSuchAlgorithmException;
import a2w.jdk.sec.InvalidAlgorithmParameterException;
import a2w.jdk.sec.InvalidKeyException;
import a2w.jdk.sec.spec.AlgorithmParameterSpec;
import java.nio.ByteBuffer;
import java.security.SecureRandom;

/** java.security.Signature: a SignatureSpi from the providers, behind Signature's states */
public abstract class Signature extends SignatureSpi {
  protected static final int UNINITIALIZED = 0, SIGN = 2, VERIFY = 3;
  protected int state = UNINITIALIZED;
  private final String algorithm;
  Provider provider;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public Signature(a2w.Hidden hidden) { this(""); }
  protected Signature(String algorithm) { this.algorithm = algorithm; }

  private static Signature of(Providers.Found f, String algorithm) {
    if (f.spi instanceof Signature) { Signature s = (Signature) f.spi; s.provider = f.provider; return s; }
    return new Delegate((SignatureSpi) f.spi, f.provider, algorithm);
  }
  private static Signature delayed(Providers.Found f, String algorithm) {
    Signature s = of(f, algorithm);
    if (s instanceof Delegate) ((Delegate) s).delayed = true;
    return s;
  }
  public static Signature getInstance(String algorithm) throws NoSuchAlgorithmException { return delayed(Providers.find("Signature", algorithm), algorithm); }
  public static Signature getInstance(String algorithm, String provider) throws NoSuchAlgorithmException, NoSuchProviderException {
    return of(Providers.find("Signature", algorithm, provider), algorithm);
  }
  public static Signature getInstance(String algorithm, Provider provider) throws NoSuchAlgorithmException {
    return of(Providers.find("Signature", algorithm, provider), algorithm);
  }

  public final Provider getProvider() { return provider; }
  public final String getAlgorithm() { return algorithm; }
  /** @hide */
  public SignatureSpi getCurrentSpi() { return this; }

  public final void initVerify(PublicKey publicKey) throws InvalidKeyException { engineInitVerify(publicKey); state = VERIFY; }
  public final void initVerify(a2w.jdk.security.cert.Certificate certificate) throws InvalidKeyException {
    if (certificate instanceof a2w.jdk.security.cert.X509Certificate) {
      boolean[] usage = ((a2w.jdk.security.cert.X509Certificate) certificate).getKeyUsage();
      if (usage != null && usage.length > 0 && !usage[0]) throw new InvalidKeyException("Wrong key usage");
    }
    initVerify(certificate.getPublicKey());
  }
  public final void initSign(PrivateKey privateKey) throws InvalidKeyException { engineInitSign(privateKey); state = SIGN; }
  public final void initSign(PrivateKey privateKey, SecureRandom random) throws InvalidKeyException { engineInitSign(privateKey, random); state = SIGN; }

  public final byte[] sign() throws SignatureException {
    if (state != SIGN) throw new SignatureException("object not initialized for signing");
    return engineSign();
  }
  public final int sign(byte[] outbuf, int offset, int len) throws SignatureException {
    if (outbuf == null) throw new IllegalArgumentException("No output buffer given");
    if (offset < 0 || len < 0) throw new IllegalArgumentException("offset or len is less than 0");
    if (outbuf.length - offset < len) throw new IllegalArgumentException("Output buffer too small for specified offset and length");
    if (state != SIGN) throw new SignatureException("object not initialized for signing");
    return engineSign(outbuf, offset, len);
  }
  public final boolean verify(byte[] signature) throws SignatureException {
    if (state != VERIFY) throw new SignatureException("object not initialized for verification");
    return engineVerify(signature);
  }
  public final boolean verify(byte[] signature, int offset, int length) throws SignatureException {
    if (state != VERIFY) throw new SignatureException("object not initialized for verification");
    if (signature == null) throw new IllegalArgumentException("signature is null");
    if (offset < 0 || length < 0) throw new IllegalArgumentException("offset or length is less than 0");
    if (signature.length - offset < length) throw new IllegalArgumentException("signature too small for specified offset and length");
    return engineVerify(signature, offset, length);
  }
  public final void update(byte b) throws SignatureException { check(); engineUpdate(b); }
  public final void update(byte[] data) throws SignatureException { check(); engineUpdate(data, 0, data.length); }
  public final void update(byte[] data, int off, int len) throws SignatureException {
    check();
    if (data == null) throw new IllegalArgumentException("data is null");
    if (off < 0 || len < 0) throw new IllegalArgumentException("off or len is less than 0");
    if (data.length - off < len) throw new IllegalArgumentException("data too small for specified offset and length");
    engineUpdate(data, off, len);
  }
  public final void update(ByteBuffer data) throws SignatureException {
    check();
    if (data == null) throw new NullPointerException();
    engineUpdate(data);
  }
  private void check() throws SignatureException {
    if (state != SIGN && state != VERIFY) throw new SignatureException("object not initialized for signature or verification");
  }

  public String toString() {
    String s = state == SIGN ? "SIGN" : state == VERIFY ? "VERIFY" : "UNINITIALIZED";
    return "Signature object: " + algorithm + "<" + s + ">";
  }
  @Deprecated public final void setParameter(String param, Object value) throws InvalidParameterException { engineSetParameter(param, value); }
  public final void setParameter(AlgorithmParameterSpec params) throws InvalidAlgorithmParameterException { engineSetParameter(params); }
  public final AlgorithmParameters getParameters() { return engineGetParameters(); }
  @Deprecated public final Object getParameter(String param) throws InvalidParameterException { return engineGetParameter(param); }
  public Object clone() throws CloneNotSupportedException {
    if (this instanceof Cloneable) return super.clone();
    throw new CloneNotSupportedException();
  }

  /** a SignatureSpi behind a Signature */
  private static final class Delegate extends Signature {
    private SignatureSpi spi;
    /** made without naming a provider: init may move to another provider whose implementation takes the key */
    boolean delayed;
    Delegate(SignatureSpi spi, Provider p, String algorithm) { super(algorithm); this.spi = spi; provider = p; }

    private interface SpiInit { void init(SignatureSpi spi) throws InvalidKeyException; }
    /**
     * delayed provider selection, as Android's Signature makes at every init when no provider was named: the first
     * provider whose implementation supports the key (an Android Keystore key goes to AndroidKeyStoreBCWorkaround)
     */
    private void choose(a2w.jdk.sec.Key key, SpiInit init) throws InvalidKeyException {
      if (delayed) select(key);
      init.init(spi);
    }
    private void select(a2w.jdk.sec.Key key) throws InvalidKeyException {
      for (Provider p : Security.getProviders()) {
        Provider.Service svc = p.getService("Signature", getAlgorithm());
        if (svc == null || !svc.supportsParameter(key)) continue;
        if (p == provider) return;
        try {
          spi = (SignatureSpi) svc.newInstance(null);
          provider = p;
          return;
        } catch (a2w.jdk.NoSuchAlgorithmException | ClassCastException e) {
          // the next provider
        }
      }
      throw new InvalidKeyException("No provider supports the provided key");
    }

    @Override public SignatureSpi getCurrentSpi() { return spi; }
    @Override public Object clone() throws CloneNotSupportedException {
      if (!(spi instanceof Cloneable)) throw new CloneNotSupportedException();
      Delegate d = new Delegate((SignatureSpi) spi.clone(), provider, getAlgorithm());
      d.state = state;
      return d;
    }
    protected void engineInitVerify(PublicKey k) throws InvalidKeyException { choose(k, s -> s.engineInitVerify(k)); }
    protected void engineInitSign(PrivateKey k) throws InvalidKeyException { choose(k, s -> s.engineInitSign(k)); }
    protected void engineInitSign(PrivateKey k, SecureRandom r) throws InvalidKeyException { choose(k, s -> s.engineInitSign(k, r)); }
    protected void engineUpdate(byte b) throws SignatureException { spi.engineUpdate(b); }
    protected void engineUpdate(byte[] b, int off, int len) throws SignatureException { spi.engineUpdate(b, off, len); }
    protected void engineUpdate(ByteBuffer data) { spi.engineUpdate(data); }
    protected byte[] engineSign() throws SignatureException { return spi.engineSign(); }
    protected int engineSign(byte[] o, int off, int len) throws SignatureException { return spi.engineSign(o, off, len); }
    protected boolean engineVerify(byte[] s) throws SignatureException { return spi.engineVerify(s); }
    protected boolean engineVerify(byte[] s, int off, int len) throws SignatureException { return spi.engineVerify(s, off, len); }
    protected void engineSetParameter(String p, Object v) throws InvalidParameterException { spi.engineSetParameter(p, v); }
    protected void engineSetParameter(AlgorithmParameterSpec p) throws InvalidAlgorithmParameterException { spi.engineSetParameter(p); }
    protected Object engineGetParameter(String p) throws InvalidParameterException { return spi.engineGetParameter(p); }
    protected AlgorithmParameters engineGetParameters() { return spi.engineGetParameters(); }
  }
}
