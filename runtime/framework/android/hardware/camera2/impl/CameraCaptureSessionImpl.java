package android.hardware.camera2.impl;

import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CaptureFailure;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.CaptureResult;
import android.hardware.camera2.TotalCaptureResult;
import android.hardware.camera2.params.OutputConfiguration;
import android.os.Handler;
import android.view.Surface;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.Executor;

/**
 * (hidden) A capture session of a CameraDeviceImpl: single captures and bursts queue ahead of the repeating request or
 * burst; the device's thread takes one a frame. Sequences complete after their last frame (a repeating one after the
 * last frame before it stopped), or are aborted; the session is ready while nothing is queued or repeating.
 */
public class CameraCaptureSessionImpl extends CameraCaptureSession {
    private final int mId;
    private final CameraDeviceImpl mDevice;
    private final List<Surface> mOutputs;
    private final StateCallback mStateCallback;
    private final Executor mStateExecutor;
    private final boolean mConfigured;
    private final Object mLock = new Object();
    private boolean mClosed;
    private boolean mIdle = true;
    private int mNextSequenceId;
    private final ArrayDeque<Pending> mQueue = new ArrayDeque<>();
    private Repeating mRepeating;
    /** the request the device is capturing now */
    private Pending mInFlight;

    /** a request with its callback and sequence */
    static final class Pending {
        final CaptureRequest request;
        final CaptureCallback callback;
        final Executor executor;
        final int sequenceId;
        final boolean lastOfSequence;
        final Repeating repeating;
        Pending(CaptureRequest request, CaptureCallback callback, Executor executor, int sequenceId, boolean last, Repeating repeating) {
            this.request = request; this.callback = callback; this.executor = executor; this.sequenceId = sequenceId; this.lastOfSequence = last;
            this.repeating = repeating;
        }
    }
    /** the repeating request (or burst): its next request, the last frame it made */
    static final class Repeating {
        final List<CaptureRequest> requests;
        final CaptureCallback callback;
        final Executor executor;
        final int sequenceId;
        int next;
        long lastFrame = -1;
        /** stopped or replaced while its frame was being captured: it ends after that frame */
        boolean ending, endAborted;
        Repeating(List<CaptureRequest> requests, CaptureCallback callback, Executor executor, int sequenceId) {
            this.requests = requests; this.callback = callback; this.executor = executor; this.sequenceId = sequenceId;
        }
    }

    CameraCaptureSessionImpl(int id, CameraDeviceImpl device, List<Surface> outputs, StateCallback callback, Executor executor, boolean configured) {
        mId = id;
        mDevice = device;
        mOutputs = outputs;
        mStateCallback = callback;
        mStateExecutor = executor;
        mConfigured = configured;
        mClosed = !configured;
    }

    @Override public CameraDevice getDevice() { return mDevice; }

    private void checkNotClosed() {
        synchronized (mLock) {
            if (mClosed) throw new IllegalStateException("Session has been closed; further changes are illegal.");
        }
        if (mDevice.isClosed()) throw new IllegalStateException("CameraDevice was already closed");
    }
    private void checkRequest(CaptureRequest request) {
        if (request == null) throw new IllegalArgumentException("request must not be null");
        if (request.isReprocess()) throw new IllegalArgumentException("this capture session cannot handle reprocess requests");
        if (request.getTargets().isEmpty()) throw new IllegalArgumentException("Each request must have at least one Surface target");
        for (Surface s : request.getTargets()) {
            if (!mOutputs.contains(s)) throw new IllegalArgumentException("Request targets Surface that is not part of current capture session");
        }
    }
    private static Executor executorFor(CaptureCallback callback, Handler handler) {
        if (callback == null) return r -> { };
        return CameraDeviceImpl.executor(handler);
    }

    // ------------------------------------------------------------------ requests
    @Override public int capture(CaptureRequest request, CaptureCallback callback, Handler handler) throws CameraAccessException {
        checkRequest(request);
        return enqueue(java.util.Collections.singletonList(request), callback, executorFor(callback, handler));
    }
    @Override public int captureSingleRequest(CaptureRequest request, Executor executor, CaptureCallback callback) throws CameraAccessException {
        if (executor == null) throw new IllegalArgumentException("executor must not be null");
        if (callback == null) throw new IllegalArgumentException("callback must not be null");
        checkRequest(request);
        return enqueue(java.util.Collections.singletonList(request), callback, executor);
    }
    @Override public int captureBurst(List<CaptureRequest> requests, CaptureCallback callback, Handler handler) throws CameraAccessException {
        checkBurst(requests);
        return enqueue(requests, callback, executorFor(callback, handler));
    }
    @Override public int captureBurstRequests(List<CaptureRequest> requests, Executor executor, CaptureCallback callback) throws CameraAccessException {
        if (executor == null) throw new IllegalArgumentException("executor must not be null");
        if (callback == null) throw new IllegalArgumentException("callback must not be null");
        checkBurst(requests);
        return enqueue(requests, callback, executor);
    }
    private void checkBurst(List<CaptureRequest> requests) {
        if (requests == null) throw new IllegalArgumentException("Requests must not be null");
        if (requests.isEmpty()) throw new IllegalArgumentException("Requests must have at least one element");
        for (CaptureRequest r : requests) checkRequest(r);
    }
    private int enqueue(List<CaptureRequest> requests, CaptureCallback callback, Executor executor) {
        checkNotClosed();
        int seq;
        synchronized (mLock) {
            seq = mNextSequenceId++;
            for (int i = 0; i < requests.size(); i++) mQueue.add(new Pending(requests.get(i), callback, executor, seq, i == requests.size() - 1, null));
            active();
        }
        return seq;
    }

