// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.media;

import a2w.media.Demux;
import android.util.Pair;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * MediaParser over the runtime's demuxers (a2w.media: MP4 and fragmented MP4, Matroska/WebM, Ogg, MP3, ADTS, AMR, WAV,
 * FLAC). The input is read through, then parsed whole as MediaExtractor parses a file: its tracks, seek map and samples
 * (in file order, NAL units with start codes, Vorbis packets with their page sample count, as the platform's parsers hand
 * them on) go to the consumer, a sample per advance. Transport and program streams, FLV, AC-3 and AC-4 are not read here.
 */
public final class MediaParser {
  public static final java.lang.String PARAMETER_ADTS_ENABLE_CBR_SEEKING = "android.media.mediaparser.adts.enableCbrSeeking";
  public static final java.lang.String PARAMETER_AMR_ENABLE_CBR_SEEKING = "android.media.mediaparser.amr.enableCbrSeeking";
  public static final java.lang.String PARAMETER_FLAC_DISABLE_ID3 = "android.media.mediaparser.flac.disableId3";
  public static final java.lang.String PARAMETER_MATROSKA_DISABLE_CUES_SEEKING = "android.media.mediaparser.matroska.disableCuesSeeking";
  public static final java.lang.String PARAMETER_MP3_DISABLE_ID3 = "android.media.mediaparser.mp3.disableId3";
  public static final java.lang.String PARAMETER_MP3_ENABLE_CBR_SEEKING = "android.media.mediaparser.mp3.enableCbrSeeking";
  public static final java.lang.String PARAMETER_MP3_ENABLE_INDEX_SEEKING = "android.media.mediaparser.mp3.enableIndexSeeking";
  public static final java.lang.String PARAMETER_MP4_IGNORE_EDIT_LISTS = "android.media.mediaparser.mp4.ignoreEditLists";
  public static final java.lang.String PARAMETER_MP4_IGNORE_TFDT_BOX = "android.media.mediaparser.mp4.ignoreTfdtBox";
  public static final java.lang.String PARAMETER_MP4_TREAT_VIDEO_FRAMES_AS_KEYFRAMES = "android.media.mediaparser.mp4.treatVideoFramesAsKeyframes";
  public static final java.lang.String PARAMETER_TS_ALLOW_NON_IDR_AVC_KEYFRAMES = "android.media.mediaparser.ts.allowNonIdrAvcKeyframes";
  public static final java.lang.String PARAMETER_TS_DETECT_ACCESS_UNITS = "android.media.mediaparser.ts.ignoreDetectAccessUnits";
  public static final java.lang.String PARAMETER_TS_ENABLE_HDMV_DTS_AUDIO_STREAMS = "android.media.mediaparser.ts.enableHdmvDtsAudioStreams";
  public static final java.lang.String PARAMETER_TS_IGNORE_AAC_STREAM = "android.media.mediaparser.ts.ignoreAacStream";
  public static final java.lang.String PARAMETER_TS_IGNORE_AVC_STREAM = "android.media.mediaparser.ts.ignoreAvcStream";
  public static final java.lang.String PARAMETER_TS_IGNORE_SPLICE_INFO_STREAM = "android.media.mediaparser.ts.ignoreSpliceInfoStream";
  public static final java.lang.String PARAMETER_TS_MODE = "android.media.mediaparser.ts.mode";
  public static final java.lang.String PARSER_NAME_AC3 = "android.media.mediaparser.Ac3Parser";
  public static final java.lang.String PARSER_NAME_AC4 = "android.media.mediaparser.Ac4Parser";
  public static final java.lang.String PARSER_NAME_ADTS = "android.media.mediaparser.AdtsParser";
  public static final java.lang.String PARSER_NAME_AMR = "android.media.mediaparser.AmrParser";
  public static final java.lang.String PARSER_NAME_FLAC = "android.media.mediaparser.FlacParser";
  public static final java.lang.String PARSER_NAME_FLV = "android.media.mediaparser.FlvParser";
  public static final java.lang.String PARSER_NAME_FMP4 = "android.media.mediaparser.FragmentedMp4Parser";
  public static final java.lang.String PARSER_NAME_MATROSKA = "android.media.mediaparser.MatroskaParser";
  public static final java.lang.String PARSER_NAME_MP3 = "android.media.mediaparser.Mp3Parser";
  public static final java.lang.String PARSER_NAME_MP4 = "android.media.mediaparser.Mp4Parser";
  public static final java.lang.String PARSER_NAME_OGG = "android.media.mediaparser.OggParser";
  public static final java.lang.String PARSER_NAME_PS = "android.media.mediaparser.PsParser";
  public static final java.lang.String PARSER_NAME_TS = "android.media.mediaparser.TsParser";
  public static final java.lang.String PARSER_NAME_UNKNOWN = "android.media.mediaparser.UNKNOWN";
  public static final java.lang.String PARSER_NAME_WAV = "android.media.mediaparser.WavParser";
  public static final int SAMPLE_FLAG_DECODE_ONLY = -2147483648;
  public static final int SAMPLE_FLAG_ENCRYPTED = 1073741824;
  public static final int SAMPLE_FLAG_HAS_SUPPLEMENTAL_DATA = 268435456;
  public static final int SAMPLE_FLAG_KEY_FRAME = 1;
  public static final int SAMPLE_FLAG_LAST_SAMPLE = 536870912;

