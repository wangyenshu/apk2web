package a2w.jdk.lang.invoke;

import java.util.Arrays;

/** The page's kinds of method handles (each does its work on boxed arguments: MethodHandle.call). */
final class Handles {
  private Handles() { }

  static Object[] slice(Object[] a, int from, int to) { return Arrays.copyOfRange(a, from, to); }

  static Object[] concat(Object[]... parts) {
    int n = 0;
    for (Object[] p : parts) n += p.length;
    Object[] out = new Object[n];
    int k = 0;
    for (Object[] p : parts) { System.arraycopy(p, 0, out, k, p.length); k += p.length; }
    return out;
  }

  /** a method, constructor or field: what Lookup finds and MethodHandleInfo reveals */
  static final class Direct extends MethodHandle implements MethodHandleInfo {
    final int kind;
    final Class<?> refc;
    final String name;
    final MethodType memberType;
    final a2w.jdk.reflect.Method method;
    final a2w.jdk.reflect.Constructor<?> ctor;
    final a2w.jdk.reflect.Field field;

    Direct(MethodType type, int kind, Class<?> refc, String name, MethodType memberType, a2w.jdk.reflect.Method m, a2w.jdk.reflect.Constructor<?> c, a2w.jdk.reflect.Field f) {
      super(type);
      this.kind = kind;
      this.refc = refc;
      this.name = name;
      this.memberType = memberType;
      this.method = m;
      this.ctor = c;
      this.field = f;
    }

    Object call(Object[] a) throws Throwable {
      switch (kind) {
        case REF_invokeStatic: return method.a2w$invokeRaw(null, a);
        case REF_invokeVirtual:
        case REF_invokeInterface:
        case REF_invokeSpecial:
          if (a[0] == null) throw new NullPointerException("null receiver");
          return method.a2w$invokeRaw(a[0], slice(a, 1, a.length));
        case REF_newInvokeSpecial: return ctor.a2w$newRaw(a);
        case REF_getField:
          if (a[0] == null) throw new NullPointerException();
          return field.get(a[0]);
        case REF_getStatic: return field.get(null);
        case REF_putField:
          if (a[0] == null) throw new NullPointerException();
          field.set(a[0], a[1]);
          return null;
        case REF_putStatic: field.set(null, a[0]); return null;
        default: throw new IllegalStateException();
      }
    }

    public int getReferenceKind() { return kind; }
    public Class<?> getDeclaringClass() { return refc; }
    public String getName() { return kind == REF_newInvokeSpecial ? "<init>" : name; }
    public MethodType getMethodType() { return memberType; }
    public int getModifiers() {
      if (method != null) return method.getModifiers();
      if (ctor != null) return ctor.getModifiers();
      return field.getModifiers();
    }
    @SuppressWarnings("unchecked")
    public <T extends java.lang.reflect.Member> T reflectAs(Class<T> expected, MethodHandles.Lookup lookup) {
      Object m = method != null ? method : ctor != null ? ctor : field;
      return (T) expected.cast(m);
    }
    @Override public String toString() { return "MethodHandle" + type; }
    String infoString() { return MethodHandleInfo.toString(kind, refc, getName(), memberType); }
  }

  /** asType and explicitCastArguments */
  static final class Converted extends MethodHandle {
    final MethodHandle target;
    final boolean explicit;
    Converted(MethodHandle target, MethodType type, boolean explicit) { super(type); this.target = target; this.explicit = explicit; }
    Object call(Object[] a) throws Throwable {
      MethodType tt = target.type;
      Object[] b = new Object[a.length];
      for (int i = 0; i < a.length; i++) b[i] = Invoke.convert(a[i], type.parameterType(i), tt.parameterType(i), explicit);
      return Invoke.convert(target.call(b), tt.returnType(), type.returnType(), explicit);
    }
  }

  static final class Inserted extends MethodHandle {
    final MethodHandle target;
    final int pos;
    final Object[] values;
    Inserted(MethodHandle target, int pos, Object[] values) {
      super(target.type.dropParameterTypes(pos, pos + values.length));
      this.target = target; this.pos = pos; this.values = values;
    }
    Object call(Object[] a) throws Throwable { return target.call(concat(slice(a, 0, pos), values, slice(a, pos, a.length))); }
  }

  static final class Dropped extends MethodHandle {
    final MethodHandle target;
    final int pos, count;
    Dropped(MethodHandle target, MethodType type, int pos, int count) { super(type); this.target = target; this.pos = pos; this.count = count; }
    Object call(Object[] a) throws Throwable { return target.call(concat(slice(a, 0, pos), slice(a, pos + count, a.length))); }
  }

