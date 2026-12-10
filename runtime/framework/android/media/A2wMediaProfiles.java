package android.media;

import android.hardware.camera2.impl.A2wCameras;
import android.util.Size;
import java.util.ArrayList;
import java.util.List;

/**
 * (hidden) The media profiles (MediaProfiles, media_profiles.xml) for the page's cameras: a camcorder profile for each
 * standard quality whose size the camera makes (H.264 and AAC in MPEG-4, 30 fps, what MediaRecorder records), LOW
 * and HIGH being the smallest and the largest of them, the time-lapse ones alike; no high-speed profiles. The JPEG
 * encoding quality levels are the platform's defaults.
 */
final class A2wMediaProfiles {
    private A2wMediaProfiles() {}

    /** {quality, width, height, video bit rate} */
    private static final int[][] QUALITIES = {
        {CamcorderProfile.QUALITY_QCIF, 176, 144, 192_000},
        {CamcorderProfile.QUALITY_QVGA, 320, 240, 512_000},
        {CamcorderProfile.QUALITY_CIF, 352, 288, 1_000_000},
        {CamcorderProfile.QUALITY_480P, 720, 480, 2_000_000},
        {CamcorderProfile.QUALITY_720P, 1280, 720, 10_000_000},
        {CamcorderProfile.QUALITY_1080P, 1920, 1080, 17_000_000},
    };
    static final int DURATION = 30, AUDIO_BIT_RATE = 96_000, AUDIO_SAMPLE_RATE = 48_000, AUDIO_CHANNELS = 1, FRAME_RATE = 30;

    /** the camera's qualities ({quality, width, height, bit rate}), smallest first */
    private static List<int[]> qualities(int cameraId) {
        ArrayList<int[]> l = new ArrayList<>();
        List<A2wCameras.Info> cams = A2wCameras.cameras();
        if (cameraId < 0 || cameraId >= cams.size()) return l;
        List<Size> sizes = A2wCameras.sizes(cams.get(cameraId));
        for (int[] q : QUALITIES) if (sizes.contains(new Size(q[1], q[2]))) l.add(q);
        return l;
    }
    /** the quality's entry ({quality, width, height, bit rate}), or null */
    private static int[] entry(int cameraId, int quality) {
        List<int[]> l = qualities(cameraId);
        if (l.isEmpty()) return null;
        int base = quality >= CamcorderProfile.QUALITY_TIME_LAPSE_LOW && quality <= CamcorderProfile.QUALITY_TIME_LAPSE_8KUHD ? quality - 1000 : quality;
        if (quality >= CamcorderProfile.QUALITY_HIGH_SPEED_LOW && quality <= CamcorderProfile.QUALITY_HIGH_SPEED_4KDCI) return null;
        if (base == CamcorderProfile.QUALITY_LOW) return l.get(0);
        if (base == CamcorderProfile.QUALITY_HIGH) return l.get(l.size() - 1);
        for (int[] q : l) if (q[0] == base) return q;
        return null;
    }

    static boolean has(int cameraId, int quality) { return entry(cameraId, quality) != null; }

    static CamcorderProfile camcorder(int cameraId, int quality) {
        int[] q = entry(cameraId, quality);
        if (q == null) return null;
        return CamcorderProfile.a2w$create(DURATION, quality, MediaRecorder.OutputFormat.MPEG_4, MediaRecorder.VideoEncoder.H264, q[3], FRAME_RATE,
                q[1], q[2], MediaRecorder.AudioEncoder.AAC, AUDIO_BIT_RATE, AUDIO_SAMPLE_RATE, AUDIO_CHANNELS);
    }

    static EncoderProfiles all(int cameraId, int quality) {
        int[] q = entry(cameraId, quality);
        if (q == null) return null;
        EncoderProfiles.VideoProfile v = new EncoderProfiles.VideoProfile(MediaRecorder.VideoEncoder.H264, q[1], q[2], FRAME_RATE, q[3],
                MediaCodecInfo.CodecProfileLevel.AVCProfileBaseline);
        EncoderProfiles.AudioProfile a = new EncoderProfiles.AudioProfile(MediaRecorder.AudioEncoder.AAC, AUDIO_CHANNELS, AUDIO_SAMPLE_RATE,
                AUDIO_BIT_RATE, MediaCodecInfo.CodecProfileLevel.AACObjectLC);
        return new EncoderProfiles(DURATION, MediaRecorder.OutputFormat.MPEG_4, new EncoderProfiles.VideoProfile[] {v}, new EncoderProfiles.AudioProfile[] {a});
    }

    /** the JPEG encoding quality levels (MediaProfiles' defaults) */
    static final int[] IMAGE_QUALITY_LEVELS = {70, 80, 90};
}
