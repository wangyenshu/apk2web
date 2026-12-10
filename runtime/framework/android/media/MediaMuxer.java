// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.media;

import a2w.media.Mux;

/**
 * MediaMuxer over a2w.media's writers (MPEG-4, 3GPP, HEIF image sequences, WebM, Ogg Opus): the samples are kept
 * until stop(), which writes the whole file to the path or descriptor. The states and their exceptions are
 * MediaMuxer.java's.
 */
public final class MediaMuxer {
  private static final int MUXER_STATE_UNINITIALIZED = -1, MUXER_STATE_INITIALIZED = 0, MUXER_STATE_STARTED = 1, MUXER_STATE_STOPPED = 2;
  private int mState = MUXER_STATE_UNINITIALIZED;
  private int mLastTrackIndex = -1;
  private Mux mMux;
  private String mPath;
  private a2w.jdk.FileDescriptor mFd;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public MediaMuxer(a2w.Hidden hidden) { }

  public MediaMuxer(java.lang.String path, int format) throws java.io.IOException {
    this((a2w.Hidden) null);
    if (path == null) throw new IllegalArgumentException("path must not be null");
    java.io.File f = new java.io.File(path);
    java.io.File dir = f.getAbsoluteFile().getParentFile();
    if (dir == null || !dir.isDirectory() || f.isDirectory()) throw new java.io.FileNotFoundException(path + ": open failed: ENOENT (No such file or directory)");
    setUp(format);
    mPath = f.getAbsolutePath();
    a2w.Host.fileWrite(mPath, new byte[0], false);
  }

  public MediaMuxer(a2w.jdk.FileDescriptor fd, int format) throws java.io.IOException {
    this((a2w.Hidden) null);
    if (fd == null || !fd.valid()) throw new IllegalArgumentException("Invalid file descriptor");
    setUp(format);
    mFd = fd;
  }

  private void setUp(int format) {
    if (format < OutputFormat.MUXER_OUTPUT_MPEG_4 || format > OutputFormat.MUXER_OUTPUT_OGG) throw new IllegalArgumentException("format: " + format + " is invalid");
    mMux = Mux.create(format);
    mState = MUXER_STATE_INITIALIZED;
  }

  private static String state(int s) {
    switch (s) {
      case MUXER_STATE_UNINITIALIZED: return "UNINITIALIZED";
      case MUXER_STATE_INITIALIZED: return "INITIALIZED";
      case MUXER_STATE_STARTED: return "STARTED";
      case MUXER_STATE_STOPPED: return "STOPPED";
      default: return "UNKNOWN";
    }
  }

  public void setOrientationHint(int degrees) {
    if (degrees != 0 && degrees != 90 && degrees != 180 && degrees != 270) throw new IllegalArgumentException("Unsupported angle: " + degrees);
    if (mState != MUXER_STATE_INITIALIZED) throw new IllegalStateException("Can't set rotation degrees due to wrong state(" + state(mState) + ")");
    mMux.orientation = degrees;
  }

  public void setLocation(float latitude, float longitude) {
    int latitudex10000 = Math.round(latitude * 10000), longitudex10000 = Math.round(longitude * 10000);
    if (latitudex10000 > 900000 || latitudex10000 < -900000) throw new IllegalArgumentException("Latitude: " + latitude + " out of range.");
    if (longitudex10000 > 1800000 || longitudex10000 < -1800000) throw new IllegalArgumentException("Longitude: " + longitude + " out of range");
    if (mState != MUXER_STATE_INITIALIZED || mMux == null) throw new IllegalStateException("Can't set location due to wrong state(" + state(mState) + ")");
    mMux.hasLocation = true;
    mMux.latitude = latitudex10000 / 10000f;
    mMux.longitude = longitudex10000 / 10000f;
  }

  public void start() {
    if (mMux == null) throw new IllegalStateException("Muxer has been released!");
    if (mState != MUXER_STATE_INITIALIZED) throw new IllegalStateException("Can't start due to wrong state(" + state(mState) + ")");
    if (mMux.tracks.isEmpty()) throw new IllegalStateException("Failed to start the muxer");
    mState = MUXER_STATE_STARTED;
  }

