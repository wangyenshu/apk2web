package android.hardware;

import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraMetadata;
import android.hardware.camera2.impl.A2wCameras;
import android.util.Log;
import android.util.Size;
import android.view.Surface;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;

/**
 * (hidden) The native side of the legacy {@link Camera} (the JNI context and the camera service's API 1 client,
 * Camera2Client and its Parameters) over a browser camera (a2w.CameraHost): the camera opens with the Camera object
 * (the app's CAMERA permission; a camera in use cannot be opened again), and the parameters are the ones the service
 * derives from the camera's characteristics, checked as it checks them. A thread of the camera takes the camera's
 * frames: while the preview runs, each goes (cropped to the preview size's aspect, zoomed, rotated by the display
 * orientation) into the preview surface and, when the app asked, to the preview callback as NV21 or YV12 bytes; a
 * picture is the next frame, shuttered and compressed to a JPEG at the picture size, after which the preview stops.
 */
final class A2wLegacyCamera {
    private static final String TAG = "Camera-JNI";
    // the messages (frameworks/av include/camera/Camera.h)
    static final int MSG_ERROR = 0x001, MSG_SHUTTER = 0x002, MSG_FOCUS = 0x004, MSG_ZOOM = 0x008, MSG_PREVIEW_FRAME = 0x010,
            MSG_POSTVIEW_FRAME = 0x040, MSG_RAW_IMAGE = 0x080, MSG_COMPRESSED_IMAGE = 0x100, MSG_RAW_IMAGE_NOTIFY = 0x200,
            MSG_PREVIEW_METADATA = 0x400, MSG_FOCUS_MOVE = 0x800;
    private static final int NUM_ZOOM_STEPS = 100;
    private static final int MAX_PREVIEW_WIDTH = 1920, MAX_PREVIEW_HEIGHT = 1080;

    private Object mWeakThis;
    private A2wCameras.Info mInfo;
    private int mHost;
    private boolean mReleased;
    private boolean mLocked = true;
    private final Object mLock = new Object();
    private LinkedHashMap<String, String> mParams;
    private Surface mPreviewSurface;
    private boolean mOwnSurface;
    private boolean mPreviewRequested;
    private boolean mPreviewing;
    private int mPictureMsgs = -1;
    private boolean mCallbackInstalled, mCallbackManual, mOneShotArmed;
    private final ArrayDeque<byte[]> mBuffers = new ArrayDeque<>();
    private boolean mShutterSound = true;
    private int mDisplayOrientation;
    private int mAudioRestriction;
    private boolean mFocusMoveMessages;
    private Thread mThread;

    // ------------------------------------------------------------------ cameras
    static int numberOfCameras() { return A2wCameras.cameras().size(); }

    static A2wCameras.Info info(int cameraId) {
        List<A2wCameras.Info> l = A2wCameras.cameras();
        return cameraId < 0 || cameraId >= l.size() ? null : l.get(cameraId);
    }
    static void cameraInfo(int cameraId, Camera.CameraInfo cameraInfo) {
        A2wCameras.Info c = info(cameraId);
        if (c == null) throw new RuntimeException("Unknown camera ID");
        cameraInfo.facing = c.facing == CameraMetadata.LENS_FACING_FRONT ? Camera.CameraInfo.CAMERA_FACING_FRONT : Camera.CameraInfo.CAMERA_FACING_BACK;
        cameraInfo.orientation = A2wCameras.sensorOrientation(c);
        cameraInfo.canDisableShutterSound = true;
    }

