package android.media.midi;

import android.app.Service;
import android.content.Intent;
import android.os.IBinder;
import android.util.Log;

/** android.media.midi.MidiDeviceService (AOSP's): an app's virtual MIDI device, described by its manifest meta-data */
public abstract class MidiDeviceService extends Service {
  private static final String TAG = "MidiDeviceService";
  public static final String SERVICE_INTERFACE = "android.media.midi.MidiDeviceService";

  private MidiDeviceServer mServer;
  private MidiDeviceInfo mDeviceInfo;

  private final MidiDeviceServer.Callback mCallback = new MidiDeviceServer.Callback() {
    @Override public void onDeviceStatusChanged(MidiDeviceServer server, MidiDeviceStatus status) {
      MidiDeviceService.this.onDeviceStatusChanged(status);
    }
    @Override public void onClose() { MidiDeviceService.this.onClose(); }
  };

  public MidiDeviceService() { }

  @Override public void onCreate() {
    MidiDeviceInfo deviceInfo = a2w.MidiService.get().getServiceDeviceInfo(getPackageName(), getClass().getName());
    if (deviceInfo == null) {
      Log.e(TAG, "Could not find MidiDeviceInfo for MidiDeviceService " + this);
      return;
    }
    mDeviceInfo = deviceInfo;
    MidiReceiver[] inputPortReceivers = onGetInputPortReceivers();
    if (inputPortReceivers == null) inputPortReceivers = new MidiReceiver[0];
    mServer = new MidiDeviceServer(inputPortReceivers, deviceInfo, mCallback);
  }

  public abstract MidiReceiver[] onGetInputPortReceivers();

  public final MidiReceiver[] getOutputPortReceivers() { return mServer == null ? null : mServer.getOutputPortReceivers(); }
  public final MidiDeviceInfo getDeviceInfo() { return mDeviceInfo; }
  public void onDeviceStatusChanged(MidiDeviceStatus status) { }
  public void onClose() { }

  @Override public IBinder onBind(Intent intent) {
    if (SERVICE_INTERFACE.equals(intent.getAction()) && mServer != null) return mServer.getBinderInterface().asBinder();
    return null;
  }
}
