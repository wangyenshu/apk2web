package a2w.jdk.io;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What serialization knows of a local class: its name in streams, serialVersionUID, flags, serializable fields and
 * how to read and write them, its private writeObject/readObject methods, writeReplace/readResolve, and how to make an
 * instance to read into. There is no reflection over arbitrary classes on the page, so the linker registers the app's
 * Serializable classes (app(), from the generated a2w.gen.Reflect) and SerialCodecs gives the JDK classes' forms.
 * Not part of the API.
 */
public abstract class SerialMeta {
  final String name;
  final Class<?> cls;
  final byte flags;
  long suid;
  /** serializable fields: sorted, with offsets */
  ObjectStreamField[] fields;
  /** the next serializable superclass's (null at the top) */
  private SerialMeta superMeta;
  private boolean superKnown;
  /** Class.getModifiers()'s PUBLIC bit, for array descriptors' serialVersionUID */
  boolean isPublic = true;

  protected SerialMeta(String name, Class<?> cls, int flags, long suid, ObjectStreamField[] fields) {
    this.name = name;
    this.cls = cls;
    this.flags = (byte) flags;
    this.suid = suid;
    setFields(fields);
  }

  final void setFields(ObjectStreamField[] fs) {
    fields = fs == null ? new ObjectStreamField[0] : fs.clone();
    Arrays.sort(fields);
    offsets(fields);
  }
  /** primitive fields at byte offsets, object fields at indexes */
  static int[] offsets(ObjectStreamField[] fields) {
    int prim = 0, obj = 0;
    for (ObjectStreamField f : fields) {
      switch (f.getTypeCode()) {
        case 'Z': case 'B': f.offset(prim++); break;
        case 'C': case 'S': f.offset(prim); prim += 2; break;
        case 'I': case 'F': f.offset(prim); prim += 4; break;
        case 'J': case 'D': f.offset(prim); prim += 8; break;
        default: f.offset(obj++);
      }
    }
    return new int[] {prim, obj};
  }

  final boolean serializable() { return (flags & ObjectStreamConstants.SC_SERIALIZABLE) != 0; }
  final boolean externalizable() { return (flags & ObjectStreamConstants.SC_EXTERNALIZABLE) != 0; }
  final boolean isEnum() { return (flags & ObjectStreamConstants.SC_ENUM) != 0; }
  boolean hasWriteObject() { return (flags & ObjectStreamConstants.SC_WRITE_METHOD) != 0; }

  /** fields[i]'s value in obj (boxed) */
  Object get(Object obj, int i) throws Exception { throw new java.io.InvalidClassException(name, "no field " + fields[i].getName()); }
  /** sets fields[i] in obj */
  void set(Object obj, int i, Object v) throws Exception { }
  /** whether fields[i] is a real field of the class (one of serialPersistentFields may not be) */
  boolean hasField(int i) { return true; }
  void writeObject(Object obj, ObjectOutputStream out) throws Exception { out.defaultWriteObject(); }
  boolean hasReadObject() { return false; }
  void readObject(Object obj, ObjectInputStream in) throws Exception { in.defaultReadObject(); }
  boolean hasReadObjectNoData() { return false; }
  void readObjectNoData(Object obj) throws Exception { }
  boolean hasWriteReplace() { return false; }
  Object writeReplace(Object obj) throws Exception { return obj; }
  boolean hasReadResolve() { return false; }
  Object readResolve(Object obj) throws Exception { return obj; }
  /** whether newInstance can make an object of this class to read into */
  boolean instantiable() { return false; }
  /** an object to read into: the first non-serializable superclass's no-argument constructor has run (Externalizable:
   *  the class's own public one) */
  Object newInstance() throws Exception { throw new java.io.InvalidClassException(name, "no valid constructor"); }
  /** an enum's constants */
  Object[] enumConstants() { return new Object[0]; }
  /** the name of the next serializable superclass, for metas without a local superclass to look at (codecs) */
  String superName() { return null; }

