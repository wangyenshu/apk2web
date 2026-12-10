package a2w.jdk.util.random;

import java.util.random.RandomGenerator;
import java.util.stream.Stream;

/** java.util.random.RandomGenerator.SplittableGenerator: a generator that splits off independent generators. */
public interface RandomGenerator$SplittableGenerator extends RandomGenerator$StreamableGenerator {
    static RandomGenerator$SplittableGenerator of(String name) {
        return RandomGeneratorFactory.<RandomGenerator$SplittableGenerator>of(name, RandomGenerator$SplittableGenerator.class).create();
    }

    RandomGenerator$SplittableGenerator split();

    RandomGenerator$SplittableGenerator split(RandomGenerator$SplittableGenerator source);

    default Stream<RandomGenerator$SplittableGenerator> splits() {
        return this.splits(this);
    }

    Stream<RandomGenerator$SplittableGenerator> splits(long streamSize);

    Stream<RandomGenerator$SplittableGenerator> splits(RandomGenerator$SplittableGenerator source);

    Stream<RandomGenerator$SplittableGenerator> splits(long streamSize, RandomGenerator$SplittableGenerator source);

    @Override
    default Stream<RandomGenerator> rngs() {
        return this.splits().map(x -> (RandomGenerator) x);
    }

    @Override
    default Stream<RandomGenerator> rngs(long streamSize) {
        return this.splits(streamSize).map(x -> (RandomGenerator) x);
    }
}
