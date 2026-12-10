package com.a2w.jnitest;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTimestamp;
import android.media.AudioTrack;
import android.media.PlaybackParams;
import android.media.VolumeShaper;
import android.os.Handler;
import android.os.HandlerThread;

/** AudioTrack playback: streaming (buffer, threshold, notifications, speed, pause), static loops, shapers, offload. */
final class TrackChecks {
  private TrackChecks() {}
  private static short[] tone(int frames, int rate) {
    short[] s = new short[frames];
    for (int i = 0; i < frames; i++) s[i] = (short) (8000 * Math.sin(2 * Math.PI * 440 * i / rate));
    return s;
  }
  /** frames played per second while the track's queue is kept full */
  private static double rate(AudioTrack t, short[] chunk) {
    for (int i = 0; i < 3; i++) t.write(chunk, 0, chunk.length);
    long t0 = System.nanoTime();
    int p0 = t.getPlaybackHeadPosition();
    for (int i = 0; i < 4; i++) t.write(chunk, 0, chunk.length);
    long t1 = System.nanoTime();
    int p1 = t.getPlaybackHeadPosition();
    return (p1 - p0) / ((t1 - t0) / 1e9);
  }
  static void run(final MainActivity a) {
    HandlerThread ht = new HandlerThread("track-events");
    ht.start();
    final Handler events = new Handler(ht.getLooper());
    new Thread(() -> {
      StringBuilder log = new StringBuilder();
      try {
        final int rate = 22050;
        AudioTrack t = new AudioTrack.Builder()
            .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build())
            .setAudioFormat(new AudioFormat.Builder().setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
            .setBufferSizeInBytes(2205 * 2).setTransferMode(AudioTrack.MODE_STREAM).build();
        int cap = t.getBufferCapacityInFrames();
        log.append("state:").append(t.getState()).append(" cap:").append(cap == 2205).append(" thresh:").append(t.getStartThresholdInFrames() == cap);
        short[] tone = tone(rate, rate);
        // not playing: only what fits is taken
        int first = t.write(tone, 0, tone.length);
        log.append(" short:").append(first == cap);
        final int[] marks = new int[2];
        t.setPlaybackPositionUpdateListener(new AudioTrack.OnPlaybackPositionUpdateListener() {
          @Override public void onMarkerReached(AudioTrack track) { marks[0]++; }
          @Override public void onPeriodicNotification(AudioTrack track) { marks[1]++; }
        }, events);
        t.setNotificationMarkerPosition(4410);
        t.setPositionNotificationPeriod(2205);
        t.play();
        short[] chunk = new short[1102];
        System.arraycopy(tone, 0, chunk, 0, chunk.length);
        double normal = rate(t, chunk);
        log.append(" rate:").append(Math.abs(normal / rate - 1) < 0.25);
        AudioTimestamp ts = new AudioTimestamp();
        log.append(" ts:").append(t.getTimestamp(ts) && ts.framePosition > 0);
        t.setPlaybackParams(new PlaybackParams().setSpeed(2f));
        double fast = rate(t, chunk);
        log.append(" speed:").append(Math.abs(fast / normal - 2) < 0.4).append(" params:").append(t.getPlaybackParams().getSpeed() == 2f);
        t.setPlaybackParams(new PlaybackParams().setSpeed(1f));
        try { t.setPlaybackParams(new PlaybackParams().setPitch(10f)); log.append(" pitch:accepted"); } catch (IllegalArgumentException e) { log.append(" pitch:rejected"); }
        Thread.sleep(150);
        log.append(" marker:").append(marks[0] == 1).append(" periodic:").append(marks[1] >= 3);
        t.pause();
        int p = t.getPlaybackHeadPosition();
        Thread.sleep(120);
        log.append(" paused:").append(t.getPlaybackHeadPosition() == p && t.getPlayState() == AudioTrack.PLAYSTATE_PAUSED);
        t.play();
        Thread.sleep(300);   // the queue runs dry
        t.write(chunk, 0, chunk.length);
        log.append(" underrun:").append(t.getUnderrunCount() >= 1);
        // a volume shaper ramps the track up while it plays
        VolumeShaper vs = t.createVolumeShaper(new VolumeShaper.Configuration.Builder(VolumeShaper.Configuration.LINEAR_RAMP).setDuration(200).build());
        vs.apply(VolumeShaper.Operation.PLAY);
        float v0 = vs.getVolume();
        for (int i = 0; i < 8; i++) t.write(chunk, 0, chunk.length);
        float v1 = vs.getVolume();
        log.append(" shaper:").append(v0 < 0.3f && v1 > 0.99f);
        vs.close();
        t.stop();
        log.append(" stopped:").append(t.getPlaybackHeadPosition() == 0);
        android.os.PersistableBundle m = t.getMetrics();
        log.append(" metrics:").append(m.getString(AudioTrack.MetricsConstants.USAGE));
        t.release();

        // static: a 100 ms buffer looped twice plays three times through
        AudioTrack s = new AudioTrack(android.media.AudioManager.STREAM_MUSIC, rate, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT, 2205 * 4, AudioTrack.MODE_STATIC);
        log.append(" static:").append(s.getState());
        short[] st = new short[2205 * 2];
        System.arraycopy(tone(2205, rate), 0, st, 0, 2205);
        s.write(st, 0, st.length);
        log.append(">").append(s.getState());
        log.append(" loop:").append(s.setLoopPoints(0, 2205, 2));
        log.append(" dual:").append(s.setDualMonoMode(AudioTrack.DUAL_MONO_MODE_LL));
        s.play();
        log.append(" head:").append(s.setPlaybackHeadPosition(0));
        Thread.sleep(500);
        log.append(" played:").append(s.getPlaybackHeadPosition());
        s.stop();
        s.play();
        Thread.sleep(250);
        log.append(" again:").append(s.getPlaybackHeadPosition());
        s.release();

        // no offload or direct output
        AudioFormat mp3 = new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_MP3).setSampleRate(44100).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build();
        try {
          new AudioTrack.Builder().setAudioFormat(mp3).setOffloadedPlayback(true).build();
          log.append(" offload:built");
        } catch (UnsupportedOperationException e) {
          log.append(" offload:refused");
        }
        final String l = log.toString();
        boolean ok = l.equals("state:1 cap:true thresh:true short:true rate:true ts:true speed:true params:true pitch:rejected"
            + " marker:true periodic:true paused:true underrun:true shaper:true stopped:true metrics:AUDIO_USAGE_GAME"
            + " static:2>1 loop:0 dual:true head:-3 played:6615 again:2205 offload:refused");
        a.runOnUiThread(() -> a.check("AudioTrack streaming, static loops, speed, notifications and shapers", ok, l));
      } catch (Throwable e) {
        final String l = log + " " + e;
        a.runOnUiThread(() -> a.check("AudioTrack", false, l));
        android.util.Log.e("JNITEST", "track", e);
      } finally {
        ht.quitSafely();
      }
    }).start();
  }
}
