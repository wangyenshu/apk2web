package android.os;

import android.system.ErrnoException;
import android.system.Os;
import android.system.OsConstants;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;

/**
 * A descriptor handed between a content provider and its caller (and the like): a stored file (opened by streams, or
 * by android.system.Os when its number or offset is needed), bytes in the page (an APK entry), or an Os descriptor
 * (pipes, socket pairs, duplicated and adopted descriptors). Reliable pipes and socket pairs, and files opened with an
 * OnCloseListener, report how the other side closed: normally, with an error, or detached.
 */
public class ParcelFileDescriptor implements Parcelable, java.io.Closeable {
  public static final int MODE_WORLD_READABLE = 0x00000001, MODE_WORLD_WRITEABLE = 0x00000002, MODE_READ_ONLY = 0x10000000, MODE_WRITE_ONLY = 0x20000000,
      MODE_READ_WRITE = 0x30000000, MODE_CREATE = 0x08000000, MODE_TRUNCATE = 0x04000000, MODE_APPEND = 0x02000000;
  final File mFile;
  final int mMode;
  final byte[] mData;
  /** the descriptor: made when first asked for a stored file or bytes; given for an Os descriptor */
  private a2w.jdk.FileDescriptor mFd;
  /** an Os descriptor (pipe, socket pair, dup): read and written through Os */
  private final boolean mOsBacked;
  private final ParcelFileDescriptor mWrapped;
  private boolean mClosed, mDetached;
  /** a reliable pair's shared status; mEnd: this side's index */
  private Channel mChannel;
  private int mEnd;
  private OnCloseListener mOnClose;
  private Handler mOnCloseHandler;

  ParcelFileDescriptor(File f, int mode, byte[] data) {
    mFile = f; mMode = mode; mData = data; mOsBacked = false; mWrapped = null;
  }
  private ParcelFileDescriptor(a2w.jdk.FileDescriptor fd) {
    mFd = fd;
    mOsBacked = true;
    mWrapped = null;
    mData = null;
    mFile = fd.path != null ? new File(fd.path) : null;
    int acc;
    try { acc = Os.fcntlInt(fd, OsConstants.F_GETFL, 0) & OsConstants.O_ACCMODE; } catch (ErrnoException e) { acc = OsConstants.O_RDWR; }
    mMode = acc == OsConstants.O_RDONLY ? MODE_READ_ONLY : acc == OsConstants.O_WRONLY ? MODE_WRITE_ONLY : MODE_READ_WRITE;
  }
  /** a descriptor that shares the wrapped one (closing either closes the descriptor) */
  public ParcelFileDescriptor(ParcelFileDescriptor wrapped) {
    mWrapped = wrapped;
    mFile = wrapped.mFile; mMode = wrapped.mMode; mData = wrapped.mData; mOsBacked = wrapped.mOsBacked;
  }

  // ---------------------------------------------------------------- opening

  public static ParcelFileDescriptor open(File file, int mode) throws FileNotFoundException {
    if ((mode & MODE_READ_WRITE) == 0) throw new IllegalArgumentException("Bad mode '" + mode + "' must be MODE_READ_ONLY, MODE_WRITE_ONLY, or MODE_READ_WRITE");
    if (file.isDirectory()) throw new FileNotFoundException(file.getPath() + ": open failed: EISDIR (Is a directory)");
    if ((mode & MODE_CREATE) == 0 && !file.exists()) throw new FileNotFoundException(file.getPath() + ": open failed: ENOENT (No such file or directory)");
    if ((mode & MODE_CREATE) != 0 && !file.exists()) { try { new FileOutputStream(file).close(); } catch (IOException e) { throw new FileNotFoundException(e.getMessage()); } }
    if ((mode & MODE_TRUNCATE) != 0) { try { new FileOutputStream(file).close(); } catch (IOException e) { throw new FileNotFoundException(e.getMessage()); } }
    return new ParcelFileDescriptor(file, mode, null);
  }
  /** a file whose listener hears when the descriptor is closed (on the handler's thread), and how */
  public static ParcelFileDescriptor open(File file, int mode, Handler handler, OnCloseListener listener) throws IOException {
    if (handler == null) throw new IllegalArgumentException("Handler must not be null");
    if (listener == null) throw new IllegalArgumentException("Listener must not be null");
    ParcelFileDescriptor pfd = open(file, mode);
    pfd.mOnClose = listener;
    pfd.mOnCloseHandler = handler;
    return pfd;
  }
  /** the descriptor's own copy whose listener hears when it is closed */
  public static ParcelFileDescriptor wrap(ParcelFileDescriptor pfd, Handler handler, OnCloseListener listener) throws IOException {
    if (handler == null) throw new IllegalArgumentException("Handler must not be null");
    if (listener == null) throw new IllegalArgumentException("Listener must not be null");
    ParcelFileDescriptor dup = pfd.dup();
    dup.mOnClose = listener;
    dup.mOnCloseHandler = handler;
    return dup;
  }
  /** @hide a descriptor for what the FileDescriptor names: an Os descriptor, a stored file, or bytes */
  public static ParcelFileDescriptor fromFileDescriptor(a2w.jdk.FileDescriptor fd) {
    if (fd.handle != null) return new ParcelFileDescriptor(fd);
    if (fd.path != null) return new ParcelFileDescriptor(new File(fd.path), MODE_READ_WRITE, null);
    return new ParcelFileDescriptor(new File(fd.apkEntry != null ? fd.apkEntry : "data"), MODE_READ_ONLY, fd.data != null ? fd.data : new byte[0]);
  }
  /** web: in-memory contents (an asset or resource handed out as a descriptor) */
  public static ParcelFileDescriptor fromData(byte[] data, String name) { return new ParcelFileDescriptor(new File(name == null ? "data" : name), MODE_READ_ONLY, data); }

