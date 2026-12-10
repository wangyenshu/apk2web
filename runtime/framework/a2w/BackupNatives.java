package a2w;

import a2w.jdk.FileDescriptor;
import android.system.ErrnoException;
import android.system.Os;
import android.system.OsConstants;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.CRC32;

/**
 * (not API) The backup natives (libandroid_runtime's android_backup_* over libandroidfw's BackupData and
 * BackupHelpers), in Java over the descriptors: the key/value data stream of entities (a header, the key, the data,
 * each padded to 4 bytes), the dispatcher's chunk headers in the state file, the file helpers' snapshots and file
 * records, and full backup's tar entries.
 */
public final class BackupNatives {
  private BackupNatives() {}

  static final int ENTITY_V1 = 0x61746144;      // 'Data'
  static final int CHUNK_V1 = 0x01000000;       // the dispatcher's chunk header version (VERSION_1_HEADER)
  static final int SNAPSHOT_MAGIC0 = 0x70616e53, SNAPSHOT_MAGIC1 = 0x656c6946;   // 'Snap', 'File'
  static final int FILE_METADATA_V1 = 1;

  private static final HashMap<Long, Object> sObjects = new HashMap<>();
  private static long sNext = 1;
  private static synchronized long put(Object o) { long id = sNext++; sObjects.put(id, o); return id; }
  private static synchronized Object get(long id) { return sObjects.get(id); }
  public static synchronized void free(long id) { sObjects.remove(id); }

  static int pad(int n) { return (4 - (n & 3)) & 3; }

  // ---------------------------------------------------------------- descriptor I/O
  static void writeFully(FileDescriptor fd, byte[] b, int off, int len) throws IOException {
    try {
      while (len > 0) {
        int n = Os.write(fd, b, off, len);
        if (n <= 0) throw new IOException("write failed");
        off += n;
        len -= n;
      }
    } catch (ErrnoException e) {
      throw new IOException(e.getMessage());
    }
  }
  /** reads up to len bytes; fewer only at the end */
  static int readFully(FileDescriptor fd, byte[] b, int off, int len) throws IOException {
    int total = 0;
    try {
      while (total < len) {
        int n = Os.read(fd, b, off + total, len - total);
        if (n <= 0) break;
        total += n;
      }
    } catch (ErrnoException e) {
      throw new IOException(e.getMessage());
    }
    return total;
  }
  static byte[] le(int... v) {
    byte[] b = new byte[v.length * 4];
    for (int i = 0; i < v.length; i++) {
      b[i * 4] = (byte) v[i];
      b[i * 4 + 1] = (byte) (v[i] >> 8);
      b[i * 4 + 2] = (byte) (v[i] >> 16);
      b[i * 4 + 3] = (byte) (v[i] >> 24);
    }
    return b;
  }
  static int le(byte[] b, int off) {
    return (b[off] & 0xff) | (b[off + 1] & 0xff) << 8 | (b[off + 2] & 0xff) << 16 | (b[off + 3] & 0xff) << 24;
  }
  static long seek(FileDescriptor fd, long offset, int whence) throws IOException {
    try { return Os.lseek(fd, offset, whence); } catch (ErrnoException e) { throw new IOException(e.getMessage()); }
  }

  // ---------------------------------------------------------------- the data stream: writer
  static final class Writer {
    final FileDescriptor fd;
    long pos;
    String prefix = "";
    Writer(FileDescriptor fd) { this.fd = fd; }
    void write(byte[] b, int off, int len) throws IOException { writeFully(fd, b, off, len); pos += len; }
    void padding() throws IOException {
      int p = pad((int) (pos & 3));
      if (p > 0) write(new byte[p], 0, p);
    }
  }
  public static long writerCtor(FileDescriptor fd) { return put(new Writer(fd)); }
  /** the entity's header (dataSize -1: a deleted key) */
  public static int writeEntityHeader(long w, String key, int dataSize) {
    Writer wr = (Writer) get(w);
    try {
      String k = wr.prefix.isEmpty() ? key : wr.prefix + ":" + key;
      byte[] kb = k.getBytes(StandardCharsets.UTF_8);
      wr.padding();
      wr.write(le(ENTITY_V1, kb.length, dataSize), 0, 12);
      byte[] z = new byte[kb.length + 1];
      System.arraycopy(kb, 0, z, 0, kb.length);
      wr.write(z, 0, z.length);
      wr.padding();
      return 12 + z.length;
    } catch (IOException e) {
      return -1;
    }
  }
  public static int writeEntityData(long w, byte[] data, int size) {
    Writer wr = (Writer) get(w);
    try {
      wr.write(data, 0, size);
      return size;
    } catch (IOException e) {
      return -1;
    }
  }
  public static void setKeyPrefix(long w, String prefix) { ((Writer) get(w)).prefix = prefix == null ? "" : prefix; }

