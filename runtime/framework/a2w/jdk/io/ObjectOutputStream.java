package a2w.jdk.io;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UTFDataFormatException;
import java.util.IdentityHashMap;
import java.util.List;

/**
 * java.io.ObjectOutputStream: the Java serialization stream protocol (version 5), byte for byte as the JDK writes it:
 * block data in 1024-byte blocks, handles for shared objects, class descriptors with their superclasses, writeObject
 * and writeReplace, Externalizable in either protocol, enums, arrays and strings. What a class's serialization is comes
 * from SerialMeta (the linker's registrations for the app's classes, SerialCodecs for the JDK's).
 */
public class ObjectOutputStream extends OutputStream implements ObjectOutput, ObjectStreamConstants {
  private final BlockDataOutputStream bout;
  private final IdentityHashMap<Object, Integer> handles;
  private final IdentityHashMap<Object, Object> subs;
  private int protocol = PROTOCOL_VERSION_2;
  private int depth;
  private final boolean enableOverride;
  private boolean enableReplace;
  /** the object and class whose writeObject is running */
  private Context curContext;
  private PutFieldImpl curPut;

  static final class Context {
    final Object obj;
    final ObjectStreamClass desc;
    Context(Object obj, ObjectStreamClass desc) {
      this.obj = obj;
      this.desc = desc;
    }
  }

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public ObjectOutputStream(a2w.Hidden hidden) { bout = null; handles = null; subs = null; enableOverride = true; }

  public ObjectOutputStream(OutputStream out) throws IOException {
    bout = new BlockDataOutputStream(out);
    handles = new IdentityHashMap<>();
    subs = new IdentityHashMap<>();
    enableOverride = false;
    writeStreamHeader();
    bout.setBlockDataMode(true);
  }

  /** for a subclass that writes objects itself (writeObjectOverride) */
  protected ObjectOutputStream() throws IOException, SecurityException {
    bout = null;
    handles = null;
    subs = null;
    enableOverride = true;
  }

  int protocol() { return protocol; }

  public void useProtocolVersion(int version) throws IOException {
    if (handles.size() != 0) throw new IllegalStateException("stream non-empty");
    if (version != PROTOCOL_VERSION_1 && version != PROTOCOL_VERSION_2) throw new IllegalArgumentException("unknown version: " + version);
    protocol = version;
  }

  public final void writeObject(Object obj) throws IOException {
    if (enableOverride) {
      writeObjectOverride(obj);
      return;
    }
    try {
      writeObject0(obj, false);
    } catch (IOException ex) {
      if (depth == 0) writeFatalException(ex);
      throw ex;
    }
  }

  protected void writeObjectOverride(Object obj) throws IOException { }

  public void writeUnshared(Object obj) throws IOException {
    try {
      writeObject0(obj, true);
    } catch (IOException ex) {
      if (depth == 0) writeFatalException(ex);
      throw ex;
    }
  }

  public void defaultWriteObject() throws IOException {
    Context ctx = curContext;
    if (ctx == null) throw new NotActiveException("not in call to writeObject");
    bout.setBlockDataMode(false);
    defaultWriteFields(ctx.obj, ctx.desc);
    bout.setBlockDataMode(true);
  }

  public ObjectOutputStream.PutField putFields() throws IOException {
    if (curPut == null) {
      Context ctx = curContext;
      if (ctx == null) throw new NotActiveException("not in call to writeObject");
      curPut = new PutFieldImpl(ctx.desc);
    }
    return curPut;
  }

  public void writeFields() throws IOException {
    if (curPut == null) throw new NotActiveException("no current PutField object");
    bout.setBlockDataMode(false);
    curPut.writeFields();
    bout.setBlockDataMode(true);
  }

  public void reset() throws IOException {
    if (depth != 0) throw new IOException("stream active");
    bout.setBlockDataMode(false);
    bout.writeByte(TC_RESET);
    clear();
    bout.setBlockDataMode(true);
  }

  protected void annotateClass(Class<?> cl) throws IOException { }
  protected void annotateProxyClass(Class<?> cl) throws IOException { }
  protected Object replaceObject(Object obj) throws IOException { return obj; }

