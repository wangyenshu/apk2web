package android.media.midi;

import android.os.Binder;
import android.os.IBinder;
import android.util.Log;
import java.io.Closeable;
import java.io.IOException;

/** android.media.midi.MidiDevice (AOSP's, with the ports' sockets as {@link MidiLink}s) */
public final class MidiDevice implements Closeable {
  private static final String TAG = "MidiDevice";
  private final MidiDeviceInfo mDeviceInfo;
  private final IMidiDeviceServer mDeviceServer;
  private final IBinder mClientToken;
  private final IBinder mDeviceToken;
  private boolean mIsDeviceClosed;
  private final Object mGuard = new Object();

  public class MidiConnection implements Closeable {
    private final IMidiDeviceServer mInputPortDeviceServer;
    private final IBinder mInputPortToken;
    private final IBinder mOutputPortToken;
    private boolean mIsClosed;

    MidiConnection(IBinder outputPortToken, MidiInputPort inputPort) {
      mInputPortDeviceServer = inputPort.getDeviceServer();
      mInputPortToken = inputPort.getToken();
      mOutputPortToken = outputPortToken;
    }
    @Override public void close() throws IOException {
      synchronized (this) {
        if (mIsClosed) return;
        mIsClosed = true;
      }
      if (mInputPortDeviceServer != null) mInputPortDeviceServer.closePort(mInputPortToken);
      mDeviceServer.closePort(mOutputPortToken);
    }
    @Override protected void finalize() throws Throwable {
      try { close(); } finally { super.finalize(); }
    }
  }

  MidiDevice(MidiDeviceInfo deviceInfo, IMidiDeviceServer server, IBinder clientToken, IBinder deviceToken) {
    mDeviceInfo = deviceInfo;
    mDeviceServer = server;
    mClientToken = clientToken;
    mDeviceToken = deviceToken;
  }

  public MidiDeviceInfo getInfo() { return mDeviceInfo; }

  public MidiInputPort openInputPort(int portNumber) {
    if (mIsDeviceClosed) return null;
    IBinder token = new Binder();
    MidiLink link = mDeviceServer.openInputPort(token, portNumber);
    if (link == null) return null;
    return new MidiInputPort(mDeviceServer, token, link, portNumber);
  }

  public MidiOutputPort openOutputPort(int portNumber) {
    if (mIsDeviceClosed) return null;
    IBinder token = new Binder();
    MidiLink link = mDeviceServer.openOutputPort(token, portNumber);
    if (link == null) return null;
    return new MidiOutputPort(mDeviceServer, token, link, portNumber);
  }

  public MidiConnection connectPorts(MidiInputPort inputPort, int outputPortNumber) {
    if (outputPortNumber < 0 || outputPortNumber >= mDeviceInfo.getOutputPortCount()) {
      throw new IllegalArgumentException("outputPortNumber out of range");
    }
    if (mIsDeviceClosed) return null;
    MidiLink link = inputPort.claimLink();
    if (link == null) return null;
    IBinder token = new Binder();
    mDeviceServer.connectPorts(token, link, outputPortNumber);
    return new MidiConnection(token, inputPort);
  }

  @Override public void close() throws IOException {
    synchronized (mGuard) {
      if (mIsDeviceClosed) return;
      mIsDeviceClosed = true;
    }
    a2w.MidiService.get().closeDevice(mClientToken, mDeviceToken);
  }
  @Override protected void finalize() throws Throwable {
    try { close(); } finally { super.finalize(); }
  }
  @Override public String toString() { return "MidiDevice: " + mDeviceInfo.toString(); }
  static void log(String s) { Log.e(TAG, s); }
}
