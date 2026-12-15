// Ported from AOSP platform/packages/modules/AdServices@563c71466805 sdksandbox/framework/java/android/app/sdksandbox/RequestSurfacePackageException.java (Apache License 2.0); annotations removed.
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

/**
 * Exception thrown by {@link SdkSandboxManager#requestSurfacePackage}
 *
 * @deprecated Exception is used at {@link SdkSandboxManager#requestSurfacePackage} which is getting
 *     deprecated.
 */
@Deprecated
public final class RequestSurfacePackageException extends Exception {

    private final int
            mRequestSurfacePackageErrorCode;
    private final Bundle mExtraInformation;

    /**
     * Initializes a {@link RequestSurfacePackageException} with a result code and a message
     *
     * @param requestSurfacePackageErrorCode The result code.
     * @param message The detailed message which is saved for later retrieval by the {@link
     *     #getMessage()} method.
     */
    public RequestSurfacePackageException(
            int requestSurfacePackageErrorCode,
            String message) {
        this(requestSurfacePackageErrorCode, message, /*cause=*/ null);
    }

    /**
     * Initializes a {@link RequestSurfacePackageException} with a result code, a message and a
     * cause.
     *
     * @param requestSurfacePackageErrorCode The result code.
     * @param message The detailed message which is saved for later retrieval by the {@link
     *     #getMessage()} method.
     * @param cause The cause of the exception, which is saved for later retrieval by the {@link
     *     #getCause()} method. A null value is permitted, and indicates that the cause is
     *     nonexistent or unknown.
     */
    public RequestSurfacePackageException(
            int requestSurfacePackageErrorCode,
            String message,
            Throwable cause) {
        this(requestSurfacePackageErrorCode, message, cause, new Bundle());
    }

    /**
     * Initializes a {@link RequestSurfacePackageException} with a result code, a message, a cause
     * and extra information.
     *
     * @param requestSurfacePackageErrorCode The result code.
     * @param message The detailed message which is saved for later retrieval by the {@link
     *     #getMessage()} method.
     * @param cause The cause of the exception, which is saved for later retrieval by the {@link
     *     #getCause()} method. A null value is permitted, and indicates that the cause is
     *     nonexistent or unknown.
     * @param extraInfo Extra error information. This is empty if there is no such information.
     */
    public RequestSurfacePackageException(
            int requestSurfacePackageErrorCode,
            String message,
            Throwable cause,
            Bundle extraInfo) {
        super(message, cause);
        mRequestSurfacePackageErrorCode = requestSurfacePackageErrorCode;
        mExtraInformation = extraInfo;
    }
    /**
     * Returns the result code this exception was constructed with.
     *
     * @return The result code from {@link SdkSandboxManager#requestSurfacePackage}
     */
    public int
            getRequestSurfacePackageErrorCode() {
        return mRequestSurfacePackageErrorCode;
    }

    /**
     * Returns the extra error information this exception was constructed with.
     *
     * @return The extra error information Bundle.
     */

    public Bundle getExtraErrorInformation() {
        return mExtraInformation;
    }
}