  // ---------------------------------------------------------------- the data stream: reader
  static final class Reader {
    final FileDescriptor fd;
    long pos;
    int remaining;   // of the current entity's data
    String key;
    int dataSize;
    Reader(FileDescriptor fd) { this.fd = fd; }
    int read(byte[] b, int off, int len) throws IOException { int n = readFully(fd, b, off, len); pos += n; return n; }
    void skip(long n) throws IOException {
      byte[] buf = new byte[(int) Math.min(n, 8192)];
      while (n > 0) {
        int r = read(buf, 0, (int) Math.min(n, buf.length));
        if (r <= 0) throw new IOException("short entity");
        n -= r;
      }
    }
  }
  public static long readerCtor(FileDescriptor fd) { return put(new Reader(fd)); }
  /** 0: an entity's header was read; 1: the end; negative: an error */
  public static int readNextHeader(long r) {
    Reader rd = (Reader) get(r);
    try {
      if (rd.remaining > 0) { rd.skip(rd.remaining); rd.remaining = 0; }
      int p = pad((int) (rd.pos & 3));
      if (p > 0 && rd.read(new byte[p], 0, p) < p) return 1;
      byte[] h = new byte[12];
      int n = rd.read(h, 0, 12);
      if (n == 0) return 1;
      if (n < 12 || le(h, 0) != ENTITY_V1) return -1;
      int keyLen = le(h, 4), size = le(h, 8);
      if (keyLen < 0) return -1;
      byte[] k = new byte[keyLen + 1];
      if (rd.read(k, 0, k.length) < k.length) return -1;
      p = pad((int) (rd.pos & 3));
      if (p > 0) rd.read(new byte[p], 0, p);
      rd.key = new String(k, 0, keyLen, StandardCharsets.UTF_8);
      rd.dataSize = size;
      rd.remaining = Math.max(0, size);
      return 0;
    } catch (IOException e) {
      return -1;
    }
  }
  public static String readerKey(long r) { return ((Reader) get(r)).key; }
  public static int readerDataSize(long r) { return ((Reader) get(r)).dataSize; }
  public static int readEntityData(long r, byte[] data, int offset, int size) {
    Reader rd = (Reader) get(r);
    try {
      int n = rd.read(data, offset, Math.min(size, rd.remaining));
      rd.remaining -= n;
      return n;
    } catch (IOException e) {
      return -1;
    }
  }
  public static int skipEntityData(long r) {
    Reader rd = (Reader) get(r);
    try {
      if (rd.remaining > 0) rd.skip(rd.remaining);
      rd.remaining = 0;
      return 0;
    } catch (IOException e) {
      return -1;
    }
  }

