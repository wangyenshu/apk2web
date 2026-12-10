// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.media;

import android.os.Bundle;
import android.util.Log;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.Executor;

/**
 * Loudness parameters for AAC decoders of an audio session (AOSP's controller and dispatcher, with AudioService's
 * LoudnessCodecHelper): the page plays through the device's speaker, a small one (as a phone's), so a codec gets the
 * small range's DRC settings, through the listener, while a player of its session plays.
 */
public class LoudnessCodecController implements AutoCloseable {
  private static final String TAG = "LoudnessCodecController";
  private static final int METADATA_MPEG_4 = 1, METADATA_MPEG_D = 2;

  public interface OnLoudnessCodecUpdateListener {
    default Bundle onLoudnessCodecUpdate(MediaCodec mediaCodec, Bundle codecValues) { return codecValues; }
  }

  /** the controllers with updates started, for the players' state changes */
  private static final ArrayList<LoudnessCodecController> sControllers = new ArrayList<>();

  private final Object mLock = new Object();
  private final int mSessionId;
  private final Executor mExecutor;
  private final OnLoudnessCodecUpdateListener mListener;
  /** the codecs by their loudness info: metadata type and downmixing */
  private final HashMap<Long, Set<MediaCodec>> mMediaCodecs = new HashMap<>();
  private boolean mClosed;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public LoudnessCodecController(a2w.Hidden hidden) { this(0, Runnable::run, new OnLoudnessCodecUpdateListener() {}); }
  private LoudnessCodecController(int sessionId, Executor executor, OnLoudnessCodecUpdateListener listener) {
    mSessionId = sessionId;
    mExecutor = executor;
    mListener = listener;
  }

  public static LoudnessCodecController create(int sessionId) {
    return start(new LoudnessCodecController(sessionId, a2w.jdk.util.concurrent.Executors.newSingleThreadExecutor(), new OnLoudnessCodecUpdateListener() {}));
  }
  public static LoudnessCodecController create(int sessionId, Executor executor, OnLoudnessCodecUpdateListener listener) {
    Objects.requireNonNull(executor, "Executor cannot be null");
    Objects.requireNonNull(listener, "OnLoudnessCodecUpdateListener cannot be null");
    return start(new LoudnessCodecController(sessionId, executor, listener));
  }
  private static LoudnessCodecController start(LoudnessCodecController c) {
    synchronized (sControllers) { sControllers.add(c); }
    return c;
  }

  public boolean addMediaCodec(MediaCodec mediaCodec) {
    final MediaCodec mc = Objects.requireNonNull(mediaCodec, "MediaCodec for addMediaCodec cannot be null");
    Long info = codecInfo(mc);
    if (info == null) {
      Log.v(TAG, "Could not extract codec loudness information");
      return false;
    }
    synchronized (mLock) {
      Set<MediaCodec> set = mMediaCodecs.computeIfAbsent(info, k -> new HashSet<>());
      if (!set.add(mc)) throw new IllegalArgumentException("Loudness controller already added " + mediaCodec);
    }
    // a player of the session plays: the codec's parameters are updated now
    if (PlayerBase.a2w$sessionActive(mSessionId)) dispatch(mc, info);
    return true;
  }

  public void removeMediaCodec(MediaCodec mediaCodec) {
    Long info = codecInfo(Objects.requireNonNull(mediaCodec, "MediaCodec for removeMediaCodec cannot be null"));
    if (info == null) throw new IllegalArgumentException("Could not extract codec loudness information");
    synchronized (mLock) {
      Set<MediaCodec> set = mMediaCodecs.get(info);
      if (set == null || !set.remove(mediaCodec)) throw new IllegalArgumentException("Loudness controller does not contain " + mediaCodec);
      if (set.isEmpty()) mMediaCodecs.remove(info);
    }
  }

  public Bundle getLoudnessCodecParams(MediaCodec mediaCodec) {
    Objects.requireNonNull(mediaCodec, "MediaCodec cannot be null");
    Long info = codecInfo(mediaCodec);
    if (info == null) throw new IllegalArgumentException("MediaCodec does not have valid codec information");
    synchronized (mLock) {
      Set<MediaCodec> codecs = mMediaCodecs.get(info);
      if (codecs == null || !codecs.contains(mediaCodec)) throw new IllegalArgumentException("MediaCodec was not added for loudness annotation");
    }
    return params(info);
  }

  @Override public void close() {
    synchronized (mLock) { mMediaCodecs.clear(); mClosed = true; }
    synchronized (sControllers) { sControllers.remove(this); }
  }

