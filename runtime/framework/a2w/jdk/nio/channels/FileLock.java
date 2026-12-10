package a2w.jdk.nio.channels;

import java.io.IOException;

/** java.nio.channels.FileLock: a region of a file a channel holds, shared or exclusive, valid until released. */
public abstract class FileLock implements AutoCloseable {
  private final java.nio.channels.Channel channel;
  private final long position;
  private final long size;
  private final boolean shared;

  protected FileLock(FileChannel channel, long position, long size, boolean shared) {
    this((java.nio.channels.Channel) channel, position, size, shared);
  }

  protected FileLock(AsynchronousFileChannel channel, long position, long size, boolean shared) {
    this((java.nio.channels.Channel) channel, position, size, shared);
  }

  private FileLock(java.nio.channels.Channel channel, long position, long size, boolean shared) {
    if (position < 0) throw new IllegalArgumentException("Negative position");
    if (size < 0) throw new IllegalArgumentException("Negative size");
    if (position + size < 0) throw new IllegalArgumentException("Negative position + size");
    this.channel = channel;
    this.position = position;
    this.size = size;
    this.shared = shared;
  }

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public FileLock(a2w.Hidden hidden) { this((java.nio.channels.Channel) null, 0, 0, false); }

  public final FileChannel channel() { return channel instanceof FileChannel ? (FileChannel) channel : null; }
  public java.nio.channels.Channel acquiredBy() { return channel; }
  public final long position() { return position; }
  public final long size() { return size; }
  public final boolean isShared() { return shared; }
  public final boolean overlaps(long position, long size) {
    if (position + size <= this.position) return false;
    if (this.position + this.size <= position) return false;
    return true;
  }
  public abstract boolean isValid();
  public abstract void release() throws IOException;
  public final void close() throws IOException { release(); }
  @Override public final String toString() {
    return getClass().getName() + "[" + position + ":" + size + " " + (shared ? "shared" : "exclusive") + " " + (isValid() ? "valid" : "invalid") + "]";
  }
}