  // ---------------------------------------------------------------- the dispatcher's chunk headers
  /** the chunk's helper name and data size, or null at the end (or a bad header) */
  public static Object[] readChunkHeader(FileDescriptor fd) {
    try {
      byte[] h = new byte[16];
      if (readFully(fd, h, 0, 16) < 16) return null;
      int headerSize = le(h, 0), version = le(h, 4), dataSize = le(h, 8), nameLength = le(h, 12);
      if (headerSize < 16 || nameLength < 0 || version != CHUNK_V1) return null;
      byte[] name = new byte[nameLength + pad(nameLength)];
      if (readFully(fd, name, 0, name.length) < name.length) return null;
      int extra = headerSize - 16 - name.length;
      if (extra > 0) seek(fd, extra, OsConstants.SEEK_CUR);
      return new Object[] {new String(name, 0, nameLength, StandardCharsets.UTF_8), dataSize};
    } catch (IOException e) {
      return null;
    }
  }
  public static int skipChunk(FileDescriptor fd, int bytes) {
    try { seek(fd, bytes, OsConstants.SEEK_CUR); return 0; } catch (IOException e) { return -1; }
  }
  public static int allocateChunkHeader(String name, FileDescriptor fd) {
    try {
      long pos = seek(fd, 0, OsConstants.SEEK_CUR);
      int n = name.getBytes(StandardCharsets.UTF_8).length;
      int size = 16 + n + pad(n);
      writeFully(fd, new byte[size], 0, size);
      return (int) pos;
    } catch (IOException e) {
      return -1;
    }
  }
  public static int writeChunkHeader(String name, FileDescriptor fd, int pos) {
    try {
      long prev = seek(fd, 0, OsConstants.SEEK_CUR);
      byte[] nb = name.getBytes(StandardCharsets.UTF_8);
      int headerSize = 16 + nb.length + pad(nb.length);
      byte[] h = new byte[headerSize];
      System.arraycopy(le(headerSize, CHUNK_V1, (int) (prev - pos - headerSize), nb.length), 0, h, 0, 16);
      System.arraycopy(nb, 0, h, 16, nb.length);
      seek(fd, pos, OsConstants.SEEK_SET);
      writeFully(fd, h, 0, h.length);
      seek(fd, prev, OsConstants.SEEK_SET);
      return 0;
    } catch (IOException e) {
      return -1;
    }
  }

  // ---------------------------------------------------------------- the file helpers
  /** a file's state in a snapshot */
  static final class FileState {
    int modSec, modNsec, mode, size, crc;
    static FileState of(File f) throws IOException {
      FileState s = new FileState();
      long ms = f.lastModified();
      s.modSec = (int) (ms / 1000);
      s.modNsec = (int) ((ms % 1000) * 1000000);
      s.mode = 0660;
      s.size = (int) f.length();
      CRC32 crc = new CRC32();
      crc.update(read(f));
      s.crc = (int) crc.getValue();
      return s;
    }
  }
  static byte[] read(File f) throws IOException { return new a2w.jdk.FileInputStream(f).buffer(); }
  /** a helper's files restored, for its next snapshot */
  static final class Helper {
    final TreeMap<String, FileState> restored = new TreeMap<>();
  }
  public static long helperCtor() { return put(new Helper()); }

  static Map<String, FileState> readSnapshot(FileDescriptor fd) {
    TreeMap<String, FileState> m = new TreeMap<>();
    if (fd == null) return m;
    try {
      byte[] h = new byte[16];
      if (readFully(fd, h, 0, 16) < 16 || le(h, 0) != SNAPSHOT_MAGIC0 || le(h, 8) != SNAPSHOT_MAGIC1) return m;
      int count = le(h, 4);
      for (int i = 0; i < count; i++) {
        byte[] e = new byte[24];
        if (readFully(fd, e, 0, 24) < 24) break;
        FileState s = new FileState();
        s.modSec = le(e, 0);
        s.modNsec = le(e, 4);
        s.mode = le(e, 8);
        s.size = le(e, 12);
        s.crc = le(e, 16);
        int nameLen = le(e, 20);
        byte[] name = new byte[nameLen + pad(nameLen)];
        if (readFully(fd, name, 0, name.length) < name.length) break;
        m.put(new String(name, 0, nameLen, StandardCharsets.UTF_8), s);
      }
    } catch (IOException e) {
      // a bad snapshot: everything is backed up again
    }
    return m;
  }
  static int writeSnapshot(FileDescriptor fd, Map<String, FileState> files) {
    try {
      java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
      for (Map.Entry<String, FileState> e : files.entrySet()) {
        byte[] name = e.getKey().getBytes(StandardCharsets.UTF_8);
        FileState s = e.getValue();
        out.write(le(s.modSec, s.modNsec, s.mode, s.size, s.crc, name.length));
        out.write(name);
        out.write(new byte[pad(name.length)]);
      }
      byte[] body = out.toByteArray();
      writeFully(fd, le(SNAPSHOT_MAGIC0, files.size(), SNAPSHOT_MAGIC1, 16 + body.length), 0, 16);
      writeFully(fd, body, 0, body.length);
      return 0;
    } catch (IOException e) {
      return -1;
    }
  }