    /** connects to the camera: 0, or -EACCES when the app may not (no permission, in use, the browser refused) */
    int setup(Object weakThis, int cameraId, Context context) {
        A2wCameras.Info c = info(cameraId);
        if (c == null) return -android.system.OsConstants.EACCES;
        if (context.checkSelfPermission(android.Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            Log.e(TAG, "Permission Denial: can't use the camera pid=" + android.os.Process.myPid() + ", uid=" + android.os.Process.myUid());
            return -android.system.OsConstants.EACCES;
        }
        if (!android.hardware.camera2.CameraManager.a2w$claim(c.id, this, this::evicted, false)) {
            Log.e(TAG, "Camera \"" + c.id + "\" is already open");
            return -android.system.OsConstants.EACCES;
        }
        mWeakThis = weakThis;
        mInfo = c;
        mParams = initialParameters(c);
        Size largest = A2wCameras.sizes(c).get(0);
        String r = a2w.CameraHost.start(c.index, Math.min(largest.getWidth(), 1280), Math.min(largest.getHeight(), 720), 30);
        int id = 0;
        try { if (r != null && !r.isEmpty()) id = new org.json.JSONObject(r).getInt("id"); } catch (org.json.JSONException e) { }
        if (id <= 0) {
            android.hardware.camera2.CameraManager.a2w$release(c.id, this);
            return -android.system.OsConstants.EACCES;
        }
        mHost = id;
        mThread = new Thread(this::loop, "Camera-" + c.id);
        mThread.start();
        return 0;
    }

    /** a camera2 client took the camera: the legacy client is told so and is disconnected */
    private void evicted() {
        post(MSG_ERROR, Camera.CAMERA_ERROR_EVICTED, 0, null);
        disconnect();
    }
    private void disconnect() {
        int host;
        synchronized (mLock) {
            if (mReleased) return;
            mReleased = true;
            host = mHost;
            mHost = 0;
            mPreviewing = false;
            mLock.notifyAll();
        }
        if (host > 0) a2w.CameraHost.stop(host);
        releaseOwnSurface();
    }
    void release() {
        boolean was;
        synchronized (mLock) { was = !mReleased && mInfo != null; }
        disconnect();
        if (was) android.hardware.camera2.CameraManager.a2w$release(mInfo.id, this);
    }
    void check() {
        synchronized (mLock) {
            if (mReleased || mInfo == null) throw new RuntimeException("Camera is being used after Camera.release() was called");
        }
    }

    void lock() { check(); mLocked = true; }
    void unlock() { check(); mLocked = false; }
    void reconnect() throws java.io.IOException {
        synchronized (mLock) { if (mReleased || mInfo == null) throw new java.io.IOException("reconnect failed"); }
        mLocked = true;
    }
    /** (runtime) whether a media recorder may use the camera (unlocked) */
    boolean a2w$unlocked() { return !mLocked; }
    A2wCameras.Info a2w$info() { return mInfo; }
    int a2w$host() { return mHost; }

    // ------------------------------------------------------------------ the preview
    void setPreviewSurface(Surface surface) throws java.io.IOException {
        check();
        if (surface != null && !surface.isValid()) throw new java.io.IOException("setPreviewTexture failed");
        releaseOwnSurface();
        synchronized (mLock) { mPreviewSurface = surface; mOwnSurface = false; startIfRequested(); }
    }
    void setPreviewTexture(SurfaceTexture texture) throws java.io.IOException {
        check();
        if (texture != null && texture.isReleased()) throw new IllegalArgumentException("SurfaceTexture already released in setPreviewTexture");
        releaseOwnSurface();
        synchronized (mLock) {
            mPreviewSurface = texture == null ? null : new Surface(texture);
            mOwnSurface = texture != null;
            startIfRequested();
        }
    }
    private void releaseOwnSurface() {
        Surface s;
        synchronized (mLock) { s = mOwnSurface ? mPreviewSurface : null; if (s != null) { mPreviewSurface = null; mOwnSurface = false; } }
        if (s != null) s.release();
    }
    private void startIfRequested() {
        if (mPreviewRequested && mPreviewSurface != null) { mPreviewing = true; mLock.notifyAll(); }
    }
    void setPreviewCallbackSurface(Surface s) throws java.io.IOException {
        check();
        // (the preview callback surface: the frames go to it as they go to the preview)
        if (s != null && !s.isValid()) throw new java.io.IOException("setPreviewCallbackTarget failed");
        synchronized (mLock) { mCallbackSurface = s; }
    }
    private Surface mCallbackSurface;

    /** starts the preview: with no preview surface yet, it waits for one (as the service does) */
    void startPreview() {
        check();
        synchronized (mLock) {
            mPictureMsgs = -1;
            mPreviewRequested = true;
            if (mPreviewSurface != null || mCallbackInstalled || mCallbackSurface != null) mPreviewing = true;
            mLock.notifyAll();
        }
    }
    void stopPreview() {
        check();
        synchronized (mLock) { mPreviewRequested = false; mPreviewing = false; mPictureMsgs = -1; }
    }
    boolean previewEnabled() {
        check();
        synchronized (mLock) { return mPreviewing; }
    }
    void setHasPreviewCallback(boolean installed, boolean manualBuffer) {
        check();
        synchronized (mLock) {
            mCallbackInstalled = installed;
            mCallbackManual = installed && manualBuffer;
            mOneShotArmed = installed && !manualBuffer;
            if (!installed || !manualBuffer) mBuffers.clear();
            if (installed && mPreviewRequested) mPreviewing = true;
        }
    }
    void addCallbackBuffer(byte[] buffer, int msgType) {
        check();
        if (buffer == null) return;
        synchronized (mLock) { if (msgType == MSG_PREVIEW_FRAME) mBuffers.add(buffer); }
    }

    // ------------------------------------------------------------------ focus, zoom, faces, sounds
    void autoFocus() {
        check();
        // fixed focus: the focus is done at once, successfully (as the service answers for fixed-focus cameras)
        post(MSG_FOCUS, 1, 0, null);
    }
    void cancelAutoFocus() { check(); }
    void enableFocusMoveCallback(int enable) { check(); mFocusMoveMessages = enable != 0; }
    /** (smooth zoom is not supported: the service answers it without zooming) */
    void startSmoothZoom(int value) {
        check();
        int max = intParam("max-zoom", 0);
        if (value < 0 || value > max) throw new IllegalArgumentException("invalid zoom value=" + value);
    }
    void stopSmoothZoom() { check(); }
    void setDisplayOrientation(int degrees) {
        check();
        if (degrees != 0 && degrees != 90 && degrees != 180 && degrees != 270) throw new RuntimeException("set display orientation failed");
        mDisplayOrientation = degrees;
    }
    boolean enableShutterSound(boolean enabled) { check(); mShutterSound = enabled; return true; }
    void startFaceDetection(int type) {
        check();
        if (intParam(type == 0 ? "max-num-detected-faces-hw" : "max-num-detected-faces-sw", 0) == 0) {
            throw new IllegalArgumentException("invalid face detection type=" + type);
        }
    }
    void stopFaceDetection() { check(); }
    void setAudioRestriction(int mode) {
        check();
        if (mode < 0 || mode > 3) throw new RuntimeException("Illegal argument or low-level eror");
        mAudioRestriction = mode;
    }
    int getAudioRestriction() { check(); return mAudioRestriction; }

    // ------------------------------------------------------------------ pictures
    void takePicture(int msgType) {
        check();
        synchronized (mLock) {
            if (!mPreviewing || mPictureMsgs >= 0) throw new RuntimeException("takePicture failed");
            mPictureMsgs = msgType;
            mLock.notifyAll();
        }
    }

    // ------------------------------------------------------------------ parameters
    String getParameters() {
        check();
        synchronized (mLock) { return flatten(mParams); }
    }
    void setParameters(String flat) {
        check();
        LinkedHashMap<String, String> p = unflatten(flat);
        synchronized (mLock) {
            String problem = validate(p);
            if (problem != null) {
                Log.e(TAG, "setParameters: " + problem);
                throw new RuntimeException("setParameters failed");
            }
            // the derived keys stay the service's
            for (String k : READ_ONLY) { if (mParams.containsKey(k)) p.put(k, mParams.get(k)); else p.remove(k); }
            mParams = p;
        }
    }
    private static final String[] READ_ONLY = {"preview-size-values", "video-size-values", "preferred-preview-size-for-video",
        "preview-format-values", "preview-frame-rate-values", "preview-fps-range-values", "picture-size-values", "picture-format-values",
        "jpeg-thumbnail-size-values", "whitebalance-values", "effect-values", "antibanding-values", "scene-mode-values", "flash-mode-values",
        "focus-mode-values", "max-num-focus-areas", "max-exposure-compensation", "min-exposure-compensation", "exposure-compensation-step",
        "auto-exposure-lock-supported", "auto-whitebalance-lock-supported", "max-num-metering-areas", "zoom-ratios", "zoom-supported",
        "max-zoom", "smooth-zoom-supported", "focus-distances", "max-num-detected-faces-hw", "max-num-detected-faces-sw",
        "video-frame-format", "video-snapshot-supported", "video-stabilization-supported", "focal-length", "horizontal-view-angle",
        "vertical-view-angle"};

    /** what the service refuses (Parameters::set), or null */
    private String validate(LinkedHashMap<String, String> p) {
        String ps = p.get("preview-size");
        if (!inList(ps, mParams.get("preview-size-values"))) return "preview size " + ps + " is not supported";
        if (mPreviewing && !ps.equals(mParams.get("preview-size"))) return "Preview size cannot be updated when preview is active!";
        if (!inList(p.get("preview-format"), mParams.get("preview-format-values"))) return "preview format " + p.get("preview-format") + " is not supported";
        String range = p.get("preview-fps-range");
        if (range != null && !mParams.get("preview-fps-range-values").contains("(" + range + ")")) return "preview fps range " + range + " is not supported";
        String rate = p.get("preview-frame-rate");
        if (rate != null && !inList(rate, mParams.get("preview-frame-rate-values"))) return "preview frame rate " + rate + " is not supported";
        if (!inList(p.get("picture-size"), mParams.get("picture-size-values"))) return "picture size " + p.get("picture-size") + " is not supported";
        if (!"jpeg".equals(p.get("picture-format"))) return "picture format " + p.get("picture-format") + " is not supported";
        String thumb = p.get("jpeg-thumbnail-width") + "x" + p.get("jpeg-thumbnail-height");
        if (!inList(thumb, mParams.get("jpeg-thumbnail-size-values"))) return "thumbnail size " + thumb + " is not supported";
        int q = intOf(p.get("jpeg-quality"), -1), tq = intOf(p.get("jpeg-thumbnail-quality"), -1);
        if (q < 1 || q > 100 || tq < 1 || tq > 100) return "JPEG quality " + q + "/" + tq + " out of range";
        int rot = intOf(p.get("rotation"), -1);
        if (rot != 0 && rot != 90 && rot != 180 && rot != 270) return "rotation " + p.get("rotation") + " is invalid";
        for (String[] k : new String[][] {{"whitebalance", "whitebalance-values"}, {"effect", "effect-values"}, {"antibanding", "antibanding-values"},
                {"scene-mode", "scene-mode-values"}, {"flash-mode", "flash-mode-values"}, {"focus-mode", "focus-mode-values"}}) {
            String v = p.get(k[0]);
            if (v == null && !mParams.containsKey(k[0])) continue;
            if (!inList(v, mParams.get(k[1]))) return k[0] + " " + v + " is not supported";
        }
        int ec = intOf(p.get("exposure-compensation"), 0);
        if (ec < intOf(mParams.get("min-exposure-compensation"), 0) || ec > intOf(mParams.get("max-exposure-compensation"), 0)) return "exposure compensation " + ec + " out of range";
        if ("true".equals(p.get("zoom-supported")) || mParams.containsKey("zoom")) {
            int z = intOf(p.get("zoom"), 0);
            if (z < 0 || z > intOf(mParams.get("max-zoom"), 0)) return "zoom " + z + " out of range";
        }
        if (areas(p.get("focus-areas")) > intOf(mParams.get("max-num-focus-areas"), 0)) return "too many focus areas";
        if (areas(p.get("metering-areas")) > intOf(mParams.get("max-num-metering-areas"), 0)) return "too many metering areas";
        String vs = p.get("video-size");
        if (vs != null && !inList(vs, mParams.get("video-size-values"))) return "video size " + vs + " is not supported";
        if ("true".equals(p.get("video-stabilization")) && !"true".equals(mParams.get("video-stabilization-supported"))) return "video stabilization is not supported";
        return null;
    }
    private static boolean inList(String v, String list) {
        if (v == null || list == null) return false;
        for (String s : list.split(",")) if (s.equals(v)) return true;
        return false;
    }
    /** the areas in a "(l,t,r,b,w),..." list, not counting the empty one */
    private static int areas(String s) {
        if (s == null || s.isEmpty() || s.equals("(0,0,0,0,0)")) return 0;
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == '(') n++;
        return n;
    }
    private static int intOf(String s, int def) {
        if (s == null) return def;
        try { return Integer.parseInt(s.trim()); } catch (NumberFormatException e) { return def; }
    }
    private int intParam(String key, int def) { synchronized (mLock) { return intOf(mParams.get(key), def); } }
    private static String flatten(LinkedHashMap<String, String> p) {
        StringBuilder b = new StringBuilder();
        for (java.util.Map.Entry<String, String> e : p.entrySet()) {
            if (b.length() > 0) b.append(';');
            b.append(e.getKey()).append('=').append(e.getValue());
        }
        return b.toString();
    }
    private static LinkedHashMap<String, String> unflatten(String flat) {
        LinkedHashMap<String, String> p = new LinkedHashMap<>();
        if (flat == null) return p;
        for (String kv : flat.split(";")) {
            int eq = kv.indexOf('=');
            if (eq <= 0) continue;
            p.put(kv.substring(0, eq), kv.substring(eq + 1));
        }
        return p;
    }

