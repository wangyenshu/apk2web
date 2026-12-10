package android.hardware.camera2.impl;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraMetadata;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.params.InputConfiguration;
import android.hardware.camera2.params.OutputConfiguration;
import android.hardware.camera2.params.SessionConfiguration;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.hardware.camera2.utils.SurfaceUtils;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.util.Size;
import android.view.Surface;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

/**
 * (hidden) A camera device on a browser camera (a2w.CameraHost): its capture sessions take requests that a thread of
 * the device serves one a frame as the camera's frames come, drawing each frame (cropped to the output's aspect, zoomed
 * by the request) into the request's output surfaces, stamped with its timestamp, with the capture's callbacks.
 */
public class CameraDeviceImpl extends CameraDevice {
    private static final String TAG = "CameraDevice-JV";
    final String mCameraId;
    final A2wCameras.Info mInfo;
    final CameraCharacteristics mCharacteristics;
    private final StateCallback mDeviceCallback;
    private final Executor mDeviceExecutor;
    private final Runnable mOnClose;
    final Object mLock = new Object();
    private int mHostId;
    private boolean mClosed;
    private CameraCaptureSessionImpl mCurrentSession;
    private int mNextSessionId;
    private long mFrameNumber;
    private int mAudioRestriction = CameraDevice.AUDIO_RESTRICTION_NONE;
    private Thread mThread;

    public CameraDeviceImpl(A2wCameras.Info info, CameraCharacteristics characteristics, StateCallback callback, Executor executor, Runnable onClose) {
        mCameraId = info.id;
        mInfo = info;
        mCharacteristics = characteristics;
        mDeviceCallback = callback;
        mDeviceExecutor = executor;
        mOnClose = onClose;
    }

    /** opens the browser's camera (on a thread of its own): opened, or an error */
    public void open() {
        mThread = new Thread(() -> {
            Size s = A2wCameras.sizes(mInfo).get(0);
            int w = Math.min(s.getWidth(), 1280), h = Math.min(s.getHeight(), 720);
            String r = a2w.CameraHost.start(mInfo.index, w, h, 30);
            int id = 0;
            try { if (r != null && !r.isEmpty()) id = new org.json.JSONObject(r).getInt("id"); } catch (org.json.JSONException e) { }
            synchronized (mLock) {
                if (mClosed) { if (id > 0) a2w.CameraHost.stop(id); return; }
                mHostId = id;
            }
            if (id <= 0) {
                mDeviceExecutor.execute(() -> mDeviceCallback.onError(this, StateCallback.ERROR_CAMERA_DEVICE));
                return;
            }
            mDeviceExecutor.execute(() -> mDeviceCallback.onOpened(this));
            loop();
        }, "Camera-" + mCameraId);
        mThread.start();
    }

    @Override public String getId() { return mCameraId; }

    private void checkIfCameraClosedOrInError() throws CameraAccessException {
        synchronized (mLock) {
            if (mClosed) throw new IllegalStateException("CameraDevice was already closed");
        }
    }

    @Override public CaptureRequest.Builder createCaptureRequest(int templateType) throws CameraAccessException {
        checkIfCameraClosedOrInError();
        return new CaptureRequest.Builder(A2wCameras.template(mInfo, templateType), false, CameraCaptureSession.SESSION_ID_NONE, mCameraId, null);
    }
    @Override public CaptureRequest.Builder createCaptureRequest(int templateType, java.util.Set<String> physicalCameraIdSet) throws CameraAccessException {
        if (physicalCameraIdSet != null && !physicalCameraIdSet.isEmpty()) {
            throw new IllegalArgumentException("The camera has no physical cameras: " + physicalCameraIdSet);
        }
        return createCaptureRequest(templateType);
    }
    @Override public CaptureRequest.Builder createReprocessCaptureRequest(android.hardware.camera2.TotalCaptureResult inputResult) throws CameraAccessException {
        checkIfCameraClosedOrInError();
        throw new IllegalArgumentException("The camera does not support reprocessing");
    }

