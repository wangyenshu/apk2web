package a2w.jdk.lang.invoke;

/**
 * Helpers of the page's method handles: boxed values (every argument and result travels as an Object, a primitive
 * one as its wrapper) and the conversions MethodHandle.asType and MethodHandles.explicitCastArguments apply.
 */
public final class Invoke {
  private Invoke() { }

  static final Class<?>[] PRIMS = {boolean.class, byte.class, short.class, char.class, int.class, long.class, float.class, double.class, void.class};
  static final Class<?>[] WRAPS = {Boolean.class, Byte.class, Short.class, Character.class, Integer.class, Long.class, Float.class, Double.class, Void.class};

  public static Class<?> wrapper(Class<?> c) {
    for (int i = 0; i < PRIMS.length; i++) if (PRIMS[i] == c) return WRAPS[i];
    return c;
  }
  public static Class<?> unwrapper(Class<?> c) {
    for (int i = 0; i < WRAPS.length; i++) if (WRAPS[i] == c) return PRIMS[i];
    return c;
  }
  static boolean isWrapper(Class<?> c) { return unwrapper(c) != c; }

  static String descriptor(Class<?> c) {
    if (c.isPrimitive()) {
      if (c == boolean.class) return "Z";
      if (c == byte.class) return "B";
      if (c == short.class) return "S";
      if (c == char.class) return "C";
      if (c == int.class) return "I";
      if (c == long.class) return "J";
      if (c == float.class) return "F";
      if (c == double.class) return "D";
      return "V";
    }
    if (c.isArray()) return "[" + descriptor(c.getComponentType());
    return "L" + c.getName().replace('.', '/') + ";";
  }

  /** a class by binary name: the page's registered classes, then the common library classes */
  static Class<?> classNamed(String name) {
    try {
      return a2w.Reflection.forName(name);
    } catch (ClassNotFoundException e) {
      switch (name) {
        case "java.lang.Object": return Object.class;
        case "java.lang.String": return String.class;
        case "java.lang.Class": return Class.class;
        case "java.lang.Integer": return Integer.class;
        case "java.lang.Long": return Long.class;
        case "java.lang.Short": return Short.class;
        case "java.lang.Byte": return Byte.class;
        case "java.lang.Character": return Character.class;
        case "java.lang.Boolean": return Boolean.class;
        case "java.lang.Float": return Float.class;
        case "java.lang.Double": return Double.class;
        case "java.lang.Number": return Number.class;
        case "java.lang.CharSequence": return CharSequence.class;
        case "java.lang.Throwable": return Throwable.class;
        case "java.lang.Runnable": return Runnable.class;
        case "java.util.List": return java.util.List.class;
        case "java.util.Map": return java.util.Map.class;
        case "java.util.Collection": return java.util.Collection.class;
        default: throw new TypeNotPresentException(name, e);
      }
    }
  }

  /** the zero of a type: 0, false, '\0', or null */
  static Object zero(Class<?> c) {
    if (!c.isPrimitive() || c == void.class) return null;
    if (c == boolean.class) return Boolean.FALSE;
    if (c == char.class) return (char) 0;
    return primitive(0L, 0.0, c);
  }

  private static int rank(Class<?> c) {
    if (c == byte.class) return 1;
    if (c == short.class) return 2;
    if (c == char.class) return 2;
    if (c == int.class) return 3;
    if (c == long.class) return 4;
    if (c == float.class) return 5;
    if (c == double.class) return 6;
    return 0;
  }

  /** JLS 5.1.2 */
  static boolean widens(Class<?> from, Class<?> to) {
    if (from == to) return true;
    if (from == boolean.class || to == boolean.class || from == void.class || to == void.class) return false;
    if (to == char.class) return false;
    if (from == char.class) return rank(to) >= 3;
    if (from == short.class && to == byte.class) return false;
    return rank(from) < rank(to);
  }

