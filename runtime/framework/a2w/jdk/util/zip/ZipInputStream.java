package a2w.jdk.util.zip;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.PushbackInputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.zip.CRC32;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;
import java.util.zip.InflaterInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;

/**
 * java.util.zip.ZipInputStream, written for the runtime: TeaVM's cannot decode names in another charset and kept
 * its inflater's end-of-stream state from one entry to the next only through members of its own package. Each
 * local header gives the next entry (its name in the charset given, or UTF-8 where its flag says so, checked by the
 * ZipPathValidator callback); deflated data is inflated until the inflater's end, whatever follows it is pushed back,
 * and a data descriptor after it gives the sizes and CRC, all checked as the JDK does. As on Android, an entry of
 * either method may have a data descriptor, and available() is 0 once the entry's last byte has been read. App
 * code's ZipInputStream is this class.
 */
public class ZipInputStream extends InflaterInputStream {
  public static final long LOCSIG = ZipFile.LOCSIG, EXTSIG = ZipFile.EXTSIG, CENSIG = ZipFile.CENSIG, ENDSIG = ZipFile.ENDSIG;
  public static final int LOCHDR = 30, EXTHDR = 16, CENHDR = 46, ENDHDR = 22;
  public static final int LOCVER = 4, LOCFLG = 6, LOCHOW = 8, LOCTIM = 10, LOCCRC = 14, LOCSIZ = 18, LOCLEN = 22, LOCNAM = 26, LOCEXT = 28;
  public static final int EXTCRC = 4, EXTSIZ = 8, EXTLEN = 12;
  public static final int CENVEM = 4, CENVER = 6, CENFLG = 8, CENHOW = 10, CENTIM = 12, CENCRC = 16, CENSIZ = 20, CENLEN = 24,
      CENNAM = 28, CENEXT = 30, CENCOM = 32, CENDSK = 34, CENATT = 36, CENATX = 38, CENOFF = 42;
  public static final int ENDSUB = 8, ENDTOT = 10, ENDSIZ = 12, ENDOFF = 16, ENDCOM = 20;

  private final Charset charset;
  private final CRC32 crc = new CRC32();
  private final byte[] tmp = new byte[512];
  private ZipEntry entry;
  private int flag;
  private long remaining;
  private boolean entryEOF, streamClosed, inflaterDone;

  public ZipInputStream(InputStream in) { this(in, StandardCharsets.UTF_8); }

  public ZipInputStream(InputStream in, Charset charset) {
    super(new PushbackInputStream(nonNull(in), 512), new Inflater(true), 512);
    if (charset == null) throw new NullPointerException("charset is null");
    this.charset = charset;
  }

  private static InputStream nonNull(InputStream in) {
    if (in == null) throw new NullPointerException("in is null");
    return in;
  }

  private void ensureOpen() throws IOException {
    if (streamClosed) throw new IOException("Stream closed");
  }

  public ZipEntry getNextEntry() throws IOException {
    ensureOpen();
    if (entry != null) closeEntry();
    crc.reset();
    inf.reset();
    inflaterDone = false;
    entry = readLOC();
    if (entry == null) return null;
    int method = entry.getMethod();
    remaining = (method == ZipEntry.STORED || method == ZipEntry.DEFLATED) ? entry.getSize() : -1;
    entryEOF = false;
    return entry;
  }

  public void closeEntry() throws IOException {
    ensureOpen();
    while (read(tmp, 0, tmp.length) != -1) { }
    entryEOF = true;
  }

  @Override public int available() throws IOException {
    ensureOpen();
    return entryEOF || (entry != null && remaining == 0) ? 0 : 1;
  }

  @Override public int read() throws IOException {
    byte[] b = new byte[1];
    return read(b, 0, 1) == 1 ? b[0] & 0xff : -1;
  }