  static final class Filtered extends MethodHandle {
    final MethodHandle target;
    final int pos;
    final MethodHandle[] filters;
    Filtered(MethodHandle target, MethodType type, int pos, MethodHandle[] filters) { super(type); this.target = target; this.pos = pos; this.filters = filters; }
    Object call(Object[] a) throws Throwable {
      Object[] b = a.clone();
      for (int i = 0; i < filters.length; i++) if (filters[i] != null) b[pos + i] = filters[i].call(new Object[] {a[pos + i]});
      return target.call(b);
    }
  }

  static final class FilteredReturn extends MethodHandle {
    final MethodHandle target, filter;
    FilteredReturn(MethodHandle target, MethodHandle filter) { super(target.type.changeReturnType(filter.type.returnType())); this.target = target; this.filter = filter; }
    Object call(Object[] a) throws Throwable {
      Object r = target.call(a);
      return target.type.returnType() == void.class ? filter.call(new Object[0]) : filter.call(new Object[] {r});
    }
  }

  /** foldArguments: the combiner's result inserted at pos (nothing when it is void) */
  static final class Folded extends MethodHandle {
    final MethodHandle target, combiner;
    final int pos;
    Folded(MethodHandle target, MethodType type, int pos, MethodHandle combiner) { super(type); this.target = target; this.pos = pos; this.combiner = combiner; }
    Object call(Object[] a) throws Throwable {
      int n = combiner.type.parameterCount();
      Object c = combiner.call(slice(a, pos, pos + n));
      if (combiner.type.returnType() == void.class) return target.call(a);
      return target.call(concat(slice(a, 0, pos), new Object[] {c}, slice(a, pos, a.length)));
    }
  }

  /** collectArguments: the filter's arguments in place of its result */
  static final class Collected extends MethodHandle {
    final MethodHandle target, filter;
    final int pos;
    Collected(MethodHandle target, MethodType type, int pos, MethodHandle filter) { super(type); this.target = target; this.pos = pos; this.filter = filter; }
    Object call(Object[] a) throws Throwable {
      int n = filter.type.parameterCount();
      Object v = filter.call(slice(a, pos, pos + n));
      Object[] mid = filter.type.returnType() == void.class ? new Object[0] : new Object[] {v};
      return target.call(concat(slice(a, 0, pos), mid, slice(a, pos + n, a.length)));
    }
  }

  static final class Permuted extends MethodHandle {
    final MethodHandle target;
    final int[] reorder;
    Permuted(MethodHandle target, MethodType type, int[] reorder) { super(type); this.target = target; this.reorder = reorder; }
    Object call(Object[] a) throws Throwable {
      Object[] b = new Object[reorder.length];
      for (int i = 0; i < b.length; i++) b[i] = a[reorder[i]];
      return target.call(b);
    }
  }

  static final class Guard extends MethodHandle {
    final MethodHandle test, target, fallback;
    Guard(MethodHandle test, MethodHandle target, MethodHandle fallback) { super(target.type); this.test = test; this.target = target; this.fallback = fallback; }
    Object call(Object[] a) throws Throwable {
      boolean t = (Boolean) test.call(slice(a, 0, test.type.parameterCount()));
      return t ? target.call(a) : fallback.call(a);
    }
  }

  static final class Catch extends MethodHandle {
    final MethodHandle target, handler;
    final Class<? extends Throwable> exType;
    Catch(MethodHandle target, Class<? extends Throwable> exType, MethodHandle handler) { super(target.type); this.target = target; this.exType = exType; this.handler = handler; }
    Object call(Object[] a) throws Throwable {
      try {
        return target.call(a);
      } catch (Throwable t) {
        if (!exType.isInstance(t)) throw t;
        int n = handler.type.parameterCount() - 1;
        return handler.call(concat(new Object[] {t}, slice(a, 0, n)));
      }
    }
  }

  /** tryFinally: cleanup(throwable or null, result (unless void), leading arguments) gives the result; a throwable
   *  the target threw is rethrown after it */
  static final class TryFinally extends MethodHandle {
    final MethodHandle target, cleanup;
    TryFinally(MethodHandle target, MethodHandle cleanup) { super(target.type); this.target = target; this.cleanup = cleanup; }
    Object call(Object[] a) throws Throwable {
      Throwable thrown = null;
      Object r = null;
      try {
        r = target.call(a);
      } catch (Throwable t) {
        thrown = t;
        r = Invoke.zero(target.type.returnType());
      }
      boolean hasResult = target.type.returnType() != void.class;
      int lead = cleanup.type.parameterCount() - (hasResult ? 2 : 1);
      Object[] head = hasResult ? new Object[] {thrown, r} : new Object[] {thrown};
      Object r2 = cleanup.call(concat(head, slice(a, 0, lead)));
      if (thrown != null) throw thrown;
      return r2;
    }
  }

