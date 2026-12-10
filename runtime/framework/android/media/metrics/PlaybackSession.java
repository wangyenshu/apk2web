// Ported from AOSP platform/frameworks/base@cc8bb19595c6 media/java/android/media/metrics/PlaybackSession.java (Apache License 2.0); annotations removed. NonNull validations are Objects.requireNonNull.
/*
 * Copyright (C) 2020 The Android Open Source Project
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



import java.util.Objects;

/**
 * An instance of this class represents a session of media playback used to report playback
 * metrics and events.
 *
 * Create a new instance using {@link MediaMetricsManager#createPlaybackSession}.
 */
public final class PlaybackSession implements AutoCloseable {
    private final String mId;
    private final MediaMetricsManager mManager;
    private final LogSessionId mLogSessionId;
    private boolean mClosed = false;

    /**
     * Creates a new PlaybackSession.
     *
     * @hide
     */
    public PlaybackSession(String id, MediaMetricsManager manager) {
        mId = id;
        mManager = manager;
        java.util.Objects.requireNonNull(mId);
        java.util.Objects.requireNonNull(mManager);
        mLogSessionId = new LogSessionId(mId);
    }

    /**
     * Reports playback metrics.
     */
    public void reportPlaybackMetrics(PlaybackMetrics metrics) {
        mManager.reportPlaybackMetrics(mId, metrics);
    }

    /**
     * Reports error event.
     */
    public void reportPlaybackErrorEvent(PlaybackErrorEvent event) {
        mManager.reportPlaybackErrorEvent(mId, event);
    }

    /**
     * Reports network event.
     */
    public void reportNetworkEvent(NetworkEvent event) {
        mManager.reportNetworkEvent(mId, event);
    }

    /**
     * Reports playback state event.
     */
    public void reportPlaybackStateEvent(PlaybackStateEvent event) {
        mManager.reportPlaybackStateEvent(mId, event);
    }

    /**
     * Reports track change event.
     */
    public void reportTrackChangeEvent(TrackChangeEvent event) {
        mManager.reportTrackChangeEvent(mId, event);
    }

    /**
     * A session ID is used to identify a unique playback and to tie together lower-level
     * playback components.
     *
     * Associate this session with a {@link MediaCodec} by passing the ID into
     * {@link MediaFormat} through {@link MediaFormat#LOG_SESSION_ID} when
     * creating the {@link MediaCodec}.
     *
     * Associate this session with an {@link AudioTrack} by calling
     * {@link AudioTrack#setLogSessionId}.
     *
     * Associate this session with {@link MediaDrm} and {@link MediaCrypto} by calling
     * {@link MediaDrm#getPlaybackComponent} and then calling
     * {@link PlaybackComponent#setLogSessionId}.
     */
    public LogSessionId getSessionId() {
        return mLogSessionId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        PlaybackSession that = (PlaybackSession) o;
        return Objects.equals(mId, that.mId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(mId);
    }

    @Override
    public void close() {
        mClosed = true;
        mManager.releaseSessionId(mLogSessionId.getStringId());
    }
}