  public static ParcelFileDescriptor dup(a2w.jdk.FileDescriptor orig) throws IOException {
    if (orig == null || !orig.valid()) throw new IOException("dup failed: EBADF (Bad file descriptor)");
    if (orig.data != null && orig.handle == null) return new ParcelFileDescriptor(new File(orig.apkEntry != null ? orig.apkEntry : "data"), MODE_READ_ONLY, orig.data);
    try {
      return new ParcelFileDescriptor(Os.dup(orig));
    } catch (ErrnoException e) {
      throw e.rethrowAsIOException();
    }
  }
  public ParcelFileDescriptor dup() throws IOException {
    if (mWrapped != null) return mWrapped.dup();
    if (mData != null) return new ParcelFileDescriptor(mFile, mMode, mData);
    return dup(getFileDescriptor());
  }
  /** a new descriptor for the number's (the number stays open) */
  public static ParcelFileDescriptor fromFd(int fd) throws IOException {
    a2w.jdk.FileDescriptor orig = Os.fdOf(fd);
    if (orig == null) throw new IOException("fromFd failed: EBADF (Bad file descriptor)");
    return dup(orig);
  }
  /** takes over the number's descriptor (closing this closes it) */
  public static ParcelFileDescriptor adoptFd(int fd) {
    a2w.jdk.FileDescriptor orig = Os.fdOf(fd);
    if (orig == null) {
      orig = new a2w.jdk.FileDescriptor();
      orig.fd = fd;
    }
    return new ParcelFileDescriptor(orig);
  }
  /** sockets here have no descriptors of their own: none (as when a socket has no file descriptor) */
  public static ParcelFileDescriptor fromSocket(a2w.jdk.net.Socket socket) { return null; }
  public static ParcelFileDescriptor fromDatagramSocket(a2w.jdk.net.DatagramSocket datagramSocket) { return null; }

  public static ParcelFileDescriptor[] createPipe() throws IOException {
    try {
      a2w.jdk.FileDescriptor[] fds = Os.pipe();
      return new ParcelFileDescriptor[] {new ParcelFileDescriptor(fds[0]), new ParcelFileDescriptor(fds[1])};
    } catch (ErrnoException e) {
      throw e.rethrowAsIOException();
    }
  }
  /** a pipe whose reader can learn whether the writer closed normally or with an error (checkError) */
  public static ParcelFileDescriptor[] createReliablePipe() throws IOException {
    return linked(createPipe());
  }
  public static ParcelFileDescriptor[] createSocketPair() throws IOException { return createSocketPair(OsConstants.SOCK_STREAM); }
  /** @hide */
  public static ParcelFileDescriptor[] createSocketPair(int type) throws IOException {
    try {
      a2w.jdk.FileDescriptor a = new a2w.jdk.FileDescriptor(), b = new a2w.jdk.FileDescriptor();
      Os.socketpair(OsConstants.AF_UNIX, type | OsConstants.SOCK_CLOEXEC, 0, a, b);
      return new ParcelFileDescriptor[] {new ParcelFileDescriptor(a), new ParcelFileDescriptor(b)};
    } catch (ErrnoException e) {
      throw e.rethrowAsIOException();
    }
  }
  public static ParcelFileDescriptor[] createReliableSocketPair() throws IOException { return createReliableSocketPair(OsConstants.SOCK_STREAM); }
  /** @hide */
  public static ParcelFileDescriptor[] createReliableSocketPair(int type) throws IOException {
    return linked(createSocketPair(type));
  }
  private static ParcelFileDescriptor[] linked(ParcelFileDescriptor[] pair) {
    Channel c = new Channel();
    for (int i = 0; i < 2; i++) { pair[i].mChannel = c; pair[i].mEnd = i; }
    return pair;
  }

