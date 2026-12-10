package a2w.jdk.util.random;

import java.util.stream.Stream;

/**
 * The JDK's algorithms behind RandomGeneratorFactory: the LXM family (an LCG and an xor-based generator, their sum
 * mixed), Xoroshiro128PlusPlus and Xoshiro256PlusPlus, with the JDK's seeding from a long or bytes, so a seeded
 * generator gives the JDK's sequence. Streams of splits draw each split from the source.
 */
final class Generators {
    private Generators() {}

    /** the splitting part of the LXM generators: a fresh "brine" makes the additive parameter of each split */
    abstract static class Lxm implements RandomGenerator$SplittableGenerator {
        abstract RandomGenerator$SplittableGenerator split(RandomGenerator$SplittableGenerator source, long brine);

        @Override
        public RandomGenerator$SplittableGenerator split() {
            return split(this);
        }

        @Override
        public RandomGenerator$SplittableGenerator split(RandomGenerator$SplittableGenerator source) {
            return split(source, source.nextLong());
        }

        @Override
        public Stream<RandomGenerator$SplittableGenerator> splits(long streamSize) {
            return RandomSupport.splits(this, streamSize, this);
        }

        @Override
        public Stream<RandomGenerator$SplittableGenerator> splits(RandomGenerator$SplittableGenerator source) {
            return RandomSupport.splits(this, source);
        }

        @Override
        public Stream<RandomGenerator$SplittableGenerator> splits(long streamSize, RandomGenerator$SplittableGenerator source) {
            return RandomSupport.splits(this, streamSize, source);
        }
    }

    static final class L32X64MixRandom extends Lxm {
        private static final int M = 0xadb4a92d;
        private final int a;
        private int s, x0, x1;

        L32X64MixRandom(int a, int s, int x0, int x1) {
            this.a = a | 1;
            this.s = s;
            this.x0 = x0;
            this.x1 = x1;
            if ((x0 | x1) == 0) {
                int v = s;
                this.x0 = RandomSupport.mixLea32(v += RandomSupport.GOLDEN_RATIO_32);
                this.x1 = RandomSupport.mixLea32(v + RandomSupport.GOLDEN_RATIO_32);
            }
        }

        L32X64MixRandom(long seed) {
            this(RandomSupport.mixMurmur32((int) ((seed ^= RandomSupport.SILVER_RATIO_64) >>> 32)), 1,
                RandomSupport.mixLea32((int) seed), RandomSupport.mixLea32((int) seed + RandomSupport.GOLDEN_RATIO_32));
        }

        L32X64MixRandom() {
            this(RandomSupport.initialSeed());
        }

        L32X64MixRandom(byte[] seed) {
            this(ints(seed));
        }

        private L32X64MixRandom(int[] data) {
            this(data[0], data[1], data[2], data[3]);
        }

        private static int[] ints(byte[] seed) {
            return RandomSupport.convertSeedBytesToInts(seed, 4, 2);
        }

        @Override
        RandomGenerator$SplittableGenerator split(RandomGenerator$SplittableGenerator source, long brine) {
            return new L32X64MixRandom((int) brine << 1, source.nextInt(), source.nextInt(), source.nextInt());
        }

        @Override
        public int nextInt() {
            int result = RandomSupport.mixLea32(s + x0);
            s = M * s + a;
            int q0 = x0, q1 = x1;
            q1 ^= q0;
            q0 = Integer.rotateLeft(q0, 26);
            q0 = q0 ^ q1 ^ (q1 << 9);
            q1 = Integer.rotateLeft(q1, 13);
            x0 = q0;
            x1 = q1;
            return result;
        }

        @Override
        public long nextLong() {
            return ((long) nextInt() << 32) ^ (long) nextInt();
        }
    }

    static final class L64X128MixRandom extends Lxm {
        private static final long M = 0xd1342543de82ef95L;
        private final long a;
        private long s, x0, x1;
        private final boolean starStar;

