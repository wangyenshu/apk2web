// Ported from AOSP platform/frameworks/base@cc8bb19595c6 media/java/android/media/MediaSync.java (Apache License 2.0); annotations removed.
/*
 * Copyright (C) 2015 The Android Open Source Project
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

package android.media;

import android.media.AudioTrack;
import android.media.PlaybackParams;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.util.Log;
import android.view.Surface;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.nio.ByteBuffer;
import java.util.concurrent.TimeUnit;
import java.util.LinkedList;
import java.util.List;

/**
 * MediaSync class can be used to synchronously play audio and video streams.
 * It can be used to play audio-only or video-only stream, too.
 *
 * <p>MediaSync is generally used like this:
 * <pre>
 * MediaSync sync = new MediaSync();
 * sync.setSurface(surface);
 * Surface inputSurface = sync.createInputSurface();
 * ...
 * // MediaCodec videoDecoder = ...;
 * videoDecoder.configure(format, inputSurface, ...);
 * ...
 * sync.setAudioTrack(audioTrack);
 * sync.setCallback(new MediaSync.Callback() {
 *     {@literal @Override}
 *     public void onAudioBufferConsumed(MediaSync sync, ByteBuffer audioBuffer, int bufferId) {
 *         ...
 *     }
 * }, null);
 * // This needs to be done since sync is paused on creation.
 * sync.setPlaybackParams(new PlaybackParams().setSpeed(1.f));
 *
 * for (;;) {
 *   ...
 *   // send video frames to surface for rendering, e.g., call
 *   // videoDecoder.releaseOutputBuffer(videoOutputBufferIx, videoPresentationTimeNs);
 *   // More details are available as below.
 *   ...
 *   sync.queueAudio(audioByteBuffer, bufferId, audioPresentationTimeUs); // non-blocking.
 *   // The audioByteBuffer and bufferId will be returned via callback.
 *   // More details are available as below.
 *   ...
 *     ...
 * }
 * sync.setPlaybackParams(new PlaybackParams().setSpeed(0.f));
 * sync.release();
 * sync = null;
 *
 * // The following code snippet illustrates how video/audio raw frames are created by
 * // MediaCodec's, how they are fed to MediaSync and how they are returned by MediaSync.
 * // This is the callback from MediaCodec.
 * onOutputBufferAvailable(MediaCodec codec, int bufferId, BufferInfo info) {
 *     // ...
 *     if (codec == videoDecoder) {
 *         // surface timestamp must contain media presentation time in nanoseconds.
 *         codec.releaseOutputBuffer(bufferId, 1000 * info.presentationTime);
 *     } else {
 *         ByteBuffer audioByteBuffer = codec.getOutputBuffer(bufferId);
 *         sync.queueAudio(audioByteBuffer, bufferId, info.presentationTime);
 *     }
 *     // ...
 * }
 *
 * // This is the callback from MediaSync.
 * onAudioBufferConsumed(MediaSync sync, ByteBuffer buffer, int bufferId) {
 *     // ...
 *     audioDecoder.releaseBuffer(bufferId, false);
 *     // ...
 * }
 *
 * </pre>
 *
 * The client needs to configure corresponding sink by setting the Surface and/or AudioTrack
 * based on the stream type it will play.
 * <p>
 * For video, the client needs to call {@link #createInputSurface} to obtain a surface on
 * which it will render video frames.
 * <p>
 * For audio, the client needs to set up audio track correctly, e.g., using {@link
 * AudioTrack#MODE_STREAM}. The audio buffers are sent to MediaSync directly via {@link
 * #queueAudio}, and are returned to the client via {@link Callback#onAudioBufferConsumed}
 * asynchronously. The client should not modify an audio buffer till it's returned.
 * <p>
 * The client can optionally pre-fill audio/video buffers by setting playback rate to 0.0,
 * and then feed audio/video buffers to corresponding components. This can reduce possible
 * initial underrun.
 * <p>
 */
public final class MediaSync {
    /**
     * MediaSync callback interface. Used to notify the user asynchronously
     * of various MediaSync events.
     */
    public static abstract class Callback {
        /**
         * Called when returning an audio buffer which has been consumed.
         *
         * @param sync The MediaSync object.
         * @param audioBuffer The returned audio buffer.
         * @param bufferId The ID associated with audioBuffer as passed into
         *     {@link MediaSync#queueAudio}.
         */
        public abstract void onAudioBufferConsumed(
                MediaSync sync, ByteBuffer audioBuffer, int bufferId);
    }

    /** Audio track failed.
     * @see android.media.MediaSync.OnErrorListener
     */
    public static final int MEDIASYNC_ERROR_AUDIOTRACK_FAIL = 1;

    /** The surface failed to handle video buffers.
     * @see android.media.MediaSync.OnErrorListener
     */
    public static final int MEDIASYNC_ERROR_SURFACE_FAIL = 2;

