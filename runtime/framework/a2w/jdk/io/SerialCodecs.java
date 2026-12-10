package a2w.jdk.io;

import java.io.File;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Hashtable;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Properties;
import java.util.Set;
import java.util.SortedMap;
import java.util.SortedSet;
import java.util.Stack;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.Vector;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * The JDK classes' serialized forms (names, serialVersionUIDs, fields and custom data as the JDK and Android write
 * them), over the page's own implementations of those classes. Immutable values are read into a Holder and made
 * by readResolve. Collections the page's library implements with classes of its own (Collections.emptyList(),
 * unmodifiable and synchronized wrappers, List.of, Arrays.asList, EnumSet) are written in the JDK's forms.
 */
final class SerialCodecs {
  private SerialCodecs() {}

  /** a Throwable's message and cause (the generated a2w.gen.Reflect on the page; a test can put its own) */
  interface ThrowableAccess {
    String message(Throwable t);
    void set(Throwable t, String message, Throwable cause, boolean setCause);
  }
  static ThrowableAccess throwables = new ThrowableAccess() {
    public String message(Throwable t) { return a2w.gen.Reflect.throwableMessage(t); }
    public void set(Throwable t, String message, Throwable cause, boolean setCause) { a2w.gen.Reflect.throwableSet(t, message, cause, setCause); }
  };

  /** the field values of an object being read, for a class made by readResolve */
  static final class Holder {
    final Map<String, Object> v = new HashMap<>();
    Object get(String name) { return v.get(name); }
  }

  interface Get { Object get(Object obj, String field) throws Exception; }
  interface Put { void set(Object obj, String field, Object v) throws Exception; }
  interface Write { void write(Object obj, ObjectOutputStream out) throws Exception; }
  interface Read { void read(Object obj, ObjectInputStream in) throws Exception; }
  interface Make { Object make() throws Exception; }
  interface Swap { Object swap(Object obj) throws Exception; }

  /** a JDK class's form */
  static final class C extends SerialMeta {
    private final String superName;
    Get get;
    Put put;
    Write write;
    Read read;
    Make make;
    Swap resolve, replace;

    C(String name, Class<?> cls, int flags, long suid, String superName, String... fields) {
      super(name, cls, flags, suid, fs(fields));
      this.superName = superName;
    }
    C get(Get g) { get = g; return this; }
    C put(Put p) { put = p; return this; }
    C write(Write w) { write = w; return this; }
    C read(Read r) { read = r; return this; }
    C make(Make m) { make = m; return this; }
    C resolve(Swap r) { resolve = r; return this; }
    C replace(Swap r) { replace = r; return this; }
    /** read into a Holder, made into the value by f */
    C value(Swap f) { make = Holder::new; resolve = o -> o instanceof Holder ? f.swap(o) : o; return this; }

    @Override String superName() { return superName; }
    @Override Object get(Object obj, int i) throws Exception {
      if (get == null) return super.get(obj, i);
      return get.get(obj, fields[i].getName());
    }
    @Override void set(Object obj, int i, Object v) throws Exception {
      if (obj instanceof Holder) ((Holder) obj).v.put(fields[i].getName(), v);
      else if (put != null) put.set(obj, fields[i].getName(), v);
    }
    @Override void writeObject(Object obj, ObjectOutputStream out) throws Exception {
      if (write != null) write.write(obj, out);
      else out.defaultWriteObject();
    }
    @Override boolean hasReadObject() { return read != null; }
    @Override void readObject(Object obj, ObjectInputStream in) throws Exception { read.read(obj, in); }
    @Override boolean instantiable() { return make != null; }
    @Override Object newInstance() throws Exception { return make.make(); }
    @Override boolean hasReadResolve() { return resolve != null; }
    @Override Object readResolve(Object obj) throws Exception { return resolve.swap(obj); }
    @Override boolean hasWriteReplace() { return replace != null; }
    @Override Object writeReplace(Object obj) throws Exception { return replace.swap(obj); }
  }

  /** fields as "I size" or "L comparator Ljava/util/Comparator;" */
  static ObjectStreamField[] fs(String... specs) {
    ObjectStreamField[] f = new ObjectStreamField[specs.length];
    for (int i = 0; i < specs.length; i++) {
      String[] p = specs[i].split(" ");
      f[i] = new ObjectStreamField(p[1], p.length > 2 ? p[2] : p[0], false);
    }
    return f;
  }

  private static final int S = ObjectStreamConstants.SC_SERIALIZABLE, W = ObjectStreamConstants.SC_SERIALIZABLE | ObjectStreamConstants.SC_WRITE_METHOD;
  private static final String OBJ = "Ljava/lang/Object;";

  private static void reg(C c, Class<?>... more) { SerialMeta.register(c, more); }

