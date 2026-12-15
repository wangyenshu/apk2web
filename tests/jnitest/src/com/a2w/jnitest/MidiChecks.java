package com.a2w.jnitest;

import android.content.Context;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.media.midi.MidiDevice;
import android.media.midi.MidiDeviceInfo;
import android.media.midi.MidiDeviceStatus;
import android.media.midi.MidiInputPort;
import android.media.midi.MidiManager;
import android.media.midi.MidiOutputPort;
import android.media.midi.MidiReceiver;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Parcel;
import android.util.Log;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/** MidiManager with the app's virtual devices: discovery, opening, ports, connections, status and closing. */
final class MidiChecks {
  static final String TITLE = "MidiManager: virtual device services, UMP devices, ports, connections, device status";

  static void step(String s) { Log.i("JNITEST", "midi: " + s); }

  static void run(MainActivity t) { new Thread(() -> checks(t)).start(); }

  static MidiDevice open(MidiManager mm, MidiDeviceInfo info, Handler h) throws InterruptedException {
    CountDownLatch done = new CountDownLatch(1);
    MidiDevice[] out = new MidiDevice[1];
    mm.openDevice(info, d -> { out[0] = d; done.countDown(); }, h);
    done.await(10, TimeUnit.SECONDS);
    return out[0];
  }
  /** a receiver queueing what arrives, as strings of bytes */
  static final class Collect extends MidiReceiver {
    final LinkedBlockingQueue<String> got = new LinkedBlockingQueue<>();
    @Override public void onSend(byte[] msg, int offset, int count, long timestamp) {
      StringBuilder b = new StringBuilder();
      for (int i = 0; i < count; i++) b.append(i == 0 ? "" : " ").append(msg[offset + i] & 0xff);
      got.add(b.toString());
    }
    String next() throws InterruptedException { return got.poll(5, TimeUnit.SECONDS); }
  }