  public void stop() {
    if (mState != MUXER_STATE_STARTED) throw new IllegalStateException("Can't stop due to wrong state(" + state(mState) + ")");
    try {
      boolean any = false;
      for (Mux.T t : mMux.tracks) if (!t.samples.isEmpty()) any = true;
      if (!any) throw new IllegalStateException("Failed to stop the muxer");
      write(mMux.finish());
    } finally {
      mState = MUXER_STATE_STOPPED;
    }
  }

  private void write(byte[] file) {
    if (mPath != null) { a2w.Host.fileWrite(mPath, file, false); return; }
    if (mFd.handle == null && mFd.path != null) { a2w.Host.fileWrite(mFd.path, file, false); return; }
    try {
      android.system.Os.lseek(mFd, 0, android.system.OsConstants.SEEK_SET);
      for (int o = 0; o < file.length; ) o += android.system.Os.write(mFd, file, o, file.length - o);
      android.system.Os.ftruncate(mFd, file.length);
    } catch (android.system.ErrnoException e) {
      throw new IllegalStateException("Failed to stop the muxer");
    }
  }

  @Override protected void finalize() throws java.lang.Throwable {
    try { if (mState == MUXER_STATE_STARTED) stop(); } catch (RuntimeException e) { }
  }

  public int addTrack(android.media.MediaFormat format) {
    if (format == null) throw new IllegalArgumentException("format must not be null.");
    if (mState != MUXER_STATE_INITIALIZED) throw new IllegalStateException("Muxer is not initialized.");
    if (mMux == null) throw new IllegalStateException("Muxer has been released!");
    if (format.getKeys().isEmpty()) throw new IllegalArgumentException("format must not be empty.");
    String mime = format.getString(MediaFormat.KEY_MIME);
    if (mime == null || !mMux.accepts(mime)) throw new IllegalStateException("Failed to add the track to the muxer");
    int index = mMux.add(new MediaFormat(format));
    if (mLastTrackIndex >= index) throw new IllegalArgumentException("Invalid format.");
    mLastTrackIndex = index;
    return index;
  }

  public void writeSampleData(int trackIndex, java.nio.ByteBuffer byteBuf, android.media.MediaCodec.BufferInfo bufferInfo) {
    if (trackIndex < 0 || trackIndex > mLastTrackIndex) throw new IllegalArgumentException("trackIndex is invalid");
    if (byteBuf == null) throw new IllegalArgumentException("byteBuffer must not be null");
    if (bufferInfo == null) throw new IllegalArgumentException("bufferInfo must not be null");
    if (bufferInfo.size < 0 || bufferInfo.offset < 0 || (bufferInfo.offset + bufferInfo.size) > byteBuf.capacity()) {
      throw new IllegalArgumentException("bufferInfo must specify a valid buffer offset and size");
    }
    if (mMux == null) throw new IllegalStateException("Muxer has been released!");
    if (mState != MUXER_STATE_STARTED) throw new IllegalStateException("Can't write, muxer is not started");
    byte[] data = new byte[bufferInfo.size];
    java.nio.ByteBuffer b = byteBuf.duplicate();
    b.limit(bufferInfo.offset + bufferInfo.size).position(bufferInfo.offset);
    b.get(data);
    if (bufferInfo.size == 0 && (bufferInfo.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) { mMux.end(trackIndex, bufferInfo.presentationTimeUs); return; }
    mMux.write(trackIndex, data, bufferInfo.presentationTimeUs, bufferInfo.flags);
  }

  public void release() {
    if (mState == MUXER_STATE_STARTED) stop();
    mMux = null;
    mState = MUXER_STATE_UNINITIALIZED;
  }

  public static final class OutputFormat {
    public static final int MUXER_OUTPUT_3GPP = 2;
    public static final int MUXER_OUTPUT_HEIF = 3;
    public static final int MUXER_OUTPUT_MPEG_4 = 0;
    public static final int MUXER_OUTPUT_OGG = 4;
    public static final int MUXER_OUTPUT_WEBM = 1;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public OutputFormat(a2w.Hidden hidden) { }
  }
}