    /**
     * Interface definition of a callback to be invoked when there
     * has been an error during an asynchronous operation (other errors
     * will throw exceptions at method call time).
     */
    public interface OnErrorListener {
        /**
         * Called to indicate an error.
         *
         * @param sync The MediaSync the error pertains to
         * @param what The type of error that has occurred:
         * <ul>
         * <li>{@link #MEDIASYNC_ERROR_AUDIOTRACK_FAIL}
         * <li>{@link #MEDIASYNC_ERROR_SURFACE_FAIL}
         * </ul>
         * @param extra an extra code, specific to the error. Typically
         * implementation dependent.
         */
        void onError(MediaSync sync, int what, int extra);
    }

    private static final String TAG = "MediaSync";

    private static final int EVENT_CALLBACK = 1;
    private static final int EVENT_SET_CALLBACK = 2;

    private static final int CB_RETURN_AUDIO_BUFFER = 1;

    private static class AudioBuffer {
        public ByteBuffer mByteBuffer;
        public int mBufferIndex;
        long mPresentationTimeUs;

        public AudioBuffer(ByteBuffer byteBuffer, int bufferId,
                           long presentationTimeUs) {
            mByteBuffer = byteBuffer;
            mBufferIndex = bufferId;
            mPresentationTimeUs = presentationTimeUs;
        }
    }

    private final Object mCallbackLock = new Object();
    private Handler mCallbackHandler = null;
    private MediaSync.Callback mCallback = null;

    private final Object mOnErrorListenerLock = new Object();
    private Handler mOnErrorListenerHandler = null;
    private MediaSync.OnErrorListener mOnErrorListener = null;

    private Thread mAudioThread = null;
    // Created on mAudioThread when mAudioThread is started. When used on user thread, they should
    // be guarded by checking mAudioThread.
    private Handler mAudioHandler = null;
    private Looper mAudioLooper = null;

    private final Object mAudioLock = new Object();
    private AudioTrack mAudioTrack = null;
    private List<AudioBuffer> mAudioBuffers = new LinkedList<AudioBuffer>();
    // this is only used for paused/running decisions, so it is not affected by clock drift
    private float mPlaybackRate = 0.0f;

    private long mNativeContext;

    /**
     * Class constructor. On creation, MediaSync is paused, i.e., playback rate is 0.0f.
     */
    public MediaSync() {
        native_setup();
    }


    @Override
    protected void finalize() {
        native_finalize();
    }


    /**
     * Make sure you call this when you're done to free up any opened
     * component instance instead of relying on the garbage collector
     * to do this for you at some point in the future.
     */
    public final void release() {
        returnAudioBuffers();
        if (mAudioThread != null) {
            if (mAudioLooper != null) {
                mAudioLooper.quit();
            }
        }
        setCallback(null, null);
        native_release();
    }


    /**
     * Sets an asynchronous callback for actionable MediaSync events.
     * <p>
     * This method can be called multiple times to update a previously set callback. If the
     * handler is changed, undelivered notifications scheduled for the old handler may be dropped.
     * <p>
     * <b>Do not call this inside callback.</b>
     *
     * @param cb The callback that will run. Use {@code null} to stop receiving callbacks.
     * @param handler The Handler that will run the callback. Use {@code null} to use MediaSync's
     *     internal handler if it exists.
     */
    public void setCallback(/* MediaSync. */ Callback cb, Handler handler) {
        synchronized(mCallbackLock) {
            if (handler != null) {
                mCallbackHandler = handler;
            } else {
                Looper looper;
                if ((looper = Looper.myLooper()) == null) {
                    looper = Looper.getMainLooper();
                }
                if (looper == null) {
                    mCallbackHandler = null;
                } else {
                    mCallbackHandler = new Handler(looper);
                }
            }

            mCallback = cb;
        }
    }

    /**
     * Sets an asynchronous callback for error events.
     * <p>
     * This method can be called multiple times to update a previously set listener. If the
     * handler is changed, undelivered notifications scheduled for the old handler may be dropped.
     * <p>
     * <b>Do not call this inside callback.</b>
     *
     * @param listener The callback that will run. Use {@code null} to stop receiving callbacks.
     * @param handler The Handler that will run the callback. Use {@code null} to use MediaSync's
     *     internal handler if it exists.
     */
    public void setOnErrorListener(/* MediaSync. */ OnErrorListener listener,
            Handler handler) {
        synchronized(mOnErrorListenerLock) {
            if (handler != null) {
                mOnErrorListenerHandler = handler;
            } else {
                Looper looper;
                if ((looper = Looper.myLooper()) == null) {
                    looper = Looper.getMainLooper();
                }
                if (looper == null) {
                    mOnErrorListenerHandler = null;
                } else {
                    mOnErrorListenerHandler = new Handler(looper);
                }
            }

            mOnErrorListener = listener;
        }
    }