  /** the parsers in the order the platform tries them (EXTRACTOR_FACTORIES_BY_NAME) */
  private static final String[] PARSER_NAMES = {PARSER_NAME_MATROSKA, PARSER_NAME_FMP4, PARSER_NAME_MP4, PARSER_NAME_MP3,
      PARSER_NAME_ADTS, PARSER_NAME_AC3, PARSER_NAME_TS, PARSER_NAME_FLV, PARSER_NAME_OGG, PARSER_NAME_PS, PARSER_NAME_WAV,
      PARSER_NAME_AMR, PARSER_NAME_AC4, PARSER_NAME_FLAC};
  private static final HashMap<String, Class<?>> EXPECTED_TYPE_BY_PARAMETER_NAME = new HashMap<>();
  static {
    for (String p : new String[] {PARAMETER_ADTS_ENABLE_CBR_SEEKING, PARAMETER_AMR_ENABLE_CBR_SEEKING, PARAMETER_FLAC_DISABLE_ID3,
        PARAMETER_MP4_IGNORE_EDIT_LISTS, PARAMETER_MP4_IGNORE_TFDT_BOX, PARAMETER_MP4_TREAT_VIDEO_FRAMES_AS_KEYFRAMES,
        PARAMETER_MATROSKA_DISABLE_CUES_SEEKING, PARAMETER_MP3_DISABLE_ID3, PARAMETER_MP3_ENABLE_CBR_SEEKING,
        PARAMETER_MP3_ENABLE_INDEX_SEEKING, PARAMETER_TS_ALLOW_NON_IDR_AVC_KEYFRAMES, PARAMETER_TS_DETECT_ACCESS_UNITS,
        PARAMETER_TS_ENABLE_HDMV_DTS_AUDIO_STREAMS, PARAMETER_TS_IGNORE_AAC_STREAM, PARAMETER_TS_IGNORE_AVC_STREAM,
        PARAMETER_TS_IGNORE_SPLICE_INFO_STREAM, "android.media.mediaparser.inBandCryptoInfo",
        "android.media.mediaparser.includeSupplementalData", "android.media.mediaparser.ignoreTimestampOffset",
        "android.media.mediaparser.eagerlyExposeTrackType", "android.media.mediaparser.exposeDummySeekMap",
        "android.media.mediaparser.exposeChunkIndexAsMediaFormat", "android.media.mediaparser.exposeCaptionFormats",
        "android.media.mediaparser.overrideInBandCaptionDeclarations"}) {
      EXPECTED_TYPE_BY_PARAMETER_NAME.put(p, Boolean.class);
    }
    EXPECTED_TYPE_BY_PARAMETER_NAME.put(PARAMETER_TS_MODE, String.class);
  }
  private static final int SNIFF_BYTES = 64 * 1024;
  private static final int READ_CHUNK = 64 * 1024;

