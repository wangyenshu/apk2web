package a2w;

import android.health.connect.datatypes.*;
import android.health.connect.datatypes.Record;
import android.health.connect.datatypes.units.Energy;
import android.health.connect.datatypes.units.Length;
import android.health.connect.datatypes.units.Mass;
import android.health.connect.datatypes.units.Power;
import android.health.connect.datatypes.units.Pressure;
import android.health.connect.datatypes.units.TemperatureDelta;
import android.health.connect.datatypes.units.Velocity;
import android.health.connect.datatypes.units.Volume;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.function.Function;

/**
 * (not API) Health Connect's aggregations over records (AOSP computes them in SQL): totals of interval records are
 * prorated by their overlap with the window, samples and instant records count when their time is in it, durations
 * of sleep exclude the awake stages and of exercise the pauses and rests, and basal calories integrate the basal
 * metabolic rate from each record to the next.
 */
final class HealthAggregator {
  private HealthAggregator() {}

  /** a value of a record for an aggregation: over [start, end) (an interval) or at start (an instant) */
  static final class Value {
    final double v; final long start, end; final boolean interval;
    Value(double v, long start, long end, boolean interval) { this.v = v; this.start = start; this.end = end; this.interval = interval; }
  }
  /** what an aggregation takes from a record, and how its result is made */
  static final class Spec {
    final Function<Record, List<Value>> values; final Function<Double, Object> result;
    Spec(Function<Record, List<Value>> values, Function<Double, Object> result) { this.values = values; this.result = result; }
  }
  private static final HashMap<AggregationType<?>, Spec> SPECS = new HashMap<>();

  private static long ms(Instant i) { return i.toEpochMilli(); }
  private static List<Value> one(double v, long s, long e, boolean interval) {
    ArrayList<Value> l = new ArrayList<>(1);
    l.add(new Value(v, s, e, interval));
    return l;
  }
  private static List<Value> interval(IntervalRecord r, Double v) {
    return v == null ? new ArrayList<>() : one(v, ms(r.getStartTime()), ms(r.getEndTime()), true);
  }
  private static List<Value> instant(InstantRecord r, double v) { return one(v, ms(r.getTime()), ms(r.getTime()), false); }
  private static <R extends Record> void put(AggregationType<?> t, Class<R> c, Function<R, List<Value>> f, Function<Double, Object> result) {
    SPECS.put(t, new Spec(r -> c.isInstance(r) ? f.apply(c.cast(r)) : new ArrayList<>(), result));
  }
  private static Object asLong(Double d) { return (long) Math.floor(d + 1e-9); }
  private static Object asDouble(Double d) { return d; }

  private interface MassOf { Mass get(NutritionRecord r); }
  private static void nutrient(AggregationType<?> t, MassOf f) {
    put(t, NutritionRecord.class, r -> { Mass m = f.get(r); return interval(r, m == null ? null : m.getInGrams()); }, Mass::fromGrams);
  }

