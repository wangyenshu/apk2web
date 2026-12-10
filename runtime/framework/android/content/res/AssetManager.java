package android.content.res;

import a2w.Host;
import a2w.jdk.FileDescriptor;
import a2w.jdk.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;

/** Reads assets/ and res/ straight from the APK the page loaded. */
public final class AssetManager {
  public static final int ACCESS_UNKNOWN = 0, ACCESS_RANDOM = 1, ACCESS_STREAMING = 2, ACCESS_BUFFER = 3;
  static final AssetManager INSTANCE = new AssetManager();
  AssetManager() {}

  public byte[] readAsset(String name) { return Host.apkRead("assets/" + strip(name)); }
  public byte[] readEntry(String name) { return Host.apkRead(name); }
  static String strip(String n) { while (n.startsWith("/")) n = n.substring(1); if (n.startsWith("./")) n = n.substring(2); return n; }

  public InputStream open(String name) throws IOException { return open(name, ACCESS_STREAMING); }
  public InputStream open(String name, int mode) throws IOException {
    byte[] d = readAsset(name);
    if (d == null) throw new FileNotFoundException(name);
    return new AssetInputStream(d);
  }

  /** An asset's stream (what open returns): the entry's bytes, markable anywhere. */
  public final class AssetInputStream extends InputStream {
    private byte[] mData;
    private int mPos, mMark;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public AssetInputStream(a2w.Hidden hidden) { mData = new byte[0]; }
    AssetInputStream(byte[] data) { mData = data; }
    private void ensureOpen() throws IOException { if (mData == null) throw new IOException("Stream closed"); }
    /** @hide */
    public final int getAssetInt() { throw new UnsupportedOperationException(); }
    /** @hide */
    public final long getNativeAsset() { return 0; }
    @Override public final int read() throws IOException {
      ensureOpen();
      return mPos < mData.length ? mData[mPos++] & 0xff : -1;
    }
    @Override public final int read(byte[] b) throws IOException { return read(b, 0, b.length); }
    @Override public final int read(byte[] b, int off, int len) throws IOException {
      ensureOpen();
      if (off < 0 || len < 0 || off + len > b.length) throw new IndexOutOfBoundsException();
      if (len == 0) return 0;
      if (mPos >= mData.length) return -1;
      int n = Math.min(len, mData.length - mPos);
      System.arraycopy(mData, mPos, b, off, n);
      mPos += n;
      return n;
    }
    @Override public final long skip(long n) throws IOException {
      ensureOpen();
      long k = Math.max(0, Math.min(n, mData.length - mPos));
      mPos += (int) k;
      return k;
    }
    @Override public final int available() throws IOException {
      ensureOpen();
      return mData.length - mPos;
    }
    @Override public final boolean markSupported() { return true; }
    @Override public final void mark(int readlimit) { mMark = mPos; }
    @Override public final void reset() throws IOException {
      ensureOpen();
      mPos = mMark;
    }
    @Override public final void close() throws IOException { mData = null; }
    @Override protected void finalize() throws Throwable { close(); }
  }
  public AssetFileDescriptor openFd(String name) throws IOException {
    String e = "assets/" + strip(name);
    return fd(e, name);
  }
  public AssetFileDescriptor openNonAssetFd(String name) throws IOException { return openNonAssetFd(0, name); }
  public AssetFileDescriptor openNonAssetFd(int cookie, String name) throws IOException { return fd(strip(name), name); }
  private AssetFileDescriptor fd(String entry, String name) throws IOException {
    byte[] d = Host.apkRead(entry);
    if (d == null) throw new FileNotFoundException(name);
    FileDescriptor f = new FileDescriptor();
    f.apkEntry = entry;
    f.data = d;
    return new AssetFileDescriptor(f, 0, d.length);
  }
  public InputStream openNonAsset(String name) throws IOException { return openNonAsset(0, name, ACCESS_STREAMING); }
  public InputStream openNonAsset(int cookie, String name, int mode) throws IOException {
    byte[] d = Host.apkRead(strip(name));
    if (d == null) throw new FileNotFoundException(name);
    return new FileInputStream(d, 0, d.length);
  }
  public String[] list(String path) throws IOException {
    String p = strip(path);
    String s = Host.apkList("assets/" + (p.isEmpty() ? "" : p + "/"));
    return s.isEmpty() ? new String[0] : s.split("\n");
  }
  /** a compiled XML file of the APK (AndroidManifest.xml, res/xml/...) */
  public XmlResourceParser openXmlResourceParser(String fileName) throws IOException { return openXmlResourceParser(0, fileName); }
  public XmlResourceParser openXmlResourceParser(int cookie, String fileName) throws IOException {
    byte[] d = Host.apkRead(strip(fileName));
    if (d == null) throw new FileNotFoundException("Asset XML file: " + fileName);
    return new a2w.ApkXmlParser(a2w.ApkArchive.parseXml(d));
  }
  public final String[] getLocales() { return new String[] {"en"}; }
  public void close() {}
}
