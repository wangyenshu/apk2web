package a2w.jdk.lang.invoke;

import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;

/**
 * java.lang.invoke.MethodHandles: lookups over the page's reflection tables (the methods, constructors and fields the
 * linker registered: those named in strings and class literals next to the lookup calls), and the combinators.
 */
public class MethodHandles {
  private MethodHandles() { }

  private static final int ALL_MODES = Lookup.PUBLIC | Lookup.PRIVATE | Lookup.PROTECTED | Lookup.PACKAGE | Lookup.MODULE | Lookup.ORIGINAL;

  /** a lookup with full access in the caller's class (the linker passes the caller: a2w$lookup) */
  public static Lookup lookup() { return new Lookup(Object.class, ALL_MODES); }
  public static Lookup a2w$lookup(Class<?> caller) { return new Lookup(caller, ALL_MODES); }
  public static Lookup publicLookup() { return new Lookup(Object.class, Lookup.UNCONDITIONAL); }

  public static Lookup privateLookupIn(Class<?> targetClass, Lookup caller) throws IllegalAccessException {
    Objects.requireNonNull(caller);
    if (targetClass.isPrimitive() || targetClass.isArray()) throw new IllegalArgumentException(targetClass + " is a primitive or array class");
    if ((caller.lookupModes() & Lookup.PRIVATE) == 0) throw new IllegalAccessException("caller does not have PRIVATE lookup mode");
    return new Lookup(targetClass, ALL_MODES & ~Lookup.ORIGINAL);
  }

  /** a method handle constant of the app's code (an ASM Handle's tag, owner, name and descriptor) */
  public static MethodHandle a2w$handle(int tag, Class<?> owner, String name, String desc) throws ReflectiveOperationException {
    Lookup l = new Lookup(owner, ALL_MODES);
    if (tag <= 4) {
      Class<?> t = MethodType.fromMethodDescriptorString("()" + desc, null).returnType();
      switch (tag) {
        case 1: return l.findGetter(owner, name, t);
        case 2: return l.findStaticGetter(owner, name, t);
        case 3: return l.findSetter(owner, name, t);
        default: return l.findStaticSetter(owner, name, t);
      }
    }
    MethodType mt = MethodType.fromMethodDescriptorString(desc, null);
    switch (tag) {
      case 6: return l.findStatic(owner, name, mt);
      case 7: return l.findSpecial(owner, name, mt, owner);
      case 8: return l.findConstructor(owner, mt);
      default: return l.findVirtual(owner, name, mt);
    }
  }

  public static <T extends java.lang.reflect.Member> T reflectAs(Class<T> expected, MethodHandle target) {
    return Lookup.direct(target).reflectAs(expected, null);
  }

  /** java.lang.invoke.MethodHandles.Lookup */
  public static final class Lookup {
    public static final int PUBLIC = Modifier.PUBLIC, PRIVATE = Modifier.PRIVATE, PROTECTED = Modifier.PROTECTED, PACKAGE = Modifier.STATIC,
        MODULE = PACKAGE << 1, UNCONDITIONAL = PACKAGE << 2, ORIGINAL = PACKAGE << 3;

    private final Class<?> lookupClass;
    private final int allowedModes;

    Lookup(Class<?> lookupClass, int allowedModes) {
      this.lookupClass = Objects.requireNonNull(lookupClass);
      this.allowedModes = allowedModes;
    }

    public Class<?> lookupClass() { return lookupClass; }
    public int lookupModes() { return allowedModes; }

    /** a lookup in another class: no private access there, nor package access in another package */
    public Lookup in(Class<?> requestedLookupClass) {
      Objects.requireNonNull(requestedLookupClass);
      if (requestedLookupClass == lookupClass) return this;
      int modes = allowedModes & ~(PRIVATE | PROTECTED | ORIGINAL);
      if (!packageOf(requestedLookupClass).equals(packageOf(lookupClass))) modes &= ~(PACKAGE | MODULE);
      return new Lookup(requestedLookupClass, modes);
    }

    private static String packageOf(Class<?> c) {
      String n = c.getName();
      int i = n.lastIndexOf('.');
      return i < 0 ? "" : n.substring(0, i);
    }

    @Override public String toString() {
      String n = lookupClass.getName();
      if (allowedModes == UNCONDITIONAL) return n + "/publicLookup";
      if (allowedModes == 0) return n + "/noaccess";
      if (allowedModes == PUBLIC) return n + "/public";
      return n;
    }

    private void checkAccess(Class<?> refc, int mods, String what) throws IllegalAccessException {
      if (Modifier.isPublic(mods)) return;
      if ((allowedModes & PRIVATE) != 0) return;   // (a full-power lookup)
      if ((allowedModes & PACKAGE) != 0 && !Modifier.isPrivate(mods) && packageOf(refc).equals(packageOf(lookupClass))) return;
      throw new IllegalAccessException("member is " + (Modifier.isPrivate(mods) ? "private" : "not public") + ": " + refc.getName() + "." + what + ", from " + this);
    }

