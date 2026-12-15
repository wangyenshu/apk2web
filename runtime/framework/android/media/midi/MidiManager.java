package android.media.midi;

import android.bluetooth.BluetoothDevice;
import android.os.Binder;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.util.Log;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;

/**
 * android.media.midi.MidiManager (AOSP's, over a2w.MidiService): the app's virtual devices and the page's Web MIDI
 * devices; Bluetooth MIDI devices cannot be opened (the page has no Bluetooth).
 */
public final class MidiManager {
  private static final String TAG = "MidiManager";
  public static final int TRANSPORT_MIDI_BYTE_STREAM = 1;
  public static final int TRANSPORT_UNIVERSAL_MIDI_PACKETS = 2;
  /** @hide */
  public static final String BLUETOOTH_MIDI_SERVICE_INTENT = "android.media.midi.BluetoothMidiService";
  /** @hide */
  public static final String BLUETOOTH_MIDI_SERVICE_PACKAGE = "com.android.bluetoothmidiservice";
  /** @hide */
  public static final String BLUETOOTH_MIDI_SERVICE_CLASS = "com.android.bluetoothmidiservice.BluetoothMidiService";

  private final a2w.MidiService mService = a2w.MidiService.get();
  private final IBinder mToken = new Binder();
  private final ConcurrentHashMap<DeviceCallback, DeviceListener> mDeviceListeners = new ConcurrentHashMap<>();

  private class DeviceListener implements a2w.MidiService.Listener {
    private final DeviceCallback mCallback;
    private final Executor mExecutor;
    private final int mTransport;
    DeviceListener(DeviceCallback callback, Executor executor, int transport) {
      mCallback = callback;
      mExecutor = executor;
      mTransport = transport;
    }
    @Override public void onDeviceAdded(MidiDeviceInfo device) {
      if (shouldInvokeCallback(device)) run(() -> mCallback.onDeviceAdded(device));
    }
    @Override public void onDeviceRemoved(MidiDeviceInfo device) {
      if (shouldInvokeCallback(device)) run(() -> mCallback.onDeviceRemoved(device));
    }
    @Override public void onDeviceStatusChanged(MidiDeviceStatus status) { run(() -> mCallback.onDeviceStatusChanged(status)); }
    private void run(Runnable r) {
      if (mExecutor != null) mExecutor.execute(r);
      else r.run();
    }
    private boolean shouldInvokeCallback(MidiDeviceInfo device) {
      if (mTransport == TRANSPORT_UNIVERSAL_MIDI_PACKETS) return device.getDefaultProtocol() != MidiDeviceInfo.PROTOCOL_UNKNOWN;
      if (mTransport == TRANSPORT_MIDI_BYTE_STREAM) return device.getDefaultProtocol() == MidiDeviceInfo.PROTOCOL_UNKNOWN;
      Log.e(TAG, "Invalid transport type: " + mTransport);
      return false;
    }
  }

  public static class DeviceCallback {
    public DeviceCallback() { }
    public void onDeviceAdded(MidiDeviceInfo device) { }
    public void onDeviceRemoved(MidiDeviceInfo device) { }
    public void onDeviceStatusChanged(MidiDeviceStatus status) { }
  }

  public interface OnDeviceOpenedListener {
    void onDeviceOpened(MidiDevice device);
  }

  /** for the runtime's service objects (not part of the API) */
  public MidiManager(a2w.Hidden hidden) { }

  public void registerDeviceCallback(DeviceCallback callback, Handler handler) {
    Executor executor = handler != null ? handler::post : null;
    DeviceListener l = new DeviceListener(callback, executor, TRANSPORT_MIDI_BYTE_STREAM);
    mService.registerListener(l);
    mDeviceListeners.put(callback, l);
  }
  public void registerDeviceCallback(int transport, Executor executor, DeviceCallback callback) {
    java.util.Objects.requireNonNull(executor);
    DeviceListener l = new DeviceListener(callback, executor, transport);
    mService.registerListener(l);
    mDeviceListeners.put(callback, l);
  }
  public void unregisterDeviceCallback(DeviceCallback callback) {
    DeviceListener l = mDeviceListeners.remove(callback);
    if (l != null) mService.unregisterListener(l);
  }

  @Deprecated
  public MidiDeviceInfo[] getDevices() { return mService.getDevices(); }
  public Set<MidiDeviceInfo> getDevicesForTransport(int transport) {
    MidiDeviceInfo[] devices = mService.getDevicesForTransport(transport);
    return devices == null ? java.util.Collections.emptySet() : new HashSet<>(Arrays.asList(devices));
  }

  private void sendOpenDeviceResponse(MidiDevice device, OnDeviceOpenedListener listener, Handler handler) {
    if (handler != null) handler.post(() -> listener.onDeviceOpened(device));
    else listener.onDeviceOpened(device);
  }

  public void openDevice(MidiDeviceInfo deviceInfo, OnDeviceOpenedListener listener, Handler handler) {
    mService.openDevice(mToken, deviceInfo, (serverBinder, deviceToken) -> {
      IMidiDeviceServer server = IMidiDeviceServer.of(serverBinder);
      MidiDevice device = server != null ? new MidiDevice(deviceInfo, server, mToken, deviceToken) : null;
      sendOpenDeviceResponse(device, listener, handler);
    });
  }

  /** the page has no Bluetooth: the listener is told the device could not be opened */
  public void openBluetoothDevice(BluetoothDevice bluetoothDevice, OnDeviceOpenedListener listener, Handler handler) {
    Log.d(TAG, "openBluetoothDevice() " + bluetoothDevice);
    sendOpenDeviceResponse(null, listener, handler);
  }
  /** @hide */
  public void closeBluetoothDevice(MidiDevice midiDevice) {
    try { midiDevice.close(); } catch (IOException ex) { Log.e(TAG, "Exception closing BLE-MIDI device" + ex); }
  }

  /** @hide a device whose server is in this process (the runtime's Web MIDI devices) */
  public MidiDeviceServer createDeviceServer(MidiReceiver[] inputPortReceivers, int numOutputPorts, String[] inputPortNames,
      String[] outputPortNames, Bundle properties, int type, int defaultProtocol, MidiDeviceServer.Callback callback) {
    MidiDeviceServer server = new MidiDeviceServer(inputPortReceivers, numOutputPorts, callback);
    MidiDeviceInfo deviceInfo = mService.registerDeviceServer(server.asBinder(), inputPortNames, outputPortNames, properties,
        type, defaultProtocol);
    server.getBinderInterface().setDeviceInfo(deviceInfo);
    return server;
  }

  /** (not part of the API) a2w.MidiService's closing of a device whose last client left */
  public static void closeServer(IBinder binder) {
    IMidiDeviceServer s = IMidiDeviceServer.of(binder);
    if (s != null) s.closeDevice();
  }
}