  private final OutputConsumer mOutputConsumer;
  private final String[] mParserNamesPool;
  private final HashMap<String, Object> mParserParameters = new HashMap<>();
  private String mParserName;
  private boolean mReleased;
  private android.media.metrics.LogSessionId mLogSessionId = android.media.metrics.LogSessionId.LOG_SESSION_ID_NONE;

  // the input as read so far, then the file parsed
  private byte[] mInput = new byte[0];
  private int mInputLength;
  private boolean mInputComplete;
  private Demux mDemux;
  /** the samples in file order: track index and sample index */
  private int[][] mOrder;
  private int mNextSample;
  private boolean mTracksSent;
  /** a sample the consumer is still reading */
  private SampleReader mPending;
  private int mPendingTrack, mPendingIndex;

  private MediaParser(OutputConsumer outputConsumer, boolean sniff, String... parserNamesPool) {
    mOutputConsumer = outputConsumer;
    mParserNamesPool = parserNamesPool;
    mParserName = sniff ? PARSER_NAME_UNKNOWN : parserNamesPool[0];
  }
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public MediaParser(a2w.Hidden hidden) { this(new OutputConsumer() {
      public void onSeekMapFound(SeekMap seekMap) { }
      public void onTrackCountFound(int numberOfTracks) { }
      public void onTrackDataFound(int trackIndex, TrackData trackData) { }
      public void onSampleDataFound(int trackIndex, InputReader inputReader) { }
      public void onSampleCompleted(int trackIndex, long timeMicros, int flags, int size, int offset, MediaCodec.CryptoInfo cryptoInfo) { }
    }, true, PARSER_NAMES); }

  public static MediaParser createByName(String name, OutputConsumer outputConsumer) {
    if (!Arrays.asList(PARSER_NAMES).contains(name)) throw new IllegalArgumentException("Invalid extractor name: " + name);
    return new MediaParser(outputConsumer, false, name);
  }
  public static MediaParser create(OutputConsumer outputConsumer, String... parserNames) {
    assertValidNames(parserNames);
    if (parserNames.length == 0) parserNames = PARSER_NAMES.clone();
    return new MediaParser(outputConsumer, true, parserNames);
  }
  private static void assertValidNames(String[] names) {
    for (String n : names) if (!Arrays.asList(PARSER_NAMES).contains(n)) throw new IllegalArgumentException("Invalid extractor name: " + n);
  }

  /** the parsers that may read media of the format's MIME type (all of them when it has none) */
  public static List<String> getParserNames(MediaFormat mediaFormat) {
    String mimeType = mediaFormat.getString(MediaFormat.KEY_MIME);
    mimeType = mimeType == null ? null : mimeType.trim().toLowerCase(java.util.Locale.ROOT);
    if (mimeType == null || mimeType.isEmpty()) return Collections.unmodifiableList(new ArrayList<>(Arrays.asList(PARSER_NAMES)));
    ArrayList<String> result = new ArrayList<>();
    switch (mimeType) {
      case "video/x-matroska": case "audio/x-matroska": case "video/x-webm": case "audio/x-webm": case "video/webm": case "audio/webm":
        result.add(PARSER_NAME_MATROSKA); break;
      case "video/mp4": case "audio/mp4": case "application/mp4":
        result.add(PARSER_NAME_MP4); result.add(PARSER_NAME_FMP4); break;
      case "audio/mpeg": result.add(PARSER_NAME_MP3); break;
      case "audio/aac": result.add(PARSER_NAME_ADTS); break;
      case "audio/ac3": result.add(PARSER_NAME_AC3); break;
      case "video/mp2t": case "audio/mp2t": result.add(PARSER_NAME_TS); break;
      case "video/x-flv": result.add(PARSER_NAME_FLV); break;
      case "video/ogg": case "audio/ogg": case "application/ogg": result.add(PARSER_NAME_OGG); break;
      case "video/mp2p": case "video/mp1s": result.add(PARSER_NAME_PS); break;
      case "audio/vnd.wave": case "audio/wav": case "audio/wave": case "audio/x-wav": result.add(PARSER_NAME_WAV); break;
      case "audio/amr": result.add(PARSER_NAME_AMR); break;
      case "audio/ac4": result.add(PARSER_NAME_AC4); break;
      case "audio/flac": case "audio/x-flac": result.add(PARSER_NAME_FLAC); break;
      default: break;
    }
    return Collections.unmodifiableList(result);
  }

