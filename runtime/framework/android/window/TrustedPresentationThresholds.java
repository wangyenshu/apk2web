// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/android/window/TrustedPresentationThresholds.java (Apache License 2.0); annotations removed.
/*
 * Copyright 2023 The Android Open Source Project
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

package android.window;

import android.os.Parcel;
import android.os.Parcelable;



import java.util.Objects;

/**
 * Threshold values that are sent with
 * {@link android.view.WindowManager#registerTrustedPresentationListener(IBinder,
 * TrustedPresentationThresholds, Executor, Consumer)}
 */

public final class TrustedPresentationThresholds implements Parcelable {
    /**
     * The min alpha the Window is required to have to be considered inside the
     * threshold.
     */

    private final float mMinAlpha;

    /**
     * The min fraction of the Window that was presented to the user to be considered
     * inside the threshold.
     */

    private final float mMinFractionRendered;

    /**
     * The time in milliseconds required for the Window to be in the threshold.
     */

    private final int mStabilityRequirementMs;

    /**
     * The min alpha the Window is required to have to be considered inside the
     * threshold.
     */

    public float getMinAlpha() {
        return mMinAlpha;
    }

    /**
     * The min fraction of the Window that was presented to the user to be considered
     * inside the threshold.
     */

    public float getMinFractionRendered() {
        return mMinFractionRendered;
    }

    /**
     * The time in milliseconds required for the Window to be in the threshold.
     */

    public int getStabilityRequirementMillis() {
        return mStabilityRequirementMs;
    }

    private void checkValid() {
        if (mMinAlpha <= 0 || mMinFractionRendered <= 0 || mStabilityRequirementMs < 1) {
            throw new IllegalArgumentException(
                    "TrustedPresentationThresholds values are invalid");
        }
    }

    /**
     * Creates a new TrustedPresentationThresholds.
     *
     * @param minAlpha               The min alpha the Window is required to
     *                               have to be considered inside the
     *                               threshold.
     * @param minFractionRendered    The min fraction of the Window that was presented
     *                               to the user to be considered
     *                               inside the threshold.
     * @param stabilityRequirementMs The time in milliseconds required for the
     *                               Window to be in the threshold.
     */

    public TrustedPresentationThresholds(
            float minAlpha,
            float minFractionRendered,
            int stabilityRequirementMs) {
        this.mMinAlpha = minAlpha;
        this.mMinFractionRendered = minFractionRendered;
        this.mStabilityRequirementMs = stabilityRequirementMs;
        checkValid();
    }

    @Override

    public String toString() {
        return "TrustedPresentationThresholds { "
                + "minAlpha = " + mMinAlpha + ", "
                + "minFractionRendered = " + mMinFractionRendered + ", "
                + "stabilityRequirementMs = " + mStabilityRequirementMs
                + " }";
    }

    @Override

    public void writeToParcel(Parcel dest, int flags) {
        dest.writeFloat(mMinAlpha);
        dest.writeFloat(mMinFractionRendered);
        dest.writeInt(mStabilityRequirementMs);
    }

    @Override

    public int describeContents() {
        return 0;
    }


    @Override

    public int hashCode() {
        return Objects.hash(mMinAlpha, mMinFractionRendered, mStabilityRequirementMs);
    }

    @Override

    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof TrustedPresentationThresholds that)) {
            return false;
        }
        return mMinAlpha == that.mMinAlpha
                && mMinFractionRendered == that.mMinFractionRendered
                && mStabilityRequirementMs == that.mStabilityRequirementMs;
    }

    /**
     * @hide
     */
    TrustedPresentationThresholds(Parcel in) {
        mMinAlpha = in.readFloat();
        mMinFractionRendered = in.readFloat();
        mStabilityRequirementMs = in.readInt();

        checkValid();
    }


    public static final Creator<TrustedPresentationThresholds> CREATOR =
            new Creator<TrustedPresentationThresholds>() {
                @Override

                public TrustedPresentationThresholds[] newArray(int size) {
                    return new TrustedPresentationThresholds[size];
                }

                @Override

                public TrustedPresentationThresholds createFromParcel(Parcel in) {
                    return new TrustedPresentationThresholds(in);
                }
            };
}