    @Override public int setRepeatingRequest(CaptureRequest request, CaptureCallback callback, Handler handler) throws CameraAccessException {
        checkRequest(request);
        return repeat(java.util.Collections.singletonList(request), callback, executorFor(callback, handler));
    }
    @Override public int setSingleRepeatingRequest(CaptureRequest request, Executor executor, CaptureCallback callback) throws CameraAccessException {
        if (executor == null) throw new IllegalArgumentException("executor must not be null");
        if (callback == null) throw new IllegalArgumentException("callback must not be null");
        checkRequest(request);
        return repeat(java.util.Collections.singletonList(request), callback, executor);
    }
    @Override public int setRepeatingBurst(List<CaptureRequest> requests, CaptureCallback callback, Handler handler) throws CameraAccessException {
        checkBurst(requests);
        return repeat(requests, callback, executorFor(callback, handler));
    }
    @Override public int setRepeatingBurstRequests(List<CaptureRequest> requests, Executor executor, CaptureCallback callback) throws CameraAccessException {
        if (executor == null) throw new IllegalArgumentException("executor must not be null");
        if (callback == null) throw new IllegalArgumentException("callback must not be null");
        checkBurst(requests);
        return repeat(requests, callback, executor);
    }
    private int repeat(List<CaptureRequest> requests, CaptureCallback callback, Executor executor) {
        checkNotClosed();
        Repeating old;
        int seq;
        synchronized (mLock) {
            seq = mNextSequenceId++;
            old = mRepeating;
            mRepeating = new Repeating(new ArrayList<>(requests), callback, executor, seq);
            active();
        }
        if (old != null) endRepeating(old, false);
        return seq;
    }
    @Override public void stopRepeating() throws CameraAccessException {
        checkNotClosed();
        Repeating old;
        synchronized (mLock) { old = mRepeating; mRepeating = null; }
        if (old != null) endRepeating(old, false);
        readyIfIdle();
    }
    @Override public void abortCaptures() throws CameraAccessException {
        checkNotClosed();
        abortAll();
        readyIfIdle();
    }
    private void abortAll() {
        ArrayList<Pending> dropped;
        Repeating old;
        synchronized (mLock) {
            dropped = new ArrayList<>(mQueue);
            mQueue.clear();
            old = mRepeating;
            mRepeating = null;
        }
        java.util.HashSet<Integer> aborted = new java.util.HashSet<>();
        for (Pending p : dropped) {
            if (p.callback == null || !aborted.add(p.sequenceId)) continue;
            p.executor.execute(() -> p.callback.onCaptureSequenceAborted(this, p.sequenceId));
        }
        if (old != null) endRepeating(old, true);
    }
    /** the repeating sequence ends: completed after its last frame, or aborted when it made none */
    private void endRepeating(Repeating r, boolean abort) {
        synchronized (mLock) {
            if (mInFlight != null && mInFlight.repeating == r) { r.ending = true; r.endAborted = abort; return; }
        }
        if (r.callback == null) return;
        long last = r.lastFrame;
        if (abort || last < 0) r.executor.execute(() -> r.callback.onCaptureSequenceAborted(this, r.sequenceId));
        else r.executor.execute(() -> r.callback.onCaptureSequenceCompleted(this, r.sequenceId, last));
    }

