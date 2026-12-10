// Ported from AOSP platform/packages/modules/HealthFitness@37f52da6d15b framework/java/android/health/connect/exportimport/ExportImportDocumentProvider.java (Apache License 2.0); annotations removed.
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
package android.health.connect.exportimport;


import android.net.Uri;
import android.os.Parcel;
import android.os.Parcelable;

import java.util.Objects;

/**
 * Document provider that can be used with export/import.
 *
 * @hide
 */

public final class ExportImportDocumentProvider implements Parcelable {

    public static final Creator<ExportImportDocumentProvider> CREATOR =
            new Creator<>() {
                @Override
                public ExportImportDocumentProvider createFromParcel(Parcel in) {
                    return new ExportImportDocumentProvider(in);
                }

                @Override
                public ExportImportDocumentProvider[] newArray(int size) {
                    return new ExportImportDocumentProvider[size];
                }
            };

    private final String mTitle;
    private final String mSummary;
    private final int mIconResource;
    private final Uri mRootUri;
    private final String mAuthority;

    private ExportImportDocumentProvider(Parcel in) {
        mTitle = Objects.requireNonNull(in.readString());
        mSummary = Objects.requireNonNull(in.readString());
        mIconResource = in.readInt();
        mRootUri = Uri.parse(Objects.requireNonNull(in.readString()));
        mAuthority = Objects.requireNonNull(in.readString());
    }

    public ExportImportDocumentProvider(
            String title,
            String summary,
            int iconResource,
            Uri rootUri,
            String authority) {
        mTitle = title;
        mSummary = summary;
        mIconResource = iconResource;
        mRootUri = rootUri;
        mAuthority = authority;
    }

    /** Returns the title for the document provider (usually corresponds to the app name). */

    public String getTitle() {
        return mTitle;
    }

    /**
     * Returns the summary for the document provider (usually corresponds to the user's account
     * name).
     */

    public String getSummary() {
        return mSummary;
    }

    /**
     * Returns the icon resource ID for the document provider (usually corresponds to the app icon).
     */
    public int getIconResource() {
        return mIconResource;
    }

    /**
     * Returns the URI for the document provider. The URI can be passed to ACTION_CREATE_DOCUMENT or
     * ACTION_OPEN_DOCUMENT with DocumentsContract.EXTRA_INITIAL_URI.
     */

    public Uri getRootUri() {
        return mRootUri;
    }

    /** Returns the authority that can be used for loading the icon drawable. */

    public String getAuthority() {
        return mAuthority;
    }

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeString(mTitle);
        dest.writeString(mSummary);
        dest.writeInt(mIconResource);
        dest.writeString(mRootUri.toString());
        dest.writeString(mAuthority);
    }
}