  public static int parseMode(String mode) {
    switch (mode) {
      case "r": return MODE_READ_ONLY;
      case "w": case "wt": return MODE_WRITE_ONLY | MODE_CREATE | MODE_TRUNCATE;
      case "wa": return MODE_WRITE_ONLY | MODE_CREATE | MODE_APPEND;
      case "rw": return MODE_READ_WRITE | MODE_CREATE;
      case "rwt": return MODE_READ_WRITE | MODE_CREATE | MODE_TRUNCATE;
      default: throw new IllegalArgumentException("Bad mode: " + mode);
    }
  }

  // ---------------------------------------------------------------- the descriptor

  /** the descriptor (Os calls on a stored file's open it; closing this closes them) */
  public a2w.jdk.FileDescriptor getFileDescriptor() {
    if (mWrapped != null) return mWrapped.getFileDescriptor();
    if (mFd == null) {
      a2w.jdk.FileDescriptor fd = new a2w.jdk.FileDescriptor();
      if (mData != null) { fd.data = mData; fd.apkEntry = mFile.getPath(); } else fd.path = mFile.getAbsolutePath();
      mFd = fd;
    }
    return mFd;
  }
  /** the size of a stored file (or the bytes); -1 for a pipe or socket */
  public long getStatSize() {
    if (mWrapped != null) return mWrapped.getStatSize();
    if (mData != null) return mData.length;
    if (mOsBacked) {
      try {
        android.system.StructStat st = Os.fstat(mFd);
        return OsConstants.S_ISREG(st.st_mode) || OsConstants.S_ISLNK(st.st_mode) ? st.st_size : -1;
      } catch (ErrnoException e) {
        return -1;
      }
    }
    return mFile.length();
  }
  /** web: the file this descriptor names (null for a pipe or socket) */
  public File file() { return mFile; }
  public boolean writable() { return (mMode & MODE_WRITE_ONLY) != 0; }
  public int getFd() {
    if (mWrapped != null) return mWrapped.getFd();
    if (mClosed) throw new IllegalStateException("Already closed");
    try {
      return Os.fdNumber(getFileDescriptor());
    } catch (ErrnoException e) {
      return -1;   // bytes in the page (an APK entry) have no number
    }
  }
  /** the number, which stays open: this descriptor is closed (the other side hears it was detached) */
  public int detachFd() {
    if (mWrapped != null) return mWrapped.detachFd();
    if (mClosed) throw new IllegalStateException("Already closed");
    int fd = getFd();
    mDetached = true;
    finish(Channel.DETACHED, null);
    return fd;
  }

  // ---------------------------------------------------------------- streams

