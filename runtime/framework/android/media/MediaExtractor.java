// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.media;

import a2w.media.Demux;
import a2w.media.Sources;
import java.nio.ByteBuffer;

/**
 * The platform's extractor (NuMediaExtractor) over a2w.media's demuxers: the whole source is read at once, each
 * selected track's samples are handed on in time order (the selected track whose next sample is earliest goes
 * first), seeks find each track's sync sample by the mode.
 */
public final class MediaExtractor {
  public static final int SAMPLE_FLAG_ENCRYPTED = 2;
  public static final int SAMPLE_FLAG_PARTIAL_FRAME = 4;
  public static final int SAMPLE_FLAG_SYNC = 1;
  public static final int SEEK_TO_CLOSEST_SYNC = 2;
  public static final int SEEK_TO_NEXT_SYNC = 1;
  public static final int SEEK_TO_PREVIOUS_SYNC = 0;

  private android.media.metrics.LogSessionId mLogSessionId = android.media.metrics.LogSessionId.LOG_SESSION_ID_NONE;
  private Demux mDemux;
  private boolean mReleased;
  private boolean[] mSelected;
  private int[] mNext;
  private MediaCas mMediaCas;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public MediaExtractor(a2w.Hidden hidden) { }
  public MediaExtractor() { this((a2w.Hidden) null); }

  private void live() { if (mReleased) throw new IllegalStateException(); }

  private void open(byte[] d) throws java.io.IOException {
    live();
    if (mDemux != null) throw new java.io.IOException("Failed to instantiate extractor.");
    Demux x = Demux.open(d);
    if (x == null) throw new java.io.IOException("Failed to instantiate extractor.");
    mDemux = x;
    mSelected = new boolean[x.tracks.size()];
    mNext = new int[x.tracks.size()];
  }

  public void setDataSource(android.content.Context context, android.net.Uri uri, java.util.Map<java.lang.String, java.lang.String> headers) throws java.io.IOException {
    open(Sources.uri(context, uri, headers));
  }
  public void setDataSource(android.content.res.AssetFileDescriptor afd) throws java.io.IOException, java.lang.IllegalArgumentException, java.lang.IllegalStateException {
    if (afd == null) throw new NullPointerException();
    open(Sources.afd(afd));
  }
  public void setDataSource(android.media.MediaDataSource dataSource) throws java.io.IOException {
    live();
    if (dataSource == null) throw new IllegalArgumentException();
    open(Sources.source(dataSource));
  }
  public void setDataSource(a2w.jdk.FileDescriptor fd) throws java.io.IOException { setDataSource(fd, 0, 0x7ffffffffffffffL); }
  public void setDataSource(a2w.jdk.FileDescriptor fd, long offset, long length) throws java.io.IOException {
    live();
    if (fd == null) throw new IllegalArgumentException();
    open(Sources.fd(fd, offset, length));
  }
  public void setDataSource(java.lang.String path) throws java.io.IOException { setDataSource(path, null); }
  public void setDataSource(java.lang.String path, java.util.Map<java.lang.String, java.lang.String> headers) throws java.io.IOException {
    live();
    if (path == null) throw new IllegalArgumentException();
    open(Sources.path(path, headers));
  }

  /** @deprecated */
  @Deprecated
  public void setMediaCas(android.media.MediaCas mediaCas) { live(); mMediaCas = mediaCas; }

  public static final class CasInfo {
    private final int mSystemId;
    private final MediaCas.Session mSession;
    private final byte[] mPrivateData;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public CasInfo(a2w.Hidden hidden) { this(0, null, null); }
    CasInfo(int systemId, MediaCas.Session session, byte[] privateData) { mSystemId = systemId; mSession = session; mPrivateData = privateData; }
    public byte[] getPrivateData() { return mPrivateData; }
    public android.media.MediaCas.Session getSession() { return mSession; }
    public int getSystemId() { return mSystemId; }
  }

  /** (no demuxer here reads a conditional access descriptor, so no track is scrambled) */
  public android.media.MediaExtractor.CasInfo getCasInfo(int index) {
    live();
    track(index);
    return null;
  }

  public void release() { mReleased = true; mDemux = null; }
  @Override protected void finalize() { release(); }

  public int getTrackCount() { live(); return mDemux == null ? 0 : mDemux.tracks.size(); }

  private Demux.Track track(int index) {
    if (mDemux == null || index < 0 || index >= mDemux.tracks.size()) throw new IllegalArgumentException();
    return mDemux.tracks.get(index);
  }

  public android.media.MediaFormat getTrackFormat(int index) {
    live();
    return new MediaFormat(track(index).format);
  }

  public android.media.DrmInitData getDrmInitData() {
    live();
    if (mDemux == null) return null;
    if (!mDemux.pssh.isEmpty()) {
      java.util.Map<a2w.jdk.util.UUID, byte[]> pssh = getPsshInfo();
      java.util.ArrayList<DrmInitData.SchemeInitData> list = new java.util.ArrayList<>();
      for (java.util.Map.Entry<a2w.jdk.util.UUID, byte[]> e : pssh.entrySet()) list.add(new DrmInitData.SchemeInitData(e.getKey(), "cenc", e.getValue()));
      return DrmInitData.a2w$of(list);
    }
    for (Demux.Track t : mDemux.tracks) {
      if (!t.format.containsKey("crypto-key")) continue;
      ByteBuffer b = t.format.getByteBuffer("crypto-key");
      byte[] data = new byte[b.remaining()];
      b.duplicate().get(data);
      DrmInitData.SchemeInitData webm = new DrmInitData.SchemeInitData(DrmInitData.SchemeInitData.UUID_NIL, "webm", data);
      return DrmInitData.a2w$single(webm);
    }
    return null;
  }