  static final class Constant extends MethodHandle {
    final Object value;
    Constant(MethodType type, Object value) { super(type); this.value = value; }
    Object call(Object[] a) { return value; }
  }

  static final class Identity extends MethodHandle {
    Identity(MethodType type) { super(type); }
    Object call(Object[] a) { return a[0]; }
  }

  static final class Thrower extends MethodHandle {
    Thrower(MethodType type) { super(type); }
    Object call(Object[] a) throws Throwable {
      if (a[0] == null) throw new NullPointerException();
      throw (Throwable) a[0];
    }
  }

  static final class ArrayAccess extends MethodHandle {
    final int op;   // 0 get, 1 set, 2 length, 3 new
    ArrayAccess(MethodType type, int op) { super(type); this.op = op; }
    Object call(Object[] a) {
      switch (op) {
        case 0: return java.lang.reflect.Array.get(a[0], (Integer) a[1]);
        case 1: java.lang.reflect.Array.set(a[0], (Integer) a[1], a[2]); return null;
        case 2: return java.lang.reflect.Array.getLength(a[0]);
        default: return java.lang.reflect.Array.newInstance(type.returnType().getComponentType(), (Integer) a[0]);
      }
    }
  }

  /** invoker and exactInvoker: the handle is the first argument */
  static final class Invoker extends MethodHandle {
    final MethodType targetType;
    final boolean exact;
    Invoker(MethodType targetType, boolean exact) { super(targetType.insertParameterTypes(0, MethodHandle.class)); this.targetType = targetType; this.exact = exact; }
    Object call(Object[] a) throws Throwable {
      MethodHandle mh = (MethodHandle) a[0];
      if (mh == null) throw new NullPointerException();
      if (!mh.type.equals(targetType)) {
        if (exact) throw new WrongMethodTypeException("expected " + mh.type + " but found " + targetType);
        mh = mh.asType(targetType);
      }
      return mh.call(slice(a, 1, a.length));
    }
  }

  static final class Spreader extends MethodHandle {
    final MethodHandle target;
    final int pos, len;
    final Class<?> arrayType;
    Spreader(MethodHandle target, int pos, Class<?> arrayType, int len) {
      super(target.type.dropParameterTypes(pos, pos + len).insertParameterTypes(pos, arrayType));
      this.target = target; this.pos = pos; this.arrayType = arrayType; this.len = len;
    }
    Object call(Object[] a) throws Throwable {
      Object arr = a[pos];
      int n = arr == null ? 0 : java.lang.reflect.Array.getLength(arr);
      if (arr == null && len != 0) throw new NullPointerException("null array reference");
      if (n != len) throw new IllegalArgumentException("array is not of length " + len);
      Object[] mid = new Object[len];
      Class<?> comp = arrayType.getComponentType();
      for (int i = 0; i < len; i++) mid[i] = Invoke.convert(java.lang.reflect.Array.get(arr, i), comp, target.type.parameterType(pos + i), false);
      return target.call(concat(slice(a, 0, pos), mid, slice(a, pos + 1, a.length)));
    }
  }

  static final class Collector extends MethodHandle {
    final MethodHandle target;
    final int pos, len;
    final Class<?> arrayType;
    Collector(MethodHandle target, int pos, Class<?> arrayType, int len) {
      super(collectedType(target.type, pos, arrayType, len));
      this.target = target; this.pos = pos; this.arrayType = arrayType; this.len = len;
    }
    static MethodType collectedType(MethodType t, int pos, Class<?> arrayType, int len) {
      Class<?>[] same = new Class<?>[len];
      Arrays.fill(same, arrayType.getComponentType());
      return t.dropParameterTypes(pos, pos + 1).insertParameterTypes(pos, same);
    }
    Object call(Object[] a) throws Throwable {
      Object arr = java.lang.reflect.Array.newInstance(arrayType.getComponentType(), len);
      for (int i = 0; i < len; i++) java.lang.reflect.Array.set(arr, i, a[pos + i]);
      return target.call(concat(slice(a, 0, pos), new Object[] {arr}, slice(a, pos + len, a.length)));
    }
  }

