package a2w.jdk.lang.reflect;

import java.lang.annotation.Annotation;
import java.lang.reflect.Type;

/**
 * java.lang.reflect.RecordComponent: a record's component. D8 compiles records to plain classes, so
 * Class.getRecordComponents() has none to give; this is the type its callers name.
 */
public final class RecordComponent implements java.lang.reflect.AnnotatedElement {
  private final Class<?> declaringRecord, type;
  private final String name, signature;
  private final a2w.jdk.reflect.Method accessor;

  public RecordComponent(Class<?> declaringRecord, String name, Class<?> type, String signature, a2w.jdk.reflect.Method accessor) {
    this.declaringRecord = declaringRecord;
    this.name = name;
    this.type = type;
    this.signature = signature;
    this.accessor = accessor;
  }

  public String getName() { return name; }
  public Class<?> getType() { return type; }
  public String getGenericSignature() { return signature; }
  public Type getGenericType() { return accessor != null ? accessor.getGenericReturnType() : type; }
  public a2w.jdk.reflect.Method getAccessor() { return accessor; }
  public Class<?> getDeclaringRecord() { return declaringRecord; }

  public <T extends Annotation> T getAnnotation(Class<T> annotationClass) {
    if (annotationClass == null) throw new NullPointerException();
    return accessor != null ? accessor.getAnnotation(annotationClass) : null;
  }
  public Annotation[] getAnnotations() { return getDeclaredAnnotations(); }
  public Annotation[] getDeclaredAnnotations() { return accessor != null ? accessor.getDeclaredAnnotations() : new Annotation[0]; }
  public boolean isAnnotationPresent(Class<? extends Annotation> annotationClass) { return getAnnotation(annotationClass) != null; }

  /** "java.lang.String name" */
  @Override public String toString() { return type.getTypeName() + " " + name; }
}