  @Override public int read(byte[] b, int off, int len) throws IOException {
    ensureOpen();
    java.util.Objects.checkFromIndexSize(off, len, b.length);
    if (len == 0) return 0;
    if (entry == null) return -1;
    if (entry.getMethod() == ZipEntry.DEFLATED) {
      int n = inflate(b, off, len);
      if (n == -1) {
        readEnd(entry);
        entryEOF = true;
        entry = null;
        return -1;
      }
      crc.update(b, off, n);
      remaining -= n;
      return n;
    }
    if (remaining <= 0) {
      if ((flag & 8) == 8 && remaining == 0) readEnd(entry);
      entryEOF = true;
      entry = null;
      return -1;
    }
    if (len > remaining) len = (int) remaining;
    int n = in.read(b, off, len);
    if (n == -1) throw new ZipException("unexpected EOF");
    crc.update(b, off, n);
    remaining -= n;
    if (remaining == 0 && (flag & 8) == 0 && entry.getCrc() != crc.getValue()) {
      throw new ZipException("invalid entry CRC (expected 0x" + Long.toHexString(entry.getCrc()) + " but got 0x"
          + Long.toHexString(crc.getValue()) + ")");
    }
    return n;
  }

  /** inflated bytes of the entry, or -1 at the end of its deflated data */
  private int inflate(byte[] b, int off, int len) throws IOException {
    if (inflaterDone) return -1;
    while (true) {
      if (inf.finished() || inf.needsDictionary()) {
        inflaterDone = true;
        return -1;
      }
      // (input first: TeaVM's inflater refuses to run before it has been given any)
      if (inf.needsInput()) fill();
      int n;
      try {
        n = inf.inflate(b, off, len);
      } catch (DataFormatException e) {
        String m = e.getMessage();
        throw new ZipException(m != null ? m : "Invalid ZLIB data format");
      }
      if (n > 0) return n;
    }
  }

  @Override protected void fill() throws IOException {
    ensureOpen();
    len = in.read(buf, 0, buf.length);
    if (len == -1) throw new EOFException("Unexpected end of ZLIB input stream");
    inf.setInput(buf, 0, len);
  }

  @Override public long skip(long n) throws IOException {
    if (n < 0) throw new IllegalArgumentException("negative skip length");
    ensureOpen();
    long total = 0;
    while (total < n) {
      int k = read(tmp, 0, (int) Math.min(n - total, tmp.length));
      if (k == -1) {
        entryEOF = true;
        break;
      }
      total += k;
    }
    return total;
  }

  @Override public void close() throws IOException {
    if (streamClosed) return;
    streamClosed = true;
    inf.end();
    in.close();
  }

  // the InputStream methods the JDK's class overrides, here through this class's read
  public byte[] readAllBytes() throws IOException {
    java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
    transferTo(o);
    return o.toByteArray();
  }
  public byte[] readNBytes(int n) throws IOException {
    if (n < 0) throw new IllegalArgumentException("len < 0");
    java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
    byte[] b = new byte[Math.min(n, 8192)];
    int left = n;
    while (left > 0) {
      int k = read(b, 0, Math.min(left, b.length));
      if (k == -1) break;
      o.write(b, 0, k);
      left -= k;
    }
    return o.toByteArray();
  }
  public int readNBytes(byte[] b, int off, int len) throws IOException {
    java.util.Objects.checkFromIndexSize(off, len, b.length);
    int n = 0;
    while (n < len) {
      int k = read(b, off + n, len - n);
      if (k == -1) break;
      n += k;
    }
    return n;
  }
  public void skipNBytes(long n) throws IOException {
    while (n > 0) {
      long k = skip(n);
      if (k > 0) {
        n -= k;
      } else if (read() == -1) {
        throw new EOFException();
      } else {
        n--;
      }
    }
  }
  public long transferTo(java.io.OutputStream out) throws IOException {
    java.util.Objects.requireNonNull(out, "out");
    long total = 0;
    byte[] b = new byte[8192];
    for (int k; (k = read(b, 0, b.length)) != -1; ) {
      out.write(b, 0, k);
      total += k;
    }
    return total;
  }

  protected ZipEntry createZipEntry(String name) { return new ZipEntry(name); }

  private void readFully(byte[] b, int off, int len) throws IOException {
    while (len > 0) {
      int n = in.read(b, off, len);
      if (n == -1) throw new EOFException();
      off += n;
      len -= n;
    }
  }