  /** web: a stream reading the descriptor (Os descriptors at their offset) */
  public java.io.InputStream openInput() throws FileNotFoundException {
    if (mWrapped != null) return mWrapped.openInput();
    if (mData != null) return new java.io.ByteArrayInputStream(mData);
    if (mOsBacked) return new OsInput(mFd);
    return new FileInputStream(mFile);
  }
  /** web: a stream writing the descriptor at its offset (a stored file through Os: what is not written stays, as on a device) */
  public java.io.OutputStream openOutput() throws FileNotFoundException {
    if (mWrapped != null) return mWrapped.openOutput();
    if (mData != null) throw new FileNotFoundException("read-only");
    a2w.jdk.FileDescriptor fd = getFileDescriptor();
    if (!mOsBacked && (mMode & MODE_APPEND) != 0) {
      try { Os.fcntlInt(fd, OsConstants.F_SETFL, OsConstants.O_APPEND); } catch (ErrnoException e) { throw new FileNotFoundException(e.getMessage()); }
    }
    return new OsOutput(fd);
  }
  /** @hide moves the descriptor's offset (AssetFileDescriptor's output at its start); -1 when it cannot */
  public long seekTo(long pos) {
    if (mWrapped != null) return mWrapped.seekTo(pos);
    if (mData != null) return -1;
    try { return Os.lseek(getFileDescriptor(), pos, OsConstants.SEEK_SET); } catch (ErrnoException e) { return -1; }
  }
  private static final class OsInput extends java.io.InputStream {
    private final a2w.jdk.FileDescriptor fd;
    OsInput(a2w.jdk.FileDescriptor fd) { this.fd = fd; }
    @Override public int read() throws IOException {
      byte[] b = new byte[1];
      return read(b, 0, 1) == 1 ? b[0] & 0xff : -1;
    }
    @Override public int read(byte[] b, int off, int len) throws IOException {
      if (len == 0) return 0;
      try {
        int n = Os.read(fd, b, off, len);
        return n == 0 ? -1 : n;
      } catch (ErrnoException e) {
        if (e.errno == OsConstants.EAGAIN) return -1;   // nothing more can arrive while the page's one thread reads
        throw e.rethrowAsIOException();
      }
    }
    @Override public int available() throws IOException {
      try { return Os.ioctlInt(fd, OsConstants.FIONREAD); } catch (ErrnoException e) { return 0; }
    }
  }
  private static final class OsOutput extends java.io.OutputStream {
    private final a2w.jdk.FileDescriptor fd;
    OsOutput(a2w.jdk.FileDescriptor fd) { this.fd = fd; }
    @Override public void write(int b) throws IOException { write(new byte[] {(byte) b}, 0, 1); }
    @Override public void write(byte[] b, int off, int len) throws IOException {
      try {
        while (len > 0) { int n = Os.write(fd, b, off, len); off += n; len -= n; }
      } catch (ErrnoException e) {
        throw e.rethrowAsIOException();
      }
    }
  }

  // ---------------------------------------------------------------- closing

  public void close() throws IOException {
    if (mWrapped != null) {
      try { mWrapped.close(); } finally { mClosed = true; }
      return;
    }
    finish(Channel.OK, null);
  }
  /** closes, telling the other side (a reliable pair's peer, or an OnCloseListener) of the error */
  public void closeWithError(String msg) throws IOException {
    if (mWrapped != null) { mWrapped.closeWithError(msg); mClosed = true; return; }
    if (mDetached) throw new IllegalStateException("Already detached");
    if (msg == null) throw new IllegalArgumentException("Message must not be null");
    finish(Channel.ERROR, msg);
  }
  private void finish(int status, String msg) {
    if (mClosed) return;
    mClosed = true;
    if (!mDetached && mFd != null && mFd.handle != null) libcore.io.IoUtils.closeQuietly(mFd);   // Os's descriptor (what it wrote is flushed)
    if (mChannel != null) { mChannel.status[mEnd] = status; mChannel.message[mEnd] = msg; }
    final OnCloseListener l = mOnClose;
    if (l != null) {
      mOnClose = null;
      final IOException e = Channel.asIOException(status, msg);
      if (mOnCloseHandler != null) mOnCloseHandler.post(() -> l.onClose(e)); else l.onClose(e);
    }
  }
  /** whether the other side's errors reach this one (a reliable pair, or a file opened with a listener) */
  public boolean canDetectErrors() {
    if (mWrapped != null) return mWrapped.canDetectErrors();
    return mChannel != null || mOnClose != null;
  }
  /** a reliable pair: the other side closed with an error, or detached */
  public void checkError() throws IOException {
    if (mWrapped != null) { mWrapped.checkError(); return; }
    if (mChannel == null) return;
    int other = 1 - mEnd;
    IOException e = Channel.asIOException(mChannel.status[other], mChannel.message[other]);
    if (e != null) throw e;
  }

  /** a reliable pair's ends' statuses (0 while open) */
  private static final class Channel {
    static final int OK = 1, ERROR = 2, DETACHED = 3;
    final int[] status = new int[2];
    final String[] message = new String[2];
    static IOException asIOException(int status, String msg) {
      switch (status) {
        case ERROR: return new IOException("Remote error: " + msg);
        case DETACHED: return new FileDescriptorDetachedException();
        default: return null;
      }
    }
  }

  /** the other side detached its descriptor */
  public static class FileDescriptorDetachedException extends IOException {
    private static final long serialVersionUID = 0xDe7ac4edFdL;
    public FileDescriptorDetachedException() { super("Remote side is detached"); }
  }

  /** what a ParcelFileDescriptor's owner hears when it is closed */
  public interface OnCloseListener {
    /** e: null for a normal close, else the error the other side closed with */
    void onClose(IOException e);
  }

  // ---------------------------------------------------------------- parcels

