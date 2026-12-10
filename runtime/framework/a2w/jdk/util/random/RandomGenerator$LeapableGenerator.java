package a2w.jdk.util.random;

import java.util.stream.Stream;

/** java.util.random.RandomGenerator.LeapableGenerator: a jumpable generator that also leaps, farther than it jumps. */
public interface RandomGenerator$LeapableGenerator extends RandomGenerator$JumpableGenerator {
    static RandomGenerator$LeapableGenerator of(String name) {
        return RandomGeneratorFactory.<RandomGenerator$LeapableGenerator>of(name, RandomGenerator$LeapableGenerator.class).create();
    }

    @Override
    RandomGenerator$LeapableGenerator copy();

    void leap();

    double leapDistance();

    default Stream<RandomGenerator$JumpableGenerator> leaps() {
        return Stream.generate(this::copyAndLeap).sequential();
    }

    default Stream<RandomGenerator$JumpableGenerator> leaps(long streamSize) {
        RandomSupport.checkStreamSize(streamSize);
        return leaps().limit(streamSize);
    }

    default RandomGenerator$JumpableGenerator copyAndLeap() {
        RandomGenerator$JumpableGenerator result = copy();
        leap();
        return result;
    }
}