  public MediaParser setParameter(String parameterName, Object value) {
    if (value == null) throw new IllegalArgumentException("value must not be null");
    if (PARAMETER_TS_MODE.equals(parameterName) && !"single_pmt".equals(value) && !"hls".equals(value) && !"multi_pmt".equals(value)) {
      throw new IllegalArgumentException(PARAMETER_TS_MODE + " does not accept: " + value);
    }
    Class<?> expectedType = EXPECTED_TYPE_BY_PARAMETER_NAME.get(parameterName);
    if (expectedType != null && !expectedType.isInstance(value)) {
      throw new IllegalArgumentException(parameterName + " expects a " + expectedType.getSimpleName() + " but a "
          + value.getClass().getSimpleName() + " was passed.");
    }
    mParserParameters.put(parameterName, value);
    return this;
  }
  public boolean supportsParameter(String parameterName) { return EXPECTED_TYPE_BY_PARAMETER_NAME.containsKey(parameterName); }

  public String getParserName() { return mParserName; }
  public void setLogSessionId(android.media.metrics.LogSessionId logSessionId) { mLogSessionId = java.util.Objects.requireNonNull(logSessionId); }
  public android.media.metrics.LogSessionId getLogSessionId() { return mLogSessionId; }

  /**
   * Reads from the input and hands what it found to the consumer: a chunk of input while it is read, then the tracks
   * and seek map, then a sample. Returns false once every sample has gone out.
   */
  public boolean advance(SeekableInputReader seekableInputReader) throws IOException {
    if (mReleased) throw new IllegalStateException("The parser has been released");
    if (!mInputComplete) {
      if (seekableInputReader.getPosition() != mInputLength) {
        // the parser reads the input through from where it got to
        seekableInputReader.seekToPosition(mInputLength);
        return true;
      }
      long length = seekableInputReader.getLength();
      int want = READ_CHUNK;
      if (length >= 0) want = (int) Math.min(want, Math.max(0, length - mInputLength));
      if (want == 0) mInputComplete = true;
      else {
        if (mInput.length < mInputLength + want) mInput = Arrays.copyOf(mInput, Math.max(mInputLength + want, mInput.length * 2));
        int n = seekableInputReader.read(mInput, mInputLength, want);
        if (n == -1) mInputComplete = true;
        else if (n > 0) mInputLength += n;
        if (length >= 0 && mInputLength >= length) mInputComplete = true;
      }
      if (PARSER_NAME_UNKNOWN.equals(mParserName) && (mInputComplete || mInputLength >= SNIFF_BYTES)) {
        String name = sniff(Arrays.copyOf(mInput, mInputLength));
        if (name == null) throw UnrecognizedInputFormatException.a2w$create(mParserNamesPool);
        mParserName = name;
      }
      if (!mInputComplete) return true;
      parse();
    }
    if (!mTracksSent) {
      mTracksSent = true;
      mOutputConsumer.onTrackCountFound(mDemux.tracks.size());
      for (int i = 0; i < mDemux.tracks.size(); i++) mOutputConsumer.onTrackDataFound(i, new TrackData(trackFormat(mDemux.tracks.get(i)), drmInitData(mDemux.tracks.get(i))));
      mOutputConsumer.onSeekMapFound(new SeekMap(this));
      return true;
    }
    if (mPending == null) {
      if (mNextSample >= mOrder.length) return false;
      int[] s = mOrder[mNextSample++];
      Demux.Track t = mDemux.tracks.get(s[0]);
      mPending = new SampleReader(t.sample(mDemux.d, s[1]));
      mPendingTrack = s[0];
      mPendingIndex = s[1];
    }
    // the consumer reads the sample (in as many calls as it takes); an unfinished one continues next time
    SampleReader r = mPending;
    while (r.getLength() > 0) {
      long before = r.getLength();
      mOutputConsumer.onSampleDataFound(mPendingTrack, r);
      if (r.getLength() == before) return true;
    }
    mPending = null;
    Demux.Track t = mDemux.tracks.get(mPendingTrack);
    int f = t.flags(mPendingIndex);
    int flags = ((f & Demux.SYNC) != 0 ? SAMPLE_FLAG_KEY_FRAME : 0) | ((f & Demux.ENCRYPTED) != 0 ? SAMPLE_FLAG_ENCRYPTED : 0);
    mOutputConsumer.onSampleCompleted(mPendingTrack, t.timeUs(mPendingIndex), flags, r.data.length, 0, cryptoInfo(t, mPendingIndex));
    return mNextSample < mOrder.length;
  }

