package a2w.jdk.lang.invoke;

import java.util.Objects;

/**
 * The handles java.lang.runtime's bootstrap methods make (ObjectMethods for records, SwitchBootstraps for pattern
 * switches): they live here for MethodHandle's package-private call(). Not part of the API.
 */
public final class RuntimeBootstraps {
  private RuntimeBootstraps() {}

  /** ObjectMethods.bootstrap: a record's equals, hashCode or toString over its component getters */
  public static Object objectMethod(MethodHandles.Lookup lookup, String methodName, TypeDescriptor type, Class<?> recordClass,
      String names, MethodHandle... getters) {
    Objects.requireNonNull(lookup);
    Objects.requireNonNull(methodName);
    Objects.requireNonNull(type);
    Objects.requireNonNull(recordClass);
    Objects.requireNonNull(names);
    Objects.requireNonNull(getters);
    for (MethodHandle g : getters) Objects.requireNonNull(g);
    final String[] comps = names.isEmpty() ? new String[0] : names.split(";");
    if (comps.length != getters.length) throw new IllegalArgumentException("names " + names + " do not match the getters");
    final MethodHandle[] gs = getters.clone();
    MethodHandle mh;
    switch (methodName) {
      case "equals":
        mh = new MethodHandle(MethodType.methodType(boolean.class, recordClass, Object.class)) {
          Object call(Object[] a) throws Throwable {
            Object x = a[0], y = a[1];
            if (x == null) throw new NullPointerException();
            if (!recordClass.isInstance(y)) return false;
            for (MethodHandle g : gs) {
              Object u = g.call(new Object[] {x}), v = g.call(new Object[] {y});
              Class<?> t = g.type().returnType();
              boolean same = t == float.class ? Float.compare((Float) u, (Float) v) == 0
                  : t == double.class ? Double.compare((Double) u, (Double) v) == 0
                  : t.isPrimitive() ? u.equals(v) : Objects.equals(u, v);
              if (!same) return false;
            }
            return true;
          }
        };
        break;
      case "hashCode":
        mh = new MethodHandle(MethodType.methodType(int.class, recordClass)) {
          Object call(Object[] a) throws Throwable {
            if (a[0] == null) throw new NullPointerException();
            int h = 0;
            for (MethodHandle g : gs) h = h * 31 + Objects.hashCode(g.call(new Object[] {a[0]}));
            return h;
          }
        };
        break;
      case "toString":
        mh = new MethodHandle(MethodType.methodType(String.class, recordClass)) {
          Object call(Object[] a) throws Throwable {
            if (a[0] == null) throw new NullPointerException();
            StringBuilder sb = new StringBuilder(recordClass.getSimpleName()).append('[');
            for (int i = 0; i < gs.length; i++) {
              if (i > 0) sb.append(", ");
              sb.append(comps[i]).append('=').append(gs[i].call(new Object[] {a[0]}));
            }
            return sb.append(']').toString();
          }
        };
        break;
      default:
        throw new IllegalArgumentException(methodName);
    }
    if (type instanceof MethodType) {
      if (!type.equals(mh.type())) throw new IllegalArgumentException("Bad method type: " + type);
      return new ConstantCallSite(mh);
    }
    return mh;
  }

  /** SwitchBootstraps.typeSwitch: (target, restart) -> the index of the first label from restart that matches */
  public static CallSite typeSwitch(MethodHandles.Lookup lookup, String invocationName, MethodType invocationType, Object... labels) {
    if (invocationType.parameterCount() != 2 || invocationType.returnType() != int.class || invocationType.parameterType(0).isPrimitive()
        || invocationType.parameterType(1) != int.class)
      throw new IllegalArgumentException("Illegal invocation type " + invocationType);
    final Object[] ls = labels.clone();
    for (Object l : ls) {
      Objects.requireNonNull(l);
      if (!(l instanceof Class) && !(l instanceof String) && !(l instanceof Integer))
        throw new IllegalArgumentException("label with illegal type found: " + l.getClass());
    }
    return new ConstantCallSite(new MethodHandle(invocationType) {
      Object call(Object[] a) {
        Object target = a[0];
        int restart = (Integer) a[1];
        Objects.checkIndex(restart, ls.length + 1);
        if (target == null) return -1;
        for (int i = restart; i < ls.length; i++) {
          Object l = ls[i];
          if (l instanceof Class) { if (((Class<?>) l).isInstance(target)) return i; }
          else if (l instanceof Integer) {
            int v = (Integer) l;
            if (target instanceof Number && ((Number) target).intValue() == v) return i;
            if (target instanceof Character && (Character) target == v) return i;
          } else if (l.equals(target)) return i;
        }
        return ls.length;
      }
    });
  }

  /** SwitchBootstraps.enumSwitch: labels are an enum's constant names or classes */
  public static CallSite enumSwitch(MethodHandles.Lookup lookup, String invocationName, MethodType invocationType, Object... labels) {
    if (invocationType.parameterCount() != 2 || invocationType.returnType() != int.class || !invocationType.parameterType(0).isEnum()
        || invocationType.parameterType(1) != int.class)
      throw new IllegalArgumentException("Illegal invocation type " + invocationType);
    final Object[] ls = labels.clone();
    for (Object l : ls) {
      Objects.requireNonNull(l);
      if (!(l instanceof Class) && !(l instanceof String)) throw new IllegalArgumentException("label with illegal type found: " + l.getClass());
    }
    return new ConstantCallSite(new MethodHandle(invocationType) {
      Object call(Object[] a) {
        Object target = a[0];
        int restart = (Integer) a[1];
        Objects.checkIndex(restart, ls.length + 1);
        if (target == null) return -1;
        for (int i = restart; i < ls.length; i++) {
          Object l = ls[i];
          if (l instanceof Class ? ((Class<?>) l).isInstance(target) : ((Enum<?>) target).name().equals(l)) return i;
        }
        return ls.length;
      }
    });
  }
}
