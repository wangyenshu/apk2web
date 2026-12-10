package a2w.jdk.util.zip;

import a2w.jdk.io.RandomAccessFile;
import java.io.Closeable;
import java.io.EOFException;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.stream.Stream;
import java.util.zip.Inflater;
import java.util.zip.InflaterInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;

/**
 * java.util.zip.ZipFile, written for the runtime (TeaVM's inflated an entry without the extra byte its inflater
 * needs at the end of some deflate streams, so reading such an entry failed with EOFException). The central
 * directory (Zip64 too) is read when the file opens: names in the charset given, or UTF-8 where an entry's flag says
 * so; as on Android, duplicate names and names with a NUL byte are refused, and each name goes to the
 * ZipPathValidator callback.
 * Entries are java.util.zip.ZipEntry objects made fresh for each lookup. App code's ZipFile is this class.
 */
public class ZipFile implements Closeable {
  public static final int OPEN_READ = 0x1;
  public static final int OPEN_DELETE = 0x4;

  // java.util.zip.ZipConstants (not public: its constants are, through the classes that implement it)
  public static final long LOCSIG = 0x04034b50L, EXTSIG = 0x08074b50L, CENSIG = 0x02014b50L, ENDSIG = 0x06054b50L;
  public static final int LOCHDR = 30, EXTHDR = 16, CENHDR = 46, ENDHDR = 22;
  public static final int LOCVER = 4, LOCFLG = 6, LOCHOW = 8, LOCTIM = 10, LOCCRC = 14, LOCSIZ = 18, LOCLEN = 22, LOCNAM = 26, LOCEXT = 28;
  public static final int EXTCRC = 4, EXTSIZ = 8, EXTLEN = 12;
  public static final int CENVEM = 4, CENVER = 6, CENFLG = 8, CENHOW = 10, CENTIM = 12, CENCRC = 16, CENSIZ = 20, CENLEN = 24,
      CENNAM = 28, CENEXT = 30, CENCOM = 32, CENDSK = 34, CENATT = 36, CENATX = 38, CENOFF = 42;
  public static final int ENDSUB = 8, ENDTOT = 10, ENDSIZ = 12, ENDOFF = 16, ENDCOM = 20;

  static final int EFS = 0x800;   // the general purpose flag for UTF-8 names and comments

  /** (not API) an entry of the central directory */
  static final class Rec {
    String name;
    int flag, method, dostime;
    long crc, csize, size, loc;
    byte[] extra;
    String comment;
  }

  private final String name;
  private final RandomAccessFile raf;
  private final Charset charset;
  private final List<Rec> recs = new ArrayList<>();
  private final HashMap<String, Rec> byName = new HashMap<>();
  private String comment;
  private final Set<InputStream> streams = Collections.newSetFromMap(new IdentityHashMap<>());
  private volatile boolean closed;

  public ZipFile(String name) throws IOException { this(new File(name), OPEN_READ); }
  public ZipFile(File file, int mode) throws IOException { this(file, mode, StandardCharsets.UTF_8); }
  public ZipFile(File file) throws ZipException, IOException { this(file, OPEN_READ); }
  public ZipFile(String name, Charset charset) throws IOException { this(new File(name), OPEN_READ, charset); }
  public ZipFile(File file, Charset charset) throws IOException { this(file, OPEN_READ, charset); }

  public ZipFile(File file, int mode, Charset charset) throws IOException {
    if ((mode & OPEN_READ) == 0 || (mode & ~(OPEN_READ | OPEN_DELETE)) != 0) {
      throw new IllegalArgumentException("Illegal mode: 0x" + Integer.toHexString(mode));
    }
    if (charset == null) throw new NullPointerException("charset is null");
    this.name = file.getPath();
    this.charset = charset;
    raf = new RandomAccessFile(file, "r");
    try {
      readCentralDirectory();
    } catch (IOException | RuntimeException e) {
      raf.close();
      throw e;
    }
    // (the file's bytes were read when it opened: deleting it leaves them readable here)
    if ((mode & OPEN_DELETE) != 0) file.delete();
  }