  /** the parser of the pool that reads the input's start, or null */
  private String sniff(byte[] d) {
    String name = null;
    int id3 = d.length >= 10 ? Demux.id3Size(d, 0) : 0;
    if (d.length >= 4 && (d[0] & 0xff) == 0x1a && (d[1] & 0xff) == 0x45 && (d[2] & 0xff) == 0xdf && (d[3] & 0xff) == 0xa3) name = PARSER_NAME_MATROSKA;
    else if (d.length >= 12 && isMp4Box(Demux.tag(d, 4))) name = contains(d, "mvex") || contains(d, "moof") ? PARSER_NAME_FMP4 : PARSER_NAME_MP4;
    else if (Demux.tag(d, 0) == Demux.fourcc("OggS")) name = PARSER_NAME_OGG;
    else if (Demux.tag(d, 0) == Demux.fourcc("RIFF") && d.length >= 12 && Demux.tag(d, 8) == Demux.fourcc("WAVE")) name = PARSER_NAME_WAV;
    else if (Demux.tag(d, id3) == Demux.fourcc("fLaC")) name = PARSER_NAME_FLAC;
    else if (Demux.startsWith(d, 0, "#!AMR")) name = PARSER_NAME_AMR;
    else {
      Demux x = Demux.open(d);
      if (x != null && "audio/aac-adts".equals(x.containerMime)) name = PARSER_NAME_ADTS;
      else if (x != null && "audio/mpeg".equals(x.containerMime)) name = PARSER_NAME_MP3;
    }
    if (name == null) return null;
    List<String> pool = Arrays.asList(mParserNamesPool);
    if (pool.contains(name)) return name;
    // (the MP4 parsers tell fragmented files apart only once the movie box is read)
    if (PARSER_NAME_MP4.equals(name) && pool.contains(PARSER_NAME_FMP4)) return PARSER_NAME_FMP4;
    if (PARSER_NAME_FMP4.equals(name) && pool.contains(PARSER_NAME_MP4)) return PARSER_NAME_MP4;
    return null;
  }
  private static boolean isMp4Box(int t) {
    for (String s : new String[] {"ftyp", "moov", "mdat", "free", "skip", "wide", "styp", "sidx", "moof"}) if (t == Demux.fourcc(s)) return true;
    return false;
  }
  private static boolean contains(byte[] d, String fourcc) {
    int t = Demux.fourcc(fourcc);
    for (int i = 0; i + 4 <= d.length; i++) if (Demux.s32(d, i) == t) return true;
    return false;
  }