    /** refc's method name of exactly type (in refc, its superclasses or its interfaces) */
    private a2w.jdk.reflect.Method method(Class<?> refc, String name, MethodType type) throws NoSuchMethodException {
      Objects.requireNonNull(name);
      ArrayList<Class<?>> order = new ArrayList<>();
      for (Class<?> k = refc; k != null; k = k.getSuperclass()) order.add(k);
      for (int i = 0; i < order.size(); i++)
        for (Class<?> itf : order.get(i).getInterfaces()) if (!order.contains(itf)) order.add(itf);
      if (refc.isInterface()) order.add(Object.class);
      for (Class<?> k : order)
        for (a2w.jdk.reflect.Method m : a2w.jdk.reflect.Method.named(k, name))
          if (Arrays.equals(m.getParameterTypes(), type.ptypes()) && m.getReturnType() == type.returnType()) return m;
      throw new NoSuchMethodException("no such method: " + refc.getName() + "." + name + type);
    }

    private a2w.jdk.reflect.Field field(Class<?> refc, String name, Class<?> type) throws NoSuchFieldException {
      Objects.requireNonNull(name);
      for (Class<?> k = refc; k != null; k = k.getSuperclass()) {
        try {
          a2w.jdk.reflect.Field f = a2w.jdk.reflect.Field.findDeclared(k, name);
          if (f.getType() == type) return f;
        } catch (NoSuchFieldException e) {
          // the superclass's
        }
      }
      throw new NoSuchFieldException("no such field: " + refc.getName() + "." + name + "/" + type.getName());
    }

    public MethodHandle findStatic(Class<?> refc, String name, MethodType type) throws NoSuchMethodException, IllegalAccessException {
      a2w.jdk.reflect.Method m = method(refc, name, type);
      if (!Modifier.isStatic(m.getModifiers())) throw new IllegalAccessException("expected a static method: " + m);
      checkAccess(refc, m.getModifiers(), name);
      return varargs(new Handles.Direct(type, MethodHandleInfo.REF_invokeStatic, m.getDeclaringClass(), name, type, m, null, null), m.isVarArgs());
    }

    public MethodHandle findVirtual(Class<?> refc, String name, MethodType type) throws NoSuchMethodException, IllegalAccessException {
      // MethodHandle's own invokers
      if (refc == MethodHandle.class && (name.equals("invokeExact") || name.equals("invoke"))) {
        MethodHandle inv = name.equals("invokeExact") ? exactInvoker(type) : invoker(type);
        return inv;
      }
      a2w.jdk.reflect.Method m = method(refc, name, type);
      if (Modifier.isStatic(m.getModifiers())) throw new IllegalAccessException("expected a non-static method: " + m);
      checkAccess(refc, m.getModifiers(), name);
      int kind = refc.isInterface() ? MethodHandleInfo.REF_invokeInterface : MethodHandleInfo.REF_invokeVirtual;
      return varargs(new Handles.Direct(type.insertParameterTypes(0, refc), kind, m.getDeclaringClass(), name, type, m, null, null), m.isVarArgs());
    }

    /** an invokespecial of the method from specialCaller (the page dispatches it as a virtual call) */
    public MethodHandle findSpecial(Class<?> refc, String name, MethodType type, Class<?> specialCaller) throws NoSuchMethodException, IllegalAccessException {
      Objects.requireNonNull(specialCaller);
      if ((allowedModes & PRIVATE) == 0) throw new IllegalAccessException("no private access for invokespecial: " + specialCaller + ", from " + this);
      a2w.jdk.reflect.Method m = method(refc, name, type);
      if (Modifier.isStatic(m.getModifiers())) throw new IllegalAccessException("expected a non-static method: " + m);
      return varargs(new Handles.Direct(type.insertParameterTypes(0, specialCaller), MethodHandleInfo.REF_invokeSpecial, m.getDeclaringClass(), name, type, m, null, null), m.isVarArgs());
    }

    public MethodHandle findConstructor(Class<?> refc, MethodType type) throws NoSuchMethodException, IllegalAccessException {
      if (type.returnType() != void.class) throw new NoSuchMethodException("no such constructor: " + refc.getName() + ".<init>" + type);
      if (refc.isArray()) throw new NoSuchMethodException("no constructor for array class: " + refc.getName());
      a2w.jdk.reflect.Constructor<?> c = a2w.jdk.reflect.Constructor.find(refc, type.parameterArray());
      if (c == null) throw new NoSuchMethodException("no such constructor: " + refc.getName() + ".<init>" + type);
      checkAccess(refc, c.getModifiers(), "<init>");
      return varargs(new Handles.Direct(type.changeReturnType(refc), MethodHandleInfo.REF_newInvokeSpecial, refc, "<init>", type, null, c, null), c.isVarArgs());
    }

