// Ported from AOSP platform/packages/modules/HealthFitness@37f52da6d15b framework/java/android/health/connect/internal/datatypes/RecordInternal.java (Apache License 2.0); annotations removed. The record type comes from RecordMapper's pairs rather than the @Identifier annotation.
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

import static android.health.connect.Constants.DEFAULT_INT;
import static android.health.connect.Constants.DEFAULT_LONG;

import android.health.connect.datatypes.DataOrigin;
import android.health.connect.datatypes.Device;
import android.health.connect.datatypes.Identifier;
import android.health.connect.datatypes.Metadata;
import android.health.connect.datatypes.Record;
import android.os.Parcel;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import a2w.jdk.util.UUID;

/**
 * Base class for all health connect datatype records.
 *
 * @hide
 */
public abstract class RecordInternal<T extends Record> {
    private final int mRecordIdentifier;
    private UUID mUuid;
    private String mPackageName;
    private String mAppName;
    private long mLastModifiedTime = DEFAULT_LONG;
    private String mClientRecordId;
    private long mClientRecordVersion = DEFAULT_LONG;
    private String mManufacturer;
    private String mModel;
    private int mDeviceType;
    private long mDeviceInfoId = DEFAULT_LONG;
    private long mAppInfoId = DEFAULT_LONG;
    private int mRowId = DEFAULT_INT;

    private int mRecordingMethod;

    @SuppressWarnings("NullAway.Init") // TODO(b/317029272): fix this suppression
    RecordInternal() {
        // (the record type from RecordMapper's pairs, not the class's @Identifier annotation)
        mRecordIdentifier = android.health.connect.internal.datatypes.utils.RecordInternalFactory.typeOf(getClass());
    }

    public int getRecordType() {
        return mRecordIdentifier;
    }

    /**
     * Populates self with the data present in {@code parcel}. Reads should be in the same order as
     * write
     */
    public final void populateUsing(Parcel parcel) {
        String uuidString = parcel.readString();
        if (uuidString != null && !uuidString.isEmpty()) {
            mUuid = UUID.fromString(uuidString);
        }
        mPackageName = parcel.readString();
        mAppName = parcel.readString();
        mLastModifiedTime = parcel.readLong();
        mClientRecordId = parcel.readString();
        mClientRecordVersion = parcel.readLong();
        mManufacturer = parcel.readString();
        mModel = parcel.readString();
        mDeviceType = parcel.readInt();
        mRecordingMethod = parcel.readInt();

        populateRecordFrom(parcel);
    }

    /**
     * Populates {@code parcel} with the self information, required to reconstructor this object
     * during IPC
     */

    public final void writeToParcel(Parcel parcel) {
        parcel.writeString(mUuid == null ? "" : mUuid.toString());
        parcel.writeString(mPackageName);
        parcel.writeString(mAppName);
        parcel.writeLong(mLastModifiedTime);
        parcel.writeString(mClientRecordId);
        parcel.writeLong(mClientRecordVersion);
        parcel.writeString(mManufacturer);
        parcel.writeString(mModel);
        parcel.writeInt(mDeviceType);
        parcel.writeInt(mRecordingMethod);

        populateRecordTo(parcel);
    }


    public UUID getUuid() {
        return mUuid;
    }

    @SuppressWarnings("NullAway") // TODO(b/317029272): fix this suppression

    public RecordInternal<T> setUuid(UUID uuid) {
        this.mUuid = uuid;
        return this;
    }

    @SuppressWarnings("NullAway") // TODO(b/317029272): fix this suppression

    public RecordInternal<T> setUuid(String uuid) {
        if (uuid == null || uuid.isEmpty()) {
            mUuid = null;
            return this;
        }

        mUuid = UUID.fromString(uuid);
        return this;
    }


    public String getPackageName() {
        return mPackageName;
    }

    @SuppressWarnings("NullAway") // TODO(b/317029272): fix this suppression

    public RecordInternal<T> setPackageName(String packageName) {
        this.mPackageName = packageName;
        return this;
    }

    /** Gets row id of this record. */
    public int getRowId() {
        return mRowId;
    }