  static void checks(MainActivity t) {
    StringBuilder b = new StringBuilder();
    try {
      HandlerThread ht = new HandlerThread("midi-callbacks");
      ht.start();
      Handler h = new Handler(ht.getLooper());
      MidiManager mm = (MidiManager) t.getSystemService(Context.MIDI_SERVICE);
      boolean feature = t.getPackageManager().hasSystemFeature(PackageManager.FEATURE_MIDI);

      step("discovery");
      MidiDeviceInfo echo = null;
      for (MidiDeviceInfo i : mm.getDevices()) if ("Echo".equals(i.getProperties().getString(MidiDeviceInfo.PROPERTY_PRODUCT))) echo = i;
      MidiDeviceInfo ump = null;
      Set<MidiDeviceInfo> umps = mm.getDevicesForTransport(MidiManager.TRANSPORT_UNIVERSAL_MIDI_PACKETS);
      for (MidiDeviceInfo i : umps) if ("UMP Loop".equals(i.getProperties().getString(MidiDeviceInfo.PROPERTY_PRODUCT))) ump = i;
      ServiceInfo si = echo == null ? null : echo.getProperties().getParcelable("service_info", ServiceInfo.class);
      boolean found = feature && echo != null && ump != null
          && echo.getType() == MidiDeviceInfo.TYPE_VIRTUAL && echo.getInputPortCount() == 1 && echo.getOutputPortCount() == 1
          && "notes in".equals(echo.getPorts()[0].getName()) && echo.getPorts()[0].getType() == MidiDeviceInfo.PortInfo.TYPE_INPUT
          && "notes out".equals(echo.getPorts()[1].getName()) && "a2w".equals(echo.getProperties().getString("manufacturer"))
          && "test".equals(echo.getProperties().getString("tags"))
          && echo.getDefaultProtocol() == MidiDeviceInfo.PROTOCOL_UNKNOWN
          && ump.getDefaultProtocol() == MidiDeviceInfo.PROTOCOL_UMP_MIDI_2_0 && ump.getInputPortCount() == 1
          && ump.getOutputPortCount() == 1 && !umps.contains(echo)
          && si != null && TestMidiService.class.getName().equals(si.name);
      b.append(found ? " found" : " found?" + feature + "|" + echo + "|" + ump);
      if (echo == null || ump == null) { t.check(TITLE, false, b.toString()); return; }

      // device callbacks: status changes as ports open and close
      List<MidiDeviceStatus> statuses = new ArrayList<>();
      MidiManager.DeviceCallback cb = new MidiManager.DeviceCallback() {
        @Override public void onDeviceStatusChanged(MidiDeviceStatus status) { synchronized (statuses) { statuses.add(status); } }
      };
      mm.registerDeviceCallback(cb, h);

      step("open");
      MidiDevice dev = open(mm, echo, h);
      boolean opened = dev != null && dev.getInfo().equals(echo) && TestMidiService.instance != null
          && TestMidiService.instance.getDeviceInfo().equals(echo);
      b.append(opened ? " opened" : " opened?" + dev);
      if (dev == null) { t.check(TITLE, false, b.toString()); return; }

      step("ports");
      MidiInputPort in = dev.openInputPort(0);
      MidiInputPort again = dev.openInputPort(0);
      MidiOutputPort out = dev.openOutputPort(0);
      Collect c = new Collect();
      out.connect(c);
      in.send(new byte[] {(byte) 0x90, 60, 100}, 0, 3);
      String first = c.next();
      in.send(new byte[] {(byte) 0xB0, 7, 99}, 0, 3, System.nanoTime());
      String second = c.next();
      in.flush();
      boolean ports = in != null && again == null && out != null && "144 72 100".equals(first) && "176 7 99".equals(second)
          && in.getMaxMessageSize() == 1015 && in.getPortNumber() == 0 && dev.openInputPort(1) == null;
      b.append(ports ? " ports" : " ports?" + first + "|" + second + "|" + again);

      step("status");
      Thread.sleep(300);
      MidiDeviceStatus st = TestMidiService.lastStatus;
      boolean seen;
      synchronized (statuses) {
        seen = false;
        for (MidiDeviceStatus s : statuses) if (s.getDeviceInfo().equals(echo) && s.isInputPortOpen(0) && s.getOutputPortOpenCount(0) == 1) seen = true;
      }
      boolean status = st != null && st.isInputPortOpen(0) && st.getOutputPortOpenCount(0) == 1 && seen && TestMidiService.flushes == 1;
      b.append(status ? " status" : " status?" + st + "|" + seen + "|" + TestMidiService.flushes);

      step("connect");
      // the echo device's output into the UMP device's input: what is sent to the echo comes back from the UMP device
      MidiDevice loop = open(mm, ump, h);
      MidiInputPort loopIn = loop.openInputPort(0);
      MidiOutputPort loopOut = loop.openOutputPort(0);
      boolean pairBusy = loop.openOutputPort(0) == null;
      Collect lc = new Collect();
      loopOut.connect(lc);
      MidiDevice.MidiConnection conn = dev.connectPorts(loopIn, 0);
      in.send(new byte[] {(byte) 0x80, 64, 0}, 0, 3);
      String looped = lc.next(), echoed = c.next();
      conn.close();
      boolean connect = conn != null && pairBusy && "128 76 0".equals(looped) && "128 76 0".equals(echoed);
      b.append(connect ? " connect" : " connect?" + looped + "|" + echoed + "|" + pairBusy);

      step("close");
      out.disconnect(c);
      in.close();
      boolean closedSend = false;
      try { in.send(new byte[] {1}, 0, 1); } catch (IOException e) { closedSend = true; }
      out.close();
      Thread.sleep(300);
      MidiDeviceStatus after = TestMidiService.lastStatus;
      dev.close();
      loopOut.close();
      loop.close();
      Thread.sleep(500);
      boolean closed = closedSend && after != null && !after.isInputPortOpen(0) && after.getOutputPortOpenCount(0) == 0
          && TestMidiService.closes == 1 && dev.openInputPort(0) == null;
      b.append(closed ? " closed" : " closed?" + closedSend + "|" + after + "|" + TestMidiService.closes);
      mm.unregisterDeviceCallback(cb);

      step("parcel");
      Parcel p = Parcel.obtain();
      echo.writeToParcel(p, 0);
      p.setDataPosition(0);
      MidiDeviceInfo back = MidiDeviceInfo.CREATOR.createFromParcel(p);
      p.recycle();
      Parcel q = Parcel.obtain();
      after.writeToParcel(q, 0);
      q.setDataPosition(0);
      MidiDeviceStatus sback = MidiDeviceStatus.CREATOR.createFromParcel(q);
      q.recycle();
      CountDownLatch bt = new CountDownLatch(1);
      MidiDevice[] btDev = {dev};
      mm.openBluetoothDevice(null, d -> { btDev[0] = d; bt.countDown(); }, h);
      bt.await(5, TimeUnit.SECONDS);
      boolean parcel = back.equals(echo) && back.getInputPortCount() == 1 && "Echo".equals(back.getProperties().getString("product"))
          && sback.getDeviceInfo().equals(echo) && !sback.isInputPortOpen(0) && btDev[0] == null;
      b.append(parcel ? " parcel" : " parcel?" + back);
      ht.quitSafely();
      t.check(TITLE, found && opened && ports && status && connect && closed && parcel, b.toString());
    } catch (Throwable e) {
      Log.e("JNITEST", "midi", e);
      t.check(TITLE, false, b + " " + e);
    }
  }
}
