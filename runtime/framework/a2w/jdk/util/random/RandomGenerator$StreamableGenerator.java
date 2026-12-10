package a2w.jdk.util.random;

import java.util.random.RandomGenerator;
import java.util.stream.Stream;

/** java.util.random.RandomGenerator.StreamableGenerator: a generator that makes streams of generators. */
public interface RandomGenerator$StreamableGenerator extends RandomGenerator {
    static RandomGenerator$StreamableGenerator of(String name) {
        return RandomGeneratorFactory.<RandomGenerator$StreamableGenerator>of(name, RandomGenerator$StreamableGenerator.class).create();
    }

    Stream<RandomGenerator> rngs();

    default Stream<RandomGenerator> rngs(long streamSize) {
        RandomSupport.checkStreamSize(streamSize);
        return rngs().limit(streamSize);
    }
}
