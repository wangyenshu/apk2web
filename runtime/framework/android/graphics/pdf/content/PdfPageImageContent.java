// Ported from AOSP platform/packages/providers/MediaProvider@1dd3a03eae6d pdf/framework/java/android/graphics/pdf/content/PdfPageImageContent.java (Apache License 2.0); annotations removed.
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

package android.graphics.pdf.content;

import android.graphics.pdf.utils.Preconditions;
import android.os.Parcel;
import android.os.Parcelable;

/**
 * <p>
 * Represents the content associated with an image type in a page of a PDF document.
 */

public final class PdfPageImageContent implements Parcelable {

    public static final Creator<PdfPageImageContent> CREATOR = new Creator<PdfPageImageContent>() {
        @Override
        public PdfPageImageContent createFromParcel(Parcel in) {
            return new PdfPageImageContent(in);
        }

        @Override
        public PdfPageImageContent[] newArray(int size) {
            return new PdfPageImageContent[size];
        }
    };
    private final String mAltText;

    /**
     * Creates a new instance of {@link PdfPageImageContent} using the alternate text of the image
     * on the page.
     *
     * @param altText Alternate text for the image.
     * @throws NullPointerException If the alternate text is null.
     */
    public PdfPageImageContent(String altText) {
        Preconditions.checkNotNull(altText, "Alternate text cannot be null");
        this.mAltText = altText;
    }

    private PdfPageImageContent(Parcel in) {
        mAltText = in.readString();
    }

    /**
     * Gets the alternate text associated with the image represented by this instance. If there
     * is no such text associated with the image, the method will return an empty string.
     *
     * @return the alternate text of the image.
     */

    public String getAltText() {
        return mAltText;
    }

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeString(mAltText);
    }
}