  static void install() {
    // ---- java.lang
    reg(new C("java.lang.Number", Number.class, S, -8742448824652078965L, null));
    reg(new C("java.lang.Boolean", Boolean.class, S, -3665804199014368530L, null, "Z value").get((o, f) -> o).value(h -> (Boolean) ((Holder) h).get("value")));
    reg(new C("java.lang.Byte", Byte.class, S, -7183698231559129828L, "java.lang.Number", "B value").get((o, f) -> o).value(h -> (Byte) ((Holder) h).get("value")));
    reg(new C("java.lang.Character", Character.class, S, 3786198910865385080L, null, "C value").get((o, f) -> o).value(h -> (Character) ((Holder) h).get("value")));
    reg(new C("java.lang.Short", Short.class, S, 7515723908773894738L, "java.lang.Number", "S value").get((o, f) -> o).value(h -> (Short) ((Holder) h).get("value")));
    reg(new C("java.lang.Integer", Integer.class, S, 1360826667806852920L, "java.lang.Number", "I value").get((o, f) -> o).value(h -> (Integer) ((Holder) h).get("value")));
    reg(new C("java.lang.Long", Long.class, S, 4290774380558885855L, "java.lang.Number", "J value").get((o, f) -> o).value(h -> (Long) ((Holder) h).get("value")));
    reg(new C("java.lang.Float", Float.class, S, -2671257302660747028L, "java.lang.Number", "F value").get((o, f) -> o).value(h -> (Float) ((Holder) h).get("value")));
    reg(new C("java.lang.Double", Double.class, S, -9172774392245257468L, "java.lang.Number", "D value").get((o, f) -> o).value(h -> (Double) ((Holder) h).get("value")));
    reg(new C("java.lang.String", String.class, S, -6849794470754667710L, null));
    reg(new C("java.lang.Enum", Enum.class, ObjectStreamConstants.SC_SERIALIZABLE | ObjectStreamConstants.SC_ENUM, 0L, null));
    reg(new C("java.lang.Class", Class.class, S, 3206093459760846163L, null));
    reg(new C("java.lang.StackTraceElement", StackTraceElement.class, S, 6992337162326171013L, null,
        "I lineNumber", "L declaringClass Ljava/lang/String;", "L fileName Ljava/lang/String;", "L methodName Ljava/lang/String;")
        .get((o, f) -> {
          StackTraceElement e = (StackTraceElement) o;
          switch (f) {
            case "lineNumber": return e.getLineNumber();
            case "declaringClass": return e.getClassName();
            case "fileName": return e.getFileName();
            default: return e.getMethodName();
          }
        })
        .value(o -> {
          Holder h = (Holder) o;
          Integer line = (Integer) h.get("lineNumber");
          return new StackTraceElement(str(h.get("declaringClass")), str(h.get("methodName")), (String) h.get("fileName"), line == null ? -1 : line);
        }));
    reg(new C("java.lang.StringBuilder", StringBuilder.class, W, 4383685877147921099L, null)
        .write((o, out) -> {
          StringBuilder sb = (StringBuilder) o;
          out.defaultWriteObject();
          out.writeInt(sb.length());
          char[] val = new char[Math.max(sb.capacity(), sb.length())];
          sb.getChars(0, sb.length(), val, 0);
          out.writeObject(val);
        })
        .read((o, in) -> {
          in.defaultReadObject();
          int count = in.readInt();
          char[] val = (char[]) in.readObject();
          ((StringBuilder) o).append(val, 0, count);
        })
        .make(StringBuilder::new));
    reg(new C("java.lang.StringBuffer", StringBuffer.class, W, 3388685877147921107L, null, "I count", "Z shared", "[ value [C")
        .write((o, out) -> {
          StringBuffer sb = (StringBuffer) o;
          ObjectOutputStream.PutField pf = out.putFields();
          char[] val = new char[Math.max(sb.capacity(), sb.length())];
          sb.getChars(0, sb.length(), val, 0);
          pf.put("value", val);
          pf.put("count", sb.length());
          pf.put("shared", false);
          out.writeFields();
        })
        .read((o, in) -> {
          ObjectInputStream.GetField gf = in.readFields();
          char[] val = (char[]) gf.get("value", null);
          int count = gf.get("count", 0);
          if (val != null) ((StringBuffer) o).append(val, 0, Math.min(count, val.length));
        })
        .make(StringBuffer::new));

    // ---- exceptions: Throwable's fields, its subclasses' descriptors
    reg(new C("java.lang.Throwable", Throwable.class, W, -3042686055658047285L, null,
        "L cause Ljava/lang/Throwable;", "L detailMessage Ljava/lang/String;", "[ stackTrace [Ljava/lang/StackTraceElement;", "L suppressedExceptions Ljava/util/List;")
        .get((o, f) -> {
          Throwable t = (Throwable) o;
          switch (f) {
            case "cause": return t.getCause() == null ? t : t.getCause();   // a cause never set is the throwable itself
            case "detailMessage": return throwables.message(t);
            case "stackTrace": return t.getStackTrace();
            default: {
              Throwable[] s = t.getSuppressed();
              return s.length == 0 ? Collections.emptyList() : new ArrayList<>(Arrays.asList(s));
            }
          }
        })
        .read((o, in) -> {
          Throwable t = (Throwable) o;
          ObjectInputStream.GetField gf = in.readFields();
          Object cause = gf.get("cause", t);
          String message = (String) gf.get("detailMessage", null);
          Object st = gf.get("stackTrace", null);
          Object sup = gf.get("suppressedExceptions", null);
          throwables.set(t, message, cause instanceof Throwable && cause != t ? (Throwable) cause : null, cause != t);
          if (st instanceof StackTraceElement[]) t.setStackTrace((StackTraceElement[]) st);
          if (sup instanceof List) for (Object s : (List<?>) sup) if (s instanceof Throwable && s != t) t.addSuppressed((Throwable) s);
        })
        .make(Throwable::new));
    exception("java.lang.Exception", Exception.class, -3387516993124229948L, "java.lang.Throwable", Exception::new);
    exception("java.lang.Error", Error.class, 4980196508277280342L, "java.lang.Throwable", Error::new);
    exception("java.lang.RuntimeException", RuntimeException.class, -7034897190745766939L, "java.lang.Exception", RuntimeException::new);
    exception("java.io.IOException", java.io.IOException.class, 7818375828146090155L, "java.lang.Exception", java.io.IOException::new);
    exception("java.lang.IllegalArgumentException", IllegalArgumentException.class, -5365630128856068164L, "java.lang.RuntimeException", IllegalArgumentException::new);
    exception("java.lang.IllegalStateException", IllegalStateException.class, -1848914673093119416L, "java.lang.RuntimeException", IllegalStateException::new);
    exception("java.lang.NullPointerException", NullPointerException.class, 5162710183389028792L, "java.lang.RuntimeException", NullPointerException::new);
    exception("java.lang.UnsupportedOperationException", UnsupportedOperationException.class, -1242599979055084673L, "java.lang.RuntimeException", UnsupportedOperationException::new);
    exception("java.lang.ArithmeticException", ArithmeticException.class, 2256477558314496007L, "java.lang.RuntimeException", ArithmeticException::new);
    exception("java.lang.IndexOutOfBoundsException", IndexOutOfBoundsException.class, 234122996006267687L, "java.lang.RuntimeException", IndexOutOfBoundsException::new);
    exception("java.lang.ArrayIndexOutOfBoundsException", ArrayIndexOutOfBoundsException.class, -5116101128118950844L, "java.lang.IndexOutOfBoundsException", ArrayIndexOutOfBoundsException::new);
    exception("java.lang.StringIndexOutOfBoundsException", StringIndexOutOfBoundsException.class, -6762910422159637258L, "java.lang.IndexOutOfBoundsException", StringIndexOutOfBoundsException::new);
    exception("java.lang.ClassCastException", ClassCastException.class, -9223365651070458532L, "java.lang.RuntimeException", ClassCastException::new);
    exception("java.lang.NumberFormatException", NumberFormatException.class, -2848938806368998894L, "java.lang.IllegalArgumentException", NumberFormatException::new);
    exception("java.lang.NegativeArraySizeException", NegativeArraySizeException.class, -8960118058596991861L, "java.lang.RuntimeException", NegativeArraySizeException::new);
    exception("java.lang.ArrayStoreException", ArrayStoreException.class, -4522193890499838241L, "java.lang.RuntimeException", ArrayStoreException::new);
    exception("java.lang.SecurityException", SecurityException.class, 6878364983674394167L, "java.lang.RuntimeException", SecurityException::new);
    exception("java.lang.InterruptedException", InterruptedException.class, 6700697376100628473L, "java.lang.Exception", InterruptedException::new);
    exception("java.lang.CloneNotSupportedException", CloneNotSupportedException.class, 5195511250079656443L, "java.lang.Exception", CloneNotSupportedException::new);
    exception("java.lang.AssertionError", AssertionError.class, -5013299493970297370L, "java.lang.Error", AssertionError::new);
    exception("java.lang.LinkageError", LinkageError.class, 3579600108157160122L, "java.lang.Error", LinkageError::new);
    exception("java.lang.VirtualMachineError", VirtualMachineError.class, 4161983926571568670L, "java.lang.Error", null);
    exception("java.lang.OutOfMemoryError", OutOfMemoryError.class, 8228564086184010517L, "java.lang.VirtualMachineError", OutOfMemoryError::new);
    exception("java.lang.StackOverflowError", StackOverflowError.class, 8609175038441759607L, "java.lang.VirtualMachineError", StackOverflowError::new);
    exception("java.util.NoSuchElementException", java.util.NoSuchElementException.class, 6769829250639411880L, "java.lang.RuntimeException", java.util.NoSuchElementException::new);
    exception("java.util.ConcurrentModificationException", java.util.ConcurrentModificationException.class, -3666751008965953603L, "java.lang.RuntimeException", java.util.ConcurrentModificationException::new);
    exception("java.util.EmptyStackException", java.util.EmptyStackException.class, 5084686378493302095L, "java.lang.RuntimeException", java.util.EmptyStackException::new);
    exception("java.io.FileNotFoundException", java.io.FileNotFoundException.class, -897856973823710492L, "java.io.IOException", java.io.FileNotFoundException::new);
    exception("java.io.EOFException", java.io.EOFException.class, 6433858223774886977L, "java.io.IOException", java.io.EOFException::new);
    exception("java.io.UTFDataFormatException", java.io.UTFDataFormatException.class, 420743449228280612L, "java.io.IOException", java.io.UTFDataFormatException::new);
    exception("java.io.ObjectStreamException", java.io.ObjectStreamException.class, 7260898174833392607L, "java.io.IOException", null);
    exception("java.io.NotSerializableException", NotSerializableException.class, 2906642554793891381L, "java.io.ObjectStreamException", NotSerializableException::new);
    exception("java.io.StreamCorruptedException", StreamCorruptedException.class, 8983558202217591746L, "java.io.ObjectStreamException", StreamCorruptedException::new);
    exception("java.io.InvalidObjectException", InvalidObjectException.class, 3233174318281839583L, "java.io.ObjectStreamException", () -> new InvalidObjectException((String) null));
    exception("java.io.NotActiveException", NotActiveException.class, -3893467273049808895L, "java.io.ObjectStreamException", NotActiveException::new);
    reg(new C("java.io.InvalidClassException", java.io.InvalidClassException.class, S, -4333316296251054416L, "java.io.ObjectStreamException", "L classname Ljava/lang/String;")
        .get((o, f) -> ((java.io.InvalidClassException) o).classname)
        .put((o, f, v) -> ((java.io.InvalidClassException) o).classname = (String) v)
        .make(() -> new java.io.InvalidClassException(null)));
    reg(new C("java.io.OptionalDataException", OptionalDataException.class, S, -8011121865681257820L, "java.io.ObjectStreamException", "Z eof", "I length")
        .get((o, f) -> f.equals("eof") ? (Object) ((OptionalDataException) o).eof : (Object) ((OptionalDataException) o).length)
        .put((o, f, v) -> {
          if (f.equals("eof")) ((OptionalDataException) o).eof = (Boolean) v;
          else ((OptionalDataException) o).length = (Integer) v;
        })
        .make(() -> new OptionalDataException(0)));
    reg(new C("java.io.WriteAbortedException", WriteAbortedException.class, S, -3326426625597282442L, "java.io.ObjectStreamException", "L detail Ljava/lang/Exception;")
        .get((o, f) -> ((WriteAbortedException) o).detail)
        .put((o, f, v) -> ((WriteAbortedException) o).detail = (Exception) v)
        .make(() -> new WriteAbortedException(null, null)));

    // ---- java.util collections
    reg(new C("java.util.ArrayList", ArrayList.class, W, 8683452581122892189L, null, "I size")
        .write((o, out) -> {
          List<?> l = (List<?>) o;
          ObjectOutputStream.PutField pf = out.putFields();
          pf.put("size", l.size());
          out.writeFields();
          out.writeInt(l.size());
          for (Object e : l) out.writeObject(e);
        })
        .read((o, in) -> {
          int size = in.readFields().get("size", 0);
          in.readInt();   // the capacity
          @SuppressWarnings("unchecked") List<Object> l = (List<Object>) o;
          for (int i = 0; i < size; i++) l.add(in.readObject());
        })
        .make(ArrayList::new));
    reg(new C("java.util.LinkedList", LinkedList.class, W, 876323262645176354L, null)
        .write((o, out) -> {
          out.defaultWriteObject();
          out.writeInt(((Collection<?>) o).size());
          for (Object e : (Collection<?>) o) out.writeObject(e);
        })
        .read(SerialCodecs::readSizedCollection)
        .make(LinkedList::new));
    reg(new C("java.util.ArrayDeque", ArrayDeque.class, W, 2340985798034038923L, null)
        .write((o, out) -> {
          out.defaultWriteObject();
          out.writeInt(((Collection<?>) o).size());
          for (Object e : (Collection<?>) o) out.writeObject(e);
        })
        .read(SerialCodecs::readSizedCollection)
        .make(ArrayDeque::new));
    reg(new C("java.util.concurrent.CopyOnWriteArrayList", CopyOnWriteArrayList.class, W, 8673264195747942595L, null)
        .write((o, out) -> {
          out.defaultWriteObject();
          Object[] es = ((Collection<?>) o).toArray();
          out.writeInt(es.length);
          for (Object e : es) out.writeObject(e);
        })
        .read(SerialCodecs::readSizedCollection)
        .make(CopyOnWriteArrayList::new));
    reg(new C("java.util.Vector", Vector.class, W, -2767605614048989439L, null, "I capacityIncrement", "I elementCount", "[ elementData [Ljava/lang/Object;")
        .write((o, out) -> {
          Vector<?> v = (Vector<?>) o;
          ObjectOutputStream.PutField pf = out.putFields();
          Object[] data;
          synchronized (v) {
            data = new Object[Math.max(v.capacity(), v.size())];
            for (int i = 0; i < v.size(); i++) data[i] = v.get(i);
            pf.put("capacityIncrement", 0);
            pf.put("elementCount", v.size());
          }
          pf.put("elementData", data);
          out.writeFields();
        })
        .read((o, in) -> {
          ObjectInputStream.GetField gf = in.readFields();
          int count = gf.get("elementCount", 0);
          Object[] data = (Object[]) gf.get("elementData", null);
          @SuppressWarnings("unchecked") Vector<Object> v = (Vector<Object>) o;
          if (data != null) for (int i = 0; i < count && i < data.length; i++) v.add(data[i]);
        })
        .make(Vector::new));
    reg(new C("java.util.Stack", Stack.class, S, 1224463164541339165L, "java.util.Vector").make(Stack::new));
    reg(new C("java.util.HashMap", HashMap.class, W, 362498820763181265L, null, "F loadFactor", "I threshold")
        .write((o, out) -> {
          Map<?, ?> m = (Map<?, ?>) o;
          int size = m.size(), cap = 16, threshold = 0;
          if (size > 0) {
            while (size > cap * 3 / 4) cap <<= 1;
            threshold = cap * 3 / 4;
          }
          ObjectOutputStream.PutField pf = out.putFields();
          pf.put("loadFactor", 0.75f);
          pf.put("threshold", threshold);
          out.writeFields();
          out.writeInt(cap);
          out.writeInt(size);
          for (Map.Entry<?, ?> e : m.entrySet()) {
            out.writeObject(e.getKey());
            out.writeObject(e.getValue());
          }
        })
        .read((o, in) -> {
          in.readFields();
          in.readInt();   // buckets
          readPairs(o, in, in.readInt());
        })
        .make(HashMap::new));
    reg(new C("java.util.LinkedHashMap", LinkedHashMap.class, S, 3801124242820219131L, "java.util.HashMap", "Z accessOrder")
        .get((o, f) -> false)
        .make(LinkedHashMap::new));
    reg(new C("java.util.Hashtable", Hashtable.class, W, 1421746759512286392L, null, "F loadFactor", "I threshold")
        .write((o, out) -> {
          Map<?, ?> m = (Map<?, ?>) o;
          int size = m.size(), cap = 11, threshold = 8;
          for (int k = 0; k < size; k++) {
            if (k >= threshold) {
              cap = cap * 2 + 1;
              threshold = (int) (cap * 0.75f);
            }
          }
          ObjectOutputStream.PutField pf = out.putFields();
          pf.put("loadFactor", 0.75f);
          pf.put("threshold", threshold);
          out.writeFields();
          out.writeInt(cap);
          out.writeInt(size);
          for (Map.Entry<?, ?> e : m.entrySet()) {
            out.writeObject(e.getKey());
            out.writeObject(e.getValue());
          }
        })
        .read((o, in) -> {
          in.readFields();
          in.readInt();   // the table's length
          readPairs(o, in, in.readInt());
        })
        .make(Hashtable::new));
    reg(new C("java.util.Properties", Properties.class, S, 4112578634029874840L, "java.util.Hashtable", "L defaults Ljava/util/Properties;")
        .get((o, f) -> null)
        .make(Properties::new));
    reg(new C("java.util.IdentityHashMap", IdentityHashMap.class, W, 8188218128353913216L, null, "I size")
        .write((o, out) -> {
          Map<?, ?> m = (Map<?, ?>) o;
          ObjectOutputStream.PutField pf = out.putFields();
          pf.put("size", m.size());
          out.writeFields();
          out.writeInt(m.size());
          for (Map.Entry<?, ?> e : m.entrySet()) {
            out.writeObject(e.getKey());
            out.writeObject(e.getValue());
          }
        })
        .read((o, in) -> {
          in.readFields();
          readPairs(o, in, in.readInt());
        })
        .make(IdentityHashMap::new));
    reg(new C("java.util.HashSet", HashSet.class, W, -5024744406713321676L, null)
        .write((o, out) -> {
          Set<?> s = (Set<?>) o;
          int size = s.size(), cap = 16;
          while (size > cap * 3 / 4) cap <<= 1;
          out.defaultWriteObject();
          out.writeInt(cap);
          out.writeFloat(0.75f);
          out.writeInt(size);
          for (Object e : s) out.writeObject(e);
        })
        .read((o, in) -> {
          in.defaultReadObject();
          in.readInt();
          in.readFloat();
          int size = in.readInt();
          @SuppressWarnings("unchecked") Set<Object> s = (Set<Object>) o;
          for (int i = 0; i < size; i++) s.add(in.readObject());
        })
        .make(HashSet::new));
    reg(new C("java.util.LinkedHashSet", LinkedHashSet.class, S, -2851667679971038690L, "java.util.HashSet").make(LinkedHashSet::new));
    reg(new C("java.util.TreeMap", TreeMap.class, W, 919286545866124006L, null, "L comparator Ljava/util/Comparator;")
        .get((o, f) -> o instanceof SortedMap ? ((SortedMap<?, ?>) o).comparator() : null)
        .write((o, out) -> {
          Map<?, ?> m = (Map<?, ?>) o;
          out.defaultWriteObject();
          out.writeInt(m.size());
          for (Map.Entry<?, ?> e : m.entrySet()) {
            out.writeObject(e.getKey());
            out.writeObject(e.getValue());
          }
        })
        .read((o, in) -> {
          in.defaultReadObject();
          int size = in.readInt();
          Map<Object, Object> m = o instanceof Holder ? new LinkedHashMap<>() : cast(o);
          for (int i = 0; i < size; i++) m.put(in.readObject(), in.readObject());
          if (o instanceof Holder) ((Holder) o).v.put("", m);
        })
        .value(o -> {
          Holder h = (Holder) o;
          @SuppressWarnings("unchecked") TreeMap<Object, Object> t = new TreeMap<>((Comparator<Object>) h.get("comparator"));
          Map<?, ?> m = (Map<?, ?>) h.get("");
          if (m != null) t.putAll(m);
          return t;
        }));
    reg(new C("java.util.TreeSet", TreeSet.class, W, -2479143000061671589L, null)
        .write((o, out) -> {
          SortedSet<?> s = (SortedSet<?>) o;
          out.defaultWriteObject();
          out.writeObject(s.comparator());
          out.writeInt(s.size());
          for (Object e : s) out.writeObject(e);
        })
        .read((o, in) -> {
          in.defaultReadObject();
          Object cmp = in.readObject();
          int size = in.readInt();
          List<Object> es = new ArrayList<>();
          for (int i = 0; i < size; i++) es.add(in.readObject());
          if (o instanceof Holder) {
            ((Holder) o).v.put("comparator", cmp);
            ((Holder) o).v.put("", es);
          } else {
            SerialCodecs.<Set<Object>>cast(o).addAll(es);
          }
        })
        .value(o -> {
          Holder h = (Holder) o;
          @SuppressWarnings("unchecked") TreeSet<Object> t = new TreeSet<>((Comparator<Object>) h.get("comparator"));
          List<?> es = (List<?>) h.get("");
          if (es != null) t.addAll(es);
          return t;
        }));
    reg(new C("java.util.PriorityQueue", PriorityQueue.class, W, -7720805057305804111L, null, "I size", "L comparator Ljava/util/Comparator;")
        .write((o, out) -> {
          PriorityQueue<?> q = (PriorityQueue<?>) o;
          ObjectOutputStream.PutField pf = out.putFields();
          pf.put("size", q.size());
          pf.put("comparator", q.comparator());
          out.writeFields();
          out.writeInt(Math.max(2, q.size() + 1));
          for (Object e : q.toArray()) out.writeObject(e);
        })
        .read((o, in) -> {
          ObjectInputStream.GetField gf = in.readFields();
          int size = gf.get("size", 0);
          Object cmp = gf.get("comparator", null);
          in.readInt();
          List<Object> es = new ArrayList<>();
          for (int i = 0; i < size; i++) es.add(in.readObject());
          if (o instanceof Holder) {
            ((Holder) o).v.put("comparator", cmp);
            ((Holder) o).v.put("", es);
          } else {
            SerialCodecs.<Collection<Object>>cast(o).addAll(es);
          }
        })
        .value(o -> {
          Holder h = (Holder) o;
          List<?> es = (List<?>) h.get("");
          @SuppressWarnings("unchecked") PriorityQueue<Object> q = new PriorityQueue<>(Math.max(1, es == null ? 1 : es.size()), (Comparator<Object>) h.get("comparator"));
          if (es != null) q.addAll(es);
          return q;
        }));
    concurrentHashMap();
    reg(new C("java.util.EnumMap", EnumMap.class, W, 458661240069192865L, null, "L keyType Ljava/lang/Class;")
        .get((o, f) -> {
          Map<?, ?> m = (Map<?, ?>) o;
          return m.isEmpty() ? null : ((Enum<?>) m.keySet().iterator().next()).getDeclaringClass();
        })
        .write((o, out) -> {
          Map<?, ?> m = (Map<?, ?>) o;
          out.defaultWriteObject();
          out.writeInt(m.size());
          for (Map.Entry<?, ?> e : m.entrySet()) {
            out.writeObject(e.getKey());
            out.writeObject(e.getValue());
          }
        })
        .read((o, in) -> {
          in.defaultReadObject();
          int size = in.readInt();
          Map<Object, Object> m = new LinkedHashMap<>();
          for (int i = 0; i < size; i++) m.put(in.readObject(), in.readObject());
          ((Holder) o).v.put("", m);
        })
        .value(o -> {
          Holder h = (Holder) o;
          Class<?> keyType = (Class<?>) h.get("keyType");
          Map<?, ?> m = (Map<?, ?>) h.get("");
          if (keyType == null) return new HashMap<>(m);
          @SuppressWarnings({"unchecked", "rawtypes"}) EnumMap<?, Object> e = new EnumMap(keyType);
          for (Map.Entry<?, ?> x : m.entrySet()) SerialCodecs.<Map<Object, Object>>cast(e).put(x.getKey(), x.getValue());
          return e;
        }));

    // ---- the page's implementation classes of collections, in the JDK's forms
    reg(new C("java.util.Arrays$ArrayList", Arrays.asList().getClass(), S, -2764017481108945198L, null, "[ a [Ljava/lang/Object;")
        .get((o, f) -> ((Collection<?>) o).toArray())
        .value(o -> Arrays.asList((Object[]) ((Holder) o).get("a"))));
    reg(new C("java.util.Collections$EmptyList", Collections.emptyList().getClass(), S, 8842843931221139166L, null).make(Holder::new).resolve(o -> Collections.emptyList()));
    reg(new C("java.util.Collections$EmptySet", Collections.emptySet().getClass(), S, 1582296315990362920L, null).make(Holder::new).resolve(o -> Collections.emptySet()));
    reg(new C("java.util.Collections$EmptyMap", Collections.emptyMap().getClass(), S, 6428348081105594320L, null).make(Holder::new).resolve(o -> Collections.emptyMap()));
    reg(new C("java.util.Collections$SingletonList", Collections.singletonList(1).getClass(), S, 3093736618740652951L, null, "L element " + OBJ)
        .get((o, f) -> ((List<?>) o).get(0)).value(o -> Collections.singletonList(((Holder) o).get("element"))));
    reg(new C("java.util.Collections$SingletonSet", Collections.singleton(1).getClass(), S, 3193687207550431679L, null, "L element " + OBJ)
        .get((o, f) -> ((Set<?>) o).iterator().next()).value(o -> Collections.singleton(((Holder) o).get("element"))));
    reg(new C("java.util.Collections$SingletonMap", Collections.singletonMap(1, 1).getClass(), S, -6979724477215052911L, null, "L k " + OBJ, "L v " + OBJ)
        .get((o, f) -> {
          Map.Entry<?, ?> e = ((Map<?, ?>) o).entrySet().iterator().next();
          return f.equals("k") ? e.getKey() : e.getValue();
        })
        .value(o -> Collections.singletonMap(((Holder) o).get("k"), ((Holder) o).get("v"))));
    wrappers();
    reg(new C("java.util.Collections$ReverseComparator", Collections.reverseOrder().getClass(), S, 7207038068494060240L, null).make(Holder::new).resolve(o -> Collections.reverseOrder()));
    // List.of, Set.of, Map.of: the JDK writes them as its serialization proxy, CollSer
    reg(new C("java.util.CollSer", CollSer.class, W, 6309168927139932177L, null, "I tag")
        .get((o, f) -> ((CollSer) o).tag)
        .put((o, f, v) -> ((CollSer) o).tag = (Integer) v)
        .write((o, out) -> {
          out.defaultWriteObject();
          Object[] a = ((CollSer) o).array;
          out.writeInt(a.length);
          for (Object e : a) out.writeObject(e);
        })
        .read((o, in) -> {
          in.defaultReadObject();
          int len = in.readInt();
          if (len < 0) throw new InvalidObjectException("negative length " + len);
          Object[] a = new Object[len];
          for (int i = 0; i < len; i++) a[i] = in.readObject();
          ((CollSer) o).array = a;
        })
        .make(CollSer::new)
        .resolve(o -> ((CollSer) o).collection()));
    reg(new C("java.util.EnumSet$SerializationProxy", EnumSetProxy.class, S, 362491234563181265L, null, "L elementType Ljava/lang/Class;", "[ elements [Ljava/lang/Enum;")
        .get((o, f) -> f.equals("elementType") ? ((EnumSetProxy) o).elementType : ((EnumSetProxy) o).elements)
        .put((o, f, v) -> {
          if (f.equals("elementType")) ((EnumSetProxy) o).elementType = (Class<?>) v;
          else ((EnumSetProxy) o).elements = (Enum<?>[]) v;
        })
        .make(EnumSetProxy::new)
        .resolve(o -> ((EnumSetProxy) o).set()));

    // ---- values
    reg(new C("java.util.Date", Date.class, W, 7523967970034938905L, null)
        .write((o, out) -> {
          out.defaultWriteObject();
          out.writeLong(((Date) o).getTime());
        })
        .read((o, in) -> {
          in.defaultReadObject();
          ((Date) o).setTime(in.readLong());
        })
        .make(Date::new));
    reg(new C("java.math.BigInteger", BigInteger.class, W, -8287574255936472291L, "java.lang.Number",
        "I bitCount", "I bitLength", "I firstNonzeroByteNum", "I lowestSetBit", "I signum", "[ magnitude [B")
        .write((o, out) -> {
          BigInteger b = (BigInteger) o;
          ObjectOutputStream.PutField pf = out.putFields();
          pf.put("signum", b.signum());
          pf.put("magnitude", magnitude(b));
          pf.put("bitCount", -1);
          pf.put("bitLength", -1);
          pf.put("lowestSetBit", -2);
          pf.put("firstNonzeroByteNum", -2);
          out.writeFields();
        })
        .read((o, in) -> {
          ObjectInputStream.GetField gf = in.readFields();
          ((Holder) o).v.put("signum", gf.get("signum", -2));
          ((Holder) o).v.put("magnitude", gf.get("magnitude", null));
        })
        .value(o -> {
          Holder h = (Holder) o;
          int signum = (Integer) h.get("signum");
          byte[] mag = (byte[]) h.get("magnitude");
          if (signum < -1 || signum > 1 || mag == null) throw new java.io.StreamCorruptedException("Invalid signum value");
          if (mag.length == 0 != (signum == 0)) throw new java.io.StreamCorruptedException("BigInteger: signum-magnitude mismatch");
          return new BigInteger(signum, mag);
        }));
    reg(new C("java.math.BigDecimal", BigDecimal.class, W, 6108874887143696463L, "java.lang.Number", "I scale", "L intVal Ljava/math/BigInteger;")
        .get((o, f) -> f.equals("scale") ? (Object) ((BigDecimal) o).scale() : ((BigDecimal) o).unscaledValue())
        .read((o, in) -> in.defaultReadObject())
        .value(o -> {
          Holder h = (Holder) o;
          BigInteger iv = (BigInteger) h.get("intVal");
          if (iv == null) throw new java.io.StreamCorruptedException("Null or zero-length unscaled value in BigDecimal");
          return new BigDecimal(iv, (Integer) h.get("scale"));
        }));
    reg(new C("java.util.UUID", a2w.jdk.util.UUID.class, S, -4856846361193249489L, null, "J leastSigBits", "J mostSigBits")
        .get((o, f) -> f.equals("leastSigBits") ? ((a2w.jdk.util.UUID) o).getLeastSignificantBits() : ((a2w.jdk.util.UUID) o).getMostSignificantBits())
        .value(o -> new a2w.jdk.util.UUID((Long) ((Holder) o).get("mostSigBits"), (Long) ((Holder) o).get("leastSigBits"))));
    reg(new C("java.util.Locale", Locale.class, W, 9149081749638150636L, null,
        "I hashcode", "L country Ljava/lang/String;", "L extensions Ljava/lang/String;", "L language Ljava/lang/String;", "L script Ljava/lang/String;", "L variant Ljava/lang/String;")
        .write((o, out) -> {
          Locale l = (Locale) o;
          ObjectOutputStream.PutField pf = out.putFields();
          pf.put("language", l.getLanguage());
          pf.put("script", "");
          pf.put("country", l.getCountry());
          pf.put("variant", l.getVariant());
          pf.put("extensions", "");
          pf.put("hashcode", -1);
          out.writeFields();
        })
        .read((o, in) -> {
          ObjectInputStream.GetField gf = in.readFields();
          Holder h = (Holder) o;
          h.v.put("language", gf.get("language", ""));
          h.v.put("country", gf.get("country", ""));
          h.v.put("variant", gf.get("variant", ""));
        })
        .value(o -> {
          Holder h = (Holder) o;
          return new Locale(str(h.get("language")), str(h.get("country")), str(h.get("variant")));
        }));
    reg(new C("java.util.concurrent.atomic.AtomicInteger", AtomicInteger.class, S, 6214790243416807050L, "java.lang.Number", "I value")
        .get((o, f) -> ((AtomicInteger) o).get()).put((o, f, v) -> ((AtomicInteger) o).set((Integer) v)).make(AtomicInteger::new));
    reg(new C("java.util.concurrent.atomic.AtomicLong", AtomicLong.class, S, 1927816293512124184L, "java.lang.Number", "J value")
        .get((o, f) -> ((AtomicLong) o).get()).put((o, f, v) -> ((AtomicLong) o).set((Long) v)).make(AtomicLong::new));
    reg(new C("java.util.concurrent.atomic.AtomicBoolean", AtomicBoolean.class, S, 4654671469794556979L, null, "I value")
        .get((o, f) -> ((AtomicBoolean) o).get() ? 1 : 0).put((o, f, v) -> ((AtomicBoolean) o).set((Integer) v != 0)).make(AtomicBoolean::new));
    reg(new C("java.io.File", File.class, W, 301077366599181567L, null, "L path Ljava/lang/String;")
        .get((o, f) -> ((File) o).getPath())
        .write((o, out) -> {
          out.defaultWriteObject();
          out.writeChar(File.separatorChar);
        })
        .read((o, in) -> {
          ObjectInputStream.GetField gf = in.readFields();
          String path = (String) gf.get("path", null);
          char sep = in.readChar();
          if (path != null && sep != File.separatorChar) path = path.replace(sep, File.separatorChar);
          ((Holder) o).v.put("path", path);
        })
        .value(o -> new File(str(((Holder) o).get("path")))));
    reg(new C("java.net.URI", java.net.URI.class, W, -6052424284110960213L, null, "L string Ljava/lang/String;")
        .get((o, f) -> o.toString())
        .read((o, in) -> in.defaultReadObject())
        .value(o -> {
          try {
            return new java.net.URI(str(((Holder) o).get("string")));
          } catch (java.net.URISyntaxException e) {
            throw (java.io.IOException) new InvalidObjectException("Invalid URI").initCause(e);
          }
        }));
  }

