package android.hardware.camera2.impl;

import android.graphics.ImageFormat;
import android.graphics.Rect;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraMetadata;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.CaptureResult;
import android.hardware.camera2.params.HighSpeedVideoConfiguration;
import android.hardware.camera2.params.ReprocessFormatsMap;
import android.hardware.camera2.params.StreamConfiguration;
import android.hardware.camera2.params.StreamConfigurationDuration;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.util.Range;
import android.util.Rational;
import android.util.Size;
import android.util.SizeF;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * (hidden) The page's cameras as camera2 sees them: ids "0", "1", ... in the browser's order, each a LIMITED camera
 * (backward compatible: preview, YUV and JPEG outputs, video) with a fixed focus lens, auto exposure and white balance,
 * whose sizes are the standard ones up to the camera's largest. A camera the browser does not say faces the user is the
 * back camera (the first such one; others are external). The sensor orientation suits the screen: 90 degrees (270 for
 * a front camera) while the screen is landscape, as a phone's camera in a landscape window; 0 while it is portrait.
 */
public final class A2wCameras {
    private A2wCameras() {}

    /** a camera: its browser index and what the browser says of it */
    public static final class Info {
        public final int index;
        public final String id;
        public final int facing;
        public final int maxWidth, maxHeight;
        public final boolean torch;
        public final float maxZoom;
        public final String label;
        Info(int index, int facing, int maxWidth, int maxHeight, boolean torch, float maxZoom, String label) {
            this.index = index; this.id = Integer.toString(index); this.facing = facing; this.maxWidth = maxWidth; this.maxHeight = maxHeight;
            this.torch = torch; this.maxZoom = maxZoom; this.label = label;
        }
    }

    private static final int[][] SIZES = {
        {1920, 1080}, {1280, 960}, {1280, 720}, {1024, 768}, {800, 600}, {720, 480}, {640, 480}, {352, 288}, {320, 240}, {176, 144}};
    static final int HAL_BLOB = 0x21, HAL_PRIVATE = 0x22, HAL_YCbCr_420_888 = 0x23;

