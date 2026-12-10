package android.health.connect.internal.datatypes.utils;

import android.health.connect.datatypes.RecordTypeIdentifier;
import android.health.connect.internal.datatypes.*;

/**
 * (not API) The internal records by type, without reflection: AOSP reads each record class's {@code @Identifier}
 * annotation and makes records with {@code getConstructor().newInstance()}; the pairs are RecordMapper's.
 */
public final class RecordInternalFactory {
  private RecordInternalFactory() {}

  /** a new internal record of the type */
  public static RecordInternal<?> create(int type) {
    switch (type) {
      case RecordTypeIdentifier.RECORD_TYPE_STEPS: return new StepsRecordInternal();
      case RecordTypeIdentifier.RECORD_TYPE_HEART_RATE: return new HeartRateRecordInternal();
      case RecordTypeIdentifier.RECORD_TYPE_FLOORS_CLIMBED: return new FloorsClimbedRecordInternal();
      case RecordTypeIdentifier.RECORD_TYPE_HYDRATION: return new HydrationRecordInternal();
      case RecordTypeIdentifier.RECORD_TYPE_ACTIVE_CALORIES_BURNED: return new ActiveCaloriesBurnedRecordInternal();
      case RecordTypeIdentifier.RECORD_TYPE_ELEVATION_GAINED: return new ElevationGainedRecordInternal();
      case RecordTypeIdentifier.RECORD_TYPE_WHEELCHAIR_PUSHES: return new WheelchairPushesRecordInternal();
      case RecordTypeIdentifier.RECORD_TYPE_TOTAL_CALORIES_BURNED: return new TotalCaloriesBurnedRecordInternal();
      case RecordTypeIdentifier.RECORD_TYPE_DISTANCE: return new DistanceRecordInternal();
      case RecordTypeIdentifier.RECORD_TYPE_BASAL_METABOLIC_RATE: return new BasalMetabolicRateRecordInternal();
      case RecordTypeIdentifier.RECORD_TYPE_CYCLING_PEDALING_CADENCE: return new CyclingPedalingCadenceRecordInternal();
      case RecordTypeIdentifier.RECORD_TYPE_POWER: return new PowerRecordInternal();
      case RecordTypeIdentifier.RECORD_TYPE_NUTRITION: return new NutritionRecordInternal();
      case RecordTypeIdentifier.RECORD_TYPE_SPEED: return new SpeedRecordInternal();
      case RecordTypeIdentifier.RECORD_TYPE_STEPS_CADENCE: return new StepsCadenceRecordInternal();
      case RecordTypeIdentifier.RECORD_TYPE_BODY_WATER_MASS: return new BodyWaterMassRecordInternal();
      case RecordTypeIdentifier.RECORD_TYPE_HEART_RATE_VARIABILITY_RMSSD: return new HeartRateVariabilityRmssdRecordInternal();
      case RecordTypeIdentifier.RECORD_TYPE_MENSTRUATION_PERIOD: return new MenstruationPeriodRecordInternal();
      case RecordTypeIdentifier.RECORD_TYPE_INTERMENSTRUAL_BLEEDING: return new IntermenstrualBleedingRecordInternal();
      case RecordTypeIdentifier.RECORD_TYPE_VO2_MAX: return new Vo2MaxRecordInternal();
      case RecordTypeIdentifier.RECORD_TYPE_SEXUAL_ACTIVITY: return new SexualActivityRecordInternal();
      case RecordTypeIdentifier.RECORD_TYPE_RESTING_HEART_RATE: return new RestingHeartRateRecordInternal();
      case RecordTypeIdentifier.RECORD_TYPE_WEIGHT: return new WeightRecordInternal();
      case RecordTypeIdentifier.RECORD_TYPE_OXYGEN_SATURATION: return new OxygenSaturationRecordInternal();
      case RecordTypeIdentifier.RECORD_TYPE_RESPIRATORY_RATE: return new RespiratoryRateRecordInternal();
      case RecordTypeIdentifier.RECORD_TYPE_BODY_TEMPERATURE: return new BodyTemperatureRecordInternal();
      case RecordTypeIdentifier.RECORD_TYPE_BONE_MASS: return new BoneMassRecordInternal();
      case RecordTypeIdentifier.RECORD_TYPE_BLOOD_PRESSURE: return new BloodPressureRecordInternal();
      case RecordTypeIdentifier.RECORD_TYPE_BODY_FAT: return new BodyFatRecordInternal();
      case RecordTypeIdentifier.RECORD_TYPE_BLOOD_GLUCOSE: return new BloodGlucoseRecordInternal();
      case RecordTypeIdentifier.RECORD_TYPE_BASAL_BODY_TEMPERATURE: return new BasalBodyTemperatureRecordInternal();
      case RecordTypeIdentifier.RECORD_TYPE_OVULATION_TEST: return new OvulationTestRecordInternal();
      case RecordTypeIdentifier.RECORD_TYPE_MENSTRUATION_FLOW: return new MenstruationFlowRecordInternal();
      case RecordTypeIdentifier.RECORD_TYPE_CERVICAL_MUCUS: return new CervicalMucusRecordInternal();
      case RecordTypeIdentifier.RECORD_TYPE_HEIGHT: return new HeightRecordInternal();
      case RecordTypeIdentifier.RECORD_TYPE_LEAN_BODY_MASS: return new LeanBodyMassRecordInternal();
      case RecordTypeIdentifier.RECORD_TYPE_EXERCISE_SESSION: return new ExerciseSessionRecordInternal();
      case RecordTypeIdentifier.RECORD_TYPE_PLANNED_EXERCISE_SESSION: return new PlannedExerciseSessionRecordInternal();
      case RecordTypeIdentifier.RECORD_TYPE_SLEEP_SESSION: return new SleepSessionRecordInternal();
      case RecordTypeIdentifier.RECORD_TYPE_SKIN_TEMPERATURE: return new SkinTemperatureRecordInternal();
      default: throw new IllegalArgumentException("Unknown record type " + type);
    }
  }