  protected boolean enableReplaceObject(boolean enable) throws SecurityException {
    if (enable == enableReplace) return enable;
    enableReplace = enable;
    return !enable;
  }

  protected void writeStreamHeader() throws IOException {
    bout.writeShort(STREAM_MAGIC);
    bout.writeShort(STREAM_VERSION);
  }

  protected void writeClassDescriptor(ObjectStreamClass desc) throws IOException { desc.writeNonProxy(this); }

  @Override public void write(int val) throws IOException { bout.write(val); }
  @Override public void write(byte[] buf) throws IOException { bout.write(buf, 0, buf.length); }
  @Override public void write(byte[] buf, int off, int len) throws IOException {
    if (buf == null) throw new NullPointerException();
    int endoff = off + len;
    if (off < 0 || len < 0 || endoff > buf.length || endoff < 0) throw new IndexOutOfBoundsException();
    bout.write(buf, off, len);
  }
  @Override public void flush() throws IOException { bout.flush(); }
  protected void drain() throws IOException { bout.drain(); }
  @Override public void close() throws IOException {
    flush();
    clear();
    bout.close();
  }

  public void writeBoolean(boolean val) throws IOException { bout.write(val ? 1 : 0); }
  public void writeByte(int val) throws IOException { bout.write(val); }
  public void writeShort(int val) throws IOException { bout.writeShort(val); }
  public void writeChar(int val) throws IOException { bout.writeShort(val); }
  public void writeInt(int val) throws IOException { bout.writeInt(val); }
  public void writeLong(long val) throws IOException { bout.writeLong(val); }
  public void writeFloat(float val) throws IOException { bout.writeInt(Float.floatToIntBits(val)); }
  public void writeDouble(double val) throws IOException { bout.writeLong(Double.doubleToLongBits(val)); }
  public void writeBytes(String str) throws IOException {
    for (int i = 0; i < str.length(); i++) bout.write(str.charAt(i));
  }
  public void writeChars(String str) throws IOException {
    for (int i = 0; i < str.length(); i++) bout.writeShort(str.charAt(i));
  }
  public void writeUTF(String str) throws IOException { bout.writeUTF(str, utfLength(str)); }

  // ================================================================ objects

  private void clear() {
    subs.clear();
    handles.clear();
  }
  private int handle(Object obj) {
    Integer h = handles.get(obj);
    return h == null ? -1 : h;
  }
  private void assign(Object obj) {
    if (obj == null) handles.put(new Object(), handles.size());   // an unshared object takes a handle nobody finds
    else handles.put(obj, handles.size());
  }

  private void writeObject0(Object obj, boolean unshared) throws IOException {
    boolean oldMode = bout.setBlockDataMode(false);
    depth++;
    try {
      int h;
      if (obj != null && subs.containsKey(obj)) obj = subs.get(obj);
      if (obj == null) {
        writeNull();
        return;
      } else if (!unshared && (h = handle(obj)) != -1) {
        writeHandle(h);
        return;
      } else if (obj instanceof Class) {
        writeClass((Class<?>) obj, unshared);
        return;
      } else if (obj instanceof ObjectStreamClass) {
        writeClassDesc((ObjectStreamClass) obj, unshared);
        return;
      }
      Object orig = obj;
      Class<?> cl = obj.getClass();
      ObjectStreamClass desc;
      for (;;) {
        desc = ObjectStreamClass.lookup(cl, true);
        if (desc.meta == null && !(obj instanceof String) && !cl.isArray() && !desc.isEnum) {
          // a JDK collection the page's library implements with classes of its own: written in the JDK's form
          Object s = SerialCodecs.substitute(obj);
          if (s != null && s != obj) {
            obj = s;
            cl = obj.getClass();
            continue;
          }
        }
        if (!desc.hasWriteReplaceMethod()) break;
        final Object cur = obj;
        final SerialMeta m = desc.meta;
        obj = invoke(() -> m.writeReplace(cur));
        Class<?> repCl;
        if (obj == null || (repCl = obj.getClass()) == cl) break;
        cl = repCl;
      }
      if (enableReplace) {
        Object rep = replaceObject(obj);
        if (rep != obj && rep != null) {
          cl = rep.getClass();
          desc = ObjectStreamClass.lookup(cl, true);
        }
        obj = rep;
      }
      if (obj != orig) {
        subs.put(orig, obj);
        if (obj == null) {
          writeNull();
          return;
        } else if (!unshared && (h = handle(obj)) != -1) {
          writeHandle(h);
          return;
        } else if (obj instanceof Class) {
          writeClass((Class<?>) obj, unshared);
          return;
        } else if (obj instanceof ObjectStreamClass) {
          writeClassDesc((ObjectStreamClass) obj, unshared);
          return;
        }
      }
      if (obj instanceof String) writeString((String) obj, unshared);
      else if (cl.isArray()) writeArray(obj, desc, unshared);
      else if (obj instanceof Enum) writeEnum((Enum<?>) obj, desc, unshared);
      else if (desc.serializable || desc.externalizable) writeOrdinaryObject(obj, desc, unshared);
      else throw new NotSerializableException(cl.getName());
    } finally {
      depth--;
      bout.setBlockDataMode(oldMode);
    }
  }

