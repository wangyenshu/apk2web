package a2w.jdk.lang.invoke;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** java.lang.invoke.MethodType: a return type and parameter types (immutable). */
public final class MethodType implements java.io.Serializable, TypeDescriptor {
  private static final long serialVersionUID = 292L;
  private final Class<?> rtype;
  private final Class<?>[] ptypes;

  private MethodType(Class<?> rtype, Class<?>[] ptypes) {
    this.rtype = Objects.requireNonNull(rtype);
    int slots = 0;
    for (Class<?> p : ptypes) {
      Objects.requireNonNull(p);
      if (p == void.class) throw new IllegalArgumentException("parameter type cannot be void");
      slots += p == long.class || p == double.class ? 2 : 1;
    }
    if (slots > 255) throw new IllegalArgumentException("bad parameter count " + slots);
    this.ptypes = ptypes;
  }

  public static MethodType methodType(Class<?> rtype, Class<?>[] ptypes) { return new MethodType(rtype, ptypes.clone()); }
  public static MethodType methodType(Class<?> rtype, List<Class<?>> ptypes) { return new MethodType(rtype, ptypes.toArray(new Class<?>[0])); }
  public static MethodType methodType(Class<?> rtype, Class<?> ptype0, Class<?>... ptypes) {
    Class<?>[] all = new Class<?>[ptypes.length + 1];
    all[0] = ptype0;
    System.arraycopy(ptypes, 0, all, 1, ptypes.length);
    return new MethodType(rtype, all);
  }
  public static MethodType methodType(Class<?> rtype) { return new MethodType(rtype, new Class<?>[0]); }
  public static MethodType methodType(Class<?> rtype, Class<?> ptype0) { return new MethodType(rtype, new Class<?>[] {ptype0}); }
  public static MethodType methodType(Class<?> rtype, MethodType ptypes) { return new MethodType(rtype, ptypes.ptypes); }

  /** objectArgCount Objects (and a trailing Object[] if finalArray) returning Object */
  public static MethodType genericMethodType(int objectArgCount, boolean finalArray) {
    if (objectArgCount < 0 || objectArgCount > 255 - (finalArray ? 1 : 0)) throw new IllegalArgumentException("bad parameter count " + objectArgCount);
    Class<?>[] ps = new Class<?>[objectArgCount + (finalArray ? 1 : 0)];
    Arrays.fill(ps, Object.class);
    if (finalArray) ps[objectArgCount] = Object[].class;
    return new MethodType(Object.class, ps);
  }
  public static MethodType genericMethodType(int objectArgCount) { return genericMethodType(objectArgCount, false); }

  /** from a descriptor such as "(ILjava/lang/String;)V"; classes are the page's (the loader is not used) */
  public static MethodType fromMethodDescriptorString(String descriptor, ClassLoader loader) throws IllegalArgumentException, TypeNotPresentException {
    if (!descriptor.startsWith("(") || descriptor.indexOf(')') < 0 || descriptor.indexOf('.') >= 0) throw new IllegalArgumentException("not a method descriptor: " + descriptor);
    List<Class<?>> ps = new ArrayList<>();
    int[] pos = {1};
    while (descriptor.charAt(pos[0]) != ')') ps.add(parse(descriptor, pos));
    pos[0]++;
    Class<?> r = parse(descriptor, pos);
    if (pos[0] != descriptor.length()) throw new IllegalArgumentException("not a method descriptor: " + descriptor);
    return methodType(r, ps);
  }

  private static Class<?> parse(String d, int[] pos) {
    char c = d.charAt(pos[0]++);
    switch (c) {
      case 'Z': return boolean.class;
      case 'B': return byte.class;
      case 'C': return char.class;
      case 'S': return short.class;
      case 'I': return int.class;
      case 'J': return long.class;
      case 'F': return float.class;
      case 'D': return double.class;
      case 'V': return void.class;
      case '[': return java.lang.reflect.Array.newInstance(parse(d, pos), 0).getClass();
      case 'L': {
        int e = d.indexOf(';', pos[0]);
        if (e < 0) throw new IllegalArgumentException("not a method descriptor: " + d);
        String name = d.substring(pos[0], e).replace('/', '.');
        pos[0] = e + 1;
        return a2w.jdk.lang.invoke.Invoke.classNamed(name);
      }
      default: throw new IllegalArgumentException("not a method descriptor: " + d);
    }
  }

