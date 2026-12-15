package com.a2w.jnitest;

import android.media.midi.MidiDeviceService;
import android.media.midi.MidiDeviceStatus;
import android.media.midi.MidiReceiver;
import java.io.IOException;

/** a virtual MIDI device: notes sent to its input come out of its output an octave up */
public class TestMidiService extends MidiDeviceService {
  static volatile MidiDeviceStatus lastStatus;
  static volatile int flushes, closes, creates;
  static volatile TestMidiService instance;

  @Override public void onCreate() {
    super.onCreate();
    creates++;
    instance = this;
  }
  @Override public MidiReceiver[] onGetInputPortReceivers() {
    return new MidiReceiver[] {new MidiReceiver() {
      @Override public void onSend(byte[] msg, int offset, int count, long timestamp) throws IOException {
        byte[] out = java.util.Arrays.copyOfRange(msg, offset, offset + count);
        if (count >= 3 && (out[0] & 0xE0) == 0x80) out[1] += 12;   // note on/off: an octave up
        getOutputPortReceivers()[0].send(out, 0, out.length, timestamp);
      }
      @Override public void onFlush() { flushes++; }
    }};
  }
  @Override public void onDeviceStatusChanged(MidiDeviceStatus status) { lastStatus = status; }
  @Override public void onClose() { closes++; }
}
