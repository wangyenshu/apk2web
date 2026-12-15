package android.media.midi;

import java.io.IOException;
import java.util.ArrayDeque;

/**
 * (not part of the API) one direction of a MIDI port connection: what AOSP sends through a SOCK_SEQPACKET socket
 * pair, kept as packets in the page (a MidiInputPort writes them, a MidiOutputPort's thread reads them). Writing
 * after the reader closed fails as on a socket whose peer is gone; the reader sees the end once the writer closed
 * and the queue is empty.
 */
final class MidiLink {
  /** AOSP MidiPortImpl's limits: 1024-byte packets, of which a type byte and the 8-byte timestamp are overhead */
  static final int MAX_PACKET_SIZE = 1024;
  static final int MAX_PACKET_DATA_SIZE = MAX_PACKET_SIZE - 9;

  /** a data packet (data null for a flush) */
  static final class Packet {
    final byte[] data;
    final long timestamp;
    Packet(byte[] data, long timestamp) { this.data = data; this.timestamp = timestamp; }
  }

  private final ArrayDeque<Packet> mQueue = new ArrayDeque<>();
  private boolean mWriterOpen = true, mReaderOpen = true;

  synchronized void write(byte[] msg, int offset, int count, long timestamp) throws IOException {
    if (!mWriterOpen) throw new IOException("MidiInputPort is closed");
    if (!mReaderOpen) throw new IOException("Broken pipe");
    byte[] copy = new byte[count];
    System.arraycopy(msg, offset, copy, 0, count);
    mQueue.add(new Packet(copy, timestamp));
    notifyAll();
  }
  synchronized void flush() throws IOException {
    if (!mWriterOpen) throw new IOException("MidiInputPort is closed");
    if (!mReaderOpen) throw new IOException("Broken pipe");
    mQueue.add(new Packet(null, 0));
    notifyAll();
  }
  /** the next packet, waiting for one; null once either end closed and nothing is left */
  synchronized Packet take() {
    while (mQueue.isEmpty() && mWriterOpen && mReaderOpen) {
      try { wait(); } catch (InterruptedException e) { return null; }
    }
    return mReaderOpen ? mQueue.poll() : null;
  }
  synchronized void closeWriter() { mWriterOpen = false; notifyAll(); }
  synchronized void closeReader() { mReaderOpen = false; mQueue.clear(); notifyAll(); }
  synchronized boolean writerOpen() { return mWriterOpen; }
}
