package a2w.jdk.lang.invoke;

import java.lang.reflect.Modifier;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * java.lang.invoke.VarHandle: a field (instance or static), an array element, or a view of a byte array or buffer.
 * A call site's get(...), compareAndSet(...) and the other access modes become a2w$access(handle, mode, its types,
 * boxed arguments) (the linker writes a bridge per signature); the arguments are adapted as MethodHandle.invoke
 * adapts them. The page's threads take turns, so the atomic modes run under one lock and every mode is as strongly
 * ordered as a volatile one.
 */
public abstract class VarHandle {
  /** java.lang.invoke.VarHandle.AccessMode */
  public enum AccessMode {
    GET("get"), SET("set"), GET_VOLATILE("getVolatile"), SET_VOLATILE("setVolatile"), GET_ACQUIRE("getAcquire"), SET_RELEASE("setRelease"),
    GET_OPAQUE("getOpaque"), SET_OPAQUE("setOpaque"), COMPARE_AND_SET("compareAndSet"), COMPARE_AND_EXCHANGE("compareAndExchange"),
    COMPARE_AND_EXCHANGE_ACQUIRE("compareAndExchangeAcquire"), COMPARE_AND_EXCHANGE_RELEASE("compareAndExchangeRelease"),
    WEAK_COMPARE_AND_SET_PLAIN("weakCompareAndSetPlain"), WEAK_COMPARE_AND_SET("weakCompareAndSet"),
    WEAK_COMPARE_AND_SET_ACQUIRE("weakCompareAndSetAcquire"), WEAK_COMPARE_AND_SET_RELEASE("weakCompareAndSetRelease"),
    GET_AND_SET("getAndSet"), GET_AND_SET_ACQUIRE("getAndSetAcquire"), GET_AND_SET_RELEASE("getAndSetRelease"),
    GET_AND_ADD("getAndAdd"), GET_AND_ADD_ACQUIRE("getAndAddAcquire"), GET_AND_ADD_RELEASE("getAndAddRelease"),
    GET_AND_BITWISE_OR("getAndBitwiseOr"), GET_AND_BITWISE_OR_RELEASE("getAndBitwiseOrRelease"), GET_AND_BITWISE_OR_ACQUIRE("getAndBitwiseOrAcquire"),
    GET_AND_BITWISE_AND("getAndBitwiseAnd"), GET_AND_BITWISE_AND_RELEASE("getAndBitwiseAndRelease"), GET_AND_BITWISE_AND_ACQUIRE("getAndBitwiseAndAcquire"),
    GET_AND_BITWISE_XOR("getAndBitwiseXor"), GET_AND_BITWISE_XOR_RELEASE("getAndBitwiseXorRelease"), GET_AND_BITWISE_XOR_ACQUIRE("getAndBitwiseXorAcquire");

    final String methodName;
    AccessMode(String methodName) { this.methodName = methodName; }

    public String methodName() { return methodName; }

    public static AccessMode valueFromMethodName(String methodName) {
      for (AccessMode m : values()) if (m.methodName.equals(methodName)) return m;
      throw new IllegalArgumentException("No AccessMode value for method name " + methodName);
    }

    /** 0 get, 1 set, 2 compare and set, 3 compare and exchange, 4 get and set, 5 add, 6 or, 7 and, 8 xor */
    int kind() {
      String n = name();
      if (n.startsWith("GET_AND_BITWISE_OR")) return 6;
      if (n.startsWith("GET_AND_BITWISE_AND")) return 7;
      if (n.startsWith("GET_AND_BITWISE_XOR")) return 8;
      if (n.startsWith("GET_AND_ADD")) return 5;
      if (n.startsWith("GET_AND_SET")) return 4;
      if (n.startsWith("COMPARE_AND_EXCHANGE")) return 3;
      if (n.contains("COMPARE_AND_SET")) return 2;
      if (n.startsWith("SET")) return 1;
      return 0;
    }
  }

  private static final Object LOCK = new Object();
  final Class<?> varType;
  final Class<?>[] coordinates;

  VarHandle(Class<?> varType, Class<?>... coordinates) {
    this.varType = varType;
    this.coordinates = coordinates;
  }

  /** the variable's value at the coordinates */
  abstract Object read(Object[] coords);
  abstract void write(Object[] coords, Object value);
  /** whether a mode other than plain get and set may run there (aligned, for a byte view) */
  void checkAtomic(Object[] coords, AccessMode mode) { }