    /** the cameras the browser lists (none when the page has no camera access) */
    public static List<Info> cameras() {
        ArrayList<Info> l = new ArrayList<>();
        if (!a2w.CameraHost.available()) return l;
        try {
            JSONArray a = new JSONArray(a2w.CameraHost.list());
            boolean back = false;
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                String f = o.optString("facing", "");
                int facing;
                if ("user".equals(f)) facing = CameraMetadata.LENS_FACING_FRONT;
                else if ("environment".equals(f) || !back) { facing = CameraMetadata.LENS_FACING_BACK; }
                else facing = CameraMetadata.LENS_FACING_EXTERNAL;
                if (facing == CameraMetadata.LENS_FACING_BACK) back = true;
                int w = o.optInt("w", 0), h = o.optInt("h", 0);
                if (w <= 0 || h <= 0) { w = 1280; h = 720; }
                float zoom = 1f;
                JSONArray z = o.optJSONArray("zoom");
                if (z != null && z.length() == 2) zoom = (float) Math.max(1, z.optDouble(1, 1) / Math.max(1e-3, z.optDouble(0, 1)));
                l.add(new Info(i, facing, w, h, o.optBoolean("torch", false), zoom, o.optString("label", "")));
            }
        } catch (org.json.JSONException e) {
            android.util.Log.w("CameraManager", "Cannot list the cameras: " + e);
        }
        return l;
    }
    public static Info camera(String id) {
        for (Info i : cameras()) if (i.id.equals(id)) return i;
        return null;
    }

    /** the output sizes: the standard ones the camera reaches, largest first */
    public static List<Size> sizes(Info c) {
        ArrayList<Size> l = new ArrayList<>();
        for (int[] s : SIZES) if (s[0] <= Math.max(c.maxWidth, 640) && s[1] <= Math.max(c.maxHeight, 480)) l.add(new Size(s[0], s[1]));
        return l;
    }

    public static int sensorOrientation(Info c) {
        if (!a2w.Screen.landscape()) return 0;
        return c.facing == CameraMetadata.LENS_FACING_FRONT ? 270 : 90;
    }

    /** the camera's static metadata */
    public static CameraMetadataNative characteristics(Info c) {
        CameraMetadataNative m = new CameraMetadataNative();
        List<Size> sizes = sizes(c);
        Size largest = sizes.get(0);
        m.set(CameraCharacteristics.LENS_FACING, c.facing);
        m.set(CameraCharacteristics.SENSOR_ORIENTATION, sensorOrientation(c));
        m.set(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL, CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED);
        m.set(CameraCharacteristics.INFO_VERSION, "a2w " + (c.label.isEmpty() ? "camera" : c.label));
        m.set(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES, new int[] {CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_BACKWARD_COMPATIBLE});
        m.set(CameraCharacteristics.REQUEST_MAX_NUM_OUTPUT_RAW, 0);
        m.set(CameraCharacteristics.REQUEST_MAX_NUM_OUTPUT_PROC, 3);
        m.set(CameraCharacteristics.REQUEST_MAX_NUM_OUTPUT_PROC_STALLING, 1);
        m.set(CameraCharacteristics.REQUEST_MAX_NUM_INPUT_STREAMS, 0);
        m.set(CameraCharacteristics.REQUEST_PIPELINE_MAX_DEPTH, (byte) 4);
        m.set(CameraCharacteristics.REQUEST_PARTIAL_RESULT_COUNT, 1);
        m.set(CameraCharacteristics.SYNC_MAX_LATENCY, CameraMetadata.SYNC_MAX_LATENCY_UNKNOWN);

        // streams: YUV, JPEG and the private (preview, video) format at every size, 30 fps; JPEG stalls a frame
        ArrayList<StreamConfiguration> configs = new ArrayList<>();
        ArrayList<StreamConfigurationDuration> mins = new ArrayList<>(), stalls = new ArrayList<>();
        for (int format : new int[] {HAL_YCbCr_420_888, HAL_BLOB, HAL_PRIVATE}) {
            for (Size s : sizes) {
                configs.add(new StreamConfiguration(format, s.getWidth(), s.getHeight(), false));
                mins.add(new StreamConfigurationDuration(format, s.getWidth(), s.getHeight(), 33_333_333L));
                stalls.add(new StreamConfigurationDuration(format, s.getWidth(), s.getHeight(), format == HAL_BLOB ? 33_333_333L : 0));
            }
        }
        StreamConfigurationMap map = new StreamConfigurationMap(configs.toArray(new StreamConfiguration[0]),
                mins.toArray(new StreamConfigurationDuration[0]), stalls.toArray(new StreamConfigurationDuration[0]),
                null, null, null, null, null, null, null, null, null, null, null, null,
                new HighSpeedVideoConfiguration[0], null, false);
        m.set(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP, map);
        m.set(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM, c.maxZoom);
        m.set(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE, new Range<>(1f, c.maxZoom));
        m.set(CameraCharacteristics.SCALER_CROPPING_TYPE, CameraMetadata.SCALER_CROPPING_TYPE_CENTER_ONLY);

        // the sensor: its array is the largest size; a phone camera's physical size and lens
        m.set(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE, new Rect(0, 0, largest.getWidth(), largest.getHeight()));
        m.set(CameraCharacteristics.SENSOR_INFO_PRE_CORRECTION_ACTIVE_ARRAY_SIZE, new Rect(0, 0, largest.getWidth(), largest.getHeight()));
        m.set(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE, largest);
        m.set(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE, new SizeF(4.8f, 4.8f * largest.getHeight() / largest.getWidth()));
        m.set(CameraCharacteristics.SENSOR_INFO_TIMESTAMP_SOURCE, CameraMetadata.SENSOR_INFO_TIMESTAMP_SOURCE_UNKNOWN);
        m.set(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE, new Range<>(100_000L, 100_000_000L));
        m.set(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE, new Range<>(100, 1600));
        m.set(CameraCharacteristics.SENSOR_INFO_MAX_FRAME_DURATION, 100_000_000L);
        m.set(CameraCharacteristics.SENSOR_AVAILABLE_TEST_PATTERN_MODES, new int[] {CameraMetadata.SENSOR_TEST_PATTERN_MODE_OFF});
        m.set(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS, new float[] {3.5f});
        m.set(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES, new float[] {2.0f});
        m.set(CameraCharacteristics.LENS_INFO_AVAILABLE_FILTER_DENSITIES, new float[] {0f});
        m.set(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION, new int[] {CameraMetadata.LENS_OPTICAL_STABILIZATION_MODE_OFF});
        m.set(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE, 0f);
        m.set(CameraCharacteristics.LENS_INFO_HYPERFOCAL_DISTANCE, 0f);
        m.set(CameraCharacteristics.LENS_INFO_FOCUS_DISTANCE_CALIBRATION, CameraMetadata.LENS_INFO_FOCUS_DISTANCE_CALIBRATION_UNCALIBRATED);

        // 3A: auto exposure and white balance, a fixed focus; no regions, no locks
        m.set(CameraCharacteristics.CONTROL_AVAILABLE_MODES, new int[] {CameraMetadata.CONTROL_MODE_OFF, CameraMetadata.CONTROL_MODE_AUTO});
        m.set(CameraCharacteristics.CONTROL_AE_AVAILABLE_MODES, new int[] {CameraMetadata.CONTROL_AE_MODE_ON});
        m.set(CameraCharacteristics.CONTROL_AE_AVAILABLE_ANTIBANDING_MODES, new int[] {CameraMetadata.CONTROL_AE_ANTIBANDING_MODE_AUTO});
        @SuppressWarnings("unchecked") Range<Integer>[] fps = new Range[] {new Range<>(15, 30), new Range<>(30, 30)};
        m.set(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES, fps);
        m.set(CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE, new Range<>(0, 0));
        m.set(CameraCharacteristics.CONTROL_AE_COMPENSATION_STEP, new Rational(1, 2));
        m.set(CameraCharacteristics.CONTROL_AE_LOCK_AVAILABLE, false);
        m.set(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES, new int[] {CameraMetadata.CONTROL_AF_MODE_OFF});
        m.set(CameraCharacteristics.CONTROL_AWB_AVAILABLE_MODES, new int[] {CameraMetadata.CONTROL_AWB_MODE_AUTO});
        m.set(CameraCharacteristics.CONTROL_AWB_LOCK_AVAILABLE, false);
        m.set(CameraCharacteristics.CONTROL_AVAILABLE_EFFECTS, new int[] {CameraMetadata.CONTROL_EFFECT_MODE_OFF});
        m.set(CameraCharacteristics.CONTROL_AVAILABLE_SCENE_MODES, new int[] {CameraMetadata.CONTROL_SCENE_MODE_DISABLED});
        m.set(CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES, new int[] {CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_OFF});
        m.set(CameraCharacteristics.CONTROL_MAX_REGIONS_AE, 0);
        m.set(CameraCharacteristics.CONTROL_MAX_REGIONS_AWB, 0);
        m.set(CameraCharacteristics.CONTROL_MAX_REGIONS_AF, 0);
        m.a2w$set("android.control.maxRegions", new int[] {0, 0, 0});
        m.set(CameraCharacteristics.FLASH_INFO_AVAILABLE, c.torch);
        m.set(CameraCharacteristics.JPEG_AVAILABLE_THUMBNAIL_SIZES, new Size[] {new Size(0, 0), new Size(160, 120)});
        m.set(CameraCharacteristics.EDGE_AVAILABLE_EDGE_MODES, new int[] {CameraMetadata.EDGE_MODE_OFF, CameraMetadata.EDGE_MODE_FAST});
        m.set(CameraCharacteristics.NOISE_REDUCTION_AVAILABLE_NOISE_REDUCTION_MODES, new int[] {CameraMetadata.NOISE_REDUCTION_MODE_OFF, CameraMetadata.NOISE_REDUCTION_MODE_FAST});
        m.set(CameraCharacteristics.COLOR_CORRECTION_AVAILABLE_ABERRATION_MODES, new int[] {CameraMetadata.COLOR_CORRECTION_ABERRATION_MODE_OFF, CameraMetadata.COLOR_CORRECTION_ABERRATION_MODE_FAST});
        m.set(CameraCharacteristics.HOT_PIXEL_AVAILABLE_HOT_PIXEL_MODES, new int[] {CameraMetadata.HOT_PIXEL_MODE_FAST});
        m.set(CameraCharacteristics.SHADING_AVAILABLE_MODES, new int[] {CameraMetadata.SHADING_MODE_FAST});
        m.set(CameraCharacteristics.STATISTICS_INFO_AVAILABLE_FACE_DETECT_MODES, new int[] {CameraMetadata.STATISTICS_FACE_DETECT_MODE_OFF});
        m.set(CameraCharacteristics.STATISTICS_INFO_MAX_FACE_COUNT, 0);
        m.set(CameraCharacteristics.STATISTICS_INFO_AVAILABLE_LENS_SHADING_MAP_MODES, new int[] {CameraMetadata.STATISTICS_LENS_SHADING_MAP_MODE_OFF});
        m.set(CameraCharacteristics.STATISTICS_INFO_AVAILABLE_HOT_PIXEL_MAP_MODES, new boolean[] {false});
        m.set(CameraCharacteristics.TONEMAP_AVAILABLE_TONE_MAP_MODES, new int[] {CameraMetadata.TONEMAP_MODE_FAST});
        m.set(CameraCharacteristics.DISTORTION_CORRECTION_AVAILABLE_MODES, new int[] {CameraMetadata.DISTORTION_CORRECTION_MODE_OFF});

        // the keys the camera knows (their tags)
        m.set(CameraCharacteristics.REQUEST_AVAILABLE_REQUEST_KEYS, tags(REQUEST_KEYS));
        m.set(CameraCharacteristics.REQUEST_AVAILABLE_RESULT_KEYS, tags(RESULT_KEYS));
        m.set(CameraCharacteristics.REQUEST_AVAILABLE_SESSION_KEYS, new int[0]);
        m.set(CameraCharacteristics.REQUEST_AVAILABLE_CHARACTERISTICS_KEYS, tags(m.a2w$names().toArray(new String[0])));
        return m;
    }

    private static int[] tags(String[] names) {
        int[] t = new int[names.length];
        for (int i = 0; i < names.length; i++) t[i] = CameraMetadataNative.getTag(names[i]);
        return t;
    }

    /** the request settings a camera takes (and results report) */
    static final String[] REQUEST_KEYS = {
        "android.colorCorrection.aberrationMode", "android.control.aeAntibandingMode", "android.control.aeExposureCompensation",
        "android.control.aeLock", "android.control.aeMode", "android.control.aePrecaptureTrigger", "android.control.aeTargetFpsRange",
        "android.control.afMode", "android.control.afTrigger", "android.control.awbLock", "android.control.awbMode",
        "android.control.captureIntent", "android.control.effectMode", "android.control.mode", "android.control.sceneMode",
        "android.control.videoStabilizationMode", "android.control.zoomRatio", "android.edge.mode", "android.flash.mode",
        "android.jpeg.orientation", "android.jpeg.quality", "android.jpeg.thumbnailQuality", "android.jpeg.thumbnailSize",
        "android.jpeg.gpsLocation", "android.lens.focalLength", "android.lens.aperture", "android.lens.opticalStabilizationMode",
        "android.noiseReduction.mode", "android.scaler.cropRegion", "android.statistics.faceDetectMode", "android.sensor.testPatternMode",
        "android.hotPixel.mode", "android.shading.mode", "android.tonemap.mode", "android.distortionCorrection.mode"};
    static final String[] RESULT_KEYS;
    static {
        ArrayList<String> r = new ArrayList<>(java.util.Arrays.asList(REQUEST_KEYS));
        for (String k : new String[] {"android.control.aeState", "android.control.afState", "android.control.awbState", "android.flash.state",
                "android.lens.state", "android.lens.focusDistance", "android.sensor.timestamp", "android.sensor.frameDuration",
                "android.sensor.exposureTime", "android.sensor.sensitivity", "android.sensor.rollingShutterSkew", "android.request.pipelineDepth",
                "android.statistics.sceneFlicker", "android.statistics.faces", "android.statistics.lensShadingMapMode",
                "android.statistics.hotPixelMapMode"}) r.add(k);
        RESULT_KEYS = r.toArray(new String[0]);
    }

    /** a template's settings (CameraDevice.createCaptureRequest): ZSL and manual templates are not supported */
    public static CameraMetadataNative template(Info c, int templateType) {
        int intent;
        switch (templateType) {
            case android.hardware.camera2.CameraDevice.TEMPLATE_PREVIEW: intent = CameraMetadata.CONTROL_CAPTURE_INTENT_PREVIEW; break;
            case android.hardware.camera2.CameraDevice.TEMPLATE_STILL_CAPTURE: intent = CameraMetadata.CONTROL_CAPTURE_INTENT_STILL_CAPTURE; break;
            case android.hardware.camera2.CameraDevice.TEMPLATE_RECORD: intent = CameraMetadata.CONTROL_CAPTURE_INTENT_VIDEO_RECORD; break;
            case android.hardware.camera2.CameraDevice.TEMPLATE_VIDEO_SNAPSHOT: intent = CameraMetadata.CONTROL_CAPTURE_INTENT_VIDEO_SNAPSHOT; break;
            default: throw new IllegalArgumentException("Invalid template " + templateType);
        }
        Size largest = sizes(c).get(0);
        CameraMetadataNative m = new CameraMetadataNative();
        m.set(CaptureRequest.CONTROL_CAPTURE_INTENT, intent);
        m.set(CaptureRequest.CONTROL_MODE, CameraMetadata.CONTROL_MODE_AUTO);
        m.set(CaptureRequest.CONTROL_AE_MODE, CameraMetadata.CONTROL_AE_MODE_ON);
        m.set(CaptureRequest.CONTROL_AE_ANTIBANDING_MODE, CameraMetadata.CONTROL_AE_ANTIBANDING_MODE_AUTO);
        m.set(CaptureRequest.CONTROL_AE_EXPOSURE_COMPENSATION, 0);
        m.set(CaptureRequest.CONTROL_AE_LOCK, false);
        m.set(CaptureRequest.CONTROL_AE_PRECAPTURE_TRIGGER, CameraMetadata.CONTROL_AE_PRECAPTURE_TRIGGER_IDLE);
        m.set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, intent == CameraMetadata.CONTROL_CAPTURE_INTENT_VIDEO_RECORD ? new Range<>(30, 30) : new Range<>(15, 30));
        m.set(CaptureRequest.CONTROL_AF_MODE, CameraMetadata.CONTROL_AF_MODE_OFF);
        m.set(CaptureRequest.CONTROL_AF_TRIGGER, CameraMetadata.CONTROL_AF_TRIGGER_IDLE);
        m.set(CaptureRequest.CONTROL_AWB_MODE, CameraMetadata.CONTROL_AWB_MODE_AUTO);
        m.set(CaptureRequest.CONTROL_AWB_LOCK, false);
        m.set(CaptureRequest.CONTROL_EFFECT_MODE, CameraMetadata.CONTROL_EFFECT_MODE_OFF);
        m.set(CaptureRequest.CONTROL_SCENE_MODE, CameraMetadata.CONTROL_SCENE_MODE_DISABLED);
        m.set(CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE, CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_OFF);
        m.set(CaptureRequest.CONTROL_ZOOM_RATIO, 1f);
        m.set(CaptureRequest.COLOR_CORRECTION_ABERRATION_MODE, CameraMetadata.COLOR_CORRECTION_ABERRATION_MODE_FAST);
        m.set(CaptureRequest.EDGE_MODE, CameraMetadata.EDGE_MODE_FAST);
        m.set(CaptureRequest.NOISE_REDUCTION_MODE, CameraMetadata.NOISE_REDUCTION_MODE_FAST);
        m.set(CaptureRequest.HOT_PIXEL_MODE, CameraMetadata.HOT_PIXEL_MODE_FAST);
        m.set(CaptureRequest.SHADING_MODE, CameraMetadata.SHADING_MODE_FAST);
        m.set(CaptureRequest.TONEMAP_MODE, CameraMetadata.TONEMAP_MODE_FAST);
        m.set(CaptureRequest.FLASH_MODE, CameraMetadata.FLASH_MODE_OFF);
        m.set(CaptureRequest.JPEG_QUALITY, (byte) 95);
        m.set(CaptureRequest.JPEG_ORIENTATION, 0);
        m.set(CaptureRequest.JPEG_THUMBNAIL_QUALITY, (byte) 85);
        m.set(CaptureRequest.JPEG_THUMBNAIL_SIZE, new Size(160, 120));
        m.set(CaptureRequest.LENS_FOCAL_LENGTH, 3.5f);
        m.set(CaptureRequest.LENS_APERTURE, 2.0f);
        m.set(CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE, CameraMetadata.LENS_OPTICAL_STABILIZATION_MODE_OFF);
        m.set(CaptureRequest.SCALER_CROP_REGION, new Rect(0, 0, largest.getWidth(), largest.getHeight()));
        m.set(CaptureRequest.STATISTICS_FACE_DETECT_MODE, CameraMetadata.STATISTICS_FACE_DETECT_MODE_OFF);
        m.set(CaptureRequest.SENSOR_TEST_PATTERN_MODE, CameraMetadata.SENSOR_TEST_PATTERN_MODE_OFF);
        m.set(CaptureRequest.DISTORTION_CORRECTION_MODE, CameraMetadata.DISTORTION_CORRECTION_MODE_OFF);
        return m;
    }

    /** a frame's result: the request's settings, then what the camera reports of the frame (3A converged) */
    static CameraMetadataNative result(CaptureRequest request, long timestampNs, int aeState) {
        CameraMetadataNative m = request.getNativeCopy();
        m.set(CaptureResult.SENSOR_TIMESTAMP, timestampNs);
        m.set(CaptureResult.SENSOR_FRAME_DURATION, 33_333_333L);
        m.set(CaptureResult.SENSOR_EXPOSURE_TIME, 16_000_000L);
        m.set(CaptureResult.SENSOR_SENSITIVITY, 200);
        m.set(CaptureResult.SENSOR_ROLLING_SHUTTER_SKEW, 10_000_000L);
        m.set(CaptureResult.CONTROL_AE_STATE, aeState);
        m.set(CaptureResult.CONTROL_AF_STATE, CameraMetadata.CONTROL_AF_STATE_INACTIVE);
        m.set(CaptureResult.CONTROL_AWB_STATE, CameraMetadata.CONTROL_AWB_STATE_CONVERGED);
        m.set(CaptureResult.FLASH_STATE, CameraMetadata.FLASH_STATE_UNAVAILABLE);
        m.set(CaptureResult.LENS_STATE, CameraMetadata.LENS_STATE_STATIONARY);
        m.set(CaptureResult.LENS_FOCUS_DISTANCE, 0f);
        m.set(CaptureResult.REQUEST_PIPELINE_DEPTH, (byte) 2);
        m.set(CaptureResult.STATISTICS_SCENE_FLICKER, CameraMetadata.STATISTICS_SCENE_FLICKER_NONE);
        m.set(CaptureResult.STATISTICS_FACES, new android.hardware.camera2.params.Face[0]);
        return m;
    }
}
