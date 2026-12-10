package com.a2w.jnitest;

import android.content.res.AssetFileDescriptor;
import android.graphics.ImageFormat;
import android.media.ApplicationMediaCapabilities;
import android.media.AsyncPlayer;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioPlaybackConfiguration;
import android.media.AudioTrack;
import android.media.Image;
import android.media.ImageReader;
import android.media.LoudnessCodecController;
import android.media.MediaActionSound;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaParser;
import android.media.MediaPlayer;
import android.media.MediaScannerConnection;
import android.media.MediaSync;
import android.media.MediaSyncEvent;
import android.media.MediaTimestamp;
import android.media.PlaybackParams;
import android.media.SoundPool;
import android.media.SyncParams;
import android.media.TimedMetaData;
import android.media.ToneGenerator;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.Parcel;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.List;

/** ToneGenerator, SoundPool, MediaActionSound, MediaSync, MediaParser, playback configurations, timed text and the rest. */
final class MediaMiscChecks {
  private MediaMiscChecks() {}

  static final String TITLE = "media players: ToneGenerator, SoundPool, MediaSync, MediaParser, playback configurations, timed text";

  static void run(MainActivity t) {
    StringBuilder b = new StringBuilder();
    new Thread(() -> {
      boolean ok = true;
      String[] names = {"tones", "pool", "sync", "parser", "text", "misc"};
      for (String n : names) {
        boolean r;
        try {
          switch (n) {
            case "tones": r = tones(t, b); break;
            case "pool": r = pool(t, b); break;
            case "sync": r = sync(t, b); break;
            case "parser": r = parser(t, b); break;
            case "text": r = text(t, b); break;
            default: r = misc(t, b); break;
          }
        } catch (Throwable e) {
          android.util.Log.e("JNITEST", "media players " + n, e);
          b.append(' ').append(n).append('=').append(e);
          r = false;
        }
        ok &= r;
      }
      final boolean pass = ok;
      new Handler(Looper.getMainLooper()).post(() -> t.check(TITLE, pass, b.toString()));
    }, "media-players").start();
  }

  static byte[] asset(MainActivity t, String name) throws Exception {
    try (InputStream in = t.getAssets().open("media/" + name)) {
      ByteArrayOutputStream o = new ByteArrayOutputStream();
      byte[] buf = new byte[8192];
      for (int n; (n = in.read(buf)) > 0; ) o.write(buf, 0, n);
      return o.toByteArray();
    }
  }

  /** ToneGenerator; playback configurations and their callback while its track plays */
  static boolean tones(MainActivity t, StringBuilder b) throws Exception {
    AudioManager am = t.getSystemService(AudioManager.class);
    HandlerThread ht = new HandlerThread("playback-cb");
    ht.start();
    final int[] changes = {0};
    final int[] activeSeen = {0};
    AudioManager.AudioPlaybackCallback cb = new AudioManager.AudioPlaybackCallback() {
      @Override public void onPlaybackConfigChanged(List<AudioPlaybackConfiguration> configs) {
        changes[0]++;
        activeSeen[0] = Math.max(activeSeen[0], configs.size());
      }
    };
    am.registerAudioPlaybackCallback(cb, new Handler(ht.getLooper()));
    ToneGenerator tg = new ToneGenerator(AudioManager.STREAM_MUSIC, 80);
    boolean started = tg.startTone(ToneGenerator.TONE_DTMF_5, 300);
    Thread.sleep(120);
    List<AudioPlaybackConfiguration> active = am.getActivePlaybackConfigurations();
    boolean config = false;
    for (AudioPlaybackConfiguration c : active) {
      Parcel p = Parcel.obtain();
      c.writeToParcel(p, 0);
      p.setDataPosition(0);
      AudioPlaybackConfiguration back = AudioPlaybackConfiguration.CREATOR.createFromParcel(p);
      p.recycle();
      config |= c.getAudioAttributes() != null && back.equals(c) && back.hashCode() == c.hashCode() && c.getAudioDeviceInfo() == null
          && c.toString().contains("AudioPlaybackConfiguration");
    }
    boolean signalOff = tg.startTone(ToneGenerator.TONE_CDMA_SIGNAL_OFF);
    boolean bad = !tg.startTone(1000);
    boolean restart = tg.startTone(ToneGenerator.TONE_PROP_BEEP);
    Thread.sleep(150);
    tg.stopTone();
    int session = tg.getAudioSessionId();
    tg.release();
    boolean afterRelease = false;
    try { tg.startTone(ToneGenerator.TONE_DTMF_1); } catch (RuntimeException e) { afterRelease = true; }
    Thread.sleep(200);
    am.unregisterAudioPlaybackCallback(cb);
    ht.quitSafely();
    boolean ok = started && config && signalOff && bad && restart && session > 0 && afterRelease && changes[0] >= 2 && activeSeen[0] >= 1
        && am.getActivePlaybackConfigurations().isEmpty();
    b.append(" tones=").append(ok);
    if (!ok) b.append(" (").append(started).append(config).append(active.size()).append(signalOff).append(bad).append(restart)
        .append(session).append(afterRelease).append(changes[0]).append('/').append(activeSeen[0]).append(')');
    return ok;
  }