    public MethodHandle findGetter(Class<?> refc, String name, Class<?> type) throws NoSuchFieldException, IllegalAccessException {
      a2w.jdk.reflect.Field f = instanceField(refc, name, type);
      return new Handles.Direct(MethodType.methodType(type, refc), MethodHandleInfo.REF_getField, f.getDeclaringClass(), name, MethodType.methodType(type), null, null, f);
    }

    public MethodHandle findSetter(Class<?> refc, String name, Class<?> type) throws NoSuchFieldException, IllegalAccessException {
      a2w.jdk.reflect.Field f = instanceField(refc, name, type);
      if (Modifier.isFinal(f.getModifiers())) throw new IllegalAccessException("final field has no write access: " + f);
      return new Handles.Direct(MethodType.methodType(void.class, refc, type), MethodHandleInfo.REF_putField, f.getDeclaringClass(), name, MethodType.methodType(void.class, type), null, null, f);
    }

    public MethodHandle findStaticGetter(Class<?> refc, String name, Class<?> type) throws NoSuchFieldException, IllegalAccessException {
      a2w.jdk.reflect.Field f = staticField(refc, name, type);
      return new Handles.Direct(MethodType.methodType(type), MethodHandleInfo.REF_getStatic, f.getDeclaringClass(), name, MethodType.methodType(type), null, null, f);
    }

    public MethodHandle findStaticSetter(Class<?> refc, String name, Class<?> type) throws NoSuchFieldException, IllegalAccessException {
      a2w.jdk.reflect.Field f = staticField(refc, name, type);
      if (Modifier.isFinal(f.getModifiers())) throw new IllegalAccessException("final field has no write access: " + f);
      return new Handles.Direct(MethodType.methodType(void.class, type), MethodHandleInfo.REF_putStatic, f.getDeclaringClass(), name, MethodType.methodType(void.class, type), null, null, f);
    }

    private a2w.jdk.reflect.Field instanceField(Class<?> refc, String name, Class<?> type) throws NoSuchFieldException, IllegalAccessException {
      a2w.jdk.reflect.Field f = field(refc, name, type);
      if (Modifier.isStatic(f.getModifiers())) throw new IllegalAccessException("expected a non-static field: " + f);
      checkAccess(refc, f.getModifiers(), name);
      return f;
    }

    private a2w.jdk.reflect.Field staticField(Class<?> refc, String name, Class<?> type) throws NoSuchFieldException, IllegalAccessException {
      a2w.jdk.reflect.Field f = field(refc, name, type);
      if (!Modifier.isStatic(f.getModifiers())) throw new IllegalAccessException("expected a static field: " + f);
      checkAccess(refc, f.getModifiers(), name);
      return f;
    }

    public VarHandle findVarHandle(Class<?> recv, String name, Class<?> type) throws NoSuchFieldException, IllegalAccessException {
      return VarHandle.forField(instanceField(recv, name, type), recv);
    }

    public VarHandle findStaticVarHandle(Class<?> decl, String name, Class<?> type) throws NoSuchFieldException, IllegalAccessException {
      return VarHandle.forField(staticField(decl, name, type), null);
    }

    public VarHandle unreflectVarHandle(a2w.jdk.reflect.Field f) throws IllegalAccessException {
      checkAccess(f.getDeclaringClass(), f.getModifiers(), f.getName());
      return VarHandle.forField(f, Modifier.isStatic(f.getModifiers()) ? null : f.getDeclaringClass());
    }

    public MethodHandle bind(Object receiver, String name, MethodType type) throws NoSuchMethodException, IllegalAccessException {
      Class<?> refc = receiver.getClass();
      MethodHandle mh = findVirtual(refc, name, type);
      boolean va = mh.isVarargsCollector();
      MethodHandle bound = mh.asFixedArity().bindTo(receiver);
      return va ? bound.asVarargsCollector(type.lastParameterType()) : bound;
    }

    public MethodHandle unreflect(a2w.jdk.reflect.Method m) throws IllegalAccessException {
      if (!m.isAccessible()) checkAccess(m.getDeclaringClass(), m.getModifiers(), m.getName());
      MethodType mt = MethodType.methodType(m.getReturnType(), m.getParameterTypes());
      Class<?> d = m.getDeclaringClass();
      MethodHandle h = Modifier.isStatic(m.getModifiers())
          ? new Handles.Direct(mt, MethodHandleInfo.REF_invokeStatic, d, m.getName(), mt, m, null, null)
          : new Handles.Direct(mt.insertParameterTypes(0, d), d.isInterface() ? MethodHandleInfo.REF_invokeInterface : MethodHandleInfo.REF_invokeVirtual, d, m.getName(), mt, m, null, null);
      return varargs(h, m.isVarArgs());
    }

