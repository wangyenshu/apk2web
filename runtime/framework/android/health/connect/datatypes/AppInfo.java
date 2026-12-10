// Ported from AOSP platform/packages/modules/HealthFitness@37f52da6d15b framework/java/android/health/connect/datatypes/AppInfo.java (Apache License 2.0); annotations removed.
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

package android.health.connect.datatypes;

import android.graphics.Bitmap;

import java.util.Objects;

/** Application Info class containing details about a given application */
public final class AppInfo {
    /** Application name/label */
    private final String mName;

    /** Application icon as bitmap */
    private final Bitmap mIcon;

    /** Application package name */
    private final String mPackageName;

    /**
     * Builder for {@link AppInfo}
     *
     * @hide
     */
    public static final class Builder {
        private final String mPackageName;
        private final String mName;
        private final Bitmap mIcon;

        /**
         * @param packageName package name of the application
         * @param name name/label of the application. Optional
         * @param icon icon of the application. Optional.
         */
        @SuppressWarnings("NullAway") // TODO(b/317029272): fix this suppression
        public Builder(String packageName, String name, Bitmap icon) {
            Objects.requireNonNull(packageName);
            mPackageName = packageName;
            mName = name;
            mIcon = icon;
        }

        /**
         * @return Object of {@link AppInfo}
         */

        public AppInfo build() {
            return new AppInfo(mPackageName, mName, mIcon);
        }
    }

    @SuppressWarnings("NullAway") // TODO(b/317029272): fix this suppression
    private AppInfo(String packageName, String name, Bitmap icon) {
        Objects.requireNonNull(packageName);
        mPackageName = packageName;
        mName = name;
        mIcon = icon;
    }

    /** Returns the application package name */

    public String getPackageName() {
        return mPackageName;
    }

    /** Returns the application icon as bitmap */

    public Bitmap getIcon() {
        return mIcon;
    }

    /** Returns the application name/label */

    public String getName() {
        return mName;
    }
}
