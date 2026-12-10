// Ported from AOSP platform/packages/modules/HealthFitness@37f52da6d15b framework/java/android/health/connect/aidl/InsertRecordsResponseParcel.java (Apache License 2.0); annotations removed.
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

package android.health.connect.aidl;

import android.health.connect.HealthConnectManager;
import android.health.connect.internal.ParcelUtils;
import android.os.Parcel;
import android.os.Parcelable;

import java.util.List;

/**
 * A parcel to carry response to {@link HealthConnectManager#insertRecords}
 *
 * @hide
 */
public class InsertRecordsResponseParcel implements Parcelable {
    /**
     * List of UIDs for each record that was inserted. Order of UIDs is same as the order of Records
     * in {@link HealthConnectManager#insertRecords}
     */
    private final List<String> mUids;

    public InsertRecordsResponseParcel(List<String> uids) {
        mUids = uids;
    }

    private InsertRecordsResponseParcel(Parcel in) {
        in = ParcelUtils.getParcelForSharedMemoryIfRequired(in);
        mUids = in.createStringArrayList();
    }


    public List<String> getUids() {
        return mUids;
    }


    public static final Creator<InsertRecordsResponseParcel> CREATOR =
            new Creator<>() {
                @Override
                public InsertRecordsResponseParcel createFromParcel(Parcel in) {
                    return new InsertRecordsResponseParcel(in);
                }

                @Override
                public InsertRecordsResponseParcel[] newArray(int size) {
                    return new InsertRecordsResponseParcel[size];
                }
            };

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        ParcelUtils.putToRequiredMemory(dest, flags, this::writeToParcelInternal);
    }

    private void writeToParcelInternal(Parcel dest) {
        dest.writeStringList(mUids);
    }
}
