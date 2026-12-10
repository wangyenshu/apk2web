// Ported from AOSP platform/frameworks/libs/modules-utils@810bd8c57bb3 java/com/android/modules/utils/build/SdkLevel.java (Apache License 2.0); annotations removed.
/*
 * Copyright (C) 2020 The Android Open Source Project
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

package com.android.modules.utils.build;

import static android.os.Build.VERSION.CODENAME;
import static android.os.Build.VERSION.SDK_INT;
import static android.os.Build.VERSION_CODES.CUR_DEVELOPMENT;


/**
 * Utility class to check SDK level on a device.
 *
 * @hide
 */
public final class SdkLevel {

    private SdkLevel() {
    }

    /** Checks if the device is running on a release version of Android R or newer. */

    public static boolean isAtLeastR() {
        return SDK_INT >= 30;
    }

    /** Checks if the device is running on a release version of Android S or newer. */

    public static boolean isAtLeastS() {
        return SDK_INT >= 31;
    }

    /** Checks if the device is running on a release version of Android S_V2 or newer */

    public static boolean isAtLeastSv2() {
        return SDK_INT >= 32;
    }

    /** Checks if the device is running on a release version of Android Tiramisu or newer */

    public static boolean isAtLeastT() {
        return SDK_INT >= 33;
    }

    /** Checks if the device is running on a release version of Android UpsideDownCake or newer */

    public static boolean isAtLeastU() {
        return SDK_INT >= 34 ||
                (SDK_INT == 33 && isAtLeastPreReleaseCodename("UpsideDownCake"));
    }

    /** Checks if the device is running on a release version of Android VanillaIceCream or newer */

    public static boolean isAtLeastV() {
        return SDK_INT >= 35 ||
                (SDK_INT == 34 && isAtLeastPreReleaseCodename("VanillaIceCream"));
    }

    private static boolean isAtLeastPreReleaseCodename(String codename) {
        // Special case "REL", which means the build is not a pre-release build.
        if ("REL".equals(CODENAME)) {
            return false;
        }

        // Otherwise lexically compare them. Return true if the build codename is equal to or
        // greater than the requested codename.
        return CODENAME.compareTo(codename) >= 0;
    }
}
