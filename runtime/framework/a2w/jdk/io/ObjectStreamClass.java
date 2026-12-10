package a2w.jdk.io;

import java.io.IOException;
import java.io.InvalidClassException;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * java.io.ObjectStreamClass: a class's serialization descriptor. A local one describes a class of this program (from
 * SerialMeta: the linker's registrations and the JDK classes' forms); one read from a stream is bound to the local class
 * its name resolves to, and maps the stream's fields onto the local class's.
 */
public class ObjectStreamClass implements Serializable {
  private static final long serialVersionUID = -6120832682080437368L;
  public static final ObjectStreamField[] NO_FIELDS = new ObjectStreamField[0];

  String name;
  long suid;
  /** the flags as a stream gave them (stream descriptors) */
  byte streamFlags;
  ObjectStreamField[] fields = NO_FIELDS;
  int primDataSize, numObjFields;
  ObjectStreamClass superDesc;
  Class<?> cl;
  /** the local class's serialization (for a stream descriptor: the class it is bound to) */
  SerialMeta meta;
  ClassNotFoundException resolveEx;
  /** why objects of this class cannot be read (null: they can) */
  String deserializeEx;
  boolean isLocal, serializable, externalizable, isEnum;
  /** a stream descriptor: each field's index in the local class's fields, or -1 */
  int[] map;

  ObjectStreamClass() {}

  public static ObjectStreamClass lookup(Class<?> cl) { return lookup(cl, false); }
  public static ObjectStreamClass lookupAny(Class<?> cl) { return lookup(cl, true); }

  public String getName() { return name; }
  public long getSerialVersionUID() { return suid; }
  public Class<?> forClass() { return cl; }
  public ObjectStreamField[] getFields() { return fields.clone(); }
  public ObjectStreamField getField(String name) { return field(name, null); }
  @Override public String toString() { return name + ": static final long serialVersionUID = " + getSerialVersionUID() + "L;"; }

  /** a field by name and type (null: any; Object.class: any object type) */
  ObjectStreamField field(String fname, Class<?> type) {
    for (ObjectStreamField f : fields) {
      if (!f.getName().equals(fname)) continue;
      if (type == null || type == Object.class && !f.isPrimitive()) return f;
      Class<?> ftype = f.getType();
      if (ftype != null && type.isAssignableFrom(ftype)) return f;
    }
    return null;
  }

  // ================================================================ local descriptors

  private static final Map<Class<?>, ObjectStreamClass> CACHE = new HashMap<>();
  private static final Map<SerialMeta, ObjectStreamClass> BY_META = new HashMap<>();

  static boolean isSerializable(Class<?> cl) {
    if (cl.isArray()) return true;
    SerialMeta m = SerialMeta.of(cl);
    if (m != null) return m.serializable() || m.externalizable();
    return Serializable.class.isAssignableFrom(cl);
  }

  static ObjectStreamClass lookup(Class<?> cl, boolean all) {
    if (cl == null) return null;
    if (!all && !isSerializable(cl)) return null;
    synchronized (CACHE) {
      ObjectStreamClass d = CACHE.get(cl);
      if (d != null) return d;
    }
    ObjectStreamClass d = build(cl);
    synchronized (CACHE) {
      ObjectStreamClass had = CACHE.get(cl);
      if (had != null) return had;
      CACHE.put(cl, d);
      return d;
    }
  }

  static boolean isEnumClass(Class<?> cl) { return cl != Enum.class && Enum.class.isAssignableFrom(cl); }