  /** SoundPool's builder, loading and its streams' priorities; MediaActionSound */
  static boolean pool(MainActivity t, StringBuilder b) throws Exception {
    HandlerThread ht = new HandlerThread("pool");
    ht.start();
    final SoundPool[] holder = new SoundPool[1];
    final int[] loaded = {0, -1};
    new Handler(ht.getLooper()).post(() -> {
      SoundPool sp = new SoundPool.Builder().setMaxStreams(1)
          .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build()).build();
      sp.setOnLoadCompleteListener((p, id, status) -> { synchronized (loaded) { loaded[0] = id; loaded[1] = status; loaded.notifyAll(); } });
      holder[0] = sp;
      synchronized (holder) { holder.notifyAll(); }
    });
    synchronized (holder) { while (holder[0] == null) holder.wait(1000); }
    SoundPool sp = holder[0];
    int id;
    try (AssetFileDescriptor afd = t.getAssets().openFd("media/tone.wav")) { id = sp.load(afd, 1); }
    synchronized (loaded) { long until = System.currentTimeMillis() + 5000; while (loaded[0] != id && System.currentTimeMillis() < until) loaded.wait(200); }
    boolean load = id > 0 && loaded[0] == id && loaded[1] == 0;
    int s1 = sp.play(id, 1f, 1f, 5, -1, 1f);
    int s2 = sp.play(id, 1f, 1f, 1, 0, 1f);    // lower priority than the one stream playing: not played
    int s3 = sp.play(id, 0.5f, 0.5f, 5, 0, 1.5f);   // the same priority: takes the stream's place
    sp.setRate(s3, 0.8f);
    sp.setLoop(s3, 1);
    sp.setPriority(s3, 9);
    sp.autoPause();
    sp.autoResume();
    sp.stop(s3);
    boolean badMax = false;
    try { new SoundPool.Builder().setMaxStreams(0); } catch (IllegalArgumentException e) { badMax = true; }
    boolean unload = sp.unload(id) && !sp.unload(id) && sp.play(id, 1f, 1f, 0, 0, 1f) == 0;
    sp.release();
    ht.quitSafely();

    MediaActionSound mas = new MediaActionSound();
    mas.load(MediaActionSound.SHUTTER_CLICK);
    mas.play(MediaActionSound.FOCUS_COMPLETE);
    mas.play(MediaActionSound.SHUTTER_CLICK);
    boolean unknown = false;
    try { mas.play(7); } catch (RuntimeException e) { unknown = true; }
    Thread.sleep(300);
    mas.release();
    boolean action = unknown && !MediaActionSound.mustPlayShutterSound();

    AsyncPlayer ap = new AsyncPlayer("a2w");
    File wav = MediaFileChecks.copy(t, "tone.wav");
    ap.play(t, Uri.fromFile(wav), false, new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build());
    Thread.sleep(300);
    ap.stop();