  public MethodType changeParameterType(int num, Class<?> nptype) {
    Class<?>[] ps = ptypes.clone();
    ps[num] = nptype;
    return new MethodType(rtype, ps);
  }
  public MethodType insertParameterTypes(int num, Class<?>... ptypesToInsert) {
    if (num < 0 || num > ptypes.length) throw new IndexOutOfBoundsException(Integer.toString(num));
    Class<?>[] ps = new Class<?>[ptypes.length + ptypesToInsert.length];
    System.arraycopy(ptypes, 0, ps, 0, num);
    System.arraycopy(ptypesToInsert, 0, ps, num, ptypesToInsert.length);
    System.arraycopy(ptypes, num, ps, num + ptypesToInsert.length, ptypes.length - num);
    return new MethodType(rtype, ps);
  }
  public MethodType appendParameterTypes(Class<?>... ptypesToInsert) { return insertParameterTypes(ptypes.length, ptypesToInsert); }
  public MethodType insertParameterTypes(int num, List<Class<?>> ptypesToInsert) { return insertParameterTypes(num, ptypesToInsert.toArray(new Class<?>[0])); }
  public MethodType appendParameterTypes(List<Class<?>> ptypesToInsert) { return insertParameterTypes(ptypes.length, ptypesToInsert); }
  public MethodType dropParameterTypes(int start, int end) {
    if (start < 0 || start > end || end > ptypes.length) throw new IndexOutOfBoundsException("start=" + start + " end=" + end);
    Class<?>[] ps = new Class<?>[ptypes.length - (end - start)];
    System.arraycopy(ptypes, 0, ps, 0, start);
    System.arraycopy(ptypes, end, ps, start, ptypes.length - end);
    return new MethodType(rtype, ps);
  }
  public MethodType changeReturnType(Class<?> nrtype) { return new MethodType(nrtype, ptypes); }

  public boolean hasPrimitives() {
    if (rtype.isPrimitive()) return true;
    for (Class<?> p : ptypes) if (p.isPrimitive()) return true;
    return false;
  }
  public boolean hasWrappers() { return unwrap() != this; }

  /** reference types as Object */
  public MethodType erase() {
    Class<?>[] ps = new Class<?>[ptypes.length];
    for (int i = 0; i < ps.length; i++) ps[i] = ptypes[i].isPrimitive() ? ptypes[i] : Object.class;
    return new MethodType(rtype.isPrimitive() ? rtype : Object.class, ps);
  }
  public MethodType generic() { return genericMethodType(ptypes.length); }

  /** primitives as their wrappers (void as Void) */
  public MethodType wrap() {
    Class<?>[] ps = new Class<?>[ptypes.length];
    for (int i = 0; i < ps.length; i++) ps[i] = Invoke.wrapper(ptypes[i]);
    return new MethodType(Invoke.wrapper(rtype), ps);
  }
  /** wrappers as their primitives */
  public MethodType unwrap() {
    boolean changed = false;
    Class<?>[] ps = new Class<?>[ptypes.length];
    for (int i = 0; i < ps.length; i++) { ps[i] = Invoke.unwrapper(ptypes[i]); changed |= ps[i] != ptypes[i]; }
    Class<?> r = Invoke.unwrapper(rtype);
    if (!changed && r == rtype) return this;
    return new MethodType(r, ps);
  }

  public Class<?> parameterType(int num) { return ptypes[num]; }
  public int parameterCount() { return ptypes.length; }
  public Class<?> returnType() { return rtype; }
  public List<Class<?>> parameterList() { return Collections.unmodifiableList(Arrays.asList(ptypes.clone())); }
  public Class<?> lastParameterType() { return ptypes.length == 0 ? void.class : ptypes[ptypes.length - 1]; }
  public Class<?>[] parameterArray() { return ptypes.clone(); }

  Class<?>[] ptypes() { return ptypes; }

  @Override public boolean equals(Object x) {
    if (this == x) return true;
    if (!(x instanceof MethodType)) return false;
    MethodType t = (MethodType) x;
    return rtype == t.rtype && Arrays.equals(ptypes, t.ptypes);
  }
  @Override public int hashCode() {
    int h = 31 + rtype.hashCode();
    for (Class<?> p : ptypes) h = 31 * h + p.hashCode();
    return h;
  }

  /** "(int,String)void" */
  @Override public String toString() {
    StringBuilder sb = new StringBuilder("(");
    for (int i = 0; i < ptypes.length; i++) sb.append(i == 0 ? "" : ",").append(ptypes[i].getSimpleName());
    return sb.append(')').append(rtype.getSimpleName()).toString();
  }

  public String toMethodDescriptorString() {
    StringBuilder sb = new StringBuilder("(");
    for (Class<?> p : ptypes) sb.append(Invoke.descriptor(p));
    return sb.append(')').append(Invoke.descriptor(rtype)).toString();
  }
  public String descriptorString() { return toMethodDescriptorString(); }
}