  private static void exception(String name, Class<?> cls, long suid, String superName, Make make) {
    C c = new C(name, cls, S, suid, superName);
    if (make != null) c.make(make);
    reg(c);
  }

  @SuppressWarnings("unchecked")
  static <T> T cast(Object o) { return (T) o; }
  private static String str(Object o) { return o == null ? "" : (String) o; }

  private static void readSizedCollection(Object o, ObjectInputStream in) throws Exception {
    in.defaultReadObject();
    int size = in.readInt();
    Collection<Object> c = cast(o);
    for (int i = 0; i < size; i++) c.add(in.readObject());
  }
  private static void readPairs(Object o, ObjectInputStream in, int size) throws Exception {
    Map<Object, Object> m = cast(o);
    for (int i = 0; i < size; i++) {
      Object k = in.readObject();
      m.put(k, in.readObject());
    }
  }

  /** BigInteger's serialized magnitude: big-endian, no sign bit, no leading zero bytes (none for zero) */
  private static byte[] magnitude(BigInteger b) {
    byte[] a = b.abs().toByteArray();
    int i = 0;
    while (i < a.length && a[i] == 0) i++;
    return Arrays.copyOfRange(a, i, a.length);
  }

  // ---- ConcurrentHashMap: the JDK still writes the segments of its 1.7 form
  private static final class Segment { }
  private static final class Sync { }
  private static void concurrentHashMap() {
    reg(new C("java.util.concurrent.locks.AbstractOwnableSynchronizer", null, S, 3737899427754241961L, null));
    reg(new C("java.util.concurrent.locks.AbstractQueuedSynchronizer", null, S, 7373984972572414691L, "java.util.concurrent.locks.AbstractOwnableSynchronizer", "I state")
        .get((o, f) -> 0));
    reg(new C("java.util.concurrent.locks.ReentrantLock$Sync", null, S, -5179523762034025860L, "java.util.concurrent.locks.AbstractQueuedSynchronizer"));
    reg(new C("java.util.concurrent.locks.ReentrantLock$NonfairSync", Sync.class, S, 7316153563782823691L, "java.util.concurrent.locks.ReentrantLock$Sync")
        .make(Holder::new).resolve(o -> new Sync()));
    reg(new C("java.util.concurrent.locks.ReentrantLock", null, S, 7373984872572414699L, null, "L sync Ljava/util/concurrent/locks/ReentrantLock$Sync;")
        .get((o, f) -> new Sync()));
    C segment = new C("java.util.concurrent.ConcurrentHashMap$Segment", Segment.class, S, 2249069246763182397L, "java.util.concurrent.locks.ReentrantLock", "F loadFactor");
    segment.get((o, f) -> 0.75f).make(Holder::new).resolve(o -> new Segment());
    segment.isPublic = false;   // a package-private class: its array's serialVersionUID says so
    reg(segment);
    reg(new C("java.util.concurrent.ConcurrentHashMap", ConcurrentHashMap.class, W, 7249069246763182397L, null,
        "I segmentMask", "I segmentShift", "[ segments [Ljava/util/concurrent/ConcurrentHashMap$Segment;")
        .write((o, out) -> {
          Segment[] segments = new Segment[16];
          for (int i = 0; i < segments.length; i++) segments[i] = new Segment();
          ObjectOutputStream.PutField pf = out.putFields();
          pf.put("segments", segments);
          pf.put("segmentShift", 28);
          pf.put("segmentMask", 15);
          out.writeFields();
          for (Map.Entry<?, ?> e : ((Map<?, ?>) o).entrySet()) {
            out.writeObject(e.getKey());
            out.writeObject(e.getValue());
          }
          out.writeObject(null);
          out.writeObject(null);
        })
        .read((o, in) -> {
          in.readFields();
          Map<Object, Object> m = cast(o);
          for (;;) {
            Object k = in.readObject(), v = in.readObject();
            if (k == null || v == null) break;
            m.put(k, v);
          }
        })
        .make(ConcurrentHashMap::new));
  }