  interface Call { Object run() throws Exception; }
  /** a class's own serialization method: its IOExceptions, runtime exceptions and errors pass through */
  static Object invoke(Call c) throws IOException {
    try {
      return c.run();
    } catch (IOException | RuntimeException | Error e) {
      throw e;
    } catch (Exception e) {
      throw (IOException) new IOException(e.toString()).initCause(e);
    }
  }

  private void writeNull() throws IOException { bout.writeByte(TC_NULL); }
  private void writeHandle(int handle) throws IOException {
    bout.writeByte(TC_REFERENCE);
    bout.writeInt(baseWireHandle + handle);
  }

  private void writeClass(Class<?> cl, boolean unshared) throws IOException {
    bout.writeByte(TC_CLASS);
    writeClassDesc(ObjectStreamClass.lookup(cl, true), false);
    assign(unshared ? null : cl);
  }

  private void writeClassDesc(ObjectStreamClass desc, boolean unshared) throws IOException {
    int handle;
    if (desc == null) writeNull();
    else if (!unshared && (handle = handle(desc)) != -1) writeHandle(handle);
    else writeNonProxyDesc(desc, unshared);
  }

  private void writeNonProxyDesc(ObjectStreamClass desc, boolean unshared) throws IOException {
    bout.writeByte(TC_CLASSDESC);
    assign(unshared ? null : desc);
    if (protocol == PROTOCOL_VERSION_1) desc.writeNonProxy(this);
    else writeClassDescriptor(desc);
    Class<?> cl = desc.forClass();
    bout.setBlockDataMode(true);
    annotateClass(cl);
    bout.setBlockDataMode(false);
    bout.writeByte(TC_ENDBLOCKDATA);
    writeClassDesc(desc.superDesc, false);
  }

  /** a field's type string: a string handle when the stream already has it */
  void writeTypeString(String str) throws IOException {
    int handle;
    if (str == null) writeNull();
    else if ((handle = handle(str)) != -1) writeHandle(handle);
    else writeString(str, false);
  }

  private void writeString(String str, boolean unshared) throws IOException {
    assign(unshared ? null : str);
    long utflen = utfLength(str);
    if (utflen <= 0xFFFF) {
      bout.writeByte(TC_STRING);
      bout.writeUTF(str, utflen);
    } else {
      bout.writeByte(TC_LONGSTRING);
      bout.writeLong(utflen);
      bout.writeUTFBody(str);
    }
  }