  private static ObjectStreamClass build(Class<?> cl) {
    ObjectStreamClass d = new ObjectStreamClass();
    d.cl = cl;
    d.isLocal = true;
    if (cl.isArray()) {
      d.name = SerialMeta.streamName(cl);
      d.serializable = true;
      d.suid = arraySuid(cl, d.name);
      d.computeOffsets();
      return d;
    }
    if (cl.isPrimitive()) {
      d.name = cl.getName();
      d.computeOffsets();
      return d;
    }
    if (isEnumClass(cl) && cl.getSuperclass() != null && isEnumClass(cl.getSuperclass())) {
      // an enum constant with a body: its class's descriptor is the enum's (writeEnum uses that one)
      ObjectStreamClass e = lookup(cl.getSuperclass(), true);
      d.name = cl.getName();
      d.isEnum = true;
      d.serializable = true;
      d.superDesc = e;
      d.meta = e.meta;
      d.computeOffsets();
      return d;
    }
    SerialMeta m = SerialMeta.of(cl);
    if (m != null) {
      d.fromMeta(m);
      return d;
    }
    d.name = SerialMeta.streamName(cl);
    if (isEnumClass(cl)) {
      // a JDK enum: its constants by name
      d.isEnum = true;
      d.serializable = true;
      d.superDesc = ofMeta(SerialMeta.named("java.lang.Enum"));
    } else {
      d.serializable = Serializable.class.isAssignableFrom(cl);
      if (d.serializable) d.deserializeEx = "no serialization metadata for this class in this build";
      d.superDesc = cl.getSuperclass() == null ? null : lookup(cl.getSuperclass(), false);
    }
    d.computeOffsets();
    return d;
  }

  /** the descriptor of a local form */
  static ObjectStreamClass ofMeta(SerialMeta m) {
    if (m == null) return null;
    if (m.cls != null) {
      ObjectStreamClass d = lookup(m.cls, true);
      if (d.meta == m) return d;
    }
    synchronized (BY_META) {
      ObjectStreamClass d = BY_META.get(m);
      if (d != null) return d;
      d = new ObjectStreamClass();
      d.cl = m.cls;
      d.isLocal = true;
      d.fromMeta(m);
      BY_META.put(m, d);
      return d;
    }
  }

  private void fromMeta(SerialMeta m) {
    meta = m;
    name = m.name;
    suid = m.suid;
    serializable = m.serializable() || m.externalizable();   // an Externalizable class is Serializable
    externalizable = m.externalizable();
    isEnum = m.isEnum();
    fields = m.fieldList();
    if (isEnum) superDesc = name.equals("java.lang.Enum") ? null : ofMeta(SerialMeta.named("java.lang.Enum"));
    else superDesc = m.superMeta() == null ? null : ofMeta(m.superMeta());
    computeOffsets();
  }

  void computeOffsets() {
    int[] r = SerialMeta.offsets(fields);
    primDataSize = r[0];
    numObjFields = r[1];
  }

  /** an array class's serialVersionUID: SHA-1 of its name and modifiers (arrays have no members to hash) */
  private static long arraySuid(Class<?> cl, String name) {
    Class<?> comp = cl;
    while (comp.isArray()) comp = comp.getComponentType();
    boolean pub = true;
    if (!comp.isPrimitive()) {
      SerialMeta m = SerialMeta.of(comp);
      if (m != null) pub = m.isPublic;
    }
    int mods = (pub ? 0x0001 : 0) | 0x0010 | 0x0400;   // PUBLIC, FINAL, ABSTRACT
    try {
      java.io.ByteArrayOutputStream bout = new java.io.ByteArrayOutputStream();
      java.io.DataOutputStream dout = new java.io.DataOutputStream(bout);
      dout.writeUTF(name);
      dout.writeInt(mods);
      dout.flush();
      byte[] hash = a2w.jdk.MessageDigest.getInstance("SHA").digest(bout.toByteArray());
      long h = 0;
      for (int i = Math.min(hash.length, 8) - 1; i >= 0; i--) h = (h << 8) | (hash[i] & 0xFF);
      return h;
    } catch (Exception e) {
      throw new InternalError(e.toString());
    }
  }

  // ================================================================ what the streams ask

  boolean hasWriteObjectData() {
    if (isLocal) return meta != null && meta.hasWriteObject();
    return (streamFlags & ObjectStreamConstants.SC_WRITE_METHOD) != 0;
  }
  boolean hasBlockExternalData() {
    return isLocal || (streamFlags & ObjectStreamConstants.SC_BLOCK_DATA) != 0;
  }
  boolean hasReadObjectMethod() { return meta != null && meta.hasReadObject(); }
  boolean hasReadObjectNoDataMethod() { return meta != null && meta.hasReadObjectNoData(); }
  boolean hasWriteReplaceMethod() { return meta != null && meta.hasWriteReplace(); }
  boolean hasReadResolveMethod() { return meta != null && meta.hasReadResolve(); }
  boolean isInstantiable() { return meta != null && meta.instantiable(); }

