// Ported from AOSP platform/frameworks/base@cc8bb19595c6 media/java/android/media/tv/TsResponse.java (Apache License 2.0); annotations removed.
/*
 * Copyright (C) 2021 The Android Open Source Project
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

package android.media.tv;

import android.os.Parcel;
import android.os.Parcelable;

/**
 * A response for TS (transport stream) from broadcast signal.
 */
public final class TsResponse extends BroadcastInfoResponse implements Parcelable {
    private static final int RESPONSE_TYPE =
            TvInputManager.BROADCAST_INFO_TYPE_TS;

    public static final Parcelable.Creator<TsResponse> CREATOR =
            new Parcelable.Creator<TsResponse>() {
                @Override
                public TsResponse createFromParcel(Parcel source) {
                    source.readInt();
                    return createFromParcelBody(source);
                }

                @Override
                public TsResponse[] newArray(int size) {
                    return new TsResponse[size];
                }
            };

    private final String mSharedFilterToken;

    static TsResponse createFromParcelBody(Parcel in) {
        return new TsResponse(in);
    }

    public TsResponse(int requestId, int sequence, int responseResult,
            String sharedFilterToken) {
        super(RESPONSE_TYPE, requestId, sequence, responseResult);
        this.mSharedFilterToken = sharedFilterToken;
    }

    TsResponse(Parcel source) {
        super(RESPONSE_TYPE, source);
        mSharedFilterToken = source.readString();
    }

    /**
     * Gets a token of SharedFilter.
     *
     * <p>The token can be used to retrieve the transport stream from the filter.
     */

    public String getSharedFilterToken() {
        return mSharedFilterToken;
    }

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        super.writeToParcel(dest, flags);
        dest.writeString(mSharedFilterToken);
    }
}