  private ZipEntry readLOC() throws IOException {
    try {
      readFully(tmp, 0, LOCHDR);
    } catch (EOFException e) {
      return null;
    }
    if (ZipFile.u32(tmp, 0) != LOCSIG) return null;
    flag = ZipFile.u16(tmp, LOCFLG);
    int nlen = ZipFile.u16(tmp, LOCNAM);
    byte[] nb = new byte[nlen];
    readFully(nb, 0, nlen);
    String name = new String(nb, (flag & ZipFile.EFS) != 0 ? StandardCharsets.UTF_8 : charset);
    ZipEntry e = createZipEntry(name);
    if ((flag & 1) == 1) throw new ZipException("encrypted ZIP entry not supported");
    dalvik.system.ZipPathValidator.getInstance().onZipEntryAccess(name);
    int method = ZipFile.u16(tmp, LOCHOW);
    if (method != ZipEntry.STORED && method != ZipEntry.DEFLATED) throw new ZipException("invalid compression method");
    e.setMethod(method);
    int dostime = (int) ZipFile.u32(tmp, LOCTIM);
    if (dostime != 0) e.setTime(ZipFile.javaTime(dostime));
    long csize = -1, size = -1;
    if ((flag & 8) == 0) {
      e.setCrc(ZipFile.u32(tmp, LOCCRC));
      csize = ZipFile.u32(tmp, LOCSIZ);
      size = ZipFile.u32(tmp, LOCLEN);
    }
    int elen = ZipFile.u16(tmp, LOCEXT);
    if (elen > 0) {
      byte[] extra = new byte[elen];
      readFully(extra, 0, elen);
      e.setExtra(extra);
      // the Zip64 extended information field's sizes, for the header's 0xffffffff
      for (int i = 0; i + 4 <= elen; ) {
        int tag = ZipFile.u16(extra, i), sz = ZipFile.u16(extra, i + 2);
        if (tag == 0x0001 && i + 4 + sz <= elen) {
          int q = i + 4;
          if (size == 0xffffffffL && q + 8 <= i + 4 + sz) { size = ZipFile.u64(extra, q); q += 8; }
          if (csize == 0xffffffffL && q + 8 <= i + 4 + sz) { csize = ZipFile.u64(extra, q); }
          break;
        }
        i += 4 + sz;
      }
    }
    if (size >= 0 && size <= 0xffffffffL) e.setSize(size);
    if (csize >= 0 && csize <= 0xffffffffL) e.setCompressedSize(csize);
    return e;
  }

  /** after the entry's data: the unread input pushed back, the data descriptor read, sizes and CRC checked */
  private void readEnd(ZipEntry e) throws IOException {
    long written = -1, read = -1;
    if (e.getMethod() == ZipEntry.DEFLATED) {
      int n = inf.getRemaining();
      if (n > 0) ((PushbackInputStream) in).unread(buf, len - n, n);
      written = inf.getBytesWritten();
      read = inf.getBytesRead();
    }
    long crcValue = e.getCrc(), csize = e.getCompressedSize(), size = e.getSize();
    if ((flag & 8) == 8) {
      boolean zip64 = written > 0xffffffffL || read > 0xffffffffL;
      int hdr = zip64 ? 24 : EXTHDR;
      readFully(tmp, 0, hdr);
      long sig = ZipFile.u32(tmp, 0);
      int o = 4;
      if (sig != EXTSIG) {
        // (no signature: the descriptor starts with the CRC)
        o = 0;
        ((PushbackInputStream) in).unread(tmp, hdr - 4, 4);
      }
      crcValue = ZipFile.u32(tmp, o);
      csize = zip64 ? ZipFile.u64(tmp, o + 4) : ZipFile.u32(tmp, o + 4);
      size = zip64 ? ZipFile.u64(tmp, o + 12) : ZipFile.u32(tmp, o + 8);
      e.setCrc(crcValue);
      if (size <= 0xffffffffL) e.setSize(size);
      if (csize <= 0xffffffffL) e.setCompressedSize(csize);
    }
    if (written >= 0) {
      if (size != written) throw new ZipException("invalid entry size (expected " + size + " but got " + written + " bytes)");
      if (csize != read) throw new ZipException("invalid entry compressed size (expected " + csize + " but got " + read + " bytes)");
    }
    if (crcValue != crc.getValue()) {
      throw new ZipException("invalid entry CRC (expected 0x" + Long.toHexString(crcValue) + " but got 0x" + Long.toHexString(crc.getValue()) + ")");
    }
  }
}