    public MethodHandle unreflectSpecial(a2w.jdk.reflect.Method m, Class<?> specialCaller) throws IllegalAccessException {
      Objects.requireNonNull(specialCaller);
      if ((allowedModes & PRIVATE) == 0) throw new IllegalAccessException("no private access for invokespecial: " + specialCaller + ", from " + this);
      if (Modifier.isStatic(m.getModifiers())) throw new IllegalAccessException("expected a non-static method: " + m);
      MethodType mt = MethodType.methodType(m.getReturnType(), m.getParameterTypes());
      return varargs(new Handles.Direct(mt.insertParameterTypes(0, specialCaller), MethodHandleInfo.REF_invokeSpecial, m.getDeclaringClass(), m.getName(), mt, m, null, null), m.isVarArgs());
    }

    public MethodHandle unreflectConstructor(a2w.jdk.reflect.Constructor<?> c) throws IllegalAccessException {
      if (!c.isAccessible()) checkAccess(c.getDeclaringClass(), c.getModifiers(), "<init>");
      MethodType mt = MethodType.methodType(void.class, c.getParameterTypes());
      return varargs(new Handles.Direct(mt.changeReturnType(c.getDeclaringClass()), MethodHandleInfo.REF_newInvokeSpecial, c.getDeclaringClass(), "<init>", mt, null, c, null), c.isVarArgs());
    }

    public MethodHandle unreflectGetter(a2w.jdk.reflect.Field f) throws IllegalAccessException {
      if (!f.isAccessible()) checkAccess(f.getDeclaringClass(), f.getModifiers(), f.getName());
      boolean st = Modifier.isStatic(f.getModifiers());
      MethodType mt = MethodType.methodType(f.getType());
      return new Handles.Direct(st ? mt : mt.insertParameterTypes(0, f.getDeclaringClass()), st ? MethodHandleInfo.REF_getStatic : MethodHandleInfo.REF_getField,
          f.getDeclaringClass(), f.getName(), mt, null, null, f);
    }

    public MethodHandle unreflectSetter(a2w.jdk.reflect.Field f) throws IllegalAccessException {
      if (Modifier.isFinal(f.getModifiers()) && (Modifier.isStatic(f.getModifiers()) || !f.isAccessible())) throw new IllegalAccessException("final field has no write access: " + f);
      if (!f.isAccessible()) checkAccess(f.getDeclaringClass(), f.getModifiers(), f.getName());
      boolean st = Modifier.isStatic(f.getModifiers());
      MethodType mt = MethodType.methodType(void.class, f.getType());
      return new Handles.Direct(st ? mt : mt.insertParameterTypes(0, f.getDeclaringClass()), st ? MethodHandleInfo.REF_putStatic : MethodHandleInfo.REF_putField,
          f.getDeclaringClass(), f.getName(), mt, null, null, f);
    }

    public MethodHandleInfo revealDirect(MethodHandle target) { return direct(target); }

    static Handles.Direct direct(MethodHandle target) {
      MethodHandle h = target;
      if (h instanceof Handles.VarargsCollector) h = ((Handles.VarargsCollector) h).target;
      if (!(h instanceof Handles.Direct)) throw new IllegalArgumentException("not a direct method handle");
      return (Handles.Direct) h;
    }
  }

  static MethodHandle varargs(MethodHandle h, boolean isVarArgs) {
    return isVarArgs && h.type.parameterCount() > 0 && h.type.lastParameterType().isArray() ? new Handles.VarargsCollector(h, h.type.lastParameterType()) : h;
  }

  /** a call site's handle before its target is set */
  static MethodHandle uninitialized(MethodType type) {
    return new MethodHandle(type) {
      Object call(Object[] a) { throw new IllegalStateException("uninitialized call site"); }
    };
  }

  // ---------------------------------------------------------------- arrays

  private static void checkArray(Class<?> arrayClass) {
    if (!arrayClass.isArray()) throw new IllegalArgumentException("not an array class: " + arrayClass.getName());
  }
  public static MethodHandle arrayConstructor(Class<?> arrayClass) {
    checkArray(arrayClass);
    return new Handles.ArrayAccess(MethodType.methodType(arrayClass, int.class), 3);
  }
  public static MethodHandle arrayLength(Class<?> arrayClass) {
    checkArray(arrayClass);
    return new Handles.ArrayAccess(MethodType.methodType(int.class, arrayClass), 2);
  }
  public static MethodHandle arrayElementGetter(Class<?> arrayClass) {
    checkArray(arrayClass);
    return new Handles.ArrayAccess(MethodType.methodType(arrayClass.getComponentType(), arrayClass, int.class), 0);
  }
  public static MethodHandle arrayElementSetter(Class<?> arrayClass) {
    checkArray(arrayClass);
    return new Handles.ArrayAccess(MethodType.methodType(void.class, arrayClass, int.class, arrayClass.getComponentType()), 1);
  }
  public static VarHandle arrayElementVarHandle(Class<?> arrayClass) {
    checkArray(arrayClass);
    return VarHandle.forArray(arrayClass);
  }
  public static VarHandle byteArrayViewVarHandle(Class<?> viewArrayClass, java.nio.ByteOrder byteOrder) {
    return VarHandle.forByteView(viewArrayClass, Objects.requireNonNull(byteOrder), false);
  }
  public static VarHandle byteBufferViewVarHandle(Class<?> viewArrayClass, java.nio.ByteOrder byteOrder) {
    return VarHandle.forByteView(viewArrayClass, Objects.requireNonNull(byteOrder), true);
  }

