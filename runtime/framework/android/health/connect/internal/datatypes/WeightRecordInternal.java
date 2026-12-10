// Ported from AOSP platform/packages/modules/HealthFitness@37f52da6d15b framework/java/android/health/connect/internal/datatypes/WeightRecordInternal.java (Apache License 2.0); annotations removed.
/*
 * Copyright (C) 2023 The Android Open Source Project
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
package android.health.connect.internal.datatypes;

import android.health.connect.datatypes.RecordTypeIdentifier;
import android.health.connect.datatypes.WeightRecord;
import android.health.connect.datatypes.units.Mass;
import android.os.Parcel;

/**
 * @see WeightRecord
 * @hide
 */

public final class WeightRecordInternal extends InstantRecordInternal<WeightRecord> {
    private double mWeight;

    public double getWeight() {
        return mWeight;
    }

    /** returns this object with the specified weight */

    public WeightRecordInternal setWeight(double weight) {
        this.mWeight = weight;
        return this;
    }


    @Override
    public WeightRecord toExternalRecord() {
        return new WeightRecord.Builder(buildMetaData(), getTime(), Mass.fromGrams(getWeight()))
                .setZoneOffset(getZoneOffset())
                .buildWithoutValidation();
    }

    @Override
    void populateInstantRecordFrom(Parcel parcel) {
        mWeight = parcel.readDouble();
    }

    @Override
    void populateInstantRecordTo(Parcel parcel) {
        parcel.writeDouble(mWeight);
    }
}
