package a2w.jdk.time;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

/**
 * java.time.InstantSource. TeaVM's Clock (the ThreeTen backport's) is not one: system(), tick(), fixed() and offset()
 * are made over Clocks in UTC.
 */
public interface InstantSource {
  Instant instant();

  default long millis() { return instant().toEpochMilli(); }

  default Clock withZone(ZoneId zone) {
    java.util.Objects.requireNonNull(zone, "zone");
    final InstantSource self = this;
    return new Clock() {
      @Override public ZoneId getZone() { return zone; }
      @Override public Clock withZone(ZoneId z) { return self.withZone(z); }
      @Override public Instant instant() { return self.instant(); }
      @Override public long millis() { return self.millis(); }
    };
  }

  static InstantSource system() { return of(Clock.systemUTC()); }

  static InstantSource tick(InstantSource baseSource, Duration tickDuration) {
    java.util.Objects.requireNonNull(baseSource, "baseSource");
    return of(Clock.tick(baseSource.withZone(java.time.ZoneOffset.UTC), tickDuration));
  }

  static InstantSource fixed(Instant fixedInstant) { return of(Clock.fixed(fixedInstant, java.time.ZoneOffset.UTC)); }

  static InstantSource offset(InstantSource baseSource, Duration offsetDuration) {
    java.util.Objects.requireNonNull(baseSource, "baseSource");
    return of(Clock.offset(baseSource.withZone(java.time.ZoneOffset.UTC), offsetDuration));
  }

  /** a Clock as an InstantSource */
  private static InstantSource of(final Clock c) {
    return new InstantSource() {
      @Override public Instant instant() { return c.instant(); }
      @Override public long millis() { return c.millis(); }
      @Override public Clock withZone(ZoneId zone) { return c.withZone(zone); }
      @Override public String toString() { return c.toString(); }
    };
  }
}