    // ------------------------------------------------------------------ sessions
    @Override public void createCaptureSession(List<Surface> outputs, CameraCaptureSession.StateCallback callback, Handler handler) throws CameraAccessException {
        ArrayList<OutputConfiguration> l = new ArrayList<>();
        for (Surface s : outputs) l.add(new OutputConfiguration(s));
        createSession(l, null, callback, executor(handler));
    }
    @Override public void createCaptureSessionByOutputConfigurations(List<OutputConfiguration> outputConfigurations, CameraCaptureSession.StateCallback callback, Handler handler)
            throws CameraAccessException {
        createSession(new ArrayList<>(outputConfigurations), null, callback, executor(handler));
    }
    @Override public void createReprocessableCaptureSession(InputConfiguration inputConfig, List<Surface> outputs, CameraCaptureSession.StateCallback callback, Handler handler)
            throws CameraAccessException {
        checkIfCameraClosedOrInError();
        throw new IllegalArgumentException("The camera does not support reprocessing: input " + inputConfig);
    }
    @Override public void createReprocessableCaptureSessionByConfigurations(InputConfiguration inputConfig, List<OutputConfiguration> outputs,
            CameraCaptureSession.StateCallback callback, Handler handler) throws CameraAccessException {
        checkIfCameraClosedOrInError();
        throw new IllegalArgumentException("The camera does not support reprocessing: input " + inputConfig);
    }
    @Override public void createConstrainedHighSpeedCaptureSession(List<Surface> outputs, CameraCaptureSession.StateCallback callback, Handler handler)
            throws CameraAccessException {
        checkIfCameraClosedOrInError();
        throw new IllegalArgumentException("High speed video is not supported by the camera");
    }
    @Override public void createCustomCaptureSession(InputConfiguration inputConfig, List<OutputConfiguration> outputs, int operatingMode,
            CameraCaptureSession.StateCallback callback, Handler handler) throws CameraAccessException {
        if (inputConfig != null) throw new IllegalArgumentException("The camera does not support reprocessing: input " + inputConfig);
        if (operatingMode != SessionConfiguration.SESSION_REGULAR && operatingMode < SessionConfiguration.SESSION_VENDOR_START) {
            throw new IllegalArgumentException("Unsupported operating mode " + operatingMode);
        }
        createSession(new ArrayList<>(outputs), null, callback, executor(handler));
    }
    @Override public void createCaptureSession(SessionConfiguration config) throws CameraAccessException {
        if (config == null) throw new IllegalArgumentException("Invalid session configuration");
        if (config.getInputConfiguration() != null) throw new IllegalArgumentException("The camera does not support reprocessing");
        if (config.getSessionType() == SessionConfiguration.SESSION_HIGH_SPEED) throw new IllegalArgumentException("High speed video is not supported by the camera");
        createSession(new ArrayList<>(config.getOutputConfigurations()), config.getSessionParameters(), config.getStateCallback(), config.getExecutor());
    }
    @Override public void createExtensionSession(android.hardware.camera2.params.ExtensionSessionConfiguration extensionConfiguration) throws CameraAccessException {
        checkIfCameraClosedOrInError();
        throw new IllegalArgumentException("Unsupported session extension " + extensionConfiguration.getExtension());
    }
    @Override public boolean isSessionConfigurationSupported(SessionConfiguration sessionConfig) throws CameraAccessException {
        checkIfCameraClosedOrInError();
        if (sessionConfig.getInputConfiguration() != null || sessionConfig.getSessionType() == SessionConfiguration.SESSION_HIGH_SPEED) return false;
        return unsupportedOutput(sessionConfig.getOutputConfigurations()) == null;
    }
    @Override public void setCameraAudioRestriction(int mode) throws CameraAccessException {
        checkIfCameraClosedOrInError();
        mAudioRestriction = mode;
    }
    @Override public int getCameraAudioRestriction() throws CameraAccessException {
        checkIfCameraClosedOrInError();
        return mAudioRestriction;
    }

