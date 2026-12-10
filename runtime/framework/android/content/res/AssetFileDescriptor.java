package android.content.res;

import a2w.jdk.FileDescriptor;
import android.os.Bundle;
import android.os.Parcel;
import android.os.ParcelFileDescriptor;
import android.os.Parcelable;
import java.io.Closeable;
import java.io.IOException;

/**
 * A part of a descriptor (from a start offset, of a length or to its end): an APK entry's bytes, a provider's file, a
 * pipe. Its streams read and write that part and close the descriptor when closed (as AOSP's AssetFileDescriptor).
 */
public class AssetFileDescriptor implements Parcelable, Closeable {
  public static final long UNKNOWN_LENGTH = -1;
  private final ParcelFileDescriptor mFd;
  private final long mStartOffset;
  private final long mLength;
  private final Bundle mExtras;

  public AssetFileDescriptor(ParcelFileDescriptor fd, long startOffset, long length) { this(fd, startOffset, length, null); }
  public AssetFileDescriptor(ParcelFileDescriptor fd, long startOffset, long length, Bundle extras) {
    if (fd == null) throw new IllegalArgumentException("fd must not be null");
    if (length < 0 && startOffset != 0) throw new IllegalArgumentException("startOffset must be 0 when using UNKNOWN_LENGTH");
    mFd = fd;
    mStartOffset = startOffset;
    mLength = length;
    mExtras = extras;
  }
  /** web: an APK entry's bytes (AssetManager.openFd) or a stored file's descriptor */
  public AssetFileDescriptor(FileDescriptor fd, long startOffset, long length) {
    this(fd.data != null ? ParcelFileDescriptor.fromData(fd.data, fd.apkEntry) : ParcelFileDescriptor.fromFileDescriptor(fd), startOffset, length, null);
  }
  AssetFileDescriptor(Parcel src) {
    mFd = ParcelFileDescriptor.CREATOR.createFromParcel(src);
    mStartOffset = src.readLong();
    mLength = src.readLong();
    mExtras = src.readInt() != 0 ? src.readBundle() : null;
  }

  public ParcelFileDescriptor getParcelFileDescriptor() { return mFd; }
  public FileDescriptor getFileDescriptor() { return mFd.getFileDescriptor(); }
  public long getStartOffset() { return mStartOffset; }
  public Bundle getExtras() { return mExtras; }
  /** the declared length, else the descriptor's size (UNKNOWN_LENGTH for a pipe) */
  public long getLength() {
    if (mLength >= 0) return mLength;
    long len = mFd.getStatSize();
    return len >= 0 ? len : UNKNOWN_LENGTH;
  }
  public long getDeclaredLength() { return mLength; }
  @Override public void close() throws IOException { mFd.close(); }

  public a2w.jdk.FileInputStream createInputStream() throws IOException {
    if (mLength < 0) return new ParcelFileDescriptor.AutoCloseInputStream(mFd);
    return new AutoCloseInputStream(this);
  }
  public java.io.FileOutputStream createOutputStream() throws IOException {
    if (mLength < 0) return new ParcelFileDescriptor.AutoCloseOutputStream(mFd);
    return new AutoCloseOutputStream(this);
  }

  /** web: the entry's name in the APK, or the file's path */
  public String name() {
    FileDescriptor fd = mFd.getFileDescriptor();
    return fd.apkEntry != null ? fd.apkEntry : fd.path;
  }
  @Override public String toString() { return "{AssetFileDescriptor: " + mFd + " start=" + mStartOffset + " len=" + mLength + "}"; }

  @Override public int describeContents() { return mFd.describeContents(); }
  @Override public void writeToParcel(Parcel out, int flags) {
    mFd.writeToParcel(out, flags);
    out.writeLong(mStartOffset);
    out.writeLong(mLength);
    if (mExtras != null) {
      out.writeInt(1);
      out.writeBundle(mExtras);
    } else {
      out.writeInt(0);
    }
  }
  public static final Parcelable.Creator<AssetFileDescriptor> CREATOR = new Parcelable.Creator<AssetFileDescriptor>() {
    public AssetFileDescriptor createFromParcel(Parcel in) { return new AssetFileDescriptor(in); }
    public AssetFileDescriptor[] newArray(int size) { return new AssetFileDescriptor[size]; }
  };

  /** reads the descriptor's part (from the start offset, the length); closing it closes the descriptor */
  public static class AutoCloseInputStream extends ParcelFileDescriptor.AutoCloseInputStream {
    private long mRemaining;
    public AutoCloseInputStream(AssetFileDescriptor fd) throws IOException {
      super(fd.getParcelFileDescriptor());
      long skip = fd.getStartOffset();
      while (skip > 0) {
        long n = super.skip(skip);
        if (n <= 0) break;
        skip -= n;
      }
      mRemaining = fd.getLength();
    }
    @Override public int available() throws IOException {
      return mRemaining >= 0 ? (mRemaining < 0x7fffffff ? (int) mRemaining : 0x7fffffff) : super.available();
    }
    @Override public int read() throws IOException {
      byte[] buffer = new byte[1];
      int result = read(buffer, 0, 1);
      return result == -1 ? -1 : buffer[0] & 0xff;
    }
    @Override public int read(byte[] buffer, int offset, int count) throws IOException {
      if (mRemaining >= 0) {
        if (mRemaining == 0) return -1;
        if (count > mRemaining) count = (int) mRemaining;
        int res = super.read(buffer, offset, count);
        if (res >= 0) mRemaining -= res;
        return res;
      }
      return super.read(buffer, offset, count);
    }
    @Override public int read(byte[] buffer) throws IOException { return read(buffer, 0, buffer.length); }
    @Override public long skip(long count) throws IOException {
      if (mRemaining >= 0) {
        if (mRemaining == 0) return -1;
        if (count > mRemaining) count = mRemaining;
        long res = super.skip(count);
        if (res >= 0) mRemaining -= res;
        return res;
      }
      return super.skip(count);
    }
    @Override public void mark(int readlimit) {
      if (mRemaining >= 0) return;   // not supported for a part
      super.mark(readlimit);
    }
    @Override public boolean markSupported() { return mRemaining < 0 && super.markSupported(); }
    @Override public synchronized void reset() throws IOException {
      if (mRemaining >= 0) return;
      super.reset();
    }
    @Override public void close() throws IOException { super.close(); }
  }

  /** writes the descriptor's part (from the start offset, at most the length); closing it closes the descriptor */
  public static class AutoCloseOutputStream extends ParcelFileDescriptor.AutoCloseOutputStream {
    private long mRemaining;
    public AutoCloseOutputStream(AssetFileDescriptor fd) throws IOException {
      super(fd.getParcelFileDescriptor());
      if (fd.getParcelFileDescriptor().seekTo(fd.getStartOffset()) < 0) throw new IOException("Unable to seek");
      mRemaining = (int) fd.getLength();
    }
    @Override public void write(byte[] buffer, int offset, int count) throws IOException {
      if (mRemaining >= 0) {
        if (mRemaining == 0) return;
        if (count > mRemaining) count = (int) mRemaining;
        super.write(buffer, offset, count);
        mRemaining -= count;
        return;
      }
      super.write(buffer, offset, count);
    }
    @Override public void write(byte[] buffer) throws IOException { write(buffer, 0, buffer.length); }
    @Override public void write(int oneByte) throws IOException {
      if (mRemaining >= 0) {
        if (mRemaining == 0) return;
        super.write(oneByte);
        mRemaining--;
        return;
      }
      super.write(oneByte);
    }
  }
}