  public Class<?> varType() { return varType; }
  public List<Class<?>> coordinateTypes() { return Collections.unmodifiableList(Arrays.asList(coordinates.clone())); }

  public MethodType accessModeType(AccessMode accessMode) {
    MethodType c = MethodType.methodType(void.class, coordinates);
    switch (accessMode.kind()) {
      case 0: return c.changeReturnType(varType);
      case 1: return c.appendParameterTypes(varType);
      case 2: return c.changeReturnType(boolean.class).appendParameterTypes(varType, varType);
      case 3: return c.changeReturnType(varType).appendParameterTypes(varType, varType);
      default: return c.changeReturnType(varType).appendParameterTypes(varType);
    }
  }

  public boolean isAccessModeSupported(AccessMode accessMode) {
    int k = accessMode.kind();
    if (k == 5) return varType.isPrimitive() && varType != boolean.class;
    if (k >= 6) return varType == boolean.class || varType == byte.class || varType == short.class || varType == char.class || varType == int.class || varType == long.class;
    return true;
  }

  public MethodHandle toMethodHandle(AccessMode accessMode) {
    return new Handles.VarAccess(accessModeType(accessMode), this, accessMode, true);
  }

  @Override public String toString() { return "VarHandle[varType=" + varType.getName() + ", coord=" + Arrays.toString(coordinates) + "]"; }

  /** a call site of an access mode: the arguments adapted to accessModeType, as MethodHandle.invoke adapts them */
  public static Object a2w$access(VarHandle vh, int mode, Class<?>[] site, Object[] args) throws Throwable {
    if (vh == null) throw new NullPointerException();
    AccessMode m = AccessMode.values()[mode];
    MethodType st = MethodType.methodType(site[0], Arrays.copyOfRange(site, 1, site.length));
    MethodType want = vh.accessModeType(m);
    if (st.equals(want)) return vh.access(m, args);
    return new Handles.VarAccess(want, vh, m, true).asType(st).call(args);
  }

  /** an access mode on arguments of accessModeType(mode) */
  Object access(AccessMode mode, Object[] a) {
    if (!isAccessModeSupported(mode)) throw new UnsupportedOperationException();
    int n = coordinates.length;
    Object[] coords = Arrays.copyOf(a, n);
    int k = mode.kind();
    if (k == 0 && mode == AccessMode.GET) return read(coords);
    if (k == 1 && mode == AccessMode.SET) { write(coords, a[n]); return null; }
    checkAtomic(coords, mode);
    synchronized (LOCK) {
      Object cur = read(coords);
      switch (k) {
        case 0: return cur;
        case 1: write(coords, a[n]); return null;
        case 2: if (same(cur, a[n])) { write(coords, a[n + 1]); return true; } return false;
        case 3: if (same(cur, a[n])) write(coords, a[n + 1]); return cur;
        case 4: write(coords, a[n]); return cur;
        default: write(coords, arith(k, cur, a[n])); return cur;
      }
    }
  }

  /** compareAndSet's test: identity for references, the bits for floating point, values otherwise */
  private boolean same(Object cur, Object expected) {
    if (!varType.isPrimitive()) return cur == expected;
    if (varType == float.class) return Float.floatToRawIntBits((Float) cur) == Float.floatToRawIntBits((Float) expected);
    if (varType == double.class) return Double.doubleToRawLongBits((Double) cur) == Double.doubleToRawLongBits((Double) expected);
    return cur.equals(expected);
  }

  private Object arith(int k, Object cur, Object v) {
    if (varType == boolean.class) {
      boolean x = (Boolean) cur, y = (Boolean) v;
      return k == 6 ? x | y : k == 7 ? x & y : x ^ y;
    }
    if (varType == float.class) return (Float) cur + (Float) v;
    if (varType == double.class) return (Double) cur + (Double) v;
    long x = cur instanceof Character ? (Character) cur : ((Number) cur).longValue();
    long y = v instanceof Character ? (Character) v : ((Number) v).longValue();
    long r = k == 5 ? x + y : k == 6 ? x | y : k == 7 ? x & y : x ^ y;
    return Invoke.primitiveConvert(r, varType, true);
  }

  // ---------------------------------------------------------------- the access methods (a call site of any other
  // signature is rewritten to a2w$access by the linker; these are called with an Object[] and adapt from it)