    /** the first output the camera cannot feed (more streams than it takes, or a size it does not make), or null */
    private String unsupportedOutput(List<OutputConfiguration> outputs) {
        int count = 0;
        StreamConfigurationMap map = mCharacteristics.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
        for (OutputConfiguration o : outputs) {
            for (Surface s : o.getSurfaces()) {
                count++;
                if (s == null || !s.isValid()) return "an output surface was abandoned";
                if (SurfaceUtils.isFlexibleConsumer(s)) continue;
                Size size = SurfaceUtils.getSurfaceSize(s);
                int hal = SurfaceUtils.getSurfaceFormat(s);
                int format = hal == 0x21 ? android.graphics.ImageFormat.JPEG : hal == 0x22 ? android.graphics.ImageFormat.PRIVATE : hal;
                Size[] sizes = map.isOutputSupportedFor(format) ? map.getOutputSizes(format) : null;
                if (sizes == null) return "format 0x" + Integer.toHexString(format) + " is not supported";
                if (!java.util.Arrays.asList(sizes).contains(size)) return "size " + size + " is not supported for format 0x" + Integer.toHexString(format);
            }
        }
        if (count > 4) return count + " outputs are more than the camera takes";
        return null;
    }

    private void createSession(List<OutputConfiguration> outputs, CaptureRequest sessionParams, CameraCaptureSession.StateCallback callback, Executor executor)
            throws CameraAccessException {
        checkIfCameraClosedOrInError();
        if (callback == null) throw new IllegalArgumentException("callback must not be null");
        CameraCaptureSessionImpl old;
        CameraCaptureSessionImpl session;
        String problem = unsupportedOutput(outputs);
        ArrayList<Surface> surfaces = new ArrayList<>();
        for (OutputConfiguration o : outputs) surfaces.addAll(o.getSurfaces());
        synchronized (mLock) {
            old = mCurrentSession;
            session = new CameraCaptureSessionImpl(mNextSessionId++, this, surfaces, callback, executor, problem == null);
            mCurrentSession = problem == null ? session : null;
            mLock.notifyAll();
        }
        if (old != null) old.replaced();
        if (problem != null) {
            Log.e(TAG, "Session configuration failed: " + problem);
            executor.execute(() -> callback.onConfigureFailed(session));
            return;
        }
        executor.execute(() -> {
            callback.onConfigured(session);
            session.readyIfIdle();
        });
    }

    void sessionClosed(CameraCaptureSessionImpl session) {
        synchronized (mLock) {
            if (mCurrentSession == session) mCurrentSession = null;
        }
    }

    @Override public void close() {
        CameraCaptureSessionImpl session;
        int host;
        synchronized (mLock) {
            if (mClosed) return;
            mClosed = true;
            session = mCurrentSession;
            mCurrentSession = null;
            host = mHostId;
            mHostId = 0;
            mLock.notifyAll();
        }
        if (session != null) session.replaced();
        if (host > 0) a2w.CameraHost.stop(host);
        if (mOnClose != null) mOnClose.run();
        mDeviceExecutor.execute(() -> mDeviceCallback.onClosed(this));
    }
    /** (runtime) another open of the camera took it: the device is disconnected */
    public void a2w$disconnect() {
        synchronized (mLock) { if (mClosed) return; }
        close();
        mDeviceExecutor.execute(() -> mDeviceCallback.onDisconnected(this));
    }
    boolean isClosed() { synchronized (mLock) { return mClosed; } }

    static Executor executor(Handler handler) {
        if (handler == null) {
            Looper l = Looper.myLooper();
            if (l == null) throw new IllegalArgumentException("No handler given, and current thread has no looper!");
            handler = new Handler(l);
        }
        final Handler h = handler;
        return r -> { if (!h.post(r)) Log.w(TAG, "Handler is dead"); };
    }

