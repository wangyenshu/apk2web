package a2w;

import android.app.ActivityThread;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.content.res.XmlResourceParser;
import android.media.midi.MidiDeviceInfo;
import android.media.midi.MidiDeviceService;
import android.media.midi.MidiDeviceStatus;
import android.media.midi.MidiUmpDeviceService;
import android.os.Binder;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import org.xmlpull.v1.XmlPullParser;

/**
 * The runtime's MIDI service (AOSP's MidiService, for the one app): its devices are the app's virtual devices (the
 * MidiDeviceService and MidiUmpDeviceService components its manifest describes, bound while a client has them open)
 * and the page's Web MIDI ports (one device per port name, see {@link WebMidi}). It keeps each device's status for
 * the device callbacks, as the platform's service does. Clients and servers share the process, so what AOSP passes
 * through binder calls is called directly.
 */
public final class MidiService {
  private static final String TAG = "MidiService";
  private static MidiService sInstance;

  public static synchronized MidiService get() {
    if (sInstance == null) sInstance = new MidiService();
    return sInstance;
  }

  /** a device client's listener: AOSP's IMidiDeviceListener */
  public interface Listener {
    void onDeviceAdded(MidiDeviceInfo device);
    void onDeviceRemoved(MidiDeviceInfo device);
    void onDeviceStatusChanged(MidiDeviceStatus status);
  }
  /** an openDevice request's answer: the server's binder (null when the device could not be opened) and its token */
  public interface OpenCallback {
    void onDeviceOpened(IBinder server, IBinder deviceToken);
  }

  private final class Device {
    MidiDeviceInfo info;
    final ServiceInfo service;
    IBinder server;
    MidiDeviceStatus status;
    final List<Connection> connections = new ArrayList<>();
    ServiceConnection serviceConnection;
    Device(ServiceInfo service) { this.service = service; }
    boolean ump() { return info.getDefaultProtocol() != MidiDeviceInfo.PROTOCOL_UNKNOWN; }