  final SerialMeta superMeta() {
    if (!superKnown) {
      String sn = superName();
      if (sn != null) {
        superMeta = named(sn);
      } else if (cls != null && !isEnum()) {
        for (Class<?> k = cls.getSuperclass(); k != null; k = k.getSuperclass()) {
          SerialMeta m = of(k);
          if (m != null) {
            if (m.serializable() && !m.isEnum()) superMeta = m;
            break;
          }
          if (!java.io.Serializable.class.isAssignableFrom(k)) break;
        }
      }
      superKnown = true;
    }
    return superMeta;
  }

  int fieldIndex(String fname) {
    for (int i = 0; i < fields.length; i++) if (fields[i].getName().equals(fname)) return i;
    return -1;
  }

  // ================================================================ registry

  private static final Map<Class<?>, SerialMeta> BY_CLASS = new HashMap<>();
  private static final Map<String, SerialMeta> BY_NAME = new HashMap<>();
  private static boolean ready;

  private static void ensure() {
    synchronized (BY_CLASS) {
      if (ready) return;
      ready = true;
    }
    SerialCodecs.install();
    a2w.Reflection.known("");   // the generated registrations (app())
  }

  /** a JDK class's form, or a local class the runtime describes itself */
  static void register(SerialMeta m, Class<?>... more) {
    synchronized (BY_CLASS) {
      if (m.cls != null) BY_CLASS.putIfAbsent(m.cls, m);
      for (Class<?> c : more) BY_CLASS.putIfAbsent(c, m);
      BY_NAME.putIfAbsent(m.name, m);
    }
  }
  /** what serialization knows of c (null: nothing) */
  static SerialMeta of(Class<?> c) {
    ensure();
    synchronized (BY_CLASS) {
      return BY_CLASS.get(c);
    }
  }
  /** a form by its stream name (JDK classes) */
  static SerialMeta named(String name) {
    ensure();
    synchronized (BY_CLASS) {
      return BY_NAME.get(name);
    }
  }

  /** the class's name in streams: the JDK's for the runtime's renamed JDK classes */
  static String streamName(Class<?> c) {
    if (c.isArray()) {
      Class<?> comp = c.getComponentType();
      if (comp.isPrimitive()) return "[" + ObjectStreamField.signatureOf(comp);
      if (comp.isArray()) return "[" + streamName(comp);
      return "[L" + streamName(comp) + ";";
    }
    SerialMeta m = of(c);
    if (m != null) return m.name;
    return jdkName(c.getName());
  }
  /** a2w.jdk.* names back to the JDK's */
  static String jdkName(String n) {
    if (n.startsWith("a2w.jdk.sec.")) return "java.security." + n.substring(12);
    if (n.startsWith("a2w.jdk.crypto.")) return "javax.crypto." + n.substring(15);
    if (n.startsWith("a2w.jdk.javax.")) return "javax." + n.substring(14);
    if (n.startsWith("a2w.jdkx.")) return n.substring(9);
    if (n.startsWith("a2w.jdk.")) return "java." + n.substring(8);
    return n;
  }

