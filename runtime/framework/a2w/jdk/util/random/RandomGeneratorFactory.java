package a2w.jdk.util.random;

import java.math.BigInteger;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.function.LongFunction;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;

/**
 * java.util.random.RandomGeneratorFactory (TeaVM has none): the JDK's random generator algorithms by name, with
 * their properties (group, state bits, equidistribution, period, kind), L32X64MixRandom by default.
 */
public final class RandomGeneratorFactory<T extends RandomGenerator> {
    private static final int SPLITTABLE = 1, JUMPABLE = 2, LEAPABLE = 4, ARBITRARILY_JUMPABLE = 8, STREAMABLE = 16;
    private static final String DEFAULT_ALGORITHM = "L32X64MixRandom";
    private static Map<String, RandomGeneratorFactory<RandomGenerator>> factories;

    private final String name, group;
    private final int i, j, k, equidistribution, kind;
    private final boolean stochastic;
    private final Supplier<RandomGenerator> noSeed;
    private final LongFunction<RandomGenerator> longSeed;
    private final Function<byte[], RandomGenerator> bytesSeed;

    private RandomGeneratorFactory(String name, String group, int i, int j, int k, int equidistribution, boolean stochastic,
            int kind, Supplier<RandomGenerator> noSeed, LongFunction<RandomGenerator> longSeed,
            Function<byte[], RandomGenerator> bytesSeed) {
        this.name = name;
        this.group = group;
        this.i = i;
        this.j = j;
        this.k = k;
        this.equidistribution = equidistribution;
        this.stochastic = stochastic;
        this.kind = kind;
        this.noSeed = noSeed;
        this.longSeed = longSeed;
        this.bytesSeed = bytesSeed;
    }

    private static void add(Map<String, RandomGeneratorFactory<RandomGenerator>> m, String name, String group, int i, int j,
            int k, int eq, boolean stochastic, int kind, Supplier<RandomGenerator> noSeed, LongFunction<RandomGenerator> longSeed,
            Function<byte[], RandomGenerator> bytesSeed) {
        m.put(name, new RandomGeneratorFactory<>(name, group, i, j, k, eq, stochastic, kind, noSeed, longSeed, bytesSeed));
    }

    private static synchronized Map<String, RandomGeneratorFactory<RandomGenerator>> factories() {
        if (factories != null) return factories;
        Map<String, RandomGeneratorFactory<RandomGenerator>> m = new LinkedHashMap<>();
        int split = SPLITTABLE | STREAMABLE, leap = JUMPABLE | LEAPABLE | STREAMABLE;
        add(m, "L32X64MixRandom", "LXM", 64, 1, 32, 1, false, split, () -> new Generators.L32X64MixRandom(),
            Generators.L32X64MixRandom::new, Generators.L32X64MixRandom::new);
        add(m, "L64X128MixRandom", "LXM", 128, 1, 64, 2, false, split,
            () -> new Generators.L64X128MixRandom(false, RandomSupport.initialSeed()),
            s -> new Generators.L64X128MixRandom(false, s), b -> new Generators.L64X128MixRandom(false, b));
        add(m, "L64X128StarStarRandom", "LXM", 128, 1, 64, 2, false, split,
            () -> new Generators.L64X128MixRandom(true, RandomSupport.initialSeed()),
            s -> new Generators.L64X128MixRandom(true, s), b -> new Generators.L64X128MixRandom(true, b));
        add(m, "L64X256MixRandom", "LXM", 256, 1, 64, 4, false, split,
            () -> new Generators.L64X256MixRandom(RandomSupport.initialSeed()),
            Generators.L64X256MixRandom::new, Generators.L64X256MixRandom::new);
        add(m, "L64X1024MixRandom", "LXM", 1024, 1, 64, 16, false, split,
            () -> new Generators.L64X1024MixRandom(RandomSupport.initialSeed()),
            Generators.L64X1024MixRandom::new, Generators.L64X1024MixRandom::new);
        add(m, "L128X128MixRandom", "LXM", 128, 1, 128, 1, false, split,
            () -> new Generators.L128Random(2, RandomSupport.initialSeed()),
            s -> new Generators.L128Random(2, s), b -> new Generators.L128Random(2, b));
        add(m, "L128X256MixRandom", "LXM", 256, 1, 128, 1, false, split,
            () -> new Generators.L128Random(4, RandomSupport.initialSeed()),
            s -> new Generators.L128Random(4, s), b -> new Generators.L128Random(4, b));
        add(m, "L128X1024MixRandom", "LXM", 1024, 1, 128, 1, false, split,
            () -> new Generators.L128Random(16, RandomSupport.initialSeed()),
            s -> new Generators.L128Random(16, s), b -> new Generators.L128Random(16, b));
        add(m, "Xoroshiro128PlusPlus", "Xoroshiro", 128, 1, 0, 1, false, leap,
            () -> new Generators.Xoroshiro128PlusPlus(RandomSupport.initialSeed()),
            Generators.Xoroshiro128PlusPlus::new, Generators.Xoroshiro128PlusPlus::new);
        add(m, "Xoshiro256PlusPlus", "Xoshiro", 256, 1, 0, 3, false, leap,
            () -> new Generators.Xoshiro256PlusPlus(RandomSupport.initialSeed()),
            Generators.Xoshiro256PlusPlus::new, Generators.Xoshiro256PlusPlus::new);
        add(m, "Random", "Legacy", 48, 0, 0, 0, false, 0, () -> new java.util.Random(), s -> new java.util.Random(s), null);
        add(m, "SecureRandom", "Legacy", 0, 0, 0, Integer.MAX_VALUE, true, 0, () -> new java.security.SecureRandom(), null,
            b -> new java.security.SecureRandom(b));
        add(m, "SplittableRandom", "Legacy", 64, 0, 0, 1, false, split, () -> new a2w.jdk.util.SplittableRandom(),
            s -> new a2w.jdk.util.SplittableRandom(s), null);
        return factories = m;
    }