    // ------------------------------------------------------------------ the frames
    private int mAeFrames;
    private boolean mTorch;
    /** a request a frame, as the camera's frames come */
    private void loop() {
        while (true) {
            int host;
            synchronized (mLock) {
                if (mClosed) return;
                host = mHostId;
            }
            if (!a2w.CameraHost.waitFrame(host)) {
                synchronized (mLock) { if (mClosed) return; }
                continue;
            }
            CameraCaptureSessionImpl session;
            synchronized (mLock) { session = mCurrentSession; }
            if (session == null) continue;
            CameraCaptureSessionImpl.Pending p = session.next();
            if (p == null) continue;
            long frame = ++mFrameNumber;
            long ts = System.nanoTime();
            org.teavm.jso.JSObject canvas = a2w.CameraHost.grab(host);
            Float zoomRatio = p.request.get(CaptureRequest.CONTROL_ZOOM_RATIO);
            Integer trigger = p.request.get(CaptureRequest.CONTROL_AE_PRECAPTURE_TRIGGER);
            int ae;
            if (trigger != null && trigger == CameraMetadata.CONTROL_AE_PRECAPTURE_TRIGGER_START) ae = CameraMetadata.CONTROL_AE_STATE_PRECAPTURE;
            else ae = mAeFrames++ < 3 ? CameraMetadata.CONTROL_AE_STATE_SEARCHING : CameraMetadata.CONTROL_AE_STATE_CONVERGED;
            Integer flashMode = p.request.get(CaptureRequest.FLASH_MODE);
            boolean torch = mInfo.torch && flashMode != null && flashMode == CameraMetadata.FLASH_MODE_TORCH;
            if (torch != mTorch) { mTorch = torch; a2w.CameraHost.torch(host, torch); }
            session.started(p, ts, frame);
            if (canvas != null) {
                int cw = a2w.CameraHost.width(host), ch = a2w.CameraHost.height(host);
                Bitmap src = Bitmap.wrap(canvas, cw, ch);
                for (Surface s : p.request.getTargets()) draw(src, cw, ch, s, ts, zoomRatio == null ? 1f : zoomRatio);
            }
            CameraMetadataNative result = A2wCameras.result(p.request, ts, ae);
            if (mInfo.torch) result.set(android.hardware.camera2.CaptureResult.FLASH_STATE, torch ? CameraMetadata.FLASH_STATE_FIRED : CameraMetadata.FLASH_STATE_READY);
            session.completed(p, ts, frame, result);
        }
    }

    /** the frame into the surface: the middle of the frame at the surface's aspect, zoomed by the ratio */
    private static void draw(Bitmap src, int cw, int ch, Surface s, long ts, float zoom) {
        if (s == null || !s.isValid()) return;
        try {
            int[] info = s.a2w$info();
            int w = info[0] > 0 ? info[0] : cw, h = info[1] > 0 ? info[1] : ch;
            Canvas c = s.a2w$lockCanvas(w, h);
            if (c == null) return;
            int dw = c.getWidth() > 0 ? c.getWidth() : w, dh = c.getHeight() > 0 ? c.getHeight() : h;
            // center crop to the destination's aspect, then the zoom's crop
            float sw = cw, sh = ch;
            if (sw * dh > sh * dw) sw = sh * dw / dh; else sh = sw * dh / dw;
            float z = Math.max(1f, zoom);
            sw /= z; sh /= z;
            int left = Math.round((cw - sw) / 2), top = Math.round((ch - sh) / 2);
            c.drawBitmap(src, new Rect(left, top, left + Math.round(sw), top + Math.round(sh)), new Rect(0, 0, dw, dh), null);
            s.a2w$setTimestamp(ts);
            s.unlockCanvasAndPost(c);
        } catch (RuntimeException e) {
            Log.w(TAG, "Cannot draw a frame into " + s + ": " + e);
        }
    }
}