  /** a class by its stream name: primitives, arrays, the JDK classes with forms here, and the app's classes */
  static Class<?> resolve(String name) throws ClassNotFoundException {
    Class<?> p = primitive(name);
    if (p != null) return p;
    if (name.startsWith("[")) {
      int dims = 0;
      while (name.charAt(dims) == '[') dims++;
      Class<?> comp;
      String rest = name.substring(dims);
      if (rest.length() == 1) comp = primitiveOf(rest.charAt(0));
      else if (rest.startsWith("L") && rest.endsWith(";")) comp = resolve(rest.substring(1, rest.length() - 1));
      else throw new ClassNotFoundException(name);
      if (comp == null) throw new ClassNotFoundException(name);
      Class<?> c = comp;
      for (int i = 0; i < dims; i++) c = java.lang.reflect.Array.newInstance(c, 0).getClass();
      return c;
    }
    SerialMeta m = named(name);
    if (m != null && m.cls != null) return m.cls;
    Class<?> j = JDK_TYPES.get(name);
    if (j != null) return j;
    try {
      return a2w.Reflection.forName(name);
    } catch (ClassNotFoundException e) {
      if (name.startsWith("java.")) {
        try {
          return a2w.Reflection.forName("a2w.jdk." + name.substring(5));
        } catch (ClassNotFoundException e2) {
          // not here either
        }
      }
      throw e;
    }
  }
  /** JDK types that appear in streams as array components or field types without a form of their own */
  private static final Map<String, Class<?>> JDK_TYPES = new HashMap<>();
  static {
    for (Class<?> c : new Class<?>[] {Object.class, Comparable.class, CharSequence.class, Cloneable.class, java.io.Serializable.class, Iterable.class, Runnable.class,
        java.util.Collection.class, java.util.List.class, java.util.Set.class, java.util.Map.class, java.util.Map.Entry.class, java.util.Queue.class,
        java.util.Deque.class, java.util.SortedMap.class, java.util.SortedSet.class, java.util.Comparator.class, java.util.RandomAccess.class})
      JDK_TYPES.put(c.getName(), c);
  }
  static Class<?> primitive(String name) {
    switch (name) {
      case "boolean": return Boolean.TYPE;
      case "byte": return Byte.TYPE;
      case "char": return Character.TYPE;
      case "short": return Short.TYPE;
      case "int": return Integer.TYPE;
      case "long": return Long.TYPE;
      case "float": return Float.TYPE;
      case "double": return Double.TYPE;
      case "void": return Void.TYPE;
      default: return null;
    }
  }
  static Class<?> primitiveOf(char c) {
    switch (c) {
      case 'Z': return Boolean.TYPE;
      case 'B': return Byte.TYPE;
      case 'C': return Character.TYPE;
      case 'S': return Short.TYPE;
      case 'I': return Integer.TYPE;
      case 'J': return Long.TYPE;
      case 'F': return Float.TYPE;
      case 'D': return Double.TYPE;
      default: return null;
    }
  }

  // ================================================================ the app's classes (registered by the linker)

  /**
   * An app class (from the generated a2w.gen.Reflect): its instance fields as "name signature id modifiers" lines
   * (signatures in the JDK's names), its serialVersionUID, the SC_* flags, the allocation id (0: no
   * valid constructor), the class's modifiers, and the ids of its serialization methods (0: none): writeObject,
   * readObject, readObjectNoData, writeReplace, readResolve, the serialPersistentFields getter, and values() for an
   * enum.
   */
  public static void app(Class<?> c, String spec, long suid, int flags, int alloc, int classMods, int writeObject, int readObject,
      int readObjectNoData, int writeReplace, int readResolve, int persistentFields, int values) {
    AppMeta m = new AppMeta(c, spec, suid, flags, alloc, writeObject, readObject, readObjectNoData, writeReplace, readResolve, persistentFields, values);
    m.isPublic = (classMods & 1) != 0;
    synchronized (BY_CLASS) {
      BY_CLASS.put(c, m);
    }
  }

  static final class AppMeta extends SerialMeta {
    private final int alloc, writeObject, readObject, readObjectNoData, writeReplace, readResolve, values;
    /** the field ids of fields[i] (0: not a real field) */
    private int[] ids;
    private final String spec;
    private final int persistentFields;
    private boolean fieldsKnown;

    AppMeta(Class<?> c, String spec, long suid, int flags, int alloc, int writeObject, int readObject, int readObjectNoData,
        int writeReplace, int readResolve, int persistentFields, int values) {
      super(c.getName(), c, flags, suid, null);
      this.spec = spec;
      this.alloc = alloc;
      this.writeObject = writeObject;
      this.readObject = readObject;
      this.readObjectNoData = readObjectNoData;
      this.writeReplace = writeReplace;
      this.readResolve = readResolve;
      this.persistentFields = persistentFields;
      this.values = values;
    }

