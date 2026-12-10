package android.hardware.camera2.utils;

import android.graphics.ImageFormat;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.util.Range;
import android.util.Size;
import android.view.Surface;
import java.util.Collection;
import java.util.List;

/**
 * (hidden) What a camera asks of an output surface (AOSP's SurfaceUtils, its native queries answered by the surface's
 * consumer here): its size, format, data space and use.
 */
public class SurfaceUtils {
    private static final int BAD_VALUE = -22;
    private static final int HAL_DATASPACE_JFIF = 0x8C20000;
    private static final int HAL_DATASPACE_UNKNOWN = 0;
    private static final int HAL_DATASPACE_V0_JFIF = 0x8C20000;

    private static int[] info(Surface surface) {
        if (surface == null) throw new NullPointerException("surface must not be null");
        if (!surface.isValid()) throw new IllegalArgumentException("Surface was abandoned");
        return surface.a2w$info();
    }
    public static boolean isSurfaceForPreview(Surface surface) { return info(surface)[3] == 1; }
    public static boolean isSurfaceForHwVideoEncoder(Surface surface) { return info(surface)[3] == 2; }
    public static long getSurfaceId(Surface surface) {
        if (surface == null) throw new NullPointerException("surface must not be null");
        return System.identityHashCode(surface);
    }
    public static long getSurfaceUsage(Surface surface) {
        int kind = info(surface)[3];
        // GRALLOC usage: texture and composer for previews, the video encoder's, CPU reads for readers
        return kind == 1 ? 0x100 | 0x800 : kind == 2 ? 0x10000 : kind == 3 ? 0x3 : 0;
    }
    public static Size getSurfaceSize(Surface surface) {
        int[] i = info(surface);
        return new Size(i[0], i[1]);
    }
    public static int getSurfaceFormat(Surface surface) { return info(surface)[2]; }
    public static int detectSurfaceFormat(Surface surface) { return getSurfaceFormat(surface); }
    public static int getSurfaceDataspace(Surface surface) {
        return info(surface)[2] == 0x21 ? HAL_DATASPACE_V0_JFIF : HAL_DATASPACE_UNKNOWN;
    }
    /** whether the consumer takes buffers of any size (the GPU's: a preview or an encoder's surface) */
    public static boolean isFlexibleConsumer(Surface output) {
        int kind = info(output)[3];
        return kind == 1 || kind == 2;
    }

    public static void checkConstrainedHighSpeedSurfaces(Collection<Surface> surfaces, Range<Integer> fpsRange, StreamConfigurationMap config) {
        if (surfaces == null || surfaces.size() == 0 || surfaces.size() > 2) {
            throw new IllegalArgumentException("Output target surface list must not be null and the size must be 1 or 2");
        }
        List<Size> highSpeedSizes = null;
        if (fpsRange == null) {
            highSpeedSizes = java.util.Arrays.asList(config.getHighSpeedVideoSizes());
        } else {
            Range<Integer>[] highSpeedFpsRanges = config.getHighSpeedVideoFpsRanges();
            if (!java.util.Arrays.asList(highSpeedFpsRanges).contains(fpsRange)) {
                throw new IllegalArgumentException("Fps range " + fpsRange.toString() + " in the request is not a supported high speed fps range "
                        + java.util.Arrays.toString(highSpeedFpsRanges));
            }
            highSpeedSizes = java.util.Arrays.asList(config.getHighSpeedVideoSizesFor(fpsRange));
        }
        for (Surface surface : surfaces) {
            if (!isSurfaceForPreview(surface) && !isSurfaceForHwVideoEncoder(surface)) {
                throw new IllegalArgumentException("Surface must be either preview or video encoder surface");
            }
            Size surfaceSize = getSurfaceSize(surface);
            if (!highSpeedSizes.contains(surfaceSize)) {
                throw new IllegalArgumentException("Surface size " + surfaceSize.toString() + " is not part of the high speed supported size list "
                        + java.util.Arrays.toString(highSpeedSizes.toArray()));
            }
        }
    }
}