    /** Sets the row id for this record. */
    public RecordInternal<T> setRowId(int rowId) {
        mRowId = rowId;
        return this;
    }

    /**
     * Returns an application name associated with this record. Currently, it is used for AppInfo
     * generation when inserting a record. May be {@code null}, in which case the app name may be
     * missing in AppInfo.
     */

    public String getAppName() {
        return mAppName;
    }

    /** Sets the application name for this record. */
    @SuppressWarnings("NullAway") // TODO(b/317029272): fix this suppression

    public RecordInternal<T> setAppName(String appName) {
        mAppName = appName;
        return this;
    }

    public long getLastModifiedTime() {
        return mLastModifiedTime;
    }


    public RecordInternal<T> setLastModifiedTime(long lastModifiedTime) {
        this.mLastModifiedTime = lastModifiedTime;
        return this;
    }


    public String getClientRecordId() {
        return mClientRecordId;
    }

    @SuppressWarnings("NullAway") // TODO(b/317029272): fix this suppression

    public RecordInternal<T> setClientRecordId(String clientRecordId) {
        this.mClientRecordId = clientRecordId;
        return this;
    }

    public long getClientRecordVersion() {
        return mClientRecordVersion;
    }


    public RecordInternal<T> setClientRecordVersion(long clientRecordVersion) {
        this.mClientRecordVersion = clientRecordVersion;
        return this;
    }


    public String getManufacturer() {
        return mManufacturer;
    }

    @SuppressWarnings("NullAway") // TODO(b/317029272): fix this suppression

    public RecordInternal<T> setManufacturer(String manufacturer) {
        this.mManufacturer = manufacturer;
        return this;
    }


    public String getModel() {
        return mModel;
    }

    @SuppressWarnings("NullAway") // TODO(b/317029272): fix this suppression

    public RecordInternal<T> setModel(String model) {
        this.mModel = model;
        return this;
    }

    public int getDeviceType() {
        return mDeviceType;
    }


    public RecordInternal<T> setDeviceType(int deviceType) {
        this.mDeviceType = deviceType;
        return this;
    }

    public long getDeviceInfoId() {
        return mDeviceInfoId;
    }


    public RecordInternal<T> setDeviceInfoId(long deviceInfoId) {
        this.mDeviceInfoId = deviceInfoId;
        return this;
    }

    public long getAppInfoId() {
        return mAppInfoId;
    }


    public RecordInternal<T> setAppInfoId(long appInfoId) {
        this.mAppInfoId = appInfoId;
        return this;
    }

    /** Returns recording method which indicates how data was recorded for the {@link Record} */
    public int getRecordingMethod() {
        return mRecordingMethod;
    }

    /** Sets Recording method to know how data was recorded for the {@link Record} */

    public RecordInternal<T> setRecordingMethod(int recordingMethod) {
        this.mRecordingMethod = recordingMethod;
        return this;
    }

    /** Child class must implement this method and return an external record for this record */
    public abstract T toExternalRecord();

    @SuppressWarnings("NullAway") // TODO(b/317029272): fix this suppression

    Metadata buildMetaData() {
        return new Metadata.Builder()
                .setClientRecordId(getClientRecordId())
                .setClientRecordVersion(getClientRecordVersion())
                .setDataOrigin(new DataOrigin.Builder().setPackageName(getPackageName()).build())
                .setId(getUuid() == null ? null : getUuid().toString())
                .setLastModifiedTime(Instant.ofEpochMilli(getLastModifiedTime()))
                .setRecordingMethod(getRecordingMethod())
                .setDevice(
                        new Device.Builder()
                                .setManufacturer(getManufacturer())
                                .setType(getDeviceType())
                                .setModel(getModel())
                                .build())
                .build();
    }

    /**
     * @return the {@link LocalDate} object of this activity start time.
     */
    public abstract LocalDate getLocalDate();

    /**
     * Populate {@code bundle} with the data required to un-bundle self. This is used suring IPC
     * transmissions
     */
    abstract void populateRecordTo(Parcel bundle);

    /**
     * Child class must implement this method and populates itself with the data present in {@code
     * bundle}
     */
    abstract void populateRecordFrom(Parcel bundle);
}
