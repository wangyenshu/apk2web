package com.a2w.jnitest;

import android.app.Instrumentation;
import android.app.UiAutomation;
import android.health.connect.AggregateRecordsGroupedByDurationResponse;
import android.health.connect.AggregateRecordsRequest;
import android.health.connect.AggregateRecordsResponse;
import android.health.connect.HealthConnectException;
import android.health.connect.HealthConnectManager;
import android.health.connect.InsertRecordsResponse;
import android.health.connect.ReadRecordsRequestUsingFilters;
import android.health.connect.ReadRecordsRequestUsingIds;
import android.health.connect.ReadRecordsResponse;
import android.health.connect.RecordIdFilter;
import android.health.connect.TimeInstantRangeFilter;
import android.health.connect.changelog.ChangeLogTokenRequest;
import android.health.connect.changelog.ChangeLogTokenResponse;
import android.health.connect.changelog.ChangeLogsRequest;
import android.health.connect.changelog.ChangeLogsResponse;
import android.health.connect.datatypes.DataOrigin;
import android.health.connect.datatypes.Device;
import android.health.connect.datatypes.ExerciseSegment;
import android.health.connect.datatypes.ExerciseSegmentType;
import android.health.connect.datatypes.ExerciseSessionRecord;
import android.health.connect.datatypes.ExerciseSessionType;
import android.health.connect.datatypes.HeartRateRecord;
import android.health.connect.datatypes.Metadata;
import android.health.connect.datatypes.NutritionRecord;
import android.health.connect.datatypes.Record;
import android.health.connect.datatypes.StepsRecord;
import android.health.connect.datatypes.WeightRecord;
import android.health.connect.datatypes.units.Energy;
import android.health.connect.datatypes.units.Mass;
import android.os.OutcomeReceiver;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

/** Health Connect: inserting, reading (filters, ids, pages), updating, deleting, aggregating records, change logs and permissions. */
final class HealthConnectChecks {
  private HealthConnectChecks() {}
  static final Executor DIRECT = Runnable::run;

  /** a call's outcome: its result, or its error */
  static final class Outcome<T> implements OutcomeReceiver<T, HealthConnectException> {
    final CountDownLatch done = new CountDownLatch(1);
    T result; HealthConnectException error;
    @Override public void onResult(T r) { result = r; done.countDown(); }
    @Override public void onError(HealthConnectException e) { error = e; done.countDown(); }
    Outcome<T> await() throws InterruptedException {
      if (!done.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("no answer");
      return this;
    }
  }
  static final class Done implements OutcomeReceiver<Void, HealthConnectException> {
    final CountDownLatch done = new CountDownLatch(1);
    HealthConnectException error;
    @Override public void onResult(Void r) { done.countDown(); }
    @Override public void onError(HealthConnectException e) { error = e; done.countDown(); }
    Done await() throws InterruptedException {
      if (!done.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("no answer");
      return this;
    }
  }

