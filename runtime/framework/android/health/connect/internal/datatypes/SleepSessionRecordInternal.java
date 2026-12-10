// Ported from AOSP platform/packages/modules/HealthFitness@37f52da6d15b framework/java/android/health/connect/internal/datatypes/SleepSessionRecordInternal.java (Apache License 2.0); annotations removed.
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
import android.health.connect.datatypes.SleepSessionRecord;
import android.os.Parcel;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * @see SleepSessionRecord
 * @hide
 */

public final class SleepSessionRecordInternal extends IntervalRecordInternal<SleepSessionRecord> {
    @SuppressWarnings("NullAway.Init") // TODO(b/317029272): fix this suppression
    private List<SleepStageInternal> mStages;

    @SuppressWarnings("NullAway.Init") // TODO(b/317029272): fix this suppression
    private String mNotes;

    @SuppressWarnings("NullAway.Init") // TODO(b/317029272): fix this suppression
    private String mTitle;


    public String getNotes() {
        return mNotes;
    }

    /** returns this object with the specified notes */

    public SleepSessionRecordInternal setNotes(String notes) {
        mNotes = notes;
        return this;
    }


    public String getTitle() {
        return mTitle;
    }

    /** returns this object with the specified title */

    public SleepSessionRecordInternal setTitle(String title) {
        mTitle = title;
        return this;
    }

    /** returns sleep stages of this session */

    public List<SleepStageInternal> getSleepStages() {
        return mStages;
    }

    /** returns this object with sleep stages set */
    public SleepSessionRecordInternal setSleepStages(List<SleepStageInternal> stages) {
        Objects.requireNonNull(stages);
        mStages = new ArrayList<>(stages);
        return this;
    }

    /** Add sleep stage to record stages. */
    public SleepSessionRecordInternal addSleepStage(SleepStageInternal stage) {
        if (stage != null) {
            if (mStages == null) {
                mStages = new ArrayList<>();
            }
            mStages.add(stage);
        }
        return this;
    }

    @Override
    public void populateIntervalRecordTo(Parcel parcel) {
        parcel.writeString(mNotes);
        parcel.writeString(mTitle);
        SleepStageInternal.writeStagesToParcel(mStages, parcel);
    }

    @Override
    public void populateIntervalRecordFrom(Parcel parcel) {
        mNotes = parcel.readString();
        mTitle = parcel.readString();
        mStages = SleepStageInternal.populateStagesFromParcel(parcel);
    }


    @Override
    public SleepSessionRecord toExternalRecord() {
        SleepSessionRecord.Builder builder =
                new SleepSessionRecord.Builder(buildMetaData(), getStartTime(), getEndTime());

        if (getStartZoneOffset() != null) {
            builder.setStartZoneOffset(getStartZoneOffset());
        }

        if (getEndZoneOffset() != null) {
            builder.setEndZoneOffset(getEndZoneOffset());
        }

        if (getNotes() != null) {
            builder.setNotes(getNotes());
        }

        if (getTitle() != null) {
            builder.setTitle(getTitle());
        }

        if (getSleepStages() != null) {
            builder.setStages(SleepStageInternal.getExternalStages(mStages));
        }
        return builder.buildWithoutValidation();
    }
}