    @SuppressWarnings("unchecked")
    static <T extends RandomGenerator> RandomGeneratorFactory<T> of(String name, Class<?> category) {
        if (name == null) throw new NullPointerException("name must not be null");
        RandomGeneratorFactory<RandomGenerator> f = factories().get(name);
        if (f == null) {
            throw new IllegalArgumentException("No implementation of the random number generator algorithm \"" + name + "\" is available");
        }
        String required = null;
        if (category == RandomGenerator$SplittableGenerator.class && !f.isSplittable()) required = "SplittableGenerator";
        else if (category == RandomGenerator$ArbitrarilyJumpableGenerator.class && !f.isArbitrarilyJumpable()) required = "ArbitrarilyJumpableGenerator";
        else if (category == RandomGenerator$LeapableGenerator.class && !f.isLeapable()) required = "LeapableGenerator";
        else if (category == RandomGenerator$JumpableGenerator.class && !f.isJumpable()) required = "JumpableGenerator";
        else if (category == RandomGenerator$StreamableGenerator.class && !f.isStreamable()) required = "StreamableGenerator";
        if (required != null) {
            throw new IllegalArgumentException("The random number generator algorithm \"" + name
                + "\" is not implemented with the interface \"" + required + "\"");
        }
        return (RandomGeneratorFactory<T>) (RandomGeneratorFactory<?>) f;
    }

    public static <T extends RandomGenerator> RandomGeneratorFactory<T> of(String name) {
        return of(name, RandomGenerator.class);
    }

    public static RandomGeneratorFactory<RandomGenerator> getDefault() {
        return factories().get(DEFAULT_ALGORITHM);
    }

    public static Stream<RandomGeneratorFactory<RandomGenerator>> all() {
        return factories().values().stream().filter(f -> !f.isDeprecated()).sequential();
    }

    public String name() { return name; }
    public String group() { return group; }

    public int stateBits() {
        return i == 0 && k == 0 ? Integer.MAX_VALUE : i + k;
    }

    public int equidistribution() { return equidistribution; }

    public BigInteger period() {
        if (i == 0 && j == 0 && k == 0) return BigInteger.ZERO;
        return BigInteger.ONE.shiftLeft(i).subtract(BigInteger.valueOf(j)).shiftLeft(k);
    }

    public boolean isStatistical() { return !stochastic; }
    public boolean isStochastic() { return stochastic; }
    public boolean isHardware() { return false; }
    public boolean isArbitrarilyJumpable() { return (kind & ARBITRARILY_JUMPABLE) != 0; }
    public boolean isJumpable() { return (kind & JUMPABLE) != 0; }
    public boolean isLeapable() { return (kind & LEAPABLE) != 0; }
    public boolean isSplittable() { return (kind & SPLITTABLE) != 0; }
    public boolean isStreamable() { return (kind & STREAMABLE) != 0; }
    public boolean isDeprecated() { return false; }

    @SuppressWarnings("unchecked")
    public T create() {
        return (T) noSeed.get();
    }

    @SuppressWarnings("unchecked")
    public T create(long seed) {
        return longSeed == null ? create() : (T) longSeed.apply(seed);
    }

    @SuppressWarnings("unchecked")
    public T create(byte[] seed) {
        if (seed == null) throw new NullPointerException("seed must not be null");
        return bytesSeed == null ? create() : (T) bytesSeed.apply(seed);
    }
}
