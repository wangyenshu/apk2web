package a2w.jdk.io;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InvalidClassException;
import java.io.UTFDataFormatException;
import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.List;

/**
 * java.io.ObjectInputStream: reads what ObjectOutputStream (this one or the JDK's) writes: objects bound to their
 * local classes by name and serialVersionUID, the stream's fields set on the local class's fields of the same name,
 * readObject/readObjectNoData/readResolve, Externalizable, enums, arrays, back references, validation callbacks, and
 * an object whose class does not resolve read past (ClassNotFoundException at the end).
 */
public class ObjectInputStream extends InputStream implements ObjectInput, ObjectStreamConstants {
  private static final int NULL_HANDLE = -1;
  private static final Object UNSHARED = new Object();

  private final BlockDataInputStream bin;
  private final HandleTable handles;
  private final ValidationList vlist;
  private int depth;
  private boolean closed;
  private final boolean enableOverride;
  private boolean enableResolve;
  private int passHandle = NULL_HANDLE;
  /** a class without writeObject data has had its fields read: what follows is the next class's */
  private boolean defaultDataEnd;
  private Context curContext;

  static final class Context {
    final Object obj;
    final ObjectStreamClass desc;
    boolean used;
    Context(Object obj, ObjectStreamClass desc) {
      this.obj = obj;
      this.desc = desc;
    }
    void checkAndSetUsed() throws NotActiveException {
      if (used) throw new NotActiveException("not in readObject invocation or fields already read");
      used = true;
    }
  }

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public ObjectInputStream(a2w.Hidden hidden) { bin = null; handles = null; vlist = null; enableOverride = true; }

  public ObjectInputStream(InputStream in) throws IOException {
    bin = new BlockDataInputStream(in);
    handles = new HandleTable();
    vlist = new ValidationList();
    enableOverride = false;
    readStreamHeader();
    bin.setBlockDataMode(true);
  }

  /** for a subclass that reads objects itself (readObjectOverride) */
  protected ObjectInputStream() throws IOException, SecurityException {
    bin = null;
    handles = null;
    vlist = null;
    enableOverride = true;
  }

  public final Object readObject() throws IOException, ClassNotFoundException { return readObject(false); }
  public Object readUnshared() throws IOException, ClassNotFoundException { return readObject(true); }

  private Object readObject(boolean unshared) throws IOException, ClassNotFoundException {
    if (enableOverride) return readObjectOverride();
    int outerHandle = passHandle;
    try {
      Object obj = readObject0(unshared);
      handles.markDependency(outerHandle, passHandle);
      ClassNotFoundException ex = handles.lookupException(passHandle);
      if (ex != null) throw ex;
      if (depth == 0) vlist.doCallbacks();
      return obj;
    } finally {
      passHandle = outerHandle;
      if (closed && depth == 0) clear();
    }
  }

  protected Object readObjectOverride() throws IOException, ClassNotFoundException { return null; }

  public void defaultReadObject() throws IOException, ClassNotFoundException {
    Context ctx = curContext;
    if (ctx == null) throw new NotActiveException("not in call to readObject");
    Object curObj = ctx.obj;
    ObjectStreamClass curDesc = ctx.desc;
    bin.setBlockDataMode(false);
    defaultReadFields(curObj, curDesc);
    bin.setBlockDataMode(true);
    if (!curDesc.hasWriteObjectData()) defaultDataEnd = true;
    ClassNotFoundException ex = handles.lookupException(passHandle);
    if (ex != null) throw ex;
  }

  public ObjectInputStream.GetField readFields() throws IOException, ClassNotFoundException {
    Context ctx = curContext;
    if (ctx == null) throw new NotActiveException("not in call to readObject");
    ctx.checkAndSetUsed();
    ObjectStreamClass curDesc = ctx.desc;
    bin.setBlockDataMode(false);
    GetFieldImpl getField = new GetFieldImpl(curDesc);
    getField.readFields();
    bin.setBlockDataMode(true);
    if (!curDesc.hasWriteObjectData()) defaultDataEnd = true;
    return getField;
  }

  public void registerValidation(ObjectInputValidation obj, int prio) throws NotActiveException, InvalidObjectException {
    if (depth == 0) throw new NotActiveException("stream inactive");
    vlist.register(obj, prio);
  }

  protected Class<?> resolveClass(ObjectStreamClass desc) throws IOException, ClassNotFoundException {
    return SerialMeta.resolve(desc.getName());
  }

  /** there are no dynamic proxy classes on the page */
  protected Class<?> resolveProxyClass(String[] interfaces) throws IOException, ClassNotFoundException {
    throw new ClassNotFoundException("dynamic proxy classes are not available: " + String.join(", ", interfaces));
  }

  protected Object resolveObject(Object obj) throws IOException { return obj; }

  protected boolean enableResolveObject(boolean enable) throws SecurityException {
    if (enable == enableResolve) return enable;
    enableResolve = enable;
    return !enable;
  }