  /** the record type of an internal record class (RecordTypeIdentifier.RECORD_TYPE_UNKNOWN: none) */
  public static int typeOf(Class<?> c) {
    if (c == StepsRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_STEPS;
    if (c == HeartRateRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_HEART_RATE;
    if (c == FloorsClimbedRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_FLOORS_CLIMBED;
    if (c == HydrationRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_HYDRATION;
    if (c == ActiveCaloriesBurnedRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_ACTIVE_CALORIES_BURNED;
    if (c == ElevationGainedRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_ELEVATION_GAINED;
    if (c == WheelchairPushesRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_WHEELCHAIR_PUSHES;
    if (c == TotalCaloriesBurnedRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_TOTAL_CALORIES_BURNED;
    if (c == DistanceRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_DISTANCE;
    if (c == BasalMetabolicRateRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_BASAL_METABOLIC_RATE;
    if (c == CyclingPedalingCadenceRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_CYCLING_PEDALING_CADENCE;
    if (c == PowerRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_POWER;
    if (c == NutritionRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_NUTRITION;
    if (c == SpeedRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_SPEED;
    if (c == StepsCadenceRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_STEPS_CADENCE;
    if (c == BodyWaterMassRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_BODY_WATER_MASS;
    if (c == HeartRateVariabilityRmssdRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_HEART_RATE_VARIABILITY_RMSSD;
    if (c == MenstruationPeriodRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_MENSTRUATION_PERIOD;
    if (c == IntermenstrualBleedingRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_INTERMENSTRUAL_BLEEDING;
    if (c == Vo2MaxRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_VO2_MAX;
    if (c == SexualActivityRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_SEXUAL_ACTIVITY;
    if (c == RestingHeartRateRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_RESTING_HEART_RATE;
    if (c == WeightRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_WEIGHT;
    if (c == OxygenSaturationRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_OXYGEN_SATURATION;
    if (c == RespiratoryRateRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_RESPIRATORY_RATE;
    if (c == BodyTemperatureRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_BODY_TEMPERATURE;
    if (c == BoneMassRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_BONE_MASS;
    if (c == BloodPressureRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_BLOOD_PRESSURE;
    if (c == BodyFatRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_BODY_FAT;
    if (c == BloodGlucoseRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_BLOOD_GLUCOSE;
    if (c == BasalBodyTemperatureRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_BASAL_BODY_TEMPERATURE;
    if (c == OvulationTestRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_OVULATION_TEST;
    if (c == MenstruationFlowRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_MENSTRUATION_FLOW;
    if (c == CervicalMucusRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_CERVICAL_MUCUS;
    if (c == HeightRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_HEIGHT;
    if (c == LeanBodyMassRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_LEAN_BODY_MASS;
    if (c == ExerciseSessionRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_EXERCISE_SESSION;
    if (c == PlannedExerciseSessionRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_PLANNED_EXERCISE_SESSION;
    if (c == SleepSessionRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_SLEEP_SESSION;
    if (c == SkinTemperatureRecordInternal.class) return RecordTypeIdentifier.RECORD_TYPE_SKIN_TEMPERATURE;
    return RecordTypeIdentifier.RECORD_TYPE_UNKNOWN;
  }
}