    /**
     * Sets the output surface for MediaSync.
     * <p>
     * Currently, this is only supported in the Initialized state.
     *
     * @param surface Specify a surface on which to render the video data.
     * @throws IllegalArgumentException if the surface has been released, is invalid,
     *     or can not be connected.
     * @throws IllegalStateException if setting the surface is not supported, e.g.
     *     not in the Initialized state, or another surface has already been set.
     */
    public void setSurface(Surface surface) {
        native_setSurface(surface);
    }


    /**
     * Sets the audio track for MediaSync.
     * <p>
     * Currently, this is only supported in the Initialized state.
     *
     * @param audioTrack Specify an AudioTrack through which to render the audio data.
     * @throws IllegalArgumentException if the audioTrack has been released, or is invalid.
     * @throws IllegalStateException if setting the audio track is not supported, e.g.
     *     not in the Initialized state, or another audio track has already been set.
     */
    public void setAudioTrack(AudioTrack audioTrack) {
        native_setAudioTrack(audioTrack);
        mAudioTrack = audioTrack;
        if (audioTrack != null && mAudioThread == null) {
            createAudioThread();
        }
    }


    /**
     * Requests a Surface to use as the input. This may only be called after
     * {@link #setSurface}.
     * <p>
     * The application is responsible for calling release() on the Surface when
     * done.
     * @throws IllegalStateException if not set, or another input surface has
     *     already been created.
     */

    public final Surface createInputSurface() {
        synchronized (mLock) {
            checkReleased();
            if (mOutput == null || mInput != null) throw new IllegalStateException(" error:-38");
            mInput = Surface.a2w$forConsumer(new InputConsumer(), "MediaSync");
            return mInput;
        }
    }

    /**
     * Sets playback rate using {@link PlaybackParams}.
     * <p>
     * When using MediaSync with {@link AudioTrack}, set playback params using this
     * call instead of calling it directly on the track, so that the sync is aware of
     * the params change.
     * <p>
     * This call also works if there is no audio track.
     *
     * @param params the playback params to use. {@link PlaybackParams#getSpeed
     *     Speed} is the ratio between desired playback rate and normal one. 1.0 means
     *     normal playback speed. 0.0 means pause. Value larger than 1.0 means faster playback,
     *     while value between 0.0 and 1.0 for slower playback. <b>Note:</b> the normal rate
     *     does not change as a result of this call. To restore the original rate at any time,
     *     use speed of 1.0.
     *
     * @throws IllegalStateException if the internal sync engine or the audio track has not
     *     been initialized.
     * @throws IllegalArgumentException if the params are not supported.
     */
    public void setPlaybackParams(PlaybackParams params) {
        synchronized(mAudioLock) {
            mPlaybackRate = native_setPlaybackParams(params);;
        }
        if (mPlaybackRate != 0.0 && mAudioThread != null) {
            postRenderAudio(0);
        }
    }

    /**
     * Gets the playback rate using {@link PlaybackParams}.
     *
     * @return the playback rate being used.
     *
     * @throws IllegalStateException if the internal sync engine or the audio track has not
     *     been initialized.
     */

    public PlaybackParams getPlaybackParams() {
        synchronized (mLock) {
            checkReleased();
            return new PlaybackParams().setSpeed(mSpeed).setPitch(mPitch)
                    .setAudioFallbackMode(mFallbackMode).setAudioStretchMode(mStretchMode);
        }
    }


    /**
     * Sets A/V sync mode.
     *
     * @param params the A/V sync params to apply
     *
     * @throws IllegalStateException if the internal player engine has not been
     * initialized.
     * @throws IllegalArgumentException if params are not supported.
     */
    public void setSyncParams(SyncParams params) {
        synchronized(mAudioLock) {
            mPlaybackRate = native_setSyncParams(params);;
        }
        if (mPlaybackRate != 0.0 && mAudioThread != null) {
            postRenderAudio(0);
        }
    }


    /**
     * Gets the A/V sync mode.
     *
     * @return the A/V sync params
     *
     * @throws IllegalStateException if the internal player engine has not been
     * initialized.
     */

    public SyncParams getSyncParams() {
        synchronized (mLock) {
            checkReleased();
            SyncParams p = new SyncParams().setSyncSource(mSyncSource).setAudioAdjustMode(mAudioAdjustMode).setTolerance(mTolerance);
            if (mFrameRateHint > 0f) p.setFrameRate(mFrameRateHint);
            return p;
        }
    }

