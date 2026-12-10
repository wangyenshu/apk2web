// Ported from AOSP platform/packages/modules/HealthFitness@37f52da6d15b framework/java/android/health/connect/internal/datatypes/AppInfoInternal.java (Apache License 2.0); annotations removed.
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

import android.graphics.Bitmap;
import android.health.connect.datatypes.AppInfo;

import java.util.Set;

/**
 * @hide
 * @see AppInfo
 */
public final class AppInfoInternal {
    private long mId;
    private final String mPackageName;
    private final String mName;
    private final Bitmap mIcon;

    private Set<Integer> mRecordTypesUsed;

    @SuppressWarnings("NullAway") // TODO(b/317029272): fix this suppression
    public AppInfoInternal(
            long id,
            String packageName,
            String name,
            Bitmap icon,
            Set<Integer> recordTypesUsed) {
        mId = id;
        mPackageName = packageName;
        mName = name;
        mIcon = icon;
        mRecordTypesUsed = recordTypesUsed;
    }


    public long getId() {
        return mId;
    }

    /** returns this object with the specified id */

    public AppInfoInternal setId(long id) {
        mId = id;
        return this;
    }

    /** sets or updates the value of recordTypesUsed for app info. */
    @SuppressWarnings("NullAway") // TODO(b/317029272): fix this suppression
    public void setRecordTypesUsed(Set<Integer> recordTypesUsed) {
        mRecordTypesUsed = recordTypesUsed;
    }


    public String getPackageName() {
        return mPackageName;
    }


    public String getName() {
        return mName;
    }


    public Bitmap getIcon() {
        return mIcon;
    }


    public Set<Integer> getRecordTypesUsed() {
        return mRecordTypesUsed;
    }

    /** returns a new {@link AppInfo} object from this object */

    public AppInfo toExternal() {
        return new AppInfo.Builder(getPackageName(), getName(), getIcon()).build();
    }
}
