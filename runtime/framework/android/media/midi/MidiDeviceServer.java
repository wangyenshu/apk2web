package android.media.midi;

import android.os.IBinder;
import android.os.Process;
import android.util.Log;
import com.android.internal.midi.MidiDispatcher;
import java.io.Closeable;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * android.media.midi.MidiDeviceServer (hidden; AOSP's): the device side of a MIDI device, its input ports' receivers
 * and output ports' dispatchers, opened and closed by clients through {@link IMidiDeviceServer} (here with
 * {@link MidiLink}s for the sockets) and reporting its status to a2w.MidiService.
 */
public final class MidiDeviceServer implements Closeable {
  private static final String TAG = "MidiDeviceServer";

  private MidiDeviceInfo mDeviceInfo;
  private final int mInputPortCount;
  private final int mOutputPortCount;
  private final MidiReceiver[] mInputPortReceivers;
  private final MidiDispatcher[] mOutputPortDispatchers;
  private final MidiOutputPort[] mInputPortOutputPorts;
  private final CopyOnWriteArrayList<MidiInputPort> mInputPorts = new CopyOnWriteArrayList<>();
  private final boolean[] mInputPortOpen;
  private final int[] mOutputPortOpenCount;
  private final Object mGuard = new Object();
  private boolean mIsClosed;
  private final Callback mCallback;
  private final HashMap<IBinder, PortClient> mPortClients = new HashMap<>();
  private final HashMap<MidiInputPort, PortClient> mInputPortClients = new HashMap<>();
  /** UMP devices: a port pair is one client's (the page has one app, so this only keeps a pair from opening twice) */
  private final boolean[] mUmpInputOpen, mUmpOutputOpen;

  public interface Callback {
    void onDeviceStatusChanged(MidiDeviceServer server, MidiDeviceStatus status);
    void onClose();
  }

  private abstract class PortClient {
    final IBinder mToken;
    PortClient(IBinder token) { mToken = token; }
    abstract void close();
    MidiInputPort getInputPort() { return null; }
  }

  private class InputPortClient extends PortClient {
    private final MidiOutputPort mOutputPort;
    InputPortClient(IBinder token, MidiOutputPort outputPort) {
      super(token);
      mOutputPort = outputPort;
    }
    @Override void close() {
      synchronized (mInputPortOutputPorts) {
        int portNumber = mOutputPort.getPortNumber();
        mInputPortOutputPorts[portNumber] = null;
        mInputPortOpen[portNumber] = false;
        mUmpInputOpen[portNumber] = false;
        updateDeviceStatus();
      }
      try { mOutputPort.close(); } catch (IOException e) { }
    }
  }

  private class OutputPortClient extends PortClient {
    private final MidiInputPort mInputPort;
    OutputPortClient(IBinder token, MidiInputPort inputPort) {
      super(token);
      mInputPort = inputPort;
    }
    @Override void close() {
      int portNumber = mInputPort.getPortNumber();
      MidiDispatcher dispatcher = mOutputPortDispatchers[portNumber];
      synchronized (dispatcher) {
        dispatcher.getSender().disconnect(mInputPort);
        mOutputPortOpenCount[portNumber] = dispatcher.getReceiverCount();
        if (portNumber < mUmpOutputOpen.length) mUmpOutputOpen[portNumber] = false;
        updateDeviceStatus();
      }
      mInputPorts.remove(mInputPort);
      try { mInputPort.close(); } catch (IOException e) { }
    }
    @Override MidiInputPort getInputPort() { return mInputPort; }
  }