  static {
    put(StepsRecord.STEPS_COUNT_TOTAL, StepsRecord.class, r -> interval(r, (double) r.getCount()), HealthAggregator::asLong);
    put(DistanceRecord.DISTANCE_TOTAL, DistanceRecord.class, r -> interval(r, r.getDistance().getInMeters()), Length::fromMeters);
    put(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL, ActiveCaloriesBurnedRecord.class, r -> interval(r, r.getEnergy().getInCalories()), Energy::fromCalories);
    put(TotalCaloriesBurnedRecord.ENERGY_TOTAL, TotalCaloriesBurnedRecord.class, r -> interval(r, r.getEnergy().getInCalories()), Energy::fromCalories);
    put(ElevationGainedRecord.ELEVATION_GAINED_TOTAL, ElevationGainedRecord.class, r -> interval(r, r.getElevation().getInMeters()), Length::fromMeters);
    put(FloorsClimbedRecord.FLOORS_CLIMBED_TOTAL, FloorsClimbedRecord.class, r -> interval(r, r.getFloors()), HealthAggregator::asDouble);
    put(HydrationRecord.VOLUME_TOTAL, HydrationRecord.class, r -> interval(r, r.getVolume().getInLiters()), Volume::fromLiters);
    put(WheelchairPushesRecord.WHEEL_CHAIR_PUSHES_COUNT_TOTAL, WheelchairPushesRecord.class, r -> interval(r, (double) r.getCount()), HealthAggregator::asLong);
    Function<HeartRateRecord, List<Value>> hr = r -> {
      ArrayList<Value> l = new ArrayList<>();
      for (HeartRateRecord.HeartRateSample s : r.getSamples()) l.add(new Value(s.getBeatsPerMinute(), ms(s.getTime()), ms(s.getTime()), false));
      return l;
    };
    put(HeartRateRecord.BPM_MAX, HeartRateRecord.class, hr, HealthAggregator::asLong);
    put(HeartRateRecord.BPM_MIN, HeartRateRecord.class, hr, HealthAggregator::asLong);
    put(HeartRateRecord.BPM_AVG, HeartRateRecord.class, hr, HealthAggregator::asLong);
    put(HeartRateRecord.HEART_MEASUREMENTS_COUNT, HeartRateRecord.class, hr, HealthAggregator::asLong);
    put(RestingHeartRateRecord.BPM_MAX, RestingHeartRateRecord.class, r -> instant(r, r.getBeatsPerMinute()), HealthAggregator::asLong);
    put(RestingHeartRateRecord.BPM_MIN, RestingHeartRateRecord.class, r -> instant(r, r.getBeatsPerMinute()), HealthAggregator::asLong);
    put(RestingHeartRateRecord.BPM_AVG, RestingHeartRateRecord.class, r -> instant(r, r.getBeatsPerMinute()), HealthAggregator::asLong);
    for (AggregationType<?> t : new AggregationType<?>[] {HeightRecord.HEIGHT_AVG, HeightRecord.HEIGHT_MIN, HeightRecord.HEIGHT_MAX}) {
      put(t, HeightRecord.class, r -> instant(r, r.getHeight().getInMeters()), Length::fromMeters);
    }
    for (AggregationType<?> t : new AggregationType<?>[] {WeightRecord.WEIGHT_AVG, WeightRecord.WEIGHT_MIN, WeightRecord.WEIGHT_MAX}) {
      put(t, WeightRecord.class, r -> instant(r, r.getWeight().getInGrams()), Mass::fromGrams);
    }
    for (AggregationType<?> t : new AggregationType<?>[] {BloodPressureRecord.SYSTOLIC_AVG, BloodPressureRecord.SYSTOLIC_MIN, BloodPressureRecord.SYSTOLIC_MAX}) {
      put(t, BloodPressureRecord.class, r -> instant(r, r.getSystolic().getInMillimetersOfMercury()), Pressure::fromMillimetersOfMercury);
    }
    for (AggregationType<?> t : new AggregationType<?>[] {BloodPressureRecord.DIASTOLIC_AVG, BloodPressureRecord.DIASTOLIC_MIN, BloodPressureRecord.DIASTOLIC_MAX}) {
      put(t, BloodPressureRecord.class, r -> instant(r, r.getDiastolic().getInMillimetersOfMercury()), Pressure::fromMillimetersOfMercury);
    }
    Function<PowerRecord, List<Value>> power = r -> {
      ArrayList<Value> l = new ArrayList<>();
      for (PowerRecord.PowerRecordSample s : r.getSamples()) l.add(new Value(s.getPower().getInWatts(), ms(s.getTime()), ms(s.getTime()), false));
      return l;
    };
    for (AggregationType<?> t : new AggregationType<?>[] {PowerRecord.POWER_AVG, PowerRecord.POWER_MIN, PowerRecord.POWER_MAX}) put(t, PowerRecord.class, power, Power::fromWatts);
    Function<SpeedRecord, List<Value>> speed = r -> {
      ArrayList<Value> l = new ArrayList<>();
      for (SpeedRecord.SpeedRecordSample s : r.getSamples()) l.add(new Value(s.getSpeed().getInMetersPerSecond(), ms(s.getTime()), ms(s.getTime()), false));
      return l;
    };
    for (AggregationType<?> t : new AggregationType<?>[] {SpeedRecord.SPEED_AVG, SpeedRecord.SPEED_MIN, SpeedRecord.SPEED_MAX}) put(t, SpeedRecord.class, speed, Velocity::fromMetersPerSecond);
    Function<StepsCadenceRecord, List<Value>> cadence = r -> {
      ArrayList<Value> l = new ArrayList<>();
      for (StepsCadenceRecord.StepsCadenceRecordSample s : r.getSamples()) l.add(new Value(s.getRate(), ms(s.getTime()), ms(s.getTime()), false));
      return l;
    };
    for (AggregationType<?> t : new AggregationType<?>[] {StepsCadenceRecord.STEPS_CADENCE_RATE_AVG, StepsCadenceRecord.STEPS_CADENCE_RATE_MIN, StepsCadenceRecord.STEPS_CADENCE_RATE_MAX}) {
      put(t, StepsCadenceRecord.class, cadence, HealthAggregator::asDouble);
    }
    Function<CyclingPedalingCadenceRecord, List<Value>> rpm = r -> {
      ArrayList<Value> l = new ArrayList<>();
      for (CyclingPedalingCadenceRecord.CyclingPedalingCadenceRecordSample s : r.getSamples()) l.add(new Value(s.getRevolutionsPerMinute(), ms(s.getTime()), ms(s.getTime()), false));
      return l;
    };
    for (AggregationType<?> t : new AggregationType<?>[] {CyclingPedalingCadenceRecord.RPM_AVG, CyclingPedalingCadenceRecord.RPM_MIN, CyclingPedalingCadenceRecord.RPM_MAX}) {
      put(t, CyclingPedalingCadenceRecord.class, rpm, HealthAggregator::asDouble);
    }
    Function<SkinTemperatureRecord, List<Value>> skin = r -> {
      ArrayList<Value> l = new ArrayList<>();
      for (SkinTemperatureRecord.Delta d : r.getDeltas()) l.add(new Value(d.getDelta().getInCelsius(), ms(d.getTime()), ms(d.getTime()), false));
      return l;
    };
    for (AggregationType<?> t : new AggregationType<?>[] {SkinTemperatureRecord.SKIN_TEMPERATURE_DELTA_AVG, SkinTemperatureRecord.SKIN_TEMPERATURE_DELTA_MIN, SkinTemperatureRecord.SKIN_TEMPERATURE_DELTA_MAX}) {
      put(t, SkinTemperatureRecord.class, skin, TemperatureDelta::fromCelsius);
    }
    // durations: the session less its awake stages (sleep) or its pauses and rests (exercise), each part prorated
    put(SleepSessionRecord.SLEEP_DURATION_TOTAL, SleepSessionRecord.class, r -> {
      ArrayList<Value> l = new ArrayList<>();
      long s = ms(r.getStartTime()), e = ms(r.getEndTime());
      l.add(new Value(e - s, s, e, true));
      for (SleepSessionRecord.Stage st : r.getStages()) {
        int t = st.getType();
        if (t == SleepSessionRecord.StageType.STAGE_TYPE_AWAKE || t == SleepSessionRecord.StageType.STAGE_TYPE_AWAKE_IN_BED
            || t == SleepSessionRecord.StageType.STAGE_TYPE_AWAKE_OUT_OF_BED) {
          long a = ms(st.getStartTime()), b = ms(st.getEndTime());
          l.add(new Value(-(b - a), a, b, true));
        }
      }
      return l;
    }, HealthAggregator::asLong);
    put(ExerciseSessionRecord.EXERCISE_DURATION_TOTAL, ExerciseSessionRecord.class, r -> {
      ArrayList<Value> l = new ArrayList<>();
      long s = ms(r.getStartTime()), e = ms(r.getEndTime());
      l.add(new Value(e - s, s, e, true));
      for (ExerciseSegment seg : r.getSegments()) {
        int t = seg.getSegmentType();
        if (t == ExerciseSegmentType.EXERCISE_SEGMENT_TYPE_PAUSE || t == ExerciseSegmentType.EXERCISE_SEGMENT_TYPE_REST) {
          long a = ms(seg.getStartTime()), b = ms(seg.getEndTime());
          l.add(new Value(-(b - a), a, b, true));
        }
      }
      return l;
    }, HealthAggregator::asLong);
    put(MindfulnessSessionRecord.MINDFULNESS_DURATION_TOTAL, MindfulnessSessionRecord.class,
        r -> one(ms(r.getEndTime()) - ms(r.getStartTime()), ms(r.getStartTime()), ms(r.getEndTime()), true), HealthAggregator::asLong);
    // nutrition
    nutrient(NutritionRecord.BIOTIN_TOTAL, NutritionRecord::getBiotin);
    nutrient(NutritionRecord.CAFFEINE_TOTAL, NutritionRecord::getCaffeine);
    nutrient(NutritionRecord.CALCIUM_TOTAL, NutritionRecord::getCalcium);
    nutrient(NutritionRecord.CHLORIDE_TOTAL, NutritionRecord::getChloride);
    nutrient(NutritionRecord.CHOLESTEROL_TOTAL, NutritionRecord::getCholesterol);
    nutrient(NutritionRecord.CHROMIUM_TOTAL, NutritionRecord::getChromium);
    nutrient(NutritionRecord.COPPER_TOTAL, NutritionRecord::getCopper);
    nutrient(NutritionRecord.DIETARY_FIBER_TOTAL, NutritionRecord::getDietaryFiber);
    nutrient(NutritionRecord.FOLATE_TOTAL, NutritionRecord::getFolate);
    nutrient(NutritionRecord.FOLIC_ACID_TOTAL, NutritionRecord::getFolicAcid);
    nutrient(NutritionRecord.IODINE_TOTAL, NutritionRecord::getIodine);
    nutrient(NutritionRecord.IRON_TOTAL, NutritionRecord::getIron);
    nutrient(NutritionRecord.MAGNESIUM_TOTAL, NutritionRecord::getMagnesium);
    nutrient(NutritionRecord.MANGANESE_TOTAL, NutritionRecord::getManganese);
    nutrient(NutritionRecord.MOLYBDENUM_TOTAL, NutritionRecord::getMolybdenum);
    nutrient(NutritionRecord.MONOUNSATURATED_FAT_TOTAL, NutritionRecord::getMonounsaturatedFat);
    nutrient(NutritionRecord.NIACIN_TOTAL, NutritionRecord::getNiacin);
    nutrient(NutritionRecord.PANTOTHENIC_ACID_TOTAL, NutritionRecord::getPantothenicAcid);
    nutrient(NutritionRecord.PHOSPHORUS_TOTAL, NutritionRecord::getPhosphorus);
    nutrient(NutritionRecord.POLYUNSATURATED_FAT_TOTAL, NutritionRecord::getPolyunsaturatedFat);
    nutrient(NutritionRecord.POTASSIUM_TOTAL, NutritionRecord::getPotassium);
    nutrient(NutritionRecord.PROTEIN_TOTAL, NutritionRecord::getProtein);
    nutrient(NutritionRecord.RIBOFLAVIN_TOTAL, NutritionRecord::getRiboflavin);
    nutrient(NutritionRecord.SATURATED_FAT_TOTAL, NutritionRecord::getSaturatedFat);
    nutrient(NutritionRecord.SELENIUM_TOTAL, NutritionRecord::getSelenium);
    nutrient(NutritionRecord.SODIUM_TOTAL, NutritionRecord::getSodium);
    nutrient(NutritionRecord.SUGAR_TOTAL, NutritionRecord::getSugar);
    nutrient(NutritionRecord.THIAMIN_TOTAL, NutritionRecord::getThiamin);
    nutrient(NutritionRecord.TOTAL_CARBOHYDRATE_TOTAL, NutritionRecord::getTotalCarbohydrate);
    nutrient(NutritionRecord.TOTAL_FAT_TOTAL, NutritionRecord::getTotalFat);
    nutrient(NutritionRecord.TRANS_FAT_TOTAL, NutritionRecord::getTransFat);
    nutrient(NutritionRecord.UNSATURATED_FAT_TOTAL, NutritionRecord::getUnsaturatedFat);
    nutrient(NutritionRecord.VITAMIN_A_TOTAL, NutritionRecord::getVitaminA);
    nutrient(NutritionRecord.VITAMIN_B12_TOTAL, NutritionRecord::getVitaminB12);
    nutrient(NutritionRecord.VITAMIN_B6_TOTAL, NutritionRecord::getVitaminB6);
    nutrient(NutritionRecord.VITAMIN_C_TOTAL, NutritionRecord::getVitaminC);
    nutrient(NutritionRecord.VITAMIN_D_TOTAL, NutritionRecord::getVitaminD);
    nutrient(NutritionRecord.VITAMIN_E_TOTAL, NutritionRecord::getVitaminE);
    nutrient(NutritionRecord.VITAMIN_K_TOTAL, NutritionRecord::getVitaminK);
    nutrient(NutritionRecord.ZINC_TOTAL, NutritionRecord::getZinc);
    put(NutritionRecord.ENERGY_TOTAL, NutritionRecord.class, r -> interval(r, r.getEnergy() == null ? null : r.getEnergy().getInCalories()), Energy::fromCalories);
    put(NutritionRecord.ENERGY_FROM_FAT_TOTAL, NutritionRecord.class,
        r -> interval(r, r.getEnergyFromFat() == null ? null : r.getEnergyFromFat().getInCalories()), Energy::fromCalories);
  }