  private void writeArray(Object array, ObjectStreamClass desc, boolean unshared) throws IOException {
    bout.writeByte(TC_ARRAY);
    writeClassDesc(desc, false);
    assign(unshared ? null : array);
    Class<?> ccl = desc.forClass().getComponentType();
    if (ccl.isPrimitive()) {
      if (ccl == Integer.TYPE) {
        int[] ia = (int[]) array;
        bout.writeInt(ia.length);
        for (int v : ia) bout.writeInt(v);
      } else if (ccl == Byte.TYPE) {
        byte[] ba = (byte[]) array;
        bout.writeInt(ba.length);
        bout.write(ba, 0, ba.length);
      } else if (ccl == Long.TYPE) {
        long[] ja = (long[]) array;
        bout.writeInt(ja.length);
        for (long v : ja) bout.writeLong(v);
      } else if (ccl == Float.TYPE) {
        float[] fa = (float[]) array;
        bout.writeInt(fa.length);
        for (float v : fa) bout.writeInt(Float.floatToIntBits(v));
      } else if (ccl == Double.TYPE) {
        double[] da = (double[]) array;
        bout.writeInt(da.length);
        for (double v : da) bout.writeLong(Double.doubleToLongBits(v));
      } else if (ccl == Short.TYPE) {
        short[] sa = (short[]) array;
        bout.writeInt(sa.length);
        for (short v : sa) bout.writeShort(v);
      } else if (ccl == Character.TYPE) {
        char[] ca = (char[]) array;
        bout.writeInt(ca.length);
        for (char v : ca) bout.writeShort(v);
      } else if (ccl == Boolean.TYPE) {
        boolean[] za = (boolean[]) array;
        bout.writeInt(za.length);
        for (boolean v : za) bout.write(v ? 1 : 0);
      } else {
        throw new InternalError();
      }
    } else {
      Object[] objs = (Object[]) array;
      bout.writeInt(objs.length);
      for (Object o : objs) writeObject0(o, false);
    }
  }

  private void writeEnum(Enum<?> en, ObjectStreamClass desc, boolean unshared) throws IOException {
    bout.writeByte(TC_ENUM);
    ObjectStreamClass sdesc = desc.superDesc;
    writeClassDesc(sdesc == null || sdesc.name.equals("java.lang.Enum") ? desc : sdesc, false);
    assign(unshared ? null : en);
    writeString(en.name(), false);
  }

  private void writeOrdinaryObject(Object obj, ObjectStreamClass desc, boolean unshared) throws IOException {
    desc.checkSerialize();
    bout.writeByte(TC_OBJECT);
    writeClassDesc(desc, false);
    assign(unshared ? null : obj);
    if (desc.externalizable) writeExternalData((Externalizable) obj);
    else writeSerialData(obj, desc);
  }

  private void writeExternalData(Externalizable obj) throws IOException {
    PutFieldImpl oldPut = curPut;
    curPut = null;
    Context oldContext = curContext;
    try {
      curContext = null;
      if (protocol == PROTOCOL_VERSION_1) {
        obj.writeExternal(this);
      } else {
        bout.setBlockDataMode(true);
        obj.writeExternal(this);
        bout.setBlockDataMode(false);
        bout.writeByte(TC_ENDBLOCKDATA);
      }
    } finally {
      curContext = oldContext;
    }
    curPut = oldPut;
  }

  private void writeSerialData(Object obj, ObjectStreamClass desc) throws IOException {
    List<ObjectStreamClass.Slot> slots = desc.layout();
    for (ObjectStreamClass.Slot slot : slots) {
      final ObjectStreamClass slotDesc = slot.desc;
      if (slotDesc.hasWriteObjectData()) {
        PutFieldImpl oldPut = curPut;
        curPut = null;
        Context oldContext = curContext;
        try {
          curContext = new Context(obj, slotDesc);
          bout.setBlockDataMode(true);
          invoke(() -> {
            slotDesc.meta.writeObject(obj, this);
            return null;
          });
          bout.setBlockDataMode(false);
          bout.writeByte(TC_ENDBLOCKDATA);
        } finally {
          curContext = oldContext;
        }
        curPut = oldPut;
      } else {
        defaultWriteFields(obj, slotDesc);
      }
    }
  }

  private void defaultWriteFields(Object obj, ObjectStreamClass desc) throws IOException {
    ObjectStreamField[] fields = desc.fields;
    SerialMeta meta = desc.meta;
    byte[] primVals = new byte[desc.primDataSize];
    int numPrim = fields.length - desc.numObjFields;
    Object[] objVals = new Object[desc.numObjFields];
    try {
      for (int i = 0; i < fields.length; i++) {
        ObjectStreamField f = fields[i];
        Object v = meta.get(obj, i);
        if (f.isPrimitive()) putPrim(primVals, f, v);
        else objVals[f.getOffset()] = v;
      }
    } catch (IOException | RuntimeException e) {
      throw e;
    } catch (Exception e) {
      throw (IOException) new IOException(e.toString()).initCause(e);
    }
    bout.write(primVals, 0, primVals.length);
    for (int i = 0; i < objVals.length; i++) writeObject0(objVals[i], fields[numPrim + i].isUnshared());
  }

