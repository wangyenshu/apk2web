// Ported from AOSP platform/frameworks/base@cc8bb19595c6 media/java/android/media/metrics/BundleSession.java (Apache License 2.0); annotations removed. NonNull validations are Objects.requireNonNull.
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

package android.media.metrics;

import android.os.PersistableBundle;


import java.util.Objects;

/**
 * An instances of this class represents a session with data stored in a bundle.
 */
public final class BundleSession implements AutoCloseable {
    private final String mId;
    private final MediaMetricsManager mManager;
    private final LogSessionId mLogSessionId;

    /**
     * A key describing the statsd atom into which to place this bundle's other contents.
     * The associated value is an integer.
     *
     * @see #reportBundleMetrics
     */

    public static final String KEY_STATSD_ATOM = "bundlesession-statsd-atom";

    /** @hide */
    public BundleSession(String id, MediaMetricsManager manager) {
        mId = id;
        mManager = manager;
        java.util.Objects.requireNonNull(mId);
        java.util.Objects.requireNonNull(mManager);
        mLogSessionId = new LogSessionId(mId);
    }

    /**
     * Reports metrics via bundle.
     *
     * The key {@link #KEY_STATSD_ATOM} references an integer value that
     * indicates the statsd atom for the data in this bundle. Other keys
     * and their types are defined on a per-atom basis.
     *
     */
    public void reportBundleMetrics(PersistableBundle metrics) {
        mManager.reportBundleMetrics(mId, metrics);
    }

    public LogSessionId getSessionId() {
        return mLogSessionId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        BundleSession that = (BundleSession) o;
        return Objects.equals(mId, that.mId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(mId);
    }

    @Override
    public void close() {
        mManager.releaseSessionId(mLogSessionId.getStringId());
    }
}
