// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/com/android/internal/util/ObjectUtils.java (Apache License 2.0); annotations removed.
/*
 * Copyright (C) 2017 The Android Open Source Project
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


package com.android.internal.util;

import java.util.Objects;

/** @hide */

public class ObjectUtils {
    private ObjectUtils() {}

    /**
     * Returns the first of two given parameters that is not {@code null}, if either is,
     * or otherwise throws a {@link NullPointerException}.
     *
     * @throws NullPointerException if both {@code a} and {@code b} were {@code null}
     */

    public static <T> T firstNotNull(T a, T b) {
        return a != null ? a : Objects.requireNonNull(b);
    }

    /**
     * Nullsafe {@link Comparable#compareTo}
     */
    public static <T extends Comparable> int compare(T a, T b) {
        if (a != null) {
            return (b != null) ? a.compareTo(b) : 1;
        } else {
            return (b != null) ? -1 : 0;
        }
    }

    /**
     * Returns its first argument if non-null, and the second otherwise.
     */

    public static <T> T getOrElse(final T object, final T otherwise) {
        return null != object ? object : otherwise;
    }
}