    void setServer(IBinder s) {
      List<Connection> notify;
      IBinder old = null;
      synchronized (MidiService.this) {
        if (s != null) {
          if (server != null) return;
          server = s;
        } else if (server != null) {
          old = server;
          server = null;
          status = null;
        }
        notify = new ArrayList<>(connections);
      }
      if (old != null) closeDevice(old);
      for (Connection c : notify) c.notifyClient(s);
    }
    void addConnection(Connection c) {
      IBinder s;
      synchronized (MidiService.this) {
        connections.add(c);
        s = server;
      }
      if (s != null) { c.notifyClient(s); return; }
      if (service == null) { c.notifyClient(null); return; }
      if (serviceConnection != null) return;   // binding: notified when connected
      Context ctx = ActivityThread.currentApplication();
      serviceConnection = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder binder) { setServer(binder); }
        @Override public void onServiceDisconnected(ComponentName name) {
          setServer(null);
          serviceConnection = null;
        }
      };
      Intent intent = new Intent(ump() ? MidiUmpDeviceService.SERVICE_INTERFACE : MidiDeviceService.SERVICE_INTERFACE)
          .setComponent(new ComponentName(service.packageName, service.name));
      boolean bound = false;
      try { bound = ctx != null && ctx.bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE); }
      catch (RuntimeException e) { Log.e(TAG, "Unable to bind service: " + intent, e); }
      if (!bound) {
        Log.e(TAG, "Unable to bind service: " + intent);
        serviceConnection = null;
        setServer(null);
        c.notifyClient(null);
      }
    }
    void removeConnection(Connection c) {
      boolean last;
      synchronized (MidiService.this) {
        connections.remove(c);
        last = connections.isEmpty() && serviceConnection != null;
      }
      if (last) {
        ServiceConnection sc = serviceConnection;
        serviceConnection = null;
        try { ActivityThread.currentApplication().unbindService(sc); } catch (RuntimeException e) { }
        setServer(null);
      }
    }
  }

  private final class Connection {
    final Device device;
    final OpenCallback callback;
    final IBinder token = new Binder();
    final IBinder client;
    boolean notified;
    Connection(Device device, IBinder client, OpenCallback callback) {
      this.device = device;
      this.client = client;
      this.callback = callback;
    }
    void notifyClient(IBinder server) {
      if (notified) return;
      notified = true;
      callback.onDeviceOpened(server, server == null ? null : token);
      if (server == null) device.removeConnection(this);
    }
  }

  private final List<Device> mDevices = new ArrayList<>();
  private final HashMap<IBinder, Connection> mConnections = new HashMap<>();
  private final List<Listener> mListeners = new ArrayList<>();
  private int mNextDeviceId = 1;
  private boolean mScanned;

  private MidiService() { }

  /** the app's device services, read once (the platform reads them when the package is installed) */
  private void scan() {
    synchronized (this) {
      if (mScanned) return;
      mScanned = true;
    }
    Context ctx = ActivityThread.currentApplication();
    if (ctx == null) return;
    PackageManager pm = ctx.getPackageManager();
    for (ResolveInfo ri : pm.queryIntentServices(new Intent(MidiDeviceService.SERVICE_INTERFACE), PackageManager.GET_META_DATA)) {
      if (ri.serviceInfo != null) addServiceDevices(pm, ri.serviceInfo, false);
    }
    for (ResolveInfo ri : pm.queryIntentServices(new Intent(MidiUmpDeviceService.SERVICE_INTERFACE), PackageManager.GET_META_DATA)) {
      if (ri.serviceInfo != null) addServiceDevices(pm, ri.serviceInfo, true);
    }
    WebMidi.start();
  }

  /** a &lt;devices&gt; description: legacy services list input and output ports, UMP services port pairs */
  private void addServiceDevices(PackageManager pm, ServiceInfo si, boolean ump) {
    if (!android.Manifest.permission.BIND_MIDI_DEVICE_SERVICE.equals(si.permission)) return;
    XmlResourceParser parser = null;
    try {
      if (ump) {
        PackageManager.Property p = pm.getProperty(MidiUmpDeviceService.SERVICE_INTERFACE, new ComponentName(si.packageName, si.name));
        if (p.getResourceId() == 0) return;
        parser = pm.getResourcesForApplication(si.packageName).getXml(p.getResourceId());
      } else {
        parser = si.loadXmlMetaData(pm, MidiDeviceService.SERVICE_INTERFACE);
      }
      if (parser == null) {
        Log.w(TAG, "loading xml metadata failed");
        return;
      }
      Bundle properties = null;
      boolean isPrivate = false;
      ArrayList<String> inputs = new ArrayList<>(), outputs = new ArrayList<>();
      while (true) {
        int event = parser.next();
        if (event == XmlPullParser.END_DOCUMENT) break;
        if (event == XmlPullParser.START_TAG) {
          String tag = parser.getName();
          if ("device".equals(tag)) {
            if (properties != null) continue;
            properties = new Bundle();
            properties.putParcelable(MidiDeviceInfo.PROPERTY_SERVICE_INFO, si);
            isPrivate = false;
            for (int i = 0; i < parser.getAttributeCount(); i++) {
              String name = parser.getAttributeName(i), value = parser.getAttributeValue(i);
              if ("private".equals(name)) isPrivate = "true".equals(value);
              else properties.putString(name, value);
            }
          } else if (properties != null && (ump ? "port".equals(tag) : "input-port".equals(tag) || "output-port".equals(tag))) {
            String portName = null;
            for (int i = 0; i < parser.getAttributeCount(); i++) {
              if ("name".equals(parser.getAttributeName(i))) { portName = parser.getAttributeValue(i); break; }
            }
            if (ump || "input-port".equals(tag)) inputs.add(portName);
            if (ump || "output-port".equals(tag)) outputs.add(portName);
          }
        } else if (event == XmlPullParser.END_TAG && "device".equals(parser.getName()) && properties != null) {
          if (inputs.isEmpty() && outputs.isEmpty()) {
            Log.w(TAG, "<device> with no ports in metadata for " + si.packageName);
          } else {
            Device d = new Device(si);
            synchronized (this) {
              d.info = new MidiDeviceInfo(MidiDeviceInfo.TYPE_VIRTUAL, mNextDeviceId++, inputs.size(), outputs.size(),
                  inputs.toArray(new String[0]), outputs.toArray(new String[0]), properties, isPrivate,
                  ump ? MidiDeviceInfo.PROTOCOL_UMP_MIDI_2_0 : MidiDeviceInfo.PROTOCOL_UNKNOWN);
              mDevices.add(d);
            }
          }
          properties = null;
          inputs.clear();
          outputs.clear();
        }
      }
    } catch (Exception e) {
      Log.w(TAG, "Unable to load component info " + si, e);
    } finally {
      if (parser != null) parser.close();
    }
  }

  public MidiDeviceInfo[] getDevices() { return getDevicesForTransport(android.media.midi.MidiManager.TRANSPORT_MIDI_BYTE_STREAM); }
  public synchronized MidiDeviceInfo[] getDevicesForTransport(int transport) {
    scan();
    ArrayList<MidiDeviceInfo> out = new ArrayList<>();
    for (Device d : mDevices) {
      boolean ump = d.ump();
      if (transport == android.media.midi.MidiManager.TRANSPORT_UNIVERSAL_MIDI_PACKETS ? ump : !ump) out.add(d.info);
    }
    return out.toArray(new MidiDeviceInfo[0]);
  }

  public void registerListener(Listener l) {
    scan();
    synchronized (mListeners) { mListeners.add(l); }
  }
  public void unregisterListener(Listener l) {
    synchronized (mListeners) { mListeners.remove(l); }
  }
  private List<Listener> listeners() {
    synchronized (mListeners) { return new ArrayList<>(mListeners); }
  }

  private Device find(MidiDeviceInfo info) {
    synchronized (this) {
      for (Device d : mDevices) if (d.info.getId() == info.getId()) return d;
    }
    return null;
  }
  private Device findByServer(IBinder server) {
    synchronized (this) {
      for (Device d : mDevices) if (d.server == server) return d;
    }
    return null;
  }

  public void openDevice(IBinder client, MidiDeviceInfo info, OpenCallback callback) {
    scan();
    Device d = find(info);
    if (d == null) throw new IllegalArgumentException("device does not exist: " + info);
    Connection c = new Connection(d, client, callback);
    synchronized (this) { mConnections.put(c.token, c); }
    d.addConnection(c);
  }
  public void closeDevice(IBinder client, IBinder deviceToken) {
    Connection c;
    synchronized (this) { c = mConnections.remove(deviceToken); }
    if (c != null) c.device.removeConnection(c);
  }

  /** the device a MidiDeviceService or MidiUmpDeviceService of the app serves */
  public MidiDeviceInfo getServiceDeviceInfo(String packageName, String className) {
    scan();
    synchronized (this) {
      for (Device d : mDevices) {
        if (d.service != null && d.service.packageName.equals(packageName) && d.service.name.equals(className)) return d.info;
      }
    }
    return null;
  }

  public MidiDeviceStatus getDeviceStatus(MidiDeviceInfo info) {
    Device d = find(info);
    if (d == null) throw new IllegalArgumentException("no such device for " + info);
    synchronized (this) { return d.status != null ? d.status : new MidiDeviceStatus(d.info); }
  }
  public void setDeviceStatus(IBinder server, MidiDeviceStatus status) {
    Device d = findByServer(server);
    if (d == null) return;
    synchronized (this) { d.status = status; }
    for (Listener l : listeners()) l.onDeviceStatusChanged(status);
  }

  /** a device a server of the runtime's own registers (MidiManager.createDeviceServer: the Web MIDI devices) */
  public MidiDeviceInfo registerDeviceServer(IBinder server, String[] inputPortNames, String[] outputPortNames, Bundle properties,
      int type, int defaultProtocol) {
    Device d = new Device(null);
    synchronized (this) {
      d.info = new MidiDeviceInfo(type, mNextDeviceId++, inputPortNames.length, outputPortNames.length, inputPortNames,
          outputPortNames, properties, false, defaultProtocol);
      d.server = server;
      mDevices.add(d);
    }
    for (Listener l : listeners()) l.onDeviceAdded(d.info);
    return d.info;
  }
  /** a registered server closed (or a virtual device's server went away) */
  public void unregisterDeviceServer(IBinder server) {
    Device d = findByServer(server);
    if (d == null || d.service != null) return;
    List<Connection> open;
    synchronized (this) {
      mDevices.remove(d);
      d.server = null;
      open = new ArrayList<>(d.connections);
    }
    for (Listener l : listeners()) l.onDeviceRemoved(d.info);
    for (Connection c : open) synchronized (this) { mConnections.remove(c.token); }
  }

  /** the server object behind a binder (MidiDeviceServer's), told to close: its MidiDeviceService's onClose */
  private static void closeDevice(IBinder server) {
    android.media.midi.MidiManager.closeServer(server);
  }

  static Handler main() { return new Handler(Looper.getMainLooper()); }
}