  static void run(MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean pass;
      try {
        pass = checks(t, b);
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "health connect", e);
        b.append(' ').append(e);
        pass = false;
      }
      final boolean ok = pass;
      t.runOnUiThread(() -> t.check("Health Connect records, aggregations and change logs", ok, b.toString()));
    }).start();
  }

  static Metadata meta(String clientId, long version) {
    return new Metadata.Builder().setClientRecordId(clientId).setClientRecordVersion(version)
        .setDevice(new Device.Builder().setType(Device.DEVICE_TYPE_WATCH).setManufacturer("Test").build()).build();
  }
  static StepsRecord steps(String clientId, long version, Instant start, Instant end, long count) {
    return new StepsRecord.Builder(meta(clientId, version), start, end, count).setStartZoneOffset(ZoneOffset.UTC).setEndZoneOffset(ZoneOffset.UTC).build();
  }

  static boolean checks(MainActivity t, StringBuilder b) throws Exception {
    HealthConnectManager hc = t.getSystemService(HealthConnectManager.class);
    String pkg = t.getPackageName();
    Instant base = Instant.parse("2024-05-01T10:00:00Z");
    Instant h1 = base.plus(Duration.ofHours(1)), h15 = base.plus(Duration.ofMinutes(90));
    // a fresh start: delete this app's earlier data
    TimeInstantRangeFilter all = new TimeInstantRangeFilter.Builder().setStartTime(Instant.EPOCH).setEndTime(Instant.parse("2100-01-01T00:00:00Z")).build();
    Done cleared = new Done();
    hc.deleteRecords(StepsRecord.class, all, DIRECT, cleared);
    cleared.await();
    for (Class<? extends Record> c : Arrays.asList(HeartRateRecord.class, WeightRecord.class, ExerciseSessionRecord.class, NutritionRecord.class)) {
      Done d = new Done();
      hc.deleteRecords(c, all, DIRECT, d);
      d.await();
    }

    // insert: ids for each record, and a client record id gives the same id to a newer version
    ArrayList<Record> in = new ArrayList<>();
    in.add(steps("walk-1", 1, base, h1, 1000));
    in.add(steps("walk-2", 1, h1, h15, 500));
    in.add(new HeartRateRecord.Builder(meta("hr-1", 1), base, h1, Arrays.asList(
        new HeartRateRecord.HeartRateSample(60, base.plusSeconds(60)),
        new HeartRateRecord.HeartRateSample(80, base.plusSeconds(1800)),
        new HeartRateRecord.HeartRateSample(100, base.plusSeconds(3000)))).build());
    in.add(new WeightRecord.Builder(meta("w-1", 1), base.plusSeconds(600), Mass.fromGrams(70000)).build());
    in.add(new WeightRecord.Builder(meta("w-2", 1), base.plusSeconds(4000), Mass.fromGrams(72000)).build());
    in.add(new ExerciseSessionRecord.Builder(meta("run-1", 1), base, h1, ExerciseSessionType.EXERCISE_SESSION_TYPE_RUNNING)
        .setSegments(Arrays.asList(
            new ExerciseSegment.Builder(base, base.plusSeconds(3000), ExerciseSegmentType.EXERCISE_SEGMENT_TYPE_RUNNING).build(),
            new ExerciseSegment.Builder(base.plusSeconds(3000), h1, ExerciseSegmentType.EXERCISE_SEGMENT_TYPE_PAUSE).build()))
        .build());
    in.add(new NutritionRecord.Builder(meta("meal-1", 1), base, base.plusSeconds(1200)).setProtein(Mass.fromGrams(30))
        .setEnergy(Energy.fromCalories(600000)).build());
    // a change log token for steps, before the changes
    Outcome<ChangeLogTokenResponse> tok = new Outcome<>();
    hc.getChangeLogToken(new ChangeLogTokenRequest.Builder().addRecordType(StepsRecord.class).build(), DIRECT, tok);
    String token = tok.await().result.getToken();

    Outcome<InsertRecordsResponse> ins = new Outcome<>();
    hc.insertRecords(in, DIRECT, ins);
    List<Record> inserted = ins.await().result.getRecords();
    String walk1 = inserted.get(0).getMetadata().getId();
    boolean ids = inserted.size() == 7 && !walk1.isEmpty() && pkg.equals(inserted.get(0).getMetadata().getDataOrigin().getPackageName());
    // a newer version of walk-2 replaces it, an older one of walk-1 doesn't
    Outcome<InsertRecordsResponse> again = new Outcome<>();
    hc.insertRecords(Arrays.asList(steps("walk-2", 2, h1, h15, 600), steps("walk-1", 0, base, h1, 1)), DIRECT, again);
    List<Record> again2 = again.await().result.getRecords();
    boolean upsert = again2.get(0).getMetadata().getId().equals(inserted.get(1).getMetadata().getId()) && again2.get(1).getMetadata().getId().equals(walk1);
    b.append("insert:").append(ids).append(upsert);

    // read by time with pages of one
    TimeInstantRangeFilter day = new TimeInstantRangeFilter.Builder().setStartTime(base).setEndTime(base.plus(Duration.ofDays(1))).build();
    ArrayList<Long> counts = new ArrayList<>();
    long pageToken = -1;
    int pages = 0;
    do {
      ReadRecordsRequestUsingFilters.Builder<StepsRecord> rb = new ReadRecordsRequestUsingFilters.Builder<>(StepsRecord.class).setTimeRangeFilter(day).setPageSize(1);
      if (pageToken != -1) rb.setPageToken(pageToken); else rb.setAscending(false);
      Outcome<ReadRecordsResponse<StepsRecord>> rd = new Outcome<>();
      hc.readRecords(rb.build(), DIRECT, rd);
      for (StepsRecord s : rd.await().result.getRecords()) counts.add(s.getCount());
      pageToken = rd.result.getNextPageToken();
      pages++;
    } while (pageToken != -1 && pages < 5);
    boolean paged = counts.equals(Arrays.asList(600L, 1000L)) && pages == 2;
    // read by ids and client ids; a data origin filter of another app finds nothing
    Outcome<ReadRecordsResponse<WeightRecord>> byId = new Outcome<>();
    hc.readRecords(new ReadRecordsRequestUsingIds.Builder<>(WeightRecord.class).addId(inserted.get(3).getMetadata().getId()).addClientRecordId("w-2").build(), DIRECT, byId);
    List<WeightRecord> weights = byId.await().result.getRecords();
    boolean idsRead = weights.size() == 2 && weights.get(1).getWeight().getInGrams() == 72000;
    Outcome<ReadRecordsResponse<StepsRecord>> other = new Outcome<>();
    hc.readRecords(new ReadRecordsRequestUsingFilters.Builder<>(StepsRecord.class).setTimeRangeFilter(day)
        .addDataOrigins(new DataOrigin.Builder().setPackageName("com.example.other").build()).build(), DIRECT, other);
    boolean origin = other.await().result.getRecords().isEmpty();
    b.append(" read:").append(paged).append(idsRead).append(origin).append(counts);

    // aggregations: steps prorated, heart rate samples, weights, exercise less its pause, nutrition
    AggregateRecordsRequest<Long> stepsReq = new AggregateRecordsRequest.Builder<Long>(new TimeInstantRangeFilter.Builder()
        .setStartTime(base.plusSeconds(1800)).setEndTime(h15).build()).addAggregationType(StepsRecord.STEPS_COUNT_TOTAL).build();
    Outcome<AggregateRecordsResponse<Long>> agg = new Outcome<>();
    hc.aggregate(stepsReq, DIRECT, agg);
    AggregateRecordsResponse<Long> stepsRes = agg.await().result;
    Long stepsTotal = stepsRes.get(StepsRecord.STEPS_COUNT_TOTAL);
    boolean stepsOk = stepsTotal != null && stepsTotal == 1100 && stepsRes.getDataOrigins(StepsRecord.STEPS_COUNT_TOTAL).contains(new DataOrigin.Builder().setPackageName(pkg).build());
    @SuppressWarnings({"rawtypes", "unchecked"})
    AggregateRecordsRequest<Object> mixed = new AggregateRecordsRequest.Builder(day)
        .addAggregationType(HeartRateRecord.BPM_AVG).addAggregationType(HeartRateRecord.BPM_MAX).addAggregationType(HeartRateRecord.HEART_MEASUREMENTS_COUNT)
        .addAggregationType(WeightRecord.WEIGHT_AVG).addAggregationType(ExerciseSessionRecord.EXERCISE_DURATION_TOTAL)
        .addAggregationType(NutritionRecord.PROTEIN_TOTAL).addAggregationType(NutritionRecord.ENERGY_TOTAL)
        .addAggregationType(StepsRecord.STEPS_COUNT_TOTAL).build();
    Outcome<AggregateRecordsResponse<Object>> mx = new Outcome<>();
    hc.aggregate(mixed, DIRECT, mx);
    @SuppressWarnings("rawtypes") AggregateRecordsResponse m = mx.await().result;
    boolean mixedOk = Long.valueOf(80).equals(m.get(HeartRateRecord.BPM_AVG)) && Long.valueOf(100).equals(m.get(HeartRateRecord.BPM_MAX))
        && Long.valueOf(3).equals(m.get(HeartRateRecord.HEART_MEASUREMENTS_COUNT))
        && Math.abs(((Mass) m.get(WeightRecord.WEIGHT_AVG)).getInGrams() - 71000) < 1e-6
        && Long.valueOf(3000_000).equals(m.get(ExerciseSessionRecord.EXERCISE_DURATION_TOTAL))
        && Math.abs(((Mass) m.get(NutritionRecord.PROTEIN_TOTAL)).getInGrams() - 30) < 1e-6
        && Math.abs(((Energy) m.get(NutritionRecord.ENERGY_TOTAL)).getInCalories() - 600000) < 1e-3
        && Long.valueOf(1600).equals(m.get(StepsRecord.STEPS_COUNT_TOTAL));
    b.append(" aggregate:").append(stepsOk).append(stepsTotal).append(mixedOk);
    // grouped by 30 minutes: 500, 500 of the first hour, 600 in the last half hour
    Outcome<List<AggregateRecordsGroupedByDurationResponse<Long>>> grouped = new Outcome<>();
    hc.aggregateGroupByDuration(new AggregateRecordsRequest.Builder<Long>(new TimeInstantRangeFilter.Builder().setStartTime(base).setEndTime(h15).build())
        .addAggregationType(StepsRecord.STEPS_COUNT_TOTAL).build(), Duration.ofMinutes(30), DIRECT, grouped);
    ArrayList<Long> buckets = new ArrayList<>();
    for (AggregateRecordsGroupedByDurationResponse<Long> g : grouped.await().result) buckets.add(g.get(StepsRecord.STEPS_COUNT_TOTAL));
    boolean groupedOk = buckets.equals(Arrays.asList(500L, 500L, 600L))
        && grouped.result.get(1).getStartTime().equals(base.plusSeconds(1800)) && grouped.result.get(2).getEndTime().equals(h15);
    b.append(" grouped:").append(buckets);

    // update a record of its own; an unknown id is an invalid argument
    StepsRecord walk1Updated = new StepsRecord.Builder(new Metadata.Builder().setId(walk1).setClientRecordId("walk-1").setClientRecordVersion(3).build(),
        base, h1, 2000).build();
    Done upd = new Done();
    hc.updateRecords(Collections.singletonList(walk1Updated), DIRECT, upd);
    boolean updated = upd.await().error == null;
    Done bad = new Done();
    hc.updateRecords(Collections.singletonList(new StepsRecord.Builder(new Metadata.Builder().setId("11111111-2222-3333-4444-555555555555").build(),
        base, h1, 1).build()), DIRECT, bad);
    boolean badUpdate = bad.await().error != null && bad.error.getErrorCode() == HealthConnectException.ERROR_INVALID_ARGUMENT;
    // delete one by id
    Done del = new Done();
    hc.deleteRecords(Collections.singletonList(RecordIdFilter.fromClientRecordId(StepsRecord.class, "walk-2")), DIRECT, del);
    boolean deleted = del.await().error == null;
    Outcome<ReadRecordsResponse<StepsRecord>> left = new Outcome<>();
    hc.readRecords(new ReadRecordsRequestUsingFilters.Builder<>(StepsRecord.class).setTimeRangeFilter(day).build(), DIRECT, left);
    List<StepsRecord> remaining = left.await().result.getRecords();
    boolean updOk = updated && badUpdate && deleted && remaining.size() == 1 && remaining.get(0).getCount() == 2000;
    b.append(" update:").append(updated).append(badUpdate).append(deleted).append(remaining.size());

    // change logs since the token: walk-1 upserted (as updated), walk-2 deleted
    Outcome<ChangeLogsResponse> logs = new Outcome<>();
    hc.getChangeLogs(new ChangeLogsRequest.Builder(token).build(), DIRECT, logs);
    ChangeLogsResponse cl = logs.await().result;
    String walk2 = inserted.get(1).getMetadata().getId();
    boolean logsOk = cl.getUpsertedRecords().size() == 1 && ((StepsRecord) cl.getUpsertedRecords().get(0)).getCount() == 2000
        && cl.getDeletedLogs().size() == 1 && cl.getDeletedLogs().get(0).getDeletedRecordId().equals(walk2) && !cl.hasMorePages();
    Outcome<ChangeLogsResponse> none = new Outcome<>();
    hc.getChangeLogs(new ChangeLogsRequest.Builder(cl.getNextChangesToken()).build(), DIRECT, none);
    boolean drained = none.await().result.getUpsertedRecords().isEmpty() && none.result.getDeletedLogs().isEmpty();
    b.append(" changelogs:").append(logsOk).append(drained);

    // permissions: writing steps takes WRITE_STEPS; without READ_STEPS an app still reads its own records
    UiAutomation ua = new Instrumentation().getUiAutomation();
    ua.revokeRuntimePermission(pkg, "android.permission.health.WRITE_STEPS");
    ua.revokeRuntimePermission(pkg, "android.permission.health.READ_STEPS");
    Outcome<InsertRecordsResponse> denied = new Outcome<>();
    hc.insertRecords(Collections.singletonList(steps("walk-3", 1, h15, h15.plusSeconds(60), 10)), DIRECT, denied);
    boolean deniedOk = denied.await().error != null && denied.error.getErrorCode() == HealthConnectException.ERROR_SECURITY;
    Outcome<ReadRecordsResponse<StepsRecord>> own = new Outcome<>();
    hc.readRecords(new ReadRecordsRequestUsingFilters.Builder<>(StepsRecord.class).setTimeRangeFilter(day).build(), DIRECT, own);
    boolean ownOk = own.await().error == null && own.result.getRecords().size() == 1;
    Outcome<AggregateRecordsResponse<Long>> noAgg = new Outcome<>();
    hc.aggregate(stepsReq, DIRECT, noAgg);
    boolean aggDenied = noAgg.await().error != null && noAgg.error.getErrorCode() == HealthConnectException.ERROR_SECURITY;
    ua.grantRuntimePermission(pkg, "android.permission.health.WRITE_STEPS");
    ua.grantRuntimePermission(pkg, "android.permission.health.READ_STEPS");
    b.append(" permissions:").append(deniedOk).append(ownOk).append(aggDenied);

    return ids && upsert && paged && idsRead && origin && stepsOk && mixedOk && groupedOk && updOk && logsOk && drained && deniedOk && ownOk && aggDenied;
  }
}
