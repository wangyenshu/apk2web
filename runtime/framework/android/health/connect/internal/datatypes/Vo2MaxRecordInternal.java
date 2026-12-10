// Ported from AOSP platform/packages/modules/HealthFitness@37f52da6d15b framework/java/android/health/connect/internal/datatypes/Vo2MaxRecordInternal.java (Apache License 2.0); annotations removed.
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
import android.health.connect.datatypes.Vo2MaxRecord;
import android.os.Parcel;

/**
 * @see Vo2MaxRecord
 * @hide
 */

public final class Vo2MaxRecordInternal extends InstantRecordInternal<Vo2MaxRecord> {
    private int mMeasurementMethod;
    private double mVo2MillilitersPerMinuteKilogram;

    public int getMeasurementMethod() {
        return mMeasurementMethod;
    }

    /** returns this object with the specified measurementMethod */

    public Vo2MaxRecordInternal setMeasurementMethod(int measurementMethod) {
        this.mMeasurementMethod = measurementMethod;
        return this;
    }

    public double getVo2MillilitersPerMinuteKilogram() {
        return mVo2MillilitersPerMinuteKilogram;
    }

    /** returns this object with the specified vo2MillilitersPerMinuteKilogram */

    public Vo2MaxRecordInternal setVo2MillilitersPerMinuteKilogram(
            double vo2MillilitersPerMinuteKilogram) {
        this.mVo2MillilitersPerMinuteKilogram = vo2MillilitersPerMinuteKilogram;
        return this;
    }


    @Override
    public Vo2MaxRecord toExternalRecord() {
        return new Vo2MaxRecord.Builder(
                        buildMetaData(),
                        getTime(),
                        getMeasurementMethod(),
                        getVo2MillilitersPerMinuteKilogram())
                .setZoneOffset(getZoneOffset())
                .buildWithoutValidation();
    }

    @Override
    void populateInstantRecordFrom(Parcel parcel) {
        mMeasurementMethod = parcel.readInt();
        mVo2MillilitersPerMinuteKilogram = parcel.readDouble();
    }

    @Override
    void populateInstantRecordTo(Parcel parcel) {
        parcel.writeInt(mMeasurementMethod);
        parcel.writeDouble(mVo2MillilitersPerMinuteKilogram);
    }
}
