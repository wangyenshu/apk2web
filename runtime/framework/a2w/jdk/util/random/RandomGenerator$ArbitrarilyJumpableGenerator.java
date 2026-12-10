package a2w.jdk.util.random;

import java.util.stream.Stream;

/** java.util.random.RandomGenerator.ArbitrarilyJumpableGenerator: a generator that jumps any distance. */
public interface RandomGenerator$ArbitrarilyJumpableGenerator extends RandomGenerator$LeapableGenerator {
    static RandomGenerator$ArbitrarilyJumpableGenerator of(String name) {
        return RandomGeneratorFactory.<RandomGenerator$ArbitrarilyJumpableGenerator>of(name, RandomGenerator$ArbitrarilyJumpableGenerator.class).create();
    }

    @Override
    RandomGenerator$ArbitrarilyJumpableGenerator copy();

    void jump(double distance);

    default void jumpPowerOfTwo(int logDistance) {
        jump(Math.scalb(1.0, logDistance));
    }

    default Stream<RandomGenerator$ArbitrarilyJumpableGenerator> jumps(double distance) {
        return Stream.generate(() -> copyAndJump(distance)).sequential();
    }

    default Stream<RandomGenerator$ArbitrarilyJumpableGenerator> jumps(long streamSize, double distance) {
        RandomSupport.checkStreamSize(streamSize);
        return jumps(distance).limit(streamSize);
    }

    @Override
    default void jump() {
        jump(jumpDistance());
    }

    @Override
    default void leap() {
        jump(leapDistance());
    }

    default RandomGenerator$ArbitrarilyJumpableGenerator copyAndJump(double distance) {
        RandomGenerator$ArbitrarilyJumpableGenerator result = copy();
        jump(distance);
        return result;
    }
}