        L64X128MixRandom(boolean starStar, long a, long s, long x0, long x1) {
            this.starStar = starStar;
            this.a = a | 1;
            this.s = s;
            this.x0 = x0;
            this.x1 = x1;
            if ((x0 | x1) == 0) {
                long v = s;
                this.x0 = RandomSupport.mixStafford13(v += RandomSupport.GOLDEN_RATIO_64);
                this.x1 = RandomSupport.mixStafford13(v + RandomSupport.GOLDEN_RATIO_64);
            }
        }

        L64X128MixRandom(boolean starStar, long seed) {
            this(starStar, RandomSupport.mixMurmur64(seed ^= RandomSupport.SILVER_RATIO_64), 1,
                RandomSupport.mixStafford13(seed), RandomSupport.mixStafford13(seed + RandomSupport.GOLDEN_RATIO_64));
        }

        L64X128MixRandom(boolean starStar, byte[] seed) {
            this(starStar, RandomSupport.convertSeedBytesToLongs(seed, 4, 2));
        }

        private L64X128MixRandom(boolean starStar, long[] data) {
            this(starStar, data[0], data[1], data[2], data[3]);
        }

        @Override
        RandomGenerator$SplittableGenerator split(RandomGenerator$SplittableGenerator source, long brine) {
            return new L64X128MixRandom(starStar, brine << 1, source.nextLong(), source.nextLong(), source.nextLong());
        }

        @Override
        public long nextLong() {
            long result = starStar ? Long.rotateLeft((s + x0) * 5, 7) * 9 : RandomSupport.mixLea64(s + x0);
            s = M * s + a;
            long q0 = x0, q1 = x1;
            q1 ^= q0;
            q0 = Long.rotateLeft(q0, 24);
            q0 = q0 ^ q1 ^ (q1 << 16);
            q1 = Long.rotateLeft(q1, 37);
            x0 = q0;
            x1 = q1;
            return result;
        }
    }

    static final class L64X256MixRandom extends Lxm {
        private static final long M = 0xd1342543de82ef95L;
        private final long a;
        private long s, x0, x1, x2, x3;

        L64X256MixRandom(long a, long s, long x0, long x1, long x2, long x3) {
            this.a = a | 1;
            this.s = s;
            this.x0 = x0;
            this.x1 = x1;
            this.x2 = x2;
            this.x3 = x3;
            if ((x0 | x1 | x2 | x3) == 0) {
                long v = s;
                this.x0 = RandomSupport.mixStafford13(v += RandomSupport.GOLDEN_RATIO_64);
                this.x1 = RandomSupport.mixStafford13(v += RandomSupport.GOLDEN_RATIO_64);
                this.x2 = RandomSupport.mixStafford13(v += RandomSupport.GOLDEN_RATIO_64);
                this.x3 = RandomSupport.mixStafford13(v + RandomSupport.GOLDEN_RATIO_64);
            }
        }

        L64X256MixRandom(long seed) {
            this(RandomSupport.mixMurmur64(seed ^= RandomSupport.SILVER_RATIO_64), 1,
                RandomSupport.mixStafford13(seed),
                RandomSupport.mixStafford13(seed += RandomSupport.GOLDEN_RATIO_64),
                RandomSupport.mixStafford13(seed += RandomSupport.GOLDEN_RATIO_64),
                RandomSupport.mixStafford13(seed + RandomSupport.GOLDEN_RATIO_64));
        }

        L64X256MixRandom(byte[] seed) {
            this(RandomSupport.convertSeedBytesToLongs(seed, 6, 4));
        }

        private L64X256MixRandom(long[] d) {
            this(d[0], d[1], d[2], d[3], d[4], d[5]);
        }

        @Override
        RandomGenerator$SplittableGenerator split(RandomGenerator$SplittableGenerator source, long brine) {
            return new L64X256MixRandom(brine << 1, source.nextLong(), source.nextLong(), source.nextLong(),
                source.nextLong(), source.nextLong());
        }

        @Override
        public long nextLong() {
            long result = RandomSupport.mixLea64(s + x0);
            s = M * s + a;
            long q0 = x0, q1 = x1, q2 = x2, q3 = x3;
            long t = q1 << 17;
            q2 ^= q0;
            q3 ^= q1;
            q1 ^= q2;
            q0 ^= q3;
            q2 ^= t;
            q3 = Long.rotateLeft(q3, 45);
            x0 = q0;
            x1 = q1;
            x2 = q2;
            x3 = q3;
            return result;
        }
    }