  private Object poly(AccessMode m, Class<?> r, Object[] args) {
    try {
      return a2w$access(this, m.ordinal(), new Class<?>[] {r, Object[].class}, new Object[] {args});
    } catch (Throwable t) {
      throw Invoke.sneaky(t);
    }
  }
  public final Object get(Object... args) { return poly(AccessMode.GET, Object.class, args); }
  public final void set(Object... args) { poly(AccessMode.SET, void.class, args); }
  public final Object getVolatile(Object... args) { return poly(AccessMode.GET_VOLATILE, Object.class, args); }
  public final void setVolatile(Object... args) { poly(AccessMode.SET_VOLATILE, void.class, args); }
  public final Object getAcquire(Object... args) { return poly(AccessMode.GET_ACQUIRE, Object.class, args); }
  public final void setRelease(Object... args) { poly(AccessMode.SET_RELEASE, void.class, args); }
  public final Object getOpaque(Object... args) { return poly(AccessMode.GET_OPAQUE, Object.class, args); }
  public final void setOpaque(Object... args) { poly(AccessMode.SET_OPAQUE, void.class, args); }
  public final boolean compareAndSet(Object... args) { return (Boolean) poly(AccessMode.COMPARE_AND_SET, boolean.class, args); }
  public final Object compareAndExchange(Object... args) { return poly(AccessMode.COMPARE_AND_EXCHANGE, Object.class, args); }
  public final Object compareAndExchangeAcquire(Object... args) { return poly(AccessMode.COMPARE_AND_EXCHANGE_ACQUIRE, Object.class, args); }
  public final Object compareAndExchangeRelease(Object... args) { return poly(AccessMode.COMPARE_AND_EXCHANGE_RELEASE, Object.class, args); }
  public final boolean weakCompareAndSetPlain(Object... args) { return (Boolean) poly(AccessMode.WEAK_COMPARE_AND_SET_PLAIN, boolean.class, args); }
  public final boolean weakCompareAndSet(Object... args) { return (Boolean) poly(AccessMode.WEAK_COMPARE_AND_SET, boolean.class, args); }
  public final boolean weakCompareAndSetAcquire(Object... args) { return (Boolean) poly(AccessMode.WEAK_COMPARE_AND_SET_ACQUIRE, boolean.class, args); }
  public final boolean weakCompareAndSetRelease(Object... args) { return (Boolean) poly(AccessMode.WEAK_COMPARE_AND_SET_RELEASE, boolean.class, args); }
  public final Object getAndSet(Object... args) { return poly(AccessMode.GET_AND_SET, Object.class, args); }
  public final Object getAndSetAcquire(Object... args) { return poly(AccessMode.GET_AND_SET_ACQUIRE, Object.class, args); }
  public final Object getAndSetRelease(Object... args) { return poly(AccessMode.GET_AND_SET_RELEASE, Object.class, args); }
  public final Object getAndAdd(Object... args) { return poly(AccessMode.GET_AND_ADD, Object.class, args); }
  public final Object getAndAddAcquire(Object... args) { return poly(AccessMode.GET_AND_ADD_ACQUIRE, Object.class, args); }
  public final Object getAndAddRelease(Object... args) { return poly(AccessMode.GET_AND_ADD_RELEASE, Object.class, args); }
  public final Object getAndBitwiseOr(Object... args) { return poly(AccessMode.GET_AND_BITWISE_OR, Object.class, args); }
  public final Object getAndBitwiseOrAcquire(Object... args) { return poly(AccessMode.GET_AND_BITWISE_OR_ACQUIRE, Object.class, args); }
  public final Object getAndBitwiseOrRelease(Object... args) { return poly(AccessMode.GET_AND_BITWISE_OR_RELEASE, Object.class, args); }
  public final Object getAndBitwiseAnd(Object... args) { return poly(AccessMode.GET_AND_BITWISE_AND, Object.class, args); }
  public final Object getAndBitwiseAndAcquire(Object... args) { return poly(AccessMode.GET_AND_BITWISE_AND_ACQUIRE, Object.class, args); }
  public final Object getAndBitwiseAndRelease(Object... args) { return poly(AccessMode.GET_AND_BITWISE_AND_RELEASE, Object.class, args); }
  public final Object getAndBitwiseXor(Object... args) { return poly(AccessMode.GET_AND_BITWISE_XOR, Object.class, args); }
  public final Object getAndBitwiseXorAcquire(Object... args) { return poly(AccessMode.GET_AND_BITWISE_XOR_ACQUIRE, Object.class, args); }
  public final Object getAndBitwiseXorRelease(Object... args) { return poly(AccessMode.GET_AND_BITWISE_XOR_RELEASE, Object.class, args); }