  /** an aggregation's result over [start, end) of the records (null: no data), and the packages that contributed */
  static Object aggregate(AggregationType<?> type, List<Record> records, long start, long end, java.util.Set<String> origins) {
    if (type == BasalMetabolicRateRecord.BASAL_CALORIES_TOTAL) return basalCalories(records, start, end, origins);
    Spec spec = SPECS.get(type);
    if (spec == null) return null;
    int op = type.getAggregateOperationType();
    double sum = 0, min = Double.POSITIVE_INFINITY, max = Double.NEGATIVE_INFINITY;
    long n = 0;
    boolean any = false;
    for (Record r : records) {
      boolean used = false;
      for (Value v : spec.values.apply(r)) {
        double x;
        if (v.interval) {
          long s = Math.max(v.start, start), e = Math.min(v.end, end);
          if (v.end > v.start) {
            if (e <= s) continue;
            x = v.v * (e - s) / (double) (v.end - v.start);
          } else {
            if (v.start < start || v.start >= end) continue;
            x = v.v;
          }
        } else {
          if (v.start < start || v.start >= end) continue;
          x = v.v;
        }
        any = true;
        used = true;
        sum += x;
        n++;
        min = Math.min(min, x);
        max = Math.max(max, x);
      }
      if (used) origins.add(r.getMetadata().getDataOrigin().getPackageName());
    }
    if (!any) return null;
    switch (op) {
      case AggregationType.MAX: return spec.result.apply(max);
      case AggregationType.MIN: return spec.result.apply(min);
      case AggregationType.AVG: return spec.result.apply(sum / n);
      case AggregationType.COUNT: return spec.result.apply((double) n);
      default: return spec.result.apply(Math.max(0, sum));
    }
  }

  /** the basal metabolic rate held from each record until the next, integrated over the window */
  private static Object basalCalories(List<Record> records, long start, long end, java.util.Set<String> origins) {
    ArrayList<BasalMetabolicRateRecord> bmr = new ArrayList<>();
    for (Record r : records) if (r instanceof BasalMetabolicRateRecord) bmr.add((BasalMetabolicRateRecord) r);
    if (bmr.isEmpty()) return null;
    bmr.sort((a, b) -> a.getTime().compareTo(b.getTime()));
    double joules = 0;
    boolean any = false;
    for (int i = 0; i < bmr.size(); i++) {
      long from = Math.max(start, ms(bmr.get(i).getTime()));
      long to = Math.min(end, i + 1 < bmr.size() ? ms(bmr.get(i + 1).getTime()) : end);
      if (to <= from) continue;
      joules += bmr.get(i).getBasalMetabolicRate().getInWatts() * (to - from) / 1000.0;
      origins.add(bmr.get(i).getMetadata().getDataOrigin().getPackageName());
      any = true;
    }
    return any ? Energy.fromCalories(joules / 4.184) : null;
  }
}