  /** (runtime) a player of the session started: its controllers' codecs get the parameters */
  static void a2w$playerStarted(int sessionId) {
    ArrayList<LoudnessCodecController> cs;
    synchronized (sControllers) { cs = new ArrayList<>(sControllers); }
    for (LoudnessCodecController c : cs) {
      if (c.mSessionId != sessionId) continue;
      HashMap<Long, Set<MediaCodec>> codecs;
      synchronized (c.mLock) { codecs = new HashMap<>(c.mMediaCodecs); }
      for (java.util.Map.Entry<Long, Set<MediaCodec>> e : codecs.entrySet()) for (MediaCodec mc : e.getValue()) c.dispatch(mc, e.getKey());
    }
  }

  private void dispatch(MediaCodec mc, long info) {
    final Bundle values = params(info);
    mExecutor.execute(() -> {
      synchronized (mLock) { if (mClosed) return; }
      Bundle b = mListener.onLoudnessCodecUpdate(mc, new Bundle(values));
      if (b == null) return;
      // only the loudness keys reach the codec
      Bundle filtered = new Bundle();
      for (String k : new String[] {MediaFormat.KEY_AAC_DRC_TARGET_REFERENCE_LEVEL, MediaFormat.KEY_AAC_DRC_HEAVY_COMPRESSION,
          MediaFormat.KEY_AAC_DRC_EFFECT_TYPE, MediaFormat.KEY_AAC_DRC_BOOST_FACTOR, MediaFormat.KEY_AAC_DRC_ATTENUATION_FACTOR,
          MediaFormat.KEY_AAC_DRC_OUTPUT_LOUDNESS, MediaFormat.KEY_AAC_DRC_ALBUM_MODE, MediaFormat.KEY_AAC_ENCODED_TARGET_LEVEL}) {
        if (b.containsKey(k)) filtered.putInt(k, b.getInt(k));
      }
      try {
        if (!filtered.isEmpty()) mc.setParameters(filtered);
      } catch (IllegalStateException e) {
        Log.w(TAG, "Cannot update codec parameters", e);
      }
    });
  }

  /** LoudnessCodecHelper's parameters for the built-in speaker: the small SPL range */
  private static Bundle params(long info) {
    int metadata = (int) (info >> 1);
    Bundle b = new Bundle();
    b.putInt(MediaFormat.KEY_AAC_DRC_TARGET_REFERENCE_LEVEL, 64);
    if (metadata == METADATA_MPEG_4) b.putInt(MediaFormat.KEY_AAC_DRC_HEAVY_COMPRESSION, 1);
    else if (metadata == METADATA_MPEG_D) b.putInt(MediaFormat.KEY_AAC_DRC_EFFECT_TYPE, 3);
    return b;
  }

  /** the codec's loudness info (metadata type, whether it downmixes), or null for codecs without loudness metadata */
  private static Long codecInfo(MediaCodec mediaCodec) {
    final MediaCodecInfo codecInfo = mediaCodec.getCodecInfo();
    if (codecInfo.isEncoder()) {
      Log.w(TAG, "MediaCodec used for encoding does not support loudness annotation");
      return null;
    }
    try {
      final MediaFormat inputFormat = mediaCodec.getInputFormat();
      final String mimeType = inputFormat.getString(MediaFormat.KEY_MIME);
      int metadata;
      if (MediaFormat.MIMETYPE_AUDIO_AAC.equalsIgnoreCase(mimeType)) {
        int aacProfile = inputFormat.containsKey(MediaFormat.KEY_AAC_PROFILE) ? inputFormat.getInteger(MediaFormat.KEY_AAC_PROFILE) : -1;
        int profile = inputFormat.containsKey(MediaFormat.KEY_PROFILE) ? inputFormat.getInteger(MediaFormat.KEY_PROFILE) : -1;
        metadata = aacProfile == MediaCodecInfo.CodecProfileLevel.AACObjectXHE || profile == MediaCodecInfo.CodecProfileLevel.AACObjectXHE
            ? METADATA_MPEG_D : METADATA_MPEG_4;
      } else {
        Log.w(TAG, "MediaCodec mime type not supported for loudness annotation");
        return null;
      }
      final MediaFormat outputFormat = mediaCodec.getOutputFormat();
      boolean downmixing = outputFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT) && inputFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)
          && outputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT) < inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
      return ((long) metadata << 1) | (downmixing ? 1 : 0);
    } catch (IllegalStateException e) {
      Log.e(TAG, "MediaCodec is not configured", e);
      return null;
    }
  }
}
