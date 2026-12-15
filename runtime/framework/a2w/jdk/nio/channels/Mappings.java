package a2w.jdk.nio.channels;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.WeakHashMap;

/**
 * The read-write mappings of files (FileChannel.map): each buffer's backing array, with where its bytes came from.
 * MappedByteBuffer.force (a2w.jdk.Compat.ByteBuffer_force) writes a buffer's bytes back to the file, through the
 * channel while it is open and by reopening the file after; closing the channel writes back its mappings too.
 * Duplicates and slices of a mapped buffer share its array, and with it the mapping.
 */
public final class Mappings {
  private Mappings() {}

  static final class Mapping {
    final byte[] data;
    final String path;
    final long position;
    private FileChannelImpl.Store store;   // the channel's, until it closes

    Mapping(byte[] data, FileChannelImpl.Store store, String path, long position) {
      this.data = data;
      this.store = store;
      this.path = path;
      this.position = position;
    }

    /** the bytes [from, from + length) of the mapping, written to the file */
    synchronized void write(int from, int length) throws IOException {
      if (store != null) {
        store.writeAt(position + from, data, from, length);
        store.force();   // (to the file, as msync does: others reading it see the bytes)
        return;
      }
      if (path == null) return;   // (a descriptor without a path, closed: nowhere to write)
      a2w.jdk.io.RandomAccessFile raf = new a2w.jdk.io.RandomAccessFile(new java.io.File(path), "rw");
      try {
        raf.seek(position + from);
        raf.write(data, from, length);
      } finally {
        raf.close();
      }
    }

    /** the channel is closing: the mapping is written back, and later writes go to the file by its path */
    synchronized void closing() {
      try {
        write(0, data.length);
      } catch (IOException e) {
        android.util.Log.w("FileChannel", "writing back a mapping of " + path + " failed", e);
      }
      store = null;
    }
  }

  private static final WeakHashMap<byte[], Mapping> MAPPINGS = new WeakHashMap<>();   // (arrays: identity keys)

  static synchronized Mapping add(byte[] data, FileChannelImpl.Store store, String path, long position) {
    Mapping m = new Mapping(data, store, path, position);
    MAPPINGS.put(data, m);
    return m;
  }

  private static synchronized Mapping of(ByteBuffer b) {
    return b.hasArray() ? MAPPINGS.get(b.array()) : null;
  }

  /** MappedByteBuffer.force(): the whole mapping (a read-only or private mapping has nothing to write) */
  public static void force(ByteBuffer b) throws IOException {
    Mapping m = of(b);
    if (m != null) m.write(0, m.data.length);
  }

  /** MappedByteBuffer.force(index, length): the buffer's bytes [index, index + length) */
  public static void force(ByteBuffer b, int index, int length) throws IOException {
    if (index < 0 || length < 0 || index > b.limit() - length) {
      throw new IndexOutOfBoundsException("index " + index + ", length " + length + ", limit " + b.limit());
    }
    Mapping m = of(b);
    if (m != null && length > 0) m.write(b.arrayOffset() + index, length);
  }
}
