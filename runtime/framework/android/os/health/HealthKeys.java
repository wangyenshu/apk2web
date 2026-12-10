// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/android/os/health/HealthKeys.java (Apache License 2.0); annotations removed. The key classes' constants are listed here (the AOSP class reads their annotations by reflection).
/*
 * Copyright (C) 2016 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package android.os.health;


import java.util.Arrays;

/**
 * Constants and stuff for the android.os.health package.
 *
 * @hide
 */

public class HealthKeys {

    /**
     * No valid key will ever be 0.
     */
    public static final int UNKNOWN_KEY = 0;

    /*
     * Base key for each of the different classes. There is
     * nothing intrinsic to the operation of the value of the
     * keys. It's just segmented for better debugging. The
     * classes don't mix them anway.
     */
    public static final int BASE_UID = 10000;
    public static final int BASE_PID = 20000;
    public static final int BASE_PROCESS = 30000;
    public static final int BASE_PACKAGE = 40000;
    public static final int BASE_SERVICE = 50000;

    /*
     * The types of values supported by HealthStats.
     */
    public static final int TYPE_TIMER = 0;
    public static final int TYPE_MEASUREMENT = 1;
    public static final int TYPE_STATS = 2;
    public static final int TYPE_TIMERS = 3;
    public static final int TYPE_MEASUREMENTS = 4;

    public static final int TYPE_COUNT = 5;

    /**
     * Annotation to mark public static final int fields that are to be used
     * as field keys in HealthStats.
     */


    public @interface Constant {
        /**
         * One of the TYPE_* constants above.
         */
        int type();
    }

    /**
     * Class to gather the constants defined in a class full of constants and
     * build the key indices used by HealthStatsWriter and HealthStats.
     *
     * @hide
     */

    public static class Constants {
        private final String mDataType;
        private final int[][] mKeys = new int[TYPE_COUNT][];

        /**
         * Pass in a class to gather the public static final int fields that are
         * tagged with the @Constant annotation.
         */
        public Constants(Class clazz) {
            // Save the class name for debugging
            mDataType = clazz.getSimpleName();

            // (the fields' @Constant annotations, listed: the runtime has no field reflection)
            final int[][] declared = declared(clazz);
            final SortedIntArray[] keys = new SortedIntArray[mKeys.length];
            for (int i=0; i<keys.length; i++) {
                keys[i] = new SortedIntArray(declared[i].length);
                for (int v : declared[i]) keys[i].addValue(v);
            }
            for (int i=0; i<keys.length; i++) {
                mKeys[i] = keys[i].getArray();
            }
        }

        /**
         * Get a string representation of this class. Useful for debugging. It will be the
         * simple name of the class passed in the constructor.
         */
        public String getDataType() {
            return mDataType;
        }

        /**
         * Return how many keys there are for the given field type.
         *
         * @see TYPE_TIMER
         * @see TYPE_MEASUREMENT
         * @see TYPE_TIMERS
         * @see TYPE_MEASUREMENTS
         * @see TYPE_STATS
         */
        public int getSize(int type) {
            return mKeys[type].length;
        }

        /**
         * Return the index for the given type and key combination in the array of field
         * keys or values.
         *
         * @see TYPE_TIMER
         * @see TYPE_MEASUREMENT
         * @see TYPE_TIMERS
         * @see TYPE_MEASUREMENTS
         * @see TYPE_STATS
         */
        public int getIndex(int type, int key) {
            final int index = Arrays.binarySearch(mKeys[type], key);
            if (index >= 0) {
                return index;
            } else {
                throw new RuntimeException("Unknown Constant " + key + " (of type "
                        + type + " )");
            }
        }

        /**
         * Get the array of keys for the given field type.
         */
        public int[] getKeys(int type) {
            return mKeys[type];
        }
    }

