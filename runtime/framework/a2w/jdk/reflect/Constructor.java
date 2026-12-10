package a2w.jdk.reflect;

import a2w.Reflection;
import java.lang.annotation.Annotation;
import java.lang.reflect.TypeVariable;

/** java.lang.reflect.Constructor for the constructor shapes Android code instantiates by reflection. */
public final class Constructor<T> extends Executable {
  final Class<T> cls;
  final int sig;
  final Class<?>[] params;
  Constructor(Class<T> c, int sig, Class<?>[] params) { this.cls = c; this.sig = sig; this.params = params; }

  @SuppressWarnings({"unchecked", "rawtypes"})
  public static Constructor find(Class<?> c, Class<?>[] params) {
    int sig = Reflection.sigOf(params);
    if (sig < 0 || !Reflection.hasConstructor(c, sig)) return null;
    return new Constructor(c, sig, params == null ? new Class<?>[0] : params);
  }
  /** the constructor of shape sig (a2w.Reflection's numbering), if the linker registered it */
  @SuppressWarnings({"unchecked", "rawtypes"})
  public static Constructor ofSig(Class<?> c, int sig) {
    return Reflection.hasConstructor(c, sig) ? new Constructor(c, sig, Reflection.sigParams(sig)) : null;
  }
  @SuppressWarnings({"rawtypes"})
  public static Constructor[] all(Class<?> c) {
    java.util.ArrayList<Constructor> out = new java.util.ArrayList<>();
    for (int s = 0; s < Reflection.sigCount(); s++) if (Reflection.hasConstructor(c, s)) out.add(new Constructor<>(c, s, Reflection.sigParams(s)));
    return out.toArray(new Constructor[0]);
  }

  @SuppressWarnings("unchecked")
  public T newInstance(Object... args) throws InstantiationException, IllegalAccessException, InvocationTargetException {
    if (java.lang.reflect.Modifier.isAbstract(cls.getModifiers())) throw new InstantiationException("Can't instantiate abstract class " + cls.getName());
    int n = args == null ? 0 : args.length;
    if (n != params.length) throw new IllegalArgumentException("Wrong number of arguments; expected " + params.length + ", got " + n);
    Object o;
    try {
      o = Reflection.construct(cls, sig, args);
    } catch (Throwable e) {
      throw new InvocationTargetException(e);
    }
    if (o == null) throw new InstantiationException(cls.getName());
    return (T) o;
  }

  /** the construction itself: what the constructor throws comes out as it is (a method handle's invocation) */
  @SuppressWarnings("unchecked")
  public T a2w$newRaw(Object[] args) throws Throwable {
    if (java.lang.reflect.Modifier.isAbstract(cls.getModifiers())) throw new InstantiationException("Can't instantiate abstract class " + cls.getName());
    Object o = Reflection.construct(cls, sig, args);
    if (o == null) throw new InstantiationException(cls.getName());
    return (T) o;
  }

  private Object[] info() { return Reflection.ctorInfo(cls, sig); }
  int access() {
    Object[] i = info();
    return i == null ? java.lang.reflect.Modifier.PUBLIC : (Integer) i[0];
  }
  String signature() {
    Object[] i = info();
    return i == null ? null : (String) i[2];
  }

  public Class<T> getDeclaringClass() { return cls; }
  public Class<?>[] getParameterTypes() { return params.clone(); }
  public int getParameterCount() { return params.length; }
  public int getModifiers() { return access() & 0xffff; }
  public String getName() { return cls.getName(); }
  public Class<?>[] getExceptionTypes() {
    Object[] i = info();
    return i == null ? new Class<?>[0] : ((Class<?>[]) i[1]).clone();
  }
  public TypeVariable<Constructor<T>>[] getTypeParameters() {
    @SuppressWarnings("unchecked") TypeVariable<Constructor<T>>[] t = (TypeVariable<Constructor<T>>[]) typeParameters();
    return t;
  }

  public <A extends Annotation> A getAnnotation(Class<A> type) {
    if (type == null) throw new NullPointerException();
    return a2w.Annotations.get(cls, "<init>", params.length, type);
  }
  public Annotation[] getAnnotations() { return a2w.Annotations.of(cls, "<init>", params.length); }
  public Annotation[] getDeclaredAnnotations() { return getAnnotations(); }
  public Annotation[][] getParameterAnnotations() { return a2w.Annotations.ofParams(cls, "<init>", params.length); }

  @Override public boolean equals(Object o) {
    if (!(o instanceof Constructor)) return false;
    Constructor<?> k = (Constructor<?>) o;
    return k.cls == cls && java.util.Arrays.equals(k.params, params);
  }
  @Override public int hashCode() { return cls.getName().hashCode(); }

  /** "public com.x.Y(int,java.lang.String)" */
  @Override public String toString() {
    StringBuilder sb = new StringBuilder();
    modifiers(sb, getModifiers() & java.lang.reflect.Modifier.constructorModifiers(), false);
    sb.append(cls.getTypeName());
    parametersAndThrows(sb);
    return sb.toString();
  }

  public String toGenericString() {
    StringBuilder sb = new StringBuilder();
    modifiers(sb, getModifiers() & java.lang.reflect.Modifier.constructorModifiers(), false);
    typeParameterList(sb);
    sb.append(cls.getTypeName());
    genericParametersAndThrows(sb);
    return sb.toString();
  }
}
