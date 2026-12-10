package com.a2w.jnitest;

import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;

/** Recording from the page's microphone (run.mjs --mic gives a fake one): AudioRecord PCM, MediaRecorder to a file. */
final class RecordChecks {
  private RecordChecks() {}
  static void run(final MainActivity t) {
    new Thread(() -> {
      StringBuilder log = new StringBuilder();
      try {
        int min = AudioRecord.getMinBufferSize(16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        AudioRecord r = new AudioRecord(MediaRecorder.AudioSource.MIC, 16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, min * 2);
        log.append("state:").append(r.getState()).append(' ');
        r.startRecording();
        short[] buf = new short[24000];
        int got = r.read(buf, 0, buf.length);
        int peak = 0;
        for (int i = 0; i < Math.max(0, got); i++) peak = Math.max(peak, Math.abs(buf[i]));
        android.media.AudioTimestamp ts = new android.media.AudioTimestamp();
        int tsr = r.getTimestamp(ts, android.media.AudioTimestamp.TIMEBASE_MONOTONIC);
        log.append("read:").append(got).append(" peak:").append(peak > 100).append(" ts:").append(tsr == 0 && ts.framePosition >= got).append(' ');
        r.stop();
        log.append("rec:").append(r.getRecordingState()).append(' ');
        r.release();
        java.io.File f = new java.io.File(t.getCacheDir(), "rec.m4a");
        MediaRecorder mr = new MediaRecorder(t);
        mr.setAudioSource(MediaRecorder.AudioSource.MIC);
        mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
        mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
        mr.setOutputFile(f.getPath());
        mr.prepare();
        mr.start();
        int amp = 0;
        for (int i = 0; i < 15; i++) { Thread.sleep(100); amp = Math.max(amp, mr.getMaxAmplitude()); }
        mr.stop();
        mr.release();
        log.append("file:").append(f.length() > 100).append(" amp:").append(amp > 100);
        boolean ok = log.toString().equals("state:1 read:24000 peak:true ts:true rec:1 file:true amp:true");
        final String l = log.toString();
        t.runOnUiThread(() -> t.check("AudioRecord and MediaRecorder from the microphone", ok, l));
      } catch (Throwable e) {
        final String l = log + " " + e;
        t.runOnUiThread(() -> t.check("AudioRecord and MediaRecorder", false, l));
        android.util.Log.e("JNITEST", "record", e);
      }
    }).start();
  }
}