  /** backs up the files that changed since the old snapshot (by size and CRC), deletes the keys of those now gone */
  public static int performFileBackup(FileDescriptor oldState, long writer, FileDescriptor newState, String[] files, String[] keys) {
    Map<String, FileState> old = readSnapshot(oldState);
    TreeMap<String, FileState> now = new TreeMap<>();
    TreeMap<String, String> byKey = new TreeMap<>();
    for (int i = 0; i < files.length; i++) byKey.put(keys[i], files[i]);
    for (String key : old.keySet()) {
      if (!byKey.containsKey(key) || !new File(byKey.get(key)).isFile()) {
        if (writeEntityHeader(writer, key, -1) < 0) return -1;
      }
    }
    for (Map.Entry<String, String> e : byKey.entrySet()) {
      File f = new File(e.getValue());
      if (!f.isFile()) continue;
      try {
        FileState s = FileState.of(f);
        now.put(e.getKey(), s);
        FileState was = old.get(e.getKey());
        if (was != null && was.size == s.size && was.crc == s.crc) continue;
        byte[] data;
        data = read(f);
        byte[] meta = le(FILE_METADATA_V1, s.mode, 0, 0);
        if (writeEntityHeader(writer, e.getKey(), meta.length + data.length) < 0) return -1;
        if (writeEntityData(writer, meta, meta.length) < 0 || writeEntityData(writer, data, data.length) < 0) return -1;
      } catch (IOException ex) {
        return -1;
      }
    }
    return writeSnapshot(newState, now);
  }

  /** writes a restored entity's file (its metadata, then its contents) */
  public static int restoreFile(long helper, String filename, long reader) {
    Reader rd = (Reader) get(reader);
    try {
      byte[] meta = new byte[16];
      if (rd.remaining < 16 || rd.read(meta, 0, 16) < 16) return -1;
      rd.remaining -= 16;
      if (le(meta, 0) != FILE_METADATA_V1) return -1;
      File f = new File(filename);
      try (FileOutputStream out = new FileOutputStream(f)) {
        byte[] buf = new byte[8192];
        while (rd.remaining > 0) {
          int n = rd.read(buf, 0, Math.min(buf.length, rd.remaining));
          if (n <= 0) return -1;
          rd.remaining -= n;
          out.write(buf, 0, n);
        }
      }
      ((Helper) get(helper)).restored.put(filename, FileState.of(f));
      return 0;
    } catch (IOException e) {
      return -1;
    }
  }
  public static int writeRestoredSnapshot(long helper, FileDescriptor fd) { return writeSnapshot(fd, ((Helper) get(helper)).restored); }