  // ---------------------------------------------------------------- invokers

  public static MethodHandle spreadInvoker(MethodType type, int leadingArgCount) {
    if (leadingArgCount < 0 || leadingArgCount > type.parameterCount()) throw new IllegalArgumentException("bad argument count " + leadingArgCount);
    return invoker(type.generic()).asSpreader(Object[].class, type.parameterCount() - leadingArgCount)
        .asType(MethodType.genericMethodType(leadingArgCount, true).insertParameterTypes(0, MethodHandle.class));
  }
  public static MethodHandle exactInvoker(MethodType type) { return new Handles.Invoker(type, true); }
  public static MethodHandle invoker(MethodType type) { return new Handles.Invoker(type, false); }
  public static MethodHandle varHandleExactInvoker(VarHandle.AccessMode accessMode, MethodType type) {
    return new Handles.VarAccess(type.insertParameterTypes(0, VarHandle.class), null, Objects.requireNonNull(accessMode), true);
  }
  public static MethodHandle varHandleInvoker(VarHandle.AccessMode accessMode, MethodType type) {
    return new Handles.VarAccess(type.insertParameterTypes(0, VarHandle.class), null, Objects.requireNonNull(accessMode), false);
  }

  // ---------------------------------------------------------------- argument and return adapters

  public static MethodHandle explicitCastArguments(MethodHandle target, MethodType newType) {
    if (target.type.equals(newType)) return target;
    return target.convert(newType, true);
  }

  public static MethodHandle permuteArguments(MethodHandle target, MethodType newType, int... reorder) {
    MethodType old = target.type;
    if (reorder.length != old.parameterCount()) throw new IllegalArgumentException("bad reorder array: " + Arrays.toString(reorder));
    for (int i = 0; i < reorder.length; i++) {
      int j = reorder[i];
      if (j < 0 || j >= newType.parameterCount()) throw new IllegalArgumentException("index is out of bounds for new type: " + j);
      if (newType.parameterType(j) != old.parameterType(i)) throw new IllegalArgumentException("parameter types do not match after reorder: " + old + ", " + newType);
    }
    if (newType.returnType() != old.returnType()) throw new IllegalArgumentException("return types do not match: " + old + ", " + newType);
    return new Handles.Permuted(target, newType, reorder.clone());
  }

  public static MethodHandle constant(Class<?> type, Object value) {
    if (type == void.class) throw new IllegalArgumentException("void type");
    Object v = type.isPrimitive() ? Invoke.convert(Objects.requireNonNull(value), Object.class, type, false) : type.cast(value);
    return new Handles.Constant(MethodType.methodType(type), v);
  }

  public static MethodHandle identity(Class<?> type) {
    if (type == void.class) throw new IllegalArgumentException("void type");
    return new Handles.Identity(MethodType.methodType(type, type));
  }

  public static MethodHandle zero(Class<?> type) {
    Objects.requireNonNull(type);
    return new Handles.Constant(MethodType.methodType(type), Invoke.zero(type));
  }

  public static MethodHandle empty(MethodType type) { return new Handles.Constant(type, Invoke.zero(type.returnType())); }

  public static MethodHandle insertArguments(MethodHandle target, int pos, Object... values) {
    MethodType t = target.type;
    if (pos < 0 || pos + values.length > t.parameterCount()) throw new IllegalArgumentException("no argument type to append");
    Object[] vs = new Object[values.length];
    for (int i = 0; i < vs.length; i++) vs[i] = Invoke.convert(values[i], Object.class, t.parameterType(pos + i), false);
    return new Handles.Inserted(target, pos, vs);
  }

  public static MethodHandle dropArguments(MethodHandle target, int pos, List<Class<?>> valueTypes) {
    return dropArguments(target, pos, valueTypes.toArray(new Class<?>[0]));
  }

  public static MethodHandle dropArguments(MethodHandle target, int pos, Class<?>... valueTypes) {
    MethodType t = target.type;
    if (pos < 0 || pos > t.parameterCount()) throw new IllegalArgumentException("no argument type to remove");
    if (valueTypes.length == 0) return target;
    return new Handles.Dropped(target, t.insertParameterTypes(pos, valueTypes), pos, valueTypes.length);
  }

  /** target adapted to newTypes: its parameters from skip found in newTypes at pos, the others dropped */
  public static MethodHandle dropArgumentsToMatch(MethodHandle target, int skip, List<Class<?>> newTypes, int pos) {
    List<Class<?>> old = target.type.parameterList();
    if (skip < 0 || skip > old.size() || pos < 0 || pos > newTypes.size()) throw new IllegalArgumentException("bad skip or position");
    List<Class<?>> match = old.subList(skip, old.size());
    if (pos + match.size() > newTypes.size() || !newTypes.subList(pos, pos + match.size()).equals(match))
      throw new IllegalArgumentException("argument lists do not match: " + match + ", " + newTypes);
    MethodHandle h = dropArguments(target, skip, newTypes.subList(0, pos));
    return dropArguments(h, skip + pos + match.size(), newTypes.subList(pos + match.size(), newTypes.size()));
  }

