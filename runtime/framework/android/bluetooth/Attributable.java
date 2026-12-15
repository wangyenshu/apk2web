// Ported from AOSP platform/packages/modules/Bluetooth@888558ec2d58 framework/java/android/bluetooth/Attributable.java (Apache License 2.0); annotations removed.
/*
 * Copyright (C) 2021 The Android Open Source Project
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

package android.bluetooth;

import android.content.AttributionSource;

import java.util.List;

/**
 * Marker interface for a class which can have an {@link AttributionSource} assigned to it; these
 * are typically {@link android.os.Parcelable} classes which need to be updated after crossing
 * Binder transaction boundaries.
 *
 * @hide
 */
public interface Attributable {
    /** @hide */
    @SuppressWarnings("AmbiguousMethodReference")
    void setAttributionSource(AttributionSource attributionSource);

    /** @hide */
    @SuppressWarnings("AmbiguousMethodReference")
    static <T extends Attributable> T setAttributionSource(
            T attributable, AttributionSource attributionSource) {
        if (attributable != null) {
            attributable.setAttributionSource(attributionSource);
        }
        return attributable;
    }

    /** @hide */
    static <T extends Attributable> List<T> setAttributionSource(
            List<T> attributableList, AttributionSource attributionSource) {
        if (attributableList != null) {
            final int size = attributableList.size();
            for (int i = 0; i < size; i++) {
                setAttributionSource(attributableList.get(i), attributionSource);
            }
        }
        return attributableList;
    }
}