  private byte[] read(long pos, int len) throws IOException {
    byte[] b = new byte[len];
    synchronized (raf) {
      raf.seek(pos);
      raf.readFully(b);
    }
    return b;
  }

  static int u16(byte[] b, int o) { return (b[o] & 0xff) | (b[o + 1] & 0xff) << 8; }
  static long u32(byte[] b, int o) { return (u16(b, o) | (long) u16(b, o + 2) << 16) & 0xffffffffL; }
  static long u64(byte[] b, int o) { return u32(b, o) | u32(b, o + 4) << 32; }

  private String decode(byte[] b, int off, int len, boolean utf8) throws ZipException {
    try {
      return (utf8 ? StandardCharsets.UTF_8 : charset).newDecoder().onMalformedInput(CodingErrorAction.REPORT)
          .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(b, off, len)).toString();
    } catch (CharacterCodingException e) {
      throw new ZipException("invalid CEN header (bad entry name)");
    }
  }

  private void readCentralDirectory() throws IOException {
    long len = raf.length();
    if (len == 0) throw new ZipException("zip file is empty");
    int tailLen = (int) Math.min(len, ENDHDR + 0xffff);
    byte[] tail = read(len - tailLen, tailLen);
    int end = -1;
    for (int i = tailLen - ENDHDR; i >= 0; i--) {
      if (u32(tail, i) == ENDSIG && i + ENDHDR + u16(tail, i + ENDCOM) <= tailLen) { end = i; break; }
    }
    if (end < 0) throw new ZipException("zip END header not found");
    long endPos = len - tailLen + end;
    long total = u16(tail, end + ENDTOT), cenSize = u32(tail, end + ENDSIZ), cenOff = u32(tail, end + ENDOFF);
    int comLen = u16(tail, end + ENDCOM);
    if (comLen > 0) comment = decode(tail, end + ENDHDR, comLen, false);
    // Zip64: the locator just before the END header points at the Zip64 END record
    if ((total == 0xffff || cenSize == 0xffffffffL || cenOff == 0xffffffffL) && endPos >= 20) {
      byte[] locator = read(endPos - 20, 20);
      if (u32(locator, 0) == 0x07064b50L) {
        long z64 = u64(locator, 8);
        byte[] rec = read(z64, 56);
        if (u32(rec, 0) != 0x06064b50L) throw new ZipException("invalid zip64 END header");
        total = u64(rec, 32);
        cenSize = u64(rec, 40);
        cenOff = u64(rec, 48);
        endPos = z64;
      }
    }
    if (cenOff + cenSize > endPos) throw new ZipException("invalid END header (bad central directory offset)");
    byte[] cen = read(cenOff, (int) cenSize);
    int p = 0;
    for (long n = 0; n < total; n++) {
      if (p + CENHDR > cen.length || u32(cen, p) != CENSIG) throw new ZipException("invalid CEN header (bad signature)");
      Rec r = new Rec();
      r.flag = u16(cen, p + CENFLG);
      r.method = u16(cen, p + CENHOW);
      r.dostime = (int) u32(cen, p + CENTIM);
      r.crc = u32(cen, p + CENCRC);
      r.csize = u32(cen, p + CENSIZ);
      r.size = u32(cen, p + CENLEN);
      r.loc = u32(cen, p + CENOFF);
      int nlen = u16(cen, p + CENNAM), elen = u16(cen, p + CENEXT), clen = u16(cen, p + CENCOM);
      if (p + CENHDR + nlen + elen + clen > cen.length) throw new ZipException("invalid CEN header (bad header size)");
      boolean utf8 = (r.flag & EFS) != 0;
      r.name = decode(cen, p + CENHDR, nlen, utf8);
      if (elen > 0) {
        r.extra = new byte[elen];
        System.arraycopy(cen, p + CENHDR + nlen, r.extra, 0, elen);
        zip64(r);
      }
      if (clen > 0) r.comment = decode(cen, p + CENHDR + nlen + elen, clen, utf8);
      if (r.loc + LOCHDR > cenOff) throw new ZipException("invalid CEN header (bad local header offset)");
      if (byName.put(r.name, r) != null) throw new ZipException("Duplicate entry name: " + r.name);
      for (int i = 0; i < nlen; i++) if (cen[p + CENHDR + i] == 0) throw new ZipException("Filename contains NUL byte: " + r.name);
      if (!dalvik.system.ZipPathValidator.isClear()) dalvik.system.ZipPathValidator.getInstance().onZipEntryAccess(r.name);
      recs.add(r);
      p += CENHDR + nlen + elen + clen;
    }
  }

  /** the Zip64 extended information field's sizes and offset, for the fields the header gave as 0xffffffff */
  private static void zip64(Rec r) {
    byte[] x = r.extra;
    for (int i = 0; i + 4 <= x.length; ) {
      int tag = u16(x, i), sz = u16(x, i + 2);
      int d = i + 4;
      if (d + sz > x.length) break;
      if (tag == 0x0001) {
        int q = d;
        if (r.size == 0xffffffffL && q + 8 <= d + sz) { r.size = u64(x, q); q += 8; }
        if (r.csize == 0xffffffffL && q + 8 <= d + sz) { r.csize = u64(x, q); q += 8; }
        if (r.loc == 0xffffffffL && q + 8 <= d + sz) { r.loc = u64(x, q); }
        return;
      }
      i = d + sz;
    }
  }

  /** the DOS date and time as the ZipEntry's own conversion reads it back (local time) */
  static long javaTime(int dostime) {
    java.util.Calendar c = java.util.Calendar.getInstance();
    c.clear();
    c.set(((dostime >> 25) & 0x7f) + 1980, ((dostime >> 21) & 0x0f) - 1, (dostime >> 16) & 0x1f,
        (dostime >> 11) & 0x1f, (dostime >> 5) & 0x3f, (dostime << 1) & 0x3e);
    return c.getTimeInMillis();
  }

  /** (not API) a new entry of the right type: JarFile's are JarEntry objects */
  protected ZipEntry a2w$newEntry(String name) { return new ZipEntry(name); }

  private ZipEntry entry(Rec r) {
    ZipEntry e = a2w$newEntry(r.name);
    if (r.method == ZipEntry.STORED || r.method == ZipEntry.DEFLATED) e.setMethod(r.method);
    e.setCrc(r.crc);
    if (r.size <= 0xffffffffL) e.setSize(r.size);
    if (r.csize <= 0xffffffffL) e.setCompressedSize(r.csize);
    if (r.dostime != 0) e.setTime(javaTime(r.dostime));
    if (r.extra != null) e.setExtra(r.extra);
    if (r.comment != null) e.setComment(r.comment);
    return e;
  }

  private void ensureOpen() {
    if (closed) throw new IllegalStateException("zip file closed");
  }

  public String getComment() {
    synchronized (this) {
      ensureOpen();
      return comment;
    }
  }

  public ZipEntry getEntry(String name) {
    if (name == null) throw new NullPointerException("name");
    synchronized (this) {
      ensureOpen();
      Rec r = byName.get(name);
      if (r == null && !name.endsWith("/")) r = byName.get(name + "/");
      return r == null ? null : entry(r);
    }
  }

  /** (not API) whether the archive has an entry of exactly this name */
  protected boolean a2w$has(String name) {
    synchronized (this) {
      return byName.containsKey(name);
    }
  }

  public InputStream getInputStream(ZipEntry entry) throws IOException {
    if (entry == null) throw new NullPointerException("entry");
    Rec r;
    synchronized (this) {
      ensureOpen();
      r = byName.get(entry.getName());
    }
    if (r == null) return null;
    byte[] loc = read(r.loc, LOCHDR);
    if (u32(loc, 0) != LOCSIG) throw new ZipException("invalid LOC header (bad signature)");
    long start = r.loc + LOCHDR + u16(loc, LOCNAM) + u16(loc, LOCEXT);
    InputStream in;
    switch (r.method) {
      case ZipEntry.STORED:
        in = new Data(start, r.csize);
        break;
      case ZipEntry.DEFLATED:
        int size = (int) Math.max(Math.min(r.csize + 2, 65536), 512);
        in = new Inflated(new Data(start, r.csize), new Inflater(true), size, r.size);
        break;
      default:
        throw new ZipException("invalid compression method");
    }
    synchronized (streams) {
      streams.add(in);
    }
    return in;
  }

  public String getName() { return name; }

  public Enumeration<? extends ZipEntry> entries() {
    synchronized (this) {
      ensureOpen();
    }
    final List<Rec> l = recs;
    return new Enumeration<ZipEntry>() {
      private int i;
      @Override public boolean hasMoreElements() {
        synchronized (ZipFile.this) {
          ensureOpen();
          return i < l.size();
        }
      }
      @Override public ZipEntry nextElement() {
        synchronized (ZipFile.this) {
          ensureOpen();
          if (i >= l.size()) throw new NoSuchElementException();
          return entry(l.get(i++));
        }
      }
    };
  }

  /** (not API) the entries in their order, as JarFile's stream methods need them */
  protected List<ZipEntry> a2w$entryList() {
    synchronized (this) {
      ensureOpen();
      List<ZipEntry> l = new ArrayList<>(recs.size());
      for (Rec r : recs) l.add(entry(r));
      return l;
    }
  }

  public Stream<? extends ZipEntry> stream() { return a2w$entryList().stream(); }

  public int size() {
    synchronized (this) {
      ensureOpen();
      return recs.size();
    }
  }

  public void close() throws IOException {
    if (closed) return;
    closed = true;
    List<InputStream> open;
    synchronized (streams) {
      open = new ArrayList<>(streams);
      streams.clear();
    }
    for (InputStream in : open) in.close();
    raf.close();
  }

  /** an entry's stored bytes: [start, start + length) of the file */
  private final class Data extends InputStream {
    private long pos;
    private final long end;
    private boolean streamClosed;
    Data(long start, long length) {
      pos = start;
      end = start + length;
    }
    @Override public int read() throws IOException {
      byte[] b = new byte[1];
      return read(b, 0, 1) == 1 ? b[0] & 0xff : -1;
    }
    @Override public int read(byte[] b, int off, int len) throws IOException {
      java.util.Objects.checkFromIndexSize(off, len, b.length);
      if (streamClosed || closed) throw new IOException("Stream closed");
      if (pos >= end) return -1;
      if (len == 0) return 0;
      int n = (int) Math.min(len, end - pos);
      synchronized (raf) {
        raf.seek(pos);
        raf.readFully(b, off, n);
      }
      pos += n;
      return n;
    }
    @Override public long skip(long n) {
      long k = Math.max(0, Math.min(n, end - pos));
      pos += k;
      return k;
    }
    @Override public int available() { return (int) Math.min(Integer.MAX_VALUE, end - pos); }
    @Override public void close() {
      streamClosed = true;
      synchronized (streams) {
        streams.remove(this);
      }
    }
  }

  /** an entry's inflated bytes; a zero byte after the deflated data lets the inflater see the stream's end */
  private final class Inflated extends InflaterInputStream {
    private boolean eof, done;
    private final long size;
    Inflated(InputStream in, Inflater inf, int size, long uncompressed) {
      super(in, inf, size);
      this.size = uncompressed;
    }
    @Override protected void fill() throws IOException {
      if (eof) throw new EOFException("Unexpected end of ZLIB input stream");
      len = in.read(buf, 0, buf.length);
      if (len == -1) {
        buf[0] = 0;
        len = 1;
        eof = true;
      }
      inf.setInput(buf, 0, len);
    }
    @Override public int available() throws IOException {
      if (done) return 0;
      long avail = size - inf.getBytesWritten();
      return avail > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) Math.max(avail, 0);
    }
    @Override public void close() throws IOException {
      if (done) return;
      done = true;
      super.close();
      synchronized (streams) {
        streams.remove(this);
      }
    }
  }
}
