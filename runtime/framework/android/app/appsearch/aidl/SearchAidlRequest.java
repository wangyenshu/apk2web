// Ported from AOSP platform/packages/modules/AppSearch@5776d8d321cc framework/java/android/app/appsearch/aidl/SearchAidlRequest.java (Apache License 2.0); annotations removed.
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

package android.app.appsearch.aidl;

import android.app.appsearch.safeparcel.SafeParcelable;
import android.app.appsearch.SearchSpec;
import android.app.appsearch.safeparcel.AbstractSafeParcelable;
import android.os.Parcel;
import android.os.Parcelable;
import android.os.UserHandle;

import java.util.Objects;

/**
 * Encapsulates a request to make a binder call to search for documents based on given
 * specifications.
 *
 * @hide
 */
@SafeParcelable.Class(creator = "SearchAidlRequestCreator")
public class SearchAidlRequest extends AbstractSafeParcelable {

    public static final Parcelable.Creator<SearchAidlRequest> CREATOR =
            new SearchAidlRequestCreator();


    @Field(id = 1, getter = "getCallerAttributionSource")
    private final AppSearchAttributionSource mCallerAttributionSource;


    @Field(id = 2, getter = "getDatabaseName")
    private final String mDatabaseName;


    @Field(id = 3, getter = "getSearchExpression")
    private final String mSearchExpression;


    @Field(id = 4, getter = "getSearchSpec")
    private final SearchSpec mSearchSpec;


    @Field(id = 5, getter = "getUserHandle")
    private final UserHandle mUserHandle;

    @Field(id = 6, getter = "getBinderCallStartTimeMillis")

    private final long mBinderCallStartTimeMillis;

    /**
     * Searches a document based on a given specifications.
     *
     * @param callerAttributionSource The permission identity of the package to search over.
     * @param databaseName The databaseName this search is for.
     * @param searchExpression String to search for
     * @param searchSpec SearchSpec
     * @param userHandle Handle of the calling user
     * @param binderCallStartTimeMillis start timestamp of binder call in Millis
     */
    @Constructor
    public SearchAidlRequest(
            @Param(id = 1) AppSearchAttributionSource callerAttributionSource,
            @Param(id = 2) String databaseName,
            @Param(id = 3) String searchExpression,
            @Param(id = 4) SearchSpec searchSpec,
            @Param(id = 5) UserHandle userHandle,
            @Param(id = 6) long binderCallStartTimeMillis) {
        mCallerAttributionSource = Objects.requireNonNull(callerAttributionSource);
        mDatabaseName = Objects.requireNonNull(databaseName);
        mSearchExpression = Objects.requireNonNull(searchExpression);
        mSearchSpec = Objects.requireNonNull(searchSpec);
        mUserHandle = Objects.requireNonNull(userHandle);
        mBinderCallStartTimeMillis = binderCallStartTimeMillis;
    }


    public AppSearchAttributionSource getCallerAttributionSource() {
        return mCallerAttributionSource;
    }


    public String getDatabaseName() {
        return mDatabaseName;
    }


    public String getSearchExpression() {
        return mSearchExpression;
    }


    public SearchSpec getSearchSpec() {
        return mSearchSpec;
    }


    public UserHandle getUserHandle() {
        return mUserHandle;
    }


    public long getBinderCallStartTimeMillis() {
        return mBinderCallStartTimeMillis;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        SearchAidlRequestCreator.writeToParcel(this, dest, flags);
    }
}
