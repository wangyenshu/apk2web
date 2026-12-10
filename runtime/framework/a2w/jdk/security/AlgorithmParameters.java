package a2w.jdk.security;

import a2w.crypto.jca.Providers;
import a2w.jdk.NoSuchAlgorithmException;
import a2w.jdk.sec.spec.AlgorithmParameterSpec;
import a2w.jdk.security.spec.InvalidParameterSpecException;
import java.io.IOException;

/** java.security.AlgorithmParameters over an AlgorithmParametersSpi */
public class AlgorithmParameters {
  private final AlgorithmParametersSpi spi;
  private final Provider provider;
  private final String algorithm;
  private boolean initialized;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public AlgorithmParameters(a2w.Hidden hidden) { this(null, null, null); }
  protected AlgorithmParameters(AlgorithmParametersSpi paramSpi, Provider provider, String algorithm) {
    spi = paramSpi; this.provider = provider; this.algorithm = algorithm;
  }
  public static AlgorithmParameters getInstance(String algorithm) throws NoSuchAlgorithmException {
    Providers.Found f = Providers.find("AlgorithmParameters", algorithm);
    return new AlgorithmParameters((AlgorithmParametersSpi) f.spi, f.provider, algorithm);
  }
  public static AlgorithmParameters getInstance(String algorithm, String provider) throws NoSuchAlgorithmException, NoSuchProviderException {
    Providers.Found f = Providers.find("AlgorithmParameters", algorithm, provider);
    return new AlgorithmParameters((AlgorithmParametersSpi) f.spi, f.provider, algorithm);
  }
  public static AlgorithmParameters getInstance(String algorithm, Provider provider) throws NoSuchAlgorithmException {
    Providers.Found f = Providers.find("AlgorithmParameters", algorithm, provider);
    return new AlgorithmParameters((AlgorithmParametersSpi) f.spi, f.provider, algorithm);
  }
  public final String getAlgorithm() { return algorithm; }
  public final Provider getProvider() { return provider; }
  public final void init(AlgorithmParameterSpec paramSpec) throws InvalidParameterSpecException {
    if (initialized) throw new InvalidParameterSpecException("already initialized");
    spi.engineInit(paramSpec);
    initialized = true;
  }
  public final void init(byte[] params) throws IOException {
    if (initialized) throw new IOException("already initialized");
    spi.engineInit(params);
    initialized = true;
  }
  public final void init(byte[] params, String format) throws IOException {
    if (initialized) throw new IOException("already initialized");
    spi.engineInit(params, format);
    initialized = true;
  }
  public final <T extends AlgorithmParameterSpec> T getParameterSpec(Class<T> paramSpec) throws InvalidParameterSpecException {
    if (!initialized) throw new InvalidParameterSpecException("not initialized");
    return spi.engineGetParameterSpec(paramSpec);
  }
  public final byte[] getEncoded() throws IOException {
    if (!initialized) throw new IOException("not initialized");
    return spi.engineGetEncoded();
  }
  public final byte[] getEncoded(String format) throws IOException {
    if (!initialized) throw new IOException("not initialized");
    return spi.engineGetEncoded(format);
  }
  public final String toString() { return initialized ? spi.engineToString() : null; }
}