  private final IMidiDeviceServer mServer = new IMidiDeviceServer() {
    private final IBinder mBinder = new IMidiDeviceServer.ServerBinder(this);

    @Override public MidiLink openInputPort(IBinder token, int portNumber) {
      if (portNumber < 0 || portNumber >= mInputPortCount) {
        Log.e(TAG, "portNumber out of range in openInputPort: " + portNumber);
        return null;
      }
      synchronized (mInputPortOutputPorts) {
        if (mInputPortOutputPorts[portNumber] != null) {
          Log.d(TAG, "port " + portNumber + " already open");
          return null;
        }
        if (isUmpDevice()) {
          if (portNumber >= mOutputPortCount) {
            Log.e(TAG, "out portNumber out of range in openInputPort: " + portNumber);
            return null;
          }
          if (mUmpInputOpen[portNumber]) {
            Log.e(TAG, "input port already open in openInputPort: " + portNumber);
            return null;
          }
          mUmpInputOpen[portNumber] = true;
        }
        MidiLink link = new MidiLink();
        MidiOutputPort outputPort = new MidiOutputPort(link, portNumber);
        mInputPortOutputPorts[portNumber] = outputPort;
        outputPort.connect(mInputPortReceivers[portNumber]);
        InputPortClient client = new InputPortClient(token, outputPort);
        synchronized (mPortClients) { mPortClients.put(token, client); }
        mInputPortOpen[portNumber] = true;
        updateDeviceStatus();
        return link;
      }
    }

    @Override public MidiLink openOutputPort(IBinder token, int portNumber) {
      if (portNumber < 0 || portNumber >= mOutputPortCount) {
        Log.e(TAG, "portNumber out of range in openOutputPort: " + portNumber);
        return null;
      }
      if (isUmpDevice()) {
        if (portNumber >= mInputPortCount) {
          Log.e(TAG, "in portNumber out of range in openOutputPort: " + portNumber);
          return null;
        }
        synchronized (mUmpOutputOpen) {
          if (mUmpOutputOpen[portNumber]) {
            Log.e(TAG, "output port already open in openOutputPort: " + portNumber);
            return null;
          }
          mUmpOutputOpen[portNumber] = true;
        }
      }
      MidiLink link = new MidiLink();
      MidiInputPort inputPort = new MidiInputPort(link, portNumber);
      MidiDispatcher dispatcher = mOutputPortDispatchers[portNumber];
      synchronized (dispatcher) {
        dispatcher.getSender().connect(inputPort);
        mOutputPortOpenCount[portNumber] = dispatcher.getReceiverCount();
        updateDeviceStatus();
      }
      mInputPorts.add(inputPort);
      OutputPortClient client = new OutputPortClient(token, inputPort);
      synchronized (mPortClients) { mPortClients.put(token, client); }
      synchronized (mInputPortClients) { mInputPortClients.put(inputPort, client); }
      return link;
    }

    @Override public void closePort(IBinder token) {
      MidiInputPort inputPort = null;
      synchronized (mPortClients) {
        PortClient client = mPortClients.remove(token);
        if (client != null) {
          inputPort = client.getInputPort();
          client.close();
        }
      }
      if (inputPort != null) {
        synchronized (mInputPortClients) { mInputPortClients.remove(inputPort); }
      }
    }

    @Override public void closeDevice() {
      if (mCallback != null) mCallback.onClose();
      try { MidiDeviceServer.this.close(); } catch (IOException e) { }
    }

    @Override public int connectPorts(IBinder token, MidiLink link, int outputPortNumber) {
      MidiInputPort inputPort = new MidiInputPort(link, outputPortNumber);
      MidiDispatcher dispatcher = mOutputPortDispatchers[outputPortNumber];
      synchronized (dispatcher) {
        dispatcher.getSender().connect(inputPort);
        mOutputPortOpenCount[outputPortNumber] = dispatcher.getReceiverCount();
        updateDeviceStatus();
      }
      mInputPorts.add(inputPort);
      OutputPortClient client = new OutputPortClient(token, inputPort);
      synchronized (mPortClients) { mPortClients.put(token, client); }
      synchronized (mInputPortClients) { mInputPortClients.put(inputPort, client); }
      return Process.myPid();
    }

    @Override public MidiDeviceInfo getDeviceInfo() { return mDeviceInfo; }
    @Override public void setDeviceInfo(MidiDeviceInfo deviceInfo) {
      if (mDeviceInfo != null) throw new IllegalStateException("setDeviceInfo should only be called once");
      mDeviceInfo = deviceInfo;
    }
    @Override public IBinder asBinder() { return mBinder; }
  };

  /** for MidiManager.createDeviceServer() */
  MidiDeviceServer(MidiReceiver[] inputPortReceivers, int numOutputPorts, Callback callback) {
    mInputPortReceivers = inputPortReceivers;
    mInputPortCount = inputPortReceivers.length;
    mOutputPortCount = numOutputPorts;
    mCallback = callback;
    mInputPortOutputPorts = new MidiOutputPort[mInputPortCount];
    mOutputPortDispatchers = new MidiDispatcher[numOutputPorts];
    for (int i = 0; i < numOutputPorts; i++) mOutputPortDispatchers[i] = new MidiDispatcher(mInputPortFailureHandler);
    mInputPortOpen = new boolean[mInputPortCount];
    mOutputPortOpenCount = new int[numOutputPorts];
    mUmpInputOpen = new boolean[mInputPortCount];
    mUmpOutputOpen = new boolean[numOutputPorts];
  }

  private final MidiDispatcher.MidiReceiverFailureHandler mInputPortFailureHandler = (receiver, failure) -> {
    Log.e(TAG, "MidiInputPort failed to send data", failure);
    PortClient client;
    synchronized (mInputPortClients) { client = mInputPortClients.remove(receiver); }
    if (client != null) {
      synchronized (mPortClients) { mPortClients.remove(client.mToken); }
      client.close();
    }
  };

  /** for MidiDeviceService.onCreate() */
  MidiDeviceServer(MidiReceiver[] inputPortReceivers, MidiDeviceInfo deviceInfo, Callback callback) {
    this(inputPortReceivers, deviceInfo.getOutputPortCount(), callback);
    mDeviceInfo = deviceInfo;
  }

  IMidiDeviceServer getBinderInterface() { return mServer; }
  public IBinder asBinder() { return mServer.asBinder(); }

  private void updateDeviceStatus() {
    MidiDeviceStatus status = new MidiDeviceStatus(mDeviceInfo, mInputPortOpen.clone(), mOutputPortOpenCount.clone());
    if (mCallback != null) mCallback.onDeviceStatusChanged(this, status);
    a2w.MidiService.get().setDeviceStatus(mServer.asBinder(), status);
  }

  @Override public void close() throws IOException {
    synchronized (mGuard) {
      if (mIsClosed) return;
      for (int i = 0; i < mInputPortCount; i++) {
        MidiOutputPort outputPort = mInputPortOutputPorts[i];
        if (outputPort != null) {
          try { outputPort.close(); } catch (IOException e) { }
          mInputPortOutputPorts[i] = null;
        }
      }
      for (MidiInputPort inputPort : mInputPorts) {
        try { inputPort.close(); } catch (IOException e) { }
      }
      mInputPorts.clear();
      a2w.MidiService.get().unregisterDeviceServer(mServer.asBinder());
      mIsClosed = true;
    }
  }

  public MidiReceiver[] getOutputPortReceivers() {
    MidiReceiver[] receivers = new MidiReceiver[mOutputPortCount];
    System.arraycopy(mOutputPortDispatchers, 0, receivers, 0, mOutputPortCount);
    return receivers;
  }

  private boolean isUmpDevice() {
    return mDeviceInfo != null && mDeviceInfo.getDefaultProtocol() != MidiDeviceInfo.PROTOCOL_UNKNOWN;
  }
}
