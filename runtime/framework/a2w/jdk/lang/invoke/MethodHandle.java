package a2w.jdk.lang.invoke;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * java.lang.invoke.MethodHandle. A call site's invokeExact(...) or invoke(...) of any signature becomes
 * a2w$invoke(handle, exact, its types, boxed arguments) (the linker writes a bridge per signature): invokeExact
 * requires the handle's exact type, invoke adapts the handle with asType first.
 */
public abstract class MethodHandle {
  final MethodType type;

  MethodHandle(MethodType type) { this.type = Objects.requireNonNull(type); }

  public MethodType type() { return type; }

  /** the handle's work: args match type() (a primitive as its own wrapper); its result likewise (null for void) */
  abstract Object call(Object[] args) throws Throwable;

  /** a call site of the type site ({return type, parameter types...}) */
  public static Object a2w$invoke(MethodHandle mh, boolean exact, Class<?>[] site, Object[] args) throws Throwable {
    if (mh == null) throw new NullPointerException();
    MethodType st = MethodType.methodType(site[0], Arrays.copyOfRange(site, 1, site.length));
    MethodHandle h = mh;
    if (!st.equals(mh.type)) {
      if (exact) throw new WrongMethodTypeException("expected " + mh.type + " but found " + st);
      h = mh.asType(st);
    }
    return h.call(args);
  }

  public final Object invokeExact(Object... args) throws Throwable {
    return a2w$invoke(this, true, new Class<?>[] {Object.class, Object[].class}, new Object[] {args});
  }

  public final Object invoke(Object... args) throws Throwable {
    return a2w$invoke(this, false, new Class<?>[] {Object.class, Object[].class}, new Object[] {args});
  }

  /** as invoke with the arguments' count of Objects (a varargs collector collecting the trailing ones) */
  public Object invokeWithArguments(Object... arguments) throws Throwable {
    Object[] args = arguments == null ? new Object[0] : arguments;
    return asType(MethodType.genericMethodType(args.length)).call(args.clone());
  }

  public Object invokeWithArguments(List<?> arguments) throws Throwable { return invokeWithArguments(arguments.toArray()); }

  public MethodHandle asType(MethodType newType) {
    if (newType.equals(type)) return this;
    return convert(newType, false);
  }

  final MethodHandle convert(MethodType newType, boolean explicit) {
    if (newType.parameterCount() != type.parameterCount()) throw new WrongMethodTypeException("cannot convert " + this + " to " + newType);
    if (!explicit) {
      for (int i = 0; i < type.parameterCount(); i++)
        if (!Invoke.canConvert(newType.parameterType(i), type.parameterType(i))) throw new WrongMethodTypeException("cannot convert " + this + " to " + newType);
      if (!Invoke.canConvert(type.returnType(), newType.returnType())) throw new WrongMethodTypeException("cannot convert " + this + " to " + newType);
    }
    return new Handles.Converted(this, newType, explicit);
  }

  public MethodHandle asSpreader(Class<?> arrayType, int arrayLength) { return asSpreader(type.parameterCount() - arrayLength, arrayType, arrayLength); }

  /** arrayLength arguments from spreadArgPos taken from one array argument */
  public MethodHandle asSpreader(int spreadArgPos, Class<?> arrayType, int arrayLength) {
    if (arrayType == null || !arrayType.isArray()) throw new IllegalArgumentException("not an array type: " + arrayType);
    if (arrayLength < 0 || spreadArgPos < 0 || spreadArgPos + arrayLength > type.parameterCount())
      throw new IllegalArgumentException("bad spread array length or position");
    Class<?> comp = arrayType.getComponentType();
    for (int i = spreadArgPos; i < spreadArgPos + arrayLength; i++)
      if (!Invoke.canConvert(comp, type.parameterType(i))) throw new WrongMethodTypeException("cannot spread " + arrayType.getSimpleName() + " into " + type);
    return new Handles.Spreader(this, spreadArgPos, arrayType, arrayLength);
  }

  public MethodHandle asCollector(Class<?> arrayType, int arrayLength) { return asCollector(type.parameterCount() - 1, arrayType, arrayLength); }

  /** the array argument at collectArgPos made of arrayLength arguments */
  public MethodHandle asCollector(int collectArgPos, Class<?> arrayType, int arrayLength) {
    if (arrayType == null || !arrayType.isArray()) throw new IllegalArgumentException("not an array type: " + arrayType);
    if (collectArgPos < 0 || collectArgPos >= type.parameterCount()) throw new IllegalArgumentException("bad collect position");
    if (!type.parameterType(collectArgPos).isAssignableFrom(arrayType)) throw new IllegalArgumentException("array type not assignable to argument: " + this + ", " + arrayType);
    if (arrayLength < 0 || arrayLength > 254) throw new IllegalArgumentException("bad array length " + arrayLength);
    return new Handles.Collector(this, collectArgPos, arrayType, arrayLength);
  }

  public MethodHandle asVarargsCollector(Class<?> arrayType) {
    Objects.requireNonNull(arrayType);
    if (!arrayType.isArray() || type.parameterCount() == 0 || !type.lastParameterType().isAssignableFrom(arrayType))
      throw new IllegalArgumentException("not an array type: " + arrayType);
    return new Handles.VarargsCollector(asFixedArity(), arrayType);
  }

  public boolean isVarargsCollector() { return false; }

  public MethodHandle asFixedArity() { return this; }

  public MethodHandle withVarargs(boolean makeVarargs) {
    if (makeVarargs == isVarargsCollector()) return this;
    if (!makeVarargs) return asFixedArity();
    if (!type.lastParameterType().isArray()) throw new IllegalArgumentException("not an array type: " + type.lastParameterType());
    return asVarargsCollector(type.lastParameterType());
  }

  /** a handle with x as its first argument */
  public MethodHandle bindTo(Object x) {
    if (type.parameterCount() == 0 || type.parameterType(0).isPrimitive()) throw new IllegalArgumentException("no leading reference parameter: " + x);
    x = type.parameterType(0).cast(x);
    return MethodHandles.insertArguments(this, 0, x);
  }

  /** "MethodHandle(int,String)void" */
  @Override public String toString() { return "MethodHandle" + type; }
}
