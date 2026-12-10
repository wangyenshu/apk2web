// Ported from AOSP platform/packages/modules/HealthFitness@37f52da6d15b framework/java/android/health/connect/internal/datatypes/BasalBodyTemperatureRecordInternal.java (Apache License 2.0); annotations removed.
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

import android.health.connect.datatypes.BasalBodyTemperatureRecord;
import android.health.connect.datatypes.RecordTypeIdentifier;
import android.health.connect.datatypes.units.Temperature;
import android.os.Parcel;

/**
 * @see BasalBodyTemperatureRecord
 * @hide
 */

public final class BasalBodyTemperatureRecordInternal
        extends InstantRecordInternal<BasalBodyTemperatureRecord> {
    private int mMeasurementLocation;
    private double mTemperature;

    public int getMeasurementLocation() {
        return mMeasurementLocation;
    }

    /** returns this object with the specified measurementLocation */

    public BasalBodyTemperatureRecordInternal setMeasurementLocation(int measurementLocation) {
        this.mMeasurementLocation = measurementLocation;
        return this;
    }

    public double getTemperature() {
        return mTemperature;
    }

    /** returns this object with the specified temperature */

    public BasalBodyTemperatureRecordInternal setTemperature(double temperature) {
        this.mTemperature = temperature;
        return this;
    }


    @Override
    public BasalBodyTemperatureRecord toExternalRecord() {
        return new BasalBodyTemperatureRecord.Builder(
                        buildMetaData(),
                        getTime(),
                        getMeasurementLocation(),
                        Temperature.fromCelsius(getTemperature()))
                .setZoneOffset(getZoneOffset())
                .buildWithoutValidation();
    }

    @Override
    void populateInstantRecordFrom(Parcel parcel) {
        mMeasurementLocation = parcel.readInt();
        mTemperature = parcel.readDouble();
    }

    @Override
    void populateInstantRecordTo(Parcel parcel) {
        parcel.writeInt(mMeasurementLocation);
        parcel.writeDouble(mTemperature);
    }
}