  /** the page's threads take turns: there is nothing to order */
  public static void fullFence() { }
  public static void acquireFence() { }
  public static void releaseFence() { }
  public static void loadLoadFence() { }
  public static void storeStoreFence() { }

  // ---------------------------------------------------------------- kinds

  static VarHandle forField(a2w.jdk.reflect.Field f, Class<?> recv) {
    boolean st = recv == null;
    boolean fin = Modifier.isFinal(f.getModifiers());
    return new VarHandle(f.getType(), st ? new Class<?>[0] : new Class<?>[] {recv}) {
      Object read(Object[] c) {
        try {
          if (!st && c[0] == null) throw new NullPointerException();
          return f.get(st ? null : c[0]);
        } catch (IllegalAccessException e) {
          throw new IllegalStateException(e);
        }
      }
      void write(Object[] c, Object v) {
        if (fin) throw new UnsupportedOperationException();
        try {
          if (!st && c[0] == null) throw new NullPointerException();
          f.set(st ? null : c[0], v);
        } catch (IllegalAccessException e) {
          throw new IllegalStateException(e);
        }
      }
      @Override public boolean isAccessModeSupported(AccessMode m) { return fin ? m.kind() == 0 : super.isAccessModeSupported(m); }
    };
  }

  static VarHandle forArray(Class<?> arrayClass) {
    return new VarHandle(arrayClass.getComponentType(), arrayClass, int.class) {
      Object read(Object[] c) { return java.lang.reflect.Array.get(c[0], (Integer) c[1]); }
      void write(Object[] c, Object v) {
        if (!varType.isPrimitive() && v != null && !arrayClass.getComponentType().isInstance(v)) throw new ArrayStoreException(v.getClass().getName());
        java.lang.reflect.Array.set(c[0], (Integer) c[1], v);
      }
    };
  }

  /** a byte[] or ByteBuffer seen as an array of viewArrayClass's elements, in byteOrder */
  static VarHandle forByteView(Class<?> viewArrayClass, ByteOrder order, boolean buffer) {
    if (!viewArrayClass.isArray()) throw new IllegalArgumentException("not an array class: " + viewArrayClass.getName());
    Class<?> t = viewArrayClass.getComponentType();
    int size = t == short.class || t == char.class ? 2 : t == int.class || t == float.class ? 4 : t == long.class || t == double.class ? 8 : 0;
    if (size == 0) throw new UnsupportedOperationException("Unsupported component type " + t.getName());
    return new VarHandle(t, buffer ? ByteBuffer.class : byte[].class, int.class) {
      private ByteBuffer view(Object[] c) {
        ByteBuffer b = buffer ? ((ByteBuffer) c[0]).duplicate() : ByteBuffer.wrap((byte[]) c[0]);
        return b.order(order);
      }
      private int index(Object[] c, ByteBuffer b) {
        int i = (Integer) c[1];
        if (i < 0 || i > b.limit() - size) throw new IndexOutOfBoundsException("index " + i + ", length " + b.limit());
        return i;
      }
      Object read(Object[] c) {
        ByteBuffer b = view(c);
        int i = index(c, b);
        if (t == short.class) return b.getShort(i);
        if (t == char.class) return b.getChar(i);
        if (t == int.class) return b.getInt(i);
        if (t == float.class) return b.getFloat(i);
        if (t == long.class) return b.getLong(i);
        return b.getDouble(i);
      }
      void write(Object[] c, Object v) {
        if (buffer && ((ByteBuffer) c[0]).isReadOnly()) throw new java.nio.ReadOnlyBufferException();
        ByteBuffer b = view(c);
        int i = index(c, b);
        if (t == short.class) b.putShort(i, (Short) v);
        else if (t == char.class) b.putChar(i, (Character) v);
        else if (t == int.class) b.putInt(i, (Integer) v);
        else if (t == float.class) b.putFloat(i, (Float) v);
        else if (t == long.class) b.putLong(i, (Long) v);
        else b.putDouble(i, (Double) v);
      }
      @Override void checkAtomic(Object[] c, AccessMode m) {
        if ((Integer) c[1] % size != 0) throw new IllegalStateException("Misaligned access at index: " + c[1]);
      }
      @Override public boolean isAccessModeSupported(AccessMode m) {
        int k = m.kind();
        if (t == short.class || t == char.class) return k <= 1;
        if (k == 5) return t == int.class || t == long.class;
        if (k >= 6) return t == int.class || t == long.class;
        return true;
      }
    };
  }
}
