// Ported from AOSP platform/packages/modules/HealthFitness@37f52da6d15b framework/java/android/health/connect/migration/PriorityMigrationPayload.java (Apache License 2.0); annotations removed.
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

package android.health.connect.migration;

import static java.util.Objects.requireNonNull;

import android.health.connect.HealthDataCategory;
import android.health.connect.datatypes.DataOrigin;
import android.os.Parcel;
import android.os.Parcelable;

import java.util.ArrayList;
import java.util.List;

/**
 * Holds app priority migration data payload.
 *
 * @hide
 */

public final class PriorityMigrationPayload extends MigrationPayload implements Parcelable {


    public static final Creator<PriorityMigrationPayload> CREATOR =
            new Creator<>() {
                @Override
                public PriorityMigrationPayload createFromParcel(Parcel in) {
                    in.readInt(); // Skip the type
                    return new PriorityMigrationPayload(in);
                }

                @Override
                public PriorityMigrationPayload[] newArray(int size) {
                    return new PriorityMigrationPayload[size];
                }
            };

    private final int mDataCategory;
    private final List<DataOrigin> mDataOrigins;

    private PriorityMigrationPayload(
            int dataCategory, List<DataOrigin> dataOrigins) {
        requireNonNull(dataOrigins);

        mDataCategory = dataCategory;
        mDataOrigins = dataOrigins;
    }

    PriorityMigrationPayload(Parcel in) {
        mDataCategory = in.readInt();

        mDataOrigins =
                requireNonNull(in.createStringArrayList()).stream()
                        .map(PriorityMigrationPayload::dataOriginOf)
                        .toList();
    }

    @SuppressWarnings("NullAway") // TODO(b/317029272): fix this suppression
    private static DataOrigin dataOriginOf(String packageName) {
        return new DataOrigin.Builder().setPackageName(packageName).build();
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeInt(TYPE_PRIORITY);

        dest.writeInt(mDataCategory);
        dest.writeStringList(mDataOrigins.stream().map(DataOrigin::getPackageName).toList());
    }

    @Override
    public int describeContents() {
        return 0;
    }

    /**
     * Returns data category associated with this payload. See {@link HealthDataCategory} for all
     * possible values.
     */
    public int getDataCategory() {
        return mDataCategory;
    }

    /** Returns a list of {@link DataOrigin} associated with this payload */

    public List<DataOrigin> getDataOrigins() {
        return mDataOrigins;
    }

    /** Builder for {@link RecordMigrationPayload}. */
    public static final class Builder {
        private final List<DataOrigin> mDataOrigins = new ArrayList<>();
        private int mDataCategory = HealthDataCategory.UNKNOWN;

        /** Sets the value for {@link PriorityMigrationPayload#getDataCategory()}. */

        public Builder setDataCategory(int dataCategory) {
            mDataCategory = dataCategory;
            return this;
        }

        /** Adds the value for {@link PriorityMigrationPayload#getDataOrigins()} ()}. */

        public Builder addDataOrigin(DataOrigin dataOrigin) {
            requireNonNull(dataOrigin);
            mDataOrigins.add(dataOrigin);
            return this;
        }

        /**
         * Creates a new instance of {@link PriorityMigrationPayload} with the specified arguments.
         */

        public PriorityMigrationPayload build() {
            return new PriorityMigrationPayload(mDataCategory, mDataOrigins);
        }
    }
}
