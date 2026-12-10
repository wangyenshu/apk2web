// Ported from AOSP platform/packages/modules/AppSearch@5776d8d321cc framework/java/android/app/appsearch/aidl/SearchSuggestionAidlRequest.java (Apache License 2.0); annotations removed.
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
import android.app.appsearch.SearchSuggestionSpec;
import android.app.appsearch.safeparcel.AbstractSafeParcelable;
import android.os.Parcel;
import android.os.Parcelable;
import android.os.UserHandle;

import java.util.Objects;

/**
 * Encapsulates a request to make a binder call to retrieve suggested search strings.
 *
 * @hide
 */
@SafeParcelable.Class(creator = "SearchSuggestionAidlRequestCreator")
public class SearchSuggestionAidlRequest extends AbstractSafeParcelable {

    public static final Parcelable.Creator<SearchSuggestionAidlRequest> CREATOR =
            new SearchSuggestionAidlRequestCreator();


    @Field(id = 1, getter = "getCallerAttributionSource")
    private final AppSearchAttributionSource mCallerAttributionSource;


    @Field(id = 2, getter = "getDatabaseName")
    private final String mDatabaseName;


    @Field(id = 3, getter = "getSuggestionQueryExpression")
    private final String mSuggestionQueryExpression;


    @Field(id = 4, getter = "getSearchSuggestionSpec")
    private final SearchSuggestionSpec mSearchSuggestionSpec;


    @Field(id = 5, getter = "getUserHandle")
    private final UserHandle mUserHandle;

    @Field(id = 6, getter = "getBinderCallStartTimeMillis")

    private final long mBinderCallStartTimeMillis;

    /**
     * Retrieves suggested Strings that could be used as {@code queryExpression} in search API.
     *
     * @param callerAttributionSource The permission identity of the package to suggest over.
     * @param databaseName The databaseName this suggest is for.
     * @param suggestionQueryExpression the non empty query string to search suggestions
     * @param searchSuggestionSpec SearchSuggestionSpec describing what to suggest
     * @param userHandle Handle of the calling user
     * @param binderCallStartTimeMillis start timestamp of binder call in Millis
     */
    @Constructor
    public SearchSuggestionAidlRequest(
            @Param(id = 1) AppSearchAttributionSource callerAttributionSource,
            @Param(id = 2) String databaseName,
            @Param(id = 3) String suggestionQueryExpression,
            @Param(id = 4) SearchSuggestionSpec searchSuggestionSpec,
            @Param(id = 5) UserHandle userHandle,
            @Param(id = 6) long binderCallStartTimeMillis) {
        mCallerAttributionSource = Objects.requireNonNull(callerAttributionSource);
        mDatabaseName = Objects.requireNonNull(databaseName);
        mSuggestionQueryExpression = Objects.requireNonNull(suggestionQueryExpression);
        mSearchSuggestionSpec = Objects.requireNonNull(searchSuggestionSpec);
        mUserHandle = Objects.requireNonNull(userHandle);
        mBinderCallStartTimeMillis = binderCallStartTimeMillis;
    }


    public AppSearchAttributionSource getCallerAttributionSource() {
        return mCallerAttributionSource;
    }


    public String getDatabaseName() {
        return mDatabaseName;
    }


    public String getSuggestionQueryExpression() {
        return mSuggestionQueryExpression;
    }


    public SearchSuggestionSpec getSearchSuggestionSpec() {
        return mSearchSuggestionSpec;
    }


    public UserHandle getUserHandle() {
        return mUserHandle;
    }


    public long getBinderCallStartTimeMillis() {
        return mBinderCallStartTimeMillis;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        SearchSuggestionAidlRequestCreator.writeToParcel(this, dest, flags);
    }
}