  static final class VarargsCollector extends MethodHandle {
    final MethodHandle target;
    final Class<?> arrayType;
    VarargsCollector(MethodHandle target, Class<?> arrayType) { super(target.type); this.target = target; this.arrayType = arrayType; }
    Object call(Object[] a) throws Throwable { return target.call(a); }
    @Override public boolean isVarargsCollector() { return true; }
    @Override public MethodHandle asFixedArity() { return target; }
    /** a caller's arity other than the handle's, or a trailing argument that is no array: the trailing arguments collected */
    @Override public MethodHandle asType(MethodType newType) {
      if (newType.equals(type)) return this;
      int n = newType.parameterCount(), k = type.parameterCount();
      if (n == k && arrayType.isAssignableFrom(newType.lastParameterType()) && !newType.lastParameterType().isPrimitive()) return target.asType(newType);
      if (n < k - 1) throw new WrongMethodTypeException("cannot convert " + this + " to " + newType);
      return target.asCollector(arrayType, n - k + 1).asType(newType);
    }
    @Override public MethodHandle asVarargsCollector(Class<?> at) { return at == arrayType ? this : super.asVarargsCollector(at); }
  }

  static final class Switch extends MethodHandle {
    final MethodHandle fallback;
    final MethodHandle[] targets;
    Switch(MethodHandle fallback, MethodHandle[] targets) { super(fallback.type); this.fallback = fallback; this.targets = targets; }
    Object call(Object[] a) throws Throwable {
      int sel = (Integer) a[0];
      return (sel >= 0 && sel < targets.length ? targets[sel] : fallback).call(a);
    }
  }

  /** CallSite.dynamicInvoker: the site's current target */
  static final class SiteInvoker extends MethodHandle {
    final CallSite site;
    SiteInvoker(CallSite site) { super(site.type()); this.site = site; }
    Object call(Object[] a) throws Throwable { return site.getTarget().call(a); }
  }

  /** a VarHandle access mode as a method handle (toMethodHandle, varHandleInvoker) */
  static final class VarAccess extends MethodHandle {
    final VarHandle vh;
    final VarHandle.AccessMode mode;
    final boolean exact;
    VarAccess(MethodType type, VarHandle vh, VarHandle.AccessMode mode, boolean exact) { super(type); this.vh = vh; this.mode = mode; this.exact = exact; }
    Object call(Object[] a) throws Throwable {
      if (vh != null) return vh.access(mode, a);
      VarHandle h = (VarHandle) a[0];
      if (h == null) throw new NullPointerException();
      MethodType inner = type.dropParameterTypes(0, 1);
      MethodType want = h.accessModeType(mode);
      Object[] rest = slice(a, 1, a.length);
      if (inner.equals(want)) return h.access(mode, rest);
      if (exact) throw new WrongMethodTypeException("expected " + want + " but found " + inner);
      return new VarAccess(want, h, mode, false).asType(inner).call(rest);
    }
  }

  /** the loops: run with the loop's arguments (each function takes as many of its parameters as it declares) */
  static Object[] prefix(MethodHandle h, Object[] args) { return slice(args, 0, h.type.parameterCount()); }

  static final class Loop extends MethodHandle {
    final MethodHandle[][] clauses;   // {init, step, pred, fini}, normalized (no nulls but init's)
    final Class<?>[] vtypes;          // each clause's variable type (void: none)
    Loop(MethodType type, MethodHandle[][] clauses, Class<?>[] vtypes) { super(type); this.clauses = clauses; this.vtypes = vtypes; }
    Object call(Object[] a) throws Throwable {
      int nv = 0;
      for (Class<?> v : vtypes) if (v != void.class) nv++;
      Object[] vs = new Object[nv];
      int[] slot = new int[clauses.length];
      for (int i = 0, k = 0; i < clauses.length; i++) {
        slot[i] = vtypes[i] == void.class ? -1 : k++;
        MethodHandle init = clauses[i][0];
        Object v = init != null ? init.call(prefix(init, a)) : Invoke.zero(vtypes[i]);
        if (slot[i] >= 0) vs[slot[i]] = v;
      }
      while (true) {
        for (int i = 0; i < clauses.length; i++) {
          MethodHandle step = clauses[i][1], pred = clauses[i][2], fini = clauses[i][3];
          Object[] all = concat(vs, a);
          Object v = step.call(prefix(step, all));
          if (slot[i] >= 0) vs[slot[i]] = v;
          all = concat(vs, a);
          if (!(Boolean) pred.call(prefix(pred, all))) return fini.call(prefix(fini, all));
        }
      }
    }
  }
}
