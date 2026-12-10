package a2w;

import java.lang.annotation.Annotation;
import java.util.ArrayList;
import java.util.HashMap;

/** Runtime annotations of methods and fields, registered by the linker's a2w.gen.Reflect (as generated instances). */
public final class Annotations {
  private Annotations() {}
  static final HashMap<String, ArrayList<Annotation>> BY_MEMBER = new HashMap<>();
  static final Annotation[] NONE = new Annotation[0];
  /** params: the method's parameter count, -1 for a field */
  public static void add(Class<?> owner, String member, int params, Object annotation) {
    if (annotation instanceof Annotation) BY_MEMBER.computeIfAbsent(owner.getName() + "." + member + "/" + params, k -> new ArrayList<>()).add((Annotation) annotation);
  }
  /** an annotation of parameter index of a method (or "<init>") with params parameters */
  public static void addParam(Class<?> owner, String member, int params, int index, Object annotation) {
    add(owner, member + "#" + index, params, annotation);
  }
  /** the annotations of each parameter */
  public static Annotation[][] ofParams(Class<?> owner, String member, int params) {
    Annotation[][] out = new Annotation[params][];
    for (int i = 0; i < params; i++) out[i] = of(owner, member + "#" + i, params);
    return out;
  }
  public static Annotation[] of(Class<?> owner, String member, int params) {
    Reflection.ensure();
    ArrayList<Annotation> l = BY_MEMBER.get(owner.getName() + "." + member + "/" + params);
    return l == null ? NONE : l.toArray(new Annotation[0]);
  }
  @SuppressWarnings("unchecked")
  public static <T extends Annotation> T get(Class<?> owner, String member, int params, Class<T> type) {
    for (Annotation a : of(owner, member, params)) if (a.annotationType() == type) return (T) a;
    return null;
  }
}
