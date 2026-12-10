// Ported from AOSP platform/packages/modules/AppSearch@5776d8d321cc framework/java/android/app/appsearch/functions/ExecuteAppFunctionRequest.java (Apache License 2.0); annotations removed.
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

package android.app.appsearch.functions;

import android.app.appsearch.safeparcel.SafeParcelable;
import android.app.appsearch.GenericDocument;
import android.app.appsearch.safeparcel.AbstractSafeParcelable;
import android.app.appsearch.safeparcel.GenericDocumentParcel;
import android.os.Bundle;
import android.os.Parcel;
import android.os.Parcelable;


import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/**
 * Represents a request to execute a specific app function.
 *
 * @see AppFunctionManager#executeAppFunction(ExecuteAppFunctionRequest, Executor, Consumer)
 */

@SafeParcelable.Class(creator = "ExecuteAppFunctionRequestCreator")
public final class ExecuteAppFunctionRequest extends AbstractSafeParcelable implements Parcelable {

    public static final Parcelable.Creator<ExecuteAppFunctionRequest> CREATOR =
            new ExecuteAppFunctionRequestCreator();

    @Field(id = 1, getter = "getTargetPackageName")

    private final String mTargetPackageName;

    @Field(id = 2, getter = "getFunctionIdentifier")

    private final String mFunctionIdentifier;

    /**
     * {@link GenericDocument} is not a Parcelable, so storing it as a GenericDocumentParcel here.
     */
    @Field(id = 3)

    final GenericDocumentParcel mParameters;

    @Field(id = 4, getter = "getExtras")

    private final Bundle mExtras;

    @Field(id = 5, getter = "getSha256Certificate")

    private final byte[] mSha256Certificate;

    private final GenericDocument mParametersCached;

    /** Returns the package name of the app that hosts the function. */

    public String getTargetPackageName() {
        return mTargetPackageName;
    }

    /** Returns the unique string identifier of the app function to be executed. */

    public String getFunctionIdentifier() {
        return mFunctionIdentifier;
    }

    /**
     * Returns the parameters required to invoke this function. Within this {@link GenericDocument},
     * the property names are the names of the function parameters and the property values are the
     * values of those parameters
     *
     * <p>The document may have missing parameters. Developers are advised to implement defensive
     * handling measures.
     */

    public GenericDocument getParameters() {
        return mParametersCached;
    }

    /**
     * Returns the expected certificate SHA-256 digests of the target package. Returns {@code null}
     * if no certificate digest checking is configured.
     *
     * @see Builder#getSha256Certificate()
     */

    public byte[] getSha256Certificate() {
        return mSha256Certificate;
    }

    /** Returns additional metadata relevant to this function execution request. */

    public Bundle getExtras() {
        return mExtras;
    }

    private ExecuteAppFunctionRequest(
            String targetPackageName,
            String functionIdentifier,
            GenericDocument document,
            Bundle extras,
            byte[] sha256Certificate) {
        mTargetPackageName = Objects.requireNonNull(targetPackageName);
        mFunctionIdentifier = Objects.requireNonNull(functionIdentifier);
        mParametersCached = Objects.requireNonNull(document);
        mParameters = mParametersCached.getDocumentParcel();
        mExtras = Objects.requireNonNull(extras);
        mSha256Certificate = sha256Certificate;
    }

    @Constructor
    ExecuteAppFunctionRequest(
            @Param(id = 1) String targetPackageName,
            @Param(id = 2) String functionIdentifier,
            @Param(id = 3) GenericDocumentParcel parameters,
            @Param(id = 4) Bundle extras,
            @Param(id = 5) byte[] sha256Certificate) {
        mTargetPackageName = Objects.requireNonNull(targetPackageName);
        mFunctionIdentifier = Objects.requireNonNull(functionIdentifier);
        mParameters = Objects.requireNonNull(parameters);
        mParametersCached = new GenericDocument(mParameters);
        mExtras = Objects.requireNonNull(extras);
        mSha256Certificate = sha256Certificate;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        ExecuteAppFunctionRequestCreator.writeToParcel(this, dest, flags);
    }

    /** The builder for creating {@link ExecuteAppFunctionRequest} instances. */

    public static final class Builder {
        private final String mPackageName;
        private final String mFunctionIdentifier;
        private GenericDocument mParameters = GenericDocument.EMPTY;
        private Bundle mExtras = Bundle.EMPTY;
        private byte[] mSha256Certificate;

        /**
         * Creates a new instance of this builder class.
         *
         * @param packageName The package name of the target app providing the app function to
         *     invoke.
         * @param functionIdentifier The identifier used by the {@link AppFunctionService} from the
         *     target app to uniquely identify the function to be invoked.
         */
        public Builder(String packageName, String functionIdentifier) {
            mPackageName = Objects.requireNonNull(packageName);
            mFunctionIdentifier = Objects.requireNonNull(functionIdentifier);
        }

        /**
         * Sets parameters for invoking the app function. Within this {@link GenericDocument}, the
         * property names are the names of the function parameters and the property values are the
         * values of those parameters. Defaults to an empty {@link GenericDocument} if not set.
         */

        public Builder setParameters(GenericDocument parameters) {
            mParameters = parameters;
            return this;
        }

        /**
         * Sets the expected certificate SHA-256 digests for the target package. Setting this to
         * {@code null} indicates that no certificate digest check will be performed.
         *
         * <p>SHA-256 certificate digests for a signed application can be retrieved with the <a
         * href="{@docRoot}studio/command-line/apksigner/">apksigner tool</a> that is part of the
         * Android SDK build tools. Use {@code apksigner verify --print-certs path/to/apk.apk} to
         * retrieve the SHA-256 certificate digest for the target application. Once retrieved, the
         * SHA-256 certificate digest should be converted to a {@code byte[]} by decoding it in
         * base16:
         *
         * <pre>
         * new android.content.pm.Signature(outputDigest).toByteArray();
         * </pre>
         */

        public Builder setSha256Certificate(byte[] sha256Certificate) {
            mSha256Certificate = sha256Certificate;
            return this;
        }

        /**
         * Sets the additional metadata relevant to this function execution request. Defaults to an
         * empty {@link Bundle} if not set.
         */

        public Builder setExtras(Bundle extras) {
            mExtras = extras;
            return this;
        }

        /** Constructs a new {@link ExecuteAppFunctionRequest} from the contents of this builder. */

        public ExecuteAppFunctionRequest build() {
            return new ExecuteAppFunctionRequest(
                    mPackageName, mFunctionIdentifier, mParameters, mExtras, mSha256Certificate);
        }
    }
}