  /** whether asType can convert from a value of type from to type to (JLS method invocation conversions, and casts) */
  static boolean canConvert(Class<?> from, Class<?> to) {
    if (from == to || to == void.class) return true;
    if (from == void.class) return true;   // (a return value introduced: null or zero)
    if (from.isPrimitive() && to.isPrimitive()) return widens(from, to);
    if (from.isPrimitive()) return to.isAssignableFrom(wrapper(from));
    if (to.isPrimitive()) {
      // unboxing: from must be a wrapper (that widens to to) or a supertype of one
      Class<?> p = unwrapper(from);
      if (p != from) return widens(p, to);
      return from.isAssignableFrom(wrapper(to)) || from == Object.class || from == Number.class
          || from == java.io.Serializable.class || from == Comparable.class;
    }
    return true;   // a cast
  }

  /** a value of type from, as a value of type to (asType); explicit: explicitCastArguments' more permissive rules */
  static Object convert(Object v, Class<?> from, Class<?> to, boolean explicit) {
    if (from == to) return v;
    if (to == void.class) return null;
    if (from == void.class) return zero(to);
    if (!to.isPrimitive()) {
      if (from.isPrimitive() && explicit && isWrapper(to) && to != Void.class) v = primitiveConvert(v, unwrapper(to), true);
      if (v != null && !to.isInstance(v)) throw new ClassCastException("Cannot cast " + v.getClass().getName() + " to " + to.getName());
      return v;
    }
    // to a primitive
    if (v == null) {
      if (explicit) return zero(to);
      throw new NullPointerException("null cannot be unboxed to " + to.getName());
    }
    if (!from.isPrimitive()) {
      Class<?> p = unwrapper(v.getClass());
      if (p == v.getClass()) throw new ClassCastException("Cannot cast " + v.getClass().getName() + " to " + wrapper(to).getName());
      if (!explicit && !widens(p, to)) throw new ClassCastException("Cannot cast " + v.getClass().getName() + " to " + wrapper(to).getName());
    }
    return primitiveConvert(v, to, explicit);
  }

  /** a boxed primitive converted to primitive type to (narrowing too; a boolean as one bit when explicit) */
  static Object primitiveConvert(Object v, Class<?> to, boolean explicit) {
    if (to == boolean.class) {
      if (v instanceof Boolean) return v;
      long l = v instanceof Character ? (Character) v : ((Number) v).longValue();
      return (l & 1) != 0;
    }
    if (v instanceof Boolean) return primitive(((Boolean) v) ? 1 : 0, ((Boolean) v) ? 1 : 0, to);
    if (v instanceof Character) {
      char c = (Character) v;
      return to == char.class ? (Object) c : primitive(c, c, to);
    }
    Number n = (Number) v;
    if (to == char.class) return (char) n.intValue();
    boolean fp = n instanceof Float || n instanceof Double;
    return fp ? primitiveFp(n.doubleValue(), to) : primitive(n.longValue(), n.doubleValue(), to);
  }

  private static Object primitiveFp(double d, Class<?> to) {
    if (to == double.class) return d;
    if (to == float.class) return (float) d;
    if (to == long.class) return (long) d;
    if (to == int.class) return (int) d;
    if (to == short.class) return (short) (int) d;
    if (to == byte.class) return (byte) (int) d;
    throw new IllegalArgumentException(to.getName());
  }

  private static Object primitive(long l, double d, Class<?> to) {
    if (to == long.class) return l;
    if (to == int.class) return (int) l;
    if (to == short.class) return (short) l;
    if (to == byte.class) return (byte) l;
    if (to == double.class) return (double) l;
    if (to == float.class) return (float) l;
    if (to == char.class) return (char) l;
    throw new IllegalArgumentException(to.getName());
  }

  /** the raw class a value of type t would be boxed as (for arguments' checks) */
  static Object checkArg(Object v, Class<?> t) {
    if (t.isPrimitive()) {
      if (v == null || v.getClass() != wrapper(t)) throw new ClassCastException("Cannot cast " + (v == null ? "null" : v.getClass().getName()) + " to " + t.getName());
    } else if (v != null && !t.isInstance(v)) {
      throw new ClassCastException("Cannot cast " + v.getClass().getName() + " to " + t.getName());
    }
    return v;
  }

  /** rethrows any throwable unchecked (the handles' targets throw what they throw) */
  @SuppressWarnings("unchecked")
  static <T extends Throwable> RuntimeException sneaky(Throwable t) throws T { throw (T) t; }
}