  protected void readStreamHeader() throws IOException, StreamCorruptedException {
    short s0 = bin.readShort();
    short s1 = bin.readShort();
    if (s0 != STREAM_MAGIC || s1 != STREAM_VERSION)
      throw new StreamCorruptedException(String.format("invalid stream header: %04X%04X", s0, s1));
  }

  protected ObjectStreamClass readClassDescriptor() throws IOException, ClassNotFoundException {
    ObjectStreamClass desc = new ObjectStreamClass();
    desc.readNonProxy(this);
    return desc;
  }

  @Override public int read() throws IOException { return bin.read(); }
  @Override public int read(byte[] buf, int off, int len) throws IOException {
    if (buf == null) throw new NullPointerException();
    int endoff = off + len;
    if (off < 0 || len < 0 || endoff > buf.length || endoff < 0) throw new IndexOutOfBoundsException();
    return bin.read(buf, off, len);
  }
  @Override public int available() throws IOException { return bin.available(); }
  @Override public void close() throws IOException {
    closed = true;
    if (depth == 0) clear();
    bin.close();
  }

  public boolean readBoolean() throws IOException { return bin.readUnsignedByte() != 0; }
  public byte readByte() throws IOException { return (byte) bin.readUnsignedByte(); }
  public int readUnsignedByte() throws IOException { return bin.readUnsignedByte(); }
  public char readChar() throws IOException { return (char) bin.readUnsignedShort(); }
  public short readShort() throws IOException { return (short) bin.readUnsignedShort(); }
  public int readUnsignedShort() throws IOException { return bin.readUnsignedShort(); }
  public int readInt() throws IOException { return bin.readInt(); }
  public long readLong() throws IOException { return bin.readLong(); }
  public float readFloat() throws IOException { return Float.intBitsToFloat(bin.readInt()); }
  public double readDouble() throws IOException { return Double.longBitsToDouble(bin.readLong()); }
  public void readFully(byte[] buf) throws IOException { readFully(buf, 0, buf.length); }
  public void readFully(byte[] buf, int off, int len) throws IOException {
    int endoff = off + len;
    if (off < 0 || len < 0 || endoff > buf.length || endoff < 0) throw new IndexOutOfBoundsException();
    bin.readFully(buf, off, len);
  }
  public int skipBytes(int len) throws IOException { return bin.skipBytes(len); }
  @Deprecated public String readLine() throws IOException { return bin.readLine(); }
  public String readUTF() throws IOException { return bin.readUTF(); }

  // ================================================================ objects

  private void clear() {
    handles.clear();
    vlist.clear();
  }

  private Object readObject0(boolean unshared) throws IOException {
    boolean oldMode = bin.getBlockDataMode();
    if (oldMode) {
      int remain = bin.currentBlockRemaining();
      if (remain > 0) throw new OptionalDataException(remain);
      else if (defaultDataEnd) throw new OptionalDataException(true);
      bin.setBlockDataMode(false);
    }
    byte tc;
    while ((tc = bin.peekByte()) == TC_RESET) {
      bin.readByte();
      handleReset();
    }
    depth++;
    try {
      switch (tc) {
        case TC_NULL: return readNull();
        case TC_REFERENCE: return readHandle(unshared);
        case TC_CLASS: return readClass(unshared);
        case TC_CLASSDESC:
        case TC_PROXYCLASSDESC: return readClassDesc(unshared);
        case TC_STRING:
        case TC_LONGSTRING: return checkResolve(readString(unshared));
        case TC_ARRAY: return checkResolve(readArray(unshared));
        case TC_ENUM: return checkResolve(readEnum(unshared));
        case TC_OBJECT: return checkResolve(readOrdinaryObject(unshared));
        case TC_EXCEPTION: {
          IOException ex = readFatalException();
          throw new WriteAbortedException("writing aborted", ex);
        }
        case TC_BLOCKDATA:
        case TC_BLOCKDATALONG:
          if (oldMode) {
            bin.setBlockDataMode(true);
            bin.peek();   // reads the block header
            throw new OptionalDataException(bin.currentBlockRemaining());
          }
          throw new StreamCorruptedException("unexpected block data");
        case TC_ENDBLOCKDATA:
          if (oldMode) throw new OptionalDataException(true);
          throw new StreamCorruptedException("unexpected end of block data");
        default:
          throw new StreamCorruptedException(String.format("invalid type code: %02X", tc));
      }
    } finally {
      depth--;
      bin.setBlockDataMode(oldMode);
    }
  }

  private Object checkResolve(Object obj) throws IOException {
    if (!enableResolve || handles.lookupException(passHandle) != null) return obj;
    Object rep = resolveObject(obj);
    if (rep != obj) handles.setObject(passHandle, rep);
    return rep;
  }

  /** a field's type string */
  String readTypeString() throws IOException {
    int oldHandle = passHandle;
    try {
      byte tc = bin.peekByte();
      switch (tc) {
        case TC_NULL: return (String) readNull();
        case TC_REFERENCE: return (String) readHandle(false);
        case TC_STRING:
        case TC_LONGSTRING: return readString(false);
        default: throw new StreamCorruptedException(String.format("invalid type code: %02X", tc));
      }
    } finally {
      passHandle = oldHandle;
    }
  }