  /** a primitive value at its field's offset (big-endian, as DataOutput writes it) */
  static void putPrim(byte[] b, ObjectStreamField f, Object v) {
    int off = f.getOffset();
    switch (f.getTypeCode()) {
      case 'Z': b[off] = (byte) (((Boolean) v) ? 1 : 0); break;
      case 'B': b[off] = (Byte) v; break;
      case 'C': putShort(b, off, (Character) v); break;
      case 'S': putShort(b, off, (Short) v); break;
      case 'I': putInt(b, off, (Integer) v); break;
      case 'F': putInt(b, off, Float.floatToIntBits((Float) v)); break;
      case 'J': putLong(b, off, (Long) v); break;
      case 'D': putLong(b, off, Double.doubleToLongBits((Double) v)); break;
      default: throw new InternalError();
    }
  }
  static void putShort(byte[] b, int off, int v) {
    b[off] = (byte) (v >>> 8);
    b[off + 1] = (byte) v;
  }
  static void putInt(byte[] b, int off, int v) {
    b[off] = (byte) (v >>> 24);
    b[off + 1] = (byte) (v >>> 16);
    b[off + 2] = (byte) (v >>> 8);
    b[off + 3] = (byte) v;
  }
  static void putLong(byte[] b, int off, long v) {
    putInt(b, off, (int) (v >>> 32));
    putInt(b, off + 4, (int) v);
  }

  /** an exception that broke the writing of an object, written for the reader (WriteAbortedException) */
  private void writeFatalException(IOException ex) throws IOException {
    clear();
    boolean oldMode = bout.setBlockDataMode(false);
    try {
      bout.writeByte(TC_EXCEPTION);
      writeObject0(ex, false);
      clear();
    } finally {
      bout.setBlockDataMode(oldMode);
    }
  }

