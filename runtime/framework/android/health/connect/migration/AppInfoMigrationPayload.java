// Ported from AOSP platform/packages/modules/HealthFitness@37f52da6d15b framework/java/android/health/connect/migration/AppInfoMigrationPayload.java (Apache License 2.0); annotations removed.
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

import android.os.Parcel;
import android.os.Parcelable;

/**
 * Holds application info migration data payload. Used to backfill application info for apps.
 *
 * @hide
 */

public final class AppInfoMigrationPayload extends MigrationPayload implements Parcelable {


    public static final Creator<AppInfoMigrationPayload> CREATOR =
            new Creator<>() {
                @Override
                public AppInfoMigrationPayload createFromParcel(Parcel in) {
                    in.readInt(); // Skip the type
                    return new AppInfoMigrationPayload(in);
                }

                @Override
                public AppInfoMigrationPayload[] newArray(int size) {
                    return new AppInfoMigrationPayload[size];
                }
            };

    private final String mPackageName;
    private final String mAppName;
    private final byte[] mAppIcon;

    @SuppressWarnings("NullAway") // TODO(b/317029272): fix this suppression
    private AppInfoMigrationPayload(
            String packageName, String appName, byte[] appIcon) {
        mPackageName = packageName;
        mAppName = appName;
        mAppIcon = appIcon;
    }

    AppInfoMigrationPayload(Parcel in) {
        mPackageName = in.readString();
        mAppName = in.readString();
        mAppIcon = in.createByteArray();
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeInt(TYPE_APP_INFO);

        dest.writeString(mPackageName);
        dest.writeString(mAppName);
        dest.writeByteArray(mAppIcon);
    }

    @Override
    public int describeContents() {
        return 0;
    }

    /** Returns package name of this app info payload. */

    public String getPackageName() {
        return mPackageName;
    }

    /** Returns application name of this app info payload. */

    public String getAppName() {
        return mAppName;
    }

    /**
     * Returns icon bitmap encoded as a byte array. The icon is decoded using {@link
     * android.graphics.BitmapFactory#decodeByteArray(byte[], int, int)}.
     */

    public byte[] getAppIcon() {
        return mAppIcon;
    }

    /** Builder for {@link AppInfoMigrationPayload}. */
    public static final class Builder {
        private String mPackageName;
        private String mAppName;
        private byte[] mAppIcon;

        @SuppressWarnings("NullAway.Init") // TODO(b/317029272): fix this suppression
        public Builder(String packageName, String appName) {
            requireNonNull(packageName);
            requireNonNull(appName);

            mPackageName = packageName;
            mAppName = appName;
        }

        /** Sets the value for {@link AppInfoMigrationPayload#getPackageName()}. */

        public Builder setPackageName(String packageName) {
            requireNonNull(packageName);
            mPackageName = packageName;
            return this;
        }

        /** Sets the value for {@link AppInfoMigrationPayload#getAppName()}. */

        public Builder setAppName(String appName) {
            requireNonNull(appName);
            mAppName = appName;
            return this;
        }

        /** Sets the value for {@link AppInfoMigrationPayload#getAppIcon()}. */
        @SuppressWarnings("NullAway") // TODO(b/317029272): fix this suppression

        public Builder setAppIcon(byte[] appIcon) {
            mAppIcon = appIcon;
            return this;
        }

        /**
         * Creates a new instance of {@link AppInfoMigrationPayload} with the specified arguments.
         */

        public AppInfoMigrationPayload build() {
            return new AppInfoMigrationPayload(mPackageName, mAppName, mAppIcon);
        }
    }
}