    static final class L64X1024MixRandom extends Lxm {
        private static final long M = 0xd1342543de82ef95L;
        private static final int N = 16;
        private final long a;
        private long s;
        private final long[] x;
        private int p;

        L64X1024MixRandom(long a, long s, long[] x16) {
            this.a = a | 1;
            this.s = s;
            x = x16.clone();
            p = N - 1;
            boolean zero = true;
            for (long v : x) if (v != 0) zero = false;
            if (zero) {
                long v = s;
                for (int j = 0; j < N; j++) x[j] = RandomSupport.mixStafford13(v += RandomSupport.GOLDEN_RATIO_64);
            }
        }

        L64X1024MixRandom(long seed) {
            this(RandomSupport.mixMurmur64(seed ^= RandomSupport.SILVER_RATIO_64), 1, fill(seed));
        }

        private static long[] fill(long seed) {
            long[] x = new long[N];
            for (int j = 0; j < N; j++) {
                x[j] = RandomSupport.mixStafford13(seed);
                seed += RandomSupport.GOLDEN_RATIO_64;
            }
            return x;
        }

        L64X1024MixRandom(byte[] seed) {
            this(RandomSupport.convertSeedBytesToLongs(seed, 2 + N, N));
        }

        private L64X1024MixRandom(long[] d) {
            this(d[0], d[1], java.util.Arrays.copyOfRange(d, 2, 2 + N));
        }

        @Override
        RandomGenerator$SplittableGenerator split(RandomGenerator$SplittableGenerator source, long brine) {
            long s = source.nextLong();
            long[] x16 = new long[N];
            for (int j = 0; j < N; j++) x16[j] = source.nextLong();
            return new L64X1024MixRandom(brine << 1, s, x16);
        }

        @Override
        public long nextLong() {
            int q = p;
            long s0 = x[p = (p + 1) & (N - 1)];
            long s15 = x[q];
            long result = RandomSupport.mixLea64(s + s0);
            s = M * s + a;
            s15 ^= s0;
            x[q] = Long.rotateLeft(s0, 25) ^ s15 ^ (s15 << 27);
            x[p] = Long.rotateLeft(s15, 36);
            return result;
        }
    }

    /** L128X128MixRandom, L128X256MixRandom and L128X1024MixRandom: a 128-bit LCG with xoroshiro128, xoshiro256 or xoroshiro1024 */
    static final class L128Random extends Lxm {
        private static final long ML = 0xd605bbb58c8abbfdL;
        private final int kind; // 2, 4 or 16 longs of xor state
        private final long ah, al;
        private long sh, sl;
        private final long[] x;
        private int p;

        L128Random(int kind, long ah, long al, long sh, long sl, long[] xs) {
            this.kind = kind;
            this.ah = ah;
            this.al = al | 1;
            this.sh = sh;
            this.sl = sl;
            x = xs.clone();
            p = kind - 1;
            boolean zero = true;
            for (long v : x) if (v != 0) zero = false;
            if (zero) {
                long v = sh;
                for (int j = 0; j < kind; j++) x[j] = RandomSupport.mixStafford13(v += RandomSupport.GOLDEN_RATIO_64);
            }
        }

        L128Random(int kind, long seed) {
            this(kind, RandomSupport.mixMurmur64(seed ^= RandomSupport.SILVER_RATIO_64),
                RandomSupport.mixMurmur64(seed += RandomSupport.GOLDEN_RATIO_64), 0, 1, fill(kind, seed));
        }

        private static long[] fill(int kind, long seed) {
            long[] x = new long[kind];
            for (int j = 0; j < kind; j++) {
                x[j] = RandomSupport.mixStafford13(seed);
                seed += RandomSupport.GOLDEN_RATIO_64;
            }
            return x;
        }

