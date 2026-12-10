package a2w.jdk.lang.reflect;

import java.lang.annotation.Annotation;
import java.lang.reflect.Type;
import java.util.Objects;

/** java.lang.reflect.Parameter: a method's or constructor's parameter (named argN: dex files keep no names for it). */
public final class Parameter implements java.lang.reflect.AnnotatedElement {
  private final String name;
  private final int modifiers;
  private final a2w.jdk.reflect.Executable executable;
  private final int index;

  public Parameter(String name, int modifiers, a2w.jdk.reflect.Executable executable, int index) {
    this.name = name;
    this.modifiers = modifiers;
    this.executable = executable;
    this.index = index;
  }

  public boolean isNamePresent() { return false; }
  public a2w.jdk.reflect.Executable getDeclaringExecutable() { return executable; }
  public int getModifiers() { return modifiers; }
  public String getName() { return name == null || name.isEmpty() ? "arg" + index : name; }
  public Type getParameterizedType() {
    Type[] t = executable.getGenericParameterTypes();
    return index < t.length ? t[index] : getType();
  }
  public Class<?> getType() { return executable.getParameterTypes()[index]; }
  public boolean isImplicit() { return (modifiers & 0x8000) != 0; }
  public boolean isSynthetic() { return (modifiers & 0x1000) != 0; }
  public boolean isVarArgs() { return executable.isVarArgs() && index == executable.getParameterCount() - 1; }

  public <T extends Annotation> T getAnnotation(Class<T> annotationClass) {
    Objects.requireNonNull(annotationClass);
    for (Annotation a : getAnnotations()) if (a.annotationType() == annotationClass) return annotationClass.cast(a);
    return null;
  }
  public <T extends Annotation> T[] getAnnotationsByType(Class<T> annotationClass) {
    Objects.requireNonNull(annotationClass);
    java.util.List<T> out = new java.util.ArrayList<>();
    for (Annotation a : getAnnotations()) if (a.annotationType() == annotationClass) out.add(annotationClass.cast(a));
    @SuppressWarnings("unchecked") T[] arr = (T[]) java.lang.reflect.Array.newInstance(annotationClass, out.size());
    return out.toArray(arr);
  }
  public Annotation[] getDeclaredAnnotations() { return executable.getParameterAnnotations()[index].clone(); }
  public <T extends Annotation> T getDeclaredAnnotation(Class<T> annotationClass) { return getAnnotation(annotationClass); }
  public <T extends Annotation> T[] getDeclaredAnnotationsByType(Class<T> annotationClass) { return getAnnotationsByType(annotationClass); }
  public Annotation[] getAnnotations() { return getDeclaredAnnotations(); }
  public boolean isAnnotationPresent(Class<? extends Annotation> annotationClass) { return getAnnotation(annotationClass) != null; }

  @Override public boolean equals(Object obj) {
    if (!(obj instanceof Parameter)) return false;
    Parameter p = (Parameter) obj;
    return p.executable.equals(executable) && p.index == index;
  }
  @Override public int hashCode() { return executable.hashCode() ^ index; }

  /** "final java.lang.String... arg1" */
  @Override public String toString() {
    StringBuilder sb = new StringBuilder();
    if (modifiers != 0) sb.append(java.lang.reflect.Modifier.toString(modifiers)).append(' ');
    String type = getParameterizedType().getTypeName();
    if (isVarArgs()) type = type.replaceFirst("\\[\\]$", "...");
    return sb.append(type).append(' ').append(getName()).toString();
  }
}
