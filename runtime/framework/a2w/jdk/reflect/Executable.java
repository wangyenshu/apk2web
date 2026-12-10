package a2w.jdk.reflect;

import java.lang.annotation.Annotation;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;

/**
 * java.lang.reflect.Executable: what Method and Constructor share. Access flags, declared exceptions and generic
 * signatures are those the linker registered with the method (a2w.Reflection.methodInfo/ctorInfo).
 */
public abstract class Executable extends AccessibleObject implements java.lang.reflect.Member, java.lang.reflect.GenericDeclaration {
  Executable() { }

  public abstract Class<?> getDeclaringClass();
  public abstract String getName();
  public abstract int getModifiers();
  public abstract Class<?>[] getParameterTypes();
  public abstract Class<?>[] getExceptionTypes();
  public abstract String toGenericString();
  public abstract Annotation[][] getParameterAnnotations();
  public abstract TypeVariable<?>[] getTypeParameters();

  /** the class file's access flags (varargs, synthetic and bridge included) */
  abstract int access();
  /** the generic signature, or null */
  abstract String signature();

  public int getParameterCount() { return getParameterTypes().length; }

  private Object[] generic;
  /** {type parameters, parameter types, return type, exception types} of the signature, or null */
  Object[] generic() {
    if (generic == null && signature() != null) generic = a2w.Generics.executable(getDeclaringClass(), this, signature());
    return generic;
  }

  public Type[] getGenericParameterTypes() {
    Object[] g = generic();
    if (g != null && ((Type[]) g[1]).length == getParameterCount()) return ((Type[]) g[1]).clone();
    return getParameterTypes();
  }

  public Type[] getGenericExceptionTypes() {
    Object[] g = generic();
    if (g != null && ((Type[]) g[3]).length > 0) return ((Type[]) g[3]).clone();
    return getExceptionTypes();
  }

  TypeVariable<?>[] typeParameters() {
    Object[] g = generic();
    return g != null ? ((TypeVariable<?>[]) g[0]).clone() : new TypeVariable<?>[0];
  }

  /** the parameters, named argN (dex files keep no names for reflection) */
  public a2w.jdk.lang.reflect.Parameter[] getParameters() {
    int n = getParameterCount();
    a2w.jdk.lang.reflect.Parameter[] out = new a2w.jdk.lang.reflect.Parameter[n];
    for (int i = 0; i < n; i++) out[i] = new a2w.jdk.lang.reflect.Parameter("arg" + i, 0, this, i);
    return out;
  }

  public boolean isVarArgs() { return (access() & 0x80) != 0; }
  public boolean isSynthetic() { return (access() & 0x1000) != 0; }

  /** "(A,B)" and " throws X,Y" */
  void parametersAndThrows(StringBuilder sb) {
    sb.append('(');
    Class<?>[] ps = getParameterTypes();
    for (int i = 0; i < ps.length; i++) sb.append(i == 0 ? "" : ",").append(ps[i].getTypeName());
    sb.append(')');
    Class<?>[] ex = getExceptionTypes();
    for (int i = 0; i < ex.length; i++) sb.append(i == 0 ? " throws " : ",").append(ex[i].getTypeName());
  }

  /** "<T extends X> " before a generic member's header */
  void typeParameterList(StringBuilder sb) {
    TypeVariable<?>[] tv = getTypeParameters();
    if (tv.length == 0) return;
    sb.append('<');
    for (int i = 0; i < tv.length; i++) {
      if (i > 0) sb.append(',');
      sb.append(tv[i].getName());
      Type[] b = tv[i].getBounds();
      if (b.length > 0 && !(b.length == 1 && b[0] == Object.class)) {
        sb.append(" extends ");
        for (int k = 0; k < b.length; k++) sb.append(k == 0 ? "" : " & ").append(b[k].getTypeName());
      }
    }
    sb.append("> ");
  }

  /** "(A,B...)" and " throws X" with generic types */
  void genericParametersAndThrows(StringBuilder sb) {
    sb.append('(');
    Type[] ps = getGenericParameterTypes();
    for (int i = 0; i < ps.length; i++) {
      String p = ps[i].getTypeName();
      if (isVarArgs() && i == ps.length - 1 && p.endsWith("[]")) p = p.substring(0, p.length() - 2) + "...";
      sb.append(i == 0 ? "" : ",").append(p);
    }
    sb.append(')');
    Type[] ex = getGenericExceptionTypes();
    for (int i = 0; i < ex.length; i++) sb.append(i == 0 ? " throws " : ",").append(ex[i].getTypeName());
  }
}
