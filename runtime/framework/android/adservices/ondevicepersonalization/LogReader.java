// android.adservices.ondevicepersonalization.LogReader: the requests and events the platform's personalization
// service logged for an IsolatedService; the page has no such service, so none were logged.
package android.adservices.ondevicepersonalization;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class LogReader {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public LogReader(a2w.Hidden hidden) { }
  public List<RequestLogRecord> getRequests(Instant startTime, Instant endTime) {
    check(startTime, endTime);
    return new ArrayList<>();
  }
  public List<EventLogRecord> getJoinedEvents(Instant startTime, Instant endTime) {
    check(startTime, endTime);
    return new ArrayList<>();
  }
  private static void check(Instant startTime, Instant endTime) {
    Objects.requireNonNull(startTime);
    Objects.requireNonNull(endTime);
    if (!endTime.isAfter(startTime)) throw new IllegalArgumentException("endTime must be later than startTime");
  }
}