    /** the parameters the service derives from the camera's characteristics (Parameters::initialize) */
    static LinkedHashMap<String, String> initialParameters(A2wCameras.Info c) {
        LinkedHashMap<String, String> p = new LinkedHashMap<>();
        List<Size> sizes = A2wCameras.sizes(c);
        ArrayList<Size> preview = new ArrayList<>();
        for (Size s : sizes) if (s.getWidth() <= MAX_PREVIEW_WIDTH && s.getHeight() <= MAX_PREVIEW_HEIGHT) preview.add(s);
        Size initial = null;
        for (Size s : preview) if (initial == null || (s.getWidth() >= initial.getWidth() && s.getHeight() >= initial.getHeight())) initial = s;
        p.put("preview-size", initial.getWidth() + "x" + initial.getHeight());
        p.put("video-size", initial.getWidth() + "x" + initial.getHeight());
        p.put("preferred-preview-size-for-video", initial.getWidth() + "x" + initial.getHeight());
        p.put("preview-size-values", join(preview));
        p.put("video-size-values", join(preview));
        p.put("preview-format", "yuv420sp");
        p.put("preview-format-values", "yuv420sp,yuv420p");
        p.put("preview-frame-rate", "30");
        p.put("preview-fps-range", "15000,30000");
        p.put("preview-fps-range-values", "(15000,30000),(30000,30000)");
        p.put("preview-frame-rate-values", "15,30");
        Size largest = sizes.get(0);
        p.put("picture-size", largest.getWidth() + "x" + largest.getHeight());
        p.put("picture-size-values", join(sizes));
        p.put("picture-format", "jpeg");
        p.put("picture-format-values", "jpeg");
        p.put("jpeg-thumbnail-width", "160");
        p.put("jpeg-thumbnail-height", "120");
        p.put("jpeg-thumbnail-size-values", "160x120,0x0");
        p.put("jpeg-thumbnail-quality", "90");
        p.put("jpeg-quality", "90");
        p.put("rotation", "0");
        p.put("whitebalance", "auto");
        p.put("whitebalance-values", "auto");
        p.put("effect", "none");
        p.put("effect-values", "none");
        p.put("antibanding", "auto");
        p.put("antibanding-values", "off,50hz,60hz,auto");
        p.put("scene-mode", "auto");
        p.put("scene-mode-values", "auto");
        if (c.torch) {
            p.put("flash-mode", "off");
            p.put("flash-mode-values", "off,torch");
        } else {
            p.put("flash-mode-values", "off");
        }
        p.put("focus-mode", "fixed");
        p.put("focus-mode-values", "fixed");
        p.put("max-num-focus-areas", "0");
        p.put("focus-areas", "(0,0,0,0,0)");
        p.put("focal-length", "4.38");
        p.put("horizontal-view-angle", String.format(Locale.US, "%.1f", 2 * Math.toDegrees(Math.atan(4.8 / (2 * 4.38)))));
        p.put("vertical-view-angle", String.format(Locale.US, "%.1f", 2 * Math.toDegrees(Math.atan(4.8 * largest.getHeight() / largest.getWidth() / (2 * 4.38)))));
        p.put("exposure-compensation", "0");
        p.put("max-exposure-compensation", "0");
        p.put("min-exposure-compensation", "0");
        p.put("exposure-compensation-step", "0.333333");
        p.put("auto-exposure-lock", "false");
        p.put("auto-exposure-lock-supported", "true");
        p.put("auto-whitebalance-lock", "false");
        p.put("auto-whitebalance-lock-supported", "true");
        p.put("max-num-metering-areas", "0");
        p.put("metering-areas", "(0,0,0,0,0)");
        if (Math.abs(c.maxZoom - 1f) > 0.00001f) {
            StringBuilder ratios = new StringBuilder();
            float zoom = 1f, inc = (c.maxZoom - 1f) / (NUM_ZOOM_STEPS - 1);
            int previous = -1, steps = 0;
            for (int i = 0; i < NUM_ZOOM_STEPS; i++, zoom += inc) {
                int cur = (int) (zoom * 100);
                if (cur == previous) continue;
                if (ratios.length() > 0) ratios.append(',');
                ratios.append(cur);
                previous = cur;
                steps++;
            }
            p.put("zoom", "0");
            p.put("zoom-ratios", ratios.toString());
            p.put("zoom-supported", "true");
            p.put("max-zoom", Integer.toString(steps - 1));
        } else {
            p.put("zoom-supported", "false");
        }
        p.put("smooth-zoom-supported", "false");
        p.put("focus-distances", "Infinity,Infinity,Infinity");
        p.put("max-num-detected-faces-hw", "0");
        p.put("max-num-detected-faces-sw", "0");
        p.put("video-frame-format", "android-opaque");
        p.put("recording-hint", "false");
        p.put("video-snapshot-supported", "true");
        p.put("video-stabilization", "false");
        p.put("video-stabilization-supported", "false");
        return p;
    }
    private static String join(List<Size> l) {
        StringBuilder b = new StringBuilder();
        for (Size s : l) { if (b.length() > 0) b.append(','); b.append(s.getWidth()).append('x').append(s.getHeight()); }
        return b.toString();
    }
    private static int[] size(String s) {
        int x = s.indexOf('x');
        return new int[] {Integer.parseInt(s.substring(0, x)), Integer.parseInt(s.substring(x + 1))};
    }

