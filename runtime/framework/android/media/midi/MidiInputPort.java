package android.media.midi;

import android.os.IBinder;
import android.util.Log;
import java.io.Closeable;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicInteger;

/** android.media.midi.MidiInputPort (AOSP's, writing packets to a {@link MidiLink} instead of a socket) */
public final class MidiInputPort extends MidiReceiver implements Closeable {
  private static final String TAG = "MidiInputPort";
  private IMidiDeviceServer mDeviceServer;
  private final IBinder mToken;
  private final int mPortNumber;
  private MidiLink mLink;
  private boolean mIsClosed;
  private final Object mLock = new Object();
  private final AtomicInteger mTotalBytes = new AtomicInteger();

  MidiInputPort(IMidiDeviceServer server, IBinder token, MidiLink link, int portNumber) {
    super(MidiLink.MAX_PACKET_DATA_SIZE);
    mDeviceServer = server;
    mToken = token;
    mLink = link;
    mPortNumber = portNumber;
  }
  MidiInputPort(MidiLink link, int portNumber) { this(null, null, link, portNumber); }

  public final int getPortNumber() { return mPortNumber; }

  @Override public void onSend(byte[] msg, int offset, int count, long timestamp) throws IOException {
    if (offset < 0 || count < 0 || offset + count > msg.length) throw new IllegalArgumentException("offset or count out of range");
    if (count > MidiLink.MAX_PACKET_DATA_SIZE) throw new IllegalArgumentException("count exceeds max message size");
    MidiLink link;
    synchronized (mLock) { link = mLink; }
    if (link == null) throw new IOException("MidiInputPort is closed");
    link.write(msg, offset, count, timestamp);
    mTotalBytes.addAndGet(count + 9);
  }
  @Override public void onFlush() throws IOException {
    MidiLink link;
    synchronized (mLock) { link = mLink; }
    if (link == null) throw new IOException("MidiInputPort is closed");
    link.flush();
  }

  /** used by MidiDevice.connectPorts to connect this port's link directly to another device */
  MidiLink claimLink() {
    synchronized (mLock) {
      MidiLink l = mLink;
      if (l == null) return null;
      mLink = null;
      mIsClosed = true;   // MidiDevice.MidiConnection.close() cleans up
      return l;
    }
  }
  IBinder getToken() { return mToken; }
  IMidiDeviceServer getDeviceServer() { return mDeviceServer; }

  @Override public void close() throws IOException {
    synchronized (mLock) {
      if (mIsClosed) return;
      if (mLink != null) {
        mLink.closeWriter();
        mLink = null;
      }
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
  static void log(String s) { Log.e(TAG, s); }
}
