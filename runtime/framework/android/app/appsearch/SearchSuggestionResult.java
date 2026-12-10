// Ported from AOSP platform/packages/modules/AppSearch@5776d8d321cc framework/java/external/android/app/appsearch/SearchSuggestionResult.java (Apache License 2.0); annotations removed.
/*
 * Copyright 2022 The Android Open Source Project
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

package android.app.appsearch;

import android.app.appsearch.safeparcel.SafeParcelable;
import android.app.appsearch.safeparcel.AbstractSafeParcelable;
import android.os.Parcel;
import android.os.Parcelable;

import com.android.internal.util.Preconditions;

import java.util.Objects;

/** The result class of the {@link AppSearchSession#searchSuggestion}. */
@SafeParcelable.Class(creator = "SearchSuggestionResultCreator")
@SuppressWarnings("HiddenSuperclass")
public final class SearchSuggestionResult extends AbstractSafeParcelable {



    public static final Parcelable.Creator<SearchSuggestionResult> CREATOR =
            new SearchSuggestionResultCreator();

    @Field(id = 1, getter = "getSuggestedResult")
    private final String mSuggestedResult;

    private Integer mHashCode;

    @Constructor
    SearchSuggestionResult(@Param(id = 1) String suggestedResult) {
        mSuggestedResult = Objects.requireNonNull(suggestedResult);
    }

    /**
     * Returns the suggested result that could be used as query expression in the {@link
     * AppSearchSession#search}.
     *
     * <p>The suggested result will never be empty.
     *
     * <p>The suggested result only contains lowercase or special characters.
     */

    public String getSuggestedResult() {
        return mSuggestedResult;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof SearchSuggestionResult)) {
            return false;
        }
        SearchSuggestionResult otherResult = (SearchSuggestionResult) other;
        return mSuggestedResult.equals(otherResult.mSuggestedResult);
    }

    @Override
    public int hashCode() {
        if (mHashCode == null) {
            mHashCode = mSuggestedResult.hashCode();
        }
        return mHashCode;
    }

    /** The Builder class of {@link SearchSuggestionResult}. */
    public static final class Builder {
        private String mSuggestedResult = "";

        /**
         * Sets the suggested result that could be used as query expression in the {@link
         * AppSearchSession#search}.
         *
         * <p>The suggested result should only contain lowercase or special characters.
         */


        public Builder setSuggestedResult(String suggestedResult) {
            Objects.requireNonNull(suggestedResult);
            Preconditions.checkStringNotEmpty(suggestedResult);
            mSuggestedResult = suggestedResult;
            return this;
        }

        /** Build a {@link SearchSuggestionResult} object */

        public SearchSuggestionResult build() {
            return new SearchSuggestionResult(mSuggestedResult);
        }
    }


    @Override
    public void writeToParcel(Parcel dest, int flags) {
        SearchSuggestionResultCreator.writeToParcel(this, dest, flags);
    }
}