    /** the serializable fields: serialPersistentFields when the class declares them, else its non-static,
     *  non-transient fields (resolved on first use: serialPersistentFields is a static the class initializes) */
    private void fields() {
      if (fieldsKnown) return;
      fieldsKnown = true;
      List<String[]> real = new ArrayList<>();
      if (spec != null && !spec.isEmpty())
        for (String e : spec.split("\n")) {
          String[] p = e.split(" ");
          if (p.length == 4) real.add(p);
        }
      List<ObjectStreamField> fs = new ArrayList<>();
      List<Integer> fids = new ArrayList<>();
      if (externalizable() || isEnum()) real.clear();   // an Externalizable class writes itself: no fields
      ObjectStreamField[] persistent = null;
      if (persistentFields > 0) {
        Object v = a2w.gen.Reflect.fieldGet(persistentFields, null);
        if (v instanceof ObjectStreamField[]) persistent = (ObjectStreamField[]) v;
      }
      if (persistent != null) {
        for (ObjectStreamField pf : persistent) {
          int id = 0;   // the real field of that name and type, if any
          for (String[] r : real)
            if (r[0].equals(pf.getName()) && r[1].equals(pf.signature()) && (Integer.parseInt(r[3]) & 8) == 0) id = Integer.parseInt(r[2]);
          fs.add(new ObjectStreamField(pf.getName(), pf.signature(), pf.isUnshared()));
          fids.add(id);
        }
      } else {
        for (String[] r : real) {
          int mods = Integer.parseInt(r[3]);
          if ((mods & 0x88) != 0) continue;   // static, transient
          fs.add(new ObjectStreamField(r[0], r[1], false));
          fids.add(Integer.parseInt(r[2]));
        }
      }
      // sort the fields and their ids together
      Integer[] order = new Integer[fs.size()];
      for (int i = 0; i < order.length; i++) order[i] = i;
      Arrays.sort(order, (x, y) -> fs.get(x).compareTo(fs.get(y)));
      ObjectStreamField[] sorted = new ObjectStreamField[order.length];
      ids = new int[order.length];
      for (int i = 0; i < order.length; i++) {
        sorted[i] = fs.get(order[i]);
        ids[i] = fids.get(order[i]);
      }
      fields = sorted;
      offsets(fields);
    }
    @Override Object get(Object obj, int i) throws Exception {
      fields();
      if (ids[i] == 0) throw new java.io.InvalidClassException(name, "unmatched serializable field(s) declared");
      return a2w.gen.Reflect.fieldGet(ids[i], obj);
    }
    @Override void set(Object obj, int i, Object v) throws Exception {
      fields();
      if (ids[i] != 0) a2w.gen.Reflect.fieldSet(ids[i], obj, v);
    }
    @Override boolean hasField(int i) {
      fields();
      return ids[i] != 0;
    }
    ObjectStreamField[] fieldList() {
      fields();
      return fields;
    }
    @Override boolean hasWriteObject() { return writeObject != 0; }
    @Override void writeObject(Object obj, ObjectOutputStream out) throws Exception { a2w.gen.Reflect.serialCall(writeObject, obj, out); }
    @Override boolean hasReadObject() { return readObject != 0; }
    @Override void readObject(Object obj, ObjectInputStream in) throws Exception { a2w.gen.Reflect.serialCall(readObject, obj, in); }
    @Override boolean hasReadObjectNoData() { return readObjectNoData != 0; }
    @Override void readObjectNoData(Object obj) throws Exception { a2w.gen.Reflect.serialCall(readObjectNoData, obj, null); }
    @Override boolean hasWriteReplace() { return writeReplace != 0; }
    @Override Object writeReplace(Object obj) throws Exception { return a2w.gen.Reflect.serialCall(writeReplace, obj, null); }
    @Override boolean hasReadResolve() { return readResolve != 0; }
    @Override Object readResolve(Object obj) throws Exception { return a2w.gen.Reflect.serialCall(readResolve, obj, null); }
    @Override boolean instantiable() { return alloc != 0; }
    @Override Object newInstance() throws Exception {
      if (alloc == 0) return super.newInstance();
      return a2w.gen.Reflect.serialNew(alloc);
    }
    @Override Object[] enumConstants() {
      Object v = values == 0 ? null : a2w.gen.Reflect.serialCall(values, null, null);
      return v instanceof Object[] ? (Object[]) v : new Object[0];
    }
  }

  /** the fields, resolved (app classes resolve theirs on first use) */
  ObjectStreamField[] fieldList() { return fields; }
}
