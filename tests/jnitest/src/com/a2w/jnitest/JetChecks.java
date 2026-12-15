package com.a2w.jnitest;

import android.media.JetPlayer;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.util.Log;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;

/** JetPlayer with a JET file made here: segments queued and played, the app's events, status updates, the queue's rules. */
final class JetChecks {
  static final String TITLE = "JetPlayer: a JET file's segments, events, user ids, queue and pause updates";

  static void run(MainActivity t) { new Thread(() -> checks(t)).start(); }

  static void le32(ByteArrayOutputStream o, int v) { o.write(v); o.write(v >> 8); o.write(v >> 16); o.write(v >> 24); }
  static void tag(ByteArrayOutputStream o, String s) { for (int i = 0; i < 4; i++) o.write(s.charAt(i)); }

  /** a JET file of one SMF segment: an app event (CC 80 = 5) and a half-second note */
  static byte[] jetFile() {
    int[] track = {
        0x00, 0xFF, 0x51, 0x03, 0x07, 0xA1, 0x20,   // tempo 120 bpm
        0x00, 0xB0, 0x50, 0x05,                     // controller 80 (an app event), value 5
        0x00, 0x90, 0x3C, 0x64,                     // C4 on
        0x60, 0x80, 0x3C, 0x40,                     // off after a quarter (0.5 s)
        0x00, 0xFF, 0x2F, 0x00};
    ByteArrayOutputStream smf = new ByteArrayOutputStream();
    tag(smf, "MThd");
    for (int b : new int[] {0, 0, 0, 6, 0, 0, 0, 1, 0, 0x60}) smf.write(b);
    tag(smf, "MTrk");
    for (int b : new int[] {0, 0, 0, track.length}) smf.write(b);
    for (int b : track) smf.write(b);
    byte[] s = smf.toByteArray();
    ByteArrayOutputStream body = new ByteArrayOutputStream();
    tag(body, "JINF");
    le32(body, 24);
    tag(body, "SMF#"); le32(body, 1);
    tag(body, "DLS#"); le32(body, 0);
    tag(body, "JVER"); le32(body, 0x01000000);
    tag(body, "JSMF");
    le32(body, s.length);
    body.write(s, 0, s.length);
    ByteArrayOutputStream jet = new ByteArrayOutputStream();
    tag(jet, "JET ");
    le32(jet, 8 + body.size());
    byte[] bb = body.toByteArray();
    jet.write(bb, 0, bb.length);
    return jet.toByteArray();
  }

  static void checks(MainActivity t) {
    StringBuilder b = new StringBuilder();
    final StringBuffer log = new StringBuffer();
    HandlerThread ht = new HandlerThread("jet-events");
    ht.start();
    JetPlayer jp = null;
    try {
      File f = new File(t.getCacheDir(), "test.jet");
      try (FileOutputStream out = new FileOutputStream(f)) { out.write(jetFile()); }
      jp = JetPlayer.getJetPlayer();
      boolean clone = false;
      try { jp.clone(); } catch (CloneNotSupportedException e) { clone = true; }
      boolean basics = JetPlayer.getMaxTracks() == 32 && JetPlayer.getJetPlayer() == jp && clone
          && !jp.queueJetSegment(0, -1, 0, 0, 0, (byte) 1)   // (no file yet)
          && !jp.loadJetFile(new File(t.getCacheDir(), "nonexistent.jet").getPath());
      b.append(basics ? " basics" : " basics?");
      jp.setEventListener(new JetPlayer.OnJetEventListener() {
        @Override public void onJetEvent(JetPlayer player, short segment, byte track, byte channel, byte controller, byte value) {
          log.append("event:").append(segment).append('/').append(track).append('/').append(channel).append('/').append(controller).append('/').append(value).append(' ');
        }
        @Override public void onJetUserIdUpdate(JetPlayer player, int userId, int repeatCount) { log.append("user:").append(userId).append('/').append(repeatCount).append(' '); }
        @Override public void onJetNumQueuedSegmentUpdate(JetPlayer player, int nbSegments) { log.append("queued:").append(nbSegments).append(' '); }
        @Override public void onJetPauseUpdate(JetPlayer player, int paused) { log.append("paused:").append(paused).append(' '); }
      }, new Handler(ht.getLooper()));
      boolean loaded = jp.loadJetFile(f.getPath());
      boolean badSeg = !jp.queueJetSegment(3, -1, 0, 0, 0, (byte) 1) && !jp.queueJetSegment(0, 0, 0, 0, 0, (byte) 1);   // (no such segment, library)
      boolean queued = jp.queueJetSegment(0, -1, 0, 0, 0, (byte) 7);
      boolean muteArray = !jp.queueJetSegmentMuteArray(0, -1, 0, 0, new boolean[3], (byte) 8) && !jp.setMuteArray(new boolean[5], false);
      boolean played = jp.play();
      long end = SystemClock.uptimeMillis() + 5000;
      while (SystemClock.uptimeMillis() < end && log.indexOf("paused:1") < 0) SystemClock.sleep(50);
      String events = log.toString().trim();
      boolean playing = loaded && badSeg && queued && muteArray && played && events.contains("event:7/0/1/80/5")
          && events.contains("user:7/0") && events.contains("queued:1") && events.contains("paused:0")
          && events.indexOf("queued:0") > events.indexOf("queued:1") && events.indexOf("paused:1") > events.indexOf("paused:0");
      b.append(playing ? " playing" : " playing?" + loaded + badSeg + queued + muteArray + played + "|" + events);
      // the queue holds three segments; clips are 0 to 63
      boolean q1 = jp.queueJetSegment(0, -1, 1, 0, 0, (byte) 1), q2 = jp.queueJetSegment(0, -1, 0, 0, 0, (byte) 2),
          q3 = jp.queueJetSegment(0, -1, 0, 0, 0, (byte) 3), q4 = jp.queueJetSegment(0, -1, 0, 0, 0, (byte) 4);
      boolean rules = q1 && q2 && q3 && !q4 && jp.triggerClip(5) && !jp.triggerClip(64) && !jp.setMuteFlag(32, true, false)
          && jp.setMuteFlag(1, true, true) && jp.clearQueue() && jp.queueJetSegment(0, -1, 0, 0, 0, (byte) 9) && jp.closeJetFile()
          && !jp.pause();
      b.append(rules ? " rules" : " rules?" + q1 + q2 + q3 + q4);
      t.check(TITLE, basics && playing && rules, b.toString());
    } catch (Throwable e) {
      Log.e("JNITEST", "jet", e);
      t.check(TITLE, false, b + " " + e);
    } finally {
      if (jp != null) jp.release();
      ht.quitSafely();
    }
  }
}