    /**
     * Flushes all buffers from the sync object.
     * <p>
     * All pending unprocessed audio and video buffers are discarded. If an audio track was
     * configured, it is flushed and stopped. If a video output surface was configured, the
     * last frame queued to it is left on the frame. Queue a blank video frame to clear the
     * surface,
     * <p>
     * No callbacks are received for the flushed buffers.
     *
     * @throws IllegalStateException if the internal player engine has not been
     * initialized.
     */
    public void flush() {
        synchronized(mAudioLock) {
            mAudioBuffers.clear();
            mCallbackHandler.removeCallbacksAndMessages(null);
        }
        if (mAudioTrack != null) {
            mAudioTrack.pause();
            mAudioTrack.flush();
            // Call stop() to signal to the AudioSink to completely fill the
            // internal buffer before resuming playback.
            mAudioTrack.stop();
        }
        native_flush();
    }


    /**
     * Get current playback position.
     * <p>
     * The MediaTimestamp represents how the media time correlates to the system time in
     * a linear fashion using an anchor and a clock rate. During regular playback, the media
     * time moves fairly constantly (though the anchor frame may be rebased to a current
     * system time, the linear correlation stays steady). Therefore, this method does not
     * need to be called often.
     * <p>
     * To help users get current playback position, this method always anchors the timestamp
     * to the current {@link System#nanoTime system time}, so
     * {@link MediaTimestamp#getAnchorMediaTimeUs} can be used as current playback position.
     *
     * @return a MediaTimestamp object if a timestamp is available, or {@code null} if no timestamp
     *         is available, e.g. because the media player has not been initialized.
     *
     * @see MediaTimestamp
     */

    public MediaTimestamp getTimestamp()
    {
        synchronized (mLock) {
            if (mReleased) return null;
            long nowUs = System.nanoTime() / 1000;
            long mediaUs = mClock.getMediaTime(nowUs, false);
            if (mediaUs < 0) return null;
            return new MediaTimestamp(mediaUs, nowUs * 1000, mClock.mRate);
        }
    }


    /**
     * Queues the audio data asynchronously for playback (AudioTrack must be in streaming mode).
     * If the audio track was flushed as a result of {@link #flush}, it will be restarted.
     * @param audioData the buffer that holds the data to play. This buffer will be returned
     *     to the client via registered callback.
     * @param bufferId an integer used to identify audioData. It will be returned to
     *     the client along with audioData. This helps applications to keep track of audioData,
     *     e.g., it can be used to store the output buffer index used by the audio codec.
     * @param presentationTimeUs the presentation timestamp in microseconds for the first frame
     *     in the buffer.
     * @throws IllegalStateException if audio track is not set or internal configureation
     *     has not been done correctly.
     */
    public void queueAudio(
            ByteBuffer audioData, int bufferId, long presentationTimeUs) {
        if (mAudioTrack == null || mAudioThread == null) {
            throw new IllegalStateException(
                    "AudioTrack is NOT set or audio thread is not created");
        }

        synchronized(mAudioLock) {
            mAudioBuffers.add(new AudioBuffer(audioData, bufferId, presentationTimeUs));
        }

        if (mPlaybackRate != 0.0) {
            postRenderAudio(0);
        }
    }

    // When called on user thread, make sure to check mAudioThread != null.
    private void postRenderAudio(long delayMillis) {
        mAudioHandler.postDelayed(new Runnable() {
            public void run() {
                synchronized(mAudioLock) {
                    if (mPlaybackRate == 0.0) {
                        return;
                    }

                    if (mAudioBuffers.isEmpty()) {
                        return;
                    }

                    AudioBuffer audioBuffer = mAudioBuffers.get(0);
                    int size = audioBuffer.mByteBuffer.remaining();
                    // restart audio track after flush
                    if (size > 0 && mAudioTrack.getPlayState() != AudioTrack.PLAYSTATE_PLAYING) {
                        try {
                            mAudioTrack.play();
                        } catch (IllegalStateException e) {
                            Log.w(TAG, "could not start audio track");
                        }
                    }
                    int sizeWritten = mAudioTrack.write(
                            audioBuffer.mByteBuffer,
                            size,
                            AudioTrack.WRITE_NON_BLOCKING);
                    if (sizeWritten > 0) {
                        if (audioBuffer.mPresentationTimeUs != -1) {
                            native_updateQueuedAudioData(
                                    size, audioBuffer.mPresentationTimeUs);
                            audioBuffer.mPresentationTimeUs = -1;
                        }

                        if (sizeWritten == size) {
                            postReturnByteBuffer(audioBuffer);
                            mAudioBuffers.remove(0);
                            if (!mAudioBuffers.isEmpty()) {
                                postRenderAudio(0);
                            }
                            return;
                        }
                    }
                    long pendingTimeMs = TimeUnit.MICROSECONDS.toMillis(
                            native_getPlayTimeForPendingAudioFrames());
                    postRenderAudio(pendingTimeMs / 2);
                }
            }
        }, delayMillis);
    }



