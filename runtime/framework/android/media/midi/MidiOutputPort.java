package android.media.midi;

import android.os.IBinder;
import com.android.internal.midi.MidiDispatcher;
import java.io.Closeable;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * android.media.midi.MidiOutputPort (AOSP's): a thread of its own reads the packets of its {@link MidiLink} and
 * dispatches them to the receivers connected to the port.
 */
public final class MidiOutputPort extends MidiSender implements Closeable {
  private static final String TAG = "MidiOutputPort";
  private IMidiDeviceServer mDeviceServer;
  private final IBinder mToken;
  private final int mPortNumber;
  private final MidiLink mLink;
  private final MidiDispatcher mDispatcher = new MidiDispatcher();
  private final Object mGuard = new Object();
  private boolean mIsClosed;
  private final AtomicInteger mTotalBytes = new AtomicInteger();

  private final Thread mThread = new Thread("MidiOutputPort") {
    @Override public void run() {
      try {
        while (true) {
          MidiLink.Packet p = mLink.take();
          if (p == null) break;
          if (p.data == null) {
            mDispatcher.flush();
          } else {
            mDispatcher.send(p.data, 0, p.data.length, p.timestamp);
            mTotalBytes.addAndGet(p.data.length + 9);
          }
        }
      } catch (IOException e) {
        // the end of the port, as AOSP's read of a closed socket
      }
    }
  };

  MidiOutputPort(IMidiDeviceServer server, IBinder token, MidiLink link, int portNumber) {
    mDeviceServer = server;
    mToken = token;
    mLink = link;
    mPortNumber = portNumber;
    mThread.setDaemon(true);
    mThread.start();
  }
  MidiOutputPort(MidiLink link, int portNumber) { this(null, null, link, portNumber); }

  public final int getPortNumber() { return mPortNumber; }
  @Override public void onConnect(MidiReceiver receiver) { mDispatcher.getSender().connect(receiver); }
  @Override public void onDisconnect(MidiReceiver receiver) { mDispatcher.getSender().disconnect(receiver); }

  @Override public void close() throws IOException {
    synchronized (mGuard) {
      if (mIsClosed) return;
      mLink.closeReader();
      mIsClosed = true;
    }
    if (mDeviceServer != null) mDeviceServer.closePort(mToken);
  }
  @Override protected void finalize() throws Throwable {
    try {
      mDeviceServer = null;
      close();
    } finally {
      super.finalize();
    }
  }
  /** @hide */
  public int pullTotalBytesCount() { return mTotalBytes.getAndSet(0); }
}
