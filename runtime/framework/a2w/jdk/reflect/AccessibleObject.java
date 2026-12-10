package a2w.jdk.reflect;

import java.lang.annotation.Annotation;
import java.util.ArrayList;
import java.util.List;

/** java.lang.reflect.AccessibleObject: the base of the reflection stand-ins, and their annotations' common forms */
public class AccessibleObject implements java.lang.reflect.AnnotatedElement {
  boolean accessible;

  public static void setAccessible(AccessibleObject[] array, boolean flag) {
    for (AccessibleObject ao : array) ao.setAccessible(flag);
  }
  public void setAccessible(boolean flag) { accessible = flag; }
  public boolean isAccessible() { return accessible; }

  public <A extends Annotation> A getAnnotation(Class<A> c) { return null; }
  public boolean isAnnotationPresent(Class<? extends Annotation> c) { return getAnnotation(c) != null; }
  public Annotation[] getAnnotations() { return new Annotation[0]; }
  public Annotation[] getDeclaredAnnotations() { return getAnnotations(); }

  /** a member's annotations are its own (no inheritance): declared and present are the same */
  public <T extends Annotation> T getDeclaredAnnotation(Class<T> c) { return getAnnotation(c); }
  public <T extends Annotation> T[] getAnnotationsByType(Class<T> c) { return byType(getAnnotations(), c); }
  public <T extends Annotation> T[] getDeclaredAnnotationsByType(Class<T> c) { return byType(getDeclaredAnnotations(), c); }

  @SuppressWarnings("unchecked")
  static <T extends Annotation> T[] byType(Annotation[] all, Class<T> c) {
    if (c == null) throw new NullPointerException();
    List<T> out = new ArrayList<>();
    for (Annotation a : all) if (a.annotationType() == c) out.add((T) a);
    return out.toArray((T[]) java.lang.reflect.Array.newInstance(c, out.size()));
  }

  /** Modifier.toString of mods, with a space after it, or nothing */
  static void modifiers(StringBuilder sb, int mods, boolean isDefault) {
    int access = mods & (java.lang.reflect.Modifier.PUBLIC | java.lang.reflect.Modifier.PROTECTED | java.lang.reflect.Modifier.PRIVATE);
    if (!isDefault) {
      if (mods != 0) sb.append(java.lang.reflect.Modifier.toString(mods)).append(' ');
      return;
    }
    if (access != 0) sb.append(java.lang.reflect.Modifier.toString(access)).append(' ');
    sb.append("default ");
    int rest = mods & ~access;
    if (rest != 0) sb.append(java.lang.reflect.Modifier.toString(rest)).append(' ');
  }
}
