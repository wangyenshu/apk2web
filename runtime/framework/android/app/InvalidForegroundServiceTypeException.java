// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/android/app/InvalidForegroundServiceTypeException.java (Apache License 2.0); annotations removed.
/*
 * Copyright (C) 2022 The Android Open Source Project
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
 * Exception thrown when an app tries to start a foreground {@link Service} with an invalid type.
 */
public final class InvalidForegroundServiceTypeException
        extends ForegroundServiceTypeException implements Parcelable {
    /**
     * Constructor.
     */
    public InvalidForegroundServiceTypeException(String message) {
        super(message);
    }

    InvalidForegroundServiceTypeException(Parcel source) {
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

    public static final Creator<android.app.InvalidForegroundServiceTypeException>
            CREATOR = new Creator<android.app.InvalidForegroundServiceTypeException>() {

                public android.app.InvalidForegroundServiceTypeException createFromParcel(
                        Parcel source) {
                    return new android.app.InvalidForegroundServiceTypeException(source);
                }


                public android.app.InvalidForegroundServiceTypeException[] newArray(int size) {
                    return new android.app.InvalidForegroundServiceTypeException[size];
                }
            };
}
