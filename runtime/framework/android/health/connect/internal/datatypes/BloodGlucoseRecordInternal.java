// Ported from AOSP platform/packages/modules/HealthFitness@37f52da6d15b framework/java/android/health/connect/internal/datatypes/BloodGlucoseRecordInternal.java (Apache License 2.0); annotations removed.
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

import android.health.connect.datatypes.BloodGlucoseRecord;
import android.health.connect.datatypes.RecordTypeIdentifier;
import android.health.connect.datatypes.units.BloodGlucose;
import android.os.Parcel;

/**
 * @see BloodGlucoseRecord
 * @hide
 */

public final class BloodGlucoseRecordInternal extends InstantRecordInternal<BloodGlucoseRecord> {
    private int mSpecimenSource;
    private double mLevel;
    private int mRelationToMeal;
    private int mMealType;

    public int getSpecimenSource() {
        return mSpecimenSource;
    }

    /** returns this object with the specified specimenSource */

    public BloodGlucoseRecordInternal setSpecimenSource(int specimenSource) {
        this.mSpecimenSource = specimenSource;
        return this;
    }

    public double getLevel() {
        return mLevel;
    }

    /** returns this object with the specified level */

    public BloodGlucoseRecordInternal setLevel(double level) {
        this.mLevel = level;
        return this;
    }

    public int getRelationToMeal() {
        return mRelationToMeal;
    }

    /** returns this object with the specified relationToMeal */

    public BloodGlucoseRecordInternal setRelationToMeal(int relationToMeal) {
        this.mRelationToMeal = relationToMeal;
        return this;
    }

    public int getMealType() {
        return mMealType;
    }

    /** returns this object with the specified mealType */

    public BloodGlucoseRecordInternal setMealType(int mealType) {
        this.mMealType = mealType;
        return this;
    }


    @Override
    public BloodGlucoseRecord toExternalRecord() {
        return new BloodGlucoseRecord.Builder(
                        buildMetaData(),
                        getTime(),
                        getSpecimenSource(),
                        BloodGlucose.fromMillimolesPerLiter(getLevel()),
                        getRelationToMeal(),
                        getMealType())
                .setZoneOffset(getZoneOffset())
                .buildWithoutValidation();
    }

    @Override
    void populateInstantRecordFrom(Parcel parcel) {
        mSpecimenSource = parcel.readInt();
        mLevel = parcel.readDouble();
        mRelationToMeal = parcel.readInt();
        mMealType = parcel.readInt();
    }

    @Override
    void populateInstantRecordTo(Parcel parcel) {
        parcel.writeInt(mSpecimenSource);
        parcel.writeDouble(mLevel);
        parcel.writeInt(mRelationToMeal);
        parcel.writeInt(mMealType);
    }
}
