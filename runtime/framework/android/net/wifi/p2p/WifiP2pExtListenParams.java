// Ported from AOSP platform/packages/modules/Wifi@63706364976a framework/java/android/net/wifi/p2p/WifiP2pExtListenParams.java (Apache License 2.0); annotations removed.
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

package android.net.wifi.p2p;

import android.net.wifi.OuiKeyedData;
import android.net.wifi.ParcelUtil;
import android.os.Build;
import android.os.Parcel;
import android.os.Parcelable;

import com.android.modules.utils.build.SdkLevel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A class representing Wi-Fi P2P extended listen parameters.
 * @hide
 */


public final class WifiP2pExtListenParams implements Parcelable {
    /** List of {@link OuiKeyedData} providing vendor-specific configuration data. */
    private List<OuiKeyedData> mVendorData;

    private WifiP2pExtListenParams(List<OuiKeyedData> vendorData) {
        mVendorData = new ArrayList<>(vendorData);
    }

    /**
     * Get the vendor-provided configuration data, if it exists. See {@link
     * Builder#setVendorData(List)}
     *
     * @return Vendor configuration data, or empty list if it does not exist.
     */



    public List<OuiKeyedData> getVendorData() {
        if (!SdkLevel.isAtLeastV()) {
            throw new UnsupportedOperationException();
        }
        return mVendorData;
    }


    @Override
    public String toString() {
        StringBuffer sbuf = new StringBuffer();
        sbuf.append("\n vendorData: ").append(mVendorData);
        return sbuf.toString();
    }


    @Override
    public int describeContents() {
        return 0;
    }


    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeList(mVendorData);
    }

    /** @hide */
    WifiP2pExtListenParams(Parcel in) {
        this.mVendorData = ParcelUtil.readOuiKeyedDataList(in);
    }



    public static final Creator<WifiP2pExtListenParams> CREATOR =
            new Creator<WifiP2pExtListenParams>() {
                public WifiP2pExtListenParams createFromParcel(Parcel in) {
                    return new WifiP2pExtListenParams(in);
                }

                public WifiP2pExtListenParams[] newArray(int size) {
                    return new WifiP2pExtListenParams[size];
                }
            };

    /**
     * Builder for {@link WifiP2pExtListenParams}.
     */

    public static final class Builder {
        private List<OuiKeyedData> mVendorData = Collections.emptyList();

        /**
         * Constructor for {@link Builder}.
         */

        public Builder() {
        }

        /**
         * Set additional vendor-provided configuration data.
         *
         * @param vendorData List of {@link android.net.wifi.OuiKeyedData} containing the
         *                   vendor-provided configuration data. Note that multiple elements with
         *                   the same OUI are allowed.
         * @return Builder for chaining.
         */



        public Builder setVendorData(List<OuiKeyedData> vendorData) {
            if (!SdkLevel.isAtLeastV()) {
                throw new UnsupportedOperationException();
            }
            if (vendorData == null) {
                throw new IllegalArgumentException("setVendorData received a null value");
            }
            mVendorData = vendorData;
            return this;
        }

        /**
         * Construct a WifiP2pExtListenParams object with the specified parameters.
         */


        public WifiP2pExtListenParams build() {
            return new WifiP2pExtListenParams(mVendorData);
        }
    }
}