  /** before writing an object of this class */
  void checkSerialize() throws IOException {
    if (!serializable && !externalizable && !isEnum && !(cl != null && cl.isArray())) throw new a2w.jdk.io.NotSerializableException(name);
    if (meta == null && !isEnum && !(cl != null && cl.isArray())) throw new a2w.jdk.io.NotSerializableException(name);
  }
  /** before reading an object of this class */
  void checkDeserialize() throws InvalidClassException {
    if (deserializeEx != null) throw new InvalidClassException(name, deserializeEx);
  }

  /** the descriptor written for a class: its name, serialVersionUID, flags and fields */
  void writeNonProxy(ObjectOutputStream out) throws IOException {
    out.writeUTF(name);
    out.writeLong(getSerialVersionUID());
    byte flags = 0;
    if (isLocal) {
      if (externalizable) {
        flags |= ObjectStreamConstants.SC_EXTERNALIZABLE;
        if (out.protocol() != ObjectStreamConstants.PROTOCOL_VERSION_1) flags |= ObjectStreamConstants.SC_BLOCK_DATA;
      } else if (serializable) {
        flags |= ObjectStreamConstants.SC_SERIALIZABLE;
      }
      if (hasWriteObjectData()) flags |= ObjectStreamConstants.SC_WRITE_METHOD;
      if (isEnum) flags |= ObjectStreamConstants.SC_ENUM;
    } else {
      flags = streamFlags;
    }
    out.writeByte(flags);
    out.writeShort(fields.length);
    for (ObjectStreamField f : fields) {
      out.writeByte(f.getTypeCode());
      out.writeUTF(f.getName());
      if (!f.isPrimitive()) out.writeTypeString(f.getTypeString());
    }
  }

  /** a descriptor as the stream gives it */
  void readNonProxy(ObjectInputStream in) throws IOException, ClassNotFoundException {
    name = in.readUTF();
    suid = in.readLong();
    byte flags = in.readByte();
    streamFlags = flags;
    externalizable = (flags & ObjectStreamConstants.SC_EXTERNALIZABLE) != 0;
    boolean sflag = (flags & ObjectStreamConstants.SC_SERIALIZABLE) != 0;
    if (externalizable && sflag) throw new InvalidClassException(name, "serializable and externalizable flags conflict");
    serializable = externalizable || sflag;
    isEnum = (flags & ObjectStreamConstants.SC_ENUM) != 0;
    if (isEnum && suid != 0L) throw new InvalidClassException(name, "enum descriptor has non-zero serialVersionUID: " + suid);
    int numFields = in.readShort();
    if (isEnum && numFields != 0) throw new InvalidClassException(name, "enum descriptor has non-zero field count: " + numFields);
    fields = numFields > 0 ? new ObjectStreamField[numFields] : NO_FIELDS;
    for (int i = 0; i < numFields; i++) {
      char tcode = (char) in.readByte();
      String fname = in.readUTF();
      String signature = tcode == 'L' || tcode == '[' ? in.readTypeString() : String.valueOf(tcode);
      try {
        fields[i] = new ObjectStreamField(fname, signature, false);
      } catch (RuntimeException e) {
        throw (IOException) new InvalidClassException(name, "invalid descriptor for field " + fname).initCause(e);
      }
    }
    computeOffsets();
  }