  // ---- unmodifiable and synchronized wrappers: the wrapped collection is a copy (the page's wrappers do not show it)
  private static final IdentityHashMap<Object, Object> COPIES = new IdentityHashMap<>();
  private static Object copy(Object wrapper, boolean last, java.util.function.Function<Object, Object> make) {
    synchronized (COPIES) {
      Object c = COPIES.get(wrapper);
      if (c == null) COPIES.put(wrapper, c = make.apply(wrapper));
      if (last) COPIES.remove(wrapper);
      return c;
    }
  }
  /** the collection a wrapper holds, as the JDK's wrapper would hold it */
  private static Object collectionCopy(Object o) {
    if (o instanceof SortedSet) return new TreeSet<>((SortedSet<?>) o);
    if (o instanceof Set) return new LinkedHashSet<>((Set<?>) o);
    return new ArrayList<>((Collection<?>) o);
  }
  /** whether the wrapper's form is one of these (its class's level is the last to read the copy) */
  private static boolean leaf(Object o, String... names) {
    SerialMeta m = SerialMeta.of(o.getClass());
    if (m == null) return true;
    for (String n : names) if (m.name.equals(n)) return true;
    return false;
  }
  private static void wrappers() {
    List<Object> ral = new ArrayList<>();
    Class<?> uc = Collections.unmodifiableCollection(ral).getClass(), ul = Collections.unmodifiableList(new LinkedList<>()).getClass(),
        ural = Collections.unmodifiableList(ral).getClass(), us = Collections.unmodifiableSet(new HashSet<>()).getClass(),
        uss = Collections.unmodifiableSortedSet(new TreeSet<>()).getClass(), um = Collections.unmodifiableMap(new HashMap<>()).getClass(),
        usm = Collections.unmodifiableSortedMap(new TreeMap<>()).getClass();
    Class<?> sc = Collections.synchronizedCollection(ral).getClass(), sl = Collections.synchronizedList(new LinkedList<>()).getClass(),
        sral = Collections.synchronizedList(ral).getClass(), ss = Collections.synchronizedSet(new HashSet<>()).getClass(),
        sm = Collections.synchronizedMap(new HashMap<>()).getClass();
    String UC = "java.util.Collections$UnmodifiableCollection", UL = "java.util.Collections$UnmodifiableList", US = "java.util.Collections$UnmodifiableSet",
        UM = "java.util.Collections$UnmodifiableMap", SC = "java.util.Collections$SynchronizedCollection", SL = "java.util.Collections$SynchronizedList";
    // the most specific first: a class the page's library shares between kinds keeps the first form registered
    reg(new C("java.util.Collections$UnmodifiableSortedSet", uss, S, -4929149591599911165L, US, "L ss Ljava/util/SortedSet;")
        .get((o, f) -> copy(o, true, x -> new TreeSet<>((SortedSet<?>) x)))
        .value(o -> Collections.unmodifiableSortedSet(cast(((Holder) o).get("ss")))));
    reg(new C("java.util.Collections$UnmodifiableSortedMap", usm, S, -8806743815996713206L, UM, "L sm Ljava/util/SortedMap;")
        .get((o, f) -> copy(o, true, x -> new TreeMap<>((SortedMap<?, ?>) x)))
        .value(o -> Collections.unmodifiableSortedMap(cast(((Holder) o).get("sm")))));
    reg(new C("java.util.Collections$UnmodifiableRandomAccessList", ural, S, -2542308836966382001L, UL)
        .value(o -> Collections.unmodifiableList(cast(((Holder) o).get("list"))))
        .replace(o -> new UnmodifiableListForm(o)));
    reg(new C(UL, UnmodifiableListForm.class, S, -283967356065247728L, UC, "L list Ljava/util/List;")
        .get((o, f) -> o instanceof UnmodifiableListForm ? ((UnmodifiableListForm) o).list : copy(o, true, SerialCodecs::collectionCopy))
        .value(o -> Collections.unmodifiableList(cast(((Holder) o).get("list")))), ul);
    reg(new C(US, us, S, -9215047833775013803L, UC)
        .value(o -> Collections.unmodifiableSet(cast(((Holder) o).get("c")))));
    reg(new C(UC, uc, S, 1820017752578914078L, null, "L c Ljava/util/Collection;")
        .get((o, f) -> o instanceof UnmodifiableListForm ? ((UnmodifiableListForm) o).list : copy(o, leaf(o, UC, US), SerialCodecs::collectionCopy))
        .value(o -> Collections.unmodifiableCollection(cast(((Holder) o).get("c")))));
    reg(new C(UM, um, S, -1034234728574286014L, null, "L m Ljava/util/Map;")
        .get((o, f) -> copy(o, leaf(o, UM), x -> o instanceof SortedMap ? new TreeMap<>((SortedMap<?, ?>) x) : new LinkedHashMap<>((Map<?, ?>) x)))
        .value(o -> Collections.unmodifiableMap(cast(((Holder) o).get("m")))));
    reg(new C("java.util.Collections$SynchronizedRandomAccessList", sral, S, 1530674583602358482L, SL)
        .value(o -> Collections.synchronizedList(cast(((Holder) o).get("list"))))
        .replace(o -> new SynchronizedListForm(o)));
    reg(new C(SL, SynchronizedListForm.class, S, -7754090372962971524L, SC, "L list Ljava/util/List;")
        .get((o, f) -> o instanceof SynchronizedListForm ? ((SynchronizedListForm) o).list : copy(o, true, SerialCodecs::collectionCopy))
        .value(o -> Collections.synchronizedList(cast(((Holder) o).get("list")))), sl);
    reg(new C("java.util.Collections$SynchronizedSet", ss, S, 487447009682186044L, SC)
        .value(o -> Collections.synchronizedSet(cast(((Holder) o).get("c")))));
    reg(new C(SC, sc, W, 3053995032091335093L, null, "L c Ljava/util/Collection;", "L mutex " + OBJ)
        .get((o, f) -> f.equals("mutex") ? o : o instanceof SynchronizedListForm ? ((SynchronizedListForm) o).list
            : copy(o, leaf(o, SC, "java.util.Collections$SynchronizedSet"), SerialCodecs::collectionCopy))
        .value(o -> Collections.synchronizedCollection(cast(((Holder) o).get("c")))));
    reg(new C("java.util.Collections$SynchronizedMap", sm, W, 1978198479659022715L, null, "L m Ljava/util/Map;", "L mutex " + OBJ)
        .get((o, f) -> f.equals("mutex") ? o : copy(o, true, x -> new LinkedHashMap<>((Map<?, ?>) x)))
        .value(o -> Collections.synchronizedMap(cast(((Holder) o).get("m")))));
  }

