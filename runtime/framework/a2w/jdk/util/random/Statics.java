package a2w.jdk.util.random;

import java.util.random.RandomGenerator;

/** The static and default members of RandomGenerator and Random that TeaVM lacks (see a2w.jdk.Compat). */
public final class Statics {
    private Statics() {}

    public static RandomGenerator of(String name) {
        return RandomGeneratorFactory.<RandomGenerator>of(name, RandomGenerator.class).create();
    }

    public static RandomGenerator getDefault() {
        return of("L32X64MixRandom");
    }

    /** an exponentially distributed value of mean 1 (by inversion; the JDK uses a ziggurat, so its sequence differs) */
    public static double nextExponential(RandomGenerator rng) {
        return -Math.log1p(-rng.nextDouble());
    }

    public static java.util.Random randomFrom(RandomGenerator generator) {
        return RandomWrapper.wrap(generator);
    }
}