  private Object readNull() throws IOException {
    if (bin.readByte() != TC_NULL) throw new InternalError();
    passHandle = NULL_HANDLE;
    return null;
  }

  private Object readHandle(boolean unshared) throws IOException {
    if (bin.readByte() != TC_REFERENCE) throw new InternalError();
    passHandle = bin.readInt() - baseWireHandle;
    if (passHandle < 0 || passHandle >= handles.size())
      throw new StreamCorruptedException(String.format("invalid handle value: %08X", passHandle + baseWireHandle));
    if (unshared) throw new InvalidObjectException("cannot read back reference as unshared");
    Object rep = handles.lookupObject(passHandle);
    if (rep == UNSHARED) throw new InvalidObjectException("cannot read back reference to unshared object");
    return rep;
  }

  private Class<?> readClass(boolean unshared) throws IOException {
    if (bin.readByte() != TC_CLASS) throw new InternalError();
    ObjectStreamClass desc = readClassDesc(false);
    Class<?> cl = desc.forClass();
    passHandle = handles.assign(unshared ? UNSHARED : cl);
    ClassNotFoundException resolveEx = desc.resolveEx;
    if (resolveEx != null) handles.markException(passHandle, resolveEx);
    return cl;
  }

  private ObjectStreamClass readClassDesc(boolean unshared) throws IOException {
    byte tc = bin.peekByte();
    switch (tc) {
      case TC_NULL: return (ObjectStreamClass) readNull();
      case TC_REFERENCE: return (ObjectStreamClass) readHandle(unshared);
      case TC_PROXYCLASSDESC: return readProxyDesc(unshared);
      case TC_CLASSDESC: return readNonProxyDesc(unshared);
      default: throw new StreamCorruptedException(String.format("invalid type code: %02X", tc));
    }
  }

  private ObjectStreamClass readProxyDesc(boolean unshared) throws IOException {
    if (bin.readByte() != TC_PROXYCLASSDESC) throw new InternalError();
    ObjectStreamClass desc = new ObjectStreamClass();
    int descHandle = handles.assign(unshared ? UNSHARED : desc);
    passHandle = NULL_HANDLE;
    int numIfaces = bin.readInt();
    if (numIfaces > 65535) throw new InvalidObjectException("interface limit exceeded: " + numIfaces);
    String[] ifaces = new String[numIfaces];
    for (int i = 0; i < numIfaces; i++) ifaces[i] = bin.readUTF();
    ClassNotFoundException resolveEx = null;
    bin.setBlockDataMode(true);
    try {
      resolveProxyClass(ifaces);
    } catch (ClassNotFoundException ex) {
      resolveEx = ex;
    }
    skipCustomData();
    ObjectStreamClass superDesc = readClassDesc(false);
    ObjectStreamClass model = new ObjectStreamClass();
    model.name = "$Proxy";
    model.serializable = true;
    model.computeOffsets();
    desc.initNonProxy(model, null, resolveEx != null ? resolveEx : new ClassNotFoundException("proxy"), superDesc);
    handles.finish(descHandle);
    passHandle = descHandle;
    return desc;
  }

  private ObjectStreamClass readNonProxyDesc(boolean unshared) throws IOException {
    if (bin.readByte() != TC_CLASSDESC) throw new InternalError();
    ObjectStreamClass desc = new ObjectStreamClass();
    int descHandle = handles.assign(unshared ? UNSHARED : desc);
    passHandle = NULL_HANDLE;
    ObjectStreamClass readDesc;
    try {
      readDesc = readClassDescriptor();
    } catch (ClassNotFoundException ex) {
      throw (IOException) new InvalidClassException("failed to read class descriptor").initCause(ex);
    }
    Class<?> cl = null;
    ClassNotFoundException resolveEx = null;
    bin.setBlockDataMode(true);
    try {
      if ((cl = resolveClass(readDesc)) == null) resolveEx = new ClassNotFoundException("null class");
    } catch (ClassNotFoundException ex) {
      resolveEx = ex;
    }
    skipCustomData();
    desc.initNonProxy(readDesc, cl, resolveEx, readClassDesc(false));
    handles.finish(descHandle);
    passHandle = descHandle;
    return desc;
  }

  private String readString(boolean unshared) throws IOException {
    String str;
    byte tc = bin.readByte();
    switch (tc) {
      case TC_STRING: str = bin.readUTF(); break;
      case TC_LONGSTRING: str = bin.readLongUTF(); break;
      default: throw new StreamCorruptedException(String.format("invalid type code: %02X", tc));
    }
    passHandle = handles.assign(unshared ? UNSHARED : str);
    handles.finish(passHandle);
    return str;
  }