  public static MethodHandle dropReturn(MethodHandle target) { return target.asType(target.type.changeReturnType(void.class)); }

  public static MethodHandle filterArguments(MethodHandle target, int pos, MethodHandle... filters) {
    MethodType t = target.type;
    if (pos < 0 || pos + filters.length > t.parameterCount()) throw new IllegalArgumentException("too many filters");
    MethodType nt = t;
    for (int i = 0; i < filters.length; i++) {
      MethodHandle f = filters[i];
      if (f == null) continue;
      if (f.type.parameterCount() != 1 || f.type.returnType() != t.parameterType(pos + i))
        throw new IllegalArgumentException("target and filter types do not match: " + t + ", " + f.type);
      nt = nt.changeParameterType(pos + i, f.type.parameterType(0));
    }
    return new Handles.Filtered(target, nt, pos, filters.clone());
  }

  public static MethodHandle collectArguments(MethodHandle target, int pos, MethodHandle filter) {
    MethodType t = target.type, ft = filter.type;
    MethodType nt;
    if (ft.returnType() == void.class) {
      nt = t.insertParameterTypes(pos, ft.ptypes());
    } else {
      if (pos < 0 || pos >= t.parameterCount() || ft.returnType() != t.parameterType(pos))
        throw new IllegalArgumentException("target and filter types do not match: " + t + ", " + ft);
      nt = t.dropParameterTypes(pos, pos + 1).insertParameterTypes(pos, ft.ptypes());
    }
    return new Handles.Collected(target, nt, pos, filter);
  }

  public static MethodHandle filterReturnValue(MethodHandle target, MethodHandle filter) {
    Class<?> r = target.type.returnType();
    MethodType ft = filter.type;
    if (r == void.class ? ft.parameterCount() != 0 : ft.parameterCount() != 1 || ft.parameterType(0) != r)
      throw new IllegalArgumentException("target and filter types do not match: " + target.type + ", " + ft);
    return new Handles.FilteredReturn(target, filter);
  }

  public static MethodHandle foldArguments(MethodHandle target, MethodHandle combiner) { return foldArguments(target, 0, combiner); }

  public static MethodHandle foldArguments(MethodHandle target, int pos, MethodHandle combiner) {
    MethodType t = target.type, ct = combiner.type;
    boolean hasResult = ct.returnType() != void.class;
    if (hasResult && (pos >= t.parameterCount() || t.parameterType(pos) != ct.returnType()))
      throw new IllegalArgumentException("target and combiner types do not match: " + t + " != " + ct);
    MethodType nt = hasResult ? t.dropParameterTypes(pos, pos + 1) : t;
    if (pos + ct.parameterCount() > nt.parameterCount() || !nt.parameterList().subList(pos, pos + ct.parameterCount()).equals(ct.parameterList()))
      throw new IllegalArgumentException("target and combiner types do not match: " + t + " != " + ct);
    return new Handles.Folded(target, nt, pos, combiner);
  }

  public static MethodHandle guardWithTest(MethodHandle test, MethodHandle target, MethodHandle fallback) {
    MethodType gt = test.type, tt = target.type;
    if (gt.returnType() != boolean.class || gt.parameterCount() > tt.parameterCount()
        || !tt.parameterList().subList(0, gt.parameterCount()).equals(gt.parameterList()))
      throw new IllegalArgumentException("target and test types do not match: " + tt + ", " + gt);
    if (!tt.equals(fallback.type)) throw new IllegalArgumentException("target and fallback types must match: " + tt + " != " + fallback.type);
    return new Handles.Guard(test, target, fallback);
  }

  public static MethodHandle catchException(MethodHandle target, Class<? extends Throwable> exType, MethodHandle handler) {
    MethodType ht = handler.type, tt = target.type;
    if (ht.returnType() != tt.returnType() || ht.parameterCount() == 0 || !ht.parameterType(0).isAssignableFrom(exType)
        || ht.parameterCount() - 1 > tt.parameterCount() || !tt.parameterList().subList(0, ht.parameterCount() - 1).equals(ht.parameterList().subList(1, ht.parameterCount())))
      throw new IllegalArgumentException("target and handler types must match: " + tt + " != " + ht);
    return new Handles.Catch(target, Objects.requireNonNull(exType), handler);
  }

  public static MethodHandle throwException(Class<?> returnType, Class<? extends Throwable> exType) {
    if (!Throwable.class.isAssignableFrom(exType)) throw new ClassCastException(exType.getName());
    return new Handles.Thrower(MethodType.methodType(returnType, exType));
  }