    private final void postReturnByteBuffer(final AudioBuffer audioBuffer) {
        synchronized(mCallbackLock) {
            if (mCallbackHandler != null) {
                final MediaSync sync = this;
                mCallbackHandler.post(new Runnable() {
                    public void run() {
                        Callback callback;
                        synchronized(mCallbackLock) {
                            callback = mCallback;
                            if (mCallbackHandler == null
                                    || mCallbackHandler.getLooper().getThread()
                                            != Thread.currentThread()) {
                                // callback handler has been changed.
                                return;
                            }
                        }
                        if (callback != null) {
                            callback.onAudioBufferConsumed(sync, audioBuffer.mByteBuffer,
                                    audioBuffer.mBufferIndex);
                        }
                    }
                });
            }
        }
    }

    private final void returnAudioBuffers() {
        synchronized(mAudioLock) {
            for (AudioBuffer audioBuffer: mAudioBuffers) {
                postReturnByteBuffer(audioBuffer);
            }
            mAudioBuffers.clear();
        }
    }

    private void createAudioThread() {
        mAudioThread = new Thread() {
            @Override
            public void run() {
                Looper.prepare();
                synchronized(mAudioLock) {
                    mAudioLooper = Looper.myLooper();
                    mAudioHandler = new Handler();
                    mAudioLock.notify();
                }
                Looper.loop();
            }
        };
        mAudioThread.start();

        synchronized(mAudioLock) {
            try {
                mAudioLock.wait();
            } catch(InterruptedException e) {
            }
        }
    }



    // ------------------------------------------------------------------ the native MediaSync (MediaSync.cpp, MediaClock):
    // a media clock anchored by the audio written (or by the frames shown, without audio), and the input surface's frames
    // shown on the output surface at their clock times from a thread of its own

    private static final long MAX_ALLOWED_VIDEO_LATE_US = 40000;
    private static final long TWO_VSYNCS_US = 2 * 16667;
    private static final float TOLERANCE_MAX = 1.0f;
    private final Object mLock = new Object();
    private boolean mReleased;
    private final Clock mClock = new Clock();
    private Surface mOutput, mInput;
    private AudioTrack mTrack;
    private int mNativeSampleRate, mFrameSize;
    private long mNumFramesWritten;
    private boolean mHasAudio;
    private long mNextBufferItemMediaUs = -1;
    private float mNativeRate = 0f;
    private float mSpeed = 0f, mPitch = 1f;
    private int mFallbackMode = PlaybackParams.AUDIO_FALLBACK_MODE_DEFAULT, mStretchMode = PlaybackParams.AUDIO_STRETCH_MODE_DEFAULT;
    private int mSyncSource = SyncParams.SYNC_SOURCE_DEFAULT, mAudioAdjustMode = SyncParams.AUDIO_ADJUST_MODE_DEFAULT;
    private float mTolerance = 0.044f, mFrameRateHint = -1f;
    /** frames from the input surface waiting for their time: the picture and its timestamp (ns) */
    private final LinkedList<Object[]> mBufferItems = new LinkedList<>();
    private static final int MAX_BUFFER_ITEMS = 3;
    private android.os.HandlerThread mDrainThread;
    private Handler mDrainHandler;
    private final Runnable mDrain = () -> { synchronized (mLock) { mNextBufferItemMediaUs = -1; onDrainVideo_l(); } };

    /** MediaClock: media time as a line through an anchor, at the playback rate, held at a maximum */
    private static final class Clock {
        long mAnchorMediaUs = -1, mAnchorRealUs = -1, mMaxMediaUs = Long.MAX_VALUE;
        float mRate = 1.0f;
        static final long ANCHOR_FLUCTUATION_ALLOWED_US = 10000;
        void updateAnchor(long anchorMediaUs, long anchorRealUs, long maxMediaUs) {
            if (anchorMediaUs < 0 || anchorRealUs < 0) return;
            long nowUs = System.nanoTime() / 1000;
            long nowMediaUs = anchorMediaUs + (long) ((nowUs - anchorRealUs) * (double) mRate);
            if (nowMediaUs < 0) return;
            if (maxMediaUs != -1) mMaxMediaUs = maxMediaUs;
            if (mAnchorRealUs != -1) {
                long oldNowMediaUs = mAnchorMediaUs + (long) ((nowUs - mAnchorRealUs) * (double) mRate);
                if (nowMediaUs < oldNowMediaUs + ANCHOR_FLUCTUATION_ALLOWED_US && nowMediaUs + ANCHOR_FLUCTUATION_ALLOWED_US > oldNowMediaUs) return;
            }
            mAnchorMediaUs = nowMediaUs;
            mAnchorRealUs = nowUs;
        }
        void clearAnchor() { mAnchorMediaUs = mAnchorRealUs = -1; }
        void setPlaybackRate(float rate) {
            if (mAnchorRealUs == -1) { mRate = rate; return; }
            long nowUs = System.nanoTime() / 1000;
            long nowMediaUs = Math.max(0, mAnchorMediaUs + (long) ((nowUs - mAnchorRealUs) * (double) mRate));
            mAnchorMediaUs = nowMediaUs;
            mAnchorRealUs = nowUs;
            mRate = rate;
        }
        /** the media time at the real time, or -1 without an anchor */
        long getMediaTime(long realUs, boolean allowPastMaxTime) {
            if (mAnchorRealUs == -1) return -1;
            long mediaUs = mAnchorMediaUs + (long) ((realUs - mAnchorRealUs) * (double) mRate);
            if (mediaUs > mMaxMediaUs && !allowPastMaxTime) mediaUs = mMaxMediaUs;
            return Math.max(0, mediaUs);
        }
        /** the real time the media time comes at, or -1 when it does not (stopped, no anchor) */
        long getRealTimeFor(long targetMediaUs) {
            if (mRate == 0.0) return -1;
            long nowUs = System.nanoTime() / 1000;
            long nowMediaUs = getMediaTime(nowUs, true);
            if (nowMediaUs < 0) return -1;
            return (long) ((targetMediaUs - nowMediaUs) / (double) mRate) + nowUs;
        }
    }