  private Object readArray(boolean unshared) throws IOException {
    if (bin.readByte() != TC_ARRAY) throw new InternalError();
    ObjectStreamClass desc = readClassDesc(false);
    int len = bin.readInt();
    if (len < 0) throw new StreamCorruptedException("Array length is negative");
    Object array = null;
    Class<?> cl, ccl = null;
    if ((cl = desc.forClass()) != null) {
      ccl = cl.getComponentType();
      array = Array.newInstance(ccl, len);
    }
    int arrayHandle = handles.assign(unshared ? UNSHARED : array);
    ClassNotFoundException resolveEx = desc.resolveEx;
    if (resolveEx != null) handles.markException(arrayHandle, resolveEx);
    if (ccl == null) {
      String n = desc.name;
      char comp = n.length() > 1 ? n.charAt(1) : 'L';
      if (comp == 'L' || comp == '[') {
        for (int i = 0; i < len; i++) readObject0(false);
      } else {
        int size = comp == 'J' || comp == 'D' ? 8 : comp == 'I' || comp == 'F' ? 4 : comp == 'S' || comp == 'C' ? 2 : 1;
        bin.skipFully((long) len * size);
      }
    } else if (ccl.isPrimitive()) {
      if (ccl == Integer.TYPE) {
        int[] a = (int[]) array;
        for (int i = 0; i < len; i++) a[i] = bin.readInt();
      } else if (ccl == Byte.TYPE) {
        bin.readFully((byte[]) array, 0, len);
      } else if (ccl == Long.TYPE) {
        long[] a = (long[]) array;
        for (int i = 0; i < len; i++) a[i] = bin.readLong();
      } else if (ccl == Float.TYPE) {
        float[] a = (float[]) array;
        for (int i = 0; i < len; i++) a[i] = Float.intBitsToFloat(bin.readInt());
      } else if (ccl == Double.TYPE) {
        double[] a = (double[]) array;
        for (int i = 0; i < len; i++) a[i] = Double.longBitsToDouble(bin.readLong());
      } else if (ccl == Short.TYPE) {
        short[] a = (short[]) array;
        for (int i = 0; i < len; i++) a[i] = (short) bin.readUnsignedShort();
      } else if (ccl == Character.TYPE) {
        char[] a = (char[]) array;
        for (int i = 0; i < len; i++) a[i] = (char) bin.readUnsignedShort();
      } else if (ccl == Boolean.TYPE) {
        boolean[] a = (boolean[]) array;
        for (int i = 0; i < len; i++) a[i] = bin.readUnsignedByte() != 0;
      } else {
        throw new InternalError();
      }
    } else {
      Object[] oa = (Object[]) array;
      for (int i = 0; i < len; i++) {
        oa[i] = readObject0(false);
        handles.markDependency(arrayHandle, passHandle);
      }
    }
    handles.finish(arrayHandle);
    passHandle = arrayHandle;
    return array;
  }

  private Enum<?> readEnum(boolean unshared) throws IOException {
    if (bin.readByte() != TC_ENUM) throw new InternalError();
    ObjectStreamClass desc = readClassDesc(false);
    if (!desc.isEnum) throw new InvalidClassException("non-enum class: " + desc);
    int enumHandle = handles.assign(unshared ? UNSHARED : null);
    ClassNotFoundException resolveEx = desc.resolveEx;
    if (resolveEx != null) handles.markException(enumHandle, resolveEx);
    String name = readString(false);
    Enum<?> result = null;
    Class<?> cl = desc.forClass();
    if (cl != null) {
      result = SerialCodecs.enumConstant(cl, desc.meta, name);
      if (result == null) throw new InvalidObjectException("enum constant " + name + " does not exist in " + cl);
      if (!unshared) handles.setObject(enumHandle, result);
    }
    handles.finish(enumHandle);
    passHandle = enumHandle;
    return result;
  }

  private Object readOrdinaryObject(boolean unshared) throws IOException {
    if (bin.readByte() != TC_OBJECT) throw new InternalError();
    ObjectStreamClass desc = readClassDesc(false);
    desc.checkDeserialize();
    Class<?> cl = desc.forClass();
    if (cl == String.class || cl == Class.class || cl == ObjectStreamClass.class) throw new InvalidClassException("invalid class descriptor");
    Object obj;
    try {
      obj = desc.cl != null && desc.isInstantiable() ? desc.meta.newInstance() : null;
    } catch (IOException e) {
      throw e;
    } catch (Exception ex) {
      throw (IOException) new InvalidClassException(desc.forClass().getName(), "unable to create instance").initCause(ex);
    }
    if (obj == null && desc.cl != null && desc.resolveEx == null) throw new InvalidClassException(desc.name, "no valid constructor");
    passHandle = handles.assign(unshared ? UNSHARED : obj);
    ClassNotFoundException resolveEx = desc.resolveEx;
    if (resolveEx != null) handles.markException(passHandle, resolveEx);
    if (desc.externalizable) readExternalData((Externalizable) obj, desc);
    else readSerialData(obj, desc);
    handles.finish(passHandle);
    if (obj != null && handles.lookupException(passHandle) == null && desc.hasReadResolveMethod()) {
      final Object o = obj;
      Object rep = ObjectOutputStream.invoke(() -> desc.meta.readResolve(o));
      if (unshared && rep != null && rep.getClass().isArray()) rep = cloneArray(rep);
      if (rep != obj) handles.setObject(passHandle, obj = rep);
    }
    return obj;
  }

