// Ported from AOSP platform/packages/modules/AppSearch@5776d8d321cc framework/java/android/app/appsearch/aidl/RegisterObserverCallbackAidlRequest.java (Apache License 2.0); annotations removed.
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
import android.app.appsearch.observer.ObserverSpec;
import android.app.appsearch.safeparcel.AbstractSafeParcelable;
import android.os.Parcel;
import android.os.Parcelable;
import android.os.UserHandle;

import java.util.Objects;

/**
 * Encapsulates a request to make a binder call to add an observer monitor changes in the database.
 *
 * @hide
 */
@SafeParcelable.Class(creator = "RegisterObserverCallbackAidlRequestCreator")
public class RegisterObserverCallbackAidlRequest extends AbstractSafeParcelable {

    public static final Parcelable.Creator<RegisterObserverCallbackAidlRequest> CREATOR =
            new RegisterObserverCallbackAidlRequestCreator();


    @Field(id = 1, getter = "getCallerAttributionSource")
    private final AppSearchAttributionSource mCallerAttributionSource;


    @Field(id = 2, getter = "getTargetPackageName")
    private final String mTargetPackageName;


    @Field(id = 3, getter = "getObserverSpec")
    private final ObserverSpec mObserverSpec;


    @Field(id = 4, getter = "getUserHandle")
    private final UserHandle mUserHandle;

    @Field(id = 5, getter = "getBinderCallStartTimeMillis")

    private final long mBinderCallStartTimeMillis;

    /**
     * Creates and initializes AppSearchImpl for the calling app.
     *
     * @param callerAttributionSource The permission identity of the package which is registering an
     *     observer.
     * @param targetPackageName Package whose changes to monitor
     * @param observerSpec ObserverSpec showing what types of changes to listen for
     * @param userHandle Handle of the calling user
     * @param binderCallStartTimeMillis start timestamp of binder call in Millis
     */
    @Constructor
    public RegisterObserverCallbackAidlRequest(
            @Param(id = 1) AppSearchAttributionSource callerAttributionSource,
            @Param(id = 2) String targetPackageName,
            @Param(id = 3) ObserverSpec observerSpec,
            @Param(id = 4) UserHandle userHandle,
            @Param(id = 5) long binderCallStartTimeMillis) {
        mCallerAttributionSource = Objects.requireNonNull(callerAttributionSource);
        mTargetPackageName = Objects.requireNonNull(targetPackageName);
        mObserverSpec = Objects.requireNonNull(observerSpec);
        mUserHandle = Objects.requireNonNull(userHandle);
        mBinderCallStartTimeMillis = binderCallStartTimeMillis;
    }


    public AppSearchAttributionSource getCallerAttributionSource() {
        return mCallerAttributionSource;
    }


    public String getTargetPackageName() {
        return mTargetPackageName;
    }


    public ObserverSpec getObserverSpec() {
        return mObserverSpec;
    }


    public UserHandle getUserHandle() {
        return mUserHandle;
    }


    public long getBinderCallStartTimeMillis() {
        return mBinderCallStartTimeMillis;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        RegisterObserverCallbackAidlRequestCreator.writeToParcel(this, dest, flags);
    }
}