  /** an unmodifiable list as the JDK writes one (UnmodifiableRandomAccessList.writeReplace): the wrapper's copy */
  static final class UnmodifiableListForm {
    final List<?> list;
    UnmodifiableListForm(Object wrapper) { list = new ArrayList<>((Collection<?>) wrapper); }
  }
  static final class SynchronizedListForm {
    final List<?> list;
    SynchronizedListForm(Object wrapper) { list = new ArrayList<>((Collection<?>) wrapper); }
  }

  /** java.util.CollSer: List.of (1), Set.of (2), Map.of (3, keys and values alternating) */
  static final class CollSer {
    int tag;
    Object[] array = new Object[0];
    CollSer() { }
    CollSer(int tag, Object[] array) {
      this.tag = tag;
      this.array = array;
    }
    Object collection() throws java.io.ObjectStreamException {
      switch (tag & 0xff) {
        case 1: return Collections.unmodifiableList(new ArrayList<>(Arrays.asList(array)));
        case 4: return Collections.unmodifiableList(new ArrayList<>(Arrays.asList(array)));
        case 2: return Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(array)));
        case 3: {
          if (array.length % 2 != 0) throw new InvalidObjectException("Invalid Map.of collection");
          Map<Object, Object> m = new LinkedHashMap<>();
          for (int i = 0; i < array.length; i += 2) m.put(array[i], array[i + 1]);
          return Collections.unmodifiableMap(m);
        }
        default: throw new InvalidObjectException(String.format("invalid flags 0x%x", tag));
      }
    }
  }

  /** java.util.EnumSet$SerializationProxy */
  static final class EnumSetProxy {
    Class<?> elementType;
    Enum<?>[] elements;
    @SuppressWarnings({"unchecked", "rawtypes"})
    Object set() {
      if (elementType == null) return new HashSet<>(elements == null ? Collections.emptyList() : Arrays.asList(elements));
      EnumSet s = EnumSet.noneOf((Class) elementType);
      if (elements != null) for (Enum<?> e : elements) s.add(e);
      return s;
    }
  }

  /**
   * A JDK object without a form of its own here: the page's library's classes for List.of and the like, EnumSet, and
   * any other list, set or map, written as the JDK's form closest to it (null: none)
   */
  static Object substitute(Object obj) {
    String n = obj.getClass().getName();
    if (obj instanceof EnumSet) {
      EnumSetProxy p = new EnumSetProxy();
      Set<?> s = (Set<?>) obj;
      p.elements = s.toArray(new Enum<?>[0]);
      p.elementType = p.elements.length > 0 ? p.elements[0].getDeclaringClass() : null;
      return p;
    }
    if (n.startsWith("java.util.TemplateCollections$") || n.startsWith("java.util.ImmutableCollections$")) {
      if (obj instanceof List) return new CollSer(1, ((List<?>) obj).toArray());
      if (obj instanceof Set) return new CollSer(2, ((Set<?>) obj).toArray());
      if (obj instanceof Map) {
        Map<?, ?> m = (Map<?, ?>) obj;
        Object[] a = new Object[m.size() * 2];
        int i = 0;
        for (Map.Entry<?, ?> e : m.entrySet()) {
          a[i++] = e.getKey();
          a[i++] = e.getValue();
        }
        return new CollSer(3, a);
      }
    }
    if (!n.startsWith("java.") && !n.startsWith("a2w.jdk.")) return null;
    if (obj instanceof SortedMap) return new TreeMap<>((SortedMap<?, ?>) obj);
    if (obj instanceof Map) return new LinkedHashMap<>((Map<?, ?>) obj);
    if (obj instanceof SortedSet) return new TreeSet<>((SortedSet<?>) obj);
    if (obj instanceof Set) return new LinkedHashSet<>((Set<?>) obj);
    if (obj instanceof Collection) return new ArrayList<>((Collection<?>) obj);
    return null;
  }

  /** an enum's constant by name: the app's through its values(), others through Enum.valueOf */
  @SuppressWarnings({"unchecked", "rawtypes"})
  static Enum<?> enumConstant(Class<?> cl, SerialMeta meta, String name) {
    if (meta != null && meta instanceof SerialMeta.AppMeta)
      for (Object c : meta.enumConstants()) if (((Enum<?>) c).name().equals(name)) return (Enum<?>) c;
    try {
      return Enum.valueOf((Class) cl, name);
    } catch (RuntimeException e) {
      return null;
    }
  }
}
