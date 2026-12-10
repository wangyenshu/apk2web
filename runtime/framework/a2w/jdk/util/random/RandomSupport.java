package a2w.jdk.util.random;

import java.util.random.RandomGenerator;
import java.util.stream.Stream;

/** The mixing functions, constants and seeding helpers of the JDK's random generators (jdk.internal.util.random). */
final class RandomSupport {
    private RandomSupport() {}

    static final long GOLDEN_RATIO_64 = 0x9e3779b97f4a7c15L;
    static final long SILVER_RATIO_64 = 0x6A09E667F3BCC909L;
    static final int GOLDEN_RATIO_32 = 0x9e3779b9;
    static final int SILVER_RATIO_32 = 0x6A09E667;
    static final double DOUBLE_UNIT = 0x1.0p-53;

    private static long defaultGen = mixStafford13(System.currentTimeMillis()) ^ mixStafford13(System.nanoTime());

    /** a seed for a generator made without one */
    static synchronized long initialSeed() {
        long s = defaultGen;
        defaultGen = s + 2 * GOLDEN_RATIO_64;
        return mixMurmur64(s) ^ mixMurmur64(System.nanoTime());
    }

    static void checkStreamSize(long streamSize) {
        if (streamSize < 0L) throw new IllegalArgumentException("size must be non-negative");
    }

    static long mixMurmur64(long z) {
        z = (z ^ (z >>> 33)) * 0xff51afd7ed558ccdL;
        z = (z ^ (z >>> 33)) * 0xc4ceb9fe1a85ec53L;
        return z ^ (z >>> 33);
    }

    static long mixStafford13(long z) {
        z = (z ^ (z >>> 30)) * 0xbf58476d1ce4e5b9L;
        z = (z ^ (z >>> 27)) * 0x94d049bb133111ebL;
        return z ^ (z >>> 31);
    }

    static long mixLea64(long z) {
        z = (z ^ (z >>> 32)) * 0xdaba0b6eb09322e3L;
        z = (z ^ (z >>> 32)) * 0xdaba0b6eb09322e3L;
        return z ^ (z >>> 32);
    }

    static int mixLea32(int z) {
        z = (z ^ (z >>> 16)) * 0xd36d884b;
        z = (z ^ (z >>> 16)) * 0xd36d884b;
        return z ^ (z >>> 16);
    }

    static int mixMurmur32(int z) {
        z = (z ^ (z >>> 16)) * 0x85ebca6b;
        z = (z ^ (z >>> 13)) * 0xc2b2ae35;
        return z ^ (z >>> 16);
    }

    /** the words of a byte seed (big-endian), filled out as SplitMix would, the last z not all zero */
    static long[] convertSeedBytesToLongs(byte[] seed, int n, int z) {
        long[] result = new long[n];
        int m = Math.min(seed.length, n << 3);
        for (int j = 0; j < m; j++) result[j >> 3] = (result[j >> 3] << 8) | (seed[j] & 0xff);
        long v = result[0];
        for (int j = (m + 7) >> 3; j < n; j++) result[j] = mixMurmur64(v += SILVER_RATIO_64);
        boolean allZero = true;
        for (int j = n - z; j < n; j++) if (result[j] != 0) allZero = false;
        if (allZero) for (int j = n - z; j < n; j++) result[j] = mixMurmur64(v += SILVER_RATIO_64);
        return result;
    }

    static int[] convertSeedBytesToInts(byte[] seed, int n, int z) {
        int[] result = new int[n];
        int m = Math.min(seed.length, n << 2);
        for (int j = 0; j < m; j++) result[j >> 2] = (result[j >> 2] << 8) | (seed[j] & 0xff);
        int v = result[0];
        for (int j = (m + 3) >> 2; j < n; j++) result[j] = mixMurmur32(v += SILVER_RATIO_32);
        boolean allZero = true;
        for (int j = n - z; j < n; j++) if (result[j] != 0) allZero = false;
        if (allZero) for (int j = n - z; j < n; j++) result[j] = mixMurmur32(v += SILVER_RATIO_32);
        return result;
    }

    /** the high 64 bits of the unsigned 128-bit product */
    static long unsignedMultiplyHigh(long x, long y) {
        // Hacker's Delight 8-2 in unsigned arithmetic (TeaVM has no Math.multiplyHigh)
        long x0 = x & 0xFFFFFFFFL, x1 = x >>> 32, y0 = y & 0xFFFFFFFFL, y1 = y >>> 32;
        long w0 = x0 * y0;
        long t = x1 * y0 + (w0 >>> 32);
        long w1 = (t & 0xFFFFFFFFL) + x0 * y1;
        return x1 * y1 + (t >>> 32) + (w1 >>> 32);
    }

    static Stream<RandomGenerator$SplittableGenerator> splits(RandomGenerator$SplittableGenerator self, long size,
            RandomGenerator$SplittableGenerator source) {
        checkStreamSize(size);
        if (source == null) throw new NullPointerException("source should be non-null");
        return Stream.generate(() -> self.split(source)).limit(size).sequential();
    }

    static Stream<RandomGenerator$SplittableGenerator> splits(RandomGenerator$SplittableGenerator self,
            RandomGenerator$SplittableGenerator source) {
        if (source == null) throw new NullPointerException("source should be non-null");
        return Stream.generate(() -> self.split(source)).sequential();
    }

    static RandomGenerator asGenerator(Object o) { return (RandomGenerator) o; }
}