        L128Random(int kind, byte[] seed) {
            this(kind, RandomSupport.convertSeedBytesToLongs(seed, 4 + kind, kind));
        }

        private L128Random(int kind, long[] d) {
            this(kind, d[0], d[1], d[2], d[3], java.util.Arrays.copyOfRange(d, 4, 4 + kind));
        }

        @Override
        RandomGenerator$SplittableGenerator split(RandomGenerator$SplittableGenerator source, long brine) {
            long ah = source.nextLong(), sh = source.nextLong(), sl = source.nextLong();
            long[] xs = new long[kind];
            for (int j = 0; j < kind; j++) xs[j] = source.nextLong();
            return new L128Random(kind, ah, brine << 1, sh, sl, xs);
        }

        @Override
        public long nextLong() {
            long result;
            if (kind == 16) {
                int q = p;
                long s0 = x[p = (p + 1) & 15];
                long s15 = x[q];
                result = RandomSupport.mixLea64(sh + s0);
                lcg();
                s15 ^= s0;
                x[q] = Long.rotateLeft(s0, 25) ^ s15 ^ (s15 << 27);
                x[p] = Long.rotateLeft(s15, 36);
                return result;
            }
            result = RandomSupport.mixLea64(sh + x[0]);
            lcg();
            if (kind == 2) {
                long q0 = x[0], q1 = x[1];
                q1 ^= q0;
                q0 = Long.rotateLeft(q0, 24);
                q0 = q0 ^ q1 ^ (q1 << 16);
                q1 = Long.rotateLeft(q1, 37);
                x[0] = q0;
                x[1] = q1;
            } else {
                long q0 = x[0], q1 = x[1], q2 = x[2], q3 = x[3];
                long t = q1 << 17;
                q2 ^= q0;
                q3 ^= q1;
                q1 ^= q2;
                q0 ^= q3;
                q2 ^= t;
                q3 = Long.rotateLeft(q3, 45);
                x[0] = q0;
                x[1] = q1;
                x[2] = q2;
                x[3] = q3;
            }
            return result;
        }

        /** s = ((1 << 64) + ML) * s + a in 128 bits */
        private void lcg() {
            long u = ML * sl;
            sh = (ML * sh) + RandomSupport.unsignedMultiplyHigh(ML, sl) + sl + ah;
            sl = u + al;
            if (Long.compareUnsigned(sl, u) < 0) ++sh;
        }
    }

    static final class Xoroshiro128PlusPlus implements RandomGenerator$LeapableGenerator {
        private static final long[] JUMP = {0x2bd7a6a6e99c2ddcL, 0x0992ccaf6a6fca05L};
        private static final long[] LEAP = {0x360fd5f2cf8d5d99L, 0x9c6e6877736c46e3L};
        private long x0, x1;

        Xoroshiro128PlusPlus(long x0, long x1) {
            this.x0 = x0;
            this.x1 = x1;
            if ((x0 | x1) == 0) {
                this.x0 = RandomSupport.GOLDEN_RATIO_64;
                this.x1 = RandomSupport.SILVER_RATIO_64;
            }
        }

        Xoroshiro128PlusPlus(long seed) {
            this(RandomSupport.mixStafford13(seed ^= RandomSupport.SILVER_RATIO_64),
                RandomSupport.mixStafford13(seed + RandomSupport.GOLDEN_RATIO_64));
        }

        Xoroshiro128PlusPlus(byte[] seed) {
            this(RandomSupport.convertSeedBytesToLongs(seed, 2, 2));
        }

        private Xoroshiro128PlusPlus(long[] d) {
            this(d[0], d[1]);
        }

        @Override
        public Xoroshiro128PlusPlus copy() {
            return new Xoroshiro128PlusPlus(x0, x1);
        }

        @Override
        public long nextLong() {
            long s0 = x0, s1 = x1;
            long result = Long.rotateLeft(s0 + s1, 17) + s0;
            s1 ^= s0;
            x0 = Long.rotateLeft(s0, 49) ^ s1 ^ (s1 << 21);
            x1 = Long.rotateLeft(s1, 28);
            return result;
        }