    // ------------------------------------------------------------------ the frames
    private void post(int what, int arg1, int arg2, Object obj) {
        Object w = mWeakThis;
        if (w != null) Camera.postEventFromNative(w, what, arg1, arg2, obj);
    }

    /** the zoom of the parameters (its ratio) */
    private float zoomRatio(LinkedHashMap<String, String> p) {
        String ratios = p.get("zoom-ratios");
        if (ratios == null) return 1f;
        String[] r = ratios.split(",");
        int z = Math.max(0, Math.min(r.length - 1, intOf(p.get("zoom"), 0)));
        return intOf(r[z], 100) / 100f;
    }

    private void loop() {
        boolean torch = false;
        while (true) {
            int host;
            synchronized (mLock) {
                if (mReleased) return;
                host = mHost;
            }
            if (!a2w.CameraHost.waitFrame(host)) continue;
            boolean previewing, armed, manual, shutterSound;
            int picture, orientation;
            Surface target, callbackSurface;
            LinkedHashMap<String, String> p;
            synchronized (mLock) {
                if (mReleased) return;
                previewing = mPreviewing;
                picture = mPictureMsgs;
                target = mPreviewSurface;
                callbackSurface = mCallbackSurface;
                armed = mCallbackInstalled && (mCallbackManual ? !mBuffers.isEmpty() : mOneShotArmed);
                manual = mCallbackManual;
                p = mParams;
                orientation = mDisplayOrientation;
                shutterSound = mShutterSound;
            }
            if (!previewing) continue;
            boolean wantTorch = mInfo.torch && "torch".equals(p.get("flash-mode"));
            if (wantTorch != torch) { torch = wantTorch; a2w.CameraHost.torch(host, torch); }
            org.teavm.jso.JSObject canvas = a2w.CameraHost.grab(host);
            if (canvas == null) continue;
            int cw = a2w.CameraHost.width(host), ch = a2w.CameraHost.height(host);
            Bitmap src = Bitmap.wrap(canvas, cw, ch);
            float zoom = zoomRatio(p);
            int[] ps = size(p.get("preview-size"));
            long ts = System.nanoTime();
            if (picture >= 0) {
                picture(src, cw, ch, p, zoom, picture, shutterSound);
                continue;
            }
            if (target != null) drawPreview(src, cw, ch, target, ps[0], ps[1], zoom, orientation, ts);
            if (callbackSurface != null) drawPreview(src, cw, ch, callbackSurface, ps[0], ps[1], zoom, 0, ts);
            if (armed) {
                boolean yv12 = "yuv420p".equals(p.get("preview-format"));
                byte[] data = frameBytes(src, cw, ch, ps[0], ps[1], zoom, yv12);
                byte[] out = data;
                if (manual) {
                    out = null;
                    synchronized (mLock) {
                        while (!mBuffers.isEmpty()) {
                            byte[] b = mBuffers.poll();
                            if (b.length >= data.length) { out = b; break; }
                            Log.e(TAG, "Callback buffer was too small! Expected " + data.length + " bytes, but got " + b.length + " bytes!");
                        }
                    }
                    if (out != null) System.arraycopy(data, 0, out, 0, data.length);
                } else {
                    synchronized (mLock) { mOneShotArmed = false; }
                }
                if (out != null) post(MSG_PREVIEW_FRAME, 0, 0, out);
            }
        }
    }