  public java.util.List<android.media.AudioPresentation> getAudioPresentations(int trackIndex) {
    live();
    track(trackIndex);
    return new java.util.ArrayList<>();
  }

  public java.util.Map<a2w.jdk.util.UUID, byte[]> getPsshInfo() {
    live();
    return mDemux == null ? null : mDemux.psshMap();
  }

  public void selectTrack(int index) {
    live();
    track(index);
    if (mSelected[index]) return;
    mSelected[index] = true;
    // a newly selected track starts where the others are
    long t = -1;
    int cur = current();
    if (cur >= 0) t = mDemux.tracks.get(cur).timeUs(mNext[cur]);
    Demux.Track tr = mDemux.tracks.get(index);
    int i = 0;
    if (t > 0) { i = Demux.seekIndex(tr, t, SEEK_TO_PREVIOUS_SYNC); }
    mNext[index] = i;
  }
  public void unselectTrack(int index) {
    live();
    track(index);
    mSelected[index] = false;
  }

  public void seekTo(long timeUs, int mode) {
    live();
    if (mDemux == null) return;
    for (int i = 0; i < mSelected.length; i++) {
      if (!mSelected[i]) continue;
      mNext[i] = Demux.seekIndex(mDemux.tracks.get(i), timeUs, mode);
    }
  }

  /** the selected track whose next sample comes first (-1 when they are all done) */
  private int current() {
    if (mDemux == null) return -1;
    int best = -1; long bt = 0;
    for (int i = 0; i < mSelected.length; i++) {
      if (!mSelected[i]) continue;
      Demux.Track t = mDemux.tracks.get(i);
      if (mNext[i] >= t.count()) continue;
      long ts = t.timeUs(mNext[i]);
      if (best < 0 || ts < bt) { best = i; bt = ts; }
    }
    return best;
  }

  public boolean advance() {
    live();
    int c = current();
    if (c < 0) return false;
    mNext[c]++;
    return current() >= 0;
  }

  public int readSampleData(java.nio.ByteBuffer byteBuf, int offset) {
    live();
    int c = current();
    if (c < 0) return -1;
    if (byteBuf == null) throw new IllegalArgumentException();
    byte[] data = mDemux.tracks.get(c).sample(mDemux.d, mNext[c]);
    int cap = byteBuf.hasArray() ? byteBuf.array().length - byteBuf.arrayOffset() : byteBuf.capacity();
    if (offset < 0 || offset > cap || cap - offset < data.length) throw new IllegalArgumentException();
    byteBuf.limit(byteBuf.capacity());
    byteBuf.position(offset);
    byteBuf.put(data);
    byteBuf.limit(offset + data.length);
    byteBuf.position(offset);
    return data.length;
  }

  public int getSampleTrackIndex() { live(); return current(); }
  public long getSampleTime() {
    live();
    int c = current();
    return c < 0 ? -1 : mDemux.tracks.get(c).timeUs(mNext[c]);
  }
  public long getSampleSize() {
    live();
    int c = current();
    return c < 0 ? -1 : mDemux.tracks.get(c).sampleSize(mDemux.d, mNext[c]);
  }
  public int getSampleFlags() {
    live();
    int c = current();
    return c < 0 ? -1 : mDemux.tracks.get(c).flags(mNext[c]);
  }

  public boolean getSampleCryptoInfo(android.media.MediaCodec.CryptoInfo info) {
    live();
    int c = current();
    if (c < 0) return false;
    Demux.Track t = mDemux.tracks.get(c);
    int i = mNext[c];
    if ((t.flags(i) & SAMPLE_FLAG_ENCRYPTED) == 0 || t.crypto == null || i >= t.crypto.length || t.crypto[i] == null) return false;
    Demux.CryptoSample s = t.crypto[i];
    int[] clear = s.clear.clone(), enc = s.encrypted.clone();
    // the NAL length prefixes that become start codes keep their sizes, so the subsample sizes stand
    info.set(clear.length, clear, enc, s.keyId != null && s.keyId.length == 16 ? s.keyId : new byte[16], s.iv, s.mode);
    info.setPattern(new MediaCodec.CryptoInfo.Pattern(s.cryptBlocks, s.skipBlocks));
    return true;
  }

  /** (a local source: everything is cached) */
  public long getCachedDuration() { live(); return -1; }
  public boolean hasCacheReachedEndOfStream() { live(); return true; }

  public android.media.metrics.LogSessionId getLogSessionId() { return mLogSessionId; }
  public void setLogSessionId(android.media.metrics.LogSessionId logSessionId) {
    live();
    if (logSessionId == null) throw new NullPointerException("logSessionId");
    mLogSessionId = logSessionId;
  }

  public android.os.PersistableBundle getMetrics() {
    live();
    android.os.PersistableBundle b = new android.os.PersistableBundle();
    if (mDemux != null) {
      b.putString(MetricsConstants.FORMAT, mDemux.getClass().getSimpleName().replace("Demux", "Extractor"));
      b.putString(MetricsConstants.MIME_TYPE, mDemux.containerMime);
      b.putInt(MetricsConstants.TRACKS, mDemux.tracks.size());
    }
    return b;
  }

  public static final class MetricsConstants {
    public static final java.lang.String FORMAT = "android.media.mediaextractor.fmt";
    public static final java.lang.String MIME_TYPE = "android.media.mediaextractor.mime";
    public static final java.lang.String TRACKS = "android.media.mediaextractor.ntrk";
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public MetricsConstants(a2w.Hidden hidden) { }
  }

  /** (the runtime: the demuxed source, for the retriever and the codecs) */
  public Demux a2w$demux() { return mDemux; }
}
