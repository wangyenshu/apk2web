package android.media.midi;

import android.app.Service;
import android.content.Intent;
import android.os.IBinder;
import android.util.Log;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * android.media.midi.MidiUmpDeviceService (AOSP's): an app's virtual Universal MIDI Packet device, described by the
 * service's android.media.midi.MidiUmpDeviceService property; its ports are input/output pairs.
 */
public abstract class MidiUmpDeviceService extends Service {
  private static final String TAG = "MidiUmpDeviceService";
  public static final String SERVICE_INTERFACE = "android.media.midi.MidiUmpDeviceService";

  private MidiDeviceServer mServer;
  private MidiDeviceInfo mDeviceInfo;

  private final MidiDeviceServer.Callback mCallback = new MidiDeviceServer.Callback() {
    @Override public void onDeviceStatusChanged(MidiDeviceServer server, MidiDeviceStatus status) {
      MidiUmpDeviceService.this.onDeviceStatusChanged(status);
    }
    @Override public void onClose() { MidiUmpDeviceService.this.onClose(); }
  };

  public MidiUmpDeviceService() { }

  @Override public void onCreate() {
    MidiDeviceInfo deviceInfo = a2w.MidiService.get().getServiceDeviceInfo(getPackageName(), getClass().getName());
    if (deviceInfo == null) {
      Log.e(TAG, "Could not find MidiDeviceInfo for MidiUmpDeviceService " + this);
      return;
    }
    mDeviceInfo = deviceInfo;
    List<MidiReceiver> inputPortReceivers = onGetInputPortReceivers();
    if (inputPortReceivers == null) {
      Log.e(TAG, "Could not get input port receivers for MidiUmpDeviceService " + this);
      return;
    }
    mServer = new MidiDeviceServer(inputPortReceivers.toArray(new MidiReceiver[0]), deviceInfo, mCallback);
  }

  public abstract List<MidiReceiver> onGetInputPortReceivers();

  public final List<MidiReceiver> getOutputPortReceivers() {
    return mServer == null ? new ArrayList<MidiReceiver>() : Arrays.asList(mServer.getOutputPortReceivers());
  }
  public final MidiDeviceInfo getDeviceInfo() { return mDeviceInfo; }
  public void onDeviceStatusChanged(MidiDeviceStatus status) { }
  public void onClose() { }

  @Override public IBinder onBind(Intent intent) {
    if (SERVICE_INTERFACE.equals(intent.getAction()) && mServer != null) return mServer.getBinderInterface().asBinder();
    return null;
  }
}