    /** the middle of the frame at the aspect, zoomed */
    private static Rect crop(int cw, int ch, int w, int h, float zoom) {
        float sw = cw, sh = ch;
        if (sw * h > sh * w) sw = sh * w / h; else sh = sw * h / w;
        float z = Math.max(1f, zoom);
        sw /= z; sh /= z;
        int left = Math.round((cw - sw) / 2), top = Math.round((ch - sh) / 2);
        return new Rect(left, top, left + Math.round(sw), top + Math.round(sh));
    }

    /** a preview frame into the surface: the preview size's crop, rotated by the display orientation (a front camera's mirrored) */
    private void drawPreview(Bitmap src, int cw, int ch, Surface s, int pw, int ph, float zoom, int orientation, long ts) {
        if (!s.isValid()) return;
        try {
            // the buffer is the preview size as the sensor sees it; the display orientation turns it for the screen
            boolean turned = orientation == 90 || orientation == 270;
            int bw = turned ? ph : pw, bh = turned ? pw : ph;
            Canvas c = s.a2w$lockCanvas(bw, bh);
            if (c == null) return;
            int dw = c.getWidth() > 0 ? c.getWidth() : bw, dh = c.getHeight() > 0 ? c.getHeight() : bh;
            int expected = expectedOrientation();
            int rot = ((orientation - expected) % 360 + 360) % 360;
            c.save();
            c.translate(dw / 2f, dh / 2f);
            if (mInfo.facing == CameraMetadata.LENS_FACING_FRONT) c.scale(-1, 1);
            c.rotate(rot);
            boolean swap = rot == 90 || rot == 270;
            int fw = swap ? dh : dw, fh = swap ? dw : dh;
            c.drawBitmap(src, crop(cw, ch, pw, ph, zoom), new Rect(-fw / 2, -fh / 2, fw - fw / 2, fh - fh / 2), PAINT);
            c.restore();
            s.a2w$setTimestamp(ts);
            s.unlockCanvasAndPost(c);
        } catch (RuntimeException e) {
            Log.w(TAG, "Cannot draw a preview frame: " + e);
        }
    }
    private static final Paint PAINT = new Paint(Paint.FILTER_BITMAP_FLAG);