  static long utfLength(String s) {
    long len = 0;
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      len += c >= 0x0001 && c <= 0x007F ? 1 : c > 0x07FF ? 3 : 2;
    }
    return len;
  }

  // ================================================================ PutField

  /** java.io.ObjectOutputStream.PutField */
  public abstract static class PutField {
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public PutField(a2w.Hidden hidden) { }
    public PutField() { }
    public abstract void put(String name, boolean val);
    public abstract void put(String name, byte val);
    public abstract void put(String name, char val);
    public abstract void put(String name, short val);
    public abstract void put(String name, int val);
    public abstract void put(String name, long val);
    public abstract void put(String name, float val);
    public abstract void put(String name, double val);
    public abstract void put(String name, Object val);
    @Deprecated public abstract void write(ObjectOutput out) throws IOException;
  }

  private final class PutFieldImpl extends PutField {
    private final ObjectStreamClass desc;
    private final byte[] primVals;
    private final Object[] objVals;

    PutFieldImpl(ObjectStreamClass desc) {
      this.desc = desc;
      primVals = new byte[desc.primDataSize];
      objVals = new Object[desc.numObjFields];
    }
    private ObjectStreamField field(String name, Class<?> type) {
      ObjectStreamField f = desc.field(name, type);
      if (f == null) throw new IllegalArgumentException("no such field " + name + " with type " + type);
      return f;
    }
    public void put(String name, boolean val) { primVals[field(name, Boolean.TYPE).getOffset()] = (byte) (val ? 1 : 0); }
    public void put(String name, byte val) { primVals[field(name, Byte.TYPE).getOffset()] = val; }
    public void put(String name, char val) { putShort(primVals, field(name, Character.TYPE).getOffset(), val); }
    public void put(String name, short val) { putShort(primVals, field(name, Short.TYPE).getOffset(), val); }
    public void put(String name, int val) { putInt(primVals, field(name, Integer.TYPE).getOffset(), val); }
    public void put(String name, float val) { putInt(primVals, field(name, Float.TYPE).getOffset(), Float.floatToIntBits(val)); }
    public void put(String name, long val) { putLong(primVals, field(name, Long.TYPE).getOffset(), val); }
    public void put(String name, double val) { putLong(primVals, field(name, Double.TYPE).getOffset(), Double.doubleToLongBits(val)); }
    public void put(String name, Object val) { objVals[field(name, Object.class).getOffset()] = val; }

    @Deprecated public void write(ObjectOutput out) throws IOException {
      if (ObjectOutputStream.this != out) throw new IllegalArgumentException("wrong stream");
      out.write(primVals, 0, primVals.length);
      ObjectStreamField[] fields = desc.fields;
      int numPrimFields = fields.length - objVals.length;
      for (int i = 0; i < objVals.length; i++) {
        if (fields[numPrimFields + i].isUnshared()) throw new IOException("cannot write unshared object");
        out.writeObject(objVals[i]);
      }
    }

    void writeFields() throws IOException {
      bout.write(primVals, 0, primVals.length);
      ObjectStreamField[] fields = desc.fields;
      int numPrimFields = fields.length - objVals.length;
      for (int i = 0; i < objVals.length; i++) writeObject0(objVals[i], fields[numPrimFields + i].isUnshared());
    }
  }

  // ================================================================ block data

  /** the stream under the protocol: in block-data mode, bytes go out in TC_BLOCKDATA blocks of up to 1024 bytes */
  static final class BlockDataOutputStream {
    private static final int MAX_BLOCK_SIZE = 1024;
    private final OutputStream out;
    private final byte[] buf = new byte[MAX_BLOCK_SIZE];
    private int pos;
    private boolean blkmode;

    BlockDataOutputStream(OutputStream out) { this.out = out; }

    /** sets the mode, returning the previous one; data buffered so far goes out first */
    boolean setBlockDataMode(boolean mode) throws IOException {
      if (blkmode == mode) return blkmode;
      drain();
      blkmode = mode;
      return !blkmode;
    }
    boolean getBlockDataMode() { return blkmode; }

    void write(int b) throws IOException {
      if (pos >= MAX_BLOCK_SIZE) drain();
      buf[pos++] = (byte) b;
    }
    void writeByte(int b) throws IOException { write(b); }
    void write(byte[] b, int off, int len) throws IOException {
      while (len > 0) {
        if (pos >= MAX_BLOCK_SIZE) drain();
        int wlen = Math.min(len, MAX_BLOCK_SIZE - pos);
        System.arraycopy(b, off, buf, pos, wlen);
        pos += wlen;
        off += wlen;
        len -= wlen;
      }
    }
    void writeShort(int v) throws IOException {
      write(v >>> 8);
      write(v);
    }
    void writeInt(int v) throws IOException {
      write(v >>> 24);
      write(v >>> 16);
      write(v >>> 8);
      write(v);
    }
    void writeLong(long v) throws IOException {
      writeInt((int) (v >>> 32));
      writeInt((int) v);
    }
    void writeUTF(String s, long utflen) throws IOException {
      if (utflen > 0xFFFFL) throw new UTFDataFormatException();
      writeShort((int) utflen);
      writeUTFBody(s);
    }
    /** modified UTF-8 */
    void writeUTFBody(String s) throws IOException {
      for (int i = 0; i < s.length(); i++) {
        char c = s.charAt(i);
        if (c >= 0x0001 && c <= 0x007F) {
          write(c);
        } else if (c > 0x07FF) {
          write(0xE0 | ((c >> 12) & 0x0F));
          write(0x80 | ((c >> 6) & 0x3F));
          write(0x80 | (c & 0x3F));
        } else {
          write(0xC0 | ((c >> 6) & 0x1F));
          write(0x80 | (c & 0x3F));
        }
      }
    }

    void flush() throws IOException {
      drain();
      out.flush();
    }
    void close() throws IOException {
      flush();
      out.close();
    }
    /** what is buffered goes out (in block-data mode, as a block) */
    void drain() throws IOException {
      if (pos == 0) return;
      if (blkmode) writeBlockHeader(pos);
      out.write(buf, 0, pos);
      pos = 0;
    }
    private void writeBlockHeader(int len) throws IOException {
      if (len <= 0xFF) {
        out.write(TC_BLOCKDATA);
        out.write(len);
      } else {
        out.write(TC_BLOCKDATALONG);
        out.write(len >>> 24);
        out.write(len >>> 16);
        out.write(len >>> 8);
        out.write(len);
      }
    }
  }
}