  private void parse() throws IOException {
    byte[] d = Arrays.copyOf(mInput, mInputLength);
    mInput = null;
    Demux x = Demux.open(d);
    if (x == null || x.tracks.isEmpty()) {
      if (PARSER_NAME_UNKNOWN.equals(mParserName)) throw UnrecognizedInputFormatException.a2w$create(mParserNamesPool);
      throw ParsingException.a2w$create("Failed to parse the input as " + mParserName.substring(mParserName.lastIndexOf('.') + 1));
    }
    if (!PARSER_NAME_UNKNOWN.equals(mParserName) && sniffContainer(x) != null && !sameFamily(sniffContainer(x), mParserName)) {
      throw ParsingException.a2w$create("The input is not what " + mParserName + " reads");
    }
    if ("audio/flac".equals(x.containerMime) && x.tracks.size() == 1) x.tracks.set(0, flacFrames(x, d));
    String actual = sniffContainer(x);
    if (actual != null && sameFamily(actual, mParserName)) mParserName = actual;
    mDemux = x;
    // the samples in the order a parser reading the file meets them
    ArrayList<int[]> order = new ArrayList<>();
    for (int t = 0; t < x.tracks.size(); t++) for (int i = 0; i < x.tracks.get(t).count(); i++) order.add(new int[] {t, i});
    Collections.sort(order, (a, b) -> {
      Demux.Track ta = x.tracks.get(a[0]), tb = x.tracks.get(b[0]);
      long oa = ta.rawOffset(a[1]), ob = tb.rawOffset(b[1]);
      if (oa >= 0 && ob >= 0 && oa != ob) return Long.compare(oa, ob);
      int c = Long.compare(ta.timeUs(a[1]), tb.timeUs(b[1]));
      return c != 0 ? c : a[0] != b[0] ? Integer.compare(a[0], b[0]) : Integer.compare(a[1], b[1]);
    });
    mOrder = order.toArray(new int[0][]);
  }
  /** FlacParser hands on the FLAC frames (the platform's extractor decodes them): the stream marker and info as csd-0 */
  private static Demux.Track flacFrames(Demux x, byte[] d) {
    Demux.Track raw = x.tracks.get(0);
    Demux.Track t = new Demux.Track(MediaFormat.MIMETYPE_AUDIO_FLAC);
    t.format.setInteger(MediaFormat.KEY_SAMPLE_RATE, raw.format.getInteger(MediaFormat.KEY_SAMPLE_RATE));
    t.format.setInteger(MediaFormat.KEY_CHANNEL_COUNT, raw.format.getInteger(MediaFormat.KEY_CHANNEL_COUNT));
    int start = d.length >= 10 ? Demux.id3Size(d, 0) : 0;
    t.format.setByteBuffer("csd-0", java.nio.ByteBuffer.wrap(Demux.slice(d, start, Math.min(42, d.length - start))));
    for (int i = 0; i < raw.count(); i++) t.add(raw.rawOffset(i), raw.rawSize(i), raw.timeUs(i), raw.flags(i));
    t.format.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, Math.max(1, t.maxRawSize()));
    t.durationUs = raw.durationUs;
    return t;
  }

  private static String sniffContainer(Demux x) {
    String m = x.containerMime == null ? "" : x.containerMime;
    if (m.equals("video/webm") || m.equals("video/x-matroska")) return PARSER_NAME_MATROSKA;
    if (m.endsWith("/mp4")) return x.a2w$fragmented() ? PARSER_NAME_FMP4 : PARSER_NAME_MP4;
    if (m.equals("application/ogg")) return PARSER_NAME_OGG;
    if (m.equals("audio/x-wav")) return PARSER_NAME_WAV;
    if (m.equals("audio/flac")) return PARSER_NAME_FLAC;
    if (m.startsWith("audio/amr")) return PARSER_NAME_AMR;
    if (m.equals("audio/aac-adts")) return PARSER_NAME_ADTS;
    if (m.equals("audio/mpeg")) return PARSER_NAME_MP3;
    return null;
  }
  private static boolean sameFamily(String a, String b) {
    boolean ma = PARSER_NAME_MP4.equals(a) || PARSER_NAME_FMP4.equals(a), mb = PARSER_NAME_MP4.equals(b) || PARSER_NAME_FMP4.equals(b);
    return a.equals(b) || (ma && mb);
  }

  /** the track's format as the platform's parsers describe it */
  private static MediaFormat trackFormat(Demux.Track t) {
    MediaFormat f = new MediaFormat(t.format);
    if (t.durationUs > 0 && !f.containsKey(MediaFormat.KEY_DURATION)) f.setLong(MediaFormat.KEY_DURATION, t.durationUs);
    return f;
  }
  private DrmInitData drmInitData(Demux.Track t) {
    if (!mDemux.pssh.isEmpty() && t.crypto != null) {
      ArrayList<DrmInitData.SchemeInitData> list = new ArrayList<>();
      for (java.util.Map.Entry<a2w.jdk.util.UUID, byte[]> e : mDemux.psshMap().entrySet()) list.add(new DrmInitData.SchemeInitData(e.getKey(), "video/mp4", e.getValue()));
      return DrmInitData.a2w$of(list);
    }
    if (t.format.containsKey("crypto-key")) {
      java.nio.ByteBuffer b = t.format.getByteBuffer("crypto-key");
      byte[] data = new byte[b.remaining()];
      b.duplicate().get(data);
      return DrmInitData.a2w$single(new DrmInitData.SchemeInitData(DrmInitData.SchemeInitData.UUID_NIL, "video/webm", data));
    }
    return null;
  }
  private static MediaCodec.CryptoInfo cryptoInfo(Demux.Track t, int i) {
    if ((t.flags(i) & Demux.ENCRYPTED) == 0 || t.crypto == null || i >= t.crypto.length || t.crypto[i] == null) return null;
    Demux.CryptoSample s = t.crypto[i];
    MediaCodec.CryptoInfo info = new MediaCodec.CryptoInfo();
    info.set(s.clear.length, s.clear.clone(), s.encrypted.clone(), s.keyId != null && s.keyId.length == 16 ? s.keyId : new byte[16], s.iv, s.mode);
    info.setPattern(new MediaCodec.CryptoInfo.Pattern(s.cryptBlocks, s.skipBlocks));
    return info;
  }

  /** seeks to the point: the next samples are each track's from its time on (the primary track's from its sync sample) */
  public void seek(SeekPoint seekPoint) {
    if (mReleased) throw new IllegalStateException("The parser has been released");
    mPending = null;
    if (mOrder == null) return;
    long t = seekPoint.timeMicros;
    int from = mOrder.length;
    for (int k = 0; k < mOrder.length; k++) {
      Demux.Track tr = mDemux.tracks.get(mOrder[k][0]);
      if (tr.timeUs(mOrder[k][1]) >= t && (mOrder[k][0] != primaryTrack() || (tr.flags(mOrder[k][1]) & Demux.SYNC) != 0)) { from = k; break; }
    }
    mNextSample = from;
  }

  public void release() {
    mReleased = true;
    mInput = null;
    mDemux = null;
    mOrder = null;
    mPending = null;
  }

  /** the track seeks are made on: the first video track, else the first */
  private int primaryTrack() {
    if (mDemux == null) return 0;
    for (int i = 0; i < mDemux.tracks.size(); i++) if (mDemux.tracks.get(i).mime != null && mDemux.tracks.get(i).mime.startsWith("video/")) return i;
    return 0;
  }

  /** a sample's bytes for the consumer to read */
  private static final class SampleReader implements InputReader {
    final byte[] data;
    int pos;
    SampleReader(byte[] data) { this.data = data; }
    @Override public int read(byte[] buffer, int offset, int readLength) {
      if (pos >= data.length) return -1;
      int n = Math.min(readLength, data.length - pos);
      System.arraycopy(data, pos, buffer, offset, n);
      pos += n;
      return n;
    }
    @Override public long getPosition() { return pos; }
    @Override public long getLength() { return data.length - pos; }
  }

  public interface InputReader {
    int read(byte[] buffer, int offset, int readLength) throws IOException;
    long getPosition();
    long getLength();
  }

  public interface SeekableInputReader extends InputReader {
    void seekToPosition(long position);
  }

  public interface OutputConsumer {
    void onSeekMapFound(SeekMap seekMap);
    void onTrackCountFound(int numberOfTracks);
    void onTrackDataFound(int trackIndex, TrackData trackData);
    void onSampleDataFound(int trackIndex, InputReader inputReader) throws IOException;
    void onSampleCompleted(int trackIndex, long timeMicros, int flags, int size, int offset, MediaCodec.CryptoInfo cryptoInfo);
  }

  public static final class ParsingException extends IOException {
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public ParsingException(a2w.Hidden hidden) { super(); }
    private ParsingException(String message) { super(message); }
    static ParsingException a2w$create(String message) { return new ParsingException(message); }
  }

  public static final class UnrecognizedInputFormatException extends IOException {
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public UnrecognizedInputFormatException(a2w.Hidden hidden) { super(); }
    private UnrecognizedInputFormatException(String message) { super(message); }
    static UnrecognizedInputFormatException a2w$create(String[] extractorNames) {
      StringBuilder b = new StringBuilder("None of the available parsers ( ");
      b.append(extractorNames[0]);
      for (int i = 1; i < extractorNames.length; i++) b.append(", ").append(extractorNames[i]);
      b.append(") could read the stream.");
      return new UnrecognizedInputFormatException(b.toString());
    }
  }

  /** where seeks may go: the primary track's sync samples, at their positions in the file */
  public static final class SeekMap {
    public static final int UNKNOWN_DURATION = -2147483648;
    private final MediaParser mParser;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public SeekMap(a2w.Hidden hidden) { mParser = null; }
    SeekMap(MediaParser parser) { mParser = parser; }
    public long getDurationMicros() {
      if (mParser == null || mParser.mDemux == null) return UNKNOWN_DURATION;
      long d = -1;
      for (Demux.Track t : mParser.mDemux.tracks) {
        long td = t.durationUs;
        if (td <= 0 && t.count() > 0) td = t.timeUs(t.count() - 1);
        d = Math.max(d, td);
      }
      return d > 0 ? d : UNKNOWN_DURATION;
    }
    public boolean isSeekable() {
      if (mParser == null || mParser.mDemux == null || mParser.mDemux.tracks.isEmpty()) return false;
      Demux.Track t = mParser.mDemux.tracks.get(mParser.primaryTrack());
      for (int i = 0; i < t.count(); i++) if ((t.flags(i) & Demux.SYNC) != 0) return true;
      return false;
    }
    public Pair<SeekPoint, SeekPoint> getSeekPoints(long timeMicros) {
      if (!isSeekable()) return new Pair<>(SeekPoint.START, SeekPoint.START);
      Demux.Track t = mParser.mDemux.tracks.get(mParser.primaryTrack());
      int prev = -1, next = -1;
      for (int i = 0; i < t.count(); i++) {
        if ((t.flags(i) & Demux.SYNC) == 0) continue;
        if (t.timeUs(i) <= timeMicros) { if (prev < 0 || t.timeUs(i) > t.timeUs(prev)) prev = i; }
        else if (next < 0 || t.timeUs(i) < t.timeUs(next)) next = i;
      }
      if (prev < 0) prev = next;
      SeekPoint first = point(t, prev);
      if (t.timeUs(prev) == timeMicros || next < 0) return new Pair<>(first, first);
      return new Pair<>(first, point(t, next));
    }
    private static SeekPoint point(Demux.Track t, int i) {
      return new SeekPoint(t.timeUs(i), Math.max(0, t.rawOffset(i)));
    }
  }

  public static final class SeekPoint {
    public static final SeekPoint START = new SeekPoint(0, 0);
    public final long timeMicros;
    public final long position;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public SeekPoint(a2w.Hidden hidden) { this(0, 0); }
    private SeekPoint(long timeMicros, long position) { this.timeMicros = timeMicros; this.position = position; }
    @Override public String toString() { return "[timeMicros=" + timeMicros + ", position=" + position + "]"; }
    @Override public boolean equals(Object obj) {
      if (this == obj) return true;
      if (obj == null || getClass() != obj.getClass()) return false;
      SeekPoint other = (SeekPoint) obj;
      return timeMicros == other.timeMicros && position == other.position;
    }
    @Override public int hashCode() { int result = (int) timeMicros; result = 31 * result + (int) position; return result; }
  }

  public static final class TrackData {
    public final MediaFormat mediaFormat;
    public final DrmInitData drmInitData;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public TrackData(a2w.Hidden hidden) { this(new MediaFormat(), null); }
    private TrackData(MediaFormat mediaFormat, DrmInitData drmInitData) { this.mediaFormat = mediaFormat; this.drmInitData = drmInitData; }
  }
}