    /**
     * the display orientation that shows the browser's (upright) frames upright: what an app computes from the camera's
     * orientation and the display's rotation (the camera documentation's setCameraDisplayOrientation)
     */
    private int expectedOrientation() {
        int degrees = 0;
        try {
            android.view.WindowManager wm = a2w.ActivityThread.baseContext().getSystemService(android.view.WindowManager.class);
            degrees = wm.getDefaultDisplay().getRotation() * 90;
        } catch (RuntimeException e) { }
        int orientation = A2wCameras.sensorOrientation(mInfo);
        if (mInfo.facing == CameraMetadata.LENS_FACING_FRONT) return (360 - (orientation + degrees) % 360) % 360;
        return (orientation - degrees + 360) % 360;
    }

    /** a preview frame's bytes: NV21 (Y, then V and U interleaved) or YV12 (Y, V, U; strides 16-aligned) */
    private static byte[] frameBytes(Bitmap src, int cw, int ch, int w, int h, float zoom, boolean yv12) {
        Bitmap bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        new Canvas(bm).drawBitmap(src, crop(cw, ch, w, h, zoom), new Rect(0, 0, w, h), PAINT);
        int[] px = new int[w * h];
        bm.getPixels(px, 0, w, 0, 0, w, h);
        bm.recycle();
        int cw2 = (w + 1) / 2, ch2 = (h + 1) / 2;
        byte[] y = new byte[w * h], u = new byte[cw2 * ch2], v = new byte[cw2 * ch2];
        a2w.media.Images.rgbToYuv(px, w, h, y, u, v);
        if (!yv12) {
            byte[] out = new byte[w * h + 2 * cw2 * ch2];
            System.arraycopy(y, 0, out, 0, y.length);
            int o = w * h;
            for (int i = 0; i < u.length; i++) { out[o++] = v[i]; out[o++] = u[i]; }
            return out;
        }
        int ys = (w + 15) & ~15, cs = ((ys / 2) + 15) & ~15;
        byte[] out = new byte[ys * h + 2 * cs * ch2];
        for (int j = 0; j < h; j++) System.arraycopy(y, j * w, out, j * ys, w);
        int vo = ys * h, uo = vo + cs * ch2;
        for (int j = 0; j < ch2; j++) {
            System.arraycopy(v, j * cw2, out, vo + j * cs, cw2);
            System.arraycopy(u, j * cw2, out, uo + j * cs, cw2);
        }
        return out;
    }