  public static MethodHandle tryFinally(MethodHandle target, MethodHandle cleanup) {
    MethodType tt = target.type, ct = cleanup.type;
    Class<?> r = tt.returnType();
    int lead = r == void.class ? 1 : 2;
    if (ct.returnType() != r || ct.parameterCount() < lead || !Throwable.class.isAssignableFrom(ct.parameterType(0))
        || (r != void.class && ct.parameterType(1) != r) || ct.parameterCount() - lead > tt.parameterCount()
        || !tt.parameterList().subList(0, ct.parameterCount() - lead).equals(ct.parameterList().subList(lead, ct.parameterCount())))
      throw new IllegalArgumentException("target and cleanup types must match: " + tt + ", " + ct);
    return new Handles.TryFinally(target, cleanup);
  }

  public static MethodHandle tableSwitch(MethodHandle fallback, MethodHandle... targets) {
    MethodType t = fallback.type;
    if (t.parameterCount() < 1 || t.parameterType(0) != int.class) throw new IllegalArgumentException("Case actions must have int as leading parameter: " + t);
    for (MethodHandle h : targets) if (!h.type.equals(t)) throw new IllegalArgumentException("Case actions must have the same type: " + Arrays.toString(targets));
    return new Handles.Switch(fallback, targets.clone());
  }

  // ---------------------------------------------------------------- loops

  /** the loop's own parameters: the longest of the lists given (each a prefix of the others) */
  private static List<Class<?>> loopParams(List<List<Class<?>>> lists) {
    List<Class<?>> best = new ArrayList<>();
    for (List<Class<?>> l : lists) if (l.size() > best.size()) best = l;
    for (List<Class<?>> l : lists)
      if (!best.subList(0, l.size()).equals(l)) throw new IllegalArgumentException("found non-effectively identical parameter type lists: " + lists);
    return best;
  }

  private static List<Class<?>> after(MethodHandle h, int skip) {
    List<Class<?>> l = h.type.parameterList();
    return skip <= l.size() ? l.subList(skip, l.size()) : new ArrayList<>();
  }

  public static MethodHandle loop(MethodHandle[]... clauses) {
    if (clauses == null || clauses.length == 0) throw new IllegalArgumentException("null or no clauses passed");
    int n = clauses.length;
    MethodHandle[][] cs = new MethodHandle[n][4];
    for (int i = 0; i < n; i++) {
      if (clauses[i] == null || clauses[i].length > 4) throw new IllegalArgumentException("All loop clauses must be represented as MethodHandle arrays with at most 4 elements.");
      for (int k = 0; k < clauses[i].length; k++) cs[i][k] = clauses[i][k];
      if (cs[i][0] == null && cs[i][1] == null && cs[i][2] == null && cs[i][3] == null) throw new IllegalArgumentException("Clause has no handles");
    }
    // the iteration variables
    Class<?>[] vtypes = new Class<?>[n];
    List<Class<?>> vlist = new ArrayList<>();
    for (int i = 0; i < n; i++) {
      vtypes[i] = cs[i][0] != null ? cs[i][0].type.returnType() : cs[i][1] != null ? cs[i][1].type.returnType() : void.class;
      if (vtypes[i] != void.class) vlist.add(vtypes[i]);
    }
    // the loop parameters: the inits', else those after the variables
    List<List<Class<?>>> inits = new ArrayList<>(), others = new ArrayList<>();
    for (MethodHandle[] c : cs) {
      if (c[0] != null) inits.add(c[0].type.parameterList());
      for (int k = 1; k < 4; k++)
        if (c[k] != null) {
          List<Class<?>> p = c[k].type.parameterList();
          if (p.size() > vlist.size()) others.add(p.subList(vlist.size(), p.size()));
        }
    }
    List<Class<?>> aparams = loopParams(inits.isEmpty() ? others : inits);
    Class<?> rtype = void.class;
    for (MethodHandle[] c : cs) if (c[3] != null) { rtype = c[3].type.returnType(); break; }
    for (MethodHandle[] c : cs) if (c[3] != null && c[3].type.returnType() != rtype) throw new IllegalArgumentException("found non-identical finalizer return types");
    List<Class<?>> all = new ArrayList<>(vlist);
    all.addAll(aparams);
    int slot = 0;
    for (int i = 0; i < n; i++) {
      MethodHandle[] c = cs[i];
      if (c[1] == null) {
        if (vtypes[i] == void.class) c[1] = empty(MethodType.methodType(void.class));
        else c[1] = dropArguments(identity(vtypes[i]), 0, vlist.subList(0, slot));
      }
      if (c[2] == null) c[2] = dropArguments(constant(boolean.class, true), 0, new Class<?>[0]);
      if (c[3] == null) c[3] = empty(MethodType.methodType(rtype));
      if (vtypes[i] != void.class) slot++;
    }
    return new Handles.Loop(MethodType.methodType(rtype, aparams), cs, vtypes);
  }

