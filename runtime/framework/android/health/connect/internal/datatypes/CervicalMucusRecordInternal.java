// Ported from AOSP platform/packages/modules/HealthFitness@37f52da6d15b framework/java/android/health/connect/internal/datatypes/CervicalMucusRecordInternal.java (Apache License 2.0); annotations removed.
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

import android.health.connect.datatypes.CervicalMucusRecord;
import android.health.connect.datatypes.RecordTypeIdentifier;
import android.os.Parcel;

/**
 * @see CervicalMucusRecord
 * @hide
 */

public final class CervicalMucusRecordInternal extends InstantRecordInternal<CervicalMucusRecord> {
    private int mSensation;
    private int mAppearance;

    public int getSensation() {
        return mSensation;
    }

    /** returns this object with the specified sensation */

    public CervicalMucusRecordInternal setSensation(int sensation) {
        this.mSensation = sensation;
        return this;
    }

    public int getAppearance() {
        return mAppearance;
    }

    /** returns this object with the specified appearance */

    public CervicalMucusRecordInternal setAppearance(int appearance) {
        this.mAppearance = appearance;
        return this;
    }


    @Override
    public CervicalMucusRecord toExternalRecord() {
        return new CervicalMucusRecord.Builder(
                        buildMetaData(), getTime(), getSensation(), getAppearance())
                .setZoneOffset(getZoneOffset())
                .buildWithoutValidation();
    }

    @Override
    void populateInstantRecordFrom(Parcel parcel) {
        mSensation = parcel.readInt();
        mAppearance = parcel.readInt();
    }

    @Override
    void populateInstantRecordTo(Parcel parcel) {
        parcel.writeInt(mSensation);
        parcel.writeInt(mAppearance);
    }
}
