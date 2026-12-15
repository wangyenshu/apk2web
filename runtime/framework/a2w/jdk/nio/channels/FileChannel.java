package a2w.jdk.nio.channels;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.ReadableByteChannel;
import java.nio.channels.WritableByteChannel;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.FileAttribute;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * java.nio.channels.FileChannel: a channel over a file's bytes with a position (shared with the stream or
 * RandomAccessFile it came from), positional reads and writes, transfers and locks. A mapped region is a heap buffer
 * holding the region's bytes (TeaVM's buffers cannot be MappedByteBuffers: the linker makes apps' MappedByteBuffer a
 * ByteBuffer, and a2w.jdk.Compat has its methods); a read-write mapping's changes reach the file at force() and when
 * the channel closes (a2w.jdk.nio.channels.Mappings).
 */
public abstract class FileChannel extends a2w.jdk.nio.channels.spi.AbstractInterruptibleChannel
    implements java.nio.channels.SeekableByteChannel, GatheringByteChannel, ScatteringByteChannel {
  protected FileChannel() {}

  /** a channel on the file at the path, opened as the options say (READ unless WRITE or APPEND; CREATE, CREATE_NEW...) */
  public static FileChannel open(Path path, Set<? extends OpenOption> options, FileAttribute<?>... attrs) throws IOException {
    if (attrs != null && attrs.length > 0) throw new UnsupportedOperationException("File attributes are not supported");
    return FileChannelImpl.open(path.toFile(), options);
  }

  public static FileChannel open(Path path, OpenOption... options) throws IOException {
    Set<OpenOption> set = new HashSet<>();
    Collections.addAll(set, options);
    return open(path, set, new FileAttribute<?>[0]);
  }

  public abstract int read(ByteBuffer dst) throws IOException;
  public abstract long read(ByteBuffer[] dsts, int offset, int length) throws IOException;
  public final long read(ByteBuffer[] dsts) throws IOException { return read(dsts, 0, dsts.length); }
  public abstract int write(ByteBuffer src) throws IOException;
  public abstract long write(ByteBuffer[] srcs, int offset, int length) throws IOException;
  public final long write(ByteBuffer[] srcs) throws IOException { return write(srcs, 0, srcs.length); }
  public abstract long position() throws IOException;
  public abstract FileChannel position(long newPosition) throws IOException;
  public abstract long size() throws IOException;
  public abstract FileChannel truncate(long size) throws IOException;
  public abstract void force(boolean metaData) throws IOException;
  public abstract long transferTo(long position, long count, WritableByteChannel target) throws IOException;
  public abstract long transferFrom(ReadableByteChannel src, long position, long count) throws IOException;
  public abstract int read(ByteBuffer dst, long position) throws IOException;
  public abstract int write(ByteBuffer src, long position) throws IOException;
  public abstract FileLock lock(long position, long size, boolean shared) throws IOException;
  public final FileLock lock() throws IOException { return lock(0L, Long.MAX_VALUE, false); }
  public abstract FileLock tryLock(long position, long size, boolean shared) throws IOException;
  public final FileLock tryLock() throws IOException { return tryLock(0L, Long.MAX_VALUE, false); }

  /** the region's bytes in memory (a MappedByteBuffer to apps) */
  public abstract ByteBuffer map(MapMode mode, long position, long size) throws IOException;

  /** how a region is mapped into memory */
  public static class MapMode {
    public static final MapMode READ_ONLY = new MapMode("READ_ONLY");
    public static final MapMode READ_WRITE = new MapMode("READ_WRITE");
    public static final MapMode PRIVATE = new MapMode("PRIVATE");
    private final String name;
    private MapMode(String name) { this.name = name; }
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public MapMode(a2w.Hidden hidden) { name = "?"; }
    @Override public String toString() { return name; }
  }

  static boolean has(Set<? extends OpenOption> options, StandardOpenOption o) { return options.contains(o); }
}
