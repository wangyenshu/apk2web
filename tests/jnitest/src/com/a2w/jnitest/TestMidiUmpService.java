package com.a2w.jnitest;

import android.media.midi.MidiReceiver;
import android.media.midi.MidiUmpDeviceService;
import java.io.IOException;
import java.util.Collections;
import java.util.List;

/** a virtual UMP device whose port pair loops back what it receives */
public class TestMidiUmpService extends MidiUmpDeviceService {
  @Override public List<MidiReceiver> onGetInputPortReceivers() {
    return Collections.singletonList(new MidiReceiver() {
      @Override public void onSend(byte[] msg, int offset, int count, long timestamp) throws IOException {
        getOutputPortReceivers().get(0).send(msg, offset, count, timestamp);
      }
    });
  }
}