  public int describeContents() { return mWrapped != null ? mWrapped.describeContents() : Parcelable.CONTENTS_FILE_DESCRIPTOR; }
  /** the reader gets its own descriptor (closing this one, for a return value) */
  public void writeToParcel(Parcel out, int flags) {
    if (mWrapped != null) { mWrapped.writeToParcel(out, flags); return; }
    try {
      out.writeParcelFileDescriptor(dup());
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
    if ((flags & Parcelable.PARCELABLE_WRITE_RETURN_VALUE) != 0 && !mClosed) finish(Channel.OK, null);
  }
  public static final Parcelable.Creator<ParcelFileDescriptor> CREATOR = new Parcelable.Creator<ParcelFileDescriptor>() {
    public ParcelFileDescriptor createFromParcel(Parcel in) { return in.readFileDescriptor(); }
    public ParcelFileDescriptor[] newArray(int size) { return new ParcelFileDescriptor[size]; }
  };
  @Override public String toString() {
    return "{ParcelFileDescriptor: " + (mFile != null ? mFile : "fd " + (mFd != null ? mFd.fd : -1)) + "}";
  }

  // ---------------------------------------------------------------- the streams that close the descriptor

  /** reads the descriptor; closing the stream closes it */
  public static class AutoCloseInputStream extends a2w.jdk.FileInputStream {
    private final ParcelFileDescriptor mPfd;
    private final java.io.InputStream in;
    public AutoCloseInputStream(ParcelFileDescriptor pfd) {
      super(pfd.getFileDescriptor(), true);
      mPfd = pfd;
      java.io.InputStream s;
      try { s = pfd.openInput(); } catch (FileNotFoundException e) { s = new java.io.ByteArrayInputStream(new byte[0]); }
      in = s;
    }
    @Override public int read() throws IOException { return in.read(); }
    @Override public int read(byte[] b) throws IOException { return in.read(b, 0, b.length); }
    @Override public int read(byte[] b, int off, int len) throws IOException { return in.read(b, off, len); }
    @Override public int available() throws IOException { return in.available(); }
    @Override public long skip(long n) throws IOException { return in.skip(n); }
    @Override public boolean markSupported() { return in.markSupported(); }
    @Override public synchronized void mark(int readlimit) { in.mark(readlimit); }
    @Override public synchronized void reset() throws IOException { in.reset(); }
    @Override public void close() throws IOException {
      try { in.close(); if (mChannel != null) mChannel.close(); } finally { mPfd.close(); }
    }
    private a2w.jdk.nio.channels.FileChannel mChannel;
    /** a read-only channel on the descriptor (at its offset) */
    @Override public a2w.jdk.nio.channels.FileChannel getChannel() {
      if (mChannel == null) {
        mChannel = new a2w.jdk.nio.channels.FileChannelImpl(a2w.jdk.nio.channels.FileChannelImpl.osStore(mPfd.getFileDescriptor(), this), true, false, false, null);
      }
      return mChannel;
    }
  }
  /** what an AutoCloseOutputStream's FileOutputStream half opens (its writes go to the descriptor) */
  private static File placeholder() {
    File f = new File("/data/local/tmp/.a2w-descriptor-stream");
    f.getParentFile().mkdirs();
    return f;
  }
  private static File placeholderOrThrow() {
    try { return placeholder(); } catch (RuntimeException e) { return new File("/data/local/tmp/.a2w-descriptor-stream"); }
  }
  /** writes the descriptor; closing the stream closes it */
  public static class AutoCloseOutputStream extends FileOutputStream {
    private final ParcelFileDescriptor mPfd;
    private final java.io.OutputStream out;
    public AutoCloseOutputStream(ParcelFileDescriptor pfd) throws FileNotFoundException {
      super(placeholderOrThrow(), true);
      mPfd = pfd;
      java.io.OutputStream s;
      try { s = pfd.openOutput(); } catch (FileNotFoundException e) { s = new java.io.ByteArrayOutputStream(); }
      out = s;
    }
    @Override public void write(int b) throws IOException { out.write(b); }
    @Override public void write(byte[] b) throws IOException { out.write(b, 0, b.length); }
    @Override public void write(byte[] b, int off, int len) throws IOException { out.write(b, off, len); }
    @Override public void flush() throws IOException { out.flush(); }
    @Override public void close() throws IOException {
      try { out.close(); super.close(); } finally { mPfd.close(); }
    }
    /** (hidden) the descriptor written: what fsync syncs */
    public ParcelFileDescriptor a2w$pfd() { return mPfd; }
  }
}