    private void checkReleased() {
        if (mReleased) throw new IllegalStateException(" error:-38");
    }

    private void native_setup() {
        mDrainThread = new android.os.HandlerThread("MediaSync");
        mDrainThread.start();
        mDrainHandler = new Handler(mDrainThread.getLooper());
    }

    private void native_finalize() { native_release(); }

    private void native_release() {
        synchronized (mLock) {
            if (mReleased) return;
            mReleased = true;
            mBufferItems.clear();
            mLock.notifyAll();
            mDrainHandler.removeCallbacksAndMessages(null);
            mDrainThread.quitSafely();
            mOutput = null;
        }
    }

    private void native_setSurface(Surface surface) {
        synchronized (mLock) {
            checkReleased();
            if (surface != null && !surface.isValid()) throw new IllegalArgumentException("The surface has been released");
            if (surface == mOutput) return;
            if (surface == null && mSyncSource == SyncParams.SYNC_SOURCE_VSYNC) {
                throw new IllegalStateException("Surface has already been configured error:-38");
            }
            mOutput = surface;
        }
    }

    private void native_setAudioTrack(AudioTrack audioTrack) {
        synchronized (mLock) {
            checkReleased();
            if (audioTrack != null && audioTrack.getState() == AudioTrack.STATE_UNINITIALIZED) {
                throw new IllegalArgumentException("The audio track has been released");
            }
            if (mTrack != null || (audioTrack == null && mSyncSource == SyncParams.SYNC_SOURCE_AUDIO)) {
                throw new IllegalStateException("Audio track has already been configured error:-38");
            }
            if (audioTrack != null) {
                if (mSpeed != 0f) {
                    try { audioTrack.setPlaybackParams(rateParams()); }
                    catch (RuntimeException e) { throw new IllegalStateException("Audio track has already been configured error:-38"); }
                }
                int rate = audioTrack.getSampleRate();
                if (rate <= 0) throw new IllegalArgumentException("setAudioTrack: native sample rate should be positive.");
                mTrack = audioTrack;
                mNativeSampleRate = rate;
                int bytes;
                switch (audioTrack.getAudioFormat()) {
                    case AudioFormat.ENCODING_PCM_8BIT: bytes = 1; break;
                    case AudioFormat.ENCODING_PCM_FLOAT: case AudioFormat.ENCODING_PCM_32BIT: bytes = 4; break;
                    case AudioFormat.ENCODING_PCM_24BIT_PACKED: bytes = 3; break;
                    default: bytes = 2;
                }
                mFrameSize = bytes * audioTrack.getChannelCount();
                applyPlaybackSettings_l(mSpeed, mPitch);
            }
            updatePlaybackRate_l(mNativeRate);
        }
    }

    private PlaybackParams rateParams() {
        return new PlaybackParams().setSpeed(mSpeed).setPitch(mPitch).setAudioFallbackMode(mFallbackMode).setAudioStretchMode(mStretchMode);
    }

    /** MediaSync::setPlaybackSettings_l: the track pauses at speed 0, else takes the rate and plays */
    private boolean applyPlaybackSettings_l(float speed, float pitch) {
        if (speed < 0f || pitch < 0f) return false;
        if (mTrack != null) {
            if (speed == 0f) {
                try { mTrack.pause(); } catch (IllegalStateException e) { }
            } else {
                float oldSpeed = mSpeed, oldPitch = mPitch;
                mSpeed = speed; mPitch = pitch;
                try {
                    mTrack.setPlaybackParams(rateParams());
                } catch (RuntimeException e) {
                    mSpeed = oldSpeed; mPitch = oldPitch;
                    return false;
                }
                try { mTrack.play(); } catch (IllegalStateException e) { }
            }
        }
        mSpeed = speed;
        mPitch = pitch;
        return true;
    }