    // ------------------------------------------------------------------ the device's thread
    /** the next request to capture: a queued one, else the repeating one's next */
    Pending next() {
        synchronized (mLock) {
            if (mClosed) return null;
            Pending p = mQueue.poll();
            if (p == null) {
                Repeating r = mRepeating;
                if (r == null) return null;
                CaptureRequest req = r.requests.get(r.next);
                r.next = (r.next + 1) % r.requests.size();
                p = new Pending(req, r.callback, r.executor, r.sequenceId, false, r);
            }
            mInFlight = p;
            return p;
        }
    }
    void started(Pending p, long timestamp, long frameNumber) {
        if (p.repeating != null) p.repeating.lastFrame = frameNumber;
        if (p.callback == null) return;
        p.executor.execute(() -> p.callback.onCaptureStarted(this, p.request, timestamp, frameNumber));
    }
    void completed(Pending p, long timestamp, long frameNumber, CameraMetadataNative result) {
        CaptureResultExtras extras = new CaptureResultExtras(p.sequenceId, 0, 0, 0, frameNumber, 1, -1, null, frameNumber, -1, -1, false, timestamp);
        TotalCaptureResult total = new TotalCaptureResult(mDevice.getId(), result, p.request, extras, new ArrayList<CaptureResult>(), mId, new PhysicalCaptureResultInfo[0]);
        if (p.callback != null) {
            p.executor.execute(() -> p.callback.onCaptureCompleted(this, p.request, total));
            if (p.lastOfSequence) p.executor.execute(() -> p.callback.onCaptureSequenceCompleted(this, p.sequenceId, frameNumber));
        }
        boolean end = false;
        synchronized (mLock) {
            if (mInFlight == p) mInFlight = null;
            if (p.repeating != null && p.repeating.ending) { p.repeating.ending = false; end = true; }
        }
        if (end) endRepeating(p.repeating, p.repeating.endAborted);
        readyIfIdle();
    }

    private void active() {
        if (mIdle) {
            mIdle = false;
            mStateExecutor.execute(() -> mStateCallback.onActive(this));
        }
    }
    /** nothing queued or repeating: the session is ready (once each time it gets there) */
    void readyIfIdle() {
        boolean ready;
        synchronized (mLock) {
            ready = !mClosed && mQueue.isEmpty() && mRepeating == null && mInFlight == null && !mIdle;
            if (ready) mIdle = true;
            if (mFirstReady && !mClosed && mQueue.isEmpty() && mRepeating == null) { mFirstReady = false; ready = true; }
        }
        if (ready) {
            mStateExecutor.execute(() -> mStateCallback.onReady(this));
            mStateExecutor.execute(() -> mStateCallback.onCaptureQueueEmpty(this));
        }
    }
    private boolean mFirstReady = true;

    // ------------------------------------------------------------------ the rest
    @Override public void prepare(Surface surface) throws CameraAccessException { prepare(Integer.MAX_VALUE, surface); }
    @Override public void prepare(int maxCount, Surface surface) throws CameraAccessException {
        checkNotClosed();
        if (surface == null) throw new IllegalArgumentException("Surface is null");
        if (!mOutputs.contains(surface)) throw new IllegalArgumentException("Surface is not part of this session");
        if (maxCount < 1) throw new IllegalArgumentException("maxCount must be at least 1");
        mStateExecutor.execute(() -> mStateCallback.onSurfacePrepared(this, surface));
    }
    @Override public void tearDown(Surface surface) throws CameraAccessException {
        checkNotClosed();
        if (surface == null) throw new IllegalArgumentException("Surface is null");
    }
    @Override public void finalizeOutputConfigurations(List<OutputConfiguration> outputConfigs) throws CameraAccessException {
        checkNotClosed();
        if (outputConfigs == null || outputConfigs.isEmpty()) throw new IllegalArgumentException("deferred config is null or empty");
        for (OutputConfiguration o : outputConfigs) for (Surface s : o.getSurfaces()) if (!mOutputs.contains(s)) mOutputs.add(s);
    }
    @Override public void updateOutputConfiguration(OutputConfiguration config) throws CameraAccessException {
        checkNotClosed();
        if (config == null) throw new IllegalArgumentException("Invalid output configuration");
        for (Surface s : config.getSurfaces()) if (!mOutputs.contains(s)) mOutputs.add(s);
    }
    @Override public boolean isReprocessable() { return false; }
    @Override public Surface getInputSurface() { return null; }
    @Override public boolean supportsOfflineProcessing(Surface surface) {
        if (surface == null) throw new IllegalArgumentException("Surface must not be null");
        return false;
    }
    @Override public android.hardware.camera2.CameraOfflineSession switchToOffline(Collection<Surface> offlineSurfaces, Executor executor,
            android.hardware.camera2.CameraOfflineSession.CameraOfflineSessionCallback listener) throws CameraAccessException {
        checkNotClosed();
        throw new IllegalArgumentException("Offline processing is not supported by the camera");
    }

    @Override public void close() {
        synchronized (mLock) {
            if (mClosed) return;
            mClosed = true;
        }
        abortAll();
        mDevice.sessionClosed(this);
        if (mConfigured) mStateExecutor.execute(() -> mStateCallback.onClosed(this));
    }
    /** a new session (or the device's close) replaces this one */
    void replaced() { close(); }
}
