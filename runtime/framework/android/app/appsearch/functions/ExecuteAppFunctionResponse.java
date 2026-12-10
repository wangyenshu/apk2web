// Ported from AOSP platform/packages/modules/AppSearch@5776d8d321cc framework/java/android/app/appsearch/functions/ExecuteAppFunctionResponse.java (Apache License 2.0); annotations removed.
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
 * Represents a response of an execution of an app function.
 *
 * @see AppFunctionManager#executeAppFunction(ExecuteAppFunctionRequest, Executor, Consumer)
 */
@SafeParcelable.Class(creator = "ExecuteAppFunctionResponseCreator")

public final class ExecuteAppFunctionResponse extends AbstractSafeParcelable {
    /**
     * The name of the property that stores the result within the result {@link GenericDocument}.
     *
     * @see #getResult().
     */
    public static final String PROPERTY_RESULT = "result";


    public static final Parcelable.Creator<ExecuteAppFunctionResponse> CREATOR =
            new ExecuteAppFunctionResponseCreator();

    @Field(id = 1)

    final GenericDocumentParcel mResult;

    @Field(id = 2, getter = "getExtras")

    private final Bundle mExtras;

    private final GenericDocument mResultCached;

    @Constructor
    ExecuteAppFunctionResponse(
            @Param(id = 1) GenericDocumentParcel result,
            @Param(id = 2) Bundle extras) {
        mResult = Objects.requireNonNull(result);
        mResultCached = new GenericDocument(mResult);
        mExtras = extras;
    }

    private ExecuteAppFunctionResponse(GenericDocument result, Bundle extras) {
        mResultCached = Objects.requireNonNull(result);
        mResult = mResultCached.getDocumentParcel();
        mExtras = Objects.requireNonNull(extras);
    }

    /**
     * Returns the return value of the executed function. An empty document indicates that the
     * function does not produce a return value.
     */

    public GenericDocument getResult() {
        return mResultCached;
    }

    /** Returns the additional metadata data relevant to this function execution response. */

    public Bundle getExtras() {
        return mExtras;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        ExecuteAppFunctionResponseCreator.writeToParcel(this, dest, flags);
    }

    /** The builder for creating {@link ExecuteAppFunctionResponse} instances. */

    public static final class Builder {
        private GenericDocument mResult = GenericDocument.EMPTY;
        private Bundle mExtras = Bundle.EMPTY;

        /**
         * Sets the result of the app function execution. The result is stored within a {@link
         * GenericDocument} under the property name {@link #PROPERTY_RESULT}. An empty {@link
         * GenericDocument} indicates that the function does not produce a return value. Defaults to
         * an empty {@link GenericDocument} if not set.
         */

        public Builder setResult(GenericDocument result) {
            mResult = result;
            return this;
        }

        /**
         * Sets the additional metadata relevant to this function execution response. Defaults to
         * {@link Bundle#EMPTY} if not set.
         */

        public Builder setExtras(Bundle extras) {
            mExtras = extras;
            return this;
        }

        /**
         * Constructs a new {@link ExecuteAppFunctionResponse} from the contents of this builder.
         */

        public ExecuteAppFunctionResponse build() {
            return new ExecuteAppFunctionResponse(mResult, mExtras);
        }
    }
}
