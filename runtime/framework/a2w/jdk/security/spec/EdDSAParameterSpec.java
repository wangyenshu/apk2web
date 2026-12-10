package a2w.jdk.security.spec;

import java.util.Optional;

/** java.security.spec.EdDSAParameterSpec */
public class EdDSAParameterSpec implements a2w.jdk.sec.spec.AlgorithmParameterSpec {
  private final boolean prehash;
  private final byte[] context;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public EdDSAParameterSpec(a2w.Hidden hidden) { prehash = false; context = null; }
  public EdDSAParameterSpec(boolean prehash) { this.prehash = prehash; this.context = null; }
  public EdDSAParameterSpec(boolean prehash, byte[] context) {
    if (context == null) throw new NullPointerException("context may not be null");
    this.prehash = prehash;
    this.context = context.clone();
  }
  public boolean isPrehash() { return prehash; }
  public Optional<byte[]> getContext() { return context == null ? Optional.empty() : Optional.of(context.clone()); }
}
