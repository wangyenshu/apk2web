package android.os;

import android.system.ErrnoException;
import android.system.OsConstants;
import java.io.Closeable;
import java.nio.ByteBuffer;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * android.os.SharedMemory: a region of the page's memory. Mappings are buffers over the region's one array, so every
 * mapping (and every SharedMemory made from its parcel or descriptor) sees the others' writes. Protections can only be
 * taken away, as with ashmem.
 */
public final class SharedMemory implements Parcelable, Closeable {
  private static final Map<Integer, byte[]> REGIONS = Collections.synchronizedMap(new HashMap<Integer, byte[]>());
  private static final Map<ByteBuffer, Boolean> MAPPINGS = Collections.synchronizedMap(new WeakHashMap<ByteBuffer, Boolean>());
  private static int nextFd = 0x50000000;

  private final byte[] data;
  private final int fd;
  private int protect = OsConstants.PROT_READ | OsConstants.PROT_WRITE | OsConstants.PROT_EXEC;
  private boolean closed;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SharedMemory(a2w.Hidden hidden) { this(new byte[0], -1); }

  private SharedMemory(byte[] data, int fd) {
    this.data = data;
    this.fd = fd;
  }

  private static synchronized int newFd() { return nextFd++; }

  /** @hide (AOSP's) the region's descriptor number, -1 once closed */
  public int getFd() { return closed ? -1 : fd; }

  public static SharedMemory create(String name, int size) throws ErrnoException {
    if (size <= 0) throw new IllegalArgumentException("Size must be greater than zero");
    byte[] d = new byte[size];
    int fd = newFd();
    REGIONS.put(fd, d);
    return new SharedMemory(d, fd);
  }

  /** a SharedMemory for a region's descriptor (as one received in a parcel) */
  public static SharedMemory fromFileDescriptor(ParcelFileDescriptor fd) {
    byte[] d = REGIONS.get(fd.getFd());
    if (d == null) throw new IllegalArgumentException("FileDescriptor is not a valid ashmem fd");
    return new SharedMemory(d, fd.getFd());
  }

  private void checkOpen() {
    if (closed) throw new IllegalStateException("SharedMemory is closed");
  }

  private static void checkProt(int prot) {
    if ((prot & ~(OsConstants.PROT_READ | OsConstants.PROT_WRITE | OsConstants.PROT_EXEC | OsConstants.PROT_NONE)) != 0)
      throw new IllegalArgumentException("Invalid prot value");
  }

  public int getSize() {
    checkOpen();
    return data.length;
  }

  /** takes protections away (adding one back fails) */
  public boolean setProtect(int prot) {
    checkOpen();
    checkProt(prot);
    if ((prot & ~protect) != 0) return false;
    protect = prot;
    return true;
  }

  public ByteBuffer mapReadWrite() throws ErrnoException { return map(OsConstants.PROT_READ | OsConstants.PROT_WRITE, 0, getSize()); }

  public ByteBuffer mapReadOnly() throws ErrnoException { return map(OsConstants.PROT_READ, 0, getSize()); }

  public ByteBuffer map(int prot, int offset, int length) throws ErrnoException {
    checkOpen();
    checkProt(prot);
    if (offset < 0) throw new IllegalArgumentException("Offset must be >= 0");
    if (length <= 0) throw new IllegalArgumentException("Length must be > 0");
    if (offset + length > data.length) throw new IllegalArgumentException("offset + length must not exceed getSize()");
    if ((prot & ~protect) != 0) throw new ErrnoException("mmap", OsConstants.EPERM);
    ByteBuffer b = ByteBuffer.wrap(data, offset, length).slice();
    if ((prot & OsConstants.PROT_WRITE) == 0) b = b.asReadOnlyBuffer();
    MAPPINGS.put(b, Boolean.TRUE);
    return b;
  }

  public static void unmap(ByteBuffer buffer) {
    if (buffer == null || MAPPINGS.remove(buffer) == null)
      throw new IllegalArgumentException("ByteBuffer wasn't created by #map(int, int, int); can't unmap");
  }

  @Override public void close() {
    closed = true;
  }

  @Override public int describeContents() { return CONTENTS_FILE_DESCRIPTOR; }

  @Override public void writeToParcel(Parcel dest, int flags) {
    checkOpen();
    dest.writeInt(fd);
  }

  public static final Creator<SharedMemory> CREATOR = new Creator<SharedMemory>() {
    @Override public SharedMemory createFromParcel(Parcel in) {
      int fd = in.readInt();
      byte[] d = REGIONS.get(fd);
      if (d == null) throw new IllegalArgumentException("no shared memory region " + fd);
      return new SharedMemory(d, fd);
    }
    @Override public SharedMemory[] newArray(int size) { return new SharedMemory[size]; }
  };
}
