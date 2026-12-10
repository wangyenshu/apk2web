package a2w.jdk.reflect;

import a2w.Reflection;
import java.lang.annotation.Annotation;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;

/**
 * java.lang.reflect.Method for the methods the linker registered (named in strings and onClick handlers, looked up
 * with getMethod, annotated when the app reads method annotations, of interfaces the app makes proxies of).
 */
public final class Method extends Executable {
  final int id;
  final Class<?> cls;
  final String name;

  Method(int id, Class<?> cls, String name) { this.id = id; this.cls = cls; this.name = name; }

  /** the registered method of id (a proxy's dispatch) */
  public static Method of(int id) {
    Object[] info = Reflection.methodInfo(id);
    if (info == null) throw new IllegalStateException("no method " + id);
    return new Method(id, (Class<?>) info[0], (String) info[1]);
  }

  public static Method find(Class<?> c, String name, Class<?>[] params, boolean inherited) {
    int n = params == null ? 0 : params.length;
    for (Class<?> k = c; k != null; k = inherited ? k.getSuperclass() : null) {
      int id = Reflection.method(k, name, n);
      if (id > 0) return new Method(id, k, name);
    }
    if (inherited)   // an interface's (default or abstract) method
      for (Class<?> k = c; k != null; k = k.getSuperclass())
        for (Class<?> i : k.getInterfaces()) {
          Method m = find(i, name, params, true);
          if (m != null) return m;
        }
    return null;
  }

  public static Method[] all(Class<?> c, boolean inherited) {
    java.util.ArrayList<Method> out = new java.util.ArrayList<>();
    for (Class<?> k = c; k != null; k = inherited ? k.getSuperclass() : null)
      for (String n : Reflection.methodNames(k)) {
        int id = Reflection.method(k, n, -1);
        if (id > 0) out.add(new Method(id, k, n));
      }
    return out.toArray(new Method[0]);
  }

  /** c's registered methods named name, every overload (MethodHandles.Lookup) */
  public static Method[] named(Class<?> c, String name) {
    int[] ids = Reflection.methodIds(c, name);
    Method[] out = new Method[ids.length];
    for (int i = 0; i < ids.length; i++) out[i] = new Method(ids[i], c, name);
    return out;
  }

  /** the call itself: what the method throws comes out as it is (a method handle's invocation) */
  public Object a2w$invokeRaw(Object target, Object[] args) throws Throwable {
    return Reflection.invoke(id, target, args);
  }

  public Object invoke(Object target, Object... args) throws IllegalAccessException, InvocationTargetException {
    if (!java.lang.reflect.Modifier.isStatic(getModifiers())) {
      if (target == null) throw new NullPointerException("null receiver");
      if (!cls.isInstance(target)) throw new IllegalArgumentException("Expected receiver of type " + cls.getName() + ", but got " + target.getClass().getName());
    }
    int n = args == null ? 0 : args.length;
    if (n != getParameterCount()) throw new IllegalArgumentException("Wrong number of arguments; expected " + getParameterCount() + ", got " + n);
    try {
      return Reflection.invoke(id, target, args == null ? new Object[0] : args);
    } catch (Throwable e) {
      throw new InvocationTargetException(e);
    }
  }

  private Object[] info() { return Reflection.methodInfo(id); }
  int access() {
    Object[] i = info();
    return i == null ? java.lang.reflect.Modifier.PUBLIC : (Integer) i[4];
  }
  String signature() {
    Object[] i = info();
    return i == null ? null : (String) i[6];
  }

  public String getName() { return name; }
  public Class<?> getDeclaringClass() { return cls; }
  public Class<?>[] getParameterTypes() { return Reflection.methodParams(id); }
  public int getParameterCount() { return Reflection.methodParams(id).length; }
  public Class<?> getReturnType() {
    Object[] i = info();
    return i == null ? Object.class : (Class<?>) i[3];
  }
  public Type getGenericReturnType() {
    Object[] g = generic();
    return g != null ? (Type) g[2] : getReturnType();
  }
  public Class<?>[] getExceptionTypes() {
    Object[] i = info();
    return i == null ? new Class<?>[0] : ((Class<?>[]) i[5]).clone();
  }
  public TypeVariable<Method>[] getTypeParameters() {
    @SuppressWarnings("unchecked") TypeVariable<Method>[] t = (TypeVariable<Method>[]) typeParameters();
    return t;
  }
  /** Android's: the access flags (an abstract method is not native) */
  public int getModifiers() {
    int a = access() & 0xffff;
    if ((a & java.lang.reflect.Modifier.ABSTRACT) != 0) a &= ~java.lang.reflect.Modifier.NATIVE;
    return a;
  }

  public <T extends Annotation> T getAnnotation(Class<T> type) {
    if (type == null) throw new NullPointerException();
    return a2w.Annotations.get(cls, name, getParameterCount(), type);
  }
  public Annotation[] getAnnotations() { return a2w.Annotations.of(cls, name, getParameterCount()); }
  public Annotation[] getDeclaredAnnotations() { return getAnnotations(); }
  public Annotation[][] getParameterAnnotations() { return a2w.Annotations.ofParams(cls, name, getParameterCount()); }

  public boolean isBridge() { return (access() & 0x40) != 0; }
  /** a public instance method with a body, of an interface */
  public boolean isDefault() {
    return cls.isInterface() && (access() & (java.lang.reflect.Modifier.ABSTRACT | java.lang.reflect.Modifier.PUBLIC | java.lang.reflect.Modifier.STATIC)) == java.lang.reflect.Modifier.PUBLIC;
  }
  /** an annotation element's default value (the linker registers it with the element) */
  public Object getDefaultValue() { return Reflection.methodDefault(id); }

  /** the same method: declaring class, name, parameter and return types */
  @Override public boolean equals(Object o) {
    if (!(o instanceof Method)) return false;
    Method m = (Method) o;
    if (m.id == id) return true;
    return m.cls == cls && m.name.equals(name) && java.util.Arrays.equals(m.getParameterTypes(), getParameterTypes()) && m.getReturnType() == getReturnType();
  }
  @Override public int hashCode() { return cls.getName().hashCode() ^ name.hashCode(); }

  /** "public static int com.x.Y.f(int,java.lang.String) throws java.io.IOException" */
  @Override public String toString() {
    StringBuilder sb = new StringBuilder();
    modifiers(sb, getModifiers() & java.lang.reflect.Modifier.methodModifiers(), isDefault());
    sb.append(getReturnType().getTypeName()).append(' ').append(cls.getTypeName()).append('.').append(name);
    parametersAndThrows(sb);
    return sb.toString();
  }

  public String toGenericString() {
    StringBuilder sb = new StringBuilder();
    modifiers(sb, getModifiers() & java.lang.reflect.Modifier.methodModifiers(), isDefault());
    typeParameterList(sb);
    sb.append(getGenericReturnType().getTypeName()).append(' ').append(cls.getTypeName()).append('.').append(name);
    genericParametersAndThrows(sb);
    return sb.toString();
  }
}
