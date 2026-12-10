package a2w.jdk.nio.file;

import java.io.IOException;

/** java.nio.file.FileStore: a storage volume (a partition) of a file system. */
public abstract class FileStore {
  protected FileStore() {}
  public abstract String name();
  public abstract String type();
  public abstract boolean isReadOnly();
  public abstract long getTotalSpace() throws IOException;
  public abstract long getUsableSpace() throws IOException;
  public abstract long getUnallocatedSpace() throws IOException;
  /** the volume's block size; a store that doesn't know it throws, as the JDK's default does */
  public long getBlockSize() throws IOException { throw new UnsupportedOperationException(); }
  public abstract boolean supportsFileAttributeView(Class<? extends a2w.jdk.nio.file.attribute.FileAttributeView> type);
  public abstract boolean supportsFileAttributeView(String name);
  public abstract <V extends a2w.jdk.nio.file.attribute.FileStoreAttributeView> V getFileStoreAttributeView(Class<V> type);
  public abstract Object getAttribute(String attribute) throws IOException;
}
