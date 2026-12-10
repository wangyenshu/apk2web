package a2w.jdk.security;

import java.util.Locale;

/** java.security.DrbgParameters: the parameters of a DRBG SecureRandom (plain data here: the classlib's SecureRandom takes none). */
public class DrbgParameters {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public DrbgParameters(a2w.Hidden hidden) { }
  private DrbgParameters() { }

  public enum Capability {
    PR_AND_RESEED, RESEED_ONLY, NONE;
    public String toString() { return name().toLowerCase(Locale.ROOT); }
    public boolean supportsReseeding() { return this != NONE; }
    public boolean supportsPredictionResistance() { return this == PR_AND_RESEED; }
  }

  private static void checkStrength(int strength) {
    if (strength < -1) throw new IllegalArgumentException("Illegal security strength: " + strength);
  }

  public static final class Instantiation implements SecureRandomParameters {
    private final int strength;
    private final Capability capability;
    private final byte[] personalizationString;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Instantiation(a2w.Hidden hidden) { this(-1, Capability.NONE, null); }
    private Instantiation(int strength, Capability capability, byte[] personalizationString) {
      checkStrength(strength);
      if (capability == null) throw new NullPointerException("capability cannot be null");
      this.strength = strength;
      this.capability = capability;
      this.personalizationString = personalizationString == null ? null : personalizationString.clone();
    }
    public int getStrength() { return strength; }
    public Capability getCapability() { return capability; }
    public byte[] getPersonalizationString() { return personalizationString == null ? null : personalizationString.clone(); }
    public String toString() { return strength + "," + capability + "," + personalizationString; }
  }

  public static final class NextBytes implements SecureRandomParameters {
    private final int strength;
    private final boolean predictionResistance;
    private final byte[] additionalInput;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public NextBytes(a2w.Hidden hidden) { this(-1, false, null); }
    private NextBytes(int strength, boolean predictionResistance, byte[] additionalInput) {
      checkStrength(strength);
      this.strength = strength;
      this.predictionResistance = predictionResistance;
      this.additionalInput = additionalInput == null ? null : additionalInput.clone();
    }
    public int getStrength() { return strength; }
    public boolean getPredictionResistance() { return predictionResistance; }
    public byte[] getAdditionalInput() { return additionalInput == null ? null : additionalInput.clone(); }
  }

  public static final class Reseed implements SecureRandomParameters {
    private final boolean predictionResistance;
    private final byte[] additionalInput;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Reseed(a2w.Hidden hidden) { this(false, null); }
    private Reseed(boolean predictionResistance, byte[] additionalInput) {
      this.predictionResistance = predictionResistance;
      this.additionalInput = additionalInput == null ? null : additionalInput.clone();
    }
    public boolean getPredictionResistance() { return predictionResistance; }
    public byte[] getAdditionalInput() { return additionalInput == null ? null : additionalInput.clone(); }
  }

  public static Instantiation instantiation(int strength, Capability capability, byte[] personalizationString) {
    return new Instantiation(strength, capability, personalizationString);
  }
  public static NextBytes nextBytes(int strength, boolean predictionResistance, byte[] additionalInput) {
    return new NextBytes(strength, predictionResistance, additionalInput);
  }
  public static Reseed reseed(boolean predictionResistance, byte[] additionalInput) {
    return new Reseed(predictionResistance, additionalInput);
  }
}