    /** the picture: shutter, raw (none: null data), the JPEG; then the preview stops */
    private void picture(Bitmap src, int cw, int ch, LinkedHashMap<String, String> p, float zoom, int msgs, boolean shutterSound) {
        if ((msgs & MSG_SHUTTER) != 0) {
            if (shutterSound) {
                try { new android.media.MediaActionSound().play(android.media.MediaActionSound.SHUTTER_CLICK); } catch (RuntimeException e) { }
            }
            post(MSG_SHUTTER, 0, 0, null);
        }
        if ((msgs & MSG_RAW_IMAGE) != 0) post(MSG_RAW_IMAGE, 0, 0, null);
        byte[] jpeg = null;
        if ((msgs & MSG_COMPRESSED_IMAGE) != 0) {
            int[] size = size(p.get("picture-size"));
            Bitmap bm = Bitmap.createBitmap(size[0], size[1], Bitmap.Config.ARGB_8888);
            new Canvas(bm).drawBitmap(src, crop(cw, ch, size[0], size[1], zoom), new Rect(0, 0, size[0], size[1]), PAINT);
            int rotation = intOf(p.get("rotation"), 0);
            if (rotation != 0) {
                Matrix m = new Matrix();
                m.postRotate(rotation);
                Bitmap r = Bitmap.createBitmap(bm, 0, 0, size[0], size[1], m, true);
                bm.recycle();
                bm = r;
            }
            java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
            bm.compress(Bitmap.CompressFormat.JPEG, Math.max(1, Math.min(100, intOf(p.get("jpeg-quality"), 90))), o);
            bm.recycle();
            jpeg = o.toByteArray();
        }
        synchronized (mLock) {
            mPictureMsgs = -1;
            mPreviewing = false;
            mPreviewRequested = false;
        }
        if (jpeg != null) post(MSG_COMPRESSED_IMAGE, 0, 0, jpeg);
    }
}
