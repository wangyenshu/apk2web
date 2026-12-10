package com.a2w.jnitest;

import android.graphics.Bitmap;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMetadataRetriever;
import android.media.MediaMuxer;
import android.media.ThumbnailUtils;
import android.os.Handler;
import android.os.Looper;
import android.util.Size;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;

/** MediaExtractor over MP4, WebM, MP3, Ogg (Vorbis, Opus), FLAC, WAV and ADTS; MediaMuxer; MediaMetadataRetriever. */
final class MediaFileChecks {
  private MediaFileChecks() {}

  static final String TITLE = "media files: MediaExtractor, MediaMuxer, MediaMetadataRetriever, ThumbnailUtils";

  static File copy(MainActivity t, String name) throws Exception {
    File f = new File(t.getCacheDir(), name);
    try (InputStream in = t.getAssets().open("media/" + name); FileOutputStream out = new FileOutputStream(f)) {
      byte[] b = new byte[8192];
      for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
    }
    return f;
  }

  /** the track's samples: [count, first size, sync count, bytes] (selecting only that track) */
  static long[] walk(MediaExtractor x, int track) {
    for (int i = 0; i < x.getTrackCount(); i++) x.unselectTrack(i);
    x.selectTrack(track);
    x.seekTo(0, MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
    ByteBuffer buf = ByteBuffer.allocate(64 * 1024);
    long n = 0, first = -1, sync = 0, bytes = 0;
    while (true) {
      int size = x.readSampleData(buf, 0);
      if (size < 0) break;
      if (first < 0) first = size;
      if ((x.getSampleFlags() & MediaExtractor.SAMPLE_FLAG_SYNC) != 0) sync++;
      n++; bytes += size;
      x.advance();
    }
    return new long[] {n, first, sync, bytes};
  }

  static String mime(MediaExtractor x, int i) { return x.getTrackFormat(i).getString(MediaFormat.KEY_MIME); }

  static void run(MainActivity t) {
    StringBuilder b = new StringBuilder();
    new Thread(() -> {
      boolean ok;
      try {
        ok = extract(t, b) & mux(t, b) & retrieve(t, b);
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "media files", e);
        b.append(' ').append(e);
        ok = false;
      }
      final boolean pass = ok;
      new Handler(Looper.getMainLooper()).post(() -> t.check(TITLE, pass, b.toString()));
    }, "media-files").start();
  }

