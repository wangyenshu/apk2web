package a2w.jdk.util.random;

import java.util.random.RandomGenerator;

/** java.util.Random.from(generator): a Random whose values come from the generator; setSeed is unsupported. */
final class RandomWrapper extends java.util.Random {
    private final RandomGenerator generator;
    private final boolean initialized;

    RandomWrapper(RandomGenerator generator) {
        this.generator = generator;
        initialized = true;
    }

    @Override
    public synchronized void setSeed(long seed) {
        if (initialized) throw new UnsupportedOperationException();
    }

    @Override public void nextBytes(byte[] bytes) { generator.nextBytes(bytes); }
    @Override public int nextInt() { return generator.nextInt(); }
    @Override public int nextInt(int bound) { return generator.nextInt(bound); }
    @Override public int nextInt(int origin, int bound) { return generator.nextInt(origin, bound); }
    @Override public long nextLong() { return generator.nextLong(); }
    @Override public long nextLong(long bound) { return generator.nextLong(bound); }
    @Override public long nextLong(long origin, long bound) { return generator.nextLong(origin, bound); }
    @Override public boolean nextBoolean() { return generator.nextBoolean(); }
    @Override public float nextFloat() { return generator.nextFloat(); }
    @Override public float nextFloat(float bound) { return generator.nextFloat(bound); }
    @Override public float nextFloat(float origin, float bound) { return generator.nextFloat(origin, bound); }
    @Override public double nextDouble() { return generator.nextDouble(); }
    @Override public double nextDouble(double bound) { return generator.nextDouble(bound); }
    @Override public double nextDouble(double origin, double bound) { return generator.nextDouble(origin, bound); }
    @Override public double nextGaussian() { return generator.nextGaussian(); }
    @Override public double nextGaussian(double mean, double stddev) { return generator.nextGaussian(mean, stddev); }
    @Override public java.util.stream.IntStream ints(long streamSize) { return generator.ints(streamSize); }
    @Override public java.util.stream.IntStream ints() { return generator.ints(); }
    @Override public java.util.stream.IntStream ints(long streamSize, int origin, int bound) { return generator.ints(streamSize, origin, bound); }
    @Override public java.util.stream.IntStream ints(int origin, int bound) { return generator.ints(origin, bound); }
    @Override public java.util.stream.LongStream longs(long streamSize) { return generator.longs(streamSize); }
    @Override public java.util.stream.LongStream longs() { return generator.longs(); }
    @Override public java.util.stream.LongStream longs(long streamSize, long origin, long bound) { return generator.longs(streamSize, origin, bound); }
    @Override public java.util.stream.LongStream longs(long origin, long bound) { return generator.longs(origin, bound); }
    @Override public java.util.stream.DoubleStream doubles(long streamSize) { return generator.doubles(streamSize); }
    @Override public java.util.stream.DoubleStream doubles() { return generator.doubles(); }
    @Override public java.util.stream.DoubleStream doubles(long streamSize, double origin, double bound) { return generator.doubles(streamSize, origin, bound); }
    @Override public java.util.stream.DoubleStream doubles(double origin, double bound) { return generator.doubles(origin, bound); }

    /** Random.from */
    static java.util.Random wrap(RandomGenerator generator) {
        if (generator == null) throw new NullPointerException();
        if (generator instanceof java.util.Random) return (java.util.Random) generator;
        return new RandomWrapper(generator);
    }
}
