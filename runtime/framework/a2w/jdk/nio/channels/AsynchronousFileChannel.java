// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package a2w.jdk.nio.channels;

import a2w.jdk.util.concurrent.Future;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.HashSet;
import java.util.Set;

/** An asynchronous channel for reading, writing, and manipulating a file. */
public abstract class AsynchronousFileChannel implements AsynchronousChannel {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public AsynchronousFileChannel(a2w.Hidden hidden) { }
  protected AsynchronousFileChannel() { }

  /** Opens or creates a file; the executor (null: a default one) runs the operations and handlers. */
  public static AsynchronousFileChannel open(java.nio.file.Path file, Set<? extends java.nio.file.OpenOption> options,
      a2w.jdk.util.concurrent.ExecutorService executor, java.nio.file.attribute.FileAttribute<?>... attrs) throws IOException {
    return A2wAsyncChannels.openFile(file, options, executor, attrs);
  }
  public static AsynchronousFileChannel open(java.nio.file.Path file, java.nio.file.OpenOption... options) throws IOException {
    Set<java.nio.file.OpenOption> set = new HashSet<>();
    for (java.nio.file.OpenOption o : options) set.add(o);
    return open(file, set, null);
  }

  public abstract long size() throws IOException;
  public abstract AsynchronousFileChannel truncate(long size) throws IOException;
  public abstract void force(boolean metaData) throws IOException;
  public abstract <A> void lock(long position, long size, boolean shared, A attachment, CompletionHandler<FileLock, ? super A> handler);
  /** locks the whole file, exclusively */
  public final <A> void lock(A attachment, CompletionHandler<FileLock, ? super A> handler) { lock(0L, Long.MAX_VALUE, false, attachment, handler); }
  public abstract Future<FileLock> lock(long position, long size, boolean shared);
  public final Future<FileLock> lock() { return lock(0L, Long.MAX_VALUE, false); }
  public abstract FileLock tryLock(long position, long size, boolean shared) throws IOException;
  public final FileLock tryLock() throws IOException { return tryLock(0L, Long.MAX_VALUE, false); }
  public abstract <A> void read(ByteBuffer dst, long position, A attachment, CompletionHandler<Integer, ? super A> handler);
  public abstract Future<Integer> read(ByteBuffer dst, long position);
  public abstract <A> void write(ByteBuffer src, long position, A attachment, CompletionHandler<Integer, ? super A> handler);
  public abstract Future<Integer> write(ByteBuffer src, long position);
}
