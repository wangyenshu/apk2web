// Ported from AOSP platform/packages/modules/AdServices@563c71466805 sdksandbox/framework/java/android/app/sdksandbox/LoadSdkException.java (Apache License 2.0); annotations removed.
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

package android.app.sdksandbox;

import android.os.Bundle;
import android.os.Parcel;
import android.os.Parcelable;

/** Exception thrown by {@link SdkSandboxManager#loadSdk} */
public final class LoadSdkException extends Exception implements Parcelable {

    private final int mLoadSdkErrorCode;
    private final Bundle mExtraInformation;

    /**
     * Initializes a {@link LoadSdkException} with a Throwable and a Bundle.
     *
     * @param cause The cause of the exception, which is saved for later retrieval by the {@link
     *     #getCause()} method.
     * @param extraInfo Extra error information. This is empty if there is no such information.
     */
    public LoadSdkException(Throwable cause, Bundle extraInfo) {
        this(SdkSandboxManager.LOAD_SDK_SDK_DEFINED_ERROR, cause.getMessage(), cause, extraInfo);
    }

    /**
     * Initializes a {@link LoadSdkException} with a result code and a message
     *
     * @param loadSdkErrorCode The result code.
     * @param message The detailed message which is saved for later retrieval by the {@link
     *     #getMessage()} method.
     * @hide
     */
    public LoadSdkException(
            int loadSdkErrorCode, String message) {
        this(loadSdkErrorCode, message, /*cause=*/ null);
    }

    /**
     * Initializes a {@link LoadSdkException} with a result code, a message and a cause.
     *
     * @param loadSdkErrorCode The result code.
     * @param message The detailed message which is saved for later retrieval by the {@link
     *     #getMessage()} method.
     * @param cause The cause of the exception, which is saved for later retrieval by the {@link
     *     #getCause()} method. A null value is permitted, and indicates that the cause is
     *     nonexistent or unknown.
     * @hide
     */
    public LoadSdkException(
            int loadSdkErrorCode,
            String message,
            Throwable cause) {
        this(loadSdkErrorCode, message, cause, new Bundle());
    }

    /**
     * Initializes a {@link LoadSdkException} with a result code, a message, a cause and extra
     * information.
     *
     * @param loadSdkErrorCode The result code.
     * @param message The detailed message which is saved for later retrieval by the {@link
     *     #getMessage()} method.
     * @param cause The cause of the exception, which is saved for later retrieval by the {@link
     *     #getCause()} method. A null value is permitted, and indicates that the cause is
     *     nonexistent or unknown.
     * @param extraInfo Extra error information. This is empty if there is no such information.
     * @hide
     */
    public LoadSdkException(
            int loadSdkErrorCode,
            String message,
            Throwable cause,
            Bundle extraInfo) {
        super(message, cause);
        mLoadSdkErrorCode = loadSdkErrorCode;
        mExtraInformation = extraInfo;
    }

    public static final Creator<LoadSdkException> CREATOR =
            new Creator<LoadSdkException>() {
                @Override
                public LoadSdkException createFromParcel(Parcel in) {
                    int errorCode = in.readInt();
                    String message = in.readString();
                    Bundle extraInformation = in.readBundle();
                    return new LoadSdkException(errorCode, message, null, extraInformation);
                }

                @Override
                public LoadSdkException[] newArray(int size) {
                    return new LoadSdkException[size];
                }
            };

    /**
     * Returns the result code this exception was constructed with.
     *
     * @return The loadSdk result code.
     */
    public int getLoadSdkErrorCode() {
        return mLoadSdkErrorCode;
    }

    /**
     * Returns the extra error information this exception was constructed with.
     *
     * @return The extra error information Bundle.
     */

    public Bundle getExtraInformation() {
        return mExtraInformation;
    }

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel destination, int flags) {
        destination.writeInt(mLoadSdkErrorCode);
        destination.writeString(this.getMessage());
        destination.writeBundle(mExtraInformation);
    }
}
