// Ported from AOSP platform/packages/modules/HealthFitness@37f52da6d15b framework/java/android/health/connect/migration/RecordMigrationPayload.java (Apache License 2.0); annotations removed.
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

import android.health.connect.datatypes.Record;
import android.health.connect.internal.datatypes.RecordInternal;
import android.health.connect.internal.datatypes.utils.InternalExternalRecordConverter;
import android.os.Parcel;
import android.os.Parcelable;

/**
 * Holds record migration data payload along with any migration-specific overrides.
 *
 * @hide
 */

public final class RecordMigrationPayload extends MigrationPayload implements Parcelable {


    public static final Creator<RecordMigrationPayload> CREATOR =
            new Creator<>() {
                @Override
                public RecordMigrationPayload createFromParcel(Parcel in) {
                    in.readInt(); // Skip the type
                    return new RecordMigrationPayload(in);
                }

                @Override
                public RecordMigrationPayload[] newArray(int size) {
                    return new RecordMigrationPayload[size];
                }
            };

    private final RecordInternal<?> mRecordInternal;
    private Record mRecord;

    private RecordMigrationPayload(
            String originPackageName,
            String originAppName,
            Record record) {
        mRecordInternal = record.toRecordInternal();
        mRecordInternal.setPackageName(originPackageName);
        mRecordInternal.setAppName(originAppName);

        mRecord = record;
    }

    RecordMigrationPayload(Parcel in) {
        mRecordInternal =
                InternalExternalRecordConverter.getInstance().newInternalRecord(in.readInt());
        mRecordInternal.populateUsing(in);
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeInt(TYPE_RECORD);

        dest.writeInt(mRecordInternal.getRecordType());
        mRecordInternal.writeToParcel(dest);
    }

    @Override
    public int describeContents() {
        return 0;
    }

    /** Returns origin package name associated with this payload. */
    @SuppressWarnings("NullAway") // TODO(b/317029272): fix this suppression

    public String getOriginPackageName() {
        return mRecordInternal.getPackageName();
    }

    /** Returns origin application name associated with this payload. */
    @SuppressWarnings("NullAway") // TODO(b/317029272): fix this suppression

    public String getOriginAppName() {
        return mRecordInternal.getAppName();
    }

    /** Returns {@link Record} associated with this payload. */

    public Record getRecord() {
        if (mRecord == null) {
            mRecord = mRecordInternal.toExternalRecord();
        }

        return mRecord;
    }

    /** @hide */
    public RecordInternal<?> getRecordInternal() {
        return mRecordInternal;
    }

    /** Builder for {@link RecordMigrationPayload}. */
    public static final class Builder {
        private String mOriginPackageName;
        private String mOriginAppName;
        private Record mRecord;

        /**
         * @param originPackageName package name of the application authored the record.
         * @param originAppName name of the application authored the record.
         * @param record a record to migrate.
         */
        public Builder(
                String originPackageName,
                String originAppName,
                Record record) {
            requireNonNull(originPackageName);
            requireNonNull(originAppName);
            requireNonNull(record);

            mOriginPackageName = originPackageName;
            mOriginAppName = originAppName;
            mRecord = record;
        }

        /** Sets the value for {@link RecordMigrationPayload#getOriginPackageName()}. */

        public Builder setOriginPackageName(String originPackageName) {
            requireNonNull(originPackageName);
            mOriginPackageName = originPackageName;
            return this;
        }

        /** Sets the value for {@link RecordMigrationPayload#getOriginAppName()} ()}. */

        public Builder setOriginAppName(String originAppName) {
            requireNonNull(originAppName);
            mOriginAppName = originAppName;
            return this;
        }

        /** Sets the value for {@link RecordMigrationPayload#getRecord()} ()}. */

        public Builder setRecord(Record record) {
            requireNonNull(record);
            mRecord = record;
            return this;
        }

        /**
         * Creates a new instance of {@link RecordMigrationPayload} with the specified arguments.
         */

        public RecordMigrationPayload build() {
            return new RecordMigrationPayload(mOriginPackageName, mOriginAppName, mRecord);
        }
    }
}
