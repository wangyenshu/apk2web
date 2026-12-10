// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/android/app/BackgroundServiceStartNotAllowedException.java (Apache License 2.0); annotations removed.
/*
 * Copyright (C) 2021 The Android Open Source Project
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
package android.app;

import android.os.Parcel;
import android.os.Parcelable;

/**
 * Exception thrown when an app tries to start a background {@link Service} when it's not allowed to
 * do so.
 */
public final class BackgroundServiceStartNotAllowedException
        extends ServiceStartNotAllowedException implements Parcelable {
    /**
     * Constructor.
     */
    public BackgroundServiceStartNotAllowedException(String message) {
        super(message);
    }

    BackgroundServiceStartNotAllowedException(Parcel source) {
        super(source.readString());
    }

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeString(getMessage());
    }

    public static final Creator<android.app.BackgroundServiceStartNotAllowedException>
            CREATOR = new Creator<android.app.BackgroundServiceStartNotAllowedException>() {

                public android.app.BackgroundServiceStartNotAllowedException createFromParcel(
                        Parcel source) {
                    return new android.app.BackgroundServiceStartNotAllowedException(source);
                }


                public android.app.BackgroundServiceStartNotAllowedException[] newArray(int size) {
                    return new android.app.BackgroundServiceStartNotAllowedException[size];
                }
            };
}
