package a2w;

import android.content.Context;
import android.media.midi.MidiDeviceInfo;
import android.media.midi.MidiDeviceServer;
import android.media.midi.MidiManager;
import android.media.midi.MidiReceiver;
import android.os.Bundle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;
import org.teavm.jso.typedarrays.Int8Array;

/**
 * The page's Web MIDI ports as MIDI devices (USB devices, as a computer's MIDI interfaces would be on a phone): the
 * ports are grouped into a device by their manufacturer and name, a Web MIDI output being the device's input port
 * (what the app sends to) and a Web MIDI input its output port. Ports that appear or go away add and remove
 * devices. Web MIDI asks for the page's permission the first time the app looks for MIDI devices.
 */
final class WebMidi {
  private static boolean sStarted;
  private static final Map<String, Group> sGroups = new HashMap<>();

  private static final class Group {
    String key, name, manufacturer, version;
    final List<String> outs = new ArrayList<>(), ins = new ArrayList<>(), outNames = new ArrayList<>(), inNames = new ArrayList<>();
    MidiDeviceServer server;
    MidiReceiver[] dispatchers;
  }

  @JSFunctor interface Ports extends JSObject { void call(String json); }
  @JSFunctor interface Message extends JSObject { void call(String port, Int8Array data, double timeMs); }

  static synchronized void start() {
    if (sStarted) return;
    sStarted = true;
    if (!available()) return;
    open(json -> MidiService.main().post(() -> ports(json)),
        (port, data, timeMs) -> received(port, data, timeMs));
  }

  /** the ports now: the devices of new groups are registered, those of vanished groups closed */
  private static void ports(String json) {
    try {
      JSONArray arr = new JSONArray(json);
      Map<String, Group> now = new HashMap<>();
      for (int i = 0; i < arr.length(); i++) {
        JSONObject p = arr.getJSONObject(i);
        if (!"connected".equals(p.optString("state", "connected"))) continue;
        String key = p.optString("manufacturer") + "\n" + p.optString("name");
        Group g = now.get(key);
        if (g == null) {
          g = new Group();
          g.key = key;
          g.name = p.optString("name");
          g.manufacturer = p.optString("manufacturer");
          g.version = p.optString("version");
          now.put(key, g);
        }
        if ("output".equals(p.optString("type"))) { g.outs.add(p.getString("id")); g.outNames.add(p.optString("name")); }
        else { g.ins.add(p.getString("id")); g.inNames.add(p.optString("name")); }
      }
      synchronized (WebMidi.class) {
        for (Map.Entry<String, Group> e : new ArrayList<>(sGroups.entrySet())) {
          Group old = e.getValue(), cur = now.get(e.getKey());
          if (cur == null || !cur.outs.equals(old.outs) || !cur.ins.equals(old.ins)) {
            sGroups.remove(e.getKey());
            try { old.server.close(); } catch (java.io.IOException x) { }
          }
        }
        for (Group g : now.values()) {
          if (sGroups.containsKey(g.key)) continue;
          register(g);
          sGroups.put(g.key, g);
        }
      }
    } catch (org.json.JSONException e) {
      android.util.Log.w("WebMidi", "ports: " + e);
    }
  }

  private static void register(Group g) {
    MidiReceiver[] inputs = new MidiReceiver[g.outs.size()];
    for (int i = 0; i < inputs.length; i++) {
      String id = g.outs.get(i);
      inputs[i] = new MidiReceiver() {
        @Override public void onSend(byte[] msg, int offset, int count, long timestamp) {
          byte[] b = java.util.Arrays.copyOfRange(msg, offset, offset + count);
          long delay = timestamp - System.nanoTime();   // AOSP's timestamps are System.nanoTime(); 0 or past is now
          sendTo(id, Int8Array.copyFromJavaArray(b), delay > 0 ? now() + delay / 1e6 : 0);
        }
      };
    }
    Bundle props = new Bundle();
    props.putString(MidiDeviceInfo.PROPERTY_NAME, g.name);
    props.putString(MidiDeviceInfo.PROPERTY_PRODUCT, g.name);
    props.putString(MidiDeviceInfo.PROPERTY_MANUFACTURER, g.manufacturer);
    if (!g.version.isEmpty()) props.putString(MidiDeviceInfo.PROPERTY_VERSION, g.version);
    MidiManager mm = (MidiManager) android.app.ActivityThread.currentApplication().getSystemService(Context.MIDI_SERVICE);
    g.server = mm.createDeviceServer(inputs, g.ins.size(), g.outNames.toArray(new String[0]), g.inNames.toArray(new String[0]),
        props, MidiDeviceInfo.TYPE_USB, MidiDeviceInfo.PROTOCOL_UNKNOWN, null);
    g.dispatchers = g.server.getOutputPortReceivers();
  }

  /** a Web MIDI input's message, to the output port's clients (its timestamp in System.nanoTime's time base) */
  private static void received(String port, Int8Array data, double timeMs) {
    MidiReceiver r = null;
    synchronized (WebMidi.class) {
      for (Group g : sGroups.values()) {
        int i = g.ins.indexOf(port);
        if (i >= 0 && g.dispatchers != null) { r = g.dispatchers[i]; break; }
      }
    }
    if (r == null) return;
    byte[] b = new byte[data.getLength()];
    for (int i = 0; i < b.length; i++) b[i] = data.get(i);
    long ts = System.nanoTime() + (long) ((timeMs - now()) * 1e6);
    try { r.send(b, 0, b.length, ts); } catch (java.io.IOException e) { }
  }

  @JSBody(script = "return !!(globalThis.HW && HW.midiOpen && globalThis.navigator && navigator.requestMIDIAccess);")
  private static native boolean available();
  @JSBody(params = {"ports", "message"}, script = "HW.midiOpen(ports, message);")
  private static native void open(Ports ports, Message message);
  @JSBody(script = "return performance.now();")
  private static native double now();
  @JSBody(params = {"port", "data", "timeMs"}, script = "HW.midiSend(port, data, timeMs);")
  private static native void sendTo(String port, Int8Array data, double timeMs);
}