    boolean ok = load && s1 > 0 && s2 == 0 && s3 > 0 && s3 != s1 && badMax && unload && action;
    b.append(" pool=").append(ok);
    if (!ok) b.append(" (").append(load).append(id).append('/').append(loaded[0]).append(loaded[1]).append(' ').append(s1).append(',').append(s2).append(',').append(s3)
        .append(badMax).append(unload).append(action).append(')');
    return ok;
  }

  /** MediaSync: decoded frames shown on an ImageReader's surface at their clock times; audio played through it */
  static boolean sync(MainActivity t, StringBuilder b) throws Exception {
    HandlerThread ht = new HandlerThread("sync");
    ht.start();
    Handler h = new Handler(ht.getLooper());
    // video: no audio, so the frames set the clock
    ImageReader reader = ImageReader.newInstance(64, 48, ImageFormat.YUV_420_888, 4);
    final long[] stamps = new long[32];
    final int[] frames = {0};
    reader.setOnImageAvailableListener(r -> {
      Image im = r.acquireNextImage();
      if (im == null) return;
      if (frames[0] < stamps.length) stamps[frames[0]] = im.getTimestamp();
      frames[0]++;
      im.close();
    }, h);
    MediaSync vs = new MediaSync();
    vs.setSurface(reader.getSurface());
    android.view.Surface input = vs.createInputSurface();
    boolean twice = false;
    try { vs.createInputSurface(); } catch (IllegalStateException e) { twice = true; }
    vs.setPlaybackParams(new PlaybackParams().setSpeed(1.0f));
    MediaExtractor x = new MediaExtractor();
    x.setDataSource(MediaFileChecks.copy(t, "clip.webm").getPath());
    long start = System.nanoTime();
    long[] r = MediaCodecChecks.decode(x, 0, MediaCodec.createDecoderByType("video/x-vnd.on2.vp8"), input, new Object[1], null);
    Thread.sleep(400);
    long took = (System.nanoTime() - start) / 1000000;
    x.release();
    MediaTimestamp vts = vs.getTimestamp();
    boolean ordered = frames[0] >= 5;
    for (int i = 1; i < Math.min(frames[0], stamps.length); i++) ordered &= stamps[i] >= stamps[i - 1];
    // the frames came at about their times: 10 frames of a second's clip take most of a second
    boolean video = r[0] == 10 && ordered && twice && took >= 500 && vts != null && vts.getMediaClockRate() == 1.0f;
    vs.release();
    reader.close();

    // audio: the buffers go back to the callback as the track takes them; the clock follows the track
    int rate = 16000;
    AudioTrack track = new AudioTrack.Builder()
        .setAudioFormat(new AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
        .setTransferMode(AudioTrack.MODE_STREAM).setBufferSizeInBytes(rate).build();
    MediaSync as = new MediaSync();
    as.setAudioTrack(track);
    final int[] consumed = {0};
    as.setCallback(new MediaSync.Callback() {
      @Override public void onAudioBufferConsumed(MediaSync sync, ByteBuffer audioBuffer, int bufferId) { consumed[0]++; }
    }, h);
    boolean noTs = as.getTimestamp() == null;
    as.setPlaybackParams(new PlaybackParams().setSpeed(1.0f));
    for (int k = 0; k < 10; k++) {
      ByteBuffer buf = ByteBuffer.allocateDirect(rate / 10 * 2);
      for (int i = 0; i < rate / 10; i++) buf.putShort((short) (Math.sin(2 * Math.PI * 440 * (k * rate / 10 + i) / rate) * 3000));
      buf.flip();
      as.queueAudio(buf, k, k * 100000L);
    }
    Thread.sleep(500);
    MediaTimestamp ats = as.getTimestamp();
    Thread.sleep(150);
    MediaTimestamp ats2 = as.getTimestamp();
    SyncParams sp = as.getSyncParams();
    PlaybackParams pp = as.getPlaybackParams();
    boolean badSync = false;
    try { as.setSyncParams(new SyncParams().setTolerance(1.5f)); } catch (IllegalArgumentException e) { badSync = true; }
    as.flush();
    as.release();
    track.release();
    ht.quitSafely();
    boolean audio = noTs && consumed[0] >= 3 && ats != null && ats2 != null && ats2.getAnchorMediaTimeUs() > ats.getAnchorMediaTimeUs()
        && sp.getSyncSource() == SyncParams.SYNC_SOURCE_DEFAULT && Math.abs(sp.getTolerance() - 0.044f) < 1e-4 && pp.getSpeed() == 1.0f && badSync;
    boolean ok = video && audio;
    b.append(" sync=").append(ok);
    if (!ok) b.append(" (").append(video).append(r[0]).append('/').append(frames[0]).append(ordered).append(twice).append(took).append(vts)
        .append(' ').append(audio).append(noTs).append(consumed[0]).append(ats).append(ats2).append(badSync).append(')');
    return ok;
  }

  /** MediaParser over a file's bytes: tracks, seek map, samples, a seek; its names, parameters and errors */
  static boolean parser(MainActivity t, StringBuilder b) throws Exception {
    final byte[] d = asset(t, "clip.mp4");
    final int[] pos = {0};
    MediaParser.SeekableInputReader in = new MediaParser.SeekableInputReader() {
      @Override public int read(byte[] buf, int off, int len) {
        if (pos[0] >= d.length) return -1;
        int n = Math.min(len, Math.min(3000, d.length - pos[0]));
        System.arraycopy(d, pos[0], buf, off, n);
        pos[0] += n;
        return n;
      }
      @Override public long getPosition() { return pos[0]; }
      @Override public long getLength() { return d.length; }
      @Override public void seekToPosition(long p) { pos[0] = (int) p; }
    };
    final int[] counts = new int[2], keys = new int[2];
    final long[] firstAfterSeek = {-1};
    final String[] mimes = new String[2];
    final int[] trackCount = {0};
    final MediaParser.SeekMap[] map = new MediaParser.SeekMap[1];
    final boolean[] seeked = {false};
    final byte[] buf = new byte[1 << 16];
    MediaParser p = MediaParser.create(new MediaParser.OutputConsumer() {
      @Override public void onSeekMapFound(MediaParser.SeekMap seekMap) { map[0] = seekMap; }
      @Override public void onTrackCountFound(int n) { trackCount[0] = n; }
      @Override public void onTrackDataFound(int i, MediaParser.TrackData td) { if (i < 2) mimes[i] = td.mediaFormat.getString(MediaFormat.KEY_MIME); }
      @Override public void onSampleDataFound(int i, MediaParser.InputReader r) throws java.io.IOException {
        // a sample read in two goes
        int n = r.read(buf, 0, (int) Math.max(1, r.getLength() / 2));
        if (n > 0 && r.getLength() > 0) r.read(buf, n, (int) r.getLength());
      }
      @Override public void onSampleCompleted(int i, long timeUs, int flags, int size, int offset, MediaCodec.CryptoInfo ci) {
        if (seeked[0]) { if (firstAfterSeek[0] < 0 && i == 0) firstAfterSeek[0] = timeUs; return; }
        counts[i]++;
        if ((flags & MediaParser.SAMPLE_FLAG_KEY_FRAME) != 0) keys[i]++;
      }
    });
    boolean unknownBefore = MediaParser.PARSER_NAME_UNKNOWN.equals(p.getParserName());
    boolean params = p.supportsParameter(MediaParser.PARAMETER_MP4_IGNORE_EDIT_LISTS) && !p.supportsParameter("x.y");
    p.setParameter(MediaParser.PARAMETER_MP4_IGNORE_EDIT_LISTS, false);
    try { p.setParameter(MediaParser.PARAMETER_MP4_IGNORE_EDIT_LISTS, "yes"); params = false; } catch (IllegalArgumentException e) { }
    int guard = 0;
    while (p.advance(in) && guard++ < 1000) { }
    boolean parsed = MediaParser.PARSER_NAME_MP4.equals(p.getParserName()) && trackCount[0] == 2 && "video/avc".equals(mimes[0])
        && "audio/mp4a-latm".equals(mimes[1]) && counts[0] == 10 && counts[1] > 10 && keys[0] >= 1 && map[0] != null && map[0].isSeekable()
        && Math.abs(map[0].getDurationMicros() - 1000000) < 100000;
    // a seek to the key frame at or before 0.5 s, and on from there
    android.util.Pair<MediaParser.SeekPoint, MediaParser.SeekPoint> sp = map[0].getSeekPoints(500000);
    seeked[0] = true;
    p.seek(sp.first);
    guard = 0;
    while (p.advance(in) && guard++ < 1000) { }
    boolean seek = sp.first.timeMicros <= 500000 && firstAfterSeek[0] == sp.first.timeMicros && MediaParser.SeekPoint.START.timeMicros == 0;
    p.release();
    // what else: names for formats, unknown input, a parser by name
    MediaFormat webm = new MediaFormat();
    webm.setString(MediaFormat.KEY_MIME, "video/webm");
    boolean names = MediaParser.getParserNames(webm).contains(MediaParser.PARSER_NAME_MATROSKA) && MediaParser.getParserNames(new MediaFormat()).size() == 14;
    final byte[] junk = new byte[2000];
    for (int i = 0; i < junk.length; i++) junk[i] = (byte) (i * 7 + 3);
    final int[] jpos = {0};
    MediaParser.SeekableInputReader jin = new MediaParser.SeekableInputReader() {
      @Override public int read(byte[] bb, int off, int len) { if (jpos[0] >= junk.length) return -1; int n = Math.min(len, junk.length - jpos[0]); System.arraycopy(junk, jpos[0], bb, off, n); jpos[0] += n; return n; }
      @Override public long getPosition() { return jpos[0]; }
      @Override public long getLength() { return junk.length; }
      @Override public void seekToPosition(long q) { jpos[0] = (int) q; }
    };
    boolean unrecognized = false;
    MediaParser jp = MediaParser.create(new MediaParser.OutputConsumer() {
      public void onSeekMapFound(MediaParser.SeekMap s) { }
      public void onTrackCountFound(int n) { }
      public void onTrackDataFound(int i, MediaParser.TrackData td) { }
      public void onSampleDataFound(int i, MediaParser.InputReader r) { }
      public void onSampleCompleted(int i, long tt, int f, int s, int o, MediaCodec.CryptoInfo c) { }
    });
    try { for (int k = 0; k < 10 && jp.advance(jin); k++) { } } catch (MediaParser.UnrecognizedInputFormatException e) { unrecognized = true; }
    jp.release();
    boolean byName = MediaParser.PARSER_NAME_OGG.equals(MediaParser.createByName(MediaParser.PARSER_NAME_OGG, null).getParserName());
    boolean badName = false;
    try { MediaParser.createByName("no.such.Parser", null); } catch (IllegalArgumentException e) { badName = true; }
    boolean ok = unknownBefore && params && parsed && seek && names && unrecognized && byName && badName;
    b.append(" parser=").append(ok);
    if (!ok) b.append(" (").append(unknownBefore).append(params).append(parsed).append(p.getParserName()).append(trackCount[0])
        .append(mimes[0]).append(counts[0]).append('/').append(counts[1]).append(keys[0]).append(map[0] == null ? "-" : map[0].getDurationMicros() + "")
        .append(seek).append(sp.first).append(firstAfterSeek[0]).append(names).append(unrecognized).append(byName).append(badName).append(')');
    return ok;
  }

  /** MediaPlayer's SubRip timed text reaching the listener as it plays */
  static boolean text(MainActivity t, StringBuilder b) throws Exception {
    File srt = new File(t.getCacheDir(), "cues.srt");
    try (FileOutputStream o = new FileOutputStream(srt)) {
      o.write("1\n00:00:00,050 --> 00:00:00,600\nHello\nthere\n\n2\n00:00:00,700 --> 00:00:00,900\nBye\n".getBytes("UTF-8"));
    }
    final java.util.ArrayList<String> got = new java.util.ArrayList<>();
    final Object lock = new Object();
    final MediaPlayer[] mp = new MediaPlayer[1];
    final Throwable[] err = new Throwable[1];
    new Handler(Looper.getMainLooper()).post(() -> {
      try {
        MediaPlayer m = new MediaPlayer();
        mp[0] = m;
        m.setDataSource(MediaFileChecks.copy(t, "clip.mp4").getPath());
        m.setVolume(0f, 0f);
        m.prepare();
        m.addTimedTextSource(srt.getPath(), MediaPlayer.MEDIA_MIMETYPE_TEXT_SUBRIP);
        MediaPlayer.TrackInfo[] ti = m.getTrackInfo();
        for (int i = 0; i < ti.length; i++) if (ti[i].getTrackType() == MediaPlayer.TrackInfo.MEDIA_TRACK_TYPE_TIMEDTEXT) m.selectTrack(i);
        m.setOnTimedTextListener((player, text) -> {
          synchronized (lock) {
            got.add(text == null ? null : text.getText() + "|" + text.getBounds());
            lock.notifyAll();
          }
        });
        m.start();
      } catch (Throwable e) {
        err[0] = e;
      }
    });
    synchronized (lock) {
      long until = System.currentTimeMillis() + 6000;
      while (got.size() < 2 && System.currentTimeMillis() < until && err[0] == null) lock.wait(200);
    }
    Thread.sleep(100);
    new Handler(Looper.getMainLooper()).post(() -> { if (mp[0] != null) mp[0].release(); });
    if (err[0] != null) throw new RuntimeException(err[0]);
    boolean cues = got.size() >= 2 && "Hello\nthere|null".equals(got.get(0)) && got.get(1) == null;
    TimedMetaData md = new TimedMetaData(1234, new byte[] {1, 2});
    boolean data = md.getTimestamp() == 1234 && md.getMetaData().length == 2;
    boolean ok = cues && data;
    b.append(" text=").append(ok);
    if (!ok) b.append(" (").append(got).append(data).append(')');
    return ok;
  }

  /** loudness parameters for a decoder, scanning, capabilities, sync events, the DRM exceptions' errors */
  static boolean misc(MainActivity t, StringBuilder b) throws Exception {
    // a decoder of the session's AAC gets the speaker's DRC settings, now and while a player of the session plays
    AudioTrack track = new AudioTrack.Builder()
        .setAudioFormat(new AudioFormat.Builder().setSampleRate(16000).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
        .setTransferMode(AudioTrack.MODE_STREAM).build();
    final int[] updates = {0};
    LoudnessCodecController lc = LoudnessCodecController.create(track.getAudioSessionId(), Runnable::run,
        new LoudnessCodecController.OnLoudnessCodecUpdateListener() {
          @Override public Bundle onLoudnessCodecUpdate(MediaCodec codec, Bundle values) { updates[0]++; return values; }
        });
    MediaExtractor x = new MediaExtractor();
    x.setDataSource(t.getAssets().openFd("media/clip.mp4"));
    MediaCodec aac = MediaCodec.createDecoderByType(MediaFormat.MIMETYPE_AUDIO_AAC);
    aac.configure(x.getTrackFormat(1), null, null, 0);
    MediaCodec vp8 = MediaCodec.createDecoderByType("video/x-vnd.on2.vp8");
    MediaFormat vf = MediaFormat.createVideoFormat("video/x-vnd.on2.vp8", 64, 48);
    vp8.configure(vf, null, null, 0);
    boolean added = lc.addMediaCodec(aac) && !lc.addMediaCodec(vp8);
    boolean dup = false;
    try { lc.addMediaCodec(aac); } catch (IllegalArgumentException e) { dup = true; }
    Bundle params = lc.getLoudnessCodecParams(aac);
    track.play();
    Thread.sleep(100);
    lc.removeMediaCodec(aac);
    lc.close();
    track.release();
    aac.release(); vp8.release(); x.release();
    boolean loudness = added && dup && params.getInt(MediaFormat.KEY_AAC_DRC_TARGET_REFERENCE_LEVEL) == 64
        && params.getInt(MediaFormat.KEY_AAC_DRC_HEAVY_COMPRESSION) == 1 && updates[0] >= 1;

    final Uri[] scanned = {null};
    final Object lock = new Object();
    File mp3 = MediaFileChecks.copy(t, "tone.mp3");
    MediaScannerConnection.scanFile(t, new String[] {mp3.getPath()}, null, (path, uri) -> { synchronized (lock) { scanned[0] = uri; lock.notifyAll(); } });
    synchronized (lock) { long until = System.currentTimeMillis() + 5000; while (scanned[0] == null && System.currentTimeMillis() < until) lock.wait(200); }
    final boolean[] connected = {false};
    MediaScannerConnection conn = new MediaScannerConnection(t, new MediaScannerConnection.MediaScannerConnectionClient() {
      @Override public void onMediaScannerConnected() { connected[0] = true; }
      @Override public void onScanCompleted(String path, Uri uri) { }
    });
    conn.connect();
    boolean scan = scanned[0] != null && connected[0] && conn.isConnected();
    conn.disconnect();
    scan &= !conn.isConnected();

    org.xmlpull.v1.XmlPullParser xp = android.util.Xml.newPullParser();
    xp.setFeature(org.xmlpull.v1.XmlPullParser.FEATURE_PROCESS_NAMESPACES, true);
    xp.setInput(new java.io.StringReader("<media-capabilities xmlns:android=\"http://schemas.android.com/apk/res/android\">"
        + "<format android:name=\"HEVC\" supported=\"true\"/><format android:name=\"HDR10\" supported=\"false\"/></media-capabilities>"));
    ApplicationMediaCapabilities caps = ApplicationMediaCapabilities.createFromXml(xp);
    boolean capabilities = caps.isVideoMimeTypeSupported(MediaFormat.MIMETYPE_VIDEO_HEVC) && !caps.isHdrTypeSupported(android.media.MediaFeature.HdrType.HDR10)
        && caps.isFormatSpecified(android.media.MediaFeature.HdrType.HDR10) && !caps.isFormatSpecified(android.media.MediaFeature.HdrType.HLG);

    MediaSyncEvent ev = MediaSyncEvent.createEvent(MediaSyncEvent.SYNC_EVENT_PRESENTATION_COMPLETE).setAudioSessionId(7);
    Parcel p = Parcel.obtain();
    ev.writeToParcel(p, 0);
    p.setDataPosition(0);
    MediaSyncEvent back = MediaSyncEvent.CREATOR.createFromParcel(p);
    p.recycle();
    boolean badEvent = false;
    try { MediaSyncEvent.createEvent(42); } catch (IllegalArgumentException e) { badEvent = true; }
    SyncParams defaults = new SyncParams().setSyncSource(SyncParams.SYNC_SOURCE_AUDIO).allowDefaults();
    boolean events = back.equals(ev) && back.getAudioSessionId() == 7 && back.getType() == MediaSyncEvent.SYNC_EVENT_PRESENTATION_COMPLETE && badEvent
        && defaults.getSyncSource() == SyncParams.SYNC_SOURCE_AUDIO && defaults.getAudioAdjustMode() == SyncParams.AUDIO_ADJUST_MODE_DEFAULT;
    android.media.MediaDrmException de = new android.media.NotProvisionedException("np");
    boolean errors = de.getVendorError() == 0 && de.getOemError() == 0 && de.getErrorContext() == 0;
    boolean ok = loudness && scan && capabilities && events && errors;
    b.append(" misc=").append(ok);
    if (!ok) b.append(" (").append(loudness).append(added).append(dup).append(params).append(updates[0]).append(scan).append(scanned[0])
        .append(capabilities).append(events).append(errors).append(')');
    return ok;
  }
}