  private static Object cloneArray(Object array) {
    int n = Array.getLength(array);
    Object c = Array.newInstance(array.getClass().getComponentType(), n);
    System.arraycopy(array, 0, c, 0, n);
    return c;
  }

  private void readExternalData(Externalizable obj, ObjectStreamClass desc) throws IOException {
    Context oldContext = curContext;
    curContext = null;
    try {
      boolean blocked = desc.hasBlockExternalData();
      if (blocked) bin.setBlockDataMode(true);
      if (obj != null) {
        try {
          obj.readExternal(this);
        } catch (ClassNotFoundException ex) {
          handles.markException(passHandle, ex);
        }
      }
      if (blocked) skipCustomData();
    } finally {
      curContext = oldContext;
    }
  }

  private void readSerialData(Object obj, ObjectStreamClass desc) throws IOException {
    List<ObjectStreamClass.Slot> slots = desc.layout();
    for (ObjectStreamClass.Slot slot : slots) {
      final ObjectStreamClass slotDesc = slot.desc;
      if (slot.hasData) {
        if (obj == null || handles.lookupException(passHandle) != null) {
          defaultReadFields(null, slotDesc);   // the values, read past
        } else if (slotDesc.hasReadObjectMethod()) {
          Context oldContext = curContext;
          try {
            curContext = new Context(obj, slotDesc);
            bin.setBlockDataMode(true);
            try {
              slotDesc.meta.readObject(obj, this);
            } catch (ClassNotFoundException ex) {
              handles.markException(passHandle, ex);
            } catch (IOException | RuntimeException | Error e) {
              throw e;
            } catch (Exception e) {
              throw (IOException) new IOException(e.toString()).initCause(e);
            }
          } finally {
            curContext.used = true;
            curContext = oldContext;
          }
          defaultDataEnd = false;
        } else {
          defaultReadFields(obj, slotDesc);
        }
        if (slotDesc.hasWriteObjectData()) skipCustomData();
        else bin.setBlockDataMode(false);
      } else {
        if (obj != null && slotDesc.hasReadObjectNoDataMethod() && handles.lookupException(passHandle) == null) {
          final Object o = obj;
          ObjectOutputStream.invoke(() -> {
            slotDesc.meta.readObjectNoData(o);
            return null;
          });
        }
      }
    }
  }

  /** past the rest of a class's custom data (objects included) to its TC_ENDBLOCKDATA */
  private void skipCustomData() throws IOException {
    int oldHandle = passHandle;
    for (;;) {
      if (bin.getBlockDataMode()) {
        bin.skipBlockData();
        bin.setBlockDataMode(false);
      }
      switch (bin.peekByte()) {
        case TC_BLOCKDATA:
        case TC_BLOCKDATALONG:
          bin.setBlockDataMode(true);
          break;
        case TC_ENDBLOCKDATA:
          bin.readByte();
          passHandle = oldHandle;
          return;
        default:
          readObject0(false);
          break;
      }
    }
  }

  private void defaultReadFields(Object obj, ObjectStreamClass desc) throws IOException {
    byte[] primVals = new byte[desc.primDataSize];
    bin.readFully(primVals, 0, primVals.length);
    int objHandle = passHandle;
    ObjectStreamField[] fields = desc.fields;
    Object[] objVals = new Object[desc.numObjFields];
    int numPrimFields = fields.length - objVals.length;
    for (int i = 0; i < objVals.length; i++) {
      ObjectStreamField f = fields[numPrimFields + i];
      objVals[i] = readObject0(f.isUnshared());
      handles.markDependency(objHandle, passHandle);
    }
    passHandle = objHandle;
    if (obj == null || desc.meta == null || desc.map == null) return;
    try {
      for (int i = 0; i < fields.length; i++) {
        int j = desc.map[i];
        if (j < 0) continue;
        ObjectStreamField f = fields[i];
        desc.meta.set(obj, j, f.isPrimitive() ? prim(primVals, f) : objVals[f.getOffset()]);
      }
    } catch (IOException | RuntimeException e) {
      throw e;
    } catch (Exception e) {
      throw (IOException) new IOException(e.toString()).initCause(e);
    }
  }

  /** a primitive field's value from the bytes */
  static Object prim(byte[] b, ObjectStreamField f) {
    int off = f.getOffset();
    switch (f.getTypeCode()) {
      case 'Z': return b[off] != 0;
      case 'B': return b[off];
      case 'C': return (char) getShort(b, off);
      case 'S': return (short) getShort(b, off);
      case 'I': return getInt(b, off);
      case 'F': return Float.intBitsToFloat(getInt(b, off));
      case 'J': return getLong(b, off);
      case 'D': return Double.longBitsToDouble(getLong(b, off));
      default: throw new InternalError();
    }
  }
  static int getShort(byte[] b, int off) { return ((b[off] & 0xFF) << 8) | (b[off + 1] & 0xFF); }
  static int getInt(byte[] b, int off) { return ((b[off] & 0xFF) << 24) | ((b[off + 1] & 0xFF) << 16) | ((b[off + 2] & 0xFF) << 8) | (b[off + 3] & 0xFF); }
  static long getLong(byte[] b, int off) { return ((long) getInt(b, off) << 32) | (getInt(b, off + 4) & 0xFFFFFFFFL); }