        @Override public double jumpDistance() { return 0x1.0p64; }
        @Override public double leapDistance() { return 0x1.0p96; }
        @Override public void jump() { jumpAlgorithm(JUMP); }
        @Override public void leap() { jumpAlgorithm(LEAP); }

        private void jumpAlgorithm(long[] table) {
            long s0 = 0, s1 = 0;
            for (long word : table) {
                for (int b = 0; b < 64; b++) {
                    if ((word & (1L << b)) != 0) {
                        s0 ^= x0;
                        s1 ^= x1;
                    }
                    nextLong();
                }
            }
            x0 = s0;
            x1 = s1;
        }
    }

    static final class Xoshiro256PlusPlus implements RandomGenerator$LeapableGenerator {
        private static final long[] JUMP = {0x180ec6d33cfd0abaL, 0xd5a61266f0c9392cL, 0xa9582618e03fc9aaL, 0x39abdc4529b1661cL};
        private static final long[] LEAP = {0x76e15d3efefdcbbfL, 0xc5004e441c522fb3L, 0x77710069854ee241L, 0x39109bb02acbe635L};
        private long x0, x1, x2, x3;

        Xoshiro256PlusPlus(long x0, long x1, long x2, long x3) {
            this.x0 = x0;
            this.x1 = x1;
            this.x2 = x2;
            this.x3 = x3;
            if ((x0 | x1 | x2 | x3) == 0) {
                long v = RandomSupport.GOLDEN_RATIO_64;
                this.x0 = RandomSupport.mixStafford13(v += RandomSupport.GOLDEN_RATIO_64);
                this.x1 = RandomSupport.mixStafford13(v += RandomSupport.GOLDEN_RATIO_64);
                this.x2 = RandomSupport.mixStafford13(v += RandomSupport.GOLDEN_RATIO_64);
                this.x3 = RandomSupport.mixStafford13(v + RandomSupport.GOLDEN_RATIO_64);
            }
        }

        Xoshiro256PlusPlus(long seed) {
            this(RandomSupport.mixStafford13(seed ^= RandomSupport.SILVER_RATIO_64),
                RandomSupport.mixStafford13(seed += RandomSupport.GOLDEN_RATIO_64),
                RandomSupport.mixStafford13(seed += RandomSupport.GOLDEN_RATIO_64),
                RandomSupport.mixStafford13(seed + RandomSupport.GOLDEN_RATIO_64));
        }

        Xoshiro256PlusPlus(byte[] seed) {
            this(RandomSupport.convertSeedBytesToLongs(seed, 4, 4));
        }

        private Xoshiro256PlusPlus(long[] d) {
            this(d[0], d[1], d[2], d[3]);
        }

        @Override
        public Xoshiro256PlusPlus copy() {
            return new Xoshiro256PlusPlus(x0, x1, x2, x3);
        }

        @Override
        public long nextLong() {
            long result = Long.rotateLeft(x0 + x3, 23) + x0;
            long q0 = x0, q1 = x1, q2 = x2, q3 = x3;
            long t = q1 << 17;
            q2 ^= q0;
            q3 ^= q1;
            q1 ^= q2;
            q0 ^= q3;
            q2 ^= t;
            q3 = Long.rotateLeft(q3, 45);
            x0 = q0;
            x1 = q1;
            x2 = q2;
            x3 = q3;
            return result;
        }

        @Override public double jumpDistance() { return 0x1.0p128; }
        @Override public double leapDistance() { return 0x1.0p192; }
        @Override public void jump() { jumpAlgorithm(JUMP); }
        @Override public void leap() { jumpAlgorithm(LEAP); }

        private void jumpAlgorithm(long[] table) {
            long s0 = 0, s1 = 0, s2 = 0, s3 = 0;
            for (long word : table) {
                for (int b = 0; b < 64; b++) {
                    if ((word & (1L << b)) != 0) {
                        s0 ^= x0;
                        s1 ^= x1;
                        s2 ^= x2;
                        s3 ^= x3;
                    }
                    nextLong();
                }
            }
            x0 = s0;
            x1 = s1;
            x2 = s2;
            x3 = s3;
        }
    }
}