  static boolean extract(MainActivity t, StringBuilder b) throws Exception {
    // MP4 from an asset descriptor: H.264 (Annex B samples, SPS/PPS as csd) and AAC
    MediaExtractor x = new MediaExtractor();
    x.setDataSource(t.getAssets().openFd("media/clip.mp4"));
    MediaFormat v = x.getTrackFormat(0), a = x.getTrackFormat(1);
    ByteBuffer sps = v.getByteBuffer("csd-0");
    boolean mp4 = x.getTrackCount() == 2 && "video/avc".equals(mime(x, 0)) && "audio/mp4a-latm".equals(mime(x, 1))
        && v.getInteger(MediaFormat.KEY_WIDTH) == 64 && v.getInteger(MediaFormat.KEY_HEIGHT) == 48 && sps.get(3) == 1 && (sps.get(4) & 0x1f) == 7
        && a.getInteger(MediaFormat.KEY_SAMPLE_RATE) == 16000 && a.getInteger(MediaFormat.KEY_CHANNEL_COUNT) == 1 && a.containsKey("csd-0")
        && v.getLong(MediaFormat.KEY_DURATION) == 1000000;
    x.selectTrack(0); x.selectTrack(1);
    // samples interleaved by time; the first video sample is a key frame with start codes
    ByteBuffer buf = ByteBuffer.allocate(64 * 1024);
    int videoFirst = -1, tracksSeen = 0; long lastVideo = -1; int key = 0;
    while (x.getSampleTrackIndex() >= 0) {
      int tr = x.getSampleTrackIndex();
      int n = x.readSampleData(buf, 0);
      tracksSeen |= 1 << tr;
      if (tr == 0 && videoFirst < 0) { videoFirst = n; key = x.getSampleFlags(); mp4 &= buf.get(0) == 0 && buf.get(1) == 0 && buf.get(2) == 0 && buf.get(3) == 1 && buf.limit() == n; }
      if (tr == 0) lastVideo = x.getSampleTime();
      x.advance();
    }
    mp4 &= tracksSeen == 3 && key == MediaExtractor.SAMPLE_FLAG_SYNC && lastVideo == 900000 && x.getSampleTime() == -1 && !x.advance();
    // a seek lands on the sync sample before (or after) the time
    x.unselectTrack(1);
    x.seekTo(700000, MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
    long prev = x.getSampleTime();
    x.seekTo(700000, MediaExtractor.SEEK_TO_NEXT_SYNC);
    long next = x.getSampleTime();
    mp4 &= prev == 500000 && next == -1 || prev == 500000 && next >= 700000;
    x.release();
    b.append(" mp4=").append(mp4);
    if (!mp4) b.append(" (").append(prev).append(',').append(next).append(',').append(lastVideo).append(')');

    // WebM by path: VP8 and Vorbis (samples followed by the page sample count, as the platform's)
    x = new MediaExtractor();
    x.setDataSource(copy(t, "clip.webm").getPath());
    long[] vp8 = walk(x, 0), vorbis = walk(x, 1);
    boolean webm = "video/x-vnd.on2.vp8".equals(mime(x, 0)) && "audio/vorbis".equals(mime(x, 1)) && vp8[0] == 10 && vp8[2] == 2
        && vorbis[0] > 20 && x.getTrackFormat(1).containsKey("csd-1");
    x.release();
    b.append(" webm=").append(webm);

    // the audio files, one per format, through a MediaDataSource for MP3
    final byte[] mp3 = readAsset(t, "tone.mp3");
    x = new MediaExtractor();
    x.setDataSource(new android.media.MediaDataSource() {
      @Override public int readAt(long position, byte[] buffer, int offset, int size) {
        if (position >= mp3.length) return -1;
        int n = (int) Math.min(size, mp3.length - position);
        System.arraycopy(mp3, (int) position, buffer, offset, n);
        return n;
      }
      @Override public long getSize() { return mp3.length; }
      @Override public void close() {}
    });
    long[] m = walk(x, 0);
    boolean audio = "audio/mpeg".equals(mime(x, 0)) && x.getTrackFormat(0).getInteger(MediaFormat.KEY_SAMPLE_RATE) == 22050 && m[0] > 15;
    x.release();
    String[][] files = {{"tone.ogg", "audio/vorbis"}, {"tone.opus", "audio/opus"}, {"tone.flac", "audio/raw"}, {"tone.wav", "audio/raw"}, {"tone.aac", "audio/mp4a-latm"}};
    for (String[] f : files) {
      x = new MediaExtractor();
      x.setDataSource(copy(t, f[0]).getPath());
      long[] w = walk(x, 0);
      boolean one = x.getTrackCount() == 1 && f[1].equals(mime(x, 0)) && w[0] > 0;
      if (f[0].equals("tone.flac") || f[0].equals("tone.wav")) one &= w[3] == 2 * 2000;   // 0.25 s of 8 kHz 16-bit PCM
      if (f[0].equals("tone.opus")) one &= x.getTrackFormat(0).containsKey("csd-2");
      if (!one) b.append(' ').append(f[0]).append('=').append(java.util.Arrays.toString(w));
      audio &= one;
      x.release();
    }
    b.append(" audio=").append(audio);
    boolean bad = false;
    try { new MediaExtractor().setDataSource(copy(t, "README.txt").getPath()); } catch (java.io.IOException e) { bad = true; }
    b.append(" unknown=").append(bad);
    return mp4 && webm && audio && bad;
  }

  static byte[] readAsset(MainActivity t, String name) throws Exception {
    try (InputStream in = t.getAssets().open("media/" + name)) {
      java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
      byte[] b = new byte[8192];
      for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
      return out.toByteArray();
    }
  }

  /** the extractor's tracks written by a muxer, then read back */
  static int remux(MainActivity t, String from, File to, int format, int orientation) throws Exception {
    MediaExtractor x = new MediaExtractor();
    x.setDataSource(copy(t, from).getPath());
    MediaMuxer m = new MediaMuxer(to.getPath(), format);
    if (orientation >= 0) m.setOrientationHint(orientation);
    if (format == MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4) m.setLocation(37.422f, -122.0841f);
    int[] map = new int[x.getTrackCount()];
    for (int i = 0; i < map.length; i++) { map[i] = m.addTrack(x.getTrackFormat(i)); x.selectTrack(i); }
    m.start();
    ByteBuffer buf = ByteBuffer.allocate(64 * 1024);
    MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
    int n = 0;
    while (true) {
      int size = x.readSampleData(buf, 0);
      if (size < 0) break;
      int tr = x.getSampleTrackIndex();
      if (mime(x, tr).equals("audio/vorbis")) size -= 4;   // the page sample count is not part of the packet
      info.set(0, size, Math.max(0, x.getSampleTime()), (x.getSampleFlags() & MediaExtractor.SAMPLE_FLAG_SYNC) != 0 ? MediaCodec.BUFFER_FLAG_KEY_FRAME : 0);
      m.writeSampleData(map[tr], buf, info);
      n++;
      x.advance();
    }
    m.stop();
    m.release();
    x.release();
    return n;
  }

  static boolean mux(MainActivity t, StringBuilder b) throws Exception {
    File mp4 = new File(t.getCacheDir(), "remux.mp4"), webm = new File(t.getCacheDir(), "remux.webm"), ogg = new File(t.getCacheDir(), "remux.ogg");
    int n4 = remux(t, "clip.mp4", mp4, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4, 90);
    int nw = remux(t, "clip.webm", webm, MediaMuxer.OutputFormat.MUXER_OUTPUT_WEBM, -1);
    int no = remux(t, "tone.opus", ogg, MediaMuxer.OutputFormat.MUXER_OUTPUT_OGG, -1);
    MediaExtractor x = new MediaExtractor();
    x.setDataSource(mp4.getPath());
    long[] v = walk(x, 0), a = walk(x, 1);
    boolean ok = x.getTrackCount() == 2 && x.getTrackFormat(0).getInteger(MediaFormat.KEY_ROTATION) == 90 && v[0] == 10 && v[2] == 2 && v[0] + a[0] == n4;
    x.release();
    x = new MediaExtractor();
    x.setDataSource(webm.getPath());
    long[] w0 = walk(x, 0), w1 = walk(x, 1);
    ok &= w0[0] + w1[0] == nw && "audio/vorbis".equals(mime(x, 1));
    x.release();
    x = new MediaExtractor();
    x.setDataSource(ogg.getPath());
    ok &= walk(x, 0)[0] == no && "audio/opus".equals(mime(x, 0));
    x.release();
    // the muxer's states
    MediaMuxer m = new MediaMuxer(new File(t.getCacheDir(), "x.mp4").getPath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
    boolean states = false;
    try { m.start(); } catch (IllegalStateException e) { states = true; }
    try { m.addTrack(MediaFormat.createAudioFormat("audio/vorbis", 44100, 2)); states = false; } catch (IllegalStateException e) { }
    try { m.setOrientationHint(45); states = false; } catch (IllegalArgumentException e) { }
    m.release();
    b.append(" mux=").append(ok).append(" states=").append(states);
    if (!ok) b.append(" (").append(java.util.Arrays.toString(v)).append(java.util.Arrays.toString(a)).append(n4).append(')');
    return ok && states;
  }

  static boolean retrieve(MainActivity t, StringBuilder b) throws Exception {
    MediaMetadataRetriever r = new MediaMetadataRetriever();
    File mp4 = new File(t.getCacheDir(), "remux.mp4");
    r.setDataSource(copy(t, "clip.mp4").getPath());
    boolean meta = "Clip".equals(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE))
        && "A2W".equals(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST))
        && "Tests".equals(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM))
        && "yes".equals(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO))
        && "yes".equals(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO))
        && "64".equals(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH))
        && "10".equals(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT))
        && "video/mp4".equals(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE))
        && "2".equals(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_NUM_TRACKS));
    String dur = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
    meta &= dur != null && Math.abs(Integer.parseInt(dur) - 1064) <= 2;
    Bitmap frame = r.getFrameAtTime(500000, MediaMetadataRetriever.OPTION_CLOSEST);
    Bitmap scaled = r.getScaledFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 32, 32);
    Bitmap third = r.getFrameAtIndex(2);
    boolean frames = frame != null && frame.getWidth() == 64 && frame.getHeight() == 48 && center(frame) != 0
        && scaled != null && scaled.getWidth() == 32 && scaled.getHeight() == 24 && third != null;
    r.release();
    r = new MediaMetadataRetriever();
    r.setDataSource(mp4.getPath());
    meta &= "+37.4220-122.0841/".equals(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_LOCATION))
        && "90".equals(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION));
    r.release();
    r = new MediaMetadataRetriever();
    r.setDataSource(t, android.net.Uri.fromFile(copy(t, "tone.mp3")));
    meta &= "Tone".equals(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE))
        && "3/9".equals(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER))
        && "Rock".equals(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE))
        && "audio/mpeg".equals(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE))
        && r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) == null && r.getFrameAtTime() == null && r.getEmbeddedPicture() == null;
    r.release();
    Bitmap thumb = ThumbnailUtils.createVideoThumbnail(copy(t, "clip.webm"), new Size(32, 32), null);
    frames &= thumb != null && thumb.getWidth() <= 32;
    b.append(" meta=").append(meta).append(" frames=").append(frames);
    if (!frames) b.append(" (").append(frame == null ? "null" : frame.getWidth() + "x" + frame.getHeight()).append(' ').append(scaled == null ? "null" : scaled.getWidth() + "x" + scaled.getHeight()).append(' ').append(thumb).append(')');
    return meta && frames;
  }

  /** the frame's center pixel (0 when the frame is empty) */
  static int center(Bitmap bm) { return bm.getPixel(bm.getWidth() / 2, bm.getHeight() / 2); }
}