  /** for (int i = start(a...), end = end(a...); i < end; ++i) v = body(v, i, a...); */
  public static MethodHandle countedLoop(MethodHandle start, MethodHandle end, MethodHandle init, MethodHandle body) {
    Objects.requireNonNull(start);
    Objects.requireNonNull(end);
    Class<?> v = body.type.returnType();
    if (start.type.returnType() != int.class || end.type.returnType() != int.class) throw new IllegalArgumentException("start and end must return int");
    int lead = v == void.class ? 1 : 2;
    List<List<Class<?>>> ls = new ArrayList<>();
    ls.add(start.type.parameterList());
    ls.add(end.type.parameterList());
    if (init != null) ls.add(init.type.parameterList());
    ls.add(after(body, lead));
    MethodType type = MethodType.methodType(v, loopParams(ls));
    return new MethodHandle(type) {
      Object call(Object[] a) throws Throwable {
        int i = (Integer) start.call(Handles.prefix(start, a)), e = (Integer) end.call(Handles.prefix(end, a));
        Object val = init != null ? init.call(Handles.prefix(init, a)) : Invoke.zero(v);
        for (; i < e; i++) {
          Object[] ba = v == void.class ? Handles.concat(new Object[] {i}, a) : Handles.concat(new Object[] {val, i}, a);
          Object r = body.call(Handles.prefix(body, ba));
          if (v != void.class) val = r;
        }
        return val;
      }
    };
  }

  public static MethodHandle countedLoop(MethodHandle iterations, MethodHandle init, MethodHandle body) {
    return countedLoop(dropArguments(constant(int.class, 0), 0, iterations.type.ptypes()), iterations, init, body);
  }

  /** v = init(a...); while (pred(v, a...)) v = body(v, a...); */
  public static MethodHandle whileLoop(MethodHandle init, MethodHandle pred, MethodHandle body) { return condLoop(init, pred, body, false); }

  /** v = init(a...); do v = body(v, a...); while (pred(v, a...)); */
  public static MethodHandle doWhileLoop(MethodHandle init, MethodHandle body, MethodHandle pred) { return condLoop(init, pred, body, true); }

  private static MethodHandle condLoop(MethodHandle init, MethodHandle pred, MethodHandle body, boolean doWhile) {
    Objects.requireNonNull(pred);
    Class<?> v = body.type.returnType();
    if (pred.type.returnType() != boolean.class) throw new IllegalArgumentException("pred must return boolean");
    int lead = v == void.class ? 0 : 1;
    List<List<Class<?>>> ls = new ArrayList<>();
    if (init != null) ls.add(init.type.parameterList());
    ls.add(after(body, lead));
    ls.add(after(pred, lead));
    MethodType type = MethodType.methodType(v, loopParams(ls));
    return new MethodHandle(type) {
      Object call(Object[] a) throws Throwable {
        Object val = init != null ? init.call(Handles.prefix(init, a)) : Invoke.zero(v);
        while (true) {
          if (!doWhile && !test(val, a)) return val;
          Object r = body.call(Handles.prefix(body, v == void.class ? a : Handles.concat(new Object[] {val}, a)));
          if (v != void.class) val = r;
          if (doWhile && !test(val, a)) return val;
        }
      }
      private boolean test(Object val, Object[] a) throws Throwable {
        return (Boolean) pred.call(Handles.prefix(pred, v == void.class ? a : Handles.concat(new Object[] {val}, a)));
      }
    };
  }

  /** it = iterator(a...) (a[0].iterator() without one); v = init(a...); while (it.hasNext()) v = body(v, it.next(), a...); */
  public static MethodHandle iteratedLoop(MethodHandle iterator, MethodHandle init, MethodHandle body) {
    Class<?> v = body.type.returnType();
    int lead = v == void.class ? 1 : 2;
    if (body.type.parameterCount() < lead) throw new IllegalArgumentException("body must take the element");
    List<List<Class<?>>> ls = new ArrayList<>();
    if (iterator != null) {
      if (!Iterator.class.isAssignableFrom(iterator.type.returnType())) throw new IllegalArgumentException("iteratedLoop first argument must have Iterator return type");
      ls.add(iterator.type.parameterList());
    }
    if (init != null) ls.add(init.type.parameterList());
    ls.add(after(body, lead));
    List<Class<?>> ps = loopParams(ls);
    if (iterator == null && ps.isEmpty()) ps = java.util.Collections.singletonList(Iterable.class);
    MethodType type = MethodType.methodType(v, ps);
    return new MethodHandle(type) {
      Object call(Object[] a) throws Throwable {
        Iterator<?> it = iterator != null ? (Iterator<?>) iterator.call(Handles.prefix(iterator, a)) : ((Iterable<?>) a[0]).iterator();
        Object val = init != null ? init.call(Handles.prefix(init, a)) : Invoke.zero(v);
        while (it.hasNext()) {
          Object t = it.next();
          Object r = body.call(Handles.prefix(body, v == void.class ? Handles.concat(new Object[] {t}, a) : Handles.concat(new Object[] {val, t}, a)));
          if (v != void.class) val = r;
        }
        return val;
      }
    };
  }
}