    private float native_setPlaybackParams(PlaybackParams params) {
        synchronized (mLock) {
            checkReleased();
            float speed = mSpeed, pitch = mPitch;
            boolean updated = false;
            try { speed = params.getSpeed(); updated = true; } catch (IllegalStateException e) { }
            try { pitch = params.getPitch(); updated = true; } catch (IllegalStateException e) { }
            try { mFallbackMode = params.getAudioFallbackMode(); updated = true; } catch (IllegalStateException e) { }
            try { mStretchMode = params.getAudioStretchMode(); updated = true; } catch (IllegalStateException e) { }
            if (updated) {
                if (!applyPlaybackSettings_l(speed, pitch)) throw new IllegalArgumentException();
                updatePlaybackRate_l(speed);
            }
            return mClock.mRate;
        }
    }

    private float native_setSyncParams(SyncParams params) {
        synchronized (mLock) {
            checkReleased();
            int source = mSyncSource, adjust = mAudioAdjustMode;
            float tolerance = mTolerance;
            boolean updated = false;
            if (params.a2w$has(SyncParams.a2w$SOURCE)) { source = params.getSyncSource(); updated = true; }
            if (params.a2w$has(SyncParams.a2w$ADJUST)) { adjust = params.getAudioAdjustMode(); updated = true; }
            if (params.a2w$has(SyncParams.a2w$TOLERANCE)) { tolerance = params.getTolerance(); updated = true; }
            if (updated) {
                if (source < 0 || source > SyncParams.SYNC_SOURCE_VSYNC || adjust < 0 || adjust > SyncParams.AUDIO_ADJUST_MODE_RESAMPLE
                        || tolerance < 0f || tolerance >= TOLERANCE_MAX) throw new IllegalArgumentException();
                if (source == SyncParams.SYNC_SOURCE_AUDIO && mTrack == null) throw new IllegalArgumentException();
                if (source == SyncParams.SYNC_SOURCE_VSYNC && mOutput == null) throw new IllegalArgumentException();
                mSyncSource = source;
                mAudioAdjustMode = adjust;
                mTolerance = tolerance;
                updatePlaybackRate_l(mNativeRate);
            }
            if (params.a2w$has(SyncParams.a2w$FRAME_RATE)) {
                float rate = params.getFrameRate();
                if (rate < 0f) throw new IllegalArgumentException();
                mFrameRateHint = rate;
            }
            return mClock.mRate;
        }
    }

    private void native_flush() {
        synchronized (mLock) {
            checkReleased();
            mBufferItems.clear();
            mNextBufferItemMediaUs = -1;
            mNumFramesWritten = 0;
            mDrainHandler.removeCallbacks(mDrain);
            mLock.notifyAll();
            mClock.clearAnchor();
        }
    }

    private void native_updateQueuedAudioData(int sizeInBytes, long presentationTimeUs) {
        if (sizeInBytes == 0) return;
        synchronized (mLock) {
            checkReleased();
            if (mTrack == null) throw new IllegalStateException(" error:-38");
            long numFrames = sizeInBytes / mFrameSize;
            long maxMediaTimeUs = presentationTimeUs + framesToUs(numFrames);
            long nowUs = System.nanoTime() / 1000;
            long nowMediaUs = presentationTimeUs - framesToUs(mNumFramesWritten) + playedOutAudioDurationUs(nowUs);
            mNumFramesWritten += numFrames;
            long oldRealTime = -1;
            if (mNextBufferItemMediaUs != -1) oldRealTime = realTime(mNextBufferItemMediaUs, nowUs);
            mClock.updateAnchor(nowMediaUs, nowUs, maxMediaTimeUs);
            mHasAudio = true;
            if (oldRealTime != -1 && realTime(mNextBufferItemMediaUs, nowUs) >= oldRealTime) return;
            mNextBufferItemMediaUs = -1;
            onDrainVideo_l();
        }
    }

    private long native_getPlayTimeForPendingAudioFrames() {
        synchronized (mLock) {
            checkReleased();
            if (mNativeRate == 0f) return Long.MAX_VALUE;
            long played = mTrack == null ? 0 : mTrack.getPlaybackHeadPosition() & 0xffffffffL;
            long pending = Math.max(0, mNumFramesWritten - played);
            double us = pending * 1000000.0 / (mNativeSampleRate * (double) mNativeRate);
            return us > Long.MAX_VALUE ? Long.MAX_VALUE : (long) us;
        }
    }

    private long framesToUs(long frames) { return mNativeSampleRate <= 0 ? 0 : frames * 1000000L / mNativeSampleRate; }