  /** binds a descriptor read from the stream to its local class (cl: null when it did not resolve) */
  void initNonProxy(ObjectStreamClass model, Class<?> cl, ClassNotFoundException resolveEx, ObjectStreamClass superDesc) throws InvalidClassException {
    name = model.name;
    suid = model.suid;
    streamFlags = model.streamFlags;
    serializable = model.serializable;
    externalizable = model.externalizable;
    isEnum = model.isEnum;
    fields = model.fields;
    primDataSize = model.primDataSize;
    numObjFields = model.numObjFields;
    this.cl = cl;
    this.resolveEx = resolveEx;
    this.superDesc = superDesc;
    if (cl == null) return;
    ObjectStreamClass osc = lookup(cl, true);
    if (model.serializable == osc.serializable && !cl.isArray() && osc.meta != null && suid != osc.getSerialVersionUID())
      throw new InvalidClassException(osc.name, "local class incompatible: stream classdesc serialVersionUID = " + suid
          + ", local class serialVersionUID = " + osc.getSerialVersionUID());
    if (!classNamesEqual(model.name, osc.name) && !cl.isArray())
      throw new InvalidClassException(osc.name, "local class name incompatible with stream class name \"" + model.name + "\"");
    if (model.isEnum != osc.isEnum)
      throw new InvalidClassException(model.isEnum ? "cannot bind enum descriptor to a non-enum class" : "cannot bind non-enum descriptor to an enum class");
    if (!model.isEnum) {
      if (model.serializable == osc.serializable && model.externalizable != osc.externalizable)
        throw new InvalidClassException(osc.name, "Serializable incompatible with Externalizable");
      if (model.serializable != osc.serializable || model.externalizable != osc.externalizable || !(model.serializable || model.externalizable))
        deserializeEx = "class invalid for deserialization";
    }
    if (osc.deserializeEx != null && deserializeEx == null) deserializeEx = osc.deserializeEx;
    meta = osc.meta;
    // the stream's fields onto the local class's
    ObjectStreamField[] local = meta == null ? NO_FIELDS : meta.fieldList();
    map = new int[fields.length];
    for (int i = 0; i < fields.length; i++) {
      ObjectStreamField f = fields[i];
      map[i] = -1;
      for (int j = 0; j < local.length; j++) {
        ObjectStreamField lf = local[j];
        if (!lf.getName().equals(f.getName())) continue;
        if ((f.isPrimitive() || lf.isPrimitive()) && f.getTypeCode() != lf.getTypeCode())
          throw new InvalidClassException(name, "incompatible types for field " + f.getName());
        if (meta.hasField(j)) map[i] = j;
        break;
      }
    }
  }

  private static boolean classNamesEqual(String a, String b) {
    a = a.substring(a.lastIndexOf('.') + 1);
    b = b.substring(b.lastIndexOf('.') + 1);
    return a.equals(b);
  }

  // ================================================================ the classes of an object's data

  /** a class in an object's data: its descriptor, and whether the stream has data for it */
  static final class Slot {
    final ObjectStreamClass desc;
    final boolean hasData;
    Slot(ObjectStreamClass desc, boolean hasData) {
      this.desc = desc;
      this.hasData = hasData;
    }
  }

  /** the stream's classes and the local class's serializable classes, superclasses first; local classes missing from
   *  the stream have no data (readObjectNoData), stream classes missing locally have data to skip */
  List<Slot> layout() throws InvalidClassException {
    List<SerialMeta> localChain = new ArrayList<>();
    for (SerialMeta m = meta; m != null; m = m.superMeta()) {
      if (!m.serializable() || m.isEnum()) break;
      localChain.add(m);
    }
    List<Slot> slots = new ArrayList<>();
    Set<String> names = new HashSet<>();
    int li = 0;
    for (ObjectStreamClass d = this; d != null; d = d.superDesc) {
      if (!names.add(d.name)) throw new InvalidClassException("Circular reference.");
      int match = -1;
      for (int k = li; k < localChain.size(); k++)
        if (localChain.get(k).name.equals(d.name)) {
          match = k;
          break;
        }
      if (match >= 0) {
        for (int k = li; k < match; k++) slots.add(new Slot(ofMeta(localChain.get(k)), false));
        li = match + 1;
      }
      slots.add(new Slot(d, true));
    }
    for (int k = li; k < localChain.size(); k++) slots.add(new Slot(ofMeta(localChain.get(k)), false));
    java.util.Collections.reverse(slots);
    return slots;
  }
}
