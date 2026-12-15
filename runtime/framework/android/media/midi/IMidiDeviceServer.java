package android.media.midi;

import android.os.Binder;
import android.os.IBinder;

/**
 * (not part of the API) AOSP's IMidiDeviceServer, in the page: the device's server and its clients share one
 * process, so ports are handed over as {@link MidiLink}s instead of socket descriptors. {@link #asBinder} is what a
 * MidiDeviceService's onBind returns and what MidiManager finds the server from.
 */
interface IMidiDeviceServer {
  MidiLink openInputPort(IBinder token, int portNumber);
  MidiLink openOutputPort(IBinder token, int portNumber);
  void closePort(IBinder token);
  void closeDevice();
  int connectPorts(IBinder token, MidiLink link, int outputPortNumber);
  MidiDeviceInfo getDeviceInfo();
  void setDeviceInfo(MidiDeviceInfo deviceInfo);
  IBinder asBinder();

  /** the binder a server is reached through */
  final class ServerBinder extends Binder {
    final IMidiDeviceServer server;
    ServerBinder(IMidiDeviceServer server) { this.server = server; }
  }
  static IMidiDeviceServer of(IBinder binder) {
    return binder instanceof ServerBinder ? ((ServerBinder) binder).server : null;
  }
}