    /**
     * An array of fixed size that will be sorted.
     */
    /** the constants each key class declares, by type (TYPE_TIMER .. TYPE_MEASUREMENTS) */
    static int[][] declared(Class clazz) {
        if (clazz == UidHealthStats.class) {
            return new int[][] {
                {UidHealthStats.TIMER_GPS_SENSOR, UidHealthStats.TIMER_WIFI_SCAN, UidHealthStats.TIMER_AUDIO, UidHealthStats.TIMER_VIDEO, UidHealthStats.TIMER_FLASHLIGHT, UidHealthStats.TIMER_CAMERA, UidHealthStats.TIMER_FOREGROUND_ACTIVITY, UidHealthStats.TIMER_BLUETOOTH_SCAN, UidHealthStats.TIMER_PROCESS_STATE_TOP_MS, UidHealthStats.TIMER_PROCESS_STATE_FOREGROUND_SERVICE_MS, UidHealthStats.TIMER_PROCESS_STATE_TOP_SLEEPING_MS, UidHealthStats.TIMER_PROCESS_STATE_FOREGROUND_MS, UidHealthStats.TIMER_PROCESS_STATE_BACKGROUND_MS, UidHealthStats.TIMER_PROCESS_STATE_CACHED_MS, UidHealthStats.TIMER_VIBRATOR, UidHealthStats.TIMER_MOBILE_RADIO_ACTIVE},
                {UidHealthStats.MEASUREMENT_REALTIME_BATTERY_MS, UidHealthStats.MEASUREMENT_UPTIME_BATTERY_MS, UidHealthStats.MEASUREMENT_REALTIME_SCREEN_OFF_BATTERY_MS, UidHealthStats.MEASUREMENT_UPTIME_SCREEN_OFF_BATTERY_MS, UidHealthStats.MEASUREMENT_WIFI_IDLE_MS, UidHealthStats.MEASUREMENT_WIFI_RX_MS, UidHealthStats.MEASUREMENT_WIFI_TX_MS, UidHealthStats.MEASUREMENT_WIFI_POWER_MAMS, UidHealthStats.MEASUREMENT_BLUETOOTH_IDLE_MS, UidHealthStats.MEASUREMENT_BLUETOOTH_RX_MS, UidHealthStats.MEASUREMENT_BLUETOOTH_TX_MS, UidHealthStats.MEASUREMENT_BLUETOOTH_POWER_MAMS, UidHealthStats.MEASUREMENT_MOBILE_IDLE_MS, UidHealthStats.MEASUREMENT_MOBILE_RX_MS, UidHealthStats.MEASUREMENT_MOBILE_TX_MS, UidHealthStats.MEASUREMENT_MOBILE_POWER_MAMS, UidHealthStats.MEASUREMENT_WIFI_RUNNING_MS, UidHealthStats.MEASUREMENT_WIFI_FULL_LOCK_MS, UidHealthStats.MEASUREMENT_WIFI_MULTICAST_MS, UidHealthStats.MEASUREMENT_OTHER_USER_ACTIVITY_COUNT, UidHealthStats.MEASUREMENT_BUTTON_USER_ACTIVITY_COUNT, UidHealthStats.MEASUREMENT_TOUCH_USER_ACTIVITY_COUNT, UidHealthStats.MEASUREMENT_MOBILE_RX_BYTES, UidHealthStats.MEASUREMENT_MOBILE_TX_BYTES, UidHealthStats.MEASUREMENT_WIFI_RX_BYTES, UidHealthStats.MEASUREMENT_WIFI_TX_BYTES, UidHealthStats.MEASUREMENT_BLUETOOTH_RX_BYTES, UidHealthStats.MEASUREMENT_BLUETOOTH_TX_BYTES, UidHealthStats.MEASUREMENT_MOBILE_RX_PACKETS, UidHealthStats.MEASUREMENT_MOBILE_TX_PACKETS, UidHealthStats.MEASUREMENT_WIFI_RX_PACKETS, UidHealthStats.MEASUREMENT_WIFI_TX_PACKETS, UidHealthStats.MEASUREMENT_BLUETOOTH_RX_PACKETS, UidHealthStats.MEASUREMENT_BLUETOOTH_TX_PACKETS, UidHealthStats.MEASUREMENT_USER_CPU_TIME_MS, UidHealthStats.MEASUREMENT_SYSTEM_CPU_TIME_MS, UidHealthStats.MEASUREMENT_CPU_POWER_MAMS},
                {UidHealthStats.STATS_PIDS, UidHealthStats.STATS_PROCESSES, UidHealthStats.STATS_PACKAGES},
                {UidHealthStats.TIMERS_WAKELOCKS_FULL, UidHealthStats.TIMERS_WAKELOCKS_PARTIAL, UidHealthStats.TIMERS_WAKELOCKS_WINDOW, UidHealthStats.TIMERS_WAKELOCKS_DRAW, UidHealthStats.TIMERS_SYNCS, UidHealthStats.TIMERS_JOBS, UidHealthStats.TIMERS_SENSORS},
                {},
            };
        }
        if (clazz == PidHealthStats.class) {
            return new int[][] {
                {},
                {PidHealthStats.MEASUREMENT_WAKE_NESTING_COUNT, PidHealthStats.MEASUREMENT_WAKE_SUM_MS, PidHealthStats.MEASUREMENT_WAKE_START_MS},
                {},
                {},
                {},
            };
        }
        if (clazz == ProcessHealthStats.class) {
            return new int[][] {
                {},
                {ProcessHealthStats.MEASUREMENT_USER_TIME_MS, ProcessHealthStats.MEASUREMENT_SYSTEM_TIME_MS, ProcessHealthStats.MEASUREMENT_STARTS_COUNT, ProcessHealthStats.MEASUREMENT_CRASHES_COUNT, ProcessHealthStats.MEASUREMENT_ANR_COUNT, ProcessHealthStats.MEASUREMENT_FOREGROUND_MS},
                {},
                {},
                {},
            };
        }
        if (clazz == PackageHealthStats.class) {
            return new int[][] {
                {},
                {},
                {PackageHealthStats.STATS_SERVICES},
                {},
                {PackageHealthStats.MEASUREMENTS_WAKEUP_ALARMS_COUNT},
            };
        }
        if (clazz == ServiceHealthStats.class) {
            return new int[][] {
                {},
                {ServiceHealthStats.MEASUREMENT_START_SERVICE_COUNT, ServiceHealthStats.MEASUREMENT_LAUNCH_COUNT},
                {},
                {},
                {},
            };
        }
        throw new RuntimeException("Unknown health keys class " + clazz.getName());
    }

    private static class SortedIntArray {
        int mCount;
        int[] mArray;

        /**
         * Construct with the maximum number of values.
         */
        SortedIntArray(int maxCount) {
            mArray = new int[maxCount];
        }

        /**
         * Add a value.
         */
        void addValue(int value) {
            mArray[mCount++] = value;
        }

        /**
         * Get the array of values that have been added, with the values in
         * numerically increasing order.
         */
        int[] getArray() {
            if (mCount == mArray.length) {
                Arrays.sort(mArray);
                return mArray;
            } else {
                final int[] result = new int[mCount];
                System.arraycopy(mArray, 0, result, 0, mCount);
                Arrays.sort(result);
                return result;
            }
        }
    }
}