  // ---------------------------------------------------------------- full backup: tar entries
  /**
   * A tar entry (ustar, with a pax header for a long path) of the file under apps/PACKAGE/DOMAIN/, sent to the full
   * backup's stream as chunks (each a 4-byte big-endian length, then the bytes; the agent's 4 zero bytes end the
   * stream): a directory's header alone, a file's contents padded to 512 bytes. With no writer (writer 0: the
   * measuring pass) only the size is worked out; size[0] gets the entry's tar size.
   */
  public static int backupToTar(String packageName, String domain, String linkdomain, String rootpath, String path, long writer, long[] size) {
    Writer wr = writer == 0 ? null : (Writer) get(writer);
    try {
      File f = new File(path);
      if (!f.exists()) return -1;
      String rel = rootpath != null && path.startsWith(rootpath) ? path.substring(rootpath.length()) : path;
      while (rel.startsWith("/")) rel = rel.substring(1);
      StringBuilder name = new StringBuilder("apps/").append(packageName);
      if (domain != null && !domain.isEmpty()) name.append('/').append(domain);
      if (!rel.isEmpty()) name.append('/').append(rel);
      boolean dir = f.isDirectory();
      if (dir && name.charAt(name.length() - 1) != '/') name.append('/');
      long length = dir ? 0 : f.length();
      long mtime = f.lastModified() / 1000;
      java.io.ByteArrayOutputStream header = new java.io.ByteArrayOutputStream();
      byte[] nb = name.toString().getBytes(StandardCharsets.UTF_8);
      if (nb.length > 99) {   // a pax header carries the long path
        String rec = " path=" + name + "\n";
        int len = rec.getBytes(StandardCharsets.UTF_8).length;
        int total = len + Integer.toString(len).length();
        if (Integer.toString(total).length() != Integer.toString(len).length()) total++;
        byte[] pax = (total + rec).getBytes(StandardCharsets.UTF_8);
        header.write(tarHeader("PaxHeader/" + f.getName(), 0644, pax.length, mtime, 'x'));
        header.write(pax);
        header.write(new byte[(512 - pax.length % 512) % 512]);
      }
      header.write(tarHeader(name.toString(), dir ? 0771 : 0660, length, mtime, dir ? '5' : '0'));
      long padding = (512 - length % 512) % 512;
      size[0] = header.size() + length + padding;
      if (wr == null) return 0;
      byte[] h = header.toByteArray();
      chunk(wr, h, h.length);
      if (!dir) {
        byte[] all = read(f);
        int n = (int) Math.min(all.length, length);
        byte[] body = new byte[(int) (length + padding)];   // a file that shrank meanwhile: zeros keep its stated size
        System.arraycopy(all, 0, body, 0, n);
        for (int p = 0; p < body.length; p += 32 * 1024) {
          int len = Math.min(32 * 1024, body.length - p);
          byte[] piece = p == 0 && len == body.length ? body : java.util.Arrays.copyOfRange(body, p, p + len);
          chunk(wr, piece, len);
        }
      }
      return 0;
    } catch (IOException e) {
      return -1;
    }
  }
  private static void chunk(Writer wr, byte[] b, int n) throws IOException {
    wr.write(new byte[] {(byte) (n >>> 24), (byte) (n >>> 16), (byte) (n >>> 8), (byte) n}, 0, 4);
    wr.write(b, 0, n);
  }
  /** the tar stream of a full backup's chunked stream (to the agent's end marker) */
  public static byte[] unchunk(byte[] in) {
    java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
    int p = 0;
    while (p + 4 <= in.length) {
      int n = (in[p] & 0xff) << 24 | (in[p + 1] & 0xff) << 16 | (in[p + 2] & 0xff) << 8 | (in[p + 3] & 0xff);
      p += 4;
      if (n <= 0 || p + n > in.length) break;
      out.write(in, p, n);
      p += n;
    }
    return out.toByteArray();
  }
  static byte[] tarHeader(String name, int mode, long size, long mtime, char type) {
    byte[] h = new byte[512];
    byte[] nb = name.getBytes(StandardCharsets.UTF_8);
    System.arraycopy(nb, 0, h, 0, Math.min(100, nb.length));
    octal(h, 100, 8, mode);
    octal(h, 108, 8, 0);
    octal(h, 116, 8, 0);
    octal(h, 124, 12, size);
    octal(h, 136, 12, mtime);
    for (int i = 148; i < 156; i++) h[i] = ' ';
    h[156] = (byte) type;
    byte[] magic = "ustar\u000000".getBytes(StandardCharsets.US_ASCII);
    System.arraycopy(magic, 0, h, 257, magic.length);
    long sum = 0;
    for (byte b : h) sum += b & 0xff;
    octal(h, 148, 7, sum);
    h[155] = ' ';
    return h;
  }
  private static void octal(byte[] h, int off, int len, long v) {
    String s = Long.toOctalString(v);
    while (s.length() < len - 1) s = "0" + s;
    byte[] b = s.getBytes(StandardCharsets.US_ASCII);
    System.arraycopy(b, Math.max(0, b.length - (len - 1)), h, off, len - 1);
    h[off + len - 1] = 0;
  }
}