    /** the audio played out so far as media time: the track's timestamp moved on to now */
    private long playedOutAudioDurationUs(long nowUs) {
        long framesPlayed, framesPlayedAtUs;
        AudioTimestamp ts = new AudioTimestamp();
        if (mTrack.getTimestamp(ts)) {
            framesPlayed = ts.framePosition;
            framesPlayedAtUs = ts.nanoTime / 1000;
        } else {
            framesPlayed = 0;
            framesPlayedAtUs = nowUs;
        }
        return Math.max(0, framesToUs(framesPlayed) + nowUs - framesPlayedAtUs);
    }

    private long realTime(long mediaTimeUs, long nowUs) {
        long r = mClock.getRealTimeFor(mediaTimeUs);
        return r < 0 ? nowUs : r;
    }

    private void updatePlaybackRate_l(float rate) {
        if (rate > mNativeRate) mNextBufferItemMediaUs = -1;
        mNativeRate = rate;
        mClock.setPlaybackRate(rate);
        onDrainVideo_l();
    }

    /** MediaSync::onDrainVideo_l: the frames due are shown (late ones dropped while audio leads); the next is waited for */
    private void onDrainVideo_l() {
        if (mNativeRate == 0f || mReleased) return;
        while (!mBufferItems.isEmpty()) {
            long nowUs = System.nanoTime() / 1000;
            Object[] item = mBufferItems.getFirst();
            long itemMediaUs = (Long) item[1] / 1000;
            long itemRealUs = realTime(itemMediaUs, nowUs);
            if (itemRealUs <= nowUs + TWO_VSYNCS_US) {
                if (mHasAudio) {
                    if (nowUs - itemRealUs <= MAX_ALLOWED_VIDEO_LATE_US) render((android.graphics.Bitmap) item[0], itemRealUs * 1000);
                } else {
                    render((android.graphics.Bitmap) item[0], itemRealUs * 1000);
                    mClock.updateAnchor(itemMediaUs, nowUs, itemMediaUs + 100000);
                }
                mBufferItems.removeFirst();
                mLock.notifyAll();
                mNextBufferItemMediaUs = -1;
            } else {
                if (mNextBufferItemMediaUs == -1 || mNextBufferItemMediaUs > itemMediaUs) {
                    mDrainHandler.removeCallbacks(mDrain);
                    mDrainHandler.postDelayed(mDrain, Math.max(0, (itemRealUs - nowUs - TWO_VSYNCS_US) / 1000));
                    mNextBufferItemMediaUs = itemMediaUs;
                }
                break;
            }
        }
    }

    /** a frame onto the output surface, stamped with the real time it is shown at */
    private void render(android.graphics.Bitmap frame, long timestampNs) {
        Surface out = mOutput;
        if (out == null || !out.isValid()) return;
        try {
            android.graphics.Canvas c = out.a2w$lockCanvas(frame.getWidth(), frame.getHeight());
            if (c == null) return;
            int w = c.getWidth() > 0 ? c.getWidth() : frame.getWidth(), h = c.getHeight() > 0 ? c.getHeight() : frame.getHeight();
            c.drawBitmap(frame, null, new android.graphics.Rect(0, 0, w, h), null);
            out.a2w$setTimestamp(timestampNs);
            out.unlockCanvasAndPost(c);
        } catch (RuntimeException e) {
            Log.w(TAG, "cannot render to the surface: " + e);
        }
    }

    /** the input surface: each frame posted waits in the queue (a producer waits while it is full and playing) */
    private final class InputConsumer implements Surface.A2wConsumer {
        private android.graphics.Bitmap mFrame;
        @Override public android.graphics.Canvas lock(int width, int height) {
            int w = Math.max(1, width), h = Math.max(1, height);
            if (mFrame == null || mFrame.getWidth() != w || mFrame.getHeight() != h) {
                mFrame = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888);
            }
            return new android.graphics.Canvas(mFrame);
        }
        @Override public void post(android.graphics.Canvas c, long timestampNs) {
            if (mFrame == null) return;
            android.graphics.Bitmap copy = mFrame.copy(android.graphics.Bitmap.Config.ARGB_8888, false);
            synchronized (mLock) {
                if (mReleased) return;
                long until = System.currentTimeMillis() + 1000;
                while (mBufferItems.size() >= MAX_BUFFER_ITEMS && mNativeRate != 0f && !mReleased) {
                    long left = until - System.currentTimeMillis();
                    if (left <= 0) break;
                    try { mLock.wait(left); } catch (InterruptedException e) { Thread.currentThread().interrupt(); break; }
                }
                if (mReleased) return;
                // (a queue that stays full drops its oldest frame)
                while (mBufferItems.size() >= MAX_BUFFER_ITEMS * 2) mBufferItems.removeFirst();
                mBufferItems.add(new Object[] {copy, timestampNs});
                if (mBufferItems.size() == 1) onDrainVideo_l();
            }
        }
        @Override public boolean valid() { return !mReleased; }
    }
}
