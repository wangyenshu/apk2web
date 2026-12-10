package a2w.jdk.util.random;

import java.util.random.RandomGenerator;
import java.util.stream.Stream;

/** java.util.random.RandomGenerator.JumpableGenerator: a generator that jumps far ahead in its sequence. */
public interface RandomGenerator$JumpableGenerator extends RandomGenerator$StreamableGenerator {
    static RandomGenerator$JumpableGenerator of(String name) {
        return RandomGeneratorFactory.<RandomGenerator$JumpableGenerator>of(name, RandomGenerator$JumpableGenerator.class).create();
    }

    RandomGenerator$JumpableGenerator copy();

    void jump();

    double jumpDistance();

    default Stream<RandomGenerator> jumps() {
        return Stream.generate(this::copyAndJump).sequential();
    }

    default Stream<RandomGenerator> jumps(long streamSize) {
        RandomSupport.checkStreamSize(streamSize);
        return jumps().limit(streamSize);
    }

    @Override
    default Stream<RandomGenerator> rngs() {
        return this.jumps();
    }

    @Override
    default Stream<RandomGenerator> rngs(long streamSize) {
        return this.jumps(streamSize);
    }

    default RandomGenerator copyAndJump() {
        RandomGenerator$JumpableGenerator result = copy();
        jump();
        return result;
    }
}