  private IOException readFatalException() throws IOException {
    if (bin.readByte() != TC_EXCEPTION) throw new InternalError();
    clear();
    byte tc = bin.peekByte();
    if (tc != TC_OBJECT && tc != TC_REFERENCE) throw new StreamCorruptedException(String.format("invalid type code: %02X", tc));
    Object ex = readObject0(false);
    return ex instanceof IOException ? (IOException) ex : new IOException(String.valueOf(ex));
  }

  private void handleReset() throws StreamCorruptedException {
    if (depth > 0) throw new StreamCorruptedException("unexpected reset; recursion depth: " + depth);
    clear();
  }

  // ================================================================ GetField

  /** java.io.ObjectInputStream.GetField */
  public abstract static class GetField {
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public GetField(a2w.Hidden hidden) { }
    public GetField() { }
    public abstract ObjectStreamClass getObjectStreamClass();
    public abstract boolean defaulted(String name) throws IOException;
    public abstract boolean get(String name, boolean val) throws IOException;
    public abstract byte get(String name, byte val) throws IOException;
    public abstract char get(String name, char val) throws IOException;
    public abstract short get(String name, short val) throws IOException;
    public abstract int get(String name, int val) throws IOException;
    public abstract long get(String name, long val) throws IOException;
    public abstract float get(String name, float val) throws IOException;
    public abstract double get(String name, double val) throws IOException;
    public abstract Object get(String name, Object val) throws IOException, ClassNotFoundException;
  }

  private final class GetFieldImpl extends GetField {
    private final ObjectStreamClass desc;
    private final byte[] primVals;
    private final Object[] objVals;
    private final int[] objHandles;

    GetFieldImpl(ObjectStreamClass desc) {
      this.desc = desc;
      primVals = new byte[desc.primDataSize];
      objVals = new Object[desc.numObjFields];
      objHandles = new int[objVals.length];
    }
    public ObjectStreamClass getObjectStreamClass() { return desc; }
    public boolean defaulted(String name) throws IOException { return offset(name, null) < 0; }
    public boolean get(String name, boolean val) throws IOException {
      int off = offset(name, Boolean.TYPE);
      return off >= 0 ? primVals[off] != 0 : val;
    }
    public byte get(String name, byte val) throws IOException {
      int off = offset(name, Byte.TYPE);
      return off >= 0 ? primVals[off] : val;
    }
    public char get(String name, char val) throws IOException {
      int off = offset(name, Character.TYPE);
      return off >= 0 ? (char) getShort(primVals, off) : val;
    }
    public short get(String name, short val) throws IOException {
      int off = offset(name, Short.TYPE);
      return off >= 0 ? (short) getShort(primVals, off) : val;
    }
    public int get(String name, int val) throws IOException {
      int off = offset(name, Integer.TYPE);
      return off >= 0 ? getInt(primVals, off) : val;
    }
    public float get(String name, float val) throws IOException {
      int off = offset(name, Float.TYPE);
      return off >= 0 ? Float.intBitsToFloat(getInt(primVals, off)) : val;
    }
    public long get(String name, long val) throws IOException {
      int off = offset(name, Long.TYPE);
      return off >= 0 ? getLong(primVals, off) : val;
    }
    public double get(String name, double val) throws IOException {
      int off = offset(name, Double.TYPE);
      return off >= 0 ? Double.longBitsToDouble(getLong(primVals, off)) : val;
    }
    public Object get(String name, Object val) throws IOException, ClassNotFoundException {
      int off = offset(name, Object.class);
      if (off < 0) return val;
      int objHandle = objHandles[off];
      handles.markDependency(passHandle, objHandle);
      ClassNotFoundException ex = handles.lookupException(objHandle);
      if (ex != null) throw ex;
      return objVals[off];
    }

    void readFields() throws IOException {
      bin.readFully(primVals, 0, primVals.length);
      int oldHandle = passHandle;
      ObjectStreamField[] fields = desc.fields;
      int numPrimFields = fields.length - objVals.length;
      for (int i = 0; i < objVals.length; i++) {
        objVals[i] = readObject0(fields[numPrimFields + i].isUnshared());
        objHandles[i] = passHandle;
      }
      passHandle = oldHandle;
    }

    /** the field's offset; -1 when the stream lacks a field the local class has */
    private int offset(String name, Class<?> type) {
      ObjectStreamField field = desc.field(name, type);
      if (field != null) return field.getOffset();
      ObjectStreamClass local = desc.cl == null ? null : ObjectStreamClass.lookup(desc.cl, true);
      if (local != null && local.field(name, type) != null) return -1;
      throw new IllegalArgumentException("no such field " + name + " with type " + type);
    }
  }

