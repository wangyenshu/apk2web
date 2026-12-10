// Ported from AOSP platform/packages/providers/MediaProvider@1dd3a03eae6d pdf/framework/java/android/graphics/pdf/LoadParams.java (Apache License 2.0); annotations removed.
/*
 * Copyright (C) 2024 The Android Open Source Project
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

package android.graphics.pdf;


/**
 * Represents a set of parameters to load the PDF document.
 */

public final class LoadParams {

    private final String mPassword;

    private LoadParams(String password) {
        mPassword = password;
    }

    /**
     * Gets the password for the loaded document. Returns {@code null} if not set.
     *
     * @return the password for the document.
     */

    public String getPassword() {
        return mPassword;
    }

    /**
     * Builder for constructing {@link LoadParams}.
     */
    public static final class Builder {

        private String mPassword;

        /** Constructor for builder to create {@link LoadParams}. */
        public Builder() {
        }

        /**
         * Sets the optional password for a protected PDF document. A {@code null} value will be
         * treated as no password supplied or document is unprotected.
         *
         * @param password Password for the protected PDF document.
         */

        public Builder setPassword(String password) {
            mPassword = password;
            return this;
        }

        /**
         * Builds the {@link LoadParams} after the optional values has been set.
         *
         * @return new instance of {@link LoadParams}
         */

        public LoadParams build() {
            return new LoadParams(mPassword);
        }
    }
}