  // ================================================================ handles and validations

  /** the objects read so far by handle, and which of them a missing class spoils */
  private static final class HandleTable {
    private final ArrayList<Object> objs = new ArrayList<>();
    private final ArrayList<ClassNotFoundException> exs = new ArrayList<>();

    int assign(Object obj) {
      objs.add(obj);
      exs.add(null);
      return objs.size() - 1;
    }
    void setObject(int handle, Object obj) { if (handle >= 0) objs.set(handle, obj); }
    Object lookupObject(int handle) { return handle >= 0 && exs.get(handle) == null ? objs.get(handle) : null; }
    ClassNotFoundException lookupException(int handle) { return handle >= 0 ? exs.get(handle) : null; }
    void markException(int handle, ClassNotFoundException ex) {
      if (handle >= 0 && exs.get(handle) == null) exs.set(handle, ex);
    }
    /** an object that holds another holds its missing class too */
    void markDependency(int dependent, int target) {
      if (dependent < 0 || target < 0) return;
      ClassNotFoundException ex = exs.get(target);
      if (ex != null) markException(dependent, ex);
    }
    void finish(int handle) { }
    int size() { return objs.size(); }
    void clear() {
      objs.clear();
      exs.clear();
    }
  }

  private static final class ValidationList {
    private final List<Object[]> list = new ArrayList<>();
    void register(ObjectInputValidation obj, int priority) throws InvalidObjectException {
      if (obj == null) throw new InvalidObjectException("null callback");
      int i = 0;
      while (i < list.size() && (Integer) list.get(i)[1] >= priority) i++;
      list.add(i, new Object[] {obj, priority});
    }
    void doCallbacks() throws InvalidObjectException {
      try {
        while (!list.isEmpty()) ((ObjectInputValidation) list.remove(0)[0]).validateObject();
      } finally {
        list.clear();
      }
    }
    void clear() { list.clear(); }
  }

  // ================================================================ block data

  /** a stream with one byte of look-ahead */
  private static final class PeekInputStream {
    private final InputStream in;
    private int peekb = -1;
    PeekInputStream(InputStream in) { this.in = in; }
    int peek() throws IOException { return peekb >= 0 ? peekb : (peekb = in.read()); }
    int read() throws IOException {
      if (peekb >= 0) {
        int v = peekb;
        peekb = -1;
        return v;
      }
      return in.read();
    }
    int read(byte[] b, int off, int len) throws IOException {
      if (len == 0) return 0;
      if (peekb < 0) return in.read(b, off, len);
      b[off++] = (byte) peekb;
      len--;
      peekb = -1;
      int n = in.read(b, off, len);
      return n >= 0 ? n + 1 : 1;
    }
    void readFully(byte[] b, int off, int len) throws IOException {
      int n = 0;
      while (n < len) {
        int count = read(b, off + n, len - n);
        if (count < 0) throw new EOFException();
        n += count;
      }
    }
    long skip(long n) throws IOException {
      if (n <= 0) return 0;
      int skipped = 0;
      if (peekb >= 0) {
        peekb = -1;
        skipped++;
        n--;
      }
      return skipped + in.skip(n);
    }
    int available() throws IOException { return in.available() + (peekb >= 0 ? 1 : 0); }
    void close() throws IOException { in.close(); }
  }

  /** the stream under the protocol: in block-data mode, reads see the contents of TC_BLOCKDATA blocks, and the end of
   *  block data (anything else) as the end of the stream */
  private final class BlockDataInputStream {
    private final PeekInputStream in;
    private boolean blkmode;
    /** bytes left in the current block; -1: at the end of block data */
    private int remain;

    BlockDataInputStream(InputStream in) { this.in = new PeekInputStream(in); }

    boolean setBlockDataMode(boolean newmode) throws IOException {
      if (blkmode == newmode) return blkmode;
      if (newmode) {
        remain = 0;
      } else if (remain > 0) {
        throw new IllegalStateException("unread block data");
      }
      blkmode = newmode;
      return !blkmode;
    }
    boolean getBlockDataMode() { return blkmode; }

    /** in block-data mode: the next block's header if the current one is used up (false: no more block data) */
    private boolean refill() throws IOException {
      while (remain == 0) {
        int tc = in.peek();
        if (tc == TC_BLOCKDATA) {
          in.read();
          int len = in.read();
          if (len < 0) throw new StreamCorruptedException("unexpected EOF while reading block data header");
          remain = len;
        } else if (tc == TC_BLOCKDATALONG) {
          in.read();
          byte[] h = new byte[4];
          in.readFully(h, 0, 4);
          int len = getInt(h, 0);
          if (len < 0) throw new StreamCorruptedException("illegal block data header length: " + len);
          remain = len;
        } else if (tc == TC_RESET) {
          in.read();
          handleReset();
        } else {
          if (tc < 0) throw new StreamCorruptedException(String.format("unexpected EOF in middle of data block"));
          return false;
        }
      }
      return remain > 0;
    }
    int currentBlockRemaining() { return blkmode ? Math.max(remain, 0) : 0; }
    /** the next byte (block data: after reading the next block's header) without consuming it */
    int peek() throws IOException {
      if (blkmode) {
        if (remain == 0 && !refill()) return -1;
        return in.peek();
      }
      return in.peek();
    }
    byte peekByte() throws IOException {
      int v = peek();
      if (v < 0) throw new EOFException();
      return (byte) v;
    }

    int read() throws IOException {
      if (blkmode) {
        if (remain == 0 && !refill()) return -1;
        remain--;
        return in.read();
      }
      return in.read();
    }
    int read(byte[] b, int off, int len) throws IOException {
      if (len == 0) return 0;
      if (blkmode) {
        if (remain == 0 && !refill()) return -1;
        int n = in.read(b, off, Math.min(len, remain));
        if (n < 0) throw new StreamCorruptedException("unexpected EOF in middle of data block");
        remain -= n;
        return n;
      }
      return in.read(b, off, len);
    }
    void readFully(byte[] b, int off, int len) throws IOException {
      while (len > 0) {
        int n = read(b, off, len);
        if (n < 0) throw new EOFException();
        off += n;
        len -= n;
      }
    }
    void skipFully(long n) throws IOException {
      byte[] skip = new byte[(int) Math.min(n, 4096)];
      while (n > 0) {
        int k = read(skip, 0, (int) Math.min(n, skip.length));
        if (k < 0) throw new EOFException();
        n -= k;
      }
    }
    /** the rest of the block data */
    void skipBlockData() throws IOException {
      if (!blkmode) throw new IllegalStateException("not in block data mode");
      while (refill()) {
        long k = in.skip(remain);
        if (k <= 0) {
          if (in.read() < 0) throw new EOFException();
          k = 1;
        }
        remain -= (int) k;
      }
    }
    int available() throws IOException {
      if (blkmode) {
        if (remain == 0) {
          if (in.available() == 0) return 0;
          if (!refill()) return 0;
        }
        return Math.min(remain, in.available());
      }
      return in.available();
    }
    int skipBytes(int len) throws IOException {
      int n = 0;
      while (n < len) {
        int c = read();
        if (c < 0) break;
        n++;
      }
      return n;
    }
    byte readByte() throws IOException {
      int v = read();
      if (v < 0) throw new EOFException();
      return (byte) v;
    }
    int readUnsignedByte() throws IOException {
      int v = read();
      if (v < 0) throw new EOFException();
      return v;
    }
    short readShort() throws IOException { return (short) readUnsignedShort(); }
    int readUnsignedShort() throws IOException {
      byte[] b = new byte[2];
      readFully(b, 0, 2);
      return getShort(b, 0);
    }
    int readInt() throws IOException {
      byte[] b = new byte[4];
      readFully(b, 0, 4);
      return getInt(b, 0);
    }
    long readLong() throws IOException {
      byte[] b = new byte[8];
      readFully(b, 0, 8);
      return getLong(b, 0);
    }
    String readUTF() throws IOException { return readUTFBody(readUnsignedShort()); }
    String readLongUTF() throws IOException { return readUTFBody(readLong()); }
    private String readUTFBody(long utflen) throws IOException {
      StringBuilder sb = new StringBuilder((int) Math.min(utflen, 0xFFFF));
      while (utflen > 0) {
        int b1 = readUnsignedByte();
        utflen--;
        switch (b1 >> 4) {
          case 0: case 1: case 2: case 3: case 4: case 5: case 6: case 7:
            sb.append((char) b1);
            break;
          case 12: case 13: {
            if (utflen < 1) throw new UTFDataFormatException();
            int b2 = readUnsignedByte();
            utflen--;
            if ((b2 & 0xC0) != 0x80) throw new UTFDataFormatException();
            sb.append((char) (((b1 & 0x1F) << 6) | (b2 & 0x3F)));
            break;
          }
          case 14: {
            if (utflen < 2) throw new UTFDataFormatException();
            int b2 = readUnsignedByte(), b3 = readUnsignedByte();
            utflen -= 2;
            if ((b2 & 0xC0) != 0x80 || (b3 & 0xC0) != 0x80) throw new UTFDataFormatException();
            sb.append((char) (((b1 & 0x0F) << 12) | ((b2 & 0x3F) << 6) | (b3 & 0x3F)));
            break;
          }
          default:
            throw new UTFDataFormatException();
        }
      }
      return sb.toString();
    }
    String readLine() throws IOException {
      StringBuilder sb = new StringBuilder();
      int c = read();
      if (c < 0) return null;
      while (c >= 0 && c != '\n') {
        if (c == '\r') {
          if (peek() == '\n') read();
          break;
        }
        sb.append((char) c);
        c = read();
      }
      return sb.toString();
    }
    void close() throws IOException {
      if (blkmode) remain = 0;
      in.close();
    }
  }
}
